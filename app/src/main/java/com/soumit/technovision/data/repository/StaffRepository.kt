package com.soumit.technovision.data.repository

import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.soumit.technovision.data.model.StaffModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

interface StaffRepository {
    fun getStaffStream(): Flow<List<StaffModel>>
    fun getUsersMapStream(): Flow<Map<String, String>>
    suspend fun getUsersMap(): Result<Map<String, String>>
    suspend fun refreshStaff(): Result<Unit> = Result.success(Unit)
    suspend fun createStaff(fullName: String, email: String, password: String, phone: String, role: String): Result<String>
    suspend fun updateStaff(id: String, fullName: String, phone: String, role: String): Result<Unit>
    suspend fun deleteStaff(id: String): Result<Unit>
    fun clearCache() {}
}

class FirestoreStaffRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) : StaffRepository {

    companion object {
        private const val USERS_CACHE_TTL_MS = 30L * 60L * 1000L
        private val STAFF_ROLES_LOWER = setOf("faculty", "receptionist")
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fetchMutex = Mutex()

    private val _staffFlow = MutableStateFlow<List<StaffModel>>(emptyList())
    private val _usersMapFlow = MutableStateFlow<Map<String, String>>(emptyMap())

    @Volatile
    private var lastServerFetchMs: Long = 0L

    @Volatile
    private var hasLoadedOnce: Boolean = false

    private fun ensureLoadedAsync() {
        val now = System.currentTimeMillis()
        if (hasLoadedOnce && (now - lastServerFetchMs) < USERS_CACHE_TTL_MS) {
            return
        }
        scope.launch {
            loadUsersInternal(forceServer = false)
        }
    }

    private suspend fun loadUsersInternal(forceServer: Boolean): Result<Map<String, String>> = fetchMutex.withLock {
        val now = System.currentTimeMillis()
        if (!forceServer && hasLoadedOnce && (now - lastServerFetchMs) < USERS_CACHE_TTL_MS) {
            return@withLock Result.success(_usersMapFlow.value)
        }

        return@withLock try {
            // Seed instantly from Firestore local cache on cold start
            if (!hasLoadedOnce) {
                val cachedSnapshot = try {
                    firestore.collection("users").get(Source.CACHE).await()
                } catch (_: Exception) {
                    null
                }
                if (cachedSnapshot != null && !cachedSnapshot.isEmpty) {
                    applyDocuments(cachedSnapshot.documents)
                }
            }

            val isOnline = com.soumit.technovision.TechnoVisionApplication.instance
                ?.container?.networkMonitor?.isOnline?.value ?: true
            if (!isOnline && !forceServer) {
                return@withLock Result.success(_usersMapFlow.value)
            }

            // Fetch fresh list from server at most once per TTL (bounded so flaky networks don't stall mutex)
            val serverSnapshot = kotlinx.coroutines.withTimeout(5000L) {
                firestore.collection("users").get(Source.SERVER).await()
            }
            val map = applyDocuments(serverSnapshot.documents)
            lastServerFetchMs = System.currentTimeMillis()
            hasLoadedOnce = true
            Result.success(map)
        } catch (e: Exception) {
            if (hasLoadedOnce) {
                Result.success(_usersMapFlow.value)
            } else {
                Result.failure(e)
            }
        }
    }

    private fun applyDocuments(documents: List<DocumentSnapshot>): Map<String, String> {
        val staffList = mutableListOf<StaffModel>()
        val usersMap = mutableMapOf<String, String>()

        for (doc in documents) {
            val fullName = doc.getString("fullName")
                ?: doc.getString("name")
                ?: doc.getString("displayName")
                ?: ""
            val email = doc.getString("email") ?: ""
            val role = doc.getString("role") ?: ""
            val phone = doc.getString("phone") ?: ""
            val uid = doc.id

            if (fullName.isNotBlank()) {
                if (email.isNotBlank()) {
                    usersMap[email] = fullName
                    usersMap[email.lowercase()] = fullName
                }
                usersMap[uid] = fullName
                doc.getString("uid")?.takeIf { it.isNotBlank() }?.let { usersMap[it] = fullName }
                doc.getString("userId")?.takeIf { it.isNotBlank() }?.let { usersMap[it] = fullName }
            }

            if (role.trim().lowercase() in STAFF_ROLES_LOWER) {
                staffList.add(
                    StaffModel(
                        id = uid,
                        fullName = fullName,
                        email = email,
                        role = role,
                        phone = phone
                    )
                )
            }
        }

        _staffFlow.value = staffList.sortedBy { it.fullName.lowercase() }
        _usersMapFlow.value = usersMap
        hasLoadedOnce = true
        return usersMap
    }

    override fun getStaffStream(): Flow<List<StaffModel>> =
        _staffFlow.onStart { ensureLoadedAsync() }

    override fun getUsersMapStream(): Flow<Map<String, String>> =
        _usersMapFlow.onStart { ensureLoadedAsync() }

    override suspend fun getUsersMap(): Result<Map<String, String>> {
        val now = System.currentTimeMillis()
        if (hasLoadedOnce && (now - lastServerFetchMs) < USERS_CACHE_TTL_MS) {
            return Result.success(_usersMapFlow.value)
        }
        return loadUsersInternal(forceServer = false)
    }

    override suspend fun refreshStaff(): Result<Unit> {
        return loadUsersInternal(forceServer = true).map { }
    }

    override suspend fun createStaff(
        fullName: String,
        email: String,
        password: String,
        phone: String,
        role: String
    ): Result<String> {
        return try {
            val primaryApp = FirebaseApp.getInstance()
            val secondaryApp = try {
                FirebaseApp.getInstance("SecondaryStaffApp")
            } catch (_: Exception) {
                val context = primaryApp.applicationContext
                val builder = FirebaseOptions.Builder()
                    .setApiKey(primaryApp.options.apiKey)
                    .setApplicationId(primaryApp.options.applicationId)
                    .setProjectId(primaryApp.options.projectId)
                primaryApp.options.databaseUrl?.let { builder.setDatabaseUrl(it) }
                primaryApp.options.gcmSenderId?.let { builder.setGcmSenderId(it) }
                primaryApp.options.storageBucket?.let { builder.setStorageBucket(it) }
                FirebaseApp.initializeApp(context, builder.build(), "SecondaryStaffApp")
            }

            val secondaryAuth = FirebaseAuth.getInstance(secondaryApp)
            val authResult = secondaryAuth.createUserWithEmailAndPassword(email.trim(), password).await()
            val uid = authResult.user?.uid ?: throw IllegalStateException("Auth user ID could not be retrieved")

            val trimmedName = fullName.trim()
            val trimmedEmail = email.trim()
            val trimmedPhone = phone.trim()
            val trimmedRole = role.trim()

            val staffData = hashMapOf(
                "fullName" to trimmedName,
                "email" to trimmedEmail,
                "role" to trimmedRole,
                "phone" to trimmedPhone,
                "createdAt" to FieldValue.serverTimestamp()
            )

            try {
                firestore.collection("users").document(uid).set(staffData).await()
                secondaryAuth.signOut()

                val newStaff = StaffModel(
                    id = uid,
                    fullName = trimmedName,
                    email = trimmedEmail,
                    role = trimmedRole,
                    phone = trimmedPhone
                )
                if (trimmedRole.lowercase() in STAFF_ROLES_LOWER) {
                    _staffFlow.value = (_staffFlow.value.filter { it.id != uid } + newStaff)
                        .sortedBy { it.fullName.lowercase() }
                }
                val updatedMap = _usersMapFlow.value.toMutableMap()
                updatedMap[uid] = trimmedName
                if (trimmedEmail.isNotBlank()) {
                    updatedMap[trimmedEmail] = trimmedName
                    updatedMap[trimmedEmail.lowercase()] = trimmedName
                }
                _usersMapFlow.value = updatedMap

                Result.success(uid)
            } catch (e: Exception) {
                try {
                    secondaryAuth.currentUser?.delete()?.await()
                } catch (_: Exception) {}
                secondaryAuth.signOut()
                Result.failure(e)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateStaff(id: String, fullName: String, phone: String, role: String): Result<Unit> {
        return try {
            val trimmedName = fullName.trim()
            val trimmedPhone = phone.trim()
            val trimmedRole = role.trim()
            val updates = mapOf(
                "fullName" to trimmedName,
                "phone" to trimmedPhone,
                "role" to trimmedRole
            )
            firestore.collection("users").document(id).update(updates).await()

            val existing = _staffFlow.value.find { it.id == id }
            if (trimmedRole.lowercase() in STAFF_ROLES_LOWER) {
                val updatedModel = (existing ?: StaffModel(id = id)).copy(
                    fullName = trimmedName,
                    phone = trimmedPhone,
                    role = trimmedRole
                )
                _staffFlow.value = (_staffFlow.value.filter { it.id != id } + updatedModel)
                    .sortedBy { it.fullName.lowercase() }
            } else {
                _staffFlow.value = _staffFlow.value.filter { it.id != id }
            }

            val updatedMap = _usersMapFlow.value.toMutableMap()
            updatedMap[id] = trimmedName
            existing?.email?.takeIf { it.isNotBlank() }?.let { email ->
                updatedMap[email] = trimmedName
                updatedMap[email.lowercase()] = trimmedName
            }
            _usersMapFlow.value = updatedMap

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteStaff(id: String): Result<Unit> {
        return try {
            firestore.collection("users").document(id).delete().await()
            val removed = _staffFlow.value.find { it.id == id }
            _staffFlow.value = _staffFlow.value.filter { it.id != id }
            val updatedMap = _usersMapFlow.value.toMutableMap()
            updatedMap.remove(id)
            removed?.email?.takeIf { it.isNotBlank() }?.let { email ->
                updatedMap.remove(email)
                updatedMap.remove(email.lowercase())
            }
            _usersMapFlow.value = updatedMap
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun clearCache() {
        lastServerFetchMs = 0L
        hasLoadedOnce = false
        _staffFlow.value = emptyList()
        _usersMapFlow.value = emptyMap()
    }
}
