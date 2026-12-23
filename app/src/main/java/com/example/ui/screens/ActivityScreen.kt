package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sos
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
import android.content.Intent
import com.example.R
import com.example.data.ActivityLog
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

@Composable
fun ActivityScreen(
    logs: List<ActivityLog>,
    languageCode: String,
    onExportReport: () -> String,
    onMarkSafe: () -> Unit,
    onClearLogs: () -> Unit
) {
    val s = LocalAppStrings.current
    val vs = remember(languageCode) { vipStringsFor(AppLanguage.fromCode(languageCode)) }
    val context = LocalContext.current
    var filterIndex by remember { mutableIntStateOf(0) } // 0=All, 1=SOS, 2=Zones, 3=CheckIn
    var showClearConfirm by remember { mutableStateOf(false) }

    val filtered = remember(logs, filterIndex) {
        when (filterIndex) {
            1 -> logs.filter { it.type == "SOS" }
            2 -> logs.filter { it.type.startsWith("ZONE") }
            3 -> logs.filter { it.type == "CHECK_IN" }
            else -> logs
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Colorful Activity Hero Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)
                .height(146.dp)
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
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = s.activityTitle,
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = AccentAmber.copy(alpha = 0.94f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${logs.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            if (logs.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                    // No share handler installed
                                }
                            },
                            modifier = Modifier.testTag("export_logs_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = vs.exportHistoryBtn,
                                tint = AccentIndigo
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.92f),
                        shadowElevation = 4.dp
                    ) {
                        IconButton(
                            onClick = { showClearConfirm = true },
                            modifier = Modifier.testTag("clear_logs_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = s.clearAll,
                                tint = AccentCoral
                            )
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
            FilterChip(selected = filterIndex == 1, onClick = { filterIndex = 1 }, label = { Text(s.filterSos) })
            FilterChip(selected = filterIndex == 2, onClick = { filterIndex = 2 }, label = { Text(s.filterZones) })
            FilterChip(selected = filterIndex == 3, onClick = { filterIndex = 3 }, label = { Text(s.filterCheckIn) })
        }

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (logs.isNotEmpty() && filterIndex != 0) {
                    EmptyStateCard(
                        title = s.emptyActivityTitle,
                        subtitle = s.filterAll,
                        actionLabel = s.filterAll,
                        onAction = { filterIndex = 0 }
                    )
                } else {
                    EmptyStateCard(
                        title = s.emptyActivityTitle,
                        subtitle = s.emptyActivitySubtitle
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { log ->
                    ActivityRowCard(
                        log = log,
                        onOpenLocation = {
                            if (log.latitude != null && log.longitude != null) {
                                SosHelper.openInMaps(context, log.latitude, log.longitude, log.title)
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
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text(s.cancel) }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearLogs()
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(s.clearAll)
                }
            }
        )
    }
}

@Composable
private fun ActivityRowCard(
    log: ActivityLog,
    onOpenLocation: () -> Unit,
    onMarkSafe: () -> Unit
) {
    val s = LocalAppStrings.current
    val (icon, tint, container) = when (log.type) {
        "SOS" -> Triple(
            Icons.Rounded.Sos,
            AccentCoral,
            AccentCoral.copy(alpha = 0.16f)
        )
        "CHECK_IN" -> Triple(
            Icons.Rounded.CheckCircle,
            AccentEmerald,
            AccentEmerald.copy(alpha = 0.16f)
        )
        "MEMBER" -> Triple(
            Icons.Rounded.PersonAdd,
            AccentIndigo,
            AccentIndigo.copy(alpha = 0.16f)
        )
        "SYSTEM" -> Triple(
            Icons.Rounded.NotificationsActive,
            AccentAmber,
            AccentAmber.copy(alpha = 0.16f)
        )
        else -> Triple(
            Icons.Rounded.Shield,
            AccentCyan,
            AccentCyan.copy(alpha = 0.16f)
        )
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.24f)),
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
                    .height(44.dp)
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
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = log.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatRelativeTime(log.createdAtMs, s.justNow),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = log.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (log.type == "SOS" || (log.latitude != null && log.longitude != null)) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (log.type == "SOS") {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (log.resolved) StatusOnlineGreen.copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    text = if (log.resolved) s.statusResolved else s.statusActive,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (log.resolved) StatusOnlineGreen else MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            if (!log.resolved) {
                                TextButton(onClick = onMarkSafe) {
                                    Text(s.markSafe, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                        if (log.latitude != null && log.longitude != null) {
                            TextButton(onClick = onOpenLocation) {
                                Icon(
                                    Icons.Rounded.OpenInNew,
                                    contentDescription = s.openInMaps,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(s.openInMaps, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}
