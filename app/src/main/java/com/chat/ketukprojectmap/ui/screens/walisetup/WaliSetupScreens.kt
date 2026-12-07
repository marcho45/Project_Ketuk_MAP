package com.chat.ketukprojectmap.ui.screens.walisetup

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chat.ketukprojectmap.R
import com.chat.ketukprojectmap.data.dummy.CircleMember
import com.chat.ketukprojectmap.data.dummy.DummyData
import com.chat.ketukprojectmap.data.dummy.ElderGender
import com.chat.ketukprojectmap.data.local.entity.CircleMemberEntity
import com.chat.ketukprojectmap.data.local.entity.GuardianEntity
import com.chat.ketukprojectmap.ui.components.FadeSlideIn
import com.chat.ketukprojectmap.ui.components.KetukButton
import com.chat.ketukprojectmap.ui.components.QrBitmapGenerator
import com.chat.ketukprojectmap.ui.components.staggerDelay
import com.chat.ketukprojectmap.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Setup 1 Wali (`02. Initial Phase Wali.png` - Frame 2):
 * Layar Form "Detail Oma/Opa" dengan validasi wajib dan validasi rentang umur 40–120 tahun.
 */
@Composable
fun DetailOmaOpaScreen(
    onNavigateBack: () -> Unit,
    onContinue: () -> Unit,
    setupViewModel: WaliSetupViewModel = viewModel()
) {
    val isDemo = com.chat.ketukprojectmap.BuildConfig.DEMO_MODE
    val uiState by setupViewModel.uiState.collectAsState()
    val colors = KetukTheme.colors

    var waliName by rememberSaveable {
        mutableStateOf(if (isDemo) DummyData.defaultWaliName else "")
    }
    var selectedGenderName by rememberSaveable { mutableStateOf(ElderGender.OMA.name) }
    var elderName by rememberSaveable {
        mutableStateOf(if (isDemo) DummyData.defaultElder.fullName else "")
    }
    var elderAgeText by rememberSaveable {
        mutableStateOf(if (isDemo) DummyData.defaultElder.age.toString() else "")
    }
    var elderAddress by rememberSaveable { mutableStateOf("") }
    var initializedFromRoom by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.isLoading, uiState.waliDisplayName, uiState.activeElder) {
        if (!isDemo && !uiState.isLoading && !initializedFromRoom) {
            if (waliName.isBlank() && uiState.waliDisplayName.isNotBlank()) {
                waliName = uiState.waliDisplayName
            }
            uiState.activeElder?.let { elder ->
                if (elderName.isBlank()) elderName = elder.fullName
                if (elderAgeText.isBlank()) elderAgeText = elder.age.toString()
                if (elderAddress.isBlank()) elderAddress = elder.address
                selectedGenderName = if (elder.callName.equals("Opa", ignoreCase = true)) {
                    ElderGender.OPA.name
                } else {
                    ElderGender.OMA.name
                }
            }
            initializedFromRoom = true
        }
    }

    val selectedGender = remember(selectedGenderName) {
        ElderGender.valueOf(selectedGenderName)
    }

    val waliNameError = if (waliName.isBlank()) "Nama wali tidak boleh kosong" else null
    val elderNameError = if (elderName.isBlank()) "Nama ${selectedGender.label} tidak boleh kosong" else null
    val ageInt = elderAgeText.toIntOrNull()
    val elderAgeError = when {
        elderAgeText.isBlank() -> "Umur ${selectedGender.label} wajib diisi"
        ageInt == null -> "Umur hanya boleh berisi angka"
        ageInt < 40 || ageInt > 120 -> "Umur harus berada di rentang 40–120 tahun"
        else -> null
    }

    val isFormValid = waliNameError == null && elderNameError == null && elderAgeError == null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
            .systemBarsPadding()
            .imePadding()
    ) {
        Spacer(modifier = Modifier.height(24.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            FadeSlideIn(delayMillis = 0) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Detail Oma/Opa",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Isi detailmu sebagai wali dan juga detail Oma/Opa\nagar Ketuk dapat menyapa !",
                        fontSize = 12.sp,
                        color = colors.textPrimary.copy(alpha = 0.8f),
                        lineHeight = 16.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 1. Field Nama Wali
            FadeSlideIn(delayMillis = 80) {
                SetupLabeledTextField(
                    label = "Masukkan nama anda",
                    value = waliName,
                    onValueChange = { waliName = it.take(60) },
                    keyboardType = KeyboardType.Text,
                    isError = waliNameError != null,
                    supportingText = waliNameError
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 2. Toggle Pill Opa / Oma
            FadeSlideIn(delayMillis = 160) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(1.dp, colors.divider)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ElderGender.entries.forEach { gender ->
                            val isSelected = selectedGender == gender
                            Surface(
                                onClick = { selectedGenderName = gender.name },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) Terakota else Color.Transparent
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = gender.label,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSelected) colors.onAccent else colors.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 3. Field Nama Oma/Opa & 4. Field Umur
            FadeSlideIn(delayMillis = 240) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SetupLabeledTextField(
                        label = "Masukkan nama ${selectedGender.label} anda",
                        value = elderName,
                        onValueChange = { elderName = it.take(60) },
                        keyboardType = KeyboardType.Text,
                        isError = elderNameError != null,
                        supportingText = elderNameError
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    SetupLabeledTextField(
                        label = "Masukkan umur ${selectedGender.label} anda",
                        value = elderAgeText,
                        onValueChange = { input ->
                            // Tolak karakter non-angka dan batasi 3 digit
                            val digitsOnly = input.filter { it.isDigit() }.take(3)
                            elderAgeText = digitsOnly
                        },
                        keyboardType = KeyboardType.Number,
                        isError = elderAgeError != null,
                        supportingText = elderAgeError,
                        trailingBadge = {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Terakota
                            ) {
                                Text(
                                    text = "Tahun",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onAccent,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }
                    )

                    if (!isDemo) {
                        Spacer(modifier = Modifier.height(14.dp))

                        SetupLabeledTextField(
                            label = "Alamat rumah ${selectedGender.label} (opsional)",
                            value = elderAddress,
                            onValueChange = { elderAddress = it.take(120) },
                            keyboardType = KeyboardType.Text,
                            isError = false,
                            supportingText = null
                        )
                    }
                }
            }

            if (!isDemo && !uiState.errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = uiState.errorMessage.orEmpty(),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(28.dp))
        }

        // TODO(tim): Tombol Lanjutkan ditambahkan agar form dapat disubmit ke tahap Circle Keluarga
        FadeSlideIn(
            delayMillis = 320,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp, vertical = 20.dp)
        ) {
            KetukButton(
                text = if (!isDemo && uiState.isSaving) "Menyimpan..." else "Lanjutkan",
                onClick = {
                    if (isDemo) {
                        onContinue()
                    } else {
                        setupViewModel.saveElderDetails(
                            waliName = waliName,
                            callName = selectedGender.label,
                            elderFullName = elderName,
                            age = ageInt ?: 65,
                            address = elderAddress,
                            onSuccess = onContinue
                        )
                    }
                },
                enabled = isFormValid && (!uiState.isSaving || isDemo)
            )
        }
    }
}

@Composable
private fun SetupLabeledTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType,
    isError: Boolean,
    supportingText: String?,
    trailingBadge: (@Composable () -> Unit)? = null
) {
    val colors = KetukTheme.colors
    val borderColor = if (isError) MaterialTheme.colorScheme.error else colors.divider
    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = colors.cardSurface,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        color = colors.textPrimary.copy(alpha = 0.45f)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                        textStyle = TextStyle(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.textPrimary
                        ),
                        cursorBrush = SolidColor(Terakota),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (trailingBadge != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    trailingBadge()
                }
            }
        }
        if (isError && !supportingText.isNullOrBlank()) {
            Text(
                text = supportingText,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 8.dp, top = 4.dp)
            )
        }
    }
}

