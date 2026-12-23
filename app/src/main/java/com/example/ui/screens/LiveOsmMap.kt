package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.FamilyMember
import com.example.data.SafeZone
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.TilesOverlay
import java.io.File

enum class MapLayer(val labelId: String, val attribution: String) {
    STREET("Jalan", "© OpenStreetMap"),
    SATELLITE("Satelit", "© Esri World Imagery"),
    DARK("Malam", "© OpenStreetMap")
}

private val EsriSatelliteTileSource = object : OnlineTileSourceBase(
    "EsriWorldImagery",
    0,
    19,
    256,
    "",
    arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/"),
    "© Esri"
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        return baseUrl +
            MapTileIndex.getZoom(pMapTileIndex) + "/" +
            MapTileIndex.getY(pMapTileIndex) + "/" +
            MapTileIndex.getX(pMapTileIndex)
    }
}

private fun configureOsmdroid(context: Context) {
    runCatching {
        val cfg = Configuration.getInstance()
        val appCtx = context.applicationContext
        cfg.userAgentValue = "Lokasiku/1.0 (${appCtx.packageName})"
        val basePath = File(appCtx.cacheDir, "osmdroid").apply { mkdirs() }
        val tileCache = File(basePath, "tiles").apply { mkdirs() }
        cfg.osmdroidBasePath = basePath
        cfg.osmdroidTileCache = tileCache
        cfg.tileFileSystemCacheMaxBytes = 128L * 1024L * 1024L
        cfg.tileFileSystemCacheTrimBytes = 96L * 1024L * 1024L
    }
}

private fun createUserPinDrawable(context: Context, isSos: Boolean): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val sizePx = (48 * density).toInt().coerceAtLeast(48)
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val cx = sizePx / 2f
    val cy = sizePx / 2f
    val coreColor = if (isSos) AndroidColor.parseColor("#DC2626") else AndroidColor.parseColor("#00897B")

    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = coreColor
        alpha = 64
        style = Paint.Style.FILL
    }
    val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        style = Paint.Style.FILL
        setShadowLayer(4 * density, 0f, 1.5f * density, AndroidColor.argb(90, 0, 0, 0))
    }
    val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = coreColor
        style = Paint.Style.FILL
    }
    val centerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        style = Paint.Style.FILL
    }

    canvas.drawCircle(cx, cy, sizePx * 0.46f, haloPaint)
    canvas.drawCircle(cx, cy, sizePx * 0.30f, whitePaint)
    canvas.drawCircle(cx, cy, sizePx * 0.22f, corePaint)
    canvas.drawCircle(cx, cy, sizePx * 0.08f, centerDotPaint)
    return BitmapDrawable(context.resources, bitmap)
}

private fun createMemberPinDrawable(
    context: Context,
    name: String,
    isSos: Boolean,
    isOnline: Boolean,
): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val label = name.trim().take(10).ifEmpty { "Teman" }
    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = 10f * density
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    val labelW = labelPaint.measureText(label)
    val avatarSize = (38 * density).toInt().coerceAtLeast(38)
    val pillW = (labelW + 14 * density).toInt().coerceAtLeast((44 * density).toInt())
    val totalW = maxOf(avatarSize + (8 * density).toInt(), pillW)
    val pillH = (18 * density).toInt()
    val totalH = avatarSize + pillH + (4 * density).toInt()

    val bitmap = Bitmap.createBitmap(totalW, totalH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val cx = totalW / 2f
    val cy = avatarSize / 2f + (2 * density)
    val fill = when {
        isSos -> AndroidColor.parseColor("#DC2626")
        isOnline -> AndroidColor.parseColor("#4F46E5")
        else -> AndroidColor.parseColor("#64748B")
    }

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        style = Paint.Style.FILL
        setShadowLayer(3 * density, 0f, 1.5f * density, AndroidColor.argb(95, 0, 0, 0))
    }
    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fill
        alpha = if (isSos) 95 else 55
        style = Paint.Style.FILL
    }
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fill
        style = Paint.Style.FILL
    }
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = 15f * density
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isSos) AndroidColor.parseColor("#EF4444") else AndroidColor.parseColor("#22C55E")
        style = Paint.Style.FILL
    }
    val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isSos) AndroidColor.parseColor("#DC2626") else AndroidColor.argb(230, 15, 23, 42)
        style = Paint.Style.FILL
    }

    canvas.drawCircle(cx, cy, avatarSize * 0.49f, haloPaint)
    canvas.drawCircle(cx, cy, avatarSize * 0.40f, borderPaint)
    canvas.drawCircle(cx, cy, avatarSize * 0.33f, fillPaint)
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(initial, cx, textY, textPaint)

    if (isOnline || isSos) {
        val dotR = 4.5f * density
        val dotX = cx + avatarSize * 0.27f
        val dotY = cy - avatarSize * 0.27f
        canvas.drawCircle(dotX, dotY, dotR + 1.5f * density, borderPaint)
        canvas.drawCircle(dotX, dotY, dotR, dotPaint)
    }

    val pillRect = RectF(
        cx - pillW / 2f,
        avatarSize.toFloat() + density,
        cx + pillW / 2f,
        (avatarSize + pillH).toFloat()
    )
    canvas.drawRoundRect(pillRect, pillRect.height() / 2f, pillRect.height() / 2f, pillPaint)
    val pillTextY = pillRect.centerY() - (labelPaint.descent() + labelPaint.ascent()) / 2f
    canvas.drawText(label, cx, pillTextY, labelPaint)

    return BitmapDrawable(context.resources, bitmap)
}

