package com.tenura.app.ui.properties

import com.tenura.app.ui.components.LinkButton
import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.tenura.app.domain.PropertyLocation
import com.tenura.app.receipt.Sharing
import com.tenura.app.ui.components.PrimaryButton
import com.tenura.app.ui.components.ShowInSheetHost
import com.tenura.app.ui.components.TextInput
import com.tenura.app.ui.theme.Brand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sinh
import kotlin.math.tan

private const val MAX_MAP_LATITUDE = 85.05112878
private const val MIN_ZOOM = 3.0
private const val MAX_ZOOM = 19.0
private const val PIN_ZOOM = 13.0
private val india = requireNotNull(PropertyLocation.fromCoordinates(22.9734, 78.6569))

@Composable
internal fun PropertyMapPicker(
    selected: PropertyLocation?,
    address: String,
    onDismiss: () -> Unit,
    onPick: (PropertyLocation) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val initial = selected ?: india
    var latitude by rememberSaveable { mutableStateOf(initial.latitude) }
    var longitude by rememberSaveable { mutableStateOf(initial.longitude) }
    var zoom by rememberSaveable { mutableStateOf(if (selected == null) 4.0 else 17.0) }
    var moved by rememberSaveable { mutableStateOf(selected != null) }
    var addressQuery by rememberSaveable { mutableStateOf(address.replace('\n', ' ')) }
    var coordinates by rememberSaveable { mutableStateOf("") }
    var showCoordinates by rememberSaveable { mutableStateOf(false) }
    var searchMessage by remember { mutableStateOf<String?>(null) }
    var finding by remember { mutableStateOf(false) }
    var mapReady by remember { mutableStateOf(false) }
    val pin = requireNotNull(PropertyLocation.fromCoordinates(latitude, longitude))
    fun moveTo(location: PropertyLocation, newZoom: Double) {
        latitude = location.latitude
        longitude = location.longitude
        zoom = newZoom
        moved = true
    }
    val coordinatePin = PropertyLocation.parse(coordinates)
    fun findAddress() {
        val query = addressQuery.trim()
        if (finding || query.isEmpty()) return
        finding = true
        searchMessage = null
        scope.launch {
            try {
                val result = withTimeoutOrNull(8_000) { geocodeProperty(context, query) }
                if (result == null) {
                    searchMessage = "No match found. Try the area or PIN code, move the map, or enter coordinates."
                } else {
                    moveTo(result, 16.0)
                    searchMessage = "Move the pin to the exact entrance before saving."
                }
            } finally {
                finding = false
            }
        }
    }

    BackHandler(onBack = onDismiss)
    ShowInSheetHost {
        Surface(Modifier.fillMaxSize(), color = Brand.Background) {
            BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
                val mapHeight = (maxHeight * 0.44f).coerceIn(250.dp, 400.dp)
                Column(Modifier.fillMaxSize().testTag("property_map_picker")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to property")
                        }
                        Text("Pick property location", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    }
                    Column(
                        Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TextInput(
                            addressQuery, { addressQuery = it }, "Find an address",
                            imeAction = ImeAction.Done, testTag = "map_address_query",
                        )
                        TextButton(onClick = ::findAddress, enabled = !finding && addressQuery.isNotBlank()) {
                            Text(if (finding) "Finding address…" else "Find on map")
                        }
                        searchMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.Muted) }
                        Text(
                            if (zoom < PIN_ZOOM) "Zoom in to place the pin at the entrance." else "Drag the map to place the pin at the entrance.",
                            style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                        )
                        PinMap(pin, zoom, mapHeight, { point, level -> moveTo(point, level) }, { mapReady = it })
                        Text(pin.coordinates, style = MaterialTheme.typography.labelMedium, color = Brand.Muted, modifier = Modifier.testTag("map_pin_coordinates"))
                        TextButton(onClick = { showCoordinates = !showCoordinates }) {
                            Text(if (showCoordinates) "Hide coordinate entry" else "Enter coordinates instead")
                        }
                        if (showCoordinates) {
                            TextInput(
                                coordinates, { coordinates = it }, "Latitude, longitude",
                                placeholder = "12.971600, 77.594600", testTag = "map_coordinates_input", imeAction = ImeAction.Done,
                            )
                            Text("Paste the coordinates of a pin from your maps app.", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                        }
                    }
                    PrimaryButton(
                        "Use this location", { onPick(if (showCoordinates) coordinatePin ?: pin else pin) },
                        Modifier.fillMaxWidth().padding(16.dp).testTag("confirm_property_pin"),
                        enabled = if (showCoordinates) coordinatePin != null else moved && zoom >= PIN_ZOOM && (mapReady || selected == pin),
                    )
                }
            }
        }
    }
}

