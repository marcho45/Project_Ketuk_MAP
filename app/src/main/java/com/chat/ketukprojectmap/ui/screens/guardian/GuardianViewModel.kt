package com.chat.ketukprojectmap.ui.screens.guardian

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chat.ketukprojectmap.KetukApplication
import com.chat.ketukprojectmap.data.dummy.ActivityCategory
import com.chat.ketukprojectmap.data.dummy.ActivityItem
import com.chat.ketukprojectmap.data.dummy.DummyData
import com.chat.ketukprojectmap.data.dummy.EscalationLevel
import com.chat.ketukprojectmap.data.local.entity.ActivityLogEntity
import com.chat.ketukprojectmap.data.local.entity.ElderEntity
import com.chat.ketukprojectmap.data.local.entity.GuardianEntity
import com.chat.ketukprojectmap.data.local.entity.LocationLogEntity
import com.chat.ketukprojectmap.data.nativehelper.KetukNotificationHelper
import com.chat.ketukprojectmap.data.nativehelper.LocationHelper
import com.chat.ketukprojectmap.data.sync.SyncDisplayStatus
import com.chat.ketukprojectmap.data.sync.SyncUiState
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class GuardianCheckStatus {
    IDLE,
    SAFE_CONFIRMED,
    HELP_REQUESTED
}

data class GuardianLocationRecordUi(
    val id: String,
    val dayLabel: String,
    val dateText: String,
    val timeText: String,
    val placeName: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val distanceFromHome: String,
    val statusNote: String
)

data class GuardianHomeUiState(
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val isFetchingGps: Boolean = false,
    val errorMessage: String? = null,
    val checkStatus: GuardianCheckStatus = GuardianCheckStatus.IDLE,
    val guardianName: String = DummyData.primaryGuardian.name,
    val guardianEmail: String = "penjaga@ketuk.app",
    val guardianPhone: String = DummyData.primaryGuardian.phone,
    val guardianDistanceText: String = "170 m",
    val elderCallName: String = "Oma",
    val elderName: String = DummyData.defaultElder.nickname,
    val elderFullName: String = DummyData.defaultElder.fullName,
    val elderAge: Int = DummyData.defaultElder.age,
    val elderAddress: String = DummyData.defaultElder.address,
    val elderSafetyBadge: String = DummyData.defaultElder.safetyBadge,
    val elderIsAlert: Boolean = false,
    val hasAssignedElder: Boolean = true,
    val waliPhone: String = "+62 812 3456 7890",
    val latestLatitude: Double = LocationHelper.DEFAULT_LAT,
    val latestLongitude: Double = LocationHelper.DEFAULT_LNG,
    val lastLocationUpdateLabel: String = DummyData.defaultElder.lastLocationUpdate,
    val lastSyncedLabel: String = "Belum sinkron",
    val historyItems: List<ActivityItem> = listOf(
        ActivityItem(
            id = "guard_act_initial",
            title = "Pengecekan berhasil - Oma Diyas",
            type = ActivityCategory.HP,
            level = EscalationLevel.NORMAL,
            timestamp = "13 hari yang lalu",
            status = "Pengecekan berhasil",
            description = "Penjaga Markolintang telah mengecek ke rumah Oma Diyas dan memastikan kondisi aman."
        )
    ),
    val locationHistory7Days: List<GuardianLocationRecordUi> = DummyData.locationHistory7Days.map {
        GuardianLocationRecordUi(
            id = it.id,
            dayLabel = it.dayLabel,
            dateText = it.dateText,
            timeText = it.timeText,
            placeName = it.placeName,
            address = it.address,
            latitude = LocationHelper.DEFAULT_LAT,
            longitude = LocationHelper.DEFAULT_LNG,
            distanceFromHome = it.distanceFromHome,
            statusNote = it.statusNote
        )
    },
    val unreadNotificationsCount: Int = 2
)

