package com.chat.ketukprojectmap.ui.screens.riwayat

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chat.ketukprojectmap.KetukApplication
import com.chat.ketukprojectmap.data.dummy.ActivityCategory
import com.chat.ketukprojectmap.data.dummy.ActivityItem
import com.chat.ketukprojectmap.data.dummy.DummyData
import com.chat.ketukprojectmap.data.dummy.EscalationLevel
import com.chat.ketukprojectmap.data.local.entity.ActivityLogEntity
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

enum class RiwayatFilter {
    SEMUA,
    AKTIVITAS,
    HP,
    SAPA
}

data class RiwayatUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val hasActiveElder: Boolean = true,
    val elderCallName: String = "Oma",
    val selectedFilter: RiwayatFilter = RiwayatFilter.SEMUA,
    val items: List<ActivityItem> = DummyData.initialActivities
)

@OptIn(ExperimentalCoroutinesApi::class)
class RiwayatViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val isDemo = com.chat.ketukprojectmap.BuildConfig.DEMO_MODE
    private val repository = (application as? KetukApplication)?.appContainer?.repository

    private val _selectedFilter = MutableStateFlow(RiwayatFilter.SEMUA)
    val selectedFilter: StateFlow<RiwayatFilter> = _selectedFilter.asStateFlow()

    private val _allItems = MutableStateFlow(
        if (isDemo || repository == null) DummyData.initialActivities else emptyList()
    )

    private val _filteredItems = MutableStateFlow(
        if (isDemo || repository == null) DummyData.initialActivities else emptyList()
    )
    val filteredItems: StateFlow<List<ActivityItem>> = _filteredItems.asStateFlow()

    private val _uiState = MutableStateFlow(
        RiwayatUiState(
            isLoading = !isDemo && repository != null,
            hasActiveElder = isDemo || repository == null,
            items = if (isDemo || repository == null) DummyData.initialActivities else emptyList()
        )
    )
    val uiState: StateFlow<RiwayatUiState> = _uiState.asStateFlow()

    private var currentElderId: String? = null
    private var currentUserId: String? = null

    init {
        if (!isDemo && repository != null) {
            observeRoomActivities()
        }
    }

    private fun observeRoomActivities() {
        val repo = repository ?: return
        viewModelScope.launch {
            val prefsFlow = repo.userPreferencesFlow
            val activeElderFlow = combine(prefsFlow, repo.observeElders()) { prefs, elders ->
                currentUserId = prefs.userId
                elders.firstOrNull { it.id == prefs.activeElderId } ?: elders.firstOrNull()
            }
            val activitiesFlow = activeElderFlow.flatMapLatest { elder ->
                currentElderId = elder?.id
                if (elder == null) flowOf(emptyList()) else repo.observeActivities(elder.id)
            }

            combine(activeElderFlow, activitiesFlow, _selectedFilter) { elder, entities, filter ->
                val mappedAll = entities.map { it.toUiItem() }
                _allItems.value = mappedAll
                val filtered = filterRoomItems(mappedAll, filter)
                _filteredItems.value = filtered
                RiwayatUiState(
                    isLoading = false,
                    errorMessage = _uiState.value.errorMessage,
                    hasActiveElder = elder != null,
                    elderCallName = elder?.callName?.ifBlank { null } ?: "Oma",
                    selectedFilter = filter,
                    items = filtered
                )
            }.collect { next ->
                _uiState.value = next
            }
        }
    }

    fun selectFilter(filter: RiwayatFilter) {
        _selectedFilter.value = filter
        if (isDemo || repository == null) {
            val filtered = when (filter) {
                RiwayatFilter.SEMUA -> _allItems.value
                RiwayatFilter.AKTIVITAS -> _allItems.value.filter { it.type == ActivityCategory.AKTIVITAS }
                RiwayatFilter.HP -> _allItems.value.filter { it.type == ActivityCategory.HP }
                RiwayatFilter.SAPA -> _allItems.value.filter { it.type == ActivityCategory.SAPA }
            }
            _filteredItems.value = filtered
            _uiState.update { it.copy(selectedFilter = filter, items = filtered) }
        }
    }

    fun addManualActivity(
        title: String,
        description: String,
        escalationLevel: String,
        onDone: (String) -> Unit = {}
    ) {
        val repo = repository ?: return
        val elderId = currentElderId ?: run {
            _uiState.update { it.copy(errorMessage = "Data Oma/Opa belum diatur") }
            return
        }
        viewModelScope.launch {
            try {
                repo.createActivityLog(
                    elderId = elderId,
                    actorId = currentUserId,
                    title = title,
                    description = description,
                    escalationLevel = escalationLevel,
                    status = if (escalationLevel == "NORMAL") "CONFIRMED_SAFE" else "OPEN"
                )
                onDone("Catatan aktivitas ditambahkan & dijadwalkan sync")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Gagal menambah aktivitas") }
            }
        }
    }

    fun deleteActivity(activityId: String, title: String, onDone: (String) -> Unit = {}) {
        val repo = repository ?: return
        viewModelScope.launch {
            try {
                repo.deleteActivityLog(activityId)
                onDone("\"$title\" dihapus & dijadwalkan sync")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Gagal menghapus aktivitas") }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun filterRoomItems(items: List<ActivityItem>, filter: RiwayatFilter): List<ActivityItem> {
        return when (filter) {
            RiwayatFilter.SEMUA -> items
            // Mode full filter chips: Normal (AKTIVITAS), Peringatan (SAPA), Darurat (HP)
            RiwayatFilter.AKTIVITAS -> items.filter { it.level == EscalationLevel.NORMAL }
            RiwayatFilter.SAPA -> items.filter { it.level == EscalationLevel.L1 || it.level == EscalationLevel.L2 }
            RiwayatFilter.HP -> items.filter { it.level == EscalationLevel.L3 }
        }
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
        return ActivityItem(
            id = id,
            title = title,
            type = category,
            level = levelEnum,
            timestamp = TimeFormatUtils.formatTimestamp(createdAt),
            status = status,
            description = description,
            quote = description.takeIf { it.isNotBlank() && it.length <= 72 }
        )
    }
}
