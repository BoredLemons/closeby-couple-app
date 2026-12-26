package com.closeby.app.ui.location

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.closeby.app.R
import com.closeby.app.data.location.TelemetryCollector
import com.closeby.app.data.model.CoupleRoomState
import com.closeby.app.data.model.PartnerRole
import com.closeby.app.ui.theme.ClayAvatarBadge
import com.closeby.app.ui.theme.ClayCard
import com.closeby.app.ui.theme.ClayPill
import com.closeby.app.ui.theme.ClayPrimaryButton
import com.closeby.app.ui.theme.CloseByTheme
import com.closeby.app.ui.theme.CloseByType
import com.closeby.app.util.DateUtils
import com.closeby.app.util.GeoUtils
import com.closeby.app.util.LatLon
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import android.graphics.Color as AndroidColor

private enum class MapFocusTarget { BOTH, ME, PARTNER }

private const val OPENFREEMAP_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"

private const val SRC_ROUTE = "closeby-route-src"
private const val SRC_PINS = "closeby-pins-src"
private const val SRC_MIDPOINT = "closeby-mid-src"

private const val LYR_ROUTE = "closeby-route-lyr"
private const val LYR_PINS = "closeby-pins-lyr"
private const val LYR_MIDPOINT = "closeby-mid-lyr"

private const val IMG_PIN_ME = "pin-me"
private const val IMG_PIN_PARTNER = "pin-partner"
private const val IMG_MID_PILL = "mid-pill"

