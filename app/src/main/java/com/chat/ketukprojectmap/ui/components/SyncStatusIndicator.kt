package com.chat.ketukprojectmap.ui.components

import android.Manifest
import android.content.res.Configuration
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SyncProblem
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chat.ketukprojectmap.KetukApplication
import com.chat.ketukprojectmap.data.nativehelper.KetukNotificationHelper
import com.chat.ketukprojectmap.data.sync.SyncDisplayStatus
import com.chat.ketukprojectmap.data.sync.SyncUiState
import com.chat.ketukprojectmap.ui.theme.KetukTheme
import com.chat.ketukprojectmap.ui.theme.Terakota
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Efek auto-sync ringan di foreground setiap [intervalMillis] (default 6 detik)
 * khusus flavor `full` (`!BuildConfig.DEMO_MODE`) saat perangkat online.
 * Coroutine otomatis dibatalkan ketika composable keluar dari komposisi agar hemat baterai.
 */
@Composable
fun ForegroundAutoSyncEffect(
    intervalMillis: Long = 6_000L
) {
    if (com.chat.ketukprojectmap.BuildConfig.DEMO_MODE || LocalInspectionMode.current) return
    val context = LocalContext.current
    val appContainer = (context.applicationContext as? KetukApplication)?.appContainer ?: return

    LaunchedEffect(Unit) {
        while (isActive) {
            delay(intervalMillis)
            if (appContainer.networkMonitor.isOnline.value) {
                runCatching { appContainer.repository.triggerSyncNow() }
            }
        }
    }
}

/**
 * Meminta izin runtime `POST_NOTIFICATIONS` sekali pada Android 13+ (TIRAMISU)
 * khusus flavor `full` (`!BuildConfig.DEMO_MODE`) agar pop-up notifikasi lokal langsung aktif
 * pada perangkat Wali & Penjaga.
 */
