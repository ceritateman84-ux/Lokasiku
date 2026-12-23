package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.Lock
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.content.Intent
import com.example.data.ActivityLog
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.i18n.VipTier
import com.example.i18n.vipStringsFor
import com.example.sos.SosHelper
import com.example.ui.theme.StatusOnlineGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityScreen(
    logs: List<ActivityLog>,
    languageCode: String,
    vipTier: VipTier,
    onExportReport: () -> String,
    onOpenVip: () -> Unit,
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
        TopAppBar(
            title = { Text(s.activityTitle, style = MaterialTheme.typography.headlineMedium) },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            ),
            actions = {
                if (logs.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            if (!vipTier.allowsExportLogs) {
                                onOpenVip()
                            } else {
                                val report = onExportReport()
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, report)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, vs.exportHistoryBtn))
                            }
                        },
                        modifier = Modifier.testTag("export_logs_button")
                    ) {
                        Icon(
                            imageVector = if (vipTier.allowsExportLogs) Icons.Rounded.Share else Icons.Rounded.Lock,
                            contentDescription = vs.exportHistoryBtn,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier.testTag("clear_logs_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = s.clearAll,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        )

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
                EmptyStateCard(
                    title = s.emptyActivityTitle,
                    subtitle = s.emptyActivitySubtitle
                )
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
            MaterialTheme.colorScheme.error,
            MaterialTheme.colorScheme.errorContainer
        )
        "CHECK_IN" -> Triple(
            Icons.Rounded.CheckCircle,
            StatusOnlineGreen,
            StatusOnlineGreen.copy(alpha = 0.14f)
        )
        "MEMBER" -> Triple(
            Icons.Rounded.PersonAdd,
            MaterialTheme.colorScheme.secondary,
            MaterialTheme.colorScheme.secondaryContainer
        )
        else -> Triple(
            Icons.Rounded.Shield,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.primaryContainer
        )
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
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
                                Text(s.openInMaps)
                            }
                        }
                    }
                }
            }
        }
    }
}