private suspend fun geocodeProperty(context: Context, query: String): PropertyLocation? {
    if (!Geocoder.isPresent()) return null
    val geocoder = Geocoder(context)
    val address = if (Build.VERSION.SDK_INT >= 33) {
        suspendCancellableCoroutine<Address?> { continuation ->
            try {
                geocoder.getFromLocationName(query, 1, object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) {
                        if (continuation.isActive) continuation.resume(addresses.firstOrNull())
                    }
                    override fun onError(errorMessage: String?) {
                        if (continuation.isActive) continuation.resume(null)
                    }
                })
            } catch (_: IllegalArgumentException) {
                if (continuation.isActive) continuation.resume(null)
            }
        }
    } else withContext(Dispatchers.IO) {
        @Suppress("DEPRECATION")
        runCatching { geocoder.getFromLocationName(query, 1)?.firstOrNull() }.getOrNull()
    }
    return address?.takeIf { it.hasLatitude() && it.hasLongitude() }
        ?.let { PropertyLocation.fromCoordinates(it.latitude, it.longitude) }
}

@Composable
private fun PinMap(
    pin: PropertyLocation,
    zoom: Double,
    mapHeight: Dp,
    onMove: (PropertyLocation, Double) -> Unit,
    onMapReady: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val source = remember(context) { MapTileCache(context.applicationContext) }
    val tileBase = with(LocalDensity.current) { 256.dp.toPx().toDouble() }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var request by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    val images = remember { mutableStateMapOf<MapTile, ImageBitmap>() }
    val level = floor(zoom).toInt()
    val count = 1 shl level
    val scale = tileBase * 2.0.pow(zoom - level)
    val center = project(pin)
    val left = center.first * count - viewport.width / scale / 2
    val top = center.second * count - viewport.height / scale / 2
    val tiles = remember(left, top, scale, level, viewport) {
        if (viewport == IntSize.Zero) emptyList() else buildList {
            val right = left + viewport.width / scale
            val bottom = top + viewport.height / scale
            for (y in floor(top).toInt().coerceAtLeast(0)..floor(bottom).toInt().coerceAtMost(count - 1)) {
                for (x in floor(left).toInt()..floor(right).toInt()) {
                    add(VisibleTile(x, y, MapTile(level, Math.floorMod(x, count), y)))
                }
            }
        }
    }
    val keys = tiles.map { it.key }.toSet()
    val centerKey = MapTile(
        level,
        Math.floorMod(floor(center.first * count).toInt(), count),
        floor(center.second * count).toInt().coerceIn(0, count - 1),
    )
    val ready = images.containsKey(centerKey)
    LaunchedEffect(ready) { onMapReady(ready) }
    LaunchedEffect(keys, request) {
        if (keys.isEmpty()) return@LaunchedEffect
        loading = true
        delay(100)
        images.keys.retainAll(keys)
        coroutineScope {
            (keys - images.keys).forEach { key ->
                launch {
                    withContext(Dispatchers.IO) { source.load(key) }?.let { images[key] = it }
                }
            }
        }
        loading = false
    }

    // Gesture callbacks run on the map only. The form around it remains vertically scrollable.
    val current = androidx.compose.runtime.rememberUpdatedState(Triple(pin, zoom, onMove))
    fun shift(anchor: Offset, pan: Offset, scaleBy: Float, viewCenter: Offset) {
        val (point, levelNow, move) = current.value
        val nextZoom = (levelNow + log2(scaleBy.toDouble())).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val previousSize = tileBase * 2.0.pow(levelNow)
        val nextSize = tileBase * 2.0.pow(nextZoom)
        val reference = anchor - viewCenter
        val (x, y) = project(point)
        move(
            unproject(
                x + reference.x / previousSize - (reference.x + pan.x) / nextSize,
                y + reference.y / previousSize - (reference.y + pan.y) / nextSize,
            ),
            nextZoom,
        )
    }
    Box(
        Modifier.fillMaxWidth().height(mapHeight).clip(RoundedCornerShape(16.dp))
            .background(Brand.Segment).onSizeChanged { viewport = it }.testTag("property_pin_map"),
    ) {
        Canvas(
            Modifier.fillMaxSize()
                .pointerInput(tileBase) {
                    detectTransformGestures { anchor, pan, factor, _ ->
                        shift(anchor, pan, factor, Offset(size.width / 2f, size.height / 2f))
                    }
                }
                .pointerInput(tileBase) {
                    detectTapGestures(onTap = { point ->
                        val viewCenter = Offset(size.width / 2f, size.height / 2f)
                        shift(viewCenter, viewCenter - point, 1f, viewCenter)
                    })
                },
        ) {
            tiles.forEach { tile ->
                val image = images[tile.key] ?: return@forEach
                val x0 = ((tile.x - left) * scale).roundToInt()
                val y0 = ((tile.y - top) * scale).roundToInt()
                val x1 = ((tile.x + 1 - left) * scale).roundToInt()
                val y1 = ((tile.y + 1 - top) * scale).roundToInt()
                drawImage(image, dstOffset = IntOffset(x0, y0), dstSize = IntSize(x1 - x0, y1 - y0))
            }
            drawCircle(Color.White, 10.dp.toPx(), this.center)
            drawCircle(Color(0xFFBB421D), 7.dp.toPx(), this.center)
        }
        Column(Modifier.align(Alignment.TopEnd).padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(shape = RoundedCornerShape(12.dp), color = Brand.Card) {
                Column(Modifier.width(48.dp)) {
                    IconButton(onClick = { onMove(pin, (zoom + 1).coerceAtMost(MAX_ZOOM)) }) { Text("+", style = MaterialTheme.typography.titleLarge, modifier = Modifier.testTag("map_zoom_in")) }
                    IconButton(onClick = { onMove(pin, (zoom - 1).coerceAtLeast(MIN_ZOOM)) }) { Text("−", style = MaterialTheme.typography.titleLarge) }
                }
            }
        }
        if (!ready) {
            Surface(Modifier.align(Alignment.TopStart).padding(6.dp), shape = RoundedCornerShape(12.dp), color = Brand.Card) {
                if (loading) Text("Loading map…", Modifier.padding(8.dp), style = MaterialTheme.typography.labelMedium)
                else LinkButton("Map unavailable · Retry", { request++ })
            }
        }
        Surface(Modifier.align(Alignment.BottomEnd), color = Brand.Card.copy(alpha = 0.94f)) {
            TextButton(onClick = { Sharing.openLink(context, "https://www.openstreetmap.org/copyright") }) {
                Text("© OpenStreetMap contributors", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private data class VisibleTile(val x: Int, val y: Int, val key: MapTile)

private fun project(pin: PropertyLocation): Pair<Double, Double> {
    val latitude = pin.latitude.coerceIn(-MAX_MAP_LATITUDE, MAX_MAP_LATITUDE)
    val radians = latitude * PI / 180
    return (pin.longitude + 180) / 360 to ((1 - ln(tan(radians) + 1 / kotlin.math.cos(radians)) / PI) / 2).coerceIn(0.0, 1.0)
}

private fun unproject(x: Double, y: Double): PropertyLocation {
    val longitude = ((x % 1 + 1) % 1) * 360 - 180
    val latitude = atan(sinh(PI * (1 - 2 * y.coerceIn(0.0, 1.0)))) * 180 / PI
    return requireNotNull(PropertyLocation.fromCoordinates(latitude, longitude))
}
