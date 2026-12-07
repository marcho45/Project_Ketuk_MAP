package com.chat.ketukprojectmap.ui.screens.guardian

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chat.ketukprojectmap.R
import com.chat.ketukprojectmap.data.dummy.ActivityItem
import com.chat.ketukprojectmap.data.dummy.DummyData
import com.chat.ketukprojectmap.data.dummy.EscalationLevel
import com.chat.ketukprojectmap.data.nativehelper.NativeIntentHelper
import com.chat.ketukprojectmap.data.sync.SyncUiState
import com.chat.ketukprojectmap.ui.components.FadeSlideIn
import com.chat.ketukprojectmap.ui.components.ForegroundAutoSyncEffect
import com.chat.ketukprojectmap.ui.components.KetukOsmMap
import com.chat.ketukprojectmap.ui.components.RequestNotificationPermissionIfNeeded
import com.chat.ketukprojectmap.ui.components.SyncStatusBadge
import com.chat.ketukprojectmap.ui.theme.ErrorMerah
import com.chat.ketukprojectmap.ui.theme.KetukTheme
import com.chat.ketukprojectmap.ui.theme.Terakota
import kotlinx.coroutines.launch

private data class GuardianBottomNavItem(
    val index: Int,
    val label: String,
    val iconRes: Int
)

/**
 * Screen M10: Alur Penjaga Utama (05. Core Phase Penjaga.png & flowchart.png).
 * Memiliki 3 tab: Beranda (Tab 0), Lokasi (Tab 1), dan Profil Penjaga (Tab 2).
 */
@Composable
fun GuardianHomeScreen(
    viewModel: GuardianViewModel = viewModel(),
    onOpenNotifications: () -> Unit = {},
    onOpenLocationHistory: () -> Unit = {},
    onNavigateBackToRole: () -> Unit = {},
    onLogout: () -> Unit = {}
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val isDemo = com.chat.ketukprojectmap.BuildConfig.DEMO_MODE
    val uiState by viewModel.uiState.collectAsState()
    val syncUiState by viewModel.syncUiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val colors = KetukTheme.colors

    LaunchedEffect(uiState.errorMessage) {
        val err = uiState.errorMessage
        if (!isDemo && !err.isNullOrBlank()) {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(err)
            viewModel.clearError()
        }
    }

    // Tab bawah: back dari tab selain Home kembali ke tab Home; back di Home keluar aplikasi
    BackHandler(enabled = selectedTab != 0) {
        selectedTab = 0
    }

    ForegroundAutoSyncEffect()
    RequestNotificationPermissionIfNeeded()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
    ) {
        when (selectedTab) {
            0 -> GuardianHomeContent(
                isDemo = isDemo,
                uiState = uiState,
                syncUiState = syncUiState,
                onOpenNotifications = onOpenNotifications,
                onNavigateBackToRole = onNavigateBackToRole,
                onConfirmSafe = {
                    viewModel.confirmSafe { message ->
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(message)
                        }
                    }
                },
                onHelpRequested = {
                    viewModel.requestHelp { message ->
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(message)
                        }
                    }
                },
                onOpenLocationTab = { selectedTab = 1 },
                onQuickAction = { actionName ->
                    if (isDemo) {
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(
                                if (actionName == "Lacak") {
                                    "Simulasi Mockup: Membuka navigasi rute ke Rumah Oma Diyas..."
                                } else {
                                    "Simulasi Mockup: Menghubungi Nanda Valeri (+62 812 3456 7890)..."
                                }
                            )
                        }
                    } else if (actionName == "Lacak") {
                        val opened = NativeIntentHelper.openMapsRoute(
                            context = context,
                            latitude = uiState.latestLatitude,
                            longitude = uiState.latestLongitude,
                            label = uiState.elderName
                        )
                        if (!opened) {
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar("Aplikasi peta tidak tersedia di perangkat ini.")
                            }
                        }
                    } else {
                        if (uiState.waliPhone.isBlank()) {
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar("Nomor telepon Wali belum tersedia.")
                            }
                        } else {
                            val opened = NativeIntentHelper.openPhoneDialer(context, uiState.waliPhone)
                            if (!opened) {
                                scope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    snackbarHostState.showSnackbar("Gagal membuka aplikasi telepon.")
                                }
                            }
                        }
                    }
                },
                onHistoryItemClick = { item ->
                    scope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar(
                            if (isDemo) {
                                "Simulasi Mockup: ${item.title} (${item.timestamp})"
                            } else {
                                "${item.title}: ${item.description}"
                            }
                        )
                    }
                },
                onRefreshSync = {
                    viewModel.triggerManualSync { msg ->
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(msg)
                        }
                    }
                }
            )
            1 -> GuardianLokasiScreen(
                viewModel = viewModel,
                onOpenLocationHistory = onOpenLocationHistory,
                snackbarHostState = snackbarHostState
            )
            2 -> GuardianProfileScreen(
                viewModel = viewModel,
                snackbarHostState = snackbarHostState,
                onLogout = onLogout
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 80.dp)
        )

        BoxWithConstraints(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            GuardianBottomNavBar(
                selectedTab = selectedTab,
                onTabSelected = { selectedTab = it }
            )
        }
    }
}

