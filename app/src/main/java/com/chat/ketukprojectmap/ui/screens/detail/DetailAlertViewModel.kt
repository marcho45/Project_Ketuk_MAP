package com.chat.ketukprojectmap.ui.screens.detail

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

data class DetailAlertUiState(
    val isLoading: Boolean = true,
    val isUpdating: Boolean = false,
    val errorMessage: String? = null,
    val item: ActivityItem? = null,
    val elderCallName: String = "Oma",
    val elderDisplayName: String = DummyData.defaultElder.nickname,
    val elderFullName: String = DummyData.defaultElder.fullName,
    val elderAge: Int = DummyData.defaultElder.age,
    val elderAddress: String = DummyData.defaultElder.address,
    val guardianName: String = DummyData.primaryGuardian.name,
    val guardianDistance: String = DummyData.primaryGuardian.distanceText,
    val guardianPhone: String = DummyData.primaryGuardian.phone
)

@OptIn(ExperimentalCoroutinesApi::class)
class DetailAlertViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val isDemo = com.chat.ketukprojectmap.BuildConfig.DEMO_MODE
    private val repository = (application as? KetukApplication)?.appContainer?.repository

    private val _itemId = MutableStateFlow<String?>(null)
    private val _uiState = MutableStateFlow(
        DetailAlertUiState(isLoading = !isDemo && repository != null)
    )
    val uiState: StateFlow<DetailAlertUiState> = _uiState.asStateFlow()

    private var currentActivity: ActivityLogEntity? = null
    private var currentElder: ElderEntity? = null
    private var currentGuardian: GuardianEntity? = null

    init {
        if (!isDemo && repository != null) {
            observeDetail()
        }
    }

    fun bindItemId(itemId: String) {
        if (_itemId.value == itemId) return
        _itemId.value = itemId
        if (isDemo || repository == null) {
            val found = DummyData.findActivityById(itemId)
            _uiState.value = DetailAlertUiState(
                isLoading = false,
                item = found
            )
        }
    }

    private fun observeDetail() {
        val repo = repository ?: return
        viewModelScope.launch {
            val activityFlow = _itemId.flatMapLatest { id ->
                if (id.isNullOrBlank()) flowOf(null) else repo.observeActivityById(id)
            }
            val elderFlow = combine(activityFlow, repo.userPreferencesFlow, repo.observeElders()) { act, prefs, elders ->
                elders.firstOrNull { it.id == act?.elderId }
                    ?: elders.firstOrNull { it.id == prefs.activeElderId }
                    ?: elders.firstOrNull()
            }
            val guardianFlow = elderFlow.flatMapLatest { elder ->
                if (elder == null) flowOf(emptyList()) else repo.observeGuardians(elder.id)
            }

            combine(_itemId, activityFlow, elderFlow, guardianFlow) { targetId, activity, elder, guardians ->
                currentActivity = activity
                currentElder = elder
                val primaryGuard = guardians.firstOrNull { it.isActive } ?: guardians.firstOrNull()
                currentGuardian = primaryGuard

                DetailAlertUiState(
                    isLoading = targetId.isNullOrBlank(),
                    isUpdating = _uiState.value.isUpdating,
                    errorMessage = _uiState.value.errorMessage,
                    item = activity?.toUiItem(),
                    elderCallName = elder?.callName?.ifBlank { null } ?: "Oma",
                    elderDisplayName = elder?.let { "${it.callName} ${it.fullName.substringBefore(' ')}".trim() }
                        ?: "Oma/Opa",
                    elderFullName = elder?.fullName ?: "-",
                    elderAge = elder?.age ?: 0,
                    elderAddress = elder?.address?.ifBlank { "Alamat belum diatur" } ?: "Alamat belum diatur",
                    guardianName = primaryGuard?.name ?: "Penjaga Terdekat",
                    guardianDistance = primaryGuard?.let { "${it.distanceMeters} m" } ?: "-",
                    guardianPhone = primaryGuard?.phone.orEmpty()
                )
            }.collect { next ->
                _uiState.value = next
            }
        }
    }

    fun confirmElderSafe(onFeedback: (String) -> Unit) {
        val repo = repository ?: return
        val act = currentActivity ?: return
        if (_uiState.value.isUpdating) return

        viewModelScope.launch {
            _uiState.update { it.copy(isUpdating = true, errorMessage = null) }
            try {
                repo.updateActivityStatus(
                    activityId = act.id,
                    newStatus = "CONFIRMED_SAFE",
                    escalationLevel = "NORMAL"
                )
                currentElder?.let { elder ->
                    repo.createOrUpdateElder(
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
                }
                _uiState.update { it.copy(isUpdating = false) }
                onFeedback("Status diperbarui ke Aman & dijadwalkan sinkronisasi")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isUpdating = false,
                        errorMessage = e.localizedMessage ?: "Gagal memperbarui status"
                    )
                }
            }
        }
    }

    fun requestGuardianCheck(onFeedback: (String) -> Unit) {
        val repo = repository ?: return
        val act = currentActivity ?: return
        if (_uiState.value.isUpdating) return

        viewModelScope.launch {
            _uiState.update { it.copy(isUpdating = true, errorMessage = null) }
            try {
                repo.updateActivityStatus(
                    activityId = act.id,
                    newStatus = "NEEDS_HELP",
                    escalationLevel = "L3"
                )
                currentElder?.let { elder ->
                    repo.createOrUpdateElder(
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
                }
                val prefs = repo.getCachedUserPreferences()
                val targetUserId = currentGuardian?.userId ?: prefs.userId
                if (!targetUserId.isNullOrBlank()) {
                    repo.createNotification(
                        userId = targetUserId,
                        elderId = currentElder?.id,
                        activityId = act.id,
                        title = "Permintaan Ketuk Pintu (L3)",
                        body = "Wali meminta ${_uiState.value.guardianName} mengecek kondisi ${_uiState.value.elderDisplayName}.",
                        level = "L3"
                    )
                }
                _uiState.update { it.copy(isUpdating = false) }
                onFeedback("Eskalasi L3 ke ${_uiState.value.guardianName} dicatat & dijadwalkan sync")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isUpdating = false,
                        errorMessage = e.localizedMessage ?: "Gagal mengirim permintaan cek"
                    )
                }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun ActivityLogEntity.toUiItem(): ActivityItem {
        val levelEnum = when (escalationLevel.uppercase()) {
            "L1" -> EscalationLevel.L1
            "L2" -> EscalationLevel.L2
            "L3" -> EscalationLevel.L3
            else -> EscalationLevel.NORMAL
        }
        val category = when (levelEnum) {
            EscalationLevel.L3 -> ActivityCategory.HP
            EscalationLevel.L1, EscalationLevel.L2 -> ActivityCategory.SAPA
            EscalationLevel.NORMAL -> ActivityCategory.AKTIVITAS
        }
        val statusLabel = when (status.uppercase()) {
            "CONFIRMED_SAFE" -> "Aman - Dikonfirmasi oleh Wali"
            "NEEDS_HELP" -> "Menunggu Penjaga Mengecek (L3)"
            "OPEN" -> "Menunggu Tindak Lanjut"
            else -> status
        }
        return ActivityItem(
            id = id,
            title = title,
            type = category,
            level = levelEnum,
            timestamp = TimeFormatUtils.formatTimestamp(createdAt),
            status = statusLabel,
            description = description.ifBlank { "Tidak ada rincian tambahan." }
        )
    }
}
