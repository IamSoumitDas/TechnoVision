package com.soumit.technovision

import android.app.Application
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.soumit.technovision.data.local.DeltaSyncManager
import com.soumit.technovision.data.local.LocalDatabase
import com.soumit.technovision.data.repository.AttendanceRepository
import com.soumit.technovision.data.repository.AuditLogRepository
import com.soumit.technovision.data.repository.AuthRepository
import com.soumit.technovision.data.repository.FeeRepository
import com.soumit.technovision.data.repository.StaffRepository
import com.soumit.technovision.data.repository.StudentRepository
import com.soumit.technovision.data.worker.DeltaSyncWorker
import com.soumit.technovision.di.AppContainer
import com.soumit.technovision.domain.usecase.CalculateBillingDuesUseCase
import com.soumit.technovision.util.NetworkMonitor
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class TechnoVisionApplication : Application() {

    @Inject lateinit var localDatabase: LocalDatabase
    @Inject lateinit var deltaSyncManager: DeltaSyncManager
    @Inject lateinit var networkMonitor: NetworkMonitor
    @Inject lateinit var authRepository: AuthRepository
    @Inject lateinit var studentRepository: StudentRepository
    @Inject lateinit var attendanceRepository: AttendanceRepository
    @Inject lateinit var feeRepository: FeeRepository
    @Inject lateinit var staffRepository: StaffRepository
    @Inject lateinit var auditLogRepository: AuditLogRepository
    @Inject lateinit var calculateBillingDuesUseCase: CalculateBillingDuesUseCase

    private val appScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    val container: AppContainer by lazy {
        object : AppContainer {
            override val localDatabase: LocalDatabase get() = this@TechnoVisionApplication.localDatabase
            override val deltaSyncManager: DeltaSyncManager get() = this@TechnoVisionApplication.deltaSyncManager
            override val networkMonitor: NetworkMonitor get() = this@TechnoVisionApplication.networkMonitor
            override val authRepository: AuthRepository get() = this@TechnoVisionApplication.authRepository
            override val studentRepository: StudentRepository get() = this@TechnoVisionApplication.studentRepository
            override val attendanceRepository: AttendanceRepository get() = this@TechnoVisionApplication.attendanceRepository
            override val feeRepository: FeeRepository get() = this@TechnoVisionApplication.feeRepository
            override val staffRepository: StaffRepository get() = this@TechnoVisionApplication.staffRepository
            override val auditLogRepository: AuditLogRepository get() = this@TechnoVisionApplication.auditLogRepository
            override val calculateBillingDuesUseCase: CalculateBillingDuesUseCase
                get() = this@TechnoVisionApplication.calculateBillingDuesUseCase
        }
    }

    override fun onCreate() {
        try {
            val settings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(
                    PersistentCacheSettings.newBuilder()
                        .setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                        .build()
                )
                .build()
            FirebaseFirestore.getInstance().firestoreSettings = settings
        } catch (_: Exception) {
            // In case firestore settings were already set or during tests
        }

        super.onCreate()
        instance = this

        // Pre-warm the single Hilt repository caches and start live delta sync only when signed in
        appScope.launch {
            try {
                studentRepository.prewarm()
                feeRepository.prewarm()
                attendanceRepository.prewarm()

                if (authRepository.currentUser != null) {
                    deltaSyncManager.startLiveDeltaSync(appScope)
                }

                // Schedule background offline-queue flush & stale catch-up check via WorkManager
                DeltaSyncWorker.schedulePeriodicSync(this@TechnoVisionApplication)

                // Automatically flush offline sync queue when network becomes available
                launch {
                    networkMonitor.isOnline.collect { isOnline ->
                        if (isOnline && authRepository.currentUser != null) {
                            try {
                                deltaSyncManager.flushOfflineSyncQueue()
                            } catch (_: Exception) {
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Offline or sync error handled gracefully
            }
        }
    }

    companion object {
        var instance: TechnoVisionApplication? = null
            private set
    }
}