@Composable
private fun GuardianHomeContent(
    isDemo: Boolean,
    uiState: GuardianHomeUiState,
    syncUiState: SyncUiState,
    onOpenNotifications: () -> Unit,
    onNavigateBackToRole: () -> Unit,
    onConfirmSafe: () -> Unit,
    onHelpRequested: () -> Unit,
    onOpenLocationTab: () -> Unit,
    onQuickAction: (String) -> Unit,
    onHistoryItemClick: (ActivityItem) -> Unit,
    onRefreshSync: () -> Unit = {}
) {
    val colors = KetukTheme.colors
    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val greetingName = if (isDemo) "Markolintang" else uiState.guardianName
    val elderLabel = if (isDemo) "Oma Diyas" else uiState.elderName
    val elderAddress = if (isDemo) DummyData.defaultElder.address else uiState.elderAddress

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 64.dp + navBarInset + 32.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        // 1. Header: Sapaan + SyncStatusBadge (full) + Lonceng Notifikasi dengan Titik Merah
        FadeSlideIn(delayMillis = 0) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 6.dp)
                    ) {
                        Text(
                            text = "Halo, $greetingName",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Penjaga terdekat - $elderLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Ikon Lonceng Notifikasi dengan Badge Titik Merah
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenNotifications),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(R.drawable.nav_notifikasi),
                            contentDescription = "Notifikasi",
                            modifier = Modifier.size(22.dp)
                        )
                        if (uiState.unreadNotificationsCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = (-4).dp, y = 4.dp)
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(ErrorMerah)
                            )
                        }
                    }
                }

                if (!isDemo) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SyncStatusBadge(state = syncUiState)
                        if (uiState.isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Terakota
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        if (!isDemo && !uiState.isLoading && !uiState.hasAssignedElder) {
            FadeSlideIn(delayMillis = 80) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.cardSurface),
                    border = BorderStroke(1.dp, colors.cardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            modifier = Modifier.size(56.dp),
                            shape = CircleShape,
                            color = Terakota.copy(alpha = 0.14f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = Terakota,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "Menunggu Penugasan dari Wali",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "Akun Penjaga Anda belum ditautkan ke profil Oma/Opa. Berikan email akun berikut kepada Wali agar dimasukkan di menu Pilih Penjaga:",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            lineHeight = 18.sp
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Terakota.copy(alpha = 0.10f),
                            border = BorderStroke(1.dp, Terakota.copy(alpha = 0.30f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = uiState.guardianEmail,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = Terakota,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = onRefreshSync,
                            enabled = !uiState.isSubmitting,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = Terakota),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = colors.onAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (uiState.isSubmitting) "Menyegarkan..." else "Segarkan Data",
                                color = colors.onAccent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
            return
        }

        // 2. Banner Komposit Interaktif: "Tolong ketuk pintu <elder>" + 2 Tombol
        FadeSlideIn(delayMillis = 80) {
            GuardianAlertBannerCard(
                isDemo = isDemo,
                elderName = elderLabel,
                elderCallName = if (isDemo) "Oma" else uiState.elderCallName,
                status = uiState.checkStatus,
                onConfirmSafe = onConfirmSafe,
                onHelpRequested = onHelpRequested
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // 3. Kartu Mini Peta: "Rumah <elder>"
        FadeSlideIn(delayMillis = 160) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenLocationTab),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = colors.cardSurface),
                border = BorderStroke(1.dp, colors.cardBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                            .clip(RoundedCornerShape(14.dp))
                    ) {
                        if (isDemo) {
                            Image(
                                painter = painterResource(R.drawable.peta_lokasi),
                                contentDescription = "Peta Rumah $elderLabel",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            KetukOsmMap(
                                latitude = uiState.latestLatitude,
                                longitude = uiState.latestLongitude,
                                markerTitle = elderLabel,
                                markerSnippet = elderAddress,
                                initialZoom = 15.5,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier.size(36.dp),
                                shape = CircleShape,
                                color = Terakota.copy(alpha = 0.14f)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Home,
                                        contentDescription = null,
                                        tint = Terakota,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column {
                                Text(
                                    text = "Rumah $elderLabel",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = elderAddress,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                        }

                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Buka Lokasi",
                            tint = Terakota,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // 4. Bagian "Aksi cepat" (Lacak & Hubungi)
        FadeSlideIn(delayMillis = 240) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Aksi cepat",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Kartu Lacak (Terakota Muda)
                    GuardianQuickActionCard(
                        title = "Lacak",
                        icon = Icons.Rounded.Navigation,
                        backgroundColor = colors.aksiAktivitas,
                        iconColor = Terakota,
                        onClick = { onQuickAction("Lacak") },
                        modifier = Modifier.weight(1f)
                    )

                    // Kartu Hubungi (Hijau Muda)
                    GuardianQuickActionCard(
                        title = "Hubungi",
                        icon = Icons.Rounded.Call,
                        backgroundColor = colors.aksiHp,
                        iconColor = colors.accentGreen,
                        onClick = { onQuickAction("Hubungi") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // 5. Bagian "Riwayat"
        FadeSlideIn(delayMillis = 320) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Riwayat",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )

                Spacer(modifier = Modifier.height(12.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.cardSurface),
                    border = BorderStroke(1.dp, colors.cardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    when {
                        !isDemo && uiState.isLoading -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.dp,
                                    color = Terakota
                                )
                            }
                        }
                        uiState.historyItems.isEmpty() -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Belum ada riwayat pengecekan",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Konfirmasi kondisi di atas akan tercatat otomatis di sini.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                        else -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                            ) {
                                uiState.historyItems.forEachIndexed { index, item ->
                                    GuardianHistoryRow(
                                        item = item,
                                        onClick = { onHistoryItemClick(item) }
                                    )
                                    if (index < uiState.historyItems.size - 1) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                            color = colors.divider
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Banner komposit interaktif permintaan ketuk pintu Oma/Opa.
 * Menempelkan dua tombol "Oma aman" dan "Butuh bantuan" di bagian bawah.
 */
@Composable
private fun GuardianAlertBannerCard(
    isDemo: Boolean = com.chat.ketukprojectmap.BuildConfig.DEMO_MODE,
    elderName: String,
    elderCallName: String = "Oma",
    status: GuardianCheckStatus,
    onConfirmSafe: () -> Unit,
    onHelpRequested: () -> Unit
) {
    val colors = KetukTheme.colors

    val (cardBg, borderStrokeColor) = when (status) {
        GuardianCheckStatus.IDLE -> Terakota.copy(alpha = 0.12f) to Terakota.copy(alpha = 0.35f)
        GuardianCheckStatus.SAFE_CONFIRMED -> colors.accentGreen.copy(alpha = 0.12f) to colors.accentGreen.copy(alpha = 0.40f)
        GuardianCheckStatus.HELP_REQUESTED -> Terakota.copy(alpha = 0.18f) to Terakota
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.dp, borderStrokeColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(42.dp),
                    shape = CircleShape,
                    color = when (status) {
                        GuardianCheckStatus.IDLE -> Terakota.copy(alpha = 0.20f)
                        GuardianCheckStatus.SAFE_CONFIRMED -> colors.accentGreen.copy(alpha = 0.20f)
                        GuardianCheckStatus.HELP_REQUESTED -> Terakota.copy(alpha = 0.25f)
                    }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when (status) {
                                GuardianCheckStatus.IDLE -> Icons.Rounded.NotificationImportant
                                GuardianCheckStatus.SAFE_CONFIRMED -> Icons.Rounded.CheckCircle
                                GuardianCheckStatus.HELP_REQUESTED -> Icons.Rounded.Warning
                            },
                            contentDescription = null,
                            tint = if (status == GuardianCheckStatus.SAFE_CONFIRMED) colors.accentGreen else Terakota,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (status) {
                            GuardianCheckStatus.IDLE -> "Tolong ketuk pintu $elderName"
                            GuardianCheckStatus.SAFE_CONFIRMED -> if (isDemo) {
                                "Pengecekan selesai: $elderName Aman"
                            } else {
                                "$elderName dalam kondisi aman"
                            }
                            GuardianCheckStatus.HELP_REQUESTED -> if (isDemo) {
                                "Bantuan darurat dilaporkan"
                            } else {
                                "Bantuan darurat dilaporkan ke keluarga"
                            }
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 2,
                        lineHeight = 20.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = when (status) {
                            GuardianCheckStatus.IDLE -> "$elderName belum merespons. Bisa bantu cek ke rumahnya?"
                            GuardianCheckStatus.SAFE_CONFIRMED -> if (isDemo) {
                                "Terima kasih sudah mengecek langsung! Kabar baik telah dikirim ke keluarga."
                            } else {
                                "Tidak ada permintaan ketuk pintu saat ini."
                            }
                            GuardianCheckStatus.HELP_REQUESTED -> "Peringatan darurat telah diteruskan ke keluarga dan pihak terkait."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        lineHeight = 18.sp
                    )
                }
            }

            // Pada mode full:
            // - SAFE_CONFIRMED: tidak menampilkan tombol (kondisi tenang).
            // - HELP_REQUESTED: tampilkan 1 tombol "Tandai <Oma/Opa> Sudah Aman".
            // - IDLE (L3 aktif): tampilkan 2 tombol "<Oma/Opa> aman" & "Butuh bantuan".
            // Pada mode demo: tetap tampilkan 2 tombol agar mudah disimulasikan.
            if (!isDemo && status == GuardianCheckStatus.HELP_REQUESTED) {
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onConfirmSafe,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.chipAman,
                        contentColor = colors.textPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Tandai $elderCallName Sudah Aman",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else if (isDemo || status == GuardianCheckStatus.IDLE) {
                Spacer(modifier = Modifier.height(14.dp))

                // Baris / Kolom Tombol Aksi "<Oma/Opa> aman" & "Butuh bantuan"
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val fontScale = LocalDensity.current.fontScale
                    // Pada layar sempit (< 270dp di dalam kartu) atau fontScale > 1.15f, susun ke bawah agar teks utuh dan tidak terpotong
                    val stackVertically = maxWidth < 270.dp || fontScale > 1.15f

                    if (stackVertically) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onConfirmSafe,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.chipAman,
                                    contentColor = colors.textPrimary
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "$elderCallName aman",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Button(
                                onClick = onHelpRequested,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.cardWali,
                                    contentColor = Terakota
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PriorityHigh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Butuh bantuan",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onConfirmSafe,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.chipAman,
                                    contentColor = colors.textPrimary
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "$elderCallName aman",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Button(
                                onClick = onHelpRequested,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.cardWali,
                                    contentColor = Terakota
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PriorityHigh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Butuh bantuan",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuardianQuickActionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    backgroundColor: androidx.compose.ui.graphics.Color,
    iconColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = KetukTheme.colors

    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        border = BorderStroke(1.dp, colors.cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(36.dp),
                shape = CircleShape,
                color = iconColor.copy(alpha = 0.20f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )
        }
    }
}

@Composable
private fun GuardianHistoryRow(
    item: ActivityItem,
    onClick: () -> Unit
) {
    val colors = KetukTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(if (item.level == EscalationLevel.L3) Terakota else colors.accentGreen)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.timestamp,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }

        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun BoxWithConstraintsScope.GuardianBottomNavBar(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit
) {
    val colors = KetukTheme.colors
    val tabs = listOf(
        GuardianBottomNavItem(0, "Beranda", R.drawable.nav_home),
        GuardianBottomNavItem(1, "Lokasi", R.drawable.nav_lokasi),
        GuardianBottomNavItem(2, "Profil", R.drawable.nav_profil)
    )

    val sidePadding = 16.dp
    val pillInset = 4.dp
    val slotWidth = (maxWidth - sidePadding * 2) / tabs.size

    val pillOffset by animateDpAsState(
        targetValue = sidePadding + slotWidth * selectedTab + pillInset,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "guardianPillOffset"
    )

    Surface(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth(),
        color = colors.barBackground,
        shadowElevation = 8.dp
    ) {
        Box(
            modifier = Modifier
                .navigationBarsPadding()
                .fillMaxWidth()
                .height(64.dp)
        ) {
            Box(
                modifier = Modifier
                    .offset(x = pillOffset)
                    .width(slotWidth - pillInset * 2)
                    .height(44.dp)
                    .align(Alignment.CenterStart)
                    .background(colors.activePill, RoundedCornerShape(50))
            )

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = sidePadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clickable(
                                onClick = { onTabSelected(tab.index) },
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(tab.iconRes),
                            contentDescription = tab.label,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }
            }
        }
    }
}

@Preview(name = "Guardian Home - Light", showBackground = true)
@Composable
private fun PreviewGuardianHomeLight() {
    KetukTheme(darkTheme = false) {
        GuardianHomeScreen()
    }
}

@Preview(name = "Guardian Home - Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun PreviewGuardianHomeDark() {
    KetukTheme(darkTheme = true) {
        GuardianHomeScreen()
    }
}

@Preview(name = "Guardian Home - 320dp", widthDp = 320, heightDp = 640, showBackground = true)
@Composable
private fun PreviewGuardianHome320() {
    KetukTheme(darkTheme = false) {
        GuardianHomeScreen()
    }
}

@Preview(name = "Guardian Home - 360dp", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun PreviewGuardianHome360() {
    KetukTheme(darkTheme = false) {
        GuardianHomeScreen()
    }
}

@Preview(name = "Guardian Home - Aksesibilitas 360dp fontScale 1.3", widthDp = 360, heightDp = 800, fontScale = 1.3f, showBackground = true)
@Composable
private fun PreviewGuardianHomeAccessibility() {
    KetukTheme(darkTheme = false) {
        GuardianHomeScreen()
    }
}
