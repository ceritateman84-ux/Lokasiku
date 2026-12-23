package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SafeZone
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.i18n.VipTier
import com.example.i18n.vipStringsFor
import com.example.location.DeviceTelemetry
import com.example.location.LocationTracker
import com.example.ui.theme.StatusOnlineGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZonesScreen(
    zones: List<SafeZone>,
    telemetry: DeviceTelemetry,
    languageCode: String,
    vipTier: VipTier,
    onOpenVip: () -> Unit,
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
    val limitReached = zones.size >= vipTier.maxZones
    val filtered = remember(zones, searchQuery) {
        if (searchQuery.isBlank()) zones
        else zones.filter { it.name.contains(searchQuery, ignoreCase = true) }
    }

    LaunchedEffect(prefillCoords) {
        if (prefillCoords != null) {
            pendingCoords = prefillCoords
            showAddDialog = true
            onPrefillConsumed()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = { Text(s.zonesTitle, style = MaterialTheme.typography.headlineMedium) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                actions = {
                    IconButton(
                        onClick = { if (limitReached) onOpenVip() else showAddDialog = true },
                        modifier = Modifier.testTag("add_zone_topbar_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddLocationAlt,
                            contentDescription = s.addZone,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )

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

            if (limitReached) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                        Text(
                            text = vs.limitReachedZones,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onOpenVip) { Text(vs.upgradeBtn) }
                    }
                }
            }

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyStateCard(
                        title = s.emptyZonesTitle,
                        subtitle = s.emptyZonesSubtitle,
                        actionLabel = if (limitReached) vs.upgradeBtn else s.addZone,
                        onAction = { if (limitReached) onOpenVip() else showAddDialog = true }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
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
            onClick = { if (limitReached) onOpenVip() else showAddDialog = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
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

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(zone.icon, fontSize = 26.sp)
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
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = s.delete,
                        tint = MaterialTheme.colorScheme.error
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
    var latText by remember { mutableStateOf(String.format("%.5f", defaultLat)) }
    var lngText by remember { mutableStateOf(String.format("%.5f", defaultLng)) }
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == "place",
                        onClick = { type = "place" },
                        label = { Text(s.zoneTypePlace) }
                    )
                    FilterChip(
                        selected = type == "watch",
                        onClick = { type = "watch" },
                        label = { Text(s.zoneTypeWatch) }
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
                        label = { Text(s.zoneLatitudeLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lngText,
                        onValueChange = { lngText = it; errorMsg = null },
                        label = { Text(s.zoneLongitudeLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (telemetry.latitude != null && telemetry.longitude != null) {
                    TextButton(
                        onClick = {
                            latText = String.format("%.5f", telemetry.latitude)
                            lngText = String.format("%.5f", telemetry.longitude)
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
