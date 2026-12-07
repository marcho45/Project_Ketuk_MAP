package com.chat.ketukprojectmap.ui.screens.riwayat

import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chat.ketukprojectmap.data.dummy.ActivityCategory
import com.chat.ketukprojectmap.data.dummy.ActivityItem
import com.chat.ketukprojectmap.data.dummy.EscalationLevel
import com.chat.ketukprojectmap.ui.components.FadeSlideIn
import com.chat.ketukprojectmap.ui.components.staggerDelay
import com.chat.ketukprojectmap.ui.theme.*
import kotlinx.coroutines.launch

// Jumlah item awal yang dianimasikan bertingkat (stagger). Item setelahnya
// muncul tanpa delay supaya tetap mulus saat di-scroll.
private const val STAGGER_ITEM_COUNT = 8

@Composable
fun RiwayatScreen(
    viewModel: RiwayatViewModel = viewModel(),
    onItemClick: (String) -> Unit = {}
) {
    val isDemo = com.chat.ketukprojectmap.BuildConfig.DEMO_MODE
    val uiState by viewModel.uiState.collectAsState()
    val selectedFilter = uiState.selectedFilter
    val filteredItems = uiState.items
    val colors = KetukTheme.colors
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var newTitle by rememberSaveable { mutableStateOf("") }
    var newDescription by rememberSaveable { mutableStateOf("") }
    var newLevel by rememberSaveable { mutableStateOf("NORMAL") }
    var pendingDeleteItem by remember { mutableStateOf<ActivityItem?>(null) }

    val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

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
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .padding(bottom = 64.dp + navBarPadding + 24.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            FadeSlideIn(delayMillis = 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Riwayat aktivitas",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!isDemo && uiState.hasActiveElder) {
                        FilledTonalButton(
                            onClick = {
                                newTitle = ""
                                newDescription = ""
                                newLevel = "NORMAL"
                                showAddDialog = true
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Terakota,
                                contentColor = colors.onAccent
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Tambah catatan",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "Catat", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            FadeSlideIn(delayMillis = 80) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        label = "Semua",
                        isSelected = selectedFilter == RiwayatFilter.SEMUA,
                        onClick = { viewModel.selectFilter(RiwayatFilter.SEMUA) }
                    )
                    FilterChip(
                        label = if (isDemo) "Aktivitas" else "Normal",
                        isSelected = selectedFilter == RiwayatFilter.AKTIVITAS,
                        onClick = { viewModel.selectFilter(RiwayatFilter.AKTIVITAS) }
                    )
                    FilterChip(
                        label = if (isDemo) "HP" else "Darurat",
                        isSelected = selectedFilter == RiwayatFilter.HP,
                        onClick = { viewModel.selectFilter(RiwayatFilter.HP) }
                    )
                    FilterChip(
                        label = if (isDemo) "Sapa" else "Peringatan",
                        isSelected = selectedFilter == RiwayatFilter.SAPA,
                        onClick = { viewModel.selectFilter(RiwayatFilter.SAPA) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (!isDemo && uiState.isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Terakota)
                }
            } else if (filteredItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (selectedFilter == RiwayatFilter.SEMUA) {
                                "Belum ada riwayat aktivitas"
                            } else {
                                "Tidak ada aktivitas pada filter ini"
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        if (!isDemo && uiState.hasActiveElder) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tekan tombol + Catat untuk menambahkan catatan aktivitas manual.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(
                        items = filteredItems,
                        key = { _, item -> item.id }
                    ) { index, item ->
                        FadeSlideIn(
                            delayMillis = if (index < STAGGER_ITEM_COUNT) {
                                staggerDelay(index, baseDelayMillis = 160)
                            } else {
                                0
                            }
                        ) {
                            RiwayatItemCard(
                                item = item,
                                onClick = { onItemClick(item.id) },
                                onDelete = if (!isDemo) {
                                    { pendingDeleteItem = item }
                                } else null
                            )
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 80.dp)
        )
    }

    if (!isDemo && showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = colors.cardSurface,
            title = {
                Text(
                    text = "Tambah Catatan Aktivitas",
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it.take(80) },
                        label = { Text("Judul aktivitas") },
                        placeholder = { Text("Mis. ${uiState.elderCallName} minum obat pagi") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newDescription,
                        onValueChange = { newDescription = it.take(240) },
                        label = { Text("Keterangan") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("NORMAL" to "Normal", "L1" to "Peringatan", "L3" to "Darurat").forEach { (code, label) ->
                            FilterChip(
                                label = label,
                                isSelected = newLevel == code,
                                onClick = { newLevel = code }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = newTitle.isNotBlank(),
                    onClick = {
                        viewModel.addManualActivity(
                            title = newTitle,
                            description = newDescription.ifBlank { newTitle },
                            escalationLevel = newLevel
                        ) { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                        showAddDialog = false
                    }
                ) {
                    Text("Simpan", color = Terakota, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Batal", color = colors.textSecondary)
                }
            }
        )
    }

    if (!isDemo && pendingDeleteItem != null) {
        val target = pendingDeleteItem!!
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            containerColor = colors.cardSurface,
            title = {
                Text(
                    text = "Hapus Catatan Aktivitas?",
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            },
            text = {
                Text(
                    text = "Catatan \"${target.title}\" akan dihapus dari riwayat.",
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteActivity(target.id, target.title) { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                        pendingDeleteItem = null
                    }
                ) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteItem = null }) {
                    Text("Batal", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
fun FilterChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colors = KetukTheme.colors
    val backgroundColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else colors.chipFilter,
        animationSpec = tween(durationMillis = 300),
        label = "chipBackgroundColor"
    )

    val textColor by animateColorAsState(
        targetValue = if (isSelected) colors.onAccent else colors.textPrimary,
        animationSpec = tween(durationMillis = 300),
        label = "chipTextColor"
    )

    Surface(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 36.dp),
        shape = RoundedCornerShape(50),
        color = backgroundColor
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = textColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun RiwayatItemCard(
    item: ActivityItem,
    onClick: () -> Unit = {},
    onDelete: (() -> Unit)? = null
) {
    val colors = KetukTheme.colors
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.cardSurface),
        border = BorderStroke(1.dp, colors.cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val (iconColor, icon) = when {
                item.level == EscalationLevel.L3 -> Terakota to Icons.Rounded.Notifications
                item.level == EscalationLevel.L2 || item.level == EscalationLevel.L1 -> IkonOranye to Icons.Rounded.Notifications
                item.type == ActivityCategory.SAPA -> IkonBiru to Icons.Rounded.ChatBubble
                item.type == ActivityCategory.HP -> IkonHijau to Icons.Rounded.PhoneAndroid
                else -> IkonHijau to Icons.Rounded.Check
            }

            Surface(
                modifier = Modifier.size(36.dp),
                shape = CircleShape,
                color = iconColor
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = colors.onAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!item.quote.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "\"${item.quote}\"",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.timestamp,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }

            if (onDelete != null) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Hapus ${item.title}",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Lihat detail",
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun RiwayatScreenPreview() {
    KetukTheme {
        RiwayatScreen()
    }
}

@Preview(showBackground = true, widthDp = 320, heightDp = 568)
@Composable
fun RiwayatScreenPreviewSmall() {
    KetukTheme {
        RiwayatScreen()
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640, fontScale = 1.3f)
@Composable
fun RiwayatScreenPreviewLargeFont() {
    KetukTheme {
        RiwayatScreen()
    }
}

@Preview(showBackground = true, widthDp = 800, heightDp = 1280)
@Composable
fun RiwayatScreenPreviewTablet() {
    KetukTheme {
        RiwayatScreen()
    }
}

@Preview(name = "Mode Gelap", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun RiwayatScreenDarkPreview() {
    KetukTheme(darkTheme = true) {
        RiwayatScreen()
    }
}