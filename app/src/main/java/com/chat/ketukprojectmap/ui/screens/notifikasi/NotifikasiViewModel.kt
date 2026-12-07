package com.chat.ketukprojectmap.ui.screens.notifikasi

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chat.ketukprojectmap.KetukApplication
import com.chat.ketukprojectmap.data.dummy.DummyData
import com.chat.ketukprojectmap.data.dummy.EscalationLevel
import com.chat.ketukprojectmap.data.dummy.NotificationItem
import com.chat.ketukprojectmap.data.local.entity.NotificationEntity
import com.chat.ketukprojectmap.ui.components.TimeFormatUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NotifikasiUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val notifications: List<NotificationItem> = DummyData.initialNotifications
)

@OptIn(ExperimentalCoroutinesApi::class)
class NotifikasiViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val isDemo = com.chat.ketukprojectmap.BuildConfig.DEMO_MODE
    private val repository = (application as? KetukApplication)?.appContainer?.repository

    private val _uiState = MutableStateFlow(
        NotifikasiUiState(
            isLoading = !isDemo && repository != null,
            notifications = if (isDemo || repository == null) DummyData.initialNotifications else emptyList()
        )
    )
    val uiState: StateFlow<NotifikasiUiState> = _uiState.asStateFlow()

    private var currentUserId: String? = null

    init {
        if (!isDemo && repository != null) {
            observeNotifications()
        }
    }

    private fun observeNotifications() {
        val repo = repository ?: return
        viewModelScope.launch {
            repo.userPreferencesFlow.flatMapLatest { prefs ->
                currentUserId = prefs.userId
                val uid = prefs.userId
                if (uid.isNullOrBlank()) flowOf(emptyList()) else repo.observeNotifications(uid)
            }.collect { entities ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        notifications = entities.map { entity -> entity.toUiItem() }
                    )
                }
            }
        }
    }

    fun markRead(notificationId: String) {
        val repo = repository ?: return
        viewModelScope.launch {
            try {
                repo.markNotificationRead(notificationId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Gagal menandai notifikasi") }
            }
        }
    }

    fun markAllRead() {
        val repo = repository ?: return
        val uid = currentUserId ?: return
        viewModelScope.launch {
            try {
                repo.markAllNotificationsRead(uid)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Gagal menandai semua dibaca") }
            }
        }
    }

    fun deleteNotification(notificationId: String, onDone: (String) -> Unit = {}) {
        val repo = repository ?: return
        viewModelScope.launch {
            try {
                repo.deleteNotification(notificationId)
                onDone("Notifikasi dihapus & dijadwalkan sync")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Gagal menghapus notifikasi") }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun NotificationEntity.toUiItem(): NotificationItem {
        val levelEnum = when (level.uppercase()) {
            "L1" -> EscalationLevel.L1
            "L2" -> EscalationLevel.L2
            "L3" -> EscalationLevel.L3
            else -> EscalationLevel.NORMAL
        }
        return NotificationItem(
            id = id,
            title = title,
            message = body,
            timestamp = TimeFormatUtils.formatTimestamp(createdAt),
            level = levelEnum,
            isUnread = !isRead,
            relatedActivityId = activityId
        )
    }
}
