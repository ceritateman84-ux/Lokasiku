package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sos
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FamilyMember
import com.example.data.SafeZone
import com.example.data.SosAlert
import com.example.data.UserSettings
import com.example.i18n.LocalAppStrings
import com.example.location.DeviceTelemetry
import com.example.location.LocationTracker
import com.example.sos.SosHelper
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentCoral
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.StatusOnlineGreen

// Default fallback anchor (Bandung city center) until device GPS locks
private const val DEFAULT_LAT = -6.9175
private const val DEFAULT_LNG = 107.6191

@Composable
fun MapScreen(
    settings: UserSettings,
    telemetry: DeviceTelemetry,
    members: List<FamilyMember>,
    zones: List<SafeZone>,
    activeSos: SosAlert?,
    onPermissionResult: (Boolean) -> Unit,
    onToggleSharing: (Boolean) -> Unit,
    onCheckIn: () -> Unit,
    onTriggerSos: () -> Unit,
    onMarkSafe: () -> Unit,
    onQuickAddZoneAt: (lat: Double, lng: Double) -> Unit,
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    var showSosDialog by remember { mutableStateOf(false) }
    var currentLayer by remember { mutableStateOf(MapLayer.STREET) }
    var zoomRequestId by remember { mutableIntStateOf(0) }
    var zoomDelta by remember { mutableDoubleStateOf(0.0) }
    var recenterRequestId by remember { mutableIntStateOf(0) }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        onPermissionResult(granted)
        if (granted) {
            recenterRequestId++
        }
    }

    val centerLat = telemetry.latitude ?: DEFAULT_LAT
    val centerLng = telemetry.longitude ?: DEFAULT_LNG
    val hasLiveFix = telemetry.latitude != null && telemetry.longitude != null
    val emergencyCount = members.count { it.emergencyContact }

    val cycleLayer: () -> Unit = {
        currentLayer = when (currentLayer) {
            MapLayer.STREET -> MapLayer.SATELLITE
            MapLayer.SATELLITE -> MapLayer.DARK
            MapLayer.DARK -> MapLayer.STREET
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Real-time interactive visual map (OpenStreetMap & Esri Satellite — zero API key required)
        LiveOsmMap(
            latitude = centerLat,
            longitude = centerLng,
            accuracyMeters = telemetry.accuracyMeters,
            hasLiveFix = hasLiveFix,
            isSosActive = activeSos != null,
            members = members,
            zones = zones,
            layer = currentLayer,
            youLabel = s.youLabel,
            zoomRequestId = zoomRequestId,
            zoomDelta = zoomDelta,
            recenterRequestId = recenterRequestId,
            onLongPressLatLng = onQuickAddZoneAt,
            modifier = Modifier
                .fillMaxSize()
                .testTag("live_osm_map")
        )

        // Top floating status header + SOS button
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                    border = BorderStroke(
                        1.dp,
                        when {
                            activeSos != null -> AccentCoral.copy(alpha = 0.5f)
                            hasLiveFix -> AccentCyan.copy(alpha = 0.35f)
                            else -> AccentAmber.copy(alpha = 0.35f)
                        }
                    ),
                    tonalElevation = 4.dp,
                    shadowElevation = 6.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val dotColor = when {
                            activeSos != null -> AccentCoral
                            hasLiveFix -> StatusOnlineGreen
                            else -> AccentAmber
                        }
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(dotColor.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (hasLiveFix) s.gpsActive else s.gpsWaiting,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${LocationTracker.formatCoord(centerLat)}, ${LocationTracker.formatCoord(centerLng)}" +
                                    (telemetry.accuracyMeters?.let { " • ±${it.toInt()}m" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BatteryBadge(
                            percent = telemetry.batteryPercent,
                            charging = telemetry.charging
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Surface(
                    onClick = { showSosDialog = true },
                    shape = CircleShape,
                    shadowElevation = 8.dp,
                    color = Color.Transparent,
                    modifier = Modifier
                        .size(62.dp)
                        .testTag("map_sos_fab")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(AccentCoral, Color(0xFFDC2626))
                                )
                            )
                            .border(2.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sos,
                            contentDescription = s.sosButton,
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }

            // Active SOS Emergency Banner
            AnimatedVisibility(visible = activeSos != null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = s.sosActiveBanner,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = onMarkSafe,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.onError,
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("mark_safe_button")
                        ) {
                            Text(s.markSafe, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }

            // Colorful map layer pill + active zones + family count
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, AccentIndigo.copy(alpha = 0.3f)),
                    tonalElevation = 2.dp,
                    shadowElevation = 3.dp,
                    onClick = cycleLayer,
                    modifier = Modifier.testTag("map_layer_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = "Ganti tampilan peta",
                            tint = AccentIndigo,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = currentLayer.labelId,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (zones.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = AccentEmerald.copy(alpha = 0.92f),
                        shadowElevation = 3.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${zones.count { it.active }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                if (members.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = AccentIndigo.copy(alpha = 0.92f),
                        shadowElevation = 3.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${members.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Right-side map layer, zoom & recenter controls
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                tonalElevation = 4.dp,
                shadowElevation = 3.dp
            ) {
                IconButton(
                    onClick = cycleLayer,
                    modifier = Modifier.testTag("map_layer_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = "Ganti tampilan peta",
                        tint = AccentIndigo
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                tonalElevation = 4.dp,
                shadowElevation = 3.dp
            ) {
                IconButton(
                    onClick = {
                        zoomDelta = 1.0
                        zoomRequestId++
                    },
                    modifier = Modifier.testTag("map_zoom_in_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = s.zoomIn)
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                tonalElevation = 4.dp,
                shadowElevation = 3.dp
            ) {
                IconButton(
                    onClick = {
                        zoomDelta = -1.0
                        zoomRequestId++
                    },
                    modifier = Modifier.testTag("map_zoom_out_button")
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = s.zoomOut)
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                tonalElevation = 4.dp,
                shadowElevation = 3.dp
            ) {
                IconButton(
                    onClick = {
                        if (!telemetry.hasPermission) {
                            locationLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        } else {
                            onPermissionResult(true)
                            recenterRequestId++
                        }
                    },
                    modifier = Modifier.testTag("map_recenter_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = s.recenter,
                        tint = AccentCyan
                    )
                }
            }
        }

        // Bottom control card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!telemetry.hasPermission) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shadowElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = s.locationPermissionNeeded,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                locationLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("grant_location_button")
                        ) {
                            Text(s.grantLocation, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            // Tile attribution badge
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(
                    text = currentLayer.attribution,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }

            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
                ),
                border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.22f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(
                                    if (settings.sharingEnabled) {
                                        Brush.linearGradient(listOf(AccentCyan, AccentEmerald))
                                    } else {
                                        Brush.linearGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.surfaceVariant,
                                                MaterialTheme.colorScheme.surfaceVariant
                                            )
                                        )
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (settings.sharingEnabled) Icons.Rounded.Visibility
                                else Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                tint = if (settings.sharingEnabled) Color.White
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (settings.sharingEnabled) s.sharingActive else s.sharingPaused,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (zones.isEmpty()) "${s.metricFamily}: ${members.size} • Tahan peta untuk tambah zona"
                                else "${s.metricFamily}: ${members.size} • ${s.metricZones}: ${zones.size}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = settings.sharingEnabled,
                            onCheckedChange = onToggleSharing,
                            modifier = Modifier.testTag("sharing_toggle_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onCheckIn,
                            shape = RoundedCornerShape(15.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = AccentEmerald.copy(alpha = 0.16f),
                                contentColor = AccentEmerald
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("check_in_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = s.checkIn,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = {
                                SosHelper.shareLocationText(
                                    context = context,
                                    latitude = centerLat,
                                    longitude = centerLng,
                                    label = s.youLabel,
                                    batteryPercent = telemetry.batteryPercent
                                )
                            },
                            shape = RoundedCornerShape(15.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentIndigo,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_location_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Bagikan",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSosDialog) {
        SosConfirmDialog(
            emergencyContactCount = emergencyCount,
            onDismiss = { showSosDialog = false },
            onConfirm = {
                showSosDialog = false
                onTriggerSos()
            }
        )
    }
}