@Composable
fun RequestNotificationPermissionIfNeeded() {
    if (com.chat.ketukprojectmap.BuildConfig.DEMO_MODE || LocalInspectionMode.current) return
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return

    val context = LocalContext.current
    var hasRequested by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* hasil izin ditangani secara aman oleh KetukNotificationHelper */ }

    LaunchedEffect(Unit) {
        if (!hasRequested && !KetukNotificationHelper.hasNotificationPermission(context)) {
            hasRequested = true
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

/**
 * Indikator ringkas status sinkronisasi offline-first (Room <-> Supabase).
 * Menggunakan warna semantik [KetukTheme.colors] sehingga adaptif di Light & Dark Mode.
 * Pada flavor `full`, badge dapat diketuk untuk memicu `triggerSyncNow()` secara instan.
 */
@Composable
fun SyncStatusBadge(
    state: SyncUiState,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val colors = KetukTheme.colors
    val isDemo = com.chat.ketukprojectmap.BuildConfig.DEMO_MODE
    val isPreview = LocalInspectionMode.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val effectiveOnClick: () -> Unit = onClick ?: {
        if (!isDemo && !isPreview && state.status != SyncDisplayStatus.SYNCING) {
            val container = (context.applicationContext as? KetukApplication)?.appContainer
            if (container != null) {
                scope.launch {
                    runCatching { container.repository.triggerSyncNow() }
                }
            }
        }
    }

    val (containerColor, borderColor, contentColor, label) = when (state.status) {
        SyncDisplayStatus.SYNCED -> BadgeStyle(
            container = colors.chipSehat,
            border = colors.accentGreen.copy(alpha = 0.35f),
            content = colors.accentGreen,
            label = "Tersinkron"
        )

        SyncDisplayStatus.SYNCING -> BadgeStyle(
            container = colors.cardHighlight,
            border = Terakota.copy(alpha = 0.35f),
            content = Terakota,
            label = "Menyinkronkan..."
        )

        SyncDisplayStatus.PENDING -> BadgeStyle(
            container = colors.aksiSapa,
            border = colors.accentAmber.copy(alpha = 0.45f),
            content = colors.accentAmber,
            label = "Menunggu sync (${state.pendingCount})"
        )

        SyncDisplayStatus.OFFLINE -> BadgeStyle(
            container = colors.cardSurface,
            border = colors.textSecondary.copy(alpha = 0.35f),
            content = colors.textSecondary,
            label = if (state.pendingCount > 0) {
                "Offline \u00B7 ${state.pendingCount} tertunda"
            } else {
                "Offline"
            }
        )

        SyncDisplayStatus.ERROR -> BadgeStyle(
            container = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
            border = MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
            content = MaterialTheme.colorScheme.error,
            label = "Sync tertunda"
        )
    }

    Surface(
        onClick = effectiveOnClick,
        enabled = state.status != SyncDisplayStatus.SYNCING,
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (state.status) {
                SyncDisplayStatus.SYNCING -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(13.dp),
                        strokeWidth = 2.dp,
                        color = contentColor
                    )
                }

                SyncDisplayStatus.SYNCED -> {
                    Icon(
                        imageVector = Icons.Rounded.CloudDone,
                        contentDescription = label,
                        tint = contentColor,
                        modifier = Modifier.size(14.dp)
                    )
                }

                SyncDisplayStatus.PENDING -> {
                    Icon(
                        imageVector = Icons.Rounded.CloudUpload,
                        contentDescription = label,
                        tint = contentColor,
                        modifier = Modifier.size(14.dp)
                    )
                }

                SyncDisplayStatus.OFFLINE -> {
                    Icon(
                        imageVector = Icons.Rounded.CloudOff,
                        contentDescription = label,
                        tint = contentColor,
                        modifier = Modifier.size(14.dp)
                    )
                }

                SyncDisplayStatus.ERROR -> {
                    Icon(
                        imageVector = Icons.Rounded.SyncProblem,
                        contentDescription = label,
                        tint = contentColor,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (!isDemo && state.status != SyncDisplayStatus.SYNCING) {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Sinkronkan sekarang",
                    tint = contentColor.copy(alpha = 0.8f),
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

private data class BadgeStyle(
    val container: androidx.compose.ui.graphics.Color,
    val border: androidx.compose.ui.graphics.Color,
    val content: androidx.compose.ui.graphics.Color,
    val label: String
)

@Composable
private fun SyncStatusBadgePreviewShowcase() {
    val colors = KetukTheme.colors
    Column(
        modifier = Modifier
            .background(colors.screenBackground)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SyncStatusBadge(
            state = SyncUiState(isOnline = true, status = SyncDisplayStatus.SYNCED)
        )
        SyncStatusBadge(
            state = SyncUiState(isOnline = true, isSyncing = true, status = SyncDisplayStatus.SYNCING)
        )
        SyncStatusBadge(
            state = SyncUiState(isOnline = true, pendingCount = 3, status = SyncDisplayStatus.PENDING)
        )
        SyncStatusBadge(
            state = SyncUiState(isOnline = false, pendingCount = 0, status = SyncDisplayStatus.OFFLINE)
        )
        SyncStatusBadge(
            state = SyncUiState(isOnline = false, pendingCount = 2, status = SyncDisplayStatus.OFFLINE)
        )
        SyncStatusBadge(
            state = SyncUiState(
                isOnline = true,
                pendingCount = 1,
                lastError = "Timeout",
                status = SyncDisplayStatus.ERROR
            )
        )
    }
}

@Preview(name = "SyncStatusBadge - Light", showBackground = true)
@Composable
private fun SyncStatusBadgeLightPreview() {
    KetukTheme(darkTheme = false) {
        SyncStatusBadgePreviewShowcase()
    }
}

@Preview(
    name = "SyncStatusBadge - Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun SyncStatusBadgeDarkPreview() {
    KetukTheme(darkTheme = true) {
        SyncStatusBadgePreviewShowcase()
    }
}
