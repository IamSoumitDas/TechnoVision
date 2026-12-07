package com.soumit.technovision.ui.screens.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soumit.technovision.data.local.SettingsPreferences
import com.soumit.technovision.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PortalDashboardUiState(
    val userName: String = "User",
    val userEmail: String = "",
    val showEmailSubtitle: Boolean = false,
    val isLoading: Boolean = true
)

@HiltViewModel
class PortalDashboardViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val settingsPreferences: SettingsPreferences? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        PortalDashboardUiState(
            userEmail = authRepository.currentUser?.email.orEmpty()
        )
    )
    val uiState: StateFlow<PortalDashboardUiState> = _uiState.asStateFlow()

    init {
        loadUserName()
        observeSettings()
    }

    private fun loadUserName() {
        viewModelScope.launch {
            val result = authRepository.getCurrentUserName()
            val name = result.getOrDefault("User")
            val email = authRepository.currentUser?.email.orEmpty()
            _uiState.update {
                it.copy(
                    userName = name,
                    userEmail = email.ifBlank { it.userEmail },
                    isLoading = false
                )
            }
        }
    }

    private fun observeSettings() {
        val prefs = settingsPreferences ?: return
        viewModelScope.launch {
            prefs.showEmailInDashboard.collect { showEmail ->
                _uiState.update { it.copy(showEmailSubtitle = showEmail) }
            }
        }
    }
}
