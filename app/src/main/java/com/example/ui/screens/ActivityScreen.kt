package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sos
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ActivityLog
import com.example.data.CloudActivityEvent
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.i18n.vipStringsFor
import com.example.sos.SosHelper
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentCoral
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.StatusOnlineGreen

private data class UnifiedActivityItem(
    val key: String,
    val type: String,
    val title: String,
    val detail: String,
    val ownerName: String?,
    val ownerEmoji: String?,
    val isFromFriend: Boolean,
    val latitude: Double?,
    val longitude: Double?,
    val resolved: Boolean,
    val createdAtMs: Long,
)

@Composable
fun ActivityScreen(
    logs: List<ActivityLog>,
    sharedEvents: List<CloudActivityEvent>,
    currentUserId: String,
    languageCode: String,
    onExportReport: () -> String,
    onMarkSafe: () -> Unit,
    onClearLogs: () -> Unit,
    onFocusLocationOnMap: ((lat: Double, lng: Double) -> Unit)? = null,
) {
    val s = LocalAppStrings.current
    val vs = remember(languageCode) { vipStringsFor(AppLanguage.fromCode(languageCode)) }
    val context = LocalContext.current
    var filterIndex by remember { mutableIntStateOf(0) } // 0=All, 1=Friends, 2=SOS, 3=Zones, 4=CheckIn
    var showClearConfirm by remember { mutableStateOf(false) }

    val mergedItems = remember(logs, sharedEvents, currentUserId) {
        val cloudItems = sharedEvents.map { evt ->
            UnifiedActivityItem(
                key = "cloud_${evt.id}",
                type = evt.type,
                title = evt.title,
                detail = evt.detail,
                ownerName = evt.ownerName,
                ownerEmoji = evt.ownerAvatarEmoji,
                isFromFriend = evt.ownerUid != currentUserId,
                latitude = evt.latitude,
                longitude = evt.longitude,
                resolved = evt.resolved,
                createdAtMs = evt.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
            )
        }
        val localOnly = logs.filter { local ->
            // Avoid showing near-duplicate local logs already present in cloud feed
            cloudItems.none { c ->
                !c.isFromFriend && c.title == local.title &&
                    kotlin.math.abs(c.createdAtMs - local.createdAtMs) < 10_000L
            }
        }.map { local ->
            UnifiedActivityItem(
                key = "local_${local.id}",
                type = local.type,
                title = local.title,
                detail = local.detail,
                ownerName = null,
                ownerEmoji = null,
                isFromFriend = false,
                latitude = local.latitude,
                longitude = local.longitude,
                resolved = local.resolved,
                createdAtMs = local.createdAtMs,
            )
        }
        (cloudItems + localOnly).sortedByDescending { it.createdAtMs }
    }

    val filtered = remember(mergedItems, filterIndex) {
        when (filterIndex) {
            1 -> mergedItems.filter { it.isFromFriend }
            2 -> mergedItems.filter { it.type == "SOS" }
            3 -> mergedItems.filter { it.type.startsWith("ZONE") }
            4 -> mergedItems.filter { it.type == "CHECK_IN" || it.type == "SAFE" }
            else -> mergedItems
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Colorful Activity Hero Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)
                .height(136.dp)
                .clip(RoundedCornerShape(26.dp))
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_activity_banner_1798043371766),
                contentDescription = s.activityTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                DeepNavy.copy(alpha = 0.88f),
                                AccentViolet.copy(alpha = 0.42f),
                                Color.Transparent
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = s.activityTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = AccentAmber.copy(alpha = 0.94f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                            Text(
                                text = "${mergedItems.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    val friendCount = mergedItems.count { it.isFromFriend }
                    if (friendCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = AccentCyan.copy(alpha = 0.92f)
                        ) {
                            Text(
                                text = "$friendCount Teman",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
            if (mergedItems.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.92f),
                        shadowElevation = 4.dp
                    ) {
                        IconButton(
                            onClick = {
                                val report = onExportReport()
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, report)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                try {
                                    val chooser = Intent.createChooser(sendIntent, vs.exportHistoryBtn).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(chooser)
                                } catch (_: Exception) {
                                }
                            },
                            modifier = Modifier.testTag("export_logs_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = vs.exportHistoryBtn, tint = AccentIndigo)
                        }
                    }
                    if (logs.isNotEmpty()) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.92f),
                            shadowElevation = 4.dp
                        ) {
                            IconButton(
                                onClick = { showClearConfirm = true },
                                modifier = Modifier.testTag("clear_logs_button")
                            ) {
                                Icon(Icons.Rounded.DeleteSweep, contentDescription = s.clearAll, tint = AccentCoral)
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(selected = filterIndex == 0, onClick = { filterIndex = 0 }, label = { Text(s.filterAll) })
            FilterChip(selected = filterIndex == 1, onClick = { filterIndex = 1 }, label = { Text("Teman") })
            FilterChip(selected = filterIndex == 2, onClick = { filterIndex = 2 }, label = { Text(s.filterSos) })
            FilterChip(selected = filterIndex == 3, onClick = { filterIndex = 3 }, label = { Text(s.filterZones) })
            FilterChip(selected = filterIndex == 4, onClick = { filterIndex = 4 }, label = { Text(s.filterCheckIn) })
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 96.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateCard(
                    title = if (filterIndex == 1) "Belum Ada Aktivitas Teman" else s.emptyActivityTitle,
                    subtitle = if (filterIndex == 1) "Saat teman check-in, keluar/masuk zona aman, baterai lemah, atau kirim SOS, aktivitasnya otomatis muncul di sini."
                    else s.emptyActivitySubtitle,
                    actionLabel = if (filterIndex != 0) s.filterAll else null,
                    onAction = if (filterIndex != 0) ({ filterIndex = 0 }) else null
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.key }) { item ->
                    UnifiedActivityCard(
                        item = item,
                        onShowOnMap = {
                            if (item.latitude != null && item.longitude != null) {
                                if (onFocusLocationOnMap != null) {
                                    onFocusLocationOnMap(item.latitude, item.longitude)
                                } else {
                                    SosHelper.openInMaps(context, item.latitude, item.longitude, item.title)
                                }
                            }
                        },
                        onOpenExternal = {
                            if (item.latitude != null && item.longitude != null) {
                                SosHelper.openInMaps(context, item.latitude, item.longitude, item.title)
                            }
                        },
                        onMarkSafe = onMarkSafe
                    )
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(s.clearLogsTitle) },
            text = { Text(s.clearLogsBody) },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text(s.cancel) } },
            confirmButton = {
                Button(
                    onClick = {
                        onClearLogs()
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(s.clearAll) }
            }
        )
    }
}

