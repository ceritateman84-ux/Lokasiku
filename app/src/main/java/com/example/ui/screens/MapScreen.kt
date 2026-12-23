package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.unit.sp
import com.example.data.CloudUserProfile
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

private const val DEFAULT_LAT = -6.9175
private const val DEFAULT_LNG = 107.6191

@Composable
fun MapScreen(
    settings: UserSettings,
    telemetry: DeviceTelemetry,
    members: List<FamilyMember>,
    cloudFriends: List<CloudUserProfile>,
    pendingInvitesCount: Int,
    hasBackgroundPermission: Boolean,
    zones: List<SafeZone>,
    activeSos: SosAlert?,
    isFloatingBottomDock: Boolean,
    externalFocusCoords: Pair<Double, Double>? = null,
    externalFocusRequestId: Int = 0,
    onPermissionResult: (Boolean) -> Unit,
    onEnable24hSharing: () -> Unit,
    onDisableSharing: () -> Unit,
    onOpenFriends: () -> Unit,
    onCheckIn: () -> Unit,
    onTriggerSos: () -> Unit,
    onMarkSafe: () -> Unit,
    onQuickAddZoneAt: (lat: Double, lng: Double) -> Unit,
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    var showSosDialog by remember { mutableStateOf(false) }
    var showBgConsentDialog by remember { mutableStateOf(false) }
    var currentLayer by remember { mutableStateOf(MapLayer.STREET) }
    var zoomRequestId by remember { mutableIntStateOf(0) }
    var zoomDelta by remember { mutableDoubleStateOf(0.0) }
    var recenterRequestId by remember { mutableIntStateOf(0) }
    var focusTarget by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var focusRequestId by remember { mutableIntStateOf(0) }
    var pendingEnableAfterFg by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(externalFocusRequestId) {
        if (externalFocusRequestId > 0 && externalFocusCoords != null) {
            focusTarget = externalFocusCoords
            focusRequestId++
        }
    }

    val bgLocationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        onPermissionResult(true)
        onEnable24hSharing()
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !hasBackgroundPermission) {
            bgLocationLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        } else {
            onEnable24hSharing()
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        onPermissionResult(granted)
        if (granted) {
            recenterRequestId++
            if (pendingEnableAfterFg) {
                pendingEnableAfterFg = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !hasBackgroundPermission) {
                    bgLocationLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                } else {
                    onEnable24hSharing()
                }
            }
        } else {
            pendingEnableAfterFg = false
        }
    }

    // Merge real-time cloud friends into map markers so live positions appear automatically
    val mapMembers = remember(cloudFriends, members) {
        val cloudAsMarkers = cloudFriends.mapIndexedNotNull { idx, f ->
            if (f.latitude == null || f.longitude == null || !f.sharingEnabled) return@mapIndexedNotNull null
            FamilyMember(
                id = -(idx.toLong() + 1L),
                name = f.name.ifBlank { f.phoneDisplay },
                phone = f.phoneDisplay,
                avatarEmoji = f.avatarEmoji,
                statusNote = f.statusNote.ifBlank {
                    f.batteryPercent?.let { "Baterai $it%" } ?: ""
                },
                emergencyContact = f.sosActive,
                latitude = f.latitude,
                longitude = f.longitude,
                batteryPercent = f.batteryPercent,
                online = f.online,
                lastSeenMs = f.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
            )
        }
        cloudAsMarkers + members.filter { it.latitude != null && it.longitude != null }
    }

    val centerLat = telemetry.latitude ?: DEFAULT_LAT
    val centerLng = telemetry.longitude ?: DEFAULT_LNG
    val hasLiveFix = telemetry.latitude != null && telemetry.longitude != null
    val emergencyCount = members.count { it.emergencyContact } + cloudFriends.size
    val onlineFriendsCount = cloudFriends.count { it.online }

    val cycleLayer: () -> Unit = {
        currentLayer = when (currentLayer) {
            MapLayer.STREET -> MapLayer.SATELLITE
            MapLayer.SATELLITE -> MapLayer.DARK
            MapLayer.DARK -> MapLayer.STREET
        }
    }

    val startConsentOrEnable: () -> Unit = {
        if (!settings.bgConsent24h) {
            showBgConsentDialog = true
        } else if (!telemetry.hasPermission) {
            pendingEnableAfterFg = true
            locationLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        } else {
            onEnable24hSharing()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-bleed live interactive map (never covered by bulky menus!)
        LiveOsmMap(
            latitude = centerLat,
            longitude = centerLng,
            accuracyMeters = telemetry.accuracyMeters,
            hasLiveFix = hasLiveFix,
            isSosActive = activeSos != null,
            members = mapMembers,
            zones = zones,
            layer = currentLayer,
            youLabel = s.youLabel,
            zoomRequestId = zoomRequestId,
            zoomDelta = zoomDelta,
            recenterRequestId = recenterRequestId,
            focusTarget = focusTarget,
            focusRequestId = focusRequestId,
            onLongPressLatLng = onQuickAddZoneAt,
            modifier = Modifier
                .fillMaxSize()
                .testTag("live_osm_map")
        )

        // Slim frosted top bar (leaves almost the entire map open)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                    border = BorderStroke(
                        1.dp,
                        when {
                            activeSos != null -> AccentCoral.copy(alpha = 0.5f)
                            hasLiveFix -> AccentCyan.copy(alpha = 0.35f)
                            else -> AccentAmber.copy(alpha = 0.35f)
                        }
                    ),
                    shadowElevation = 6.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val dotColor = when {
                            activeSos != null -> AccentCoral
                            hasLiveFix -> StatusOnlineGreen
                            else -> AccentAmber
                        }
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (hasLiveFix) s.gpsActive else s.gpsWaiting,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${LocationTracker.formatCoord(centerLat)}, ${LocationTracker.formatCoord(centerLng)}" +
                                    (telemetry.accuracyMeters?.let { " • ±${it.toInt()}m" } ?: ""),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BatteryBadge(percent = telemetry.batteryPercent, charging = telemetry.charging)
                    }
                }

                // Compact glowing SOS button
                Surface(
                    onClick = { showSosDialog = true },
                    shape = CircleShape,
                    shadowElevation = 8.dp,
                    color = Color.Transparent,
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("map_sos_fab")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(colors = listOf(AccentCoral, Color(0xFFDC2626)))
                            )
                            .border(1.5.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sos,
                            contentDescription = s.sosButton,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            // Active SOS Emergency Banner
            AnimatedVisibility(visible = activeSos != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = s.sosActiveBanner,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Button(
                            onClick = onMarkSafe,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.onError,
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("mark_safe_button")
                        ) {
                            Text(s.markSafe, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }
            }

            // Ultra-compact micro pill row (layer + 24h status + friends + zones)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiniMapPill(
                    icon = Icons.Rounded.Layers,
                    text = currentLayer.labelId,
                    tint = AccentIndigo,
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    textColor = MaterialTheme.colorScheme.onSurface,
                    onClick = cycleLayer,
                    testTag = "map_layer_chip"
                )
                if (settings.sharingEnabled && settings.bgConsent24h) {
                    MiniMapPill(
                        icon = Icons.Rounded.Visibility,
                        text = "24J",
                        tint = Color.White,
                        containerColor = AccentEmerald.copy(alpha = 0.90f),
                        textColor = Color.White,
                        onClick = onDisableSharing,
                        testTag = "map_bg_active_chip"
                    )
                }
                if (cloudFriends.isNotEmpty() || pendingInvitesCount > 0) {
                    MiniMapPill(
                        icon = Icons.Rounded.Groups,
                        text = if (pendingInvitesCount > 0) "$onlineFriendsCount (+$pendingInvitesCount)"
                        else "$onlineFriendsCount/${cloudFriends.size}",
                        tint = Color.White,
                        containerColor = if (pendingInvitesCount > 0) AccentCoral.copy(alpha = 0.92f)
                        else AccentIndigo.copy(alpha = 0.90f),
                        textColor = Color.White,
                        onClick = onOpenFriends,
                        testTag = "map_friends_chip"
                    )
                }
                if (zones.isNotEmpty()) {
                    MiniMapPill(
                        icon = Icons.Rounded.Shield,
                        text = "${zones.count { it.active }}",
                        tint = Color.White,
                        containerColor = AccentCyan.copy(alpha = 0.90f),
                        textColor = Color.White,
                        onClick = null,
                        testTag = "map_zones_chip"
                    )
                }
            }

            // Compact live friend avatar strip — tap any friend to pan straight to their HP location!
            val friendsWithCoords = remember(cloudFriends) {
                cloudFriends.filter { it.latitude != null && it.longitude != null && it.sharingEnabled }
            }
            if (friendsWithCoords.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    friendsWithCoords.forEach { friend ->
                        val chipAccent = when {
                            friend.sosActive -> AccentCoral
                            friend.online -> AccentEmerald
                            else -> MaterialTheme.colorScheme.outline
                        }
                        Surface(
                            onClick = {
                                val fLat = friend.latitude
                                val fLng = friend.longitude
                                if (fLat != null && fLng != null) {
                                    focusTarget = fLat to fLng
                                    focusRequestId++
                                }
                            },
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                            border = BorderStroke(1.2.dp, chipAccent.copy(alpha = 0.7f)),
                            shadowElevation = 4.dp,
                            modifier = Modifier.testTag("map_friend_focus_${friend.userId}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(friend.avatarEmoji, fontSize = 13.sp)
                                Text(
                                    text = friend.name.substringBefore(" ").take(10),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = if (friend.sosActive) AccentCoral else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(chipAccent)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sleek grouped vertical capsule for map zoom & recenter (compact!)
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
            shadowElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = {
                        zoomDelta = 1.0
                        zoomRequestId++
                    },
                    modifier = Modifier.testTag("map_zoom_in_button")
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = s.zoomIn,
                        modifier = Modifier.size(20.dp)
                    )
                }
                HorizontalDivider(modifier = Modifier.width(24.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                IconButton(
                    onClick = {
                        zoomDelta = -1.0
                        zoomRequestId++
                    },
                    modifier = Modifier.testTag("map_zoom_out_button")
                ) {
                    Icon(
                        Icons.Rounded.Remove,
                        contentDescription = s.zoomOut,
                        modifier = Modifier.size(20.dp)
                    )
                }
                HorizontalDivider(modifier = Modifier.width(24.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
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
                        Icons.Rounded.MyLocation,
                        contentDescription = s.recenter,
                        tint = AccentCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Compact floating action deck sitting softly above the floating pill nav dock
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    start = 14.dp,
                    end = 14.dp,
                    bottom = if (isFloatingBottomDock) 84.dp else 14.dp
                ),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!telemetry.hasPermission) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.96f),
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = s.locationPermissionNeeded,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f),
                            maxLines = 2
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
                            Text(s.grantLocation, maxLines = 1, fontSize = 12.sp)
                        }
                    }
                }
            }

            // Ultra-sleek single-row floating control capsule (never blocks the map!)
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.25f)),
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Compact sharing indicator + status
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                if (settings.sharingEnabled && settings.bgConsent24h) {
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
                            imageVector = if (settings.sharingEnabled && settings.bgConsent24h)
                                Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            tint = if (settings.sharingEnabled && settings.bgConsent24h) Color.White
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (settings.sharingEnabled && settings.bgConsent24h) "Berbagi 24J"
                            else "Dijeda",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${cloudFriends.size} teman • ${zones.count { it.active }} zona",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Switch(
                        checked = settings.sharingEnabled && settings.bgConsent24h,
                        onCheckedChange = { wantOn ->
                            if (wantOn) startConsentOrEnable()
                            else onDisableSharing()
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = AccentEmerald
                        ),
                        modifier = Modifier.testTag("sharing_toggle_switch")
                    )

                    FilledTonalIconButton(
                        onClick = onCheckIn,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = AccentEmerald.copy(alpha = 0.16f),
                            contentColor = AccentEmerald
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("check_in_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = s.checkIn,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    FilledTonalIconButton(
                        onClick = {
                            SosHelper.shareLocationText(
                                context = context,
                                latitude = centerLat,
                                longitude = centerLng,
                                label = s.youLabel,
                                batteryPercent = telemetry.batteryPercent
                            )
                        },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = AccentIndigo,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("share_location_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Bagikan",
                            modifier = Modifier.size(20.dp)
                        )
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

    if (showBgConsentDialog) {
        BackgroundConsentDialog(
            onDismiss = { showBgConsentDialog = false },
            onAgreeAndEnable = {
                showBgConsentDialog = false
                if (!telemetry.hasPermission) {
                    pendingEnableAfterFg = true
                    locationLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !hasBackgroundPermission) {
                    bgLocationLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                } else {
                    onEnable24hSharing()
                }
            }
        )
    }
}

@Composable
private fun MiniMapPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color,
    containerColor: Color,
    textColor: Color,
    onClick: (() -> Unit)?,
    testTag: String,
) {
    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(50),
            color = containerColor,
            shadowElevation = 4.dp,
            modifier = Modifier.testTag(testTag)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(icon, contentDescription = text, tint = tint, modifier = Modifier.size(13.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = textColor,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    } else {
        Surface(
            shape = RoundedCornerShape(50),
            color = containerColor,
            shadowElevation = 4.dp,
            modifier = Modifier.testTag(testTag)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(icon, contentDescription = text, tint = tint, modifier = Modifier.size(13.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = textColor,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}
