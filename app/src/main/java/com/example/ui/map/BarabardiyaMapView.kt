package com.example.ui.map

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.geo.MunicipalityGeofence
import com.example.data.location.LocationRoutingService
import com.example.data.model.DriverPresence
import com.example.data.model.LatLngPoint
import com.example.data.model.VehicleType
import com.example.data.model.WardSector
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sinh
import kotlin.math.tan

@Composable
fun BarabardiyaMapView(
    modifier: Modifier = Modifier,
    initialCenter: LatLngPoint = MunicipalityGeofence.DEFAULT_CENTER,
    pickupPoint: LatLngPoint? = null,
    dropoffPoint: LatLngPoint? = null,
    stopPoints: List<LatLngPoint> = emptyList(),
    customerLivePoint: LatLngPoint? = null,
    activeDriverPoint: LatLngPoint? = null,
    activeDriverLabel: String? = null,
    nearbyDrivers: List<DriverPresence> = emptyList(),
    routePoints: List<LatLngPoint> = emptyList(),
    wardDemandHeatmap: List<WardSector> = emptyList(),
    showWardSectors: Boolean = false,
    nearbyRadiusKm: Double? = null,
    gpsAccuracyMeters: Float? = null,
    interactivePinMode: Boolean = false,
    showBoundaryBanner: Boolean = true,
    onMapTapped: ((LatLngPoint) -> Unit)? = null,
    onCenterChanged: ((LatLngPoint) -> Unit)? = null,
    onMyLocationClicked: (() -> Unit)? = null
) {
    var centerLat by remember { mutableDoubleStateOf(initialCenter.lat) }
    var centerLng by remember { mutableDoubleStateOf(initialCenter.lng) }
    var zoom by remember { mutableIntStateOf(13) }

    LaunchedEffect(initialCenter.lat, initialCenter.lng) {
        centerLat = initialCenter.lat
        centerLng = initialCenter.lng
    }

    val tileBitmaps = remember { mutableStateMapOf<String, Bitmap>() }
    val scope = rememberCoroutineScope()

    val centerInside = MunicipalityGeofence.isInsideBarabardiya(centerLat, centerLng)

    Box(
        modifier = modifier
            .clipToBounds()
            .background(Color(0xFFE7F1EB))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("barabardiya_map_canvas")
                .pointerInput(zoom, centerLat, centerLng) {
                    detectTapGestures { offset ->
                        val tapped = screenToLatLng(
                            offset = offset,
                            canvasWidth = size.width.toFloat(),
                            canvasHeight = size.height.toFloat(),
                            centerLat = centerLat,
                            centerLng = centerLng,
                            zoom = zoom
                        )
                        onMapTapped?.invoke(tapped)
                    }
                }
                .pointerInput(zoom) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val worldSize = 256.0 * (1 shl zoom)
                        val centerWorldX = lngToWorldX(centerLng, worldSize)
                        val centerWorldY = latToWorldY(centerLat, worldSize)
                        val newWorldX = centerWorldX - dragAmount.x
                        val newWorldY = centerWorldY - dragAmount.y
                        centerLng = worldXToLng(newWorldX, worldSize).coerceIn(81.05, 81.85)
                        centerLat = worldYToLat(newWorldY, worldSize).coerceIn(27.95, 28.65)
                        onCenterChanged?.invoke(LatLngPoint(centerLat, centerLng))
                    }
                }
        ) {
            val width = size.width
            val height = size.height
            val tileSize = 256.0
            val worldSize = tileSize * (1 shl zoom)
            val centerWorldX = lngToWorldX(centerLng, worldSize)
            val centerWorldY = latToWorldY(centerLat, worldSize)
            val topLeftWorldX = centerWorldX - width / 2.0
            val topLeftWorldY = centerWorldY - height / 2.0

            val maxTile = (1 shl zoom) - 1
            val startTileX = floor(topLeftWorldX / tileSize).toInt().coerceIn(0, maxTile)
            val endTileX = floor((topLeftWorldX + width) / tileSize).toInt().coerceIn(0, maxTile)
            val startTileY = floor(topLeftWorldY / tileSize).toInt().coerceIn(0, maxTile)
            val endTileY = floor((topLeftWorldY + height) / tileSize).toInt().coerceIn(0, maxTile)

            // 1. OSM tiles + vector grid fallback
            drawVectorGridFallback(width, height)

            for (tx in startTileX..endTileX) {
                for (ty in startTileY..endTileY) {
                    val key = "$zoom/$tx/$ty"
                    val bmp = tileBitmaps[key]
                    if (bmp != null) {
                        val dx = (tx * tileSize - topLeftWorldX).roundToInt()
                        val dy = (ty * tileSize - topLeftWorldY).roundToInt()
                        drawImage(
                            image = bmp.asImageBitmap(),
                            dstOffset = IntOffset(dx, dy),
                            dstSize = IntSize(tileSize.roundToInt() + 1, tileSize.roundToInt() + 1)
                        )
                    } else {
                        scope.launch {
                            if (!tileBitmaps.containsKey(key)) {
                                val loaded = LocationRoutingService.fetchOsmTile(zoom, tx, ty)
                                if (loaded != null) {
                                    tileBitmaps[key] = loaded
                                }
                            }
                        }
                    }
                }
            }

            fun toScreen(pt: LatLngPoint): Offset = latLngToScreen(
                pt = pt,
                width = width,
                height = height,
                centerLat = centerLat,
                centerLng = centerLng,
                zoom = zoom
            )

            // 2. Official Barabardiya Municipality Boundary Polygon
            val boundaryOffsets = MunicipalityGeofence.OFFICIAL_BOUNDARY_POLYGON.map { toScreen(it) }
            if (boundaryOffsets.size >= 3) {
                val polyPath = Path().apply {
                    moveTo(boundaryOffsets.first().x, boundaryOffsets.first().y)
                    boundaryOffsets.drop(1).forEach { lineTo(it.x, it.y) }
                    close()
                }
                drawPath(path = polyPath, color = Color(0x140E3B2E))
                drawPath(
                    path = polyPath,
                    color = Color(0xFF0E3B2E),
                    style = Stroke(
                        width = 5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 10f), 0f),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            // 2b. Optional Demand Heatmap across Wards 1-11
            if (wardDemandHeatmap.isNotEmpty()) {
                val metersPerPixel = (156543.03392 * cos(Math.toRadians(centerLat))) / (1 shl zoom)
                wardDemandHeatmap.forEach { ward ->
                    val wPos = toScreen(ward.center)
                    val radiusPx = ((900.0 + ward.demandScore * 700.0) / metersPerPixel).toFloat().coerceIn(28f, 140f)
                    val heatColor = when {
                        ward.demandScore >= 0.78f -> Color(0x55DC2626)
                        ward.demandScore >= 0.58f -> Color(0x55F59E0B)
                        else -> Color(0x440F766E)
                    }
                    drawCircle(color = heatColor, radius = radiusPx, center = wPos)
                    drawCircle(
                        color = heatColor.copy(alpha = 0.85f),
                        radius = radiusPx,
                        center = wPos,
                        style = Stroke(width = 2f)
                    )
                }
            }

            // 2c. Optional Nearby Radius Filter Ring around Pickup / Customer GPS
            if (nearbyRadiusKm != null && nearbyRadiusKm > 0.0) {
                val origin = pickupPoint ?: customerLivePoint ?: MunicipalityGeofence.DEFAULT_CENTER
                val oPos = toScreen(origin)
                val metersPerPixel = (156543.03392 * cos(Math.toRadians(centerLat))) / (1 shl zoom)
                val radiusPx = ((nearbyRadiusKm * 1000.0) / metersPerPixel).toFloat().coerceIn(24f, width * 0.9f)
                drawCircle(color = Color(0x140F766E), radius = radiusPx, center = oPos)
                drawCircle(
                    color = Color(0x990F766E),
                    radius = radiusPx,
                    center = oPos,
                    style = Stroke(
                        width = 3f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                    )
                )
            }

            // 3. Curated place labels / optional Ward 1-11 tags
            val labelPaint = Paint().apply {
                color = android.graphics.Color.parseColor("#0E3B2E")
                textSize = 24f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val bgLabelPaint = Paint().apply {
                color = android.graphics.Color.argb(215, 255, 255, 255)
                isAntiAlias = true
            }

            if (showWardSectors) {
                val wardPaint = Paint().apply {
                    color = android.graphics.Color.parseColor("#0F766E")
                    textSize = 22f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    isAntiAlias = true
                }
                MunicipalityGeofence.WARD_SECTORS.forEach { ward ->
                    val pos = toScreen(ward.center)
                    if (pos.x in -30f..(width + 30f) && pos.y in -30f..(height + 30f)) {
                        drawCircle(color = Color(0xFF0E3B2E), radius = 6f, center = pos)
                        val label = "W${ward.wardNumber}"
                        val tw = wardPaint.measureText(label)
                        drawContext.canvas.nativeCanvas.drawRoundRect(
                            pos.x + 8f, pos.y - 20f, pos.x + 20f + tw, pos.y + 6f, 8f, 8f, bgLabelPaint
                        )
                        drawContext.canvas.nativeCanvas.drawText(label, pos.x + 14f, pos.y, wardPaint)
                    }
                }
            }

            MunicipalityGeofence.CURATED_PLACES
                .filter { it.insideMunicipality }
                .take(7)
                .forEach { place ->
                    val pos = toScreen(LatLngPoint(place.lat, place.lng))
                    if (pos.x in -40f..(width + 40f) && pos.y in -40f..(height + 40f)) {
                        drawCircle(color = Color(0xFF0F766E), radius = 6f, center = pos)
                        val shortName = place.name.substringBefore(" (")
                        val textWidth = labelPaint.measureText(shortName)
                        drawContext.canvas.nativeCanvas.drawRoundRect(
                            pos.x + 10f,
                            pos.y - 22f,
                            pos.x + 22f + textWidth,
                            pos.y + 8f,
                            8f,
                            8f,
                            bgLabelPaint
                        )
                        drawContext.canvas.nativeCanvas.drawText(
                            shortName,
                            pos.x + 16f,
                            pos.y,
                            labelPaint
                        )
                    }
                }

            // 4. Route Polyline
            if (routePoints.size >= 2) {
                val routePath = Path().apply {
                    val first = toScreen(routePoints.first())
                    moveTo(first.x, first.y)
                    routePoints.drop(1).forEach { pt ->
                        val p = toScreen(pt)
                        lineTo(p.x, p.y)
                    }
                }
                drawPath(
                    path = routePath,
                    color = Color(0xFF0E3B2E),
                    style = Stroke(width = 12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = routePath,
                    color = Color(0xFFF59E0B),
                    style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // 5. Nearby Approved Drivers inside Barabardiya (distinct Bike & Auto badges)
            nearbyDrivers.forEach { driver ->
                val dPos = toScreen(LatLngPoint(driver.lat, driver.lng))
                val isAuto = driver.vehicleType.equals(VehicleType.AUTO.label, ignoreCase = true)
                val badgeColor = if (isAuto) Color(0xFFD97706) else Color(0xFF0F766E)
                val ringColor = if (driver.onBreak) Color(0xFF94A3B8) else badgeColor
                drawCircle(color = Color(0x280F766E), radius = 27f, center = dPos)
                drawCircle(color = Color.White, radius = 22f, center = dPos)
                drawCircle(color = ringColor, radius = 17f, center = dPos)
                val tagPaint = Paint().apply {
                    color = android.graphics.Color.WHITE
                    textSize = 16f
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    isAntiAlias = true
                }
                drawContext.canvas.nativeCanvas.drawText(
                    if (isAuto) "AUTO" else "BIKE",
                    dPos.x,
                    dPos.y + 5f,
                    tagPaint.apply { textSize = 10f }
                )
            }

            // 6. Customer Live Location dot
            customerLivePoint?.let { cPt ->
                val cPos = toScreen(cPt)
                drawCircle(color = Color(0x331D4ED8), radius = 28f, center = cPos)
                drawCircle(color = Color.White, radius = 14f, center = cPos)
                drawCircle(color = Color(0xFF1D4ED8), radius = 10f, center = cPos)
            }

            // 7. Active Assigned Driver live marker
            activeDriverPoint?.let { dPt ->
                val dPos = toScreen(dPt)
                drawCircle(color = Color(0x44F59E0B), radius = 36f, center = dPos)
                drawCircle(color = Color(0xFF0E3B2E), radius = 21f, center = dPos)
                drawCircle(color = Color(0xFFF59E0B), radius = 13f, center = dPos)
                if (!activeDriverLabel.isNullOrBlank()) {
                    drawContext.canvas.nativeCanvas.drawText(
                        activeDriverLabel,
                        dPos.x + 24f,
                        dPos.y + 6f,
                        labelPaint
                    )
                }
            }

            // 8. Intermediate Multi-Stop Pins (Amber numbered badges)
            stopPoints.forEachIndexed { idx, sPt ->
                val sPos = toScreen(sPt)
                drawCircle(color = Color.White, radius = 17f, center = sPos)
                drawCircle(color = Color(0xFFD97706), radius = 13f, center = sPos)
                val stopPaint = Paint().apply {
                    color = android.graphics.Color.WHITE
                    textSize = 15f
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    isAntiAlias = true
                }
                drawContext.canvas.nativeCanvas.drawText("${idx + 1}", sPos.x, sPos.y + 5f, stopPaint)
            }

            // 9. Pickup Pin (Emerald)
            pickupPoint?.let { pPt ->
                val pPos = toScreen(pPt)
                drawCircle(color = Color.White, radius = 20f, center = pPos)
                drawCircle(color = Color(0xFF15803D), radius = 14f, center = pPos)
                drawCircle(color = Color.White, radius = 5f, center = pPos)
            }

            // 10. Drop-off Pin (Crimson)
            dropoffPoint?.let { dPt ->
                val dPos = toScreen(dPt)
                drawCircle(color = Color.White, radius = 20f, center = dPos)
                drawCircle(color = Color(0xFFC62828), radius = 14f, center = dPos)
                drawCircle(color = Color.White, radius = 5f, center = dPos)
            }
        }

        // Interactive crosshair pin
        if (interactivePinMode) {
            Box(
                modifier = Modifier.align(Alignment.Center),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = "Pin Location",
                    tint = if (centerInside) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(44.dp)
                )
            }
        }

        // Top Municipality Geofence + GPS accuracy Pills
        if (showBoundaryBanner) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (centerInside) Color(0xEE0E3B2E) else Color(0xEEC62828),
                    shadowElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (centerInside) Icons.Filled.Shield else Icons.Filled.Warning,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (centerInside) "Barabardiya Municipality" else "Outside Permitted Boundary",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (gpsAccuracyMeters != null) {
                    val lowGps = gpsAccuracyMeters > 45f
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (lowGps) Color(0xEED97706) else Color(0xDD0F766E),
                        shadowElevation = 2.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SignalCellularAlt,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (lowGps) "Low GPS (±${gpsAccuracyMeters.toInt()}m)" else "GPS ±${gpsAccuracyMeters.toInt()}m",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // Zoom & Recenter Controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledIconButton(
                onClick = { if (zoom < 17) zoom += 1 },
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("map_zoom_in")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Zoom in")
            }
            FilledIconButton(
                onClick = { if (zoom > 11) zoom -= 1 },
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("map_zoom_out")
            ) {
                Icon(Icons.Filled.Remove, contentDescription = "Zoom out")
            }
            FilledIconButton(
                onClick = {
                    if (onMyLocationClicked != null) {
                        onMyLocationClicked()
                    } else {
                        centerLat = MunicipalityGeofence.DEFAULT_CENTER.lat
                        centerLng = MunicipalityGeofence.DEFAULT_CENTER.lng
                        zoom = 13
                    }
                },
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("map_recenter")
            ) {
                Icon(Icons.Filled.MyLocation, contentDescription = "Recenter to Barabardiya")
            }
        }
    }
}

private fun DrawScope.drawVectorGridFallback(width: Float, height: Float) {
    drawRect(color = Color(0xFFE7F1EB))
    val step = 64f
    var x = 0f
    while (x < width) {
        drawLine(Color(0xFFD6E6DC), Offset(x, 0f), Offset(x, height), strokeWidth = 1f)
        x += step
    }
    var y = 0f
    while (y < height) {
        drawLine(Color(0xFFD6E6DC), Offset(0f, y), Offset(width, y), strokeWidth = 1f)
        y += step
    }
}

private fun lngToWorldX(lng: Double, worldSize: Double): Double =
    ((lng + 180.0) / 360.0) * worldSize

private fun latToWorldY(lat: Double, worldSize: Double): Double {
    val latRad = Math.toRadians(lat)
    val mercN = ln(tan(PI / 4.0 + latRad / 2.0))
    return (worldSize / 2.0) - (worldSize * mercN / (2.0 * PI))
}

private fun worldXToLng(worldX: Double, worldSize: Double): Double =
    (worldX / worldSize) * 360.0 - 180.0

private fun worldYToLat(worldY: Double, worldSize: Double): Double {
    val n = PI - (2.0 * PI * worldY) / worldSize
    return Math.toDegrees(atan(sinh(n)))
}

private fun latLngToScreen(
    pt: LatLngPoint,
    width: Float,
    height: Float,
    centerLat: Double,
    centerLng: Double,
    zoom: Int
): Offset {
    val worldSize = 256.0 * (1 shl zoom)
    val cx = lngToWorldX(centerLng, worldSize)
    val cy = latToWorldY(centerLat, worldSize)
    val px = lngToWorldX(pt.lng, worldSize)
    val py = latToWorldY(pt.lat, worldSize)
    return Offset(
        x = (width / 2.0 + (px - cx)).toFloat(),
        y = (height / 2.0 + (py - cy)).toFloat()
    )
}

private fun screenToLatLng(
    offset: Offset,
    canvasWidth: Float,
    canvasHeight: Float,
    centerLat: Double,
    centerLng: Double,
    zoom: Int
): LatLngPoint {
    val worldSize = 256.0 * (1 shl zoom)
    val cx = lngToWorldX(centerLng, worldSize)
    val cy = latToWorldY(centerLat, worldSize)
    val wx = cx + (offset.x - canvasWidth / 2.0)
    val wy = cy + (offset.y - canvasHeight / 2.0)
    return LatLngPoint(
        lat = worldYToLat(wy, worldSize),
        lng = worldXToLng(wx, worldSize)
    )
}
