package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import com.example.R
import com.example.data.SafeZone
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.i18n.vipStringsFor
import com.example.location.DeviceTelemetry
import com.example.location.LocationTracker
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentCoral
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.StatusOnlineGreen

@Composable
fun ZonesScreen(
    zones: List<SafeZone>,
    telemetry: DeviceTelemetry,
    languageCode: String,
    prefillCoords: Pair<Double, Double>?,
    onPrefillConsumed: () -> Unit,
    onSaveZone: (SafeZone) -> Unit,
    onToggleActive: (SafeZone, Boolean) -> Unit,
    onDeleteZone: (SafeZone) -> Unit
) {
    val s = LocalAppStrings.current
    val vs = remember(languageCode) { vipStringsFor(AppLanguage.fromCode(languageCode)) }
    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingZone by remember { mutableStateOf<SafeZone?>(null) }
    var deletingZone by remember { mutableStateOf<SafeZone?>(null) }
    var pendingCoords by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    val filtered = remember(zones, searchQuery) {
        if (searchQuery.isBlank()) zones
        else zones.filter { it.name.contains(searchQuery, ignoreCase = true) }
    }

    LaunchedEffect(prefillCoords) {
        if (prefillCoords != null) {
            onPrefillConsumed()
            pendingCoords = prefillCoords
            showAddDialog = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Colorful Zones Hero Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)
                    .height(146.dp)
                    .clip(RoundedCornerShape(26.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_zones_banner_1798043350554),
                    contentDescription = s.zonesTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    DeepNavy.copy(alpha = 0.85f),
                                    AccentEmerald.copy(alpha = 0.42f),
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
                        text = s.zonesTitle,
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = AccentEmerald.copy(alpha = 0.94f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${zones.count { it.active }} / ${zones.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.92f),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                ) {
                    IconButton(
                        onClick = { showAddDialog = true },
                        modifier = Modifier.testTag("add_zone_topbar_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddLocationAlt,
                            contentDescription = s.addZone,
                            tint = AccentEmerald
                        )
                    }
                }
            }

            if (zones.isNotEmpty()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(vs.searchHint) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }



            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (zones.isNotEmpty() && searchQuery.isNotBlank()) {
                        EmptyStateCard(
                            title = vs.searchHint,
                            subtitle = "\"$searchQuery\"",
                            actionLabel = s.filterAll,
                            onAction = { searchQuery = "" }
                        )
                    } else {
                        EmptyStateCard(
                            title = s.emptyZonesTitle,
                            subtitle = s.emptyZonesSubtitle,
                            actionLabel = s.addZone,
                            onAction = { showAddDialog = true }
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filtered, key = { it.id }) { zone ->
                        ZoneCard(
                            zone = zone,
                            telemetry = telemetry,
                            onToggle = { onToggleActive(zone, it) },
                            onEdit = { editingZone = zone },
                            onDelete = { deletingZone = zone }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = AccentEmerald,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 18.dp, bottom = 92.dp)
                .testTag("add_zone_fab")
        ) {
            Icon(Icons.Rounded.AddLocationAlt, contentDescription = s.addZone)
        }
    }

    if (showAddDialog || editingZone != null) {
        ZoneEditorDialog(
            initial = editingZone,
            telemetry = telemetry,
            prefillCoords = pendingCoords,
            onDismiss = {
                showAddDialog = false
                editingZone = null
                pendingCoords = null
            },
            onSave = { zone ->
                onSaveZone(zone)
                showAddDialog = false
                editingZone = null
                pendingCoords = null
            }
        )
    }

    deletingZone?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingZone = null },
            title = { Text(s.deleteZoneTitle) },
            text = { Text("${target.icon} ${target.name}\n${s.deleteZoneBody}") },
            dismissButton = {
                TextButton(onClick = { deletingZone = null }) { Text(s.cancel) }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteZone(target)
                        deletingZone = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(s.delete)
                }
            }
        )
    }
}