/**
 * Setup 2 Wali (`02. Initial Phase Wali.png` - Frame 3):
 * Layar "Circle Keluarga" dengan daftar anggota, tombol "+ Tambah Anggota", dan kartu "Undang Keluarga Lain".
 */
@Composable
fun CircleKeluargaScreen(
    onNavigateBack: () -> Unit,
    onContinue: () -> Unit,
    setupViewModel: WaliSetupViewModel = viewModel()
) {
    val isDemo = com.chat.ketukprojectmap.BuildConfig.DEMO_MODE
    val uiState by setupViewModel.uiState.collectAsState()
    val colors = KetukTheme.colors
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // State khusus flavor demo (dipertahankan utuh untuk UTS)
    var hasAddedExtraMember by rememberSaveable { mutableStateOf(false) }
    val demoMembers = remember(hasAddedExtraMember) {
        if (hasAddedExtraMember) {
            DummyData.initialCircleMembers + CircleMember(
                id = "circle_4",
                name = "Kakak Raka",
                roleLabel = "Anggota",
                isLeader = false,
                phone = "+62 813 9988 7766"
            )
        } else {
            DummyData.initialCircleMembers
        }
    }

    // Dialog state khusus flavor full (Create / Update / Delete)
    var showAddOrEditDialog by rememberSaveable { mutableStateOf(false) }
    var editingMemberId by rememberSaveable { mutableStateOf<String?>(null) }
    var dialogName by rememberSaveable { mutableStateOf("") }
    var dialogRelation by rememberSaveable { mutableStateOf("Anggota") }
    var dialogPhone by rememberSaveable { mutableStateOf("") }
    var pendingDeleteMember by remember { mutableStateOf<CircleMemberEntity?>(null) }

    val totalCount = if (isDemo) demoMembers.size else uiState.circleMembers.size

    LaunchedEffect(uiState.errorMessage) {
        val err = uiState.errorMessage
        if (!isDemo && !err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(err)
            setupViewModel.clearError()
        }
    }

    Scaffold(
        containerColor = colors.screenBackground,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Spacer(modifier = Modifier.height(28.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 32.dp)
            ) {
                Spacer(modifier = Modifier.height(4.dp))

                FadeSlideIn(delayMillis = 0) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Circle Keluarga",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Kelola daftar keluarga yang bisa melihat\ndan menerima notifikasi",
                            fontSize = 12.sp,
                            color = colors.textPrimary.copy(alpha = 0.8f),
                            lineHeight = 16.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Kartu 1: Anggota Circle
                FadeSlideIn(delayMillis = 80) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = colors.cardSurface),
                        border = BorderStroke(1.dp, colors.divider),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Anggota Circle",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "$totalCount Anggota",
                                    fontSize = 11.sp,
                                    color = colors.textPrimary.copy(alpha = 0.5f)
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            if (isDemo) {
                                demoMembers.forEachIndexed { index, member ->
                                    CircleMemberRow(
                                        member = member,
                                        onClick = {
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    "Simulasi Mockup: Detail anggota ${member.name}"
                                                )
                                            }
                                        }
                                    )
                                    if (index < demoMembers.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(vertical = 8.dp),
                                            thickness = 0.8.dp,
                                            color = colors.divider.copy(alpha = 0.6f)
                                        )
                                    }
                                }
                            } else if (uiState.isLoading) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 20.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        color = Terakota,
                                        strokeWidth = 2.5.dp
                                    )
                                }
                            } else if (uiState.circleMembers.isEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Group,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Belum ada anggota Circle",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.textPrimary
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Tambahkan keluarga untuk ikut memantau Oma/Opa.",
                                        fontSize = 11.sp,
                                        color = colors.textSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            } else {
                                uiState.circleMembers.forEachIndexed { index, entity ->
                                    val memberUi = CircleMember(
                                        id = entity.id,
                                        name = entity.name,
                                        roleLabel = if (entity.phone.isNotBlank()) {
                                            "${entity.relation} \u2022 ${entity.phone}"
                                        } else {
                                            entity.relation
                                        },
                                        isLeader = entity.isLeader,
                                        phone = entity.phone
                                    )
                                    CircleMemberRow(
                                        member = memberUi,
                                        onClick = {},
                                        onEdit = if (!entity.isLeader) {
                                            {
                                                editingMemberId = entity.id
                                                dialogName = entity.name
                                                dialogRelation = entity.relation
                                                dialogPhone = entity.phone
                                                showAddOrEditDialog = true
                                            }
                                        } else null,
                                        onDelete = if (!entity.isLeader) {
                                            { pendingDeleteMember = entity }
                                        } else null
                                    )
                                    if (index < uiState.circleMembers.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(vertical = 8.dp),
                                            thickness = 0.8.dp,
                                            color = colors.divider.copy(alpha = 0.6f)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Tombol + Tambah Anggota
                            OutlinedButton(
                                onClick = {
                                    if (isDemo) {
                                        if (!hasAddedExtraMember) {
                                            hasAddedExtraMember = true
                                        }
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                "Simulasi Mockup: Tambah anggota keluarga ke Circle"
                                            )
                                        }
                                    } else {
                                        editingMemberId = null
                                        dialogName = ""
                                        dialogRelation = "Anggota"
                                        dialogPhone = ""
                                        showAddOrEditDialog = true
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, colors.divider),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = colors.cardSurface,
                                    contentColor = colors.textPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        modifier = Modifier.size(26.dp),
                                        shape = CircleShape,
                                        color = Terakota
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = null,
                                                tint = colors.onAccent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "Tambah Anggota",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = colors.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Kartu 2: Undang Keluarga Lain
                FadeSlideIn(delayMillis = 160) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = colors.cardSurface),
                        border = BorderStroke(1.dp, colors.divider),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Undang Keluarga Lain",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Bagikan QR code atau tautan undangan untuk\nmenambahkan anggota baru.",
                                fontSize = 11.sp,
                                color = colors.textPrimary.copy(alpha = 0.65f),
                                lineHeight = 14.sp
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            // QR tetap berlatar terang (qrCardWali) agar dapat dipindai di mode gelap
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.qrCardWali)
                                    .padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.qr_pairing),
                                    contentDescription = "QR Undangan Circle Keluarga",
                                    modifier = Modifier.size(104.dp),
                                    contentScale = ContentScale.Fit
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Tombol Bagikan QR
                            Button(
                                onClick = {
                                    if (isDemo) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Simulasi Mockup: Bagikan QR Circle Keluarga")
                                        }
                                    } else {
                                        val elderLabel = uiState.activeElder?.let { "${it.callName} ${it.fullName}" }
                                            ?: "Oma/Opa"
                                        val elderIdPart = uiState.activeElder?.id?.take(8)?.uppercase() ?: "KETUK"
                                        val inviteLink = "ketuk://circle?ref=$elderIdPart"
                                        sharePlainText(
                                            context = context,
                                            subject = "Undangan Circle Keluarga Ketuk",
                                            text = "Halo! Bergabunglah ke Circle Keluarga Ketuk untuk memantau $elderLabel.\nTautan undangan: $inviteLink"
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp),
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = Terakota)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = null,
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Bagikan QR",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onAccent
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Tombol Salin Tautan
                            OutlinedButton(
                                onClick = {
                                    if (isDemo) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Simulasi Mockup: Salin Tautan Undangan Circle")
                                        }
                                    } else {
                                        val elderIdPart = uiState.activeElder?.id?.take(8)?.uppercase() ?: "KETUK"
                                        val inviteLink = "ketuk://circle?ref=$elderIdPart"
                                        copyToClipboard(
                                            context = context,
                                            label = "Tautan Circle Ketuk",
                                            text = inviteLink
                                        )
                                        scope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            snackbarHostState.showSnackbar("Tautan undangan disalin ke clipboard")
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, colors.borderWali),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = colors.cardWali.copy(alpha = 0.5f),
                                    contentColor = colors.textPrimary
                                )
                            ) {
                                Text(
                                    text = "Salin Tautan",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                FadeSlideIn(delayMillis = 240) {
                    KetukButton(
                        text = "Lanjutkan",
                        onClick = onContinue
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (!isDemo && showAddOrEditDialog) {
        val isEditing = editingMemberId != null
        AlertDialog(
            onDismissRequest = { showAddOrEditDialog = false },
            containerColor = colors.cardSurface,
            title = {
                Text(
                    text = if (isEditing) "Edit Anggota Circle" else "Tambah Anggota Circle",
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = dialogName,
                        onValueChange = { dialogName = it.take(60) },
                        label = { Text("Nama anggota") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = dialogRelation,
                        onValueChange = { dialogRelation = it.take(40) },
                        label = { Text("Hubungan (mis. Papa, Mama, Kakak)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = dialogPhone,
                        onValueChange = { dialogPhone = it.filter { ch -> ch.isDigit() || ch == '+' }.take(15) },
                        label = { Text("Nomor HP") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = dialogName.isNotBlank(),
                    onClick = {
                        val id = editingMemberId
                        if (id == null) {
                            setupViewModel.addCircleMember(dialogName, dialogRelation, dialogPhone) { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        } else {
                            setupViewModel.updateCircleMember(id, dialogName, dialogRelation, dialogPhone) { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        }
                        showAddOrEditDialog = false
                    }
                ) {
                    Text(
                        text = if (isEditing) "Simpan" else "Tambah",
                        color = Terakota,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddOrEditDialog = false }) {
                    Text("Batal", color = colors.textSecondary)
                }
            }
        )
    }

    if (!isDemo && pendingDeleteMember != null) {
        val target = pendingDeleteMember!!
        AlertDialog(
            onDismissRequest = { pendingDeleteMember = null },
            containerColor = colors.cardSurface,
            title = {
                Text(
                    text = "Hapus Anggota Circle?",
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            },
            text = {
                Text(
                    text = "Anggota \"${target.name}\" akan dihapus dari daftar Circle Keluarga.",
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        setupViewModel.deleteCircleMember(target.id, target.name) { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                        pendingDeleteMember = null
                    }
                ) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteMember = null }) {
                    Text("Batal", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun CircleMemberRow(
    member: CircleMember,
    onClick: () -> Unit,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val colors = KetukTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(36.dp),
            shape = CircleShape,
            color = colors.tintWali
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = member.name.firstOrNull()?.uppercase() ?: "?",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Terakota
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = member.name,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            Text(
                text = member.roleLabel,
                fontSize = 11.sp,
                color = colors.textPrimary.copy(alpha = 0.55f)
            )
        }

        if (member.isLeader) {
            Icon(
                imageVector = Icons.Rounded.WorkspacePremium,
                contentDescription = "Ketua Circle",
                tint = colors.accentAmber,
                modifier = Modifier.size(22.dp)
            )
        } else if (onEdit != null || onDelete != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onEdit != null) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit ${member.name}",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Hapus ${member.name}",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.textPrimary.copy(alpha = 0.6f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Setup 3 & 3b Wali (`02. Initial Phase Wali.png` - Frame 4 & 5):
 * - Flavor `demo`: QR statis + simulasi "Loading Pairing..." 2 detik.
 * - Flavor `full`: Generate kode unik di Supabase (`pairing_codes`), render bitmap QR asli via ZXing,
 *   polling status `claimed_by` setiap 3 detik (hemat baterai, stop otomatis saat keluar layar),
 *   dan mendukung native Share (`Intent.ACTION_SEND`) & Copy (`ClipboardManager`).
 */
@Composable
fun QrWaliScreen(
    onNavigateBack: () -> Unit,
    onPairingComplete: () -> Unit,
    setupViewModel: WaliSetupViewModel = viewModel()
) {
    val isDemo = com.chat.ketukprojectmap.BuildConfig.DEMO_MODE
    val uiState by setupViewModel.uiState.collectAsState()
    val colors = KetukTheme.colors
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var isDemoPairing by rememberSaveable { mutableStateOf(false) }

    // Mode demo: jika sedang Loading Pairing, otomatis lanjut setelah 2 detik
    LaunchedEffect(isDemo, isDemoPairing) {
        if (isDemo && isDemoPairing) {
            delay(2000L)
            onPairingComplete()
        }
    }

    // Mode full: otomatis generate kode pairing saat layar dibuka
    LaunchedEffect(isDemo, uiState.isLoading, uiState.activeElder?.id) {
        if (!isDemo && !uiState.isLoading) {
            setupViewModel.generatePairingCode(forceNew = false)
        }
    }

    // Mode full: polling ringan tiap 3 detik (berhenti otomatis saat keluar layar / kode diklaim)
    LaunchedEffect(isDemo, uiState.pairingCode, uiState.isPairingClaimed) {
        if (!isDemo && !uiState.pairingCode.isNullOrBlank() && !uiState.isPairingClaimed) {
            while (true) {
                delay(3000L)
                val claimed = setupViewModel.pollPairingStatus()
                if (claimed) break
            }
        }
    }

    // Mode full: begitu Oma/Opa berhasil klaim, tampilkan konfirmasi singkat lalu lanjut
    LaunchedEffect(isDemo, uiState.isPairingClaimed) {
        if (!isDemo && uiState.isPairingClaimed) {
            delay(1400L)
            onPairingComplete()
        }
    }

    val elderDisplayName = if (isDemo) {
        DummyData.defaultElder.nickname
    } else {
        uiState.activeElder?.let { "${it.callName} ${it.fullName.substringBefore(' ')}".trim() }
            ?: "Oma/Opa"
    }

    val qrBitmap = remember(uiState.pairingCode) {
        uiState.pairingCode?.let { code ->
            QrBitmapGenerator.generateQrImageBitmap(
                payload = QrBitmapGenerator.buildPayload(code),
                sizePx = 512
            )
        }
    }

    if (isDemo && isDemoPairing) {
        BackHandler(enabled = true) { /* no-op: abaikan back selama loading pairing */ }
        LoadingPairingWaliContent()
    } else {
        val elderCallLabel = if (isDemo) {
            "Oma/Opa"
        } else {
            uiState.activeElder?.callName?.ifBlank { null } ?: "Oma/Opa"
        }

        Scaffold(
            containerColor = colors.screenBackground,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 32.dp)
                ) {
                    Spacer(modifier = Modifier.height(8.dp))

                    FadeSlideIn(delayMillis = 0) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "QR Wali $elderDisplayName",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Arahkan QR ke HP $elderCallLabel untuk menghubungkan perangkat",
                                fontSize = 12.sp,
                                color = colors.textPrimary.copy(alpha = 0.8f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Kartu QR (selalu berlatar putih qrSurface agar mudah dipindai di Dark Mode)
                    FadeSlideIn(delayMillis = 80) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = colors.qrSurface),
                            border = BorderStroke(1.dp, colors.divider),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    isDemo -> {
                                        Image(
                                            painter = painterResource(R.drawable.qr_pairing),
                                            contentDescription = "QR Pairing Wali Oma Diyas",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Fit
                                        )
                                    }

                                    uiState.isPairingClaimed -> {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Terhubung",
                                                tint = HijauDaun,
                                                modifier = Modifier.size(64.dp)
                                            )
                                            Spacer(modifier = Modifier.height(12.dp))
                                            Text(
                                                text = "Perangkat Terhubung!",
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Arang,
                                                textAlign = TextAlign.Center
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "Melanjutkan ke pemilihan penjaga terdekat...",
                                                fontSize = 12.sp,
                                                color = Arang.copy(alpha = 0.7f),
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }

                                    uiState.isGeneratingPairingCode -> {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            CircularProgressIndicator(color = Terakota)
                                            Spacer(modifier = Modifier.height(12.dp))
                                            Text(
                                                text = "Membuat kode QR pairing...",
                                                fontSize = 13.sp,
                                                color = Arang
                                            )
                                        }
                                    }

                                    !uiState.pairingError.isNullOrBlank() -> {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.padding(horizontal = 8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.WifiOff,
                                                contentDescription = null,
                                                tint = Terakota,
                                                modifier = Modifier.size(44.dp)
                                            )
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Text(
                                                text = uiState.pairingError.orEmpty(),
                                                fontSize = 13.sp,
                                                color = Arang,
                                                textAlign = TextAlign.Center,
                                                lineHeight = 18.sp
                                            )
                                            Spacer(modifier = Modifier.height(14.dp))
                                            Button(
                                                onClick = { setupViewModel.generatePairingCode(forceNew = true) },
                                                shape = RoundedCornerShape(50),
                                                colors = ButtonDefaults.buttonColors(containerColor = Terakota)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Refresh,
                                                    contentDescription = null,
                                                    tint = colors.onAccent,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Coba Lagi", color = colors.onAccent, fontSize = 12.sp)
                                            }
                                        }
                                    }

                                    qrBitmap != null -> {
                                        Image(
                                            bitmap = qrBitmap,
                                            contentDescription = "QR Pairing ${uiState.pairingCode}",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Fit
                                        )
                                    }

                                    else -> {
                                        CircularProgressIndicator(color = Terakota)
                                    }
                                }
                            }
                        }
                    }

                    if (!isDemo && !uiState.pairingCode.isNullOrBlank() && !uiState.isPairingClaimed) {
                        val activeCode = uiState.pairingCode.orEmpty()
                        val isExpired = uiState.pairingExpiresAtMillis in 1..System.currentTimeMillis()

                        Spacer(modifier = Modifier.height(16.dp))

                        FadeSlideIn(delayMillis = 120) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = colors.cardSurface),
                                border = BorderStroke(1.dp, colors.divider),
                                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "Kode Pairing Manual",
                                        fontSize = 11.sp,
                                        color = colors.textSecondary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = activeCode,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 2.sp,
                                        color = Terakota
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (isExpired) {
                                            "Kode kedaluwarsa. Tekan Buat Kode Baru."
                                        } else {
                                            "Berlaku 15 menit \u2022 Menunggu pemindaian dari HP $elderCallLabel..."
                                        },
                                        fontSize = 11.sp,
                                        color = if (isExpired) MaterialTheme.colorScheme.error else colors.textSecondary,
                                        textAlign = TextAlign.Center
                                    )

                                    Spacer(modifier = Modifier.height(12.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                copyToClipboard(
                                                    context = context,
                                                    label = "Kode Pairing Ketuk",
                                                    text = activeCode
                                                )
                                                scope.launch {
                                                    snackbarHostState.currentSnackbarData?.dismiss()
                                                    snackbarHostState.showSnackbar("Kode $activeCode disalin ke clipboard")
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(50),
                                            border = BorderStroke(1.dp, colors.divider)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = null,
                                                tint = colors.textPrimary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Salin Kode", fontSize = 12.sp, color = colors.textPrimary)
                                        }

                                        Button(
                                            onClick = {
                                                val payload = QrBitmapGenerator.buildPayload(activeCode)
                                                sharePlainText(
                                                    context = context,
                                                    subject = "Kode Pairing Ketuk - $elderDisplayName",
                                                    text = "Masukkan kode pairing Ketuk berikut di HP $elderDisplayName:\nKode: $activeCode\nTautan: $payload"
                                                )
                                            },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(50),
                                            colors = ButtonDefaults.buttonColors(containerColor = Terakota)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Share,
                                                contentDescription = null,
                                                tint = colors.onAccent,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Bagikan", fontSize = 12.sp, color = colors.onAccent)
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    TextButton(
                                        onClick = { setupViewModel.generatePairingCode(forceNew = true) },
                                        enabled = !uiState.isGeneratingPairingCode
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            tint = Terakota,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Buat Kode Baru",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Terakota
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                }

                if (isDemo) {
                    // TODO(tim): Tombol simulasi pindai ditambahkan agar alur demo bisa lanjut ke Loading Pairing -> Pilih Penjaga
                    FadeSlideIn(
                        delayMillis = 160,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp, vertical = 20.dp)
                    ) {
                        KetukButton(
                            text = "Simulasikan Pindai",
                            onClick = { isDemoPairing = true }
                        )
                    }
                } else {
                    FadeSlideIn(
                        delayMillis = 160,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp, vertical = 12.dp)
                    ) {
                        TextButton(
                            onClick = onPairingComplete,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Lanjut atur Penjaga dulu",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun sharePlainText(context: Context, subject: String, text: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val chooser = Intent.createChooser(sendIntent, subject).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(chooser) }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
}

@Composable
private fun LoadingPairingWaliContent() {
    val colors = KetukTheme.colors
    val infiniteTransition = rememberInfiniteTransition(label = "waliPairingSpinner")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spinnerRotation"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
            .systemBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.85f),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.qr_pairing_blur),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )

                Column(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_spinner),
                        contentDescription = "Loading Pairing",
                        modifier = Modifier
                            .size(56.dp)
                            .rotate(rotation)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Loading Pairing...",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/**
 * Setup 4 Wali (`02. Initial Phase Wali.png` - Frame 6):
 * Layar "Pilih Penjaga Terdekat" dengan search bar reaktif dan daftar kontak Radio Button.
 */
@Composable
fun PilihPenjagaScreen(
    onNavigateBack: () -> Unit,
    onGuardianConfirmed: () -> Unit,
    setupViewModel: WaliSetupViewModel = viewModel()
) {
    val isDemo = com.chat.ketukprojectmap.BuildConfig.DEMO_MODE
    val uiState by setupViewModel.uiState.collectAsState()
    val colors = KetukTheme.colors
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    // Default terpilih di demo: Adik Adam ("guard_3") sesuai gambar Figma 02
    var selectedGuardianId by rememberSaveable { mutableStateOf(if (isDemo) "guard_3" else "") }

    // Dialog tambah/edit/hapus penjaga khusus mode full
    var showGuardianDialog by rememberSaveable { mutableStateOf(false) }
    var editingGuardian by remember { mutableStateOf<GuardianEntity?>(null) }
    var dialogName by rememberSaveable { mutableStateOf("") }
    var dialogPhone by rememberSaveable { mutableStateOf("") }
    var dialogEmail by rememberSaveable { mutableStateOf("") }
    var dialogDistance by rememberSaveable { mutableStateOf("150") }
    var pendingDeleteGuardian by remember { mutableStateOf<GuardianEntity?>(null) }

    LaunchedEffect(uiState.guardians) {
        if (!isDemo) {
            val active = uiState.guardians.firstOrNull { it.isActive } ?: uiState.guardians.firstOrNull()
            if (selectedGuardianId.isBlank() || uiState.guardians.none { it.id == selectedGuardianId }) {
                selectedGuardianId = active?.id.orEmpty()
            }
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        val err = uiState.errorMessage
        if (!isDemo && !err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(err)
            setupViewModel.clearError()
        }
    }

    val filteredDemoGuardians = remember(searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            DummyData.candidateGuardians
        } else {
            DummyData.candidateGuardians.filter {
                it.name.lowercase().contains(q) || it.phone.lowercase().contains(q)
            }
        }
    }

    val filteredRoomGuardians = remember(searchQuery, uiState.guardians) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            uiState.guardians
        } else {
            uiState.guardians.filter {
                it.name.lowercase().contains(q) || it.phone.lowercase().contains(q)
            }
        }
    }

    Scaffold(
        containerColor = colors.screenBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 32.dp)
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                FadeSlideIn(delayMillis = 0) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Pilih Penjaga Terdekat",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Pastikan penjaga menerima undangan mu",
                            fontSize = 12.sp,
                            color = colors.textPrimary.copy(alpha = 0.8f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Search Bar "Cari nama atau nomor..."
                FadeSlideIn(delayMillis = 80) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        placeholder = {
                            Text(
                                text = "Cari nama atau nomor...",
                                fontSize = 13.sp,
                                color = colors.textPrimary.copy(alpha = 0.45f)
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Cari",
                                tint = IkonBiru,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        textStyle = TextStyle(fontSize = 13.sp, color = colors.textPrimary),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.cardSurface,
                            unfocusedContainerColor = colors.cardSurface,
                            focusedBorderColor = Terakota,
                            unfocusedBorderColor = colors.divider,
                            cursorColor = Terakota
                        )
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Kartu Daftar Kontak Penjaga
                FadeSlideIn(delayMillis = 160) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = colors.cardSurface),
                        border = BorderStroke(1.dp, colors.divider),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        if (isDemo) {
                            if (filteredDemoGuardians.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Kontak tidak ditemukan",
                                        fontSize = 13.sp,
                                        color = colors.textPrimary.copy(alpha = 0.6f)
                                    )
                                }
                            } else {
                                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                    filteredDemoGuardians.forEachIndexed { index, guardian ->
                                        val isSelected = selectedGuardianId == guardian.id
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { selectedGuardianId = guardian.id }
                                                .padding(vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                modifier = Modifier.size(38.dp),
                                                shape = CircleShape,
                                                color = colors.tintPenjaga
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = guardian.name.first().uppercase(),
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Terakota
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.width(12.dp))

                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = guardian.name,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = colors.textPrimary
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = guardian.phone,
                                                    fontSize = 11.sp,
                                                    color = colors.textPrimary.copy(alpha = 0.55f)
                                                )
                                            }

                                            GuardianRadioDot(isSelected = isSelected)
                                        }

                                        if (index < filteredDemoGuardians.lastIndex) {
                                            HorizontalDivider(
                                                thickness = 0.8.dp,
                                                color = colors.divider.copy(alpha = 0.6f)
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (uiState.isLoading) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    color = Terakota,
                                    strokeWidth = 2.5.dp
                                )
                            }
                        } else if (filteredRoomGuardians.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PersonAdd,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(34.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (searchQuery.isBlank()) "Belum ada penjaga terdekat" else "Penjaga tidak ditemukan",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Tambahkan tetangga atau kerabat terdekat yang siap membantu mengetuk pintu.",
                                    fontSize = 11.sp,
                                    color = colors.textSecondary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedButton(
                                    onClick = {
                                        editingGuardian = null
                                        dialogName = ""
                                        dialogPhone = ""
                                        dialogEmail = ""
                                        dialogDistance = "150"
                                        showGuardianDialog = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, Terakota)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = Terakota,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Tambah Penjaga", color = Terakota, fontSize = 12.sp)
                                }
                            }
                        } else {
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                filteredRoomGuardians.forEachIndexed { index, guardian ->
                                    val isSelected = selectedGuardianId == guardian.id
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { selectedGuardianId = guardian.id }
                                            .padding(vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            modifier = Modifier.size(38.dp),
                                            shape = CircleShape,
                                            color = colors.tintPenjaga
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = guardian.name.firstOrNull()?.uppercase() ?: "?",
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Terakota
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = guardian.name,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.textPrimary
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = "${guardian.phone.ifBlank { "-" }} \u2022 ${guardian.distanceMeters} m",
                                                fontSize = 11.sp,
                                                color = colors.textPrimary.copy(alpha = 0.55f)
                                            )
                                            if (!guardian.email.isNullOrBlank()) {
                                                Text(
                                                    text = guardian.email,
                                                    fontSize = 11.sp,
                                                    color = Terakota.copy(alpha = 0.85f)
                                                )
                                            }
                                        }

                                        IconButton(
                                            onClick = {
                                                editingGuardian = guardian
                                                dialogName = guardian.name
                                                dialogPhone = guardian.phone
                                                dialogEmail = guardian.email.orEmpty()
                                                dialogDistance = guardian.distanceMeters.toString()
                                                showGuardianDialog = true
                                            },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "Edit ${guardian.name}",
                                                tint = colors.textSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }

                                        IconButton(
                                            onClick = { pendingDeleteGuardian = guardian },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Delete,
                                                contentDescription = "Hapus ${guardian.name}",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(4.dp))
                                        GuardianRadioDot(isSelected = isSelected)
                                    }

                                    if (index < filteredRoomGuardians.lastIndex) {
                                        HorizontalDivider(
                                            thickness = 0.8.dp,
                                            color = colors.divider.copy(alpha = 0.6f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!isDemo && uiState.guardians.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = {
                            editingGuardian = null
                            dialogName = ""
                            dialogPhone = ""
                            dialogEmail = ""
                            dialogDistance = "150"
                            showGuardianDialog = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.divider)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = Terakota,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Tambah Penjaga",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.textPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                FadeSlideIn(delayMillis = 240) {
                    KetukButton(
                        text = if (!isDemo && uiState.isSaving) "Menyimpan..." else "Pilih sebagai Penjaga",
                        onClick = {
                            if (isDemo) {
                                onGuardianConfirmed()
                            } else {
                                setupViewModel.confirmActiveGuardian(
                                    selectedGuardianId = selectedGuardianId,
                                    onSuccess = onGuardianConfirmed
                                )
                            }
                        },
                        enabled = selectedGuardianId.isNotBlank() && (!uiState.isSaving || isDemo)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (!isDemo && showGuardianDialog) {
        val currentEdit = editingGuardian
        val distanceInt = dialogDistance.toIntOrNull()
        val phoneDigits = dialogPhone.filter { it.isDigit() }
        val isPhoneValid = phoneDigits.length in 9..15
        val showPhoneError = dialogPhone.isNotEmpty() && !isPhoneValid
        val trimmedEmail = dialogEmail.trim()
        val isEmailValid = trimmedEmail.isNotEmpty() &&
            android.util.Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()
        val showEmailError = trimmedEmail.isNotEmpty() && !isEmailValid

        AlertDialog(
            onDismissRequest = { showGuardianDialog = false },
            containerColor = colors.cardSurface,
            title = {
                Text(
                    text = if (currentEdit != null) "Edit Penjaga Terdekat" else "Tambah Penjaga Terdekat",
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = dialogName,
                        onValueChange = { dialogName = it.take(60) },
                        label = { Text("Nama penjaga") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = dialogPhone,
                        onValueChange = { dialogPhone = it.filter { ch -> ch.isDigit() || ch == '+' }.take(15) },
                        label = { Text("Nomor HP") },
                        isError = showPhoneError,
                        supportingText = if (showPhoneError) {
                            {
                                Text(
                                    text = "Nomor HP minimal 9 digit",
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        } else null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = dialogEmail,
                        onValueChange = { dialogEmail = it.trim().take(100) },
                        label = { Text("Email Akun Penjaga") },
                        placeholder = { Text("contoh@email.com") },
                        isError = showEmailError,
                        supportingText = {
                            Text(
                                text = if (showEmailError) {
                                    "Format email tidak valid"
                                } else {
                                    "Wajib diisi untuk tautan otomatis ke akun Penjaga"
                                },
                                color = if (showEmailError) MaterialTheme.colorScheme.error else colors.textSecondary
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = dialogDistance,
                        onValueChange = { dialogDistance = it.filter { ch -> ch.isDigit() }.take(5) },
                        label = { Text("Estimasi jarak (meter)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = dialogName.isNotBlank() && isPhoneValid && isEmailValid && distanceInt != null,
                    onClick = {
                        val meters = distanceInt ?: 150
                        if (currentEdit == null) {
                            setupViewModel.addGuardian(dialogName, dialogPhone, meters, trimmedEmail) { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        } else {
                            setupViewModel.updateGuardian(currentEdit, dialogName, dialogPhone, meters, trimmedEmail) { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        }
                        showGuardianDialog = false
                    }
                ) {
                    Text(
                        text = if (currentEdit != null) "Simpan" else "Tambah",
                        color = Terakota,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showGuardianDialog = false }) {
                    Text("Batal", color = colors.textSecondary)
                }
            }
        )
    }

    if (!isDemo && pendingDeleteGuardian != null) {
        val target = pendingDeleteGuardian!!
        AlertDialog(
            onDismissRequest = { pendingDeleteGuardian = null },
            containerColor = colors.cardSurface,
            title = {
                Text(
                    text = "Hapus Penjaga?",
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            },
            text = {
                Text(
                    text = "Penjaga \"${target.name}\" akan dihapus dari daftar penjaga terdekat.",
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        setupViewModel.deleteGuardian(target.id, target.name) { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                        pendingDeleteGuardian = null
                    }
                ) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteGuardian = null }) {
                    Text("Batal", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun GuardianRadioDot(isSelected: Boolean) {
    val colors = KetukTheme.colors
    Box(
        modifier = Modifier
            .size(20.dp)
            .clip(CircleShape)
            .border(
                width = 1.5.dp,
                color = if (isSelected) Terakota else colors.divider,
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isSelected) {
            Box(
                modifier = Modifier
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(Terakota)
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DetailOmaOpaScreenPreview() {
    KetukTheme {
        DetailOmaOpaScreen(onNavigateBack = {}, onContinue = {})
    }
}

@Preview(name = "Detail Oma/Opa - Gelap", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DetailOmaOpaScreenDarkPreview() {
    KetukTheme(darkTheme = true) {
        DetailOmaOpaScreen(onNavigateBack = {}, onContinue = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun CircleKeluargaScreenPreview() {
    KetukTheme {
        CircleKeluargaScreen(onNavigateBack = {}, onContinue = {})
    }
}

@Preview(name = "Circle Keluarga - Gelap", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CircleKeluargaScreenDarkPreview() {
    KetukTheme(darkTheme = true) {
        CircleKeluargaScreen(onNavigateBack = {}, onContinue = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun QrWaliScreenPreview() {
    KetukTheme {
        QrWaliScreen(onNavigateBack = {}, onPairingComplete = {})
    }
}

@Preview(name = "QR Wali - Gelap", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun QrWaliScreenDarkPreview() {
    KetukTheme(darkTheme = true) {
        QrWaliScreen(onNavigateBack = {}, onPairingComplete = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun PilihPenjagaScreenPreview() {
    KetukTheme {
        PilihPenjagaScreen(onNavigateBack = {}, onGuardianConfirmed = {})
    }
}

@Preview(name = "Pilih Penjaga - Gelap", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun PilihPenjagaScreenDarkPreview() {
    KetukTheme(darkTheme = true) {
        PilihPenjagaScreen(onNavigateBack = {}, onGuardianConfirmed = {})
    }
}

