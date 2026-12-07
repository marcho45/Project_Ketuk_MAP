package com.chat.ketukprojectmap.ui.screens.lokasi

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chat.ketukprojectmap.KetukApplication
import com.chat.ketukprojectmap.data.local.entity.ElderEntity
import com.chat.ketukprojectmap.data.model.LokasiData
import com.chat.ketukprojectmap.data.model.LokasiSampleData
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
import java.util.Date
import java.util.Locale

data class LokasiUiState(
    val isLoading: Boolean = false,
    val isFetchingGps: Boolean = false,
    val errorMessage: String? = null,
    val lokasiData: LokasiData = LokasiSampleData.data,
    val elderCallName: String = "Oma",
    val latitude: Double = LocationHelper.DEFAULT_LAT,
    val longitude: Double = LocationHelper.DEFAULT_LNG,
    val addressLabel: String = LocationHelper.DEFAULT_ADDRESS_LABEL,
    val hasRealLocation: Boolean = false,
    val lastLocationTimeLabel: String = "Belum ada catatan GPS",
    val elderPhone: String = "",
    val guardianPhone: String = "",
    val hasElder: Boolean = true
)

@OptIn(ExperimentalCoroutinesApi::class)
class LokasiViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val isDemo = com.chat.ketukprojectmap.BuildConfig.DEMO_MODE
    private val appContainer = (application as? KetukApplication)?.appContainer
    private val repository = appContainer?.repository

    private val _uiState = MutableStateFlow(
        LokasiUiState(isLoading = !isDemo && repository != null)
    )
    val uiState: StateFlow<LokasiUiState> = _uiState.asStateFlow()

    private val _lokasiData = MutableStateFlow(LokasiSampleData.data)
    val lokasiData: StateFlow<LokasiData> = _lokasiData.asStateFlow()

    val syncUiState: StateFlow<SyncUiState> =
        if (!isDemo && repository != null) {
            repository.syncUiState
        } else {
            MutableStateFlow(SyncUiState(isOnline = true, status = SyncDisplayStatus.SYNCED)).asStateFlow()
        }

    private var activeElder: ElderEntity? = null

    init {
        if (!isDemo && repository != null) {
            observeLokasiData()
        }
    }

    private fun observeLokasiData() {
        val repo = repository ?: return
        viewModelScope.launch {
            combine(repo.userPreferencesFlow, repo.observeElders()) { prefs, elders ->
                elders.firstOrNull { it.id == prefs.activeElderId }
                    ?: elders.firstOrNull { it.waliId == prefs.userId }
                    ?: elders.firstOrNull()
            }.flatMapLatest { elder ->
                activeElder = elder
                if (elder == null) {
                    flowOf(
                        LokasiUiState(
                            isLoading = false,
                            isFetchingGps = _uiState.value.isFetchingGps,
                            errorMessage = _uiState.value.errorMessage,
                            lokasiData = LokasiData(
                                elderName = "Oma / Opa",
                                elderAge = 0,
                                elderLocation = "Belum ada data lokasi",
                                status = "Belum Terhubung",
                                guardianName = "Belum ada penjaga",
                                guardianDistance = "-"
                            ),
                            latitude = LocationHelper.DEFAULT_LAT,
                            longitude = LocationHelper.DEFAULT_LNG,
                            addressLabel = LocationHelper.DEFAULT_ADDRESS_LABEL,
                            hasRealLocation = false,
                            lastLocationTimeLabel = "Belum ada catatan GPS",
                            elderPhone = "",
                            guardianPhone = "",
                            hasElder = false
                        )
                    )
                } else {
                    combine(
                        repo.observeGuardians(elder.id),
                        repo.observeLatestLocation(elder.id),
                        repo.observeCircleMembers(elder.id)
                    ) { guardians, latestLoc, members ->
                        val primaryGuardian = guardians.firstOrNull { it.isActive } ?: guardians.firstOrNull()
                        val displayName = "${elder.callName} ${elder.fullName.substringBefore(' ')}".trim()
                            .ifBlank { elder.fullName.ifBlank { "Oma / Opa" } }
                        val resolvedAddress = latestLoc?.addressLabel?.ifBlank { null }
                            ?: elder.address.ifBlank { LocationHelper.DEFAULT_ADDRESS_LABEL }
                        val statusText = when (elder.lastStatus.uppercase()) {
                            "L3" -> "Darurat L3 - Butuh Bantuan"
                            "L2" -> "Perhatian L2 - Belum Merespons"
                            "L1" -> "Peringatan L1 - Perlu Sapaan"
                            else -> "Aman - Aktivitas Normal"
                        }
                        val distanceText = primaryGuardian?.let {
                            if (it.distanceMeters >= 1000) {
                                String.format(Locale.getDefault(), "%.1f km", it.distanceMeters / 1000.0)
                            } else {
                                "${it.distanceMeters} m"
                            }
                        } ?: "-"

                        val mappedData = LokasiData(
                            elderName = displayName,
                            elderAge = elder.age,
                            elderLocation = resolvedAddress,
                            status = statusText,
                            guardianName = primaryGuardian?.name ?: "Belum ada penjaga",
                            guardianDistance = distanceText
                        )

                        val fallbackPhone = members.firstOrNull { it.phone.isNotBlank() }?.phone
                            ?: primaryGuardian?.phone.orEmpty()

                        val timeLabel = latestLoc?.let { formatTimestamp(it.recordedAt) }
                            ?: "Lokasi default (belum ada catatan GPS)"

                        LokasiUiState(
                            isLoading = false,
                            isFetchingGps = _uiState.value.isFetchingGps,
                            errorMessage = _uiState.value.errorMessage,
                            lokasiData = mappedData,
                            elderCallName = elder.callName.ifBlank { "Oma" },
                            latitude = latestLoc?.latitude ?: LocationHelper.DEFAULT_LAT,
                            longitude = latestLoc?.longitude ?: LocationHelper.DEFAULT_LNG,
                            addressLabel = resolvedAddress,
                            hasRealLocation = latestLoc != null,
                            lastLocationTimeLabel = timeLabel,
                            elderPhone = fallbackPhone,
                            guardianPhone = primaryGuardian?.phone.orEmpty(),
                            hasElder = true
                        )
                    }
                }
            }.collect { next ->
                _uiState.value = next
                _lokasiData.value = next.lokasiData
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    /**
     * Mengambil koordinat GPS perangkat saat ini via FusedLocationProviderClient,
     * menyimpan ke `LocationLogEntity` di Room, memperbarui alamat Elder, lalu memicu auto-sync.
     */
    fun captureCurrentGpsLocation(onFeedback: (String) -> Unit) {
        if (isDemo || repository == null) return
        if (_uiState.value.isFetchingGps) return

        viewModelScope.launch {
            _uiState.update { it.copy(isFetchingGps = true, errorMessage = null) }
            try {
                val elder = activeElder ?: run {
                    _uiState.update {
                        it.copy(
                            isFetchingGps = false,
                            errorMessage = "Belum ada profil Oma/Opa aktif. Lengkapi profil di tab Profil terlebih dahulu."
                        )
                    }
                    return@launch
                }

                val snapshot = LocationHelper.getCurrentLocation(appContext)
                if (snapshot == null) {
                    _uiState.update {
                        it.copy(
                            isFetchingGps = false,
                            errorMessage = "Tidak dapat membaca GPS. Pastikan layanan lokasi aktif dan izin diberikan."
                        )
                    }
                    return@launch
                }

                repository.addLocationLog(
                    elderId = elder.id,
                    latitude = snapshot.latitude,
                    longitude = snapshot.longitude,
                    addressLabel = snapshot.addressLabel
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
                onFeedback("Lokasi GPS tersimpan: ${snapshot.addressLabel}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isFetchingGps = false,
                        errorMessage = e.localizedMessage ?: "Gagal mengambil lokasi GPS"
                    )
                }
            }
        }
    }

    private fun formatTimestamp(epochMillis: Long): String {
        val formatter = SimpleDateFormat("dd MMM, HH:mm", Locale.forLanguageTag("id-ID"))
        return "Diperbarui ${formatter.format(Date(epochMillis))}"
    }
}