@Composable
fun LocationScreen(
    state: CoupleRoomState,
    onRefresh: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = CloseByTheme.colors

    var focusTarget by remember { mutableStateOf(MapFocusTarget.BOTH) }
    var focusMenuOpen by remember { mutableStateOf(false) }
    var hasLocationPerm by remember {
        mutableStateOf(TelemetryCollector.hasLocationPermission(context))
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasLocationPerm = result.values.any { it }
        if (hasLocationPerm) onRefresh()
    }

    val myLatLng = if (state.me.hasValidLocation) {
        LatLng(state.me.latitude, state.me.longitude)
    } else null
    val partnerLatLng = if (state.partner.hasValidLocation) {
        LatLng(state.partner.latitude, state.partner.longitude)
    } else null

    val distLabel = "♥ ${GeoUtils.formatDistance(state.distanceKm)}"
    val routePoints = remember(myLatLng, partnerLatLng) {
        if (myLatLng != null && partnerLatLng != null) {
            GeoUtils.interpolateRoute(
                LatLon(myLatLng.latitude, myLatLng.longitude),
                LatLon(partnerLatLng.latitude, partnerLatLng.longitude),
                steps = 40
            ).map { LatLng(it.lat, it.lon) }
        } else {
            emptyList()
        }
    }

    val mapView = remember(context) {
        runCatching { MapLibre.getInstance(context.applicationContext) }
        MapView(context).apply {
            onCreate(Bundle())
        }
    }

    var mapLibreRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var loadedStyleRef by remember { mutableStateOf<Style?>(null) }
    var initialFocused by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    fun applyFocus(target: MapFocusTarget, animate: Boolean = true) {
        focusTarget = target
        val map = mapLibreRef ?: return
        val duration = if (animate) 600 else 0
        runCatching {
            when (target) {
                MapFocusTarget.ME -> if (myLatLng != null) {
                    val cam = CameraPosition.Builder().target(myLatLng).zoom(14.5).build()
                    if (animate) map.animateCamera(CameraUpdateFactory.newCameraPosition(cam), duration)
                    else map.moveCamera(CameraUpdateFactory.newCameraPosition(cam))
                }
                MapFocusTarget.PARTNER -> if (partnerLatLng != null) {
                    val cam = CameraPosition.Builder().target(partnerLatLng).zoom(14.5).build()
                    if (animate) map.animateCamera(CameraUpdateFactory.newCameraPosition(cam), duration)
                    else map.moveCamera(CameraUpdateFactory.newCameraPosition(cam))
                }
                MapFocusTarget.BOTH -> {
                    val d = context.resources.displayMetrics.density
                    if (myLatLng != null && partnerLatLng != null) {
                        val builder = LatLngBounds.Builder()
                        routePoints.forEach { builder.include(it) }
                        builder.include(myLatLng)
                        builder.include(partnerLatLng)
                        val padSide = (46f * d).toInt()
                        val padTop = (110f * d).toInt()
                        val padBottom = (290f * d).toInt()
                        val update = CameraUpdateFactory.newLatLngBounds(
                            builder.build(),
                            padSide,
                            padTop,
                            padSide,
                            padBottom
                        )
                        if (animate) map.animateCamera(update, duration) else map.moveCamera(update)
                    } else {
                        val fallback = myLatLng ?: partnerLatLng ?: LatLng(14.5995, 120.9842)
                        val cam = CameraPosition.Builder().target(fallback).zoom(11.5).build()
                        if (animate) map.animateCamera(CameraUpdateFactory.newCameraPosition(cam), duration)
                        else map.moveCamera(CameraUpdateFactory.newCameraPosition(cam))
                    }
                }
            }
        }
    }

    fun syncOverlayData(style: Style) {
        runCatching {
            // Update teardrop pin bitmaps
            style.addImage(IMG_PIN_ME, createTeardropPinBitmap(context, state.me.role))
            style.addImage(IMG_PIN_PARTNER, createTeardropPinBitmap(context, state.partner.role))
            style.addImage(IMG_MID_PILL, createDistancePillBitmap(context, distLabel))

            // Route GeoJSON
            val routeCoords = routePoints.map { Point.fromLngLat(it.longitude, it.latitude) }
            val routeFc = if (routeCoords.size >= 2) {
                FeatureCollection.fromFeature(Feature.fromGeometry(LineString.fromLngLats(routeCoords)))
            } else {
                FeatureCollection.fromFeatures(emptyArray())
            }
            (style.getSource(SRC_ROUTE) as? GeoJsonSource)?.setGeoJson(routeFc)

            // Pins GeoJSON
            val pinFeatures = mutableListOf<Feature>()
            if (myLatLng != null) {
                val f = Feature.fromGeometry(Point.fromLngLat(myLatLng.longitude, myLatLng.latitude))
                f.addStringProperty("icon", IMG_PIN_ME)
                f.addStringProperty("role", "me")
                pinFeatures += f
            }
            if (partnerLatLng != null) {
                val f = Feature.fromGeometry(Point.fromLngLat(partnerLatLng.longitude, partnerLatLng.latitude))
                f.addStringProperty("icon", IMG_PIN_PARTNER)
                f.addStringProperty("role", "partner")
                pinFeatures += f
            }
            (style.getSource(SRC_PINS) as? GeoJsonSource)?.setGeoJson(FeatureCollection.fromFeatures(pinFeatures))

            // Midpoint pill GeoJSON
            val midFc = if (routePoints.size >= 2) {
                val mid = routePoints[routePoints.size / 2]
                FeatureCollection.fromFeature(Feature.fromGeometry(Point.fromLngLat(mid.longitude, mid.latitude)))
            } else {
                FeatureCollection.fromFeatures(emptyArray())
            }
            (style.getSource(SRC_MIDPOINT) as? GeoJsonSource)?.setGeoJson(midFc)
        }
    }

    LaunchedEffect(loadedStyleRef, myLatLng, partnerLatLng, distLabel, state.me.role, state.partner.role) {
        val style = loadedStyleRef ?: return@LaunchedEffect
        syncOverlayData(style)
        if (!initialFocused && (myLatLng != null || partnerLatLng != null)) {
            initialFocused = true
            applyFocus(focusTarget, animate = false)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = {
                mapView.apply {
                    getMapAsync { map ->
                        mapLibreRef = map
                        map.uiSettings.apply {
                            isCompassEnabled = false
                            isRotateGesturesEnabled = false
                            isTiltGesturesEnabled = false
                            isAttributionEnabled = true
                            isLogoEnabled = true
                        }
                        map.addOnMapClickListener {
                            focusMenuOpen = false
                            true
                        }
                        map.setStyle(Style.Builder().fromUri(OPENFREEMAP_STYLE_URL)) { style ->
                            // Register empty GeoJSON sources
                            style.addSource(GeoJsonSource(SRC_ROUTE))
                            style.addSource(GeoJsonSource(SRC_PINS))
                            style.addSource(GeoJsonSource(SRC_MIDPOINT))

                            // Beaded coral connecting line (crisp vector dots at every zoom!)
                            style.addLayer(
                                LineLayer(LYR_ROUTE, SRC_ROUTE).withProperties(
                                    PropertyFactory.lineColor(AndroidColor.parseColor("#E37D6B")),
                                    PropertyFactory.lineWidth(4.5f),
                                    PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                                    PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                                    PropertyFactory.lineDasharray(arrayOf(0.05f, 2.4f))
                                )
                            )

                            // Midpoint coral ♥ distance pill
                            style.addLayer(
                                SymbolLayer(LYR_MIDPOINT, SRC_MIDPOINT).withProperties(
                                    PropertyFactory.iconImage(IMG_MID_PILL),
                                    PropertyFactory.iconAllowOverlap(true),
                                    PropertyFactory.iconIgnorePlacement(true),
                                    PropertyFactory.iconAnchor(Property.ICON_ANCHOR_CENTER)
                                )
                            )

                            // Avatar teardrop pins (drawn above route & midpoint pill)
                            style.addLayer(
                                SymbolLayer(LYR_PINS, SRC_PINS).withProperties(
                                    PropertyFactory.iconImage("{icon}"),
                                    PropertyFactory.iconAllowOverlap(true),
                                    PropertyFactory.iconIgnorePlacement(true),
                                    PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM)
                                )
                            )

                            loadedStyleRef = style
                            syncOverlayData(style)
                            if (!initialFocused) {
                                initialFocused = true
                                applyFocus(focusTarget, animate = false)
                            }
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Cozy warm twilight veil in Night Mode so the bright vector map matches the evening room
        if (colors.isNight) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x521B1512))
            )
        }

        // Top floating status pill + optional GPS button (edge-to-edge behind status bar)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ClayPill(
                stitched = true,
                showLip = true,
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    state.isDemoMode -> colors.butter
                                    colors.isNight -> colors.sage
                                    else -> colors.sageDeep
                                }
                            )
                    )
                    Text(
                        text = if (state.isDemoMode) "Couple Map • Demo" else "Couple Map • Live",
                        color = colors.text,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!hasLocationPerm) {
                Spacer(modifier = Modifier.width(8.dp))
                ClayPill(
                    containerColor = colors.butter,
                    borderColor = colors.butterDeep,
                    lipColor = colors.butterDeep,
                    modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                    onClick = {
                        permLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Enable GPS",
                            color = Color(0xFF4A3928),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }

        // Bottom stack: matte clay Crosshair focus selector + Live Distance card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 14.dp, end = 14.dp, bottom = 94.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.align(Alignment.End),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedVisibility(
                    visible = focusMenuOpen,
                    enter = fadeIn() + scaleIn(initialScale = 0.85f),
                    exit = fadeOut() + scaleOut(targetScale = 0.85f)
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ClayPill(
                            borderColor = if (focusTarget == MapFocusTarget.PARTNER) colors.coral else colors.chromeBorder,
                            onClick = if (partnerLatLng != null) {
                                {
                                    focusMenuOpen = false
                                    applyFocus(MapFocusTarget.PARTNER)
                                }
                            } else null,
                            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = state.partner.name,
                                    color = if (focusTarget == MapFocusTarget.PARTNER) colors.coral else colors.text,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                ClayAvatarBadge(role = state.partner.role, size = 26.dp)
                            }
                        }

                        ClayPill(
                            borderColor = if (focusTarget == MapFocusTarget.ME) colors.coral else colors.chromeBorder,
                            onClick = if (myLatLng != null) {
                                {
                                    focusMenuOpen = false
                                    applyFocus(MapFocusTarget.ME)
                                }
                            } else null,
                            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Me",
                                    color = if (focusTarget == MapFocusTarget.ME) colors.coral else colors.text,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                ClayAvatarBadge(role = state.me.role, size = 26.dp)
                            }
                        }

                        ClayPill(
                            containerColor = if (focusTarget == MapFocusTarget.BOTH) colors.coral else colors.chrome,
                            borderColor = if (focusTarget == MapFocusTarget.BOTH) colors.coralDeep else colors.chromeBorder,
                            lipColor = if (focusTarget == MapFocusTarget.BOTH) colors.coralDeep else colors.lip,
                            onClick = {
                                focusMenuOpen = false
                                applyFocus(MapFocusTarget.BOTH)
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "Both",
                                    color = if (focusTarget == MapFocusTarget.BOTH) Color(0xFFFFFBF5) else colors.text,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }

                ClayCrosshairButton(
                    active = focusMenuOpen,
                    onClick = { focusMenuOpen = !focusMenuOpen }
                )
            }

            ClayCard(stitched = true, showLip = true, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "LIVE DISTANCE",
                                color = colors.subtext,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.7.sp
                            )
                            if (state.hasBothLocations) {
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = GeoUtils.formatDistance(state.distanceKm),
                                        color = colors.text,
                                        style = CloseByType.display.copy(fontSize = 28.sp, lineHeight = 32.sp)
                                    )
                                    Text(
                                        text = "apart",
                                        color = colors.subtext,
                                        style = CloseByType.body,
                                        modifier = Modifier.padding(bottom = 3.dp)
                                    )
                                }
                            } else {
                                Text(
                                    text = "Waiting for GPS",
                                    color = colors.text,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        ClayPrimaryButton(
                            text = "Refresh",
                            leadingIcon = Icons.Rounded.Refresh,
                            onClick = onRefresh
                        )
                    }

                    val isLow = state.partner.batteryLevel <= 20
                    val barColor = if (isLow) colors.coral else colors.sageDeep
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.surfaceAlt)
                            .border(BorderStroke(1.dp, colors.border), RoundedCornerShape(18.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ClayAvatarBadge(role = state.partner.role, size = 34.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = state.partner.name,
                                    color = colors.text,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = colors.surface
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        state.partner.isFree && colors.isNight -> colors.sage
                                                        state.partner.isFree -> colors.sageDeep
                                                        else -> colors.coral
                                                    }
                                                )
                                        )
                                        Text(
                                            text = if (state.partner.isFree) "Free" else "Working",
                                            color = colors.text,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }
                            val statusLabel = when {
                                state.partner.isCharging -> "Charging"
                                isLow -> "Low Battery"
                                else -> "On Battery"
                            }
                            Text(
                                text = "$statusLabel • ${DateUtils.formatRelativeTime(state.partner.lastUpdatedMillis)}",
                                color = if (isLow) colors.coral else colors.subtext,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = if (state.partner.isCharging) {
                                        Icons.Rounded.BatteryChargingFull
                                    } else {
                                        Icons.Rounded.BatteryFull
                                    },
                                    contentDescription = null,
                                    tint = if (isLow) colors.coral else colors.sageDeep,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "${state.partner.batteryLevel}%",
                                    color = if (isLow) colors.coral else colors.text,
                                    style = CloseByType.captionBold.copy(fontSize = 13.sp, fontFeatureSettings = "tnum")
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(56.dp)
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(colors.border)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth((state.partner.batteryLevel / 100f).coerceIn(0.06f, 1f))
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(barColor)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClayCrosshairButton(
    active: Boolean,
    onClick: () -> Unit
) {
    val colors = CloseByTheme.colors
    val shape = RoundedCornerShape(16.dp)
    val base = colors.chrome
    val lip = colors.lip
    val iconColor = if (active) colors.coral else colors.text

    // Matte sculpted clay slab (zero gloss) matching FloatingClayNavBar
    Box(
        modifier = Modifier
            .size(48.dp)
            .shadow(8.dp, shape, ambientColor = Color(0x3D2E1F14), spotColor = Color(0x472E1F14))
            .clip(shape)
            .background(lip)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 3.5.dp)
                .clip(shape)
                .background(base)
                .border(BorderStroke(1.5.dp, if (active) colors.coral else colors.chromeBorder), shape),
            contentAlignment = Alignment.Center
        ) {
            ComposeCanvas(modifier = Modifier.size(22.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val ringR = size.minDimension * 0.28f
                val tickOuter = size.minDimension * 0.44f
                val strokeW = 2.1.dp.toPx()

                drawCircle(
                    color = iconColor,
                    radius = ringR,
                    center = Offset(cx, cy),
                    style = Stroke(width = strokeW)
                )
                drawCircle(
                    color = iconColor,
                    radius = size.minDimension * 0.13f,
                    center = Offset(cx, cy)
                )
                drawLine(iconColor, Offset(cx, cy - tickOuter), Offset(cx, cy - ringR), strokeW, StrokeCap.Round)
                drawLine(iconColor, Offset(cx, cy + ringR), Offset(cx, cy + tickOuter), strokeW, StrokeCap.Round)
                drawLine(iconColor, Offset(cx - tickOuter, cy), Offset(cx - ringR, cy), strokeW, StrokeCap.Round)
                drawLine(iconColor, Offset(cx + ringR, cy), Offset(cx + tickOuter, cy), strokeW, StrokeCap.Round)
            }
        }
    }
}

