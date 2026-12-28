package com.soumit.technovision.data.repository

import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.soumit.technovision.data.model.StaffModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

interface StaffRepository {
    fun getStaffStream(): Flow<List<StaffModel>>
    fun getUsersMapStream(): Flow<Map<String, String>>
    suspend fun getUsersMap(): Result<Map<String, String>>
    suspend fun refreshStaff(): Result<Unit> = Result.success(Unit)
    suspend fun createStaff(fullName: String, email: String, password: String, role: String): Result<String>
    suspend fun updateStaff(id: String, fullName: String, role: String): Result<Unit>
    suspend fun deleteStaff(id: String): Result<Unit>
    fun clearCache() {}
}

class FirestoreStaffRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) : StaffRepository {

    companion object {
        private const val USERS_CACHE_TTL_MS = 2L * 60L * 1000L
        private val STAFF_ROLES_LOWER = setOf("owner", "faculty", "receptionist")
        private val secondaryAppLock = Any()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fetchMutex = Mutex()
    private val stateLock = Any()

    private val _staffFlow = MutableStateFlow<List<StaffModel>>(emptyList())
    private val _usersMapFlow = MutableStateFlow<Map<String, String>>(emptyMap())

    @Volatile
    private var lastServerFetchMs: Long = 0L

    @Volatile
    private var hasLoadedOnce: Boolean = false

    @Volatile
    private var cacheGeneration: Long = 0L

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
        val startGen = synchronized(stateLock) { cacheGeneration }

        return@withLock try {
            // Seed instantly from Firestore local cache on cold start
            if (!hasLoadedOnce) {
                val cachedSnapshot = try {
                    firestore.collection("users").get(Source.CACHE).await()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                if (cachedSnapshot != null && !cachedSnapshot.isEmpty) {
                    applyDocuments(cachedSnapshot.documents, expectedGeneration = startGen)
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
            val map = applyDocuments(serverSnapshot.documents, expectedGeneration = startGen)
            synchronized(stateLock) {
                if (cacheGeneration == startGen) {
                    lastServerFetchMs = System.currentTimeMillis()
                    hasLoadedOnce = true
                }
            }
            Result.success(map)
        } catch (e: TimeoutCancellationException) {
            if (hasLoadedOnce) {
                Result.success(_usersMapFlow.value)
            } else {
                Result.failure(e)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (hasLoadedOnce) {
                Result.success(_usersMapFlow.value)
            } else {
                Result.failure(e)
            }
        }
    }

    private fun applyDocuments(documents: List<DocumentSnapshot>, expectedGeneration: Long): Map<String, String> {
        val staffList = mutableListOf<StaffModel>()
        val usersMap = mutableMapOf<String, String>()

        for (doc in documents) {
            val fullName = doc.getString("fullName")
                ?: doc.getString("name")
                ?: doc.getString("displayName")
                ?: ""
            val email = doc.getString("email") ?: ""
            val role = doc.getString("role") ?: ""
            val status = doc.getString("status")?.trim()?.uppercase().orEmpty()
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

            if (status != "TERMINATED" && role.trim().lowercase() in STAFF_ROLES_LOWER) {
                staffList.add(
                    StaffModel(
                        id = uid,
                        fullName = fullName,
                        email = email,
                        role = role
                    )
                )
            }
        }

        synchronized(stateLock) {
            if (cacheGeneration != expectedGeneration) return _usersMapFlow.value
            _staffFlow.value = staffList.sortedBy { it.fullName.lowercase() }
            _usersMapFlow.value = usersMap
            hasLoadedOnce = true
        }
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
        role: String
    ): Result<String> {
        val startGen = synchronized(stateLock) { cacheGeneration }
        return try {
            val secondaryApp = synchronized(secondaryAppLock) {
                val primaryApp = FirebaseApp.getInstance()
                try {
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
            }

            val secondaryAuth = FirebaseAuth.getInstance(secondaryApp)
            val authResult = secondaryAuth.createUserWithEmailAndPassword(email.trim(), password).await()
            val uid = authResult.user?.uid ?: throw IllegalStateException("Auth user ID could not be retrieved")

            val trimmedName = fullName.trim()
            val trimmedEmail = email.trim()
            val trimmedRole = role.trim()

            val staffData = hashMapOf(
                "fullName" to trimmedName,
                "email" to trimmedEmail,
                "role" to trimmedRole,
                "createdAt" to FieldValue.serverTimestamp()
            )

            try {
                firestore.collection("users").document(uid).set(staffData).await()
                secondaryAuth.signOut()

                val newStaff = StaffModel(
                    id = uid,
                    fullName = trimmedName,
                    email = trimmedEmail,
                    role = trimmedRole
                )
                synchronized(stateLock) {
                    if (cacheGeneration == startGen) {
                        if (trimmedRole.lowercase() in STAFF_ROLES_LOWER) {
                            _staffFlow.update { current ->
                                (current.filter { it.id != uid } + newStaff).sortedBy { it.fullName.lowercase() }
                            }
                        }
                        _usersMapFlow.update { current ->
                            current.toMutableMap().apply {
                                put(uid, trimmedName)
                                if (trimmedEmail.isNotBlank()) {
                                    put(trimmedEmail, trimmedName)
                                    put(trimmedEmail.lowercase(), trimmedName)
                                }
                            }
                        }
                    }
                }

                Result.success(uid)
            } catch (e: CancellationException) {
                secondaryAuth.signOut()
                throw e
            } catch (e: Exception) {
                try {
                    secondaryAuth.currentUser?.delete()?.await()
                } catch (_: Exception) {}
                secondaryAuth.signOut()
                Result.failure(e)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateStaff(id: String, fullName: String, role: String): Result<Unit> {
        val startGen = synchronized(stateLock) { cacheGeneration }
        return try {
            val trimmedName = fullName.trim()
            val trimmedRole = role.trim()
            val updates = mapOf(
                "fullName" to trimmedName,
                "role" to trimmedRole
            )
            firestore.collection("users").document(id).update(updates).await()

            synchronized(stateLock) {
                if (cacheGeneration == startGen) {
                    val existing = _staffFlow.value.find { it.id == id }
                    if (trimmedRole.lowercase() in STAFF_ROLES_LOWER) {
                        val updatedModel = (existing ?: StaffModel(id = id)).copy(
                            fullName = trimmedName,
                            role = trimmedRole
                        )
                        _staffFlow.update { current ->
                            (current.filter { it.id != id } + updatedModel).sortedBy { it.fullName.lowercase() }
                        }
                    } else {
                        _staffFlow.update { current -> current.filter { it.id != id } }
                    }

                    _usersMapFlow.update { current ->
                        current.toMutableMap().apply {
                            put(id, trimmedName)
                            existing?.email?.takeIf { it.isNotBlank() }?.let { email ->
                                put(email, trimmedName)
                                put(email.lowercase(), trimmedName)
                            }
                        }
                    }
                }
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteStaff(id: String): Result<Unit> {
        val startGen = synchronized(stateLock) { cacheGeneration }
        return try {
            firestore.collection("users").document(id)
                .update(
                    mapOf(
                        "status" to "TERMINATED",
                        "terminatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                    )
                )
                .await()
            synchronized(stateLock) {
                if (cacheGeneration == startGen) {
                    _staffFlow.update { current -> current.filter { it.id != id } }
                    // Keep terminated user in _usersMapFlow so audit logs (e.g. STAFF_DEL) still resolve their name.
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun clearCache() {
        synchronized(stateLock) {
            cacheGeneration++
            lastServerFetchMs = 0L
            hasLoadedOnce = false
            _staffFlow.value = emptyList()
            _usersMapFlow.value = emptyMap()
        }
    }
}
