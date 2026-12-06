package com.chat.ketukprojectmap.ui.screens.profile

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chat.ketukprojectmap.KetukApplication
import com.chat.ketukprojectmap.data.dummy.DummyData
import com.chat.ketukprojectmap.data.local.entity.ElderEntity
import com.chat.ketukprojectmap.data.local.entity.GuardianEntity
import com.chat.ketukprojectmap.data.repository.AuthRepository
import com.chat.ketukprojectmap.data.sync.SyncDisplayStatus
import com.chat.ketukprojectmap.data.sync.SyncUiState
import com.chat.ketukprojectmap.ui.components.TimeFormatUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUiState(
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val fullName: String = DummyData.defaultWaliName,
    val email: String = DummyData.demoAccounts.first().email,
    val phone: String = "+62 812 3456 7890",
    val roleLabel: String = DummyData.demoAccounts.first().roleLabel,
    val activeElder: ElderEntity? = null,
    val activeGuardian: GuardianEntity? = null,
    val lastSyncedLabel: String = "Belum pernah"
)

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val isDemo = com.chat.ketukprojectmap.BuildConfig.DEMO_MODE
    private val authRepository = AuthRepository()
    private val ketukRepository = (application as? KetukApplication)?.appContainer?.repository

    private val _isLoggingOut = MutableStateFlow(false)
    val isLoggingOut: StateFlow<Boolean> = _isLoggingOut.asStateFlow()

    private val _uiState = MutableStateFlow(
        ProfileUiState(isLoading = !isDemo && ketukRepository != null)
    )
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    val syncUiState: StateFlow<SyncUiState> =
        if (!isDemo && ketukRepository != null) {
            ketukRepository.syncUiState
        } else {
            MutableStateFlow(SyncUiState(isOnline = true, status = SyncDisplayStatus.SYNCED)).asStateFlow()
        }

    private var currentUserId: String? = null
    private var currentRoleDbValue: String? = null

    init {
        if (!isDemo && ketukRepository != null) {
            observeProfileData()
        }
    }

    private fun observeProfileData() {
        val repo = ketukRepository ?: return
        viewModelScope.launch {
            val prefsFlow = repo.userPreferencesFlow
            val profileFlow = prefsFlow.flatMapLatest { prefs ->
                currentUserId = prefs.userId
                currentRoleDbValue = prefs.userRole
                val uid = prefs.userId
                if (uid.isNullOrBlank()) flowOf(null) else repo.observeProfile(uid)
            }
            val activeElderFlow = combine(prefsFlow, repo.observeElders()) { prefs, elders ->
                elders.firstOrNull { it.id == prefs.activeElderId } ?: elders.firstOrNull()
            }
            val activeGuardianFlow = activeElderFlow.flatMapLatest { elder ->
                if (elder == null) flowOf(emptyList()) else repo.observeGuardians(elder.id)
            }

            combine(prefsFlow, profileFlow, activeElderFlow, activeGuardianFlow) { prefs, profile, elder, guardians ->
                val roleValue = profile?.role ?: prefs.userRole
                val roleDisplay = when (roleValue) {
                    "wali" -> "Wali (Keluarga)"
                    "oma_opa" -> "Oma/Opa"
                    "penjaga" -> "Penjaga Terdekat"
                    else -> "Pengguna Ketuk"
                }
                ProfileUiState(
                    isLoading = false,
                    isSaving = _uiState.value.isSaving,
                    errorMessage = _uiState.value.errorMessage,
                    fullName = profile?.fullName?.ifBlank { null }
                        ?: prefs.userName?.ifBlank { null }
                        ?: "Pengguna Ketuk",
                    email = profile?.email?.ifBlank { null }
                        ?: prefs.userEmail?.ifBlank { null }
                        ?: "-",
                    phone = profile?.phone?.ifBlank { null } ?: "-",
                    roleLabel = roleDisplay,
                    activeElder = elder,
                    activeGuardian = guardians.firstOrNull { it.isActive } ?: guardians.firstOrNull(),
                    lastSyncedLabel = TimeFormatUtils.formatTimestamp(prefs.lastSyncedAt)
                )
            }.collect { next ->
                _uiState.value = next
            }
        }
    }

    fun updateProfile(fullName: String, phone: String, onDone: (String) -> Unit = {}) {
        val repo = ketukRepository ?: return
        val uid = currentUserId ?: return
        if (_uiState.value.isSaving) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            try {
                repo.saveProfile(
                    id = uid,
                    fullName = fullName.trim(),
                    phone = phone.trim(),
                    email = _uiState.value.email.takeIf { it != "-" },
                    role = currentRoleDbValue
                )
                _uiState.update { it.copy(isSaving = false) }
                onDone("Profil diperbarui & dijadwalkan sinkronisasi")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = e.localizedMessage ?: "Gagal memperbarui profil"
                    )
                }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun logout(onDone: () -> Unit) {
        if (_isLoggingOut.value) return // Cegah double-click

        viewModelScope.launch {
            _isLoggingOut.value = true
            try {
                authRepository.signOut()
                if (!isDemo) {
                    ketukRepository?.clearLocalDataOnLogout()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Tetap bersihkan cache lokal & lanjut logout walau jaringan offline
                if (!isDemo) {
                    runCatching { ketukRepository?.clearLocalDataOnLogout() }
                }
            } finally {
                _isLoggingOut.value = false
                onDone()
            }
        }
    }
}