@Composable
private fun ZoneCard(
    zone: SafeZone,
    telemetry: DeviceTelemetry,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val s = LocalAppStrings.current
    val distance = if (telemetry.latitude != null && telemetry.longitude != null) {
        LocationTracker.distanceMeters(
            telemetry.latitude, telemetry.longitude, zone.latitude, zone.longitude
        )
    } else null
    val inside = distance?.let { it <= zone.radiusMeters }

    val isWatch = zone.type == "watch"
    val zoneColor = if (isWatch) AccentAmber else AccentEmerald

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (inside == true) AccentEmerald.copy(alpha = 0.5f)
            else zoneColor.copy(alpha = 0.24f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(17.dp))
                        .background(
                            Brush.linearGradient(
                                colors = if (isWatch) {
                                    listOf(AccentAmber.copy(alpha = 0.24f), AccentCoral.copy(alpha = 0.16f))
                                } else {
                                    listOf(AccentEmerald.copy(alpha = 0.24f), MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                                }
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(zone.icon, fontSize = 27.sp)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = zone.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${if (zone.type == "watch") s.zoneTypeWatch else s.zoneTypePlace} • ${zone.radiusMeters.toInt()} m",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (distance != null && inside != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (inside) StatusOnlineGreen.copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = if (inside) s.zoneInside else s.zoneOutside,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (inside) StatusOnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = LocationTracker.formatDistance(distance),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Switch(
                    checked = zone.active,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag("zone_switch_${zone.id}")
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = s.edit,
                        tint = zoneColor
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = s.delete,
                        tint = AccentCoral
                    )
                }
            }
        }
    }
}

@Composable
private fun ZoneEditorDialog(
    initial: SafeZone?,
    telemetry: DeviceTelemetry,
    prefillCoords: Pair<Double, Double>?,
    onDismiss: () -> Unit,
    onSave: (SafeZone) -> Unit
) {
    val s = LocalAppStrings.current
    val defaultLat = initial?.latitude ?: prefillCoords?.first ?: telemetry.latitude ?: -6.9175
    val defaultLng = initial?.longitude ?: prefillCoords?.second ?: telemetry.longitude ?: 107.6191

    var name by remember { mutableStateOf(initial?.name ?: "") }
    var icon by remember { mutableStateOf(initial?.icon ?: "🏠") }
    var type by remember { mutableStateOf(initial?.type ?: "place") }
    var radius by remember { mutableFloatStateOf(initial?.radiusMeters ?: 200f) }
    var latText by remember { mutableStateOf(String.format(Locale.US, "%.5f", defaultLat)) }
    var lngText by remember { mutableStateOf(String.format(Locale.US, "%.5f", defaultLng)) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) s.addZone else s.editZone) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(s.zoneIconLabel, style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ZoneEmojis.forEach { e ->
                        val selected = e == icon
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(
                                    width = if (selected) 2.dp else 0.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { icon = e },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(e, fontSize = 22.sp)
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMsg = null
                    },
                    label = { Text(s.zoneNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("zone_name_input")
                )

                Text(s.zoneTypeLabel, style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = type == "place",
                        onClick = { type = "place" },
                        label = { Text(s.zoneTypePlace, maxLines = 1) }
                    )
                    FilterChip(
                        selected = type == "watch",
                        onClick = { type = "watch" },
                        label = { Text(s.zoneTypeWatch, maxLines = 1) }
                    )
                }

                Column {
                    Text(
                        text = "${s.zoneRadiusLabel}: ${radius.toInt()} m",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Slider(
                        value = radius,
                        onValueChange = { radius = it },
                        valueRange = 50f..2000f
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = latText,
                        onValueChange = { latText = it; errorMsg = null },
                        label = { Text(s.zoneLatitudeLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lngText,
                        onValueChange = { lngText = it; errorMsg = null },
                        label = { Text(s.zoneLongitudeLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (telemetry.latitude != null && telemetry.longitude != null) {
                    TextButton(
                        onClick = {
                            latText = String.format(Locale.US, "%.5f", telemetry.latitude)
                            lngText = String.format(Locale.US, "%.5f", telemetry.longitude)
                        }
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.zoneUseCurrentGps)
                    }
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    val lat = latText.replace(",", ".").toDoubleOrNull()
                    val lng = lngText.replace(",", ".").toDoubleOrNull()
                    if (trimmed.isEmpty()) {
                        errorMsg = s.nameRequiredError
                        return@Button
                    }
                    if (lat == null || lng == null || lat !in -90.0..90.0 || lng !in -180.0..180.0) {
                        errorMsg = s.invalidCoordinates
                        return@Button
                    }
                    onSave(
                        (initial ?: SafeZone(name = trimmed, latitude = lat, longitude = lng)).copy(
                            name = trimmed,
                            icon = icon,
                            type = type,
                            latitude = lat,
                            longitude = lng,
                            radiusMeters = radius
                        )
                    )
                },
                modifier = Modifier.testTag("zone_save_button")
            ) {
                Text(s.save)
            }
        }
    )
}