@OptIn(ExperimentalCoroutinesApi::class)
class GuardianViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val isDemo = com.chat.ketukprojectmap.BuildConfig.DEMO_MODE
    private val appContainer = (application as? KetukApplication)?.appContainer
    private val repository = appContainer?.repository

    private val _uiState = MutableStateFlow(
        GuardianHomeUiState(
            isLoading = !isDemo && repository != null
        )
    )
    val uiState: StateFlow<GuardianHomeUiState> = _uiState.asStateFlow()

    val syncUiState: StateFlow<SyncUiState> =
        if (!isDemo && repository != null) {
            repository.syncUiState
        } else {
            MutableStateFlow(SyncUiState(isOnline = true, status = SyncDisplayStatus.SYNCED)).asStateFlow()
        }

    private var currentUserId: String? = null
    private var activeElder: ElderEntity? = null
    private var assignedGuardianEntity: GuardianEntity? = null

    init {
        if (!isDemo && repository != null) {
            observeGuardianData()
        }
    }

    private fun observeGuardianData() {
        val repo = repository ?: return
        viewModelScope.launch {
            repo.userPreferencesFlow.flatMapLatest { prefs ->
                val uid = prefs.userId
                currentUserId = uid
                val profileFlow = if (!uid.isNullOrBlank()) repo.observeProfile(uid) else flowOf(null)
                val myGuardiansFlow = if (!uid.isNullOrBlank()) repo.observeGuardiansByUser(uid) else flowOf(emptyList())
                val unreadFlow = if (!uid.isNullOrBlank()) repo.observeUnreadNotificationCount(uid) else flowOf(0)

                combine(
                    profileFlow,
                    myGuardiansFlow,
                    repo.observeElders(),
                    unreadFlow
                ) { profile, myGuardians, elders, unreadCount ->
                    val matchedGuardian = myGuardians.firstOrNull { it.isActive } ?: myGuardians.firstOrNull()
                    val elder = matchedGuardian?.let { g -> elders.firstOrNull { it.id == g.elderId } }
                        ?: elders.firstOrNull { it.id == prefs.activeElderId }
                        ?: elders.firstOrNull()

                    GuardianBaseSnapshot(
                        prefsName = prefs.userName,
                        prefsEmail = prefs.userEmail,
                        lastSyncedAt = prefs.lastSyncedAt,
                        profile = profile,
                        matchedGuardian = matchedGuardian,
                        elder = elder,
                        unreadCount = unreadCount
                    )
                }.flatMapLatest { base ->
                    activeElder = base.elder
                    assignedGuardianEntity = base.matchedGuardian
                    val elder = base.elder
                    if (elder == null) {
                        val guardianName = base.profile?.fullName?.ifBlank { null }
                            ?: base.prefsName?.ifBlank { null }
                            ?: "Penjaga"
                        val guardianEmail = base.profile?.email?.ifBlank { null }
                            ?: base.prefsEmail?.ifBlank { null }
                            ?: "-"
                        val guardianPhone = base.profile?.phone?.ifBlank { null } ?: "-"

                        flowOf(
                            GuardianHomeUiState(
                                isLoading = false,
                                isSubmitting = _uiState.value.isSubmitting,
                                isFetchingGps = _uiState.value.isFetchingGps,
                                errorMessage = _uiState.value.errorMessage,
                                checkStatus = GuardianCheckStatus.SAFE_CONFIRMED,
                                guardianName = guardianName,
                                guardianEmail = guardianEmail,
                                guardianPhone = guardianPhone,
                                guardianDistanceText = "-",
                                elderName = "Belum ada Oma/Opa",
                                elderFullName = "-",
                                elderAge = 0,
                                elderAddress = "Menunggu penugasan dari Wali",
                                elderSafetyBadge = "Belum Terhubung",
                                elderIsAlert = false,
                                hasAssignedElder = false,
                                waliPhone = "",
                                latestLatitude = LocationHelper.DEFAULT_LAT,
                                latestLongitude = LocationHelper.DEFAULT_LNG,
                                lastLocationUpdateLabel = "Belum ada lokasi",
                                lastSyncedLabel = formatLastSynced(base.lastSyncedAt),
                                historyItems = emptyList(),
                                locationHistory7Days = emptyList(),
                                unreadNotificationsCount = base.unreadCount
                            )
                        )
                    } else {
                        combine(
                            repo.observeActivities(elder.id),
                            repo.observeRecentLocations(elder.id, days = 7),
                            repo.observeCircleMembers(elder.id),
                            repo.observeGuardians(elder.id),
                            repo.observeProfile(elder.waliId)
                        ) { activities, locations, circleMembers, guardians, waliProfile ->
                            val guardianEntity = base.matchedGuardian
                                ?: guardians.firstOrNull { it.userId == currentUserId }
                                ?: guardians.firstOrNull()
                            assignedGuardianEntity = guardianEntity

                            val guardianName = base.profile?.fullName?.ifBlank { null }
                                ?: guardianEntity?.name?.ifBlank { null }
                                ?: base.prefsName?.ifBlank { null }
                                ?: "Penjaga"
                            val guardianEmail = base.profile?.email?.ifBlank { null }
                                ?: base.prefsEmail?.ifBlank { null }
                                ?: "-"
                            val guardianPhone = base.profile?.phone?.ifBlank { null }
                                ?: guardianEntity?.phone?.ifBlank { null }
                                ?: "-"
                            val distanceText = guardianEntity?.let { formatDistance(it.distanceMeters) } ?: "170 m"

                            val elderDisplayName = "${elder.callName} ${elder.fullName.substringBefore(' ')}".trim()
                                .ifBlank { elder.fullName.ifBlank { "Oma/Opa" } }
                            val latestLoc = locations.firstOrNull()
                            val resolvedAddress = latestLoc?.addressLabel?.ifBlank { null }
                                ?: elder.address.ifBlank { LocationHelper.DEFAULT_ADDRESS_LABEL }
                            val statusUpper = elder.lastStatus.uppercase()
                            val latestActivity = activities.firstOrNull()

                            val derivedCheckStatus = when {
                                statusUpper == "L3" &&
                                    latestActivity?.actorId == currentUserId &&
                                    latestActivity?.status == "NEEDS_HELP" -> GuardianCheckStatus.HELP_REQUESTED
                                statusUpper == "L3" -> GuardianCheckStatus.IDLE
                                else -> GuardianCheckStatus.SAFE_CONFIRMED
                            }

                            val safetyBadge = when (statusUpper) {
                                "L3" -> "Darurat L3 - Butuh Bantuan"
                                "L2" -> "Perhatian L2"
                                "L1" -> "Perlu Sapaan L1"
                                else -> "Aman - Aktivitas Normal"
                            }

                            val waliPhone = waliProfile?.phone?.ifBlank { null }
                                ?: circleMembers.firstOrNull { it.isLeader && it.phone.isNotBlank() }?.phone
                                ?: circleMembers.firstOrNull { it.phone.isNotBlank() }?.phone
                                ?: ""

                            val mappedHistory = activities.take(10).map { it.toActivityItem() }
                            val mappedLocations = locations.map { loc ->
                                loc.toLocationRecordUi(distanceText)
                            }

                            val lastUpdateLabel = latestLoc?.let { formatRelativeOrClock(it.recordedAt) }
                                ?: elder.lastActiveAt?.let { formatRelativeOrClock(it) }
                                ?: "Belum ada catatan GPS"

                            GuardianHomeUiState(
                                isLoading = false,
                                isSubmitting = _uiState.value.isSubmitting,
                                isFetchingGps = _uiState.value.isFetchingGps,
                                errorMessage = _uiState.value.errorMessage,
                                checkStatus = derivedCheckStatus,
                                guardianName = guardianName,
                                guardianEmail = guardianEmail,
                                guardianPhone = guardianPhone,
                                guardianDistanceText = distanceText,
                                elderCallName = elder.callName.ifBlank { "Oma" },
                                elderName = elderDisplayName,
                                elderFullName = elder.fullName,
                                elderAge = elder.age,
                                elderAddress = resolvedAddress,
                                elderSafetyBadge = safetyBadge,
                                elderIsAlert = statusUpper == "L3" || statusUpper == "L2",
                                hasAssignedElder = true,
                                waliPhone = waliPhone,
                                latestLatitude = latestLoc?.latitude ?: LocationHelper.DEFAULT_LAT,
                                latestLongitude = latestLoc?.longitude ?: LocationHelper.DEFAULT_LNG,
                                lastLocationUpdateLabel = lastUpdateLabel,
                                lastSyncedLabel = formatLastSynced(base.lastSyncedAt),
                                historyItems = mappedHistory,
                                locationHistory7Days = mappedLocations,
                                unreadNotificationsCount = base.unreadCount
                            )
                        }
                    }
                }
            }.collect { next ->
                _uiState.value = next
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    /** Memicu sinkronisasi langsung dari Supabase untuk menarik penugasan Penjaga terbaru. */
    fun triggerManualSync(onDone: (String) -> Unit = {}) {
        if (isDemo || repository == null) {
            onDone("Data sudah terbaru")
            return
        }
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            try {
                repository.triggerSyncNow()
                _uiState.update { it.copy(isSubmitting = false) }
                onDone("Sinkronisasi data Penjaga selesai")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = e.localizedMessage ?: "Gagal menyegarkan data"
                    )
                }
            }
        }
    }

    fun confirmSafe(onDone: (String) -> Unit = {}) {
        if (isDemo || repository == null) {
            val message = "Simulasi Mockup: Status 'Oma aman' terkirim ke Nanda (Wali)"
            _uiState.update { current ->
                val newItem = ActivityItem(
                    id = "guard_act_${System.currentTimeMillis()}",
                    title = "Pengecekan selesai - Oma Aman",
                    type = ActivityCategory.HP,
                    level = EscalationLevel.NORMAL,
                    timestamp = "Baru saja",
                    status = "Aman",
                    description = "Penjaga Markolintang mengonfirmasi Oma Diyas dalam keadaan aman."
                )
                current.copy(
                    checkStatus = GuardianCheckStatus.SAFE_CONFIRMED,
                    historyItems = listOf(newItem) + current.historyItems
                )
            }
            onDone(message)
            return
        }

        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            try {
                val elder = activeElder ?: run {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = "Belum ada Oma/Opa yang ditugaskan ke akun Penjaga ini."
                        )
                    }
                    return@launch
                }
                val guardianName = _uiState.value.guardianName
                val elderName = _uiState.value.elderName

                repository.createActivityLog(
                    elderId = elder.id,
                    actorId = currentUserId,
                    title = "Pengecekan selesai - $elderName Aman",
                    description = "Penjaga $guardianName telah mengecek langsung dan mengonfirmasi $elderName dalam keadaan aman.",
                    escalationLevel = "NORMAL",
                    status = "CONFIRMED_SAFE"
                )

                repository.createOrUpdateElder(
                    id = elder.id,
                    waliId = elder.waliId,
                    elderUserId = elder.elderUserId,
                    callName = elder.callName,
                    fullName = elder.fullName,
                    age = elder.age,
                    address = elder.address,
                    batteryLevel = elder.batteryLevel,
                    lastStatus = "NORMAL",
                    lastActiveAt = System.currentTimeMillis()
                )

                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        checkStatus = GuardianCheckStatus.SAFE_CONFIRMED
                    )
                }
                onDone("Status '$elderName aman' tersimpan & dikirim ke Wali")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = e.localizedMessage ?: "Gagal menyimpan konfirmasi aman"
                    )
                }
            }
        }
    }

    fun requestHelp(onDone: (String) -> Unit = {}) {
        if (isDemo || repository == null) {
            val message = "Simulasi Mockup: Peringatan darurat dikirim ke Nanda (Wali) & Kontak Darurat!"
            _uiState.update { current ->
                val newItem = ActivityItem(
                    id = "guard_act_${System.currentTimeMillis()}",
                    title = "Bantuan darurat diminta",
                    type = ActivityCategory.HP,
                    level = EscalationLevel.L3,
                    timestamp = "Baru saja",
                    status = "Perlu Bantuan",
                    description = "Penjaga Markolintang melaporkan Oma membutuhkan bantuan medis/keluarga segera."
                )
                current.copy(
                    checkStatus = GuardianCheckStatus.HELP_REQUESTED,
                    historyItems = listOf(newItem) + current.historyItems
                )
            }
            onDone(message)
            return
        }

        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            try {
                val elder = activeElder ?: run {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = "Belum ada Oma/Opa yang ditugaskan ke akun Penjaga ini."
                        )
                    }
                    return@launch
                }
                val guardianName = _uiState.value.guardianName
                val elderName = _uiState.value.elderName

                val created = repository.createActivityLog(
                    elderId = elder.id,
                    actorId = currentUserId,
                    title = "Bantuan darurat diminta ($elderName)",
                    description = "Penjaga $guardianName melaporkan $elderName membutuhkan bantuan segera.",
                    escalationLevel = "L3",
                    status = "NEEDS_HELP"
                )

                repository.createOrUpdateElder(
                    id = elder.id,
                    waliId = elder.waliId,
                    elderUserId = elder.elderUserId,
                    callName = elder.callName,
                    fullName = elder.fullName,
                    age = elder.age,
                    address = elder.address,
                    batteryLevel = elder.batteryLevel,
                    lastStatus = "L3",
                    lastActiveAt = System.currentTimeMillis()
                )

                repository.createNotification(
                    userId = elder.waliId,
                    elderId = elder.id,
                    activityId = created.id,
                    title = "Darurat L3: Laporan Penjaga $guardianName",
                    body = "$elderName membutuhkan bantuan segera. Mohon hubungi Penjaga atau keluarga.",
                    level = "L3"
                )

                KetukNotificationHelper.showAlertNotification(
                    context = appContext,
                    title = "Laporan Bantuan Darurat Terkirim (L3)",
                    body = "Peringatan darurat untuk $elderName telah dicatat & dikirim ke Wali.",
                    isUrgent = true
                )

                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        checkStatus = GuardianCheckStatus.HELP_REQUESTED
                    )
                }
                onDone("Peringatan darurat (L3) tersimpan & dikirim ke Wali!")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = e.localizedMessage ?: "Gagal mengirim laporan bantuan"
                    )
                }
            }
        }
    }

    /** Catat lokasi kunjungan Penjaga melalui GPS ke Room (`LocationLogEntity`) -> auto-sync. */
    fun recordVisitLocation(onDone: (String) -> Unit) {
        if (isDemo || repository == null) return
        if (_uiState.value.isFetchingGps) return

        viewModelScope.launch {
            _uiState.update { it.copy(isFetchingGps = true, errorMessage = null) }
            try {
                val elder = activeElder ?: run {
                    _uiState.update {
                        it.copy(
                            isFetchingGps = false,
                            errorMessage = "Belum ada Oma/Opa yang ditugaskan."
                        )
                    }
                    return@launch
                }

                val snapshot = LocationHelper.getCurrentLocation(appContext)
                if (snapshot == null) {
                    _uiState.update {
                        it.copy(
                            isFetchingGps = false,
                            errorMessage = "Tidak dapat membaca GPS. Pastikan layanan lokasi aktif."
                        )
                    }
                    return@launch
                }

                repository.addLocationLog(
                    elderId = elder.id,
                    latitude = snapshot.latitude,
                    longitude = snapshot.longitude,
                    addressLabel = "Kunjungan Penjaga • ${snapshot.addressLabel}"
                )

                repository.createOrUpdateElder(
                    id = elder.id,
                    waliId = elder.waliId,
                    elderUserId = elder.elderUserId,
                    callName = elder.callName,
                    fullName = elder.fullName,
                    age = elder.age,
                    address = snapshot.addressLabel,
                    batteryLevel = elder.batteryLevel,
                    lastStatus = elder.lastStatus,
                    lastActiveAt = System.currentTimeMillis()
                )

                _uiState.update { it.copy(isFetchingGps = false) }
                onDone("Lokasi kunjungan tersimpan: ${snapshot.addressLabel}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isFetchingGps = false,
                        errorMessage = e.localizedMessage ?: "Gagal mencatat lokasi kunjungan"
                    )
                }
            }
        }
    }

    /** Perbarui nama & nomor telepon profil Penjaga ke Room -> auto-sync Supabase. */
    fun updateGuardianProfile(
        fullName: String,
        phone: String,
        onDone: (String) -> Unit
    ) {
        if (isDemo || repository == null) {
            onDone("Simulasi Mockup: Profil Penjaga diperbarui")
            return
        }
        val cleanName = fullName.trim()
        val cleanPhone = phone.trim()
        if (cleanName.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Nama lengkap tidak boleh kosong.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            try {
                val uid = currentUserId ?: repository.getCachedUserPreferences().userId
                if (uid.isNullOrBlank()) {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = "Sesi akun tidak ditemukan."
                        )
                    }
                    return@launch
                }

                repository.saveProfile(
                    id = uid,
                    fullName = cleanName,
                    phone = cleanPhone
                )

                assignedGuardianEntity?.let { g ->
                    repository.upsertGuardian(
                        id = g.id,
                        elderId = g.elderId,
                        name = cleanName,
                        phone = cleanPhone,
                        distanceMeters = g.distanceMeters,
                        isActive = g.isActive,
                        userId = g.userId ?: uid
                    )
                }

                _uiState.update { it.copy(isSubmitting = false) }
                onDone("Profil Penjaga diperbarui & dijadwalkan sinkron")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = e.localizedMessage ?: "Gagal memperbarui profil"
                    )
                }
            }
        }
    }

    private fun ActivityLogEntity.toActivityItem(): ActivityItem {
        val levelEnum = when (escalationLevel.uppercase()) {
            "L3" -> EscalationLevel.L3
            "L2" -> EscalationLevel.L2
            "L1" -> EscalationLevel.L1
            else -> EscalationLevel.NORMAL
        }
        val statusText = when (status.uppercase()) {
            "CONFIRMED_SAFE" -> "Aman"
            "NEEDS_HELP" -> "Perlu Bantuan"
            else -> "Aktivitas"
        }
        return ActivityItem(
            id = id,
            title = title,
            type = ActivityCategory.HP,
            level = levelEnum,
            timestamp = formatRelativeOrClock(createdAt),
            status = statusText,
            description = description.ifBlank { title }
        )
    }

    private fun LocationLogEntity.toLocationRecordUi(distanceText: String): GuardianLocationRecordUi {
        val idLocale = Locale.forLanguageTag("id-ID")
        val date = Date(recordedAt)
        val dayLabel = buildDayLabel(recordedAt, idLocale)
        val dateText = SimpleDateFormat("dd MMM yyyy", idLocale).format(date)
        val timeText = SimpleDateFormat("HH:mm 'WIB'", idLocale).format(date)
        val rawLabel = addressLabel.ifBlank {
            String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
        }
        val placeName = rawLabel.substringBefore(',').trim().ifBlank { "Titik Lokasi GPS" }
        return GuardianLocationRecordUi(
            id = id,
            dayLabel = dayLabel,
            dateText = dateText,
            timeText = timeText,
            placeName = placeName,
            address = rawLabel,
            latitude = latitude,
            longitude = longitude,
            distanceFromHome = distanceText,
            statusNote = "Tercatat GPS"
        )
    }

    private fun buildDayLabel(epochMillis: Long, locale: Locale): String {
        val nowCal = Calendar.getInstance()
        val targetCal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        val sameYear = nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR)
        val diffDays = nowCal.get(Calendar.DAY_OF_YEAR) - targetCal.get(Calendar.DAY_OF_YEAR)
        return when {
            sameYear && diffDays == 0 -> "Hari Ini"
            sameYear && diffDays == 1 -> "Kemarin"
            else -> SimpleDateFormat("EEEE", locale).format(Date(epochMillis))
        }
    }

    private fun formatDistance(meters: Int): String =
        if (meters >= 1000) {
            String.format(Locale.getDefault(), "%.1f km", meters / 1000.0)
        } else {
            "$meters m"
        }

    private fun formatRelativeOrClock(epochMillis: Long): String {
        val diffMin = ((System.currentTimeMillis() - epochMillis) / 60_000L).coerceAtLeast(0L)
        return when {
            diffMin < 1L -> "Baru saja"
            diffMin < 60L -> "$diffMin menit lalu"
            diffMin < 24L * 60L -> "${diffMin / 60L} jam lalu"
            else -> SimpleDateFormat("dd MMM, HH:mm", Locale.forLanguageTag("id-ID")).format(Date(epochMillis))
        }
    }

    private fun formatLastSynced(epochMillis: Long?): String {
        if (epochMillis == null || epochMillis <= 0L) return "Belum sinkron"
        val fmt = SimpleDateFormat("dd MMM, HH:mm", Locale.forLanguageTag("id-ID"))
        return fmt.format(Date(epochMillis))
    }

    private data class GuardianBaseSnapshot(
        val prefsName: String?,
        val prefsEmail: String?,
        val lastSyncedAt: Long?,
        val profile: com.chat.ketukprojectmap.data.local.entity.UserProfileEntity?,
        val matchedGuardian: GuardianEntity?,
        val elder: ElderEntity?,
        val unreadCount: Int
    )
}
