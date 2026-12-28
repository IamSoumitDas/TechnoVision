package com.soumit.technovision.data.repository

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.soumit.technovision.data.local.SettingsPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class AccountTerminatedException(
    message: String = "Your account has been terminated. Please contact the owner."
) : IllegalStateException(message)

interface AuthRepository {
    val currentUser: FirebaseUser?
    val currentUserId: String? get() = currentUser?.uid
    fun authStateStream(): Flow<FirebaseUser?>
    suspend fun getUserRole(userId: String): Result<String>
    suspend fun refreshUserRole(userId: String): Result<String> = getUserRole(userId)
    suspend fun getCurrentUserName(): Result<String>
    suspend fun updateUserName(newName: String): Result<String> = Result.success(newName.trim())
    suspend fun signIn(email: String, password: String): Result<String>
    suspend fun sendPasswordReset(email: String): Result<Unit>
    suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> =
        Result.success(Unit)
    suspend fun sendEmailVerification(): Result<Unit> = Result.success(Unit)
    suspend fun reloadCurrentUser(): Result<Boolean> =
        Result.success(currentUser?.isEmailVerified == true)
    fun signOut()
}

class FirebaseAuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val settingsPreferences: SettingsPreferences? = null
) : AuthRepository {

    private data class RoleCache(val userId: String, val role: String)
    private data class NameCache(val userId: String, val name: String)

    @Volatile
    private var roleCache: RoleCache? = null

    @Volatile
    private var nameCache: NameCache? = null

    override val currentUser: FirebaseUser?
        get() = auth.currentUser

    override fun authStateStream(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { currentAuth ->
            trySend(currentAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    override suspend fun getUserRole(userId: String): Result<String> {
        val cached = roleCache
        if (cached != null && cached.userId == userId) {
            return Result.success(cached.role)
        }

        val persisted = settingsPreferences?.getCachedUserRole(userId)
        if (!persisted.isNullOrBlank()) {
            roleCache = RoleCache(userId, persisted)
            return Result.success(persisted)
        }

        return try {
            val cachedDoc = try {
                firestore.collection("users").document(userId).get(Source.CACHE).await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (cachedDoc != null && cachedDoc.exists()) {
                val status = cachedDoc.getString("status")?.trim()?.uppercase()
                if (status == "TERMINATED") {
                    roleCache = null
                    nameCache = null
                    settingsPreferences?.clearCachedUser()
                    return Result.failure(AccountTerminatedException())
                }
                val role = cachedDoc.getString("role")?.trim()?.takeIf { it.isNotBlank() } ?: "auth"
                roleCache = RoleCache(userId, role)
                settingsPreferences?.setCachedUserRole(userId, role)
                return Result.success(role)
            }
            refreshUserRole(userId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun refreshUserRole(userId: String): Result<String> {
        return try {
            val doc = firestore.collection("users").document(userId).get(Source.SERVER).await()
            if (doc.exists()) {
                val status = doc.getString("status")?.trim()?.uppercase()
                if (status == "TERMINATED") {
                    roleCache = null
                    nameCache = null
                    settingsPreferences?.clearCachedUser()
                    return Result.failure(AccountTerminatedException())
                }
                val role = doc.getString("role")?.trim()?.takeIf { it.isNotBlank() } ?: "auth"
                roleCache = RoleCache(userId, role)
                settingsPreferences?.setCachedUserRole(userId, role)
                val fullName = doc.getString("fullName") ?: doc.getString("name")
                if (!fullName.isNullOrBlank()) {
                    nameCache = NameCache(userId, fullName)
                    settingsPreferences?.setCachedUserName(userId, fullName)
                }
                Result.success(role)
            } else {
                roleCache = null
                nameCache = null
                settingsPreferences?.clearCachedUser()
                Result.failure(NoSuchElementException("User profile not found in database."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Fall back to cache if offline
            val persisted = settingsPreferences?.getCachedUserRole(userId)
            if (!persisted.isNullOrBlank()) {
                Result.success(persisted)
            } else {
                Result.failure(e)
            }
        }
    }

    override suspend fun getCurrentUserName(): Result<String> {
        val uid = currentUserId ?: return Result.failure(IllegalStateException("No authenticated user"))
        val cached = nameCache
        if (cached != null && cached.userId == uid) {
            return Result.success(cached.name)
        }

        val persisted = settingsPreferences?.getCachedUserName(uid)
        if (!persisted.isNullOrBlank()) {
            nameCache = NameCache(uid, persisted)
            return Result.success(persisted)
        }

        return try {
            val doc = try {
                val cacheDoc = firestore.collection("users").document(uid).get(Source.CACHE).await()
                if (cacheDoc.exists()) cacheDoc else firestore.collection("users").document(uid).get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                firestore.collection("users").document(uid).get().await()
            }
            val name = doc.getString("fullName") ?: doc.getString("name") ?: auth.currentUser?.displayName ?: "User"
            nameCache = NameCache(uid, name)
            settingsPreferences?.setCachedUserName(uid, name)
            Result.success(name)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateUserName(newName: String): Result<String> {
        val uid = currentUserId ?: return Result.failure(IllegalStateException("No authenticated user"))
        val trimmed = newName.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Name cannot be empty."))
        }
        return try {
            firestore.collection("users").document(uid)
                .set(mapOf("fullName" to trimmed), SetOptions.merge())
                .await()
            auth.currentUser?.updateProfile(
                UserProfileChangeRequest.Builder()
                    .setDisplayName(trimmed)
                    .build()
            )?.await()
            nameCache = NameCache(uid, trimmed)
            settingsPreferences?.setCachedUserName(uid, trimmed)
            Result.success(trimmed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun signIn(email: String, password: String): Result<String> {
        return try {
            val authResult = auth.signInWithEmailAndPassword(email.trim(), password).await()
            val user = authResult.user
                ?: return Result.failure(IllegalStateException("Authentication succeeded but user was null."))

            val userDoc = firestore.collection("users").document(user.uid).get(Source.SERVER).await()
            val accountStatus = userDoc.getString("status")?.trim()?.uppercase()
            if (accountStatus == "TERMINATED") {
                signOut()
                return Result.failure(AccountTerminatedException())
            }

            val roleResult = refreshUserRole(user.uid)
            if (roleResult.isSuccess) {
                Result.success(roleResult.getOrThrow())
            } else {
                signOut()
                roleResult
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun sendPasswordReset(email: String): Result<Unit> {
        return try {
            auth.sendPasswordResetEmail(email.trim()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("No signed-in user found."))
        val email = user.email
            ?: return Result.failure(IllegalStateException("No email address found for this account."))
        return try {
            val credential = EmailAuthProvider.getCredential(email, currentPassword)
            user.reauthenticate(credential).await()
            user.updatePassword(newPassword).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val message = when (e) {
                is FirebaseAuthWeakPasswordException ->
                    "New password is too weak. Choose a stronger password (at least 6 characters)."
                is FirebaseAuthInvalidCredentialsException ->
                    "Incorrect current password. Please try again."
                is FirebaseAuthRecentLoginRequiredException ->
                    "For security, please sign out and sign in again before changing your password."
                is FirebaseNetworkException ->
                    "No internet connection. Please check your network and try again."
                is FirebaseTooManyRequestsException ->
                    "Too many attempts. Please wait a moment and try again."
                else -> e.localizedMessage ?: "Failed to change password."
            }
            Result.failure(Exception(message, e))
        }
    }

    override suspend fun sendEmailVerification(): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("No signed-in user found."))
        return try {
            user.sendEmailVerification().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun reloadCurrentUser(): Result<Boolean> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("No signed-in user found."))
        return try {
            user.reload().await()
            Result.success(user.isEmailVerified)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun signOut() {
        roleCache = null
        nameCache = null
        settingsPreferences?.clearCachedUser()
        auth.signOut()
    }
}
