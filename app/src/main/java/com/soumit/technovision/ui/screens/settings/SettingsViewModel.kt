package com.soumit.technovision.ui.screens.settings

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soumit.technovision.data.local.DeltaSyncManager
import com.soumit.technovision.data.local.LocalDatabase
import com.soumit.technovision.data.local.SettingsPreferences
import com.soumit.technovision.data.local.ThemeMode
import com.soumit.technovision.data.repository.AuthRepository
import com.soumit.technovision.util.NetworkMonitor
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val userName: String = "User",
    val userEmail: String = "",
    val userRole: String = "",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val showEmailInDashboard: Boolean = true,
    val showBirthdayMonthView: Boolean = false,
    val supportsDynamicColor: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
    val isOnline: Boolean = true,
    val isSyncing: Boolean = false,
    val pendingSyncCount: Int = 0,
    val lastSyncedMillis: Long? = null,
    val currentVersionName: String = "1.0.0",
    val currentVersionCode: Long = 1L,
    val userMessage: String? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val settingsPreferences: SettingsPreferences,
    private val deltaSyncManager: DeltaSyncManager,
    private val localDatabase: LocalDatabase,
    private val networkMonitor: NetworkMonitor,
    @ApplicationContext private val context: Context,
    private val staffRepository: com.soumit.technovision.data.repository.StaffRepository? = null,
    private val auditLogRepository: com.soumit.technovision.data.repository.AuditLogRepository? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        loadVersionInfo()
        loadUserProfile()
        observeFlows()
    }

    private fun loadVersionInfo() {
        runCatching {
            val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            val versionName = packageInfo.versionName ?: "1.0.0"
            val versionCode = PackageInfoCompat.getLongVersionCode(packageInfo)
            _uiState.update {
                it.copy(
                    currentVersionName = versionName,
                    currentVersionCode = versionCode
                )
            }
        }
    }

    private fun loadUserProfile() {
        val currentUser = authRepository.currentUser
        val email = currentUser?.email.orEmpty()
        val fallbackName = currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "User"
        _uiState.update { it.copy(userEmail = email, userName = fallbackName) }

        viewModelScope.launch {
            val name = authRepository.getCurrentUserName().getOrDefault(fallbackName)
            val role = currentUser?.uid?.let { uid ->
                authRepository.getUserRole(uid).getOrDefault("")
            }.orEmpty()
            _uiState.update {
                it.copy(
                    userName = name,
                    userRole = role
                )
            }
        }
    }

    private fun observeFlows() {
        viewModelScope.launch {
            settingsPreferences.themeMode.collect { mode ->
                _uiState.update { it.copy(themeMode = mode) }
            }
        }
        viewModelScope.launch {
            settingsPreferences.dynamicColor.collect { enabled ->
                _uiState.update { it.copy(dynamicColor = enabled) }
            }
        }
        viewModelScope.launch {
            settingsPreferences.showEmailInDashboard.collect { enabled ->
                _uiState.update { it.copy(showEmailInDashboard = enabled) }
            }
        }
        viewModelScope.launch {
            settingsPreferences.showBirthdayMonthView.collect { enabled ->
                _uiState.update { it.copy(showBirthdayMonthView = enabled) }
            }
        }
        viewModelScope.launch {
            networkMonitor.isOnline.collect { online ->
                _uiState.update { it.copy(isOnline = online) }
            }
        }
        viewModelScope.launch {
            localDatabase.syncQueueDao.getPendingItemsFlow().collect { pending ->
                _uiState.update { it.copy(pendingSyncCount = pending.size) }
            }
        }
        viewModelScope.launch {
            localDatabase.latestSyncTimeFlow.collect { latest ->
                _uiState.update { it.copy(lastSyncedMillis = latest) }
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        settingsPreferences.setThemeMode(mode)
    }

    fun setDynamicColor(enabled: Boolean) {
        settingsPreferences.setDynamicColor(enabled)
    }

    fun setShowEmailInDashboard(enabled: Boolean) {
        settingsPreferences.setShowEmailInDashboard(enabled)
    }

    fun setShowBirthdayMonthView(enabled: Boolean) {
        settingsPreferences.setShowBirthdayMonthView(enabled)
    }

    fun syncNow() {
        if (!_uiState.value.isOnline) {
            _uiState.update { it.copy(errorMessage = "Connect to the internet to sync data.") }
            return
        }
        if (_uiState.value.isSyncing) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, errorMessage = null, userMessage = null) }
            val results = listOf(
                deltaSyncManager.flushOfflineSyncQueue(),
                deltaSyncManager.syncStudents(force = true),
                deltaSyncManager.syncFees(force = true),
                deltaSyncManager.syncAttendance(force = true),
                deltaSyncManager.syncTeacherAttendance(force = true),
                deltaSyncManager.syncEnquiries(force = true),
                deltaSyncManager.syncCallLogs(force = true)
            )

            val firstFailure = results.firstOrNull { it.isFailure }?.exceptionOrNull()
            _uiState.update {
                if (firstFailure == null) {
                    it.copy(isSyncing = false, userMessage = "All records synced")
                } else {
                    it.copy(
                        isSyncing = false,
                        errorMessage = firstFailure.localizedMessage ?: "Some records failed to sync"
                    )
                }
            }
        }
    }

    fun signOut(onSignedOut: () -> Unit) {
        deltaSyncManager.stopLiveDeltaSync()
        staffRepository?.clearCache()
        auditLogRepository?.clearCache()
        authRepository.signOut()
        onSignedOut()
    }

    fun clearMessages() {
        _uiState.update { it.copy(userMessage = null, errorMessage = null) }
    }
}
