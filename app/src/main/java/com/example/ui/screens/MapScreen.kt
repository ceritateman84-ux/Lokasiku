package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sos
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.FamilyMember
import com.example.data.SafeZone
import com.example.data.SosAlert
import com.example.data.UserSettings
import com.example.i18n.LocalAppStrings
import com.example.i18n.VipTier
import com.example.location.DeviceTelemetry
import com.example.location.LocationTracker
import com.example.sos.SosHelper
import com.example.ui.theme.StatusOnlineGreen
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

// Default fallback radar anchor (Bandung city center, matching original draft) until GPS locks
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
    onOpenVip: () -> Unit = {},
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    var showSosDialog by remember { mutableStateOf(false) }
    var radiusScaleMeters by remember { mutableFloatStateOf(1000f) } // Outer ring = 1km default

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        onPermissionResult(granted)
    }

    val centerLat = telemetry.latitude ?: DEFAULT_LAT
    val centerLng = telemetry.longitude ?: DEFAULT_LNG
    val hasLiveFix = telemetry.latitude != null && telemetry.longitude != null

    val infinite = rememberInfiniteTransition(label = "radarPulse")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (activeSos != null) 1100 else 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulseProgress"
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
    val bgTop = MaterialTheme.colorScheme.background
    val bgCenter = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)

    val emergencyCount = members.count { it.emergencyContact }

    Box(modifier = Modifier.fillMaxSize()) {
        // Interactive Topographic Radar Canvas
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(bgCenter, bgTop),
                        radius = 1200f
                    )
                )
                .pointerInput(centerLat, centerLng, radiusScaleMeters) {
                    detectTapGestures(
                        onLongPress = { offset ->
                            val maxRadiusPx = min(size.width, size.height) * 0.42f
                            val metersPerPx = radiusScaleMeters / maxRadiusPx
                            val dxMeters = (offset.x - size.width / 2f) * metersPerPx
                            val dyMeters = -(offset.y - size.height / 2f) * metersPerPx
                            val dLat = dyMeters / 111_320.0
                            val dLng = dxMeters / (111_320.0 * cos(Math.toRadians(centerLat)).coerceAtLeast(0.1))
                            onQuickAddZoneAt(centerLat + dLat, centerLng + dLng)
                        }
                    )
                }
        ) {
            val center = Offset(size.width / 2f, size.height * 0.46f)
            val maxR = min(size.width, size.height) * 0.42f

            // Subtle coordinate grid
            val step = 56.dp.toPx()
            var gx = center.x % step
            while (gx < size.width) {
                drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                gx += step
            }
            var gy = center.y % step
            while (gy < size.height) {
                drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                gy += step
            }

            // Concentric radar distance rings
            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
            listOf(0.25f, 0.5f, 0.75f, 1f).forEachIndexed { idx, frac ->
                val ringColor = if (activeSos != null) errorColor.copy(alpha = 0.28f)
                else primaryColor.copy(alpha = if (idx == 3) 0.34f else 0.20f)
                drawCircle(
                    color = ringColor,
                    radius = maxR * frac,
                    center = center,
                    style = Stroke(width = if (idx == 3) 2f else 1.5f, pathEffect = if (idx % 2 == 0) dash else null)
                )
            }

            // Cardinal crosshairs
            drawLine(gridColor, Offset(center.x - maxR, center.y), Offset(center.x + maxR, center.y), 1.5f)
            drawLine(gridColor, Offset(center.x, center.y - maxR), Offset(center.x, center.y + maxR), 1.5f)

            // Animated pulse wave
            val activeAccent = if (activeSos != null) errorColor else primaryColor
            if (settings.sharingEnabled || activeSos != null) {
                drawCircle(
                    color = activeAccent.copy(alpha = (1f - pulse) * 0.30f),
                    radius = maxR * (0.12f + pulse * 0.85f),
                    center = center,
                    style = Stroke(width = if (activeSos != null) 6f else 3f)
                )
            }

            // Plot saved Safe/Watch Zones scaled to real Haversine offset
            zones.filter { it.active }.forEach { zone ->
                val dist = LocationTracker.distanceMeters(centerLat, centerLng, zone.latitude, zone.longitude)
                val bearingRad = Math.toRadians(
                    LocationTracker.bearingDegrees(centerLat, centerLng, zone.latitude, zone.longitude)
                )
                val clampedDistPx = ((dist / radiusScaleMeters) * maxR).toFloat().coerceAtMost(maxR * 0.96f)
                val zx = center.x + (sin(bearingRad) * clampedDistPx).toFloat()
                val zy = center.y - (cos(bearingRad) * clampedDistPx).toFloat()
                val zoneRadiusPx = ((zone.radiusMeters / radiusScaleMeters) * maxR).coerceIn(14f, maxR * 0.6f)
                val zoneColor = if (zone.type == "watch") Color(0xFFD97706) else primaryColor
                drawCircle(
                    color = zoneColor.copy(alpha = 0.14f),
                    radius = zoneRadiusPx,
                    center = Offset(zx, zy)
                )
                drawCircle(
                    color = zoneColor.copy(alpha = 0.72f),
                    radius = zoneRadiusPx,
                    center = Offset(zx, zy),
                    style = Stroke(width = 2.5f)
                )
                drawCircle(
                    color = zoneColor,
                    radius = 7.dp.toPx(),
                    center = Offset(zx, zy)
                )
            }

            // Plot Family contacts with coordinates
            members.forEachIndexed { idx, member ->
                val mLat = member.latitude
                val mLng = member.longitude
                val offsetPos = if (mLat != null && mLng != null) {
                    val dist = LocationTracker.distanceMeters(centerLat, centerLng, mLat, mLng)
                    val bearingRad = Math.toRadians(
                        LocationTracker.bearingDegrees(centerLat, centerLng, mLat, mLng)
                    )
                    val px = ((dist / radiusScaleMeters) * maxR).toFloat().coerceAtMost(maxR * 0.9f)
                    Offset(
                        center.x + (sin(bearingRad) * px).toFloat(),
                        center.y - (cos(bearingRad) * px).toFloat()
                    )
                } else {
                    // Place contacts without coordinates cleanly along inner orbit hint
                    val angle = Math.toRadians(45.0 + idx * 72.0)
                    val px = maxR * 0.58f
                    Offset(
                        center.x + (cos(angle) * px).toFloat(),
                        center.y + (sin(angle) * px).toFloat()
                    )
                }
                val pinColor = if (member.emergencyContact) errorColor else StatusOnlineGreen
                drawCircle(color = Color.White, radius = 12.dp.toPx(), center = offsetPos)
                drawCircle(color = pinColor, radius = 9.dp.toPx(), center = offsetPos)
            }

            // User center marker
            drawCircle(color = Color.White, radius = 18.dp.toPx(), center = center)
            drawCircle(color = activeAccent, radius = 13.dp.toPx(), center = center)
            drawCircle(color = Color.White, radius = 5.dp.toPx(), center = center)
        }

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
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    tonalElevation = 4.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        activeSos != null -> MaterialTheme.colorScheme.error
                                        hasLiveFix -> StatusOnlineGreen
                                        else -> MaterialTheme.colorScheme.tertiary
                                    }
                                )
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (hasLiveFix) s.gpsActive else s.gpsWaiting,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${LocationTracker.formatCoord(centerLat)}, ${LocationTracker.formatCoord(centerLng)}" +
                                    (telemetry.accuracyMeters?.let { " • ±${it.toInt()}m" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        BatteryBadge(
                            percent = telemetry.batteryPercent,
                            charging = telemetry.charging
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                FloatingActionButton(
                    onClick = { showSosDialog = true },
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                    shape = CircleShape,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
                    modifier = Modifier
                        .size(60.dp)
                        .testTag("map_sos_fab")
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.Sos,
                            contentDescription = s.sosButton,
                            modifier = Modifier.size(26.dp)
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
                            Text(s.markSafe, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Scale label pill
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    tonalElevation = 2.dp
                ) {
                    Text(
                        text = "Radar: ${LocationTracker.formatDistance(radiusScaleMeters.toDouble())}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                if (zones.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "${zones.count { it.active }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                if (settings.vipTier != VipTier.FREE) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFFF59E0B),
                        onClick = onOpenVip
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = "VIP",
                                tint = Color.Black,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (settings.vipTier == VipTier.FAMILY_VIP) "VIP" else "PLUS",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Black,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Right-side map zoom & recenter controls
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                tonalElevation = 4.dp
            ) {
                IconButton(
                    onClick = { radiusScaleMeters = (radiusScaleMeters / 2f).coerceAtLeast(250f) },
                    modifier = Modifier.testTag("map_zoom_in_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = s.zoomIn)
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                tonalElevation = 4.dp
            ) {
                IconButton(
                    onClick = { radiusScaleMeters = (radiusScaleMeters * 2f).coerceAtMost(8000f) },
                    modifier = Modifier.testTag("map_zoom_out_button")
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = s.zoomOut)
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                tonalElevation = 4.dp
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
                        }
                    },
                    modifier = Modifier.testTag("map_recenter_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = s.recenter,
                        tint = MaterialTheme.colorScheme.primary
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!telemetry.hasPermission) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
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
                            modifier = Modifier.testTag("grant_location_button")
                        ) {
                            Text(s.grantLocation)
                        }
                    }
                }
            }

            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (settings.sharingEnabled) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (settings.sharingEnabled) Icons.Rounded.Visibility
                                else Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                tint = if (settings.sharingEnabled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (settings.sharingEnabled) s.sharingActive else s.sharingPaused,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (zones.isEmpty()) s.noZonesOnMapHint
                                else "${s.metricFamily}: ${members.size} • ${s.metricZones}: ${zones.size}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.sharingEnabled,
                            onCheckedChange = onToggleSharing,
                            modifier = Modifier.testTag("sharing_toggle_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onCheckIn,
                            shape = RoundedCornerShape(14.dp),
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
                            Text(s.checkIn, maxLines = 1)
                        }
                        Button(
                            onClick = {
                                SosHelper.openInMaps(context, centerLat, centerLng, s.youLabel)
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_external_maps_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.openInMaps, maxLines = 1)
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
