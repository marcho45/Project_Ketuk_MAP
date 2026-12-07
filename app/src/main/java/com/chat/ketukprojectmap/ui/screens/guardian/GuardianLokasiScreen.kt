package com.chat.ketukprojectmap.ui.screens.guardian

import android.Manifest
import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chat.ketukprojectmap.R
import com.chat.ketukprojectmap.data.dummy.DummyData
import com.chat.ketukprojectmap.data.nativehelper.LocationHelper
import com.chat.ketukprojectmap.data.nativehelper.NativeIntentHelper
import com.chat.ketukprojectmap.ui.components.FadeSlideIn
import com.chat.ketukprojectmap.ui.components.KetukOsmMap
import com.chat.ketukprojectmap.ui.components.SyncStatusBadge
import com.chat.ketukprojectmap.ui.components.elderAvatarDrawable
import com.chat.ketukprojectmap.ui.components.rememberKetukOsmMapController
import com.chat.ketukprojectmap.ui.theme.KetukTheme
import com.chat.ketukprojectmap.ui.theme.Terakota
import kotlinx.coroutines.launch

/**
 * Tab 1 Penjaga: Lokasi Oma Diyas (Sesuai 05. Core Phase Penjaga.png frame 2).
 */
@Composable
fun GuardianLokasiScreen(
    viewModel: GuardianViewModel = viewModel(),
    onOpenLocationHistory: () -> Unit = {},
    snackbarHostState: SnackbarHostState? = null
) {
    val isDemo = com.chat.ketukprojectmap.BuildConfig.DEMO_MODE
    val colors = KetukTheme.colors
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val syncUiState by viewModel.syncUiState.collectAsState()
    val mapController = rememberKetukOsmMapController()

    val elderName = if (isDemo) DummyData.defaultElder.nickname else uiState.elderName
    val elderAddress = if (isDemo) DummyData.defaultElder.address else uiState.elderAddress
    val safetyBadge = if (isDemo) DummyData.defaultElder.safetyBadge else uiState.elderSafetyBadge
    val distanceText = if (isDemo) "170 m" else uiState.guardianDistanceText
    val lastUpdateText = if (isDemo) DummyData.defaultElder.lastLocationUpdate else uiState.lastLocationUpdateLabel
    val badgeColor = if (!isDemo && uiState.elderIsAlert) Terakota else colors.accentGreen

    fun showFeedback(msg: String) {
        scope.launch {
            snackbarHostState?.currentSnackbarData?.dismiss()
            snackbarHostState?.showSnackbar(msg)
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            viewModel.recordVisitLocation { showFeedback(it) }
        } else {
            showFeedback("Izin lokasi ditolak. Aktifkan izin lokasi untuk mencatat kunjungan GPS.")
        }
    }

    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 64.dp + navBarInset + 32.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        // Judul Tab + SyncStatusBadge
        FadeSlideIn(delayMillis = 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Lokasi $elderName",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                if (!isDemo) {
                    Spacer(modifier = Modifier.width(8.dp))
                    SyncStatusBadge(state = syncUiState)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Kartu Profil Oma Melayang di Atas Peta
        FadeSlideIn(delayMillis = 80) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (isDemo) {
                            showFeedback("Simulasi Mockup: Oma Diyas berada di rumah dalam radius aman")
                        } else {
                            mapController.recenter(uiState.latestLatitude, uiState.latestLongitude)
                            showFeedback("Memusatkan peta ke lokasi $elderName")
                        }
                    },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = colors.cardSurface),
                border = BorderStroke(1.dp, colors.cardBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(
                            elderAvatarDrawable(if (isDemo) "Oma" else uiState.elderCallName)
                        ),
                        contentDescription = elderName,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = badgeColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = safetyBadge,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "$elderName $distanceText darimu",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        Text(
                            text = "Lokasi • $elderAddress",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }

                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Viewport Peta (Statis di demo, OSMDroid interaktif di full) dengan Kontrol Melayang
        FadeSlideIn(delayMillis = 160) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(BorderStroke(1.dp, colors.cardBorder), RoundedCornerShape(20.dp))
            ) {
                if (isDemo) {
                    Image(
                        painter = painterResource(R.drawable.peta_lokasi),
                        contentDescription = "Peta Lokasi $elderName",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    KetukOsmMap(
                        latitude = uiState.latestLatitude,
                        longitude = uiState.latestLongitude,
                        markerTitle = elderName,
                        markerSnippet = elderAddress,
                        controller = mapController,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Tombol Kontrol Peta (Kanan Bawah: Kompas/Recenter, +, -)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Kompas / Pusatkan
                    MapControlButton(
                        icon = Icons.Rounded.Explore,
                        contentDescription = "Pusatkan Peta",
                        onClick = {
                            if (isDemo) {
                                showFeedback("Simulasi Mockup: Kompas diarahkan ke Utara")
                            } else {
                                mapController.recenter(uiState.latestLatitude, uiState.latestLongitude)
                            }
                        }
                    )

                    // Zoom In (+)
                    MapControlButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Perbesar Peta",
                        onClick = {
                            if (isDemo) {
                                showFeedback("Simulasi Mockup: Perbesar peta (+)")
                            } else {
                                mapController.zoomIn()
                            }
                        }
                    )

                    // Zoom Out (-)
                    MapControlButton(
                        icon = Icons.Rounded.Remove,
                        contentDescription = "Perkecil Peta",
                        onClick = {
                            if (isDemo) {
                                showFeedback("Simulasi Mockup: Perkecil peta (-)")
                            } else {
                                mapController.zoomOut()
                            }
                        }
                    )
                }

                // Keterangan Update Waktu Terakhir (Kiri Bawah)
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = colors.cardSurface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, colors.cardBorder),
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccessTime,
                            contentDescription = null,
                            tint = Terakota,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Lokasi terakhir: $lastUpdateText",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = colors.textPrimary
                        )
                    }
                }
            }
        }

        // Aksi Native Lokasi (khusus flavor full): Buka Rute, Hubungi Wali, Catat Lokasi Kunjungan
        if (!isDemo) {
            Spacer(modifier = Modifier.height(14.dp))
            FadeSlideIn(delayMillis = 200) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val opened = NativeIntentHelper.openMapsRoute(
                                    context = context,
                                    latitude = uiState.latestLatitude,
                                    longitude = uiState.latestLongitude,
                                    label = elderName
                                )
                                if (!opened) {
                                    showFeedback("Aplikasi peta tidak tersedia di perangkat ini.")
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Terakota)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Navigation,
                                contentDescription = null,
                                tint = colors.onAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Buka Rute",
                                color = colors.onAccent,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                if (uiState.waliPhone.isBlank()) {
                                    showFeedback("Nomor telepon Wali belum tersedia.")
                                } else {
                                    val opened = NativeIntentHelper.openPhoneDialer(context, uiState.waliPhone)
                                    if (!opened) {
                                        showFeedback("Gagal membuka aplikasi telepon.")
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, colors.cardBorder)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = null,
                                tint = colors.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Hubungi Wali",
                                color = colors.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            if (LocationHelper.hasLocationPermission(context)) {
                                viewModel.recordVisitLocation { showFeedback(it) }
                            } else {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        },
                        enabled = !uiState.isFetchingGps,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Terakota.copy(alpha = 0.5f))
                    ) {
                        if (uiState.isFetchingGps) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Terakota
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = null,
                                tint = Terakota,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (uiState.isFetchingGps) "Mengambil GPS..." else "Catat Lokasi Kunjungan",
                            color = Terakota,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Kartu Navigasi ke "Riwayat Lokasi" 7 Hari
        FadeSlideIn(delayMillis = 240) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenLocationHistory),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = colors.cardSurface),
                border = BorderStroke(1.dp, colors.cardBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Riwayat Lokasi",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Lihat pergerakan $elderName dalam 7 hari terakhir",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }

                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Buka Riwayat Lokasi",
                        tint = Terakota,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MapControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    val colors = KetukTheme.colors
    Surface(
        onClick = onClick,
        modifier = Modifier
            .size(38.dp)
            .shadow(3.dp, CircleShape),
        shape = CircleShape,
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = colors.textPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Preview(name = "Guardian Lokasi - Light", showBackground = true)
@Composable
private fun PreviewGuardianLokasiLight() {
    KetukTheme(darkTheme = false) {
        GuardianLokasiScreen()
    }
}

@Preview(name = "Guardian Lokasi - Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun PreviewGuardianLokasiDark() {
    KetukTheme(darkTheme = true) {
        GuardianLokasiScreen()
    }
}

@Preview(name = "Guardian Lokasi - 320dp", widthDp = 320, heightDp = 640, showBackground = true)
@Composable
private fun PreviewGuardianLokasi320() {
    KetukTheme(darkTheme = false) {
        GuardianLokasiScreen()
    }
}

@Preview(name = "Guardian Lokasi - 360dp", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun PreviewGuardianLokasi360() {
    KetukTheme(darkTheme = false) {
        GuardianLokasiScreen()
    }
}

@Preview(name = "Guardian Lokasi - Aksesibilitas 360dp fontScale 1.3", widthDp = 360, heightDp = 800, fontScale = 1.3f, showBackground = true)
@Composable
private fun PreviewGuardianLokasiAccessibility() {
    KetukTheme(darkTheme = false) {
        GuardianLokasiScreen()
    }
}
