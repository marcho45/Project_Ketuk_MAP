package com.chat.ketukprojectmap.ui.screens.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chat.ketukprojectmap.KetukApplication
import com.chat.ketukprojectmap.data.local.entity.ActivityLogEntity
import com.chat.ketukprojectmap.data.local.entity.ElderEntity
import com.chat.ketukprojectmap.data.model.ActivityIconType
import com.chat.ketukprojectmap.data.model.HomeData
import com.chat.ketukprojectmap.data.model.HomeSampleData
import com.chat.ketukprojectmap.data.model.QuickAction
import com.chat.ketukprojectmap.data.model.QuickActionType
import com.chat.ketukprojectmap.data.model.RecentActivity
import com.chat.ketukprojectmap.data.model.StatusItem
import com.chat.ketukprojectmap.data.model.StatusType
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

data class HomeUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val hasElder: Boolean = true,
    val activeElderId: String? = null,
    val elderCallName: String = "Oma",
    val unreadNotificationsCount: Int = 1,
    val latestAlertId: String? = "act_2",
    val homeData: HomeData = HomeSampleData.homeData
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val isDemo = com.chat.ketukprojectmap.BuildConfig.DEMO_MODE
    private val container = (application as? KetukApplication)?.appContainer
    private val repository = container?.repository

    private val _uiState = MutableStateFlow(
        if (isDemo || repository == null) {
            HomeUiState(
                isLoading = false,
                hasElder = true,
                unreadNotificationsCount = 2,
                latestAlertId = "act_2",
                homeData = HomeSampleData.homeData
            )
        } else {
            HomeUiState(
                isLoading = true,
                hasElder = false,
                unreadNotificationsCount = 0,
                latestAlertId = null,
                homeData = emptyHomeData()
            )
        }
    )
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _homeData = MutableStateFlow(HomeSampleData.homeData)
    val homeData: StateFlow<HomeData> = _homeData.asStateFlow()

    val syncUiState: StateFlow<SyncUiState> =
        if (!isDemo && repository != null) {
            repository.syncUiState
        } else {
            MutableStateFlow(SyncUiState(isOnline = true, status = SyncDisplayStatus.SYNCED)).asStateFlow()
        }

    private var currentUserId: String? = null
    private var currentElder: ElderEntity? = null

    init {
        if (!isDemo && repository != null) {
            observeWaliHome()
        }
    }

    private fun observeWaliHome() {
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
            val activitiesFlow = activeElderFlow.flatMapLatest { elder ->
                if (elder == null) flowOf(emptyList()) else repo.observeActivities(elder.id)
            }
            val unreadCountFlow = prefsFlow.flatMapLatest { prefs ->
                val uid = prefs.userId
                if (uid.isNullOrBlank()) flowOf(0) else repo.observeUnreadNotificationCount(uid)
            }

            combine(
                prefsFlow,
                profileFlow,
                activeElderFlow,
                activitiesFlow,
                unreadCountFlow
            ) { prefs, profile, elder, activities, unreadCount ->
                currentUserId = prefs.userId
                currentElder = elder

                val displayUserName = (profile?.fullName?.ifBlank { null }
                    ?: prefs.userName?.ifBlank { null }
                    ?: prefs.userEmail?.substringBefore('@')
                    ?: "Wali")
                    .substringBefore(' ')

                val mappedHomeData = buildHomeData(
                    userName = displayUserName,
                    elder = elder,
                    activities = activities
                )
                _homeData.value = mappedHomeData

                val latestAlert = activities.firstOrNull { it.escalationLevel != "NORMAL" }
                    ?: activities.firstOrNull()

                HomeUiState(
                    isLoading = false,
                    errorMessage = _uiState.value.errorMessage,
                    hasElder = elder != null,
                    activeElderId = elder?.id,
                    elderCallName = elder?.callName?.ifBlank { null } ?: "Oma",
                    unreadNotificationsCount = unreadCount,
                    latestAlertId = latestAlert?.id,
                    homeData = mappedHomeData
                )
            }.collect { next ->
                _uiState.value = next
            }
        }
    }

    fun performQuickAction(action: QuickAction, onFeedback: (String) -> Unit) {
        if (isDemo || repository == null) {
            onFeedback("Simulasi Mockup: Aksi cepat ${action.title}")
            return
        }
        val elder = currentElder ?: run {
            onFeedback("Lengkapi detail Oma/Opa terlebih dahulu")
            return
        }
        val elderLabel = "${elder.callName} ${elder.fullName.substringBefore(' ')}".trim()

        viewModelScope.launch {
            try {
                val (title, description, level, status) = when (action.type) {
                    QuickActionType.AKTIVITAS -> Quad(
                        "Catat Cek Harian",
                        "Wali mencatat pemeriksaan harian untuk $elderLabel dalam kondisi baik.",
                        "NORMAL",
                        "CONFIRMED_SAFE"
                    )
                    QuickActionType.SAPA -> Quad(
                        "Sapa $elderLabel",
                        "Notifikasi sapaan L1 dikirim ke perangkat $elderLabel oleh Wali.",
                        "L1",
                        "OPEN"
                    )
                    QuickActionType.HP -> Quad(
                        "Minta Cek Penjaga",
                        "Wali mengaktifkan eskalasi L3 agar penjaga terdekat mengetuk pintu $elderLabel.",
                        "L3",
                        "NEEDS_HELP"
                    )
                }

                val created = repository.createActivityLog(
                    elderId = elder.id,
                    actorId = currentUserId,
                    title = title,
                    description = description,
                    escalationLevel = level,
                    status = status
                )

                if (action.type == QuickActionType.HP) {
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
                }

                currentUserId?.let { uid ->
                    repository.createNotification(
                        userId = uid,
                        elderId = elder.id,
                        activityId = created.id,
                        title = title,
                        body = description,
                        level = level
                    )
                }

                onFeedback("$title dicatat & dijadwalkan sinkronisasi")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Gagal mencatat aksi") }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun buildHomeData(
        userName: String,
        elder: ElderEntity?,
        activities: List<ActivityLogEntity>
    ): HomeData {
        val callName = elder?.callName?.ifBlank { null } ?: "Oma"
        val elderLabel = if (elder != null) {
            "$callName ${elder.fullName.substringBefore(' ')}".trim()
        } else {
            "Oma/Opa"
        }

        val (badge, summary, sapaStatus, sapaColor) = when (elder?.lastStatus?.uppercase()) {
            "L3" -> Quad("Perlu Cek", "Menunggu pengecekan Penjaga", "L3 - Darurat", "KuningMadu")
            "L2" -> Quad("Perhatian", "Menunggu respons Wali", "L2 - Peringatan", "KuningMadu")
            "L1" -> Quad("Perhatian", "Sapaan L1 terkirim", "L1 - Perhatian", "KuningMadu")
            else -> Quad("Sehat", "Aktivitas normal", "Aman", "HijauDaun")
        }

        val batteryText = elder?.let { "Aktif (${it.batteryLevel}%)" } ?: "Aktif"

        val recent = activities.take(3).map { act ->
            RecentActivity(
                id = act.id,
                type = when {
                    act.escalationLevel == "L3" || act.escalationLevel == "L2" -> ActivityIconType.BELL
                    act.escalationLevel == "L1" -> ActivityIconType.CHAT
                    else -> ActivityIconType.CHECK
                },
                title = act.title,
                quote = act.description.takeIf { it.isNotBlank() && it.length <= 72 },
                time = TimeFormatUtils.formatTimestamp(act.createdAt)
            )
        }

        return HomeData(
            userName = userName,
            elderName = elderLabel,
            elderStatus = badge,
            elderActivity = summary,
            statusItems = listOf(
                StatusItem(
                    type = StatusType.AKTIVITAS,
                    title = "Aktivitas",
                    status = if (elder?.lastStatus == "NORMAL" || elder == null) "Normal" else elder.lastStatus,
                    statusColor = if (elder?.lastStatus == "NORMAL" || elder == null) "HijauDaun" else "KuningMadu"
                ),
                StatusItem(
                    type = StatusType.HP,
                    title = "HP",
                    status = batteryText,
                    statusColor = if ((elder?.batteryLevel ?: 100) >= 20) "HijauDaun" else "KuningMadu"
                ),
                StatusItem(
                    type = StatusType.SAPA,
                    title = "Sapa",
                    status = sapaStatus,
                    statusColor = sapaColor
                )
            ),
            quickActions = listOf(
                QuickAction(
                    type = QuickActionType.AKTIVITAS,
                    title = "Cek Harian",
                    description = "Catat pemantauan harian $callName"
                ),
                QuickAction(
                    type = QuickActionType.SAPA,
                    title = "Sapa $callName",
                    description = "Kirim sapaan L1 ke perangkat"
                ),
                QuickAction(
                    type = QuickActionType.HP,
                    title = "Cek Penjaga",
                    description = "Minta penjaga mengetuk pintu"
                )
            ),
            recentActivities = recent
        )
    }

    private fun emptyHomeData(): HomeData = HomeData(
        userName = "Wali",
        elderName = "Oma/Opa",
        elderStatus = "Sehat",
        elderActivity = "Belum ada data",
        statusItems = emptyList(),
        quickActions = emptyList(),
        recentActivities = emptyList()
    )

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
