package com.chat.ketukprojectmap.ui.screens.guardian

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chat.ketukprojectmap.R
import com.chat.ketukprojectmap.data.dummy.DummyData
import com.chat.ketukprojectmap.ui.components.FadeSlideIn
import com.chat.ketukprojectmap.ui.components.KetukDarkModeCard
import com.chat.ketukprojectmap.ui.components.KetukLogoutButton
import com.chat.ketukprojectmap.ui.components.SyncStatusBadge
import com.chat.ketukprojectmap.ui.components.elderAvatarDrawable
import com.chat.ketukprojectmap.ui.screens.profile.ProfileViewModel
import com.chat.ketukprojectmap.ui.theme.KetukTheme
import com.chat.ketukprojectmap.ui.theme.Terakota
import kotlinx.coroutines.launch

// TODO(tim): Layar Profil Penjaga tidak memiliki frame khusus di Figma 05;
// dibuat mengikuti sistem desain Ketuk, memuat info Markolintang, lansia yang dijaga, switch tema, dan logout
@Composable
fun GuardianProfileScreen(
    onLogout: () -> Unit = {},
    viewModel: GuardianViewModel = viewModel(),
    profileViewModel: ProfileViewModel = viewModel(),
    snackbarHostState: SnackbarHostState? = null
) {
    val isDemo = com.chat.ketukprojectmap.BuildConfig.DEMO_MODE
    val colors = KetukTheme.colors
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsState()
    val syncUiState by viewModel.syncUiState.collectAsState()
    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val isLoggingOut by profileViewModel.isLoggingOut.collectAsState()
    var showLogoutDialog by rememberSaveable { mutableStateOf(false) }
    var showEditDialog by rememberSaveable { mutableStateOf(false) }
    var editName by rememberSaveable { mutableStateOf("") }
    var editPhone by rememberSaveable { mutableStateOf("") }

    val guardianName = if (isDemo) DummyData.primaryGuardian.name else uiState.guardianName
    val guardianEmail = if (isDemo) "penjaga@ketuk.app" else uiState.guardianEmail
    val guardianPhone = if (isDemo) DummyData.primaryGuardian.phone else uiState.guardianPhone
    val elderDisplayName = if (isDemo) {
        "${DummyData.defaultElder.nickname} (${DummyData.defaultElder.fullName})"
    } else if (uiState.elderFullName.isNotBlank() && uiState.elderFullName != "-") {
        "${uiState.elderName} (${uiState.elderFullName})"
    } else {
        uiState.elderName
    }
    val elderSubtitle = if (isDemo) {
        "${DummyData.defaultElder.age} Tahun • 170 m darimu"
    } else if (uiState.elderAge > 0) {
        "${uiState.elderAge} Tahun • ${uiState.guardianDistanceText} darimu"
    } else {
        "Belum terhubung ke profil Oma/Opa"
    }
    val elderAddressLine = if (isDemo) {
        "${DummyData.defaultElder.area} - ${DummyData.defaultElder.address}"
    } else {
        uiState.elderAddress
    }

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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Profil Penjaga",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    if (!isDemo) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Sinkron terakhir: ${uiState.lastSyncedLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }
                if (!isDemo) {
                    Spacer(modifier = Modifier.width(8.dp))
                    SyncStatusBadge(state = syncUiState)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // KARTU 1: Info Akun Penjaga
        FadeSlideIn(delayMillis = 80) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = colors.cardSurface),
                border = BorderStroke(1.dp, colors.cardBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            modifier = Modifier.size(56.dp),
                            shape = CircleShape,
                            color = Terakota.copy(alpha = 0.15f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = Terakota,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = guardianName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Terakota.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "Penjaga Terdekat",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Terakota
                                )
                            }
                        }

                        if (!isDemo) {
                            IconButton(
                                onClick = {
                                    editName = guardianName
                                    editPhone = if (guardianPhone == "-") "" else guardianPhone
                                    showEditDialog = true
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit Profil Penjaga",
                                    tint = Terakota
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 14.dp),
                        color = colors.divider
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Email,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = guardianEmail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Phone,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = guardianPhone,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // KARTU 2: Status Kesediaan & Radius
        FadeSlideIn(delayMillis = 160) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = colors.cardSurface),
                border = BorderStroke(1.dp, colors.cardBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            modifier = Modifier.size(40.dp),
                            shape = CircleShape,
                            color = colors.accentGreen.copy(alpha = 0.15f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = colors.accentGreen,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Status Penjaga",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Siap Membantu • Aktif",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.accentGreen,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = if (isDemo) {
                            "Radius kesiapan 200 m di sekitar Jl. Syeckh Nawawi Albantani. Notifikasi ketuk pintu akan langsung berdering saat eskalasi L3."
                        } else {
                            "Radius kesiapan ${uiState.guardianDistanceText} di sekitar $elderAddressLine. Notifikasi ketuk pintu akan langsung berdering saat eskalasi L3."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // KARTU 3: Lansia yang Dipantau
        FadeSlideIn(delayMillis = 240) {
            Column {
                Text(
                    text = "Lansia yang dipantau",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )

                Spacer(modifier = Modifier.height(10.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.cardSurface),
                    border = BorderStroke(1.dp, colors.cardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(
                                    elderAvatarDrawable(if (isDemo) "Oma" else uiState.elderCallName)
                                ),
                                contentDescription = elderDisplayName,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = elderDisplayName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = elderSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = colors.divider
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Home,
                                contentDescription = null,
                                tint = colors.accentGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = elderAddressLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textPrimary
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // KARTU 4: Pengaturan Mode Gelap
        FadeSlideIn(delayMillis = 320) {
            KetukDarkModeCard()
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Tombol Keluar (Logout)
        FadeSlideIn(delayMillis = 400) {
            KetukLogoutButton(
                onClick = {
                    if (!isLoggingOut) {
                        showLogoutDialog = true
                    }
                },
                isLoggingOut = isLoggingOut,
                text = "Keluar",
                loadingText = "Keluar..."
            )
        }
    }

    // Dialog Edit Profil Penjaga (khusus flavor full)
    if (showEditDialog && !isDemo) {
        AlertDialog(
            onDismissRequest = {
                if (!uiState.isSubmitting) showEditDialog = false
            },
            containerColor = colors.cardSurface,
            title = {
                Text(
                    text = "Edit Profil Penjaga",
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Nama Lengkap") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editPhone,
                        onValueChange = { editPhone = it },
                        label = { Text("Nomor Telepon") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !uiState.isSubmitting && editName.isNotBlank(),
                    onClick = {
                        viewModel.updateGuardianProfile(editName, editPhone) { msg ->
                            showEditDialog = false
                            scope.launch {
                                snackbarHostState?.currentSnackbarData?.dismiss()
                                snackbarHostState?.showSnackbar(msg)
                            }
                        }
                    }
                ) {
                    Text(
                        text = if (uiState.isSubmitting) "Menyimpan..." else "Simpan",
                        color = Terakota,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !uiState.isSubmitting,
                    onClick = { showEditDialog = false }
                ) {
                    Text("Batal", color = colors.textSecondary)
                }
            }
        )
    }

    // Dialog Konfirmasi Keluar
    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isLoggingOut) {
                    showLogoutDialog = false
                }
            },
            containerColor = colors.cardSurface,
            title = {
                Text(
                    text = "Keluar dari Akun Penjaga?",
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            },
            text = {
                Text(
                    text = "Anda akan kembali ke layar masuk dan pemantauan siaga ketuk pintu akan dinonaktifkan.",
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isLoggingOut,
                    onClick = {
                        profileViewModel.logout {
                            showLogoutDialog = false
                            onLogout()
                        }
                    }
                ) {
                    if (isLoggingOut) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Terakota
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = if (isLoggingOut) "Sedang keluar..." else "Ya, Keluar",
                        color = Terakota,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isLoggingOut,
                    onClick = { showLogoutDialog = false }
                ) {
                    Text(
                        text = "Batal",
                        color = colors.textSecondary
                    )
                }
            }
        )
    }
}

@Preview(name = "Profil Penjaga - Light", showBackground = true)
@Composable
private fun PreviewGuardianProfileLight() {
    KetukTheme(darkTheme = false) {
        GuardianProfileScreen()
    }
}

@Preview(name = "Profil Penjaga - Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun PreviewGuardianProfileDark() {
    KetukTheme(darkTheme = true) {
        GuardianProfileScreen()
    }
}

@Preview(name = "Profil Penjaga - 320dp", widthDp = 320, heightDp = 640, showBackground = true)
@Composable
private fun PreviewGuardianProfile320() {
    KetukTheme(darkTheme = false) {
        GuardianProfileScreen()
    }
}

@Preview(name = "Profil Penjaga - 360dp", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun PreviewGuardianProfile360() {
    KetukTheme(darkTheme = false) {
        GuardianProfileScreen()
    }
}

@Preview(name = "Profil Penjaga - Aksesibilitas 360dp fontScale 1.3", widthDp = 360, heightDp = 800, fontScale = 1.3f, showBackground = true)
@Composable
private fun PreviewGuardianProfileAccessibility() {
    KetukTheme(darkTheme = false) {
        GuardianProfileScreen()
    }
}