private fun createZonePinDrawable(context: Context, name: String, isWatch: Boolean): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isWatch) AndroidColor.parseColor("#D97706") else AndroidColor.parseColor("#00796B")
        style = Paint.Style.FILL
        setShadowLayer(2.5f * density, 0f, 1f * density, AndroidColor.argb(80, 0, 0, 0))
    }
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 1.6f * density
    }
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = 11f * density
        typeface = Typeface.DEFAULT_BOLD
    }
    val label = name.trim().take(12).ifEmpty { "Zona" }
    val textW = textPaint.measureText(label)
    val padH = 9f * density
    val heightPx = (24f * density).toInt().coerceAtLeast(24)
    val widthPx = (textW + padH * 2).toInt().coerceAtLeast((44f * density).toInt())
    val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val rect = RectF(2f * density, 2f * density, widthPx - 2f * density, heightPx - 2f * density)
    val radius = rect.height() / 2f
    canvas.drawRoundRect(rect, radius, radius, badgePaint)
    canvas.drawRoundRect(rect, radius, radius, borderPaint)
    val textY = rect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(label, (widthPx - textW) / 2f, textY, textPaint)
    return BitmapDrawable(context.resources, bitmap)
}

@SuppressLint("ClickableViewAccessibility")
@Composable
fun LiveOsmMap(
    latitude: Double,
    longitude: Double,
    accuracyMeters: Float?,
    hasLiveFix: Boolean,
    isSosActive: Boolean,
    members: List<FamilyMember>,
    zones: List<SafeZone>,
    layer: MapLayer,
    youLabel: String,
    zoomRequestId: Int,
    zoomDelta: Double,
    recenterRequestId: Int,
    focusTarget: Pair<Double, Double>? = null,
    focusRequestId: Int = 0,
    onLongPressLatLng: (lat: Double, lng: Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    remember(context) {
        configureOsmdroid(context)
        true
    }

    var followUser by remember { mutableStateOf(true) }
    var centeredOnLiveFix by remember { mutableStateOf(false) }

    val mapView = remember(context) {
        MapView(context).apply {
            setMultiTouchControls(true)
            isTilesScaledToDpi = true
            isHorizontalMapRepetitionEnabled = false
            isVerticalMapRepetitionEnabled = false
            minZoomLevel = 3.0
            maxZoomLevel = 20.0
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            controller.setZoom(16.0)
            controller.setCenter(GeoPoint(latitude, longitude))
            setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_MOVE) {
                    followUser = false
                }
                false
            }
        }
    }

    // Lifecycle sync so osmdroid pauses tile downloads/GPS overlays safely
    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> runCatching { mapView.onResume() }
                Lifecycle.Event.ON_PAUSE -> runCatching { mapView.onPause() }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        runCatching { mapView.onResume() }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { mapView.onPause() }
            runCatching { mapView.onDetach() }
        }
    }

    // Apply selected real-time tile source & optional dark color matrix
    LaunchedEffect(mapView, layer) {
        when (layer) {
            MapLayer.STREET -> {
                mapView.setTileSource(TileSourceFactory.MAPNIK)
                mapView.overlayManager.tilesOverlay.setColorFilter(null)
            }
            MapLayer.SATELLITE -> {
                mapView.setTileSource(EsriSatelliteTileSource)
                mapView.overlayManager.tilesOverlay.setColorFilter(null)
            }
            MapLayer.DARK -> {
                mapView.setTileSource(TileSourceFactory.MAPNIK)
                mapView.overlayManager.tilesOverlay.setColorFilter(TilesOverlay.INVERT_COLORS)
            }
        }
        mapView.invalidate()
    }

    // Handle smooth zoom +/- buttons
    LaunchedEffect(zoomRequestId) {
        if (zoomRequestId > 0) {
            val nextZoom = (mapView.zoomLevelDouble + zoomDelta).coerceIn(3.0, 20.0)
            mapView.controller.setZoom(nextZoom)
        }
    }

    // Handle explicit recenter button tap
    LaunchedEffect(recenterRequestId) {
        if (recenterRequestId > 0) {
            followUser = true
            mapView.controller.animateTo(GeoPoint(latitude, longitude), 16.5, 450L)
        }
    }

    // Pan smoothly to a specific friend/activity location when selected
    LaunchedEffect(focusRequestId) {
        val target = focusTarget
        if (focusRequestId > 0 && target != null) {
            followUser = false
            mapView.controller.animateTo(GeoPoint(target.first, target.second), 16.8, 520L)
        }
    }

    // Auto-center on first live GPS lock and track smoothly while following
    LaunchedEffect(latitude, longitude, hasLiveFix) {
        val target = GeoPoint(latitude, longitude)
        if (hasLiveFix && !centeredOnLiveFix) {
            centeredOnLiveFix = true
            followUser = true
            mapView.controller.animateTo(target, 16.5, 500L)
        } else if (followUser && hasLiveFix) {
            mapView.controller.animateTo(target)
        }
    }

    AndroidView(
        factory = { mapView },
        update = { view ->
            view.overlays.clear()

            // Long-press receiver for quick Safe Zone creation at exact GPS point
            val eventsReceiver = object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean = false
                override fun longPressHelper(p: GeoPoint?): Boolean {
                    if (p != null) {
                        onLongPressLatLng(p.latitude, p.longitude)
                        return true
                    }
                    return false
                }
            }
            view.overlays.add(MapEventsOverlay(eventsReceiver))

            // Draw saved Safe Zones as accurate real-world meter circles
            zones.filter { it.active }.forEach { zone ->
                val isWatch = zone.type == "watch"
                val strokeColor = if (isWatch) AndroidColor.parseColor("#D97706") else AndroidColor.parseColor("#00796B")
                val fillColor = if (isWatch) AndroidColor.argb(42, 217, 119, 6) else AndroidColor.argb(42, 0, 121, 107)
                val center = GeoPoint(zone.latitude, zone.longitude)

                val circle = Polygon(view).apply {
                    points = Polygon.pointsAsCircle(center, zone.radiusMeters.toDouble().coerceAtLeast(30.0))
                    fillPaint.color = fillColor
                    outlinePaint.color = strokeColor
                    outlinePaint.strokeWidth = 3f
                    title = zone.name
                }
                view.overlays.add(circle)

                val badge = Marker(view).apply {
                    position = center
                    title = zone.name
                    snippet = "Radius ${zone.radiusMeters.toInt()} m"
                    icon = createZonePinDrawable(context, zone.name, isWatch)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                }
                view.overlays.add(badge)
            }

            // Draw live GPS accuracy radius ring
            val userPoint = GeoPoint(latitude, longitude)
            if (hasLiveFix && accuracyMeters != null && accuracyMeters in 5f..500f) {
                val accColor = if (isSosActive) AndroidColor.parseColor("#DC2626") else AndroidColor.parseColor("#00897B")
                val accFill = if (isSosActive) AndroidColor.argb(36, 220, 38, 38) else AndroidColor.argb(36, 0, 137, 123)
                val accCircle = Polygon(view).apply {
                    points = Polygon.pointsAsCircle(userPoint, accuracyMeters.toDouble())
                    fillPaint.color = accFill
                    outlinePaint.color = accColor
                    outlinePaint.strokeWidth = 2f
                }
                view.overlays.add(accCircle)
            }

            // Draw connected friends' live phone positions automatically on the map
            members.forEach { member ->
                val mLat = member.latitude
                val mLng = member.longitude
                if (mLat != null && mLng != null) {
                    val mMarker = Marker(view).apply {
                        position = GeoPoint(mLat, mLng)
                        title = "${member.avatarEmoji} ${member.name}"
                        snippet = listOfNotNull(
                            if (member.emergencyContact) "SOS DARURAT!" else null,
                            member.statusNote.takeIf { it.isNotBlank() },
                            member.batteryPercent?.let { "Baterai $it%" },
                            if (member.online) "Online" else "Offline"
                        ).joinToString(" • ")
                        icon = createMemberPinDrawable(
                            context = context,
                            name = member.name,
                            isSos = member.emergencyContact,
                            isOnline = member.online
                        )
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    }
                    view.overlays.add(mMarker)
                }
            }

            // Draw current user live GPS beacon on top
            val userMarker = Marker(view).apply {
                position = userPoint
                title = youLabel
                snippet = accuracyMeters?.let { "±${it.toInt()} m" }
                icon = createUserPinDrawable(context, isSosActive)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            }
            view.overlays.add(userMarker)

            view.invalidate()
        },
        modifier = modifier
    )
}
