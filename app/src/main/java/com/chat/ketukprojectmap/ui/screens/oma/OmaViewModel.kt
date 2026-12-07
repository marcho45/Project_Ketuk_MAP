package com.chat.ketukprojectmap.ui.screens.oma

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chat.ketukprojectmap.KetukApplication
import com.chat.ketukprojectmap.data.dummy.DummyData
import com.chat.ketukprojectmap.data.local.entity.ElderEntity
import com.chat.ketukprojectmap.data.local.entity.NotificationEntity
import com.chat.ketukprojectmap.data.nativehelper.BatteryHelper
import com.chat.ketukprojectmap.data.nativehelper.KetukNotificationHelper
import com.chat.ketukprojectmap.data.nativehelper.LocationHelper
import com.chat.ketukprojectmap.data.nativehelper.OmaHeartbeatScheduler
import com.chat.ketukprojectmap.data.sync.SyncDisplayStatus
import com.chat.ketukprojectmap.data.sync.SyncUiState
import com.chat.ketukprojectmap.ui.components.QrBitmapGenerator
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

data class OmaPairingUiState(
    val isClaiming: Boolean = false,
    val isPaired: Boolean = false,
    val pairedElderId: String? = null,
    val errorMessage: String? = null
)

data class OmaPassiveUiState(
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val elderDisplayName: String = DummyData.defaultElder.nickname,
    val sapaanPrefix: String = "Oma",
    val batteryPercent: Int = DummyData.defaultElder.batteryPercent,
    val lastStatusCode: String = "NORMAL",
    val lastStatusLabel: String = "KETUK Aktif",
    val hasPairedElder: Boolean = true,
    val incomingSapaNotification: NotificationEntity? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class OmaViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val isDemo = com.chat.ketukprojectmap.BuildConfig.DEMO_MODE
    private val appContainer = (application as? KetukApplication)?.appContainer
    private val repository = appContainer?.repository
    private val networkMonitor = appContainer?.networkMonitor

    private val _pairingState = MutableStateFlow(OmaPairingUiState())
    val pairingState: StateFlow<OmaPairingUiState> = _pairingState.asStateFlow()

    private val _passiveState = MutableStateFlow(
        OmaPassiveUiState(
            isLoading = !isDemo && repository != null,
            batteryPercent = if (isDemo) DummyData.defaultElder.batteryPercent else BatteryHelper.getBatteryPercentage(appContext)
        )
    )
    val passiveState: StateFlow<OmaPassiveUiState> = _passiveState.asStateFlow()

    val syncUiState: StateFlow<SyncUiState> =
        if (!isDemo && repository != null) {
            repository.syncUiState
        } else {
            MutableStateFlow(SyncUiState(isOnline = true, status = SyncDisplayStatus.SYNCED)).asStateFlow()
        }

    private var currentUserId: String? = null
    private var currentElder: ElderEntity? = null
    private var unreadSapaNotifications: List<NotificationEntity> = emptyList()

    init {
        if (!isDemo && repository != null) {
            observePassiveElder()
        }
    }

    private fun observePassiveElder() {
        val repo = repository ?: return
        viewModelScope.launch {
            val notificationsFlow = repo.userPreferencesFlow.flatMapLatest { prefs ->
                val uid = prefs.userId
                if (uid.isNullOrBlank()) flowOf(emptyList()) else repo.observeNotifications(uid)
            }

            combine(
                repo.userPreferencesFlow,
                repo.observeElders(),
                notificationsFlow
            ) { prefs, elders, notifications ->
                currentUserId = prefs.userId
                val elder = elders.firstOrNull { it.elderUserId == prefs.userId }
                    ?: elders.firstOrNull { it.id == prefs.activeElderId }
                    ?: elders.firstOrNull()
                currentElder = elder

                val unreadSapa = notifications.filter { notif ->
                    !notif.isRead &&
                        !notif.isDeleted &&
                        (notif.level.equals("L1", ignoreCase = true) || notif.level.equals("L2", ignoreCase = true))
                }
                unreadSapaNotifications = unreadSapa

                val battery = BatteryHelper.getBatteryPercentage(appContext)
                val displayName = elder?.let { "${it.callName} ${it.fullName.substringBefore(' ')}".trim() }
                    ?: prefs.userName?.ifBlank { null }
                    ?: "Oma/Opa"
                val prefix = elder?.callName?.ifBlank { null } ?: displayName.substringBefore(' ')
                val statusCode = elder?.lastStatus ?: "NORMAL"
                val statusLabel = when (statusCode.uppercase()) {
                    "L3" -> "Butuh Bantuan (L3)"
                    "L2" -> "Perhatian Wali (L2)"
                    "L1" -> "Menunggu Sapa (L1)"
                    else -> "KETUK Aktif"
                }

                OmaPassiveUiState(
                    isLoading = false,
                    isSubmitting = _passiveState.value.isSubmitting,
                    errorMessage = _passiveState.value.errorMessage,
                    elderDisplayName = displayName,
                    sapaanPrefix = prefix,
                    batteryPercent = battery,
                    lastStatusCode = statusCode,
                    lastStatusLabel = statusLabel,
                    hasPairedElder = elder != null,
                    incomingSapaNotification = unreadSapa.firstOrNull()
                )
            }.collect { next ->
                _passiveState.value = next
            }
        }
    }

    /** Menandai seluruh notifikasi sapaan L1/L2 yang belum dibaca sebagai sudah dibaca. */
    fun dismissSapaNotifications() {
        val repo = repository ?: return
        val targets = unreadSapaNotifications
        if (targets.isEmpty()) return
        viewModelScope.launch {
            targets.forEach { notif ->
                runCatching { repo.markNotificationRead(notif.id) }
            }
        }
    }

    fun refreshBattery() {
        if (isDemo) return
        val battery = BatteryHelper.getBatteryPercentage(appContext)
        _passiveState.update { it.copy(batteryPercent = battery) }
        val repo = repository ?: return
        val elder = currentElder ?: return
        if (elder.batteryLevel != battery) {
            viewModelScope.launch {
                runCatching {
                    repo.createOrUpdateElder(
                        id = elder.id,
                        waliId = elder.waliId,
                        elderUserId = elder.elderUserId ?: currentUserId,
                        callName = elder.callName,
                        fullName = elder.fullName,
                        age = elder.age,
                        address = elder.address,
                        batteryLevel = battery,
                        lastStatus = elder.lastStatus,
                        lastActiveAt = System.currentTimeMillis()
                    )
                }
            }
        }
    }

    fun startHeartbeat() {
        if (!isDemo) {
            OmaHeartbeatScheduler.schedule(appContext)
        }
    }

    fun clearPairingError() {
        _pairingState.update { it.copy(errorMessage = null) }
    }

    fun clearPassiveError() {
        _passiveState.update { it.copy(errorMessage = null) }
    }

    /**
     * Mengklaim kode pairing dari hasil scan QR (`ketuk://pair?code=KETUK-XXXXXX`) atau input manual.
     * Setelah berhasil, `activeElderId` disimpan di DataStore dan sinkronisasi langsung dijalankan.
     */
    fun claimPairingCode(
        rawQrOrCode: String,
        onSuccess: () -> Unit
    ) {
        if (isDemo || repository == null) {
            onSuccess()
            return
        }
        val current = _pairingState.value
        if (current.isClaiming || current.isPaired) return

        val normalizedCode = extractOrNormalizeCode(rawQrOrCode)
        if (normalizedCode == null) {
            _pairingState.update {
                it.copy(
                    errorMessage = "Format QR tidak dikenali. Pindai QR Ketuk dari HP Wali atau masukkan kode KETUK-XXXXXX."
                )
            }
            return
        }

        if (networkMonitor?.isOnline?.value == false) {
            _pairingState.update {
                it.copy(
                    errorMessage = "Tidak ada koneksi internet. Hubungkan internet untuk menghubungkan perangkat."
                )
            }
            return
        }

        viewModelScope.launch {
            _pairingState.update { it.copy(isClaiming = true, errorMessage = null) }
            try {
                val prefs = repository.getCachedUserPreferences()
                val userId = prefs.userId
                if (userId.isNullOrBlank()) {
                    _pairingState.update {
                        it.copy(
                            isClaiming = false,
                            errorMessage = "Sesi akun tidak ditemukan. Silakan masuk kembali."
                        )
                    }
                    return@launch
                }

                val claimed = repository.claimPairingCode(
                    code = normalizedCode,
                    userId = userId
                )

                if (claimed == null) {
                    _pairingState.update {
                        it.copy(
                            isClaiming = false,
                            errorMessage = "Kode tidak valid, sudah digunakan, atau kedaluwarsa. Minta kode baru ke Wali."
                        )
                    }
                    return@launch
                }

                runCatching { repository.triggerSyncNow() }

                _pairingState.update {
                    it.copy(
                        isClaiming = false,
                        isPaired = true,
                        pairedElderId = claimed.elderId,
                        errorMessage = null
                    )
                }
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.message.orEmpty().lowercase()
                val friendly = if ("network" in msg || "unable to resolve" in msg || "timeout" in msg || "connect" in msg) {
                    "Koneksi terputus saat pairing. Periksa internet lalu coba lagi."
                } else {
                    "Gagal menghubungkan perangkat. Pastikan kode masih berlaku lalu coba lagi."
                }
                _pairingState.update {
                    it.copy(
                        isClaiming = false,
                        errorMessage = friendly
                    )
                }
            }
        }
    }

    /** Tombol "Saya baik-baik saja": tulis ActivityLog NORMAL + update Elder + catat GPS bila diizinkan. */
    fun reportSafe(onFeedback: (String) -> Unit) {
        val repo = repository ?: return
        if (_passiveState.value.isSubmitting) return

        viewModelScope.launch {
            _passiveState.update { it.copy(isSubmitting = true, errorMessage = null) }
            try {
                val elder = ensureElderForOma() ?: run {
                    _passiveState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = "Perangkat belum terhubung ke profil Wali."
                        )
                    }
                    return@launch
                }
                val battery = BatteryHelper.getBatteryPercentage(appContext)
                val location = LocationHelper.getCurrentLocation(appContext)
                val elderLabel = "${elder.callName} ${elder.fullName.substringBefore(' ')}".trim()

                repo.createActivityLog(
                    elderId = elder.id,
                    actorId = currentUserId,
                    title = "$elderLabel baik-baik saja",
                    description = "Konfirmasi langsung dari HP $elderLabel (Baterai $battery%).",
                    escalationLevel = "NORMAL",
                    status = "CONFIRMED_SAFE"
                )

                repo.createOrUpdateElder(
                    id = elder.id,
                    waliId = elder.waliId,
                    elderUserId = elder.elderUserId ?: currentUserId,
                    callName = elder.callName,
                    fullName = elder.fullName,
                    age = elder.age,
                    address = location?.addressLabel?.ifBlank { elder.address } ?: elder.address,
                    batteryLevel = battery,
                    lastStatus = "NORMAL",
                    lastActiveAt = System.currentTimeMillis()
                )

                if (location != null) {
                    repo.addLocationLog(
                        elderId = elder.id,
                        latitude = location.latitude,
                        longitude = location.longitude,
                        addressLabel = location.addressLabel
                    )
                }

                unreadSapaNotifications.forEach { notif ->
                    runCatching { repo.markNotificationRead(notif.id) }
                }

                _passiveState.update { it.copy(isSubmitting = false, batteryPercent = battery) }
                onFeedback("Kabar \"Saya baik-baik saja\" tersimpan & dikirim ke Wali")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _passiveState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = e.localizedMessage ?: "Gagal mengirim kabar"
                    )
                }
            }
        }
    }

    /** Tombol "Saya butuh bantuan": tulis ActivityLog L3 + Notification + GPS + Local Notification darurat. */
    fun reportNeedHelp(onFeedback: (String) -> Unit) {
        val repo = repository ?: return
        if (_passiveState.value.isSubmitting) return

        viewModelScope.launch {
            _passiveState.update { it.copy(isSubmitting = true, errorMessage = null) }
            try {
                val elder = ensureElderForOma() ?: run {
                    _passiveState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = "Perangkat belum terhubung ke profil Wali."
                        )
                    }
                    return@launch
                }
                val battery = BatteryHelper.getBatteryPercentage(appContext)
                val location = LocationHelper.getCurrentLocation(appContext)
                val elderLabel = "${elder.callName} ${elder.fullName.substringBefore(' ')}".trim()
                val locInfo = location?.addressLabel?.let { " Lokasi: $it." }.orEmpty()

                val created = repo.createActivityLog(
                    elderId = elder.id,
                    actorId = currentUserId,
                    title = "$elderLabel membutuhkan bantuan!",
                    description = "Tombol darurat ditekan dari HP $elderLabel (Baterai $battery%).$locInfo",
                    escalationLevel = "L3",
                    status = "NEEDS_HELP"
                )

                repo.createOrUpdateElder(
                    id = elder.id,
                    waliId = elder.waliId,
                    elderUserId = elder.elderUserId ?: currentUserId,
                    callName = elder.callName,
                    fullName = elder.fullName,
                    age = elder.age,
                    address = location?.addressLabel?.ifBlank { elder.address } ?: elder.address,
                    batteryLevel = battery,
                    lastStatus = "L3",
                    lastActiveAt = System.currentTimeMillis()
                )

                if (location != null) {
                    repo.addLocationLog(
                        elderId = elder.id,
                        latitude = location.latitude,
                        longitude = location.longitude,
                        addressLabel = location.addressLabel
                    )
                }

                // Kirim notifikasi ke Wali di database (auto-sync)
                repo.createNotification(
                    userId = elder.waliId,
                    elderId = elder.id,
                    activityId = created.id,
                    title = "Darurat L3: $elderLabel Butuh Bantuan!",
                    body = "Segera hubungi $elderLabel atau minta Penjaga mengetuk pintu.$locInfo",
                    level = "L3"
                )

                // Tampilkan Local Notification darurat di perangkat
                KetukNotificationHelper.showAlertNotification(
                    context = appContext,
                    title = "Permintaan Bantuan Terkirim (L3)",
                    body = "Peringatan darurat dari $elderLabel sudah dicatat & dikirim ke Wali dan Penjaga.",
                    isUrgent = true
                )

                unreadSapaNotifications.forEach { notif ->
                    runCatching { repo.markNotificationRead(notif.id) }
                }

                _passiveState.update { it.copy(isSubmitting = false, batteryPercent = battery) }
                onFeedback("Permintaan bantuan darurat (L3) tersimpan & dikirim ke Wali!")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _passiveState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = e.localizedMessage ?: "Gagal mengirim permintaan bantuan"
                    )
                }
            }
        }
    }

    /** 3 Tombol "Kirim Pesan Cepat": menulis ActivityLogEntity sesuai pesan ke Room -> auto-sync. */
    fun sendQuickMessage(messageText: String, onFeedback: (String) -> Unit) {
        val repo = repository ?: return
        if (_passiveState.value.isSubmitting) return

        viewModelScope.launch {
            _passiveState.update { it.copy(isSubmitting = true, errorMessage = null) }
            try {
                val elder = ensureElderForOma() ?: run {
                    _passiveState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = "Perangkat belum terhubung ke profil Wali."
                        )
                    }
                    return@launch
                }
                val battery = BatteryHelper.getBatteryPercentage(appContext)
                val elderLabel = "${elder.callName} ${elder.fullName.substringBefore(' ')}".trim()

                repo.createActivityLog(
                    elderId = elder.id,
                    actorId = currentUserId,
                    title = "Pesan dari $elderLabel",
                    description = messageText,
                    escalationLevel = "NORMAL",
                    status = "CONFIRMED_SAFE"
                )

                repo.createOrUpdateElder(
                    id = elder.id,
                    waliId = elder.waliId,
                    elderUserId = elder.elderUserId ?: currentUserId,
                    callName = elder.callName,
                    fullName = elder.fullName,
                    age = elder.age,
                    address = elder.address,
                    batteryLevel = battery,
                    lastStatus = "NORMAL",
                    lastActiveAt = System.currentTimeMillis()
                )

                _passiveState.update { it.copy(isSubmitting = false, batteryPercent = battery) }
                onFeedback("Pesan \"$messageText\" tersimpan & dikirim ke Wali")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _passiveState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = e.localizedMessage ?: "Gagal mengirim pesan cepat"
                    )
                }
            }
        }
    }

    private suspend fun ensureElderForOma(): ElderEntity? {
        currentElder?.let { return it }
        val repo = repository ?: return null
        val prefs = repo.getCachedUserPreferences()
        val uid = prefs.userId ?: return null
        // Fallback jika akun Oma belum sempat pairing: buat entri elder mandiri agar tetap bisa diuji offline
        return repo.createOrUpdateElder(
            waliId = uid,
            elderUserId = uid,
            callName = "Oma",
            fullName = prefs.userName?.ifBlank { null } ?: "Oma Ketuk",
            age = 67,
            address = "",
            batteryLevel = BatteryHelper.getBatteryPercentage(appContext),
            lastStatus = "NORMAL",
            lastActiveAt = System.currentTimeMillis()
        )
    }

    private fun extractOrNormalizeCode(raw: String): String? {
        QrBitmapGenerator.extractPairingCode(raw)?.let { return it }
        val clean = raw.trim().uppercase().replace(" ", "")
        return if (clean.matches(Regex("[A-Z0-9]{6}"))) {
            "KETUK-$clean"
        } else {
            null
        }
    }
}
