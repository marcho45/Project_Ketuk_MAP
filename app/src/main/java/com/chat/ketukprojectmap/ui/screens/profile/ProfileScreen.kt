package com.chat.ketukprojectmap.ui.screens.profile

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chat.ketukprojectmap.R
import com.chat.ketukprojectmap.data.dummy.DummyData
import com.chat.ketukprojectmap.ui.components.FadeSlideIn
import com.chat.ketukprojectmap.ui.components.KetukDarkModeCard
import com.chat.ketukprojectmap.ui.components.KetukLogoutButton
import com.chat.ketukprojectmap.ui.components.SyncStatusBadge
import com.chat.ketukprojectmap.ui.components.elderAvatarDrawable
import com.chat.ketukprojectmap.ui.theme.*
import kotlinx.coroutines.launch

// TODO(tim): Layar Profil Wali tidak punya frame khusus di Figma 04; diisi kartu info akun Wali, Oma Diyas, dan tombol Keluar
@Composable
fun ProfileScreen(
    onLogout: () -> Unit = {},
    viewModel: ProfileViewModel = viewModel()
) {
    val isDemo = com.chat.ketukprojectmap.BuildConfig.DEMO_MODE
    val isLoggingOut by viewModel.isLoggingOut.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val syncUiState by viewModel.syncUiState.collectAsState()
    var showLogoutDialog by rememberSaveable { mutableStateOf(false) }
    var showEditProfileDialog by rememberSaveable { mutableStateOf(false) }
    var editFullName by rememberSaveable { mutableStateOf("") }
    var editPhone by rememberSaveable { mutableStateOf("") }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val waliAccount = DummyData.demoAccounts.first()
    val demoElder = DummyData.defaultElder
    val demoGuardian = DummyData.primaryGuardian

    val displayName = if (isDemo) DummyData.defaultWaliName else uiState.fullName
    val displayRole = if (isDemo) waliAccount.roleLabel else uiState.roleLabel
    val displayEmail = if (isDemo) waliAccount.email else uiState.email
    val displayPhone = if (isDemo) "+62 812 3456 7890" else uiState.phone

    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val colors = KetukTheme.colors

    LaunchedEffect(uiState.errorMessage) {
        val err = uiState.errorMessage
        if (!isDemo && !err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(err)
            viewModel.clearError()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 64.dp + navBarInset + 24.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            FadeSlideIn(delayMillis = 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Profil Wali",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!isDemo) {
                        TextButton(
                            onClick = {
                                editFullName = if (displayName == "Pengguna Ketuk") "" else displayName
                                editPhone = if (displayPhone == "-") "" else displayPhone
                                showEditProfileDialog = true
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit Profil",
                                tint = Terakota,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Edit Profil",
                                color = Terakota,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Kartu Akun Wali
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
                                    text = displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Terakota.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = displayRole,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Terakota
                                    )
                                }
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 14.dp),
                            color = colors.cardBorder
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Email,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = displayEmail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Phone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = displayPhone,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Kartu Lansia yang Dipantau
            FadeSlideIn(delayMillis = 160) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Lansia yang dipantau",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    val roomElder = uiState.activeElder
                    val roomGuardian = uiState.activeGuardian

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = colors.cardSurface),
                        border = BorderStroke(1.dp, colors.cardBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        if (!isDemo && roomElder == null) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "Belum ada data lansia tersimpan",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Tambahkan profil Oma/Opa dari Beranda untuk mulai memantau.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                        } else {
                            val elderTitle = if (isDemo) {
                                "${demoElder.nickname} (${demoElder.fullName})"
                            } else {
                                "${roomElder!!.callName} (${roomElder.fullName})"
                            }
                            val elderSub = if (isDemo) {
                                "${demoElder.age} Tahun • Baterai HP ${demoElder.batteryPercent}%"
                            } else {
                                "${roomElder!!.age} Tahun • Baterai HP ${roomElder.batteryLevel}%"
                            }
                            val elderAddr = if (isDemo) {
                                "${demoElder.area} - ${demoElder.address}"
                            } else {
                                roomElder!!.address.ifBlank { "Alamat belum diisi" }
                            }
                            val guardianLine = if (isDemo) {
                                "Penjaga terdekat: ${demoGuardian.name} (${demoGuardian.distanceText})"
                            } else if (roomGuardian != null) {
                                "Penjaga terdekat: ${roomGuardian.name} (${roomGuardian.distanceMeters} m)"
                            } else {
                                "Penjaga terdekat: Belum dipilih"
                            }

                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Image(
                                        painter = painterResource(
                                            elderAvatarDrawable(if (isDemo) "Oma" else roomElder!!.callName)
                                        ),
                                        contentDescription = elderTitle,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(CircleShape),
                                        contentScale = ContentScale.Crop
                                    )

                                    Spacer(modifier = Modifier.width(14.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = elderTitle,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = elderSub,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                        )
                                    }
                                }

                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    color = colors.cardBorder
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
                                        text = elderAddr,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = Terakota,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = guardianLine,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!isDemo) {
                Spacer(modifier = Modifier.height(16.dp))

                FadeSlideIn(delayMillis = 200) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = colors.cardSurface),
                        border = BorderStroke(1.dp, colors.cardBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Sync,
                                        contentDescription = null,
                                        tint = Terakota,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Status Sinkronisasi",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary
                                    )
                                }
                                SyncStatusBadge(state = syncUiState)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Sinkron terakhir: ${uiState.lastSyncedLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // TODO(tim): tidak ada di Figma
            FadeSlideIn(delayMillis = 240) {
                KetukDarkModeCard()
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Tombol Keluar
            FadeSlideIn(delayMillis = 320) {
                KetukLogoutButton(
                    onClick = { showLogoutDialog = true },
                    isLoggingOut = isLoggingOut
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 80.dp)
        )
    }

    // Dialog Edit Profil (khusus flavor full)
    if (!isDemo && showEditProfileDialog) {
        val cleanPhone = editPhone.filter { it.isDigit() }
        val isPhoneValid = editPhone.isBlank() || cleanPhone.length in 9..13
        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            containerColor = colors.cardSurface,
            title = {
                Text(
                    text = "Edit Profil Wali",
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editFullName,
                        onValueChange = { editFullName = it.take(60) },
                        label = { Text("Nama Lengkap") },
                        singleLine = true,
                        isError = editFullName.isBlank(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editPhone,
                        onValueChange = { editPhone = it.filter { ch -> ch.isDigit() || ch == '+' }.take(15) },
                        label = { Text("Nomor HP") },
                        singleLine = true,
                        isError = !isPhoneValid,
                        supportingText = if (!isPhoneValid) {
                            { Text("Nomor HP harus 9–13 digit") }
                        } else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = editFullName.isNotBlank() && isPhoneValid && !uiState.isSaving,
                    onClick = {
                        viewModel.updateProfile(editFullName, editPhone) { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                        showEditProfileDialog = false
                    }
                ) {
                    Text("Simpan", color = Terakota, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) {
                    Text("Batal", color = colors.textSecondary)
                }
            }
        )
    }

    // Dialog konfirmasi logout
    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = colors.cardSurface,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textPrimary,
            title = {
                Text(
                    text = "Keluar dari akun?",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        viewModel.logout(onDone = onLogout)
                    }
                ) {
                    Text(
                        text = "Keluar",
                        color = Terakota,
                        fontWeight = FontWeight.Medium
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text(
                        text = "Batal",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Normal
                    )
                }
            },
            shape = RoundedCornerShape(16.dp)
        )
    }
}

@Preview(showBackground = true)
@Composable
fun ProfileScreenPreview() {
    KetukTheme {
        ProfileScreen()
    }
}

@Preview(name = "Mode Gelap", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun ProfileScreenDarkPreview() {
    KetukTheme(darkTheme = true) {
        ProfileScreen()
    }
}


