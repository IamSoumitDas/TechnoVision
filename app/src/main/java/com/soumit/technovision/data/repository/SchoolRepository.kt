package com.soumit.technovision.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.soumit.technovision.data.local.room.SchoolDao
import com.soumit.technovision.data.local.room.SchoolEntity
import com.soumit.technovision.data.model.SchoolModel
import com.soumit.technovision.data.model.SessionCycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

interface SchoolRepository {
    /** All schools (active and inactive), for resolving historical student records. */
    val allSchoolsFlow: StateFlow<List<SchoolModel>>

    /** Active schools only, for Add/Edit dropdowns and session-end screens. */
    val schoolsFlow: StateFlow<List<SchoolModel>>

    /** O(1) lookup map from schoolId -> SchoolModel (includes inactive schools). */
    val schoolsByIdFlow: StateFlow<Map<String, SchoolModel>>

    fun resolveSchool(schoolId: String): SchoolModel?
    fun resolveSchoolName(schoolId: String): String
    suspend fun refresh(): Result<Unit>
    fun release() {}
}

class FirestoreSchoolRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val schoolDao: SchoolDao
) : SchoolRepository {

    private val repositoryScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        if (firebaseAuth.currentUser != null) {
            repositoryScope.launch { refresh() }
        }
    }

    private val _allSchoolsFlow = MutableStateFlow<List<SchoolModel>>(emptyList())
    override val allSchoolsFlow: StateFlow<List<SchoolModel>> = _allSchoolsFlow.asStateFlow()

    override val schoolsFlow: StateFlow<List<SchoolModel>> = _allSchoolsFlow
        .map { list -> list.filter { it.isActive } }
        .stateIn(repositoryScope, SharingStarted.Eagerly, emptyList())

    override val schoolsByIdFlow: StateFlow<Map<String, SchoolModel>> = _allSchoolsFlow
        .map { list -> list.associateBy { it.id } }
        .stateIn(repositoryScope, SharingStarted.Eagerly, emptyMap())

    init {
        repositoryScope.launch {
            schoolDao.getAllSchoolsFlow().collect { entities ->
                _allSchoolsFlow.value = entities.map { it.toModel() }
            }
        }
        auth.addAuthStateListener(authStateListener)
        if (auth.currentUser != null) {
            repositoryScope.launch { refresh() }
        }
    }

    override fun release() {
        auth.removeAuthStateListener(authStateListener)
        repositoryScope.cancel()
    }

    override fun resolveSchool(schoolId: String): SchoolModel? =
        schoolsByIdFlow.value[schoolId.trim()]

    override fun resolveSchoolName(schoolId: String): String =
        resolveSchool(schoolId)?.name.orEmpty()

    override suspend fun refresh(): Result<Unit> {
        return try {
            val snapshot = firestore.collection("schools").get(Source.SERVER).await()
            val now = System.currentTimeMillis()
            val entities = snapshot.documents
                .filter { it.getBoolean("isDeleted") != true }
                .map { it.toSchoolEntity(now) }
            schoolDao.replaceAll(entities)
            android.util.Log.d("SchoolRepository", "Synced ${entities.size} schools from Firestore")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("SchoolRepository", "Failed to sync schools from Firestore", e)
            Result.failure(e)
        }
    }

    private fun DocumentSnapshot.toSchoolEntity(fallbackUpdatedAt: Long): SchoolEntity {
        val rawUpdatedAt = get("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val updatedAtMillis = when (rawUpdatedAt) {
            is com.google.firebase.Timestamp -> rawUpdatedAt.toDate().time
            is Number -> rawUpdatedAt.toLong()
            else -> fallbackUpdatedAt
        }
        return SchoolEntity(
            id = id,
            name = getString("name") ?: "",
            board = getString("board") ?: "",
            sessionCycle = getString("sessionCycle") ?: SessionCycle.APR_MAR.name,
            currentSessionYear = getString("currentSessionYear") ?: "",
            isActive = if (getBoolean("isActive") == false) 0 else 1,
            updatedAt = updatedAtMillis
        )
    }

    private fun SchoolEntity.toModel(): SchoolModel = SchoolModel(
        id = id,
        name = name,
        board = board,
        sessionCycle = sessionCycle,
        currentSessionYear = currentSessionYear,
        isActive = isActive != 0,
        updatedAt = updatedAt
    )
}
