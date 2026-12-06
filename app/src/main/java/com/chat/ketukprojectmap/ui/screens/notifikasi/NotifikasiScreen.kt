package com.chat.ketukprojectmap.ui.screens.notifikasi

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chat.ketukprojectmap.data.dummy.DummyData
import com.chat.ketukprojectmap.data.dummy.EscalationLevel
import com.chat.ketukprojectmap.data.dummy.NotificationItem
import com.chat.ketukprojectmap.ui.components.FadeSlideIn
import com.chat.ketukprojectmap.ui.components.staggerDelay
import com.chat.ketukprojectmap.ui.theme.*
import kotlinx.coroutines.launch

// TODO(tim): Layar Notifikasi tidak punya frame khusus di Figma 01-05; diisi dengan 5 item DummyData.initialNotifications
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotifikasiScreen(
    onNavigateBack: () -> Unit = {},
    onOpenDetailAlert: (String) -> Unit = {},
    viewModel: NotifikasiViewModel = viewModel()
) {
    val isDemo = com.chat.ketukprojectmap.BuildConfig.DEMO_MODE
    val uiState by viewModel.uiState.collectAsState()
    val colors = KetukTheme.colors
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var demoUnreadIds by rememberSaveable {
        mutableStateOf(
            DummyData.initialNotifications.filter { it.isUnread }.map { it.id }
        )
    }
    var pendingDeleteItem by remember { mutableStateOf<NotificationItem?>(null) }

    val notifications = if (isDemo) {
        remember(demoUnreadIds) {
            DummyData.initialNotifications.map { item ->
                item.copy(isUnread = item.id in demoUnreadIds)
            }
        }
    } else {
        uiState.notifications
    }

    LaunchedEffect(uiState.errorMessage) {
        val err = uiState.errorMessage
        if (!isDemo && !err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(err)
            viewModel.clearError()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Notifikasi",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali",
                            tint = colors.textPrimary
                        )
                    }
                },
                actions = {
                    if (notifications.any { it.isUnread }) {
                        TextButton(
                            onClick = {
                                if (isDemo) {
                                    demoUnreadIds = emptyList()
                                } else {
                                    viewModel.markAllRead()
                                }
                            }
                        ) {
                            Text(
                                text = "Tandai dibaca",
                                color = Terakota,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.screenBackground
                )
            )
        },
        containerColor = colors.screenBackground
    ) { paddingValues ->
        if (!isDemo && uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.screenBackground)
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Terakota)
            }
        } else if (notifications.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.screenBackground)
                    .padding(paddingValues)
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsNone,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Belum ada notifikasi",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Kabar terbaru dari Oma/Opa dan Penjaga akan muncul di sini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.screenBackground)
                    .padding(paddingValues)
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                itemsIndexed(
                    items = notifications,
                    key = { _, item -> item.id }
                ) { index, item ->
                    val onCardClick: () -> Unit = {
                        if (isDemo) {
                            if (item.id in demoUnreadIds) {
                                demoUnreadIds = demoUnreadIds - item.id
                            }
                        } else if (item.isUnread) {
                            viewModel.markRead(item.id)
                        }
                        item.relatedActivityId?.let { actId ->
                            onOpenDetailAlert(actId)
                        }
                    }
                    val deleteAction: (() -> Unit)? = if (!isDemo) {
                        { pendingDeleteItem = item }
                    } else null

                    if (index < 6) {
                        FadeSlideIn(delayMillis = staggerDelay(index, baseDelayMillis = 40)) {
                            NotificationCard(
                                item = item,
                                onClick = onCardClick,
                                onDelete = deleteAction
                            )
                        }
                    } else {
                        NotificationCard(
                            item = item,
                            onClick = onCardClick,
                            onDelete = deleteAction
                        )
                    }
                }
            }
        }
    }

    if (!isDemo && pendingDeleteItem != null) {
        val target = pendingDeleteItem!!
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            containerColor = colors.cardSurface,
            title = {
                Text(
                    text = "Hapus Notifikasi?",
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            },
            text = {
                Text(
                    text = "Notifikasi \"${target.title}\" akan dihapus.",
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteNotification(target.id) { msg ->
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
private fun NotificationCard(
    item: NotificationItem,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val colors = KetukTheme.colors
    val (badgeColor, icon) = when (item.level) {
        EscalationLevel.L3 -> Terakota to Icons.Rounded.WarningAmber
        EscalationLevel.L2, EscalationLevel.L1 -> colors.accentAmber to Icons.Rounded.NotificationsActive
        EscalationLevel.NORMAL -> colors.accentGreen to Icons.Rounded.CheckCircle
    }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (item.isUnread) colors.cardHighlight else colors.cardSurface
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (item.isUnread) Terakota.copy(alpha = 0.4f) else colors.cardBorder
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = badgeColor.copy(alpha = 0.15f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = badgeColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (item.isUnread) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(Terakota, CircleShape)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = item.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.timestamp,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onDelete != null) {
                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Hapus notifikasi",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Lihat detail",
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun NotifikasiScreenPreview() {
    KetukTheme {
        NotifikasiScreen()
    }
}

@Preview(name = "Mode Gelap", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun NotifikasiScreenDarkPreview() {
    KetukTheme(darkTheme = true) {
        NotifikasiScreen()
    }
}