package com.chat.ketukprojectmap.ui.screens.walisetup

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chat.ketukprojectmap.KetukApplication
import com.chat.ketukprojectmap.data.local.entity.CircleMemberEntity
import com.chat.ketukprojectmap.data.local.entity.ElderEntity
import com.chat.ketukprojectmap.data.local.entity.GuardianEntity
import com.chat.ketukprojectmap.data.local.entity.UserProfileEntity
import com.chat.ketukprojectmap.data.remote.dto.TimestampMapper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WaliSetupUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val userId: String? = null,
    val userProfile: UserProfileEntity? = null,
    val waliDisplayName: String = "",
    val activeElder: ElderEntity? = null,
    val circleMembers: List<CircleMemberEntity> = emptyList(),
    val guardians: List<GuardianEntity> = emptyList(),
    val pairingCode: String? = null,
    val pairingExpiresAtMillis: Long = 0L,
    val isGeneratingPairingCode: Boolean = false,
    val pairingError: String? = null,
    val isPairingClaimed: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class WaliSetupViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val appContainer = (application as? KetukApplication)?.appContainer
    private val repository = appContainer?.repository
    private val networkMonitor = appContainer?.networkMonitor

    private val _uiState = MutableStateFlow(
        WaliSetupUiState(isLoading = !com.chat.ketukprojectmap.BuildConfig.DEMO_MODE && repository != null)
    )
    val uiState: StateFlow<WaliSetupUiState> = _uiState.asStateFlow()

    init {
        if (!com.chat.ketukprojectmap.BuildConfig.DEMO_MODE && repository != null) {
            observeSetupData()
        }
    }

    private fun observeSetupData() {
        val repo = repository ?: return
        viewModelScope.launch {
            val prefsFlow = repo.userPreferencesFlow
            val profileFlow = prefsFlow.flatMapLatest { prefs ->
                val uid = prefs.userId
                if (uid.isNullOrBlank()) flowOf(null) else repo.observeProfile(uid)
            }
            val activeElderFlow = combine(prefsFlow, repo.observeElders()) { prefs, elders ->
                elders.firstOrNull { it.id == prefs.activeElderId } ?: elders.firstOrNull()
            }
            val circleFlow = activeElderFlow.flatMapLatest { elder ->
                if (elder == null) flowOf(emptyList()) else repo.observeCircleMembers(elder.id)
            }
            val guardiansFlow = activeElderFlow.flatMapLatest { elder ->
                if (elder == null) flowOf(emptyList()) else repo.observeGuardians(elder.id)
            }

            combine(
                prefsFlow,
                profileFlow,
                activeElderFlow,
                circleFlow,
                guardiansFlow
            ) { prefs, profile, elder, circle, guardians ->
                val waliName = profile?.fullName?.ifBlank { null }
                    ?: prefs.userName?.ifBlank { null }
                    ?: ""
                _uiState.value.copy(
                    isLoading = false,
                    userId = prefs.userId,
                    userProfile = profile,
                    waliDisplayName = waliName,
                    activeElder = elder,
                    circleMembers = circle,
                    guardians = guardians
                )
            }.collect { nextState ->
                _uiState.value = nextState
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun saveElderDetails(
        waliName: String,
        callName: String,
        elderFullName: String,
        age: Int,
        address: String = "",
        onSuccess: () -> Unit
    ) {
        val repo = repository ?: run {
            onSuccess()
            return
        }
        if (_uiState.value.isSaving) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            try {
                val prefs = repo.getCachedUserPreferences()
                val userId = prefs.userId
                if (userId.isNullOrBlank()) {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = "Sesi akun tidak ditemukan. Silakan masuk kembali."
                        )
                    }
                    return@launch
                }

                // 1. Update profil Wali di Room + DataStore (auto-sync)
                val profile = repo.saveProfile(
                    id = userId,
                    fullName = waliName.trim(),
                    email = prefs.userEmail,
                    role = prefs.userRole ?: "wali"
                )

                // 2. Create atau Update Elder di Room (otomatis set activeElderId & enqueue sync)
                val existingElder = _uiState.value.activeElder
                val elder = repo.createOrUpdateElder(
                    id = existingElder?.id,
                    waliId = userId,
                    callName = callName,
                    fullName = elderFullName,
                    age = age,
                    address = address.ifBlank { existingElder?.address.orEmpty() }
                )

                // 3. Pastikan Wali terdaftar sebagai Ketua Circle pertama
                val currentMembers = repo.observeCircleMembers(elder.id).first()
                val existingLeader = currentMembers.firstOrNull { it.isLeader }
                if (existingLeader == null) {
                    repo.addCircleMember(
                        elderId = elder.id,
                        name = "${waliName.trim()} (Wali)",
                        relation = "Ketua",
                        phone = profile.phone.orEmpty(),
                        isLeader = true,
                        userId = userId
                    )
                } else {
                    repo.updateCircleMember(
                        id = existingLeader.id,
                        name = "${waliName.trim()} (Wali)",
                        relation = "Ketua",
                        phone = profile.phone ?: existingLeader.phone,
                        isLeader = true
                    )
                }

                _uiState.update { it.copy(isSaving = false) }
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = e.localizedMessage ?: "Gagal menyimpan detail Oma/Opa"
                    )
                }
            }
        }
    }

    // ===== Circle Keluarga Full CRUD =====

    fun addCircleMember(name: String, relation: String, phone: String, onDone: (String) -> Unit = {}) {
        val repo = repository ?: return
        val elderId = _uiState.value.activeElder?.id ?: run {
            _uiState.update { it.copy(errorMessage = "Data Oma/Opa belum tersedia") }
            return
        }
        viewModelScope.launch {
            try {
                repo.addCircleMember(
                    elderId = elderId,
                    name = name,
                    relation = relation.ifBlank { "Anggota" },
                    phone = phone,
                    isLeader = false
                )
                onDone("Anggota ${name.trim()} ditambahkan ke Circle")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Gagal menambah anggota") }
            }
        }
    }

    fun updateCircleMember(
        id: String,
        name: String,
        relation: String,
        phone: String,
        onDone: (String) -> Unit = {}
    ) {
        val repo = repository ?: return
        viewModelScope.launch {
            try {
                repo.updateCircleMember(
                    id = id,
                    name = name,
                    relation = relation.ifBlank { "Anggota" },
                    phone = phone,
                    isLeader = false
                )
                onDone("Data ${name.trim()} diperbarui")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Gagal memperbarui anggota") }
            }
        }
    }

    fun deleteCircleMember(memberId: String, memberName: String, onDone: (String) -> Unit = {}) {
        val repo = repository ?: return
        viewModelScope.launch {
            try {
                repo.deleteCircleMember(memberId)
                onDone("$memberName dihapus dari Circle")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Gagal menghapus anggota") }
            }
        }
    }

    // ===== Penjaga Terdekat Full CRUD =====

    fun addGuardian(
        name: String,
        phone: String,
        distanceMeters: Int,
        email: String? = null,
        onDone: (String) -> Unit = {}
    ) {
        val repo = repository ?: return
        val elderId = _uiState.value.activeElder?.id ?: run {
            _uiState.update { it.copy(errorMessage = "Data Oma/Opa belum tersedia") }
            return
        }
        viewModelScope.launch {
            try {
                val makeActive = _uiState.value.guardians.none { it.isActive }
                repo.upsertGuardian(
                    elderId = elderId,
                    name = name,
                    phone = phone,
                    email = email,
                    distanceMeters = distanceMeters,
                    isActive = makeActive
                )
                onDone("Penjaga ${name.trim()} ditambahkan")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Gagal menambah penjaga") }
            }
        }
    }

    fun updateGuardian(
        guardian: GuardianEntity,
        name: String,
        phone: String,
        distanceMeters: Int,
        email: String? = null,
        onDone: (String) -> Unit = {}
    ) {
        val repo = repository ?: return
        viewModelScope.launch {
            try {
                repo.upsertGuardian(
                    id = guardian.id,
                    elderId = guardian.elderId,
                    name = name,
                    phone = phone,
                    email = email,
                    distanceMeters = distanceMeters,
                    isActive = guardian.isActive,
                    userId = guardian.userId
                )
                onDone("Data penjaga ${name.trim()} diperbarui")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Gagal memperbarui penjaga") }
            }
        }
    }

    fun deleteGuardian(guardianId: String, guardianName: String, onDone: (String) -> Unit = {}) {
        val repo = repository ?: return
        viewModelScope.launch {
            try {
                repo.deleteGuardian(guardianId)
                onDone("Penjaga $guardianName dihapus")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Gagal menghapus penjaga") }
            }
        }
    }

    fun confirmActiveGuardian(selectedGuardianId: String, onSuccess: () -> Unit) {
        val repo = repository ?: run {
            onSuccess()
            return
        }
        if (_uiState.value.isSaving) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            try {
                val guardians = _uiState.value.guardians
                for (guardian in guardians) {
                    val shouldBeActive = guardian.id == selectedGuardianId
                    if (guardian.isActive != shouldBeActive) {
                        repo.upsertGuardian(
                            id = guardian.id,
                            elderId = guardian.elderId,
                            name = guardian.name,
                            phone = guardian.phone,
                            distanceMeters = guardian.distanceMeters,
                            isActive = shouldBeActive,
                            userId = guardian.userId
                        )
                    }
                }
                _uiState.update { it.copy(isSaving = false) }
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = e.localizedMessage ?: "Gagal menyimpan penjaga terpilih"
                    )
                }
            }
        }
    }

    // ===== QR Pairing Nyata (Generate & Polling Status Claim) =====

    fun generatePairingCode(forceNew: Boolean = false) {
        val repo = repository ?: return
        val current = _uiState.value
        if (current.isGeneratingPairingCode) return
        if (!forceNew && !current.pairingCode.isNullOrBlank() &&
            current.pairingExpiresAtMillis > System.currentTimeMillis()
        ) {
            return
        }

        if (networkMonitor?.isOnline?.value == false) {
            _uiState.update {
                it.copy(
                    isGeneratingPairingCode = false,
                    pairingError = "Pairing QR memerlukan koneksi internet. Aktifkan internet lalu coba lagi."
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGeneratingPairingCode = true,
                    pairingError = null,
                    isPairingClaimed = false
                )
            }
            try {
                val prefs = repo.getCachedUserPreferences()
                val userId = prefs.userId
                val elderId = _uiState.value.activeElder?.id ?: prefs.activeElderId

                if (userId.isNullOrBlank() || elderId.isNullOrBlank()) {
                    _uiState.update {
                        it.copy(
                            isGeneratingPairingCode = false,
                            pairingError = "Data Oma/Opa belum ditemukan. Lengkapi Detail Oma/Opa terlebih dahulu."
                        )
                    }
                    return@launch
                }

                // Pastikan record Elder di Room sudah terdorong ke Supabase sebelum membuat pairing_codes (FK elder_id)
                repo.triggerSyncNow()

                val created = repo.generatePairingCode(
                    elderId = elderId,
                    createdBy = userId,
                    expiresInMinutes = 15L
                )

                if (created == null) {
                    _uiState.update {
                        it.copy(
                            isGeneratingPairingCode = false,
                            pairingError = "Gagal membuat kode QR di server. Coba lagi."
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isGeneratingPairingCode = false,
                            pairingCode = created.code,
                            pairingExpiresAtMillis = TimestampMapper.toEpochMillis(created.expiresAt),
                            pairingError = null,
                            isPairingClaimed = created.claimedBy != null
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.message.orEmpty().lowercase()
                val friendly = if ("network" in msg || "unable to resolve" in msg || "timeout" in msg || "connect" in msg) {
                    "Pairing QR memerlukan koneksi internet. Periksa koneksi lalu coba lagi."
                } else {
                    "Gagal membuat kode pairing QR. Coba lagi."
                }
                _uiState.update {
                    it.copy(
                        isGeneratingPairingCode = false,
                        pairingError = friendly
                    )
                }
            }
        }
    }

    /**
     * Mengecek status `claimed_by` pada kode QR aktif (dipanggil periodik tiap 3 detik dari UI).
     * Mengembalikan true bila perangkat Oma/Opa sudah mengklaim kode.
     */
    suspend fun pollPairingStatus(): Boolean {
        val repo = repository ?: return false
        val code = _uiState.value.pairingCode ?: return false
        if (_uiState.value.isPairingClaimed) return true
        if (networkMonitor?.isOnline?.value == false) return false

        return try {
            val latest = repo.fetchPairingCode(code)
            if (latest?.claimedBy != null) {
                _uiState.update { it.copy(isPairingClaimed = true) }
                runCatching { repo.triggerSyncNow() }
                true
            } else {
                false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }
}