private fun createTeardropPinBitmap(context: Context, role: PartnerRole): Bitmap {
    val d = context.resources.displayMetrics.density
    val w = (52f * d).toInt()
    val h = (60f * d).toInt()
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val cx = w / 2f
    val cy = 24f * d
    val r = 18.5f * d
    val accentHex = if (role == PartnerRole.BOY) "#7E9BB2" else "#EAB5B5"

    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(65, 58, 41, 29)
    }
    canvas.drawOval(RectF(cx - 7f * d, h - 7f * d, cx + 7f * d, h - 2f * d), shadowPaint)

    val tipPath = Path().apply {
        moveTo(cx - 9f * d, cy + 12f * d)
        lineTo(cx, h - 5.5f * d)
        lineTo(cx + 9f * d, cy + 12f * d)
        close()
    }
    val creamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#FFFBF5")
    }
    canvas.drawPath(tipPath, creamPaint)
    canvas.drawCircle(cx, cy, r + 3.5f * d, creamPaint)

    val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor(accentHex)
        style = Paint.Style.STROKE
        strokeWidth = 2.2f * d
    }
    canvas.drawCircle(cx, cy, r + 1.5f * d, accentPaint)

    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor(accentHex)
    }
    canvas.drawCircle(cx, h - 4.5f * d, 3.2f * d, creamPaint)
    canvas.drawCircle(cx, h - 4.5f * d, 2.0f * d, dotPaint)

    val resId = if (role == PartnerRole.BOY) R.drawable.avatar_boy else R.drawable.avatar_girl
    val src = BitmapFactory.decodeResource(context.resources, resId)
    if (src != null) {
        val clipPath = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clipPath)
        canvas.drawBitmap(
            src,
            null,
            Rect((cx - r).toInt(), (cy - r).toInt(), (cx + r).toInt(), (cy + r).toInt()),
            Paint(Paint.FILTER_BITMAP_FLAG)
        )
        canvas.restore()
        src.recycle()
    }

    return bitmap
}

private fun createDistancePillBitmap(context: Context, text: String): Bitmap {
    val d = context.resources.displayMetrics.density
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#FFFBF5")
        textSize = 11.5f * d
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val textW = textPaint.measureText(text)
    val padX = 11f * d
    val w = (textW + padX * 2).toInt().coerceAtLeast((54f * d).toInt())
    val h = (26f * d).toInt()
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val rect = RectF(1.5f * d, 1.5f * d, w - 1.5f * d, h - 3.5f * d)
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(65, 120, 48, 32)
    }
    canvas.drawRoundRect(RectF(1.5f * d, 3f * d, w - 1.5f * d, h - 2f * d), h / 2f, h / 2f, shadowPaint)

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#E37D6B")
    }
    canvas.drawRoundRect(rect, h / 2f, h / 2f, bgPaint)

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#FFFBF5")
        style = Paint.Style.STROKE
        strokeWidth = 1.6f * d
    }
    canvas.drawRoundRect(rect, h / 2f, h / 2f, borderPaint)

    val fm = textPaint.fontMetrics
    val textY = rect.centerY() - (fm.ascent + fm.descent) / 2f
    canvas.drawText(text, (w - textW) / 2f, textY, textPaint)

    return bitmap
}
