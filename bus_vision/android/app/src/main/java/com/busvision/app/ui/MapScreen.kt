package com.busvision.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.Color as AColor
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberStandardBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.busvision.app.data.Point
import com.busvision.app.notify.TripNotifier
import com.busvision.app.ui.components.RouteOptionCard
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

private fun congestionColor(ratio: Double): Int = when {
    ratio < 1.15 -> AColor.parseColor("#10B981") // Green
    ratio < 1.4 -> AColor.parseColor("#F59E0B")  // Amber
    else -> AColor.parseColor("#EF4444")         // Red
}

private fun List<Point>.geo() = map { GeoPoint(it.lat, it.lon) }

private fun createBusMarkerDrawable(ctx: Context, number: String, load: Double, free: Int): Drawable {
    val density = ctx.resources.displayMetrics.density
    val widthPx = (110 * density).toInt()
    val heightPx = (50 * density).toInt()
    val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.parseColor("#14202E")
        style = Paint.Style.FILL
    }
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.parseColor("#3B82F6")
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
    }
    val textRoutePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.WHITE
        textSize = 15f * density
        typeface = Typeface.DEFAULT_BOLD
    }
    val textInfoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.parseColor("#94A3B8")
        textSize = 11f * density
        typeface = Typeface.DEFAULT
    }
    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (free >= 10) AColor.parseColor("#10B981") else AColor.parseColor("#EF4444")
        style = Paint.Style.FILL
    }

    val rect = android.graphics.RectF(2f, 2f, (widthPx - 2).toFloat(), (heightPx - 2).toFloat())
    canvas.drawRoundRect(rect, 16f * density, 16f * density, bgPaint)
    canvas.drawRoundRect(rect, 16f * density, 16f * density, borderPaint)

    canvas.drawText("🚌 $number", 12f * density, 22f * density, textRoutePaint)
    canvas.drawText("👥 ${(load * 40).toInt()}/40", 12f * density, 40f * density, textInfoPaint)
    canvas.drawCircle(widthPx - 16f * density, 34f * density, 4f * density, dotPaint)

    return BitmapDrawable(ctx.resources, bitmap)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(vm: BusViewModel, onNavigateToPlan: () -> Unit = {}) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val uiState = vm.uiState

    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    val scope = rememberCoroutineScope()

    val animatedBusLat = remember { mutableStateMapOf<String, Animatable<Float, *>>() }
    val animatedBusLon = remember { mutableStateMapOf<String, Animatable<Float, *>>() }

    LaunchedEffect(uiState.live?.buses) {
        uiState.live?.buses?.forEach { bus ->
            val latAnim = animatedBusLat.getOrPut(bus.id) { Animatable(bus.lat.toFloat()) }
            val lonAnim = animatedBusLon.getOrPut(bus.id) { Animatable(bus.lon.toFloat()) }
            scope.launch { latAnim.animateTo(bus.lat.toFloat(), tween(1000)) }
            scope.launch { lonAnim.animateTo(bus.lon.toFloat(), tween(1000)) }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapViewRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> mapViewRef?.onPause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiState.selectedOption) {
        val map = mapViewRef ?: return@LaunchedEffect
        val pts = uiState.selectedOption?.legs?.flatMap { it.path.geo() } ?: return@LaunchedEffect
        if (pts.isNotEmpty()) {
            val minLat = pts.minOf { it.latitude }
            val maxLat = pts.maxOf { it.latitude }
            val minLon = pts.minOf { it.longitude }
            val maxLon = pts.maxOf { it.longitude }
            val box = BoundingBox(maxLat + 0.005, maxLon + 0.005, minLat - 0.005, minLon - 0.005)
            map.zoomToBoundingBox(box, true, 120)
        }
    }

    val scaffoldState = rememberBottomSheetScaffoldState(
        bottomSheetState = rememberStandardBottomSheetState(initialValue = SheetValue.PartiallyExpanded)
    )

    BottomSheetScaffold(
        scaffoldState = scaffoldState,
        sheetPeekHeight = 220.dp,
        sheetShape = MaterialTheme.shapes.extraLarge,
        sheetContainerColor = Color(0xFF0F172A),
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.Gray.copy(alpha = 0.5f))
                )
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "✨ Recommended Routes",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "See all ➔",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF3B82F6),
                        modifier = Modifier.clickable { onNavigateToPlan() }
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))

                val routesToDisplay = if (uiState.options.isNotEmpty()) uiState.options else listOf(
                    com.busvision.app.data.RouteOption(
                        "Bus 23", "Ավտոբուս 23", 24, 0, 18, 1.05, "Fast flow", "Արագ",
                        listOf(com.busvision.app.data.Leg("walk", null, "Origin", "Republic Sq.", "Սկիզբ", "Հանրապետության Հրապարակ", 0, 2, null, emptyList()),
                            com.busvision.app.data.Leg("bus", "23", "Republic Sq.", "Komitas Ave.", "Հանրապետության Հրապարակ", "Կոմիտաս", 2, 22, 18, emptyList())),
                        emptyList()
                    ),
                    com.busvision.app.data.RouteOption(
                        "Bus 48", "Ավտոբուս 48", 27, 0, 5, 1.25, "Moderate", "Չափավոր",
                        listOf(com.busvision.app.data.Leg("walk", null, "Origin", "Republic Sq.", "Սկիզբ", "Հանրապետության Հրապարակ", 0, 1, null, emptyList()),
                            com.busvision.app.data.Leg("bus", "48", "Republic Sq.", "Komitas Ave.", "Հանրապետության Հրապարակ", "Կոմիտաս", 1, 26, 5, emptyList())),
                        emptyList()
                    ),
                    com.busvision.app.data.RouteOption(
                        "Bus 37", "Ավտոբուս 37", 30, 0, 32, 1.0, "Fast flow", "Արագ",
                        listOf(com.busvision.app.data.Leg("walk", null, "Origin", "Republic Sq.", "Սկիզբ", "Հանրապետության Հրապարակ", 0, 3, null, emptyList()),
                            com.busvision.app.data.Leg("bus", "37", "Republic Sq.", "Komitas Ave.", "Հանրապետության Հրապարակ", "Կոմիտաս", 3, 27, 32, emptyList())),
                        emptyList()
                    )
                )

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    items(routesToDisplay, key = { it.name + it.totalMin }) { opt ->
                        RouteOptionCard(
                            opt = opt,
                            isSelected = uiState.selectedOption == opt,
                            onSelect = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                vm.selectOption(opt)
                            },
                            onShowOnMap = { vm.selectOption(opt) },
                            onStartTrip = {
                                vm.startTrip(opt)
                                TripNotifier.start(context, opt.notifications)
                            }
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color(0xFF0B131C))
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    Configuration.getInstance().userAgentValue = ctx.packageName
                    MapView(ctx).apply {
                        setTileSource(TileSourceFactory.MAPNIK)
                        setMultiTouchControls(true)
                        controller.setZoom(14.0)
                        controller.setCenter(GeoPoint(40.185, 44.51))
                        mapViewRef = this
                    }
                },
                update = { map ->
                    map.overlays.clear()

                    uiState.live?.segments?.forEach { s ->
                        map.overlays.add(Polyline().apply {
                            setPoints(s.path.geo())
                            outlinePaint.color = congestionColor(s.ratio)
                            outlinePaint.strokeWidth = 10f
                            outlinePaint.strokeCap = Paint.Cap.ROUND
                        })
                    }

                    uiState.selectedOption?.legs?.forEach { leg ->
                        map.overlays.add(Polyline().apply {
                            setPoints(leg.path.geo())
                            outlinePaint.color = AColor.parseColor("#3B82F6")
                            outlinePaint.strokeWidth = 16f
                            outlinePaint.strokeCap = Paint.Cap.ROUND
                        })
                    }

                    val busesToRender = if (uiState.live?.buses.isNullOrEmpty()) {
                        listOf(
                            com.busvision.app.data.Bus("1", "23", "23", "Komitas", 40.19, 44.52, 0.3, 18),
                            com.busvision.app.data.Bus("2", "20", "20", "Opera", 40.18, 44.50, 0.2, 25)
                        )
                    } else uiState.live!!.buses

                    busesToRender.forEach { b ->
                        val latVal = animatedBusLat[b.id]?.value
                        val lat = if (latVal != null) latVal.toDouble() else b.lat
                        val lonVal = animatedBusLon[b.id]?.value
                        val lon = if (lonVal != null) lonVal.toDouble() else b.lon

                        map.overlays.add(Marker(map).apply {
                            position = GeoPoint(lat, lon)
                            title = "Bus ${b.number}"
                            icon = createBusMarkerDrawable(context, b.number, b.load, b.free)
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        })
                    }

                    map.invalidate()
                },
                onRelease = { it.onDetach() }
            )

            // Top Header: Logo + "Bus Vision" + Profile Avatar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF3B82F6),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("🚌", style = MaterialTheme.typography.titleMedium)
                    }
                }

                Text(
                    text = "Bus Vision",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                    color = Color.White
                )

                Surface(
                    shape = CircleShape,
                    color = Color(0xFF14202E),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("👤", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }

            // Search Bar & Secondary Origin Selector
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 64.dp)
                    .align(Alignment.TopCenter),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToPlan() },
                    shape = RoundedCornerShape(28.dp),
                    color = Color(0xFF14202E).copy(alpha = 0.9f),
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("✨", modifier = Modifier.padding(end = 10.dp))
                        Text(
                            text = "Where do you want to go?",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF3B82F6),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("✈️", fontSize = 12.sp)
                            }
                        }
                    }
                }

                Surface(
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF14202E).copy(alpha = 0.9f),
                    shadowElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("📍", fontSize = 12.sp)
                        Text(
                            text = "Your location: Republic Square",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            fontWeight = FontWeight.Medium
                        )
                        Text("⇄", color = Color(0xFF3B82F6), fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Traffic Legend Card on Right
            Card(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 16.dp),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF14202E).copy(alpha = 0.9f))
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Traffic", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF10B981)))
                        Text("Low", style = MaterialTheme.typography.bodySmall, color = Color.Gray, fontSize = 10.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFF59E0B)))
                        Text("Medium", style = MaterialTheme.typography.bodySmall, color = Color.Gray, fontSize = 10.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFEF4444)))
                        Text("High", style = MaterialTheme.typography.bodySmall, color = Color.Gray, fontSize = 10.sp)
                    }
                }
            }

            // Floating Location Button
            FloatingActionButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    mapViewRef?.controller?.animateTo(GeoPoint(40.185, 44.51))
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 260.dp, end = 16.dp),
                containerColor = Color(0xFF14202E),
                contentColor = Color(0xFF3B82F6),
                shape = CircleShape
            ) {
                Text("🧭", style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}