@Composable
private fun UnifiedActivityCard(
    item: UnifiedActivityItem,
    onShowOnMap: () -> Unit,
    onOpenExternal: () -> Unit,
    onMarkSafe: () -> Unit,
) {
    val s = LocalAppStrings.current
    val (icon, tint, container) = when (item.type) {
        "SOS" -> Triple(Icons.Rounded.Sos, AccentCoral, AccentCoral.copy(alpha = 0.16f))
        "CHECK_IN", "SAFE" -> Triple(Icons.Rounded.CheckCircle, AccentEmerald, AccentEmerald.copy(alpha = 0.16f))
        "MEMBER" -> Triple(Icons.Rounded.PersonAdd, AccentIndigo, AccentIndigo.copy(alpha = 0.16f))
        "LOW_BATTERY" -> Triple(Icons.Rounded.BatteryAlert, AccentAmber, AccentAmber.copy(alpha = 0.16f))
        "SPEED_ALERT" -> Triple(Icons.Rounded.Speed, AccentViolet, AccentViolet.copy(alpha = 0.16f))
        "SYSTEM" -> Triple(Icons.Rounded.NotificationsActive, AccentAmber, AccentAmber.copy(alpha = 0.16f))
        else -> Triple(Icons.Rounded.Shield, AccentCyan, AccentCyan.copy(alpha = 0.16f))
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (item.type == "SOS" && !item.resolved) 1.5.dp else 1.dp,
            color = tint.copy(alpha = if (item.isFromFriend) 0.4f else 0.22f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(tint)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(container),
                contentAlignment = Alignment.Center
            ) {
                if (item.isFromFriend && !item.ownerEmoji.isNullOrBlank()) {
                    Text(item.ownerEmoji, fontSize = 20.sp)
                } else {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                if (item.isFromFriend && !item.ownerName.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = tint.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = item.ownerName,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = tint,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatRelativeTime(item.createdAtMs, s.justNow),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (item.detail.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = item.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (item.type == "SOS" || (item.latitude != null && item.longitude != null)) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (item.type == "SOS") {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (item.resolved) StatusOnlineGreen.copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    text = if (item.resolved) s.statusResolved else s.statusActive,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.resolved) StatusOnlineGreen else MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            if (!item.resolved && !item.isFromFriend) {
                                TextButton(onClick = onMarkSafe) {
                                    Text(s.markSafe, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                        if (item.latitude != null && item.longitude != null) {
                            TextButton(onClick = onShowOnMap) {
                                Icon(Icons.Rounded.LocationOn, contentDescription = "Lihat Peta", modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Lihat Peta", maxLines = 1)
                            }
                            IconButton(onClick = onOpenExternal) {
                                Icon(Icons.Rounded.OpenInNew, contentDescription = s.openInMaps, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
