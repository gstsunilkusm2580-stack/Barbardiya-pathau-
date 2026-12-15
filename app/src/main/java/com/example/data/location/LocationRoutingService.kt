package com.example.data.location

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.example.core.geo.MunicipalityGeofence
import com.example.data.model.LatLngPoint
import com.example.data.model.PlaceSuggestion
import com.example.data.model.RouteResult
import com.example.data.model.VehicleType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object LocationRoutingService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private val tileCache = object : LruCache<String, Bitmap>(64) {}
    private val failedTiles = mutableSetOf<String>()

    suspend fun searchLocations(query: String): List<PlaceSuggestion> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        val localMatches = if (trimmed.isBlank()) {
            MunicipalityGeofence.CURATED_PLACES.filter { it.insideMunicipality }
        } else {
            MunicipalityGeofence.CURATED_PLACES.filter {
                it.name.contains(trimmed, ignoreCase = true) ||
                    it.address.contains(trimmed, ignoreCase = true) ||
                    "ward ${it.wardNumber}".contains(trimmed, ignoreCase = true)
            }
        }

        if (trimmed.length < 3) {
            return@withContext localMatches
        }

        val remoteResults = try {
            val encoded = URLEncoder.encode("$trimmed, Bardiya, Nepal", "UTF-8")
            val url = "https://nominatim.openstreetmap.org/search?q=$encoded&format=json&limit=6&countrycodes=np"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "BarbardiyaPathaoAndroid/1.0 (contact@barbardiyapathao.np)")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) emptyList()
                else {
                    val body = resp.body?.string().orEmpty()
                    val arr = JSONArray(body)
                    buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            val lat = obj.optString("lat").toDoubleOrNull() ?: continue
                            val lng = obj.optString("lon").toDoubleOrNull() ?: continue
                            val displayName = obj.optString("display_name")
                            val shortTitle = displayName.substringBefore(",").ifBlank { trimmed }
                            val inside = MunicipalityGeofence.isInsideBarabardiya(lat, lng)
                            add(
                                PlaceSuggestion(
                                    id = "osm_${obj.optString("place_id")}",
                                    name = if (inside) shortTitle else "$shortTitle (Outside Boundary)",
                                    address = displayName.take(120),
                                    wardNumber = 0,
                                    lat = lat,
                                    lng = lng,
                                    insideMunicipality = inside
                                )
                            )
                        }
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }

        (localMatches + remoteResults)
            .distinctBy { "${(it.lat * 1000).toInt()}_${(it.lng * 1000).toInt()}_${it.name}" }
            .sortedByDescending { it.insideMunicipality }
    }

    suspend fun fetchRoute(
        pickup: LatLngPoint,
        dropoff: LatLngPoint,
        vehicleType: VehicleType
    ): RouteResult = fetchRouteForWaypoints(listOf(pickup, dropoff), vehicleType)

    suspend fun fetchRouteForWaypoints(
        waypoints: List<LatLngPoint>,
        vehicleType: VehicleType
    ): RouteResult = withContext(Dispatchers.IO) {
        if (waypoints.size < 2) {
            return@withContext RouteResult(waypoints, 0.4, 3)
        }
        val coordQuery = waypoints.joinToString(";") { "${it.lng},${it.lat}" }
        val osrmResult = try {
            val url = "https://router.project-osrm.org/route/v1/driving/" +
                "$coordQuery?overview=full&geometries=geojson"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "BarbardiyaPathaoAndroid/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) null
                else {
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val routes = json.optJSONArray("routes")
                    if (routes != null && routes.length() > 0) {
                        val route0 = routes.getJSONObject(0)
                        val distKm = ((route0.optDouble("distance", 0.0) / 1000.0) * 10.0)
                            .toInt() / 10.0
                        val coords = route0.getJSONObject("geometry").getJSONArray("coordinates")
                        val pts = buildList {
                            for (i in 0 until coords.length()) {
                                val pair = coords.getJSONArray(i)
                                add(LatLngPoint(pair.getDouble(1), pair.getDouble(0)))
                            }
                        }
                        if (pts.size >= 2 && distKm > 0.0) {
                            RouteResult(
                                points = pts,
                                distanceKm = distKm.coerceAtLeast(0.3),
                                estimatedMinutes = MunicipalityGeofence.estimateTravelMinutes(distKm, vehicleType)
                            )
                        } else null
                    } else null
                }
            }
        } catch (_: Exception) {
            null
        }

        if (osrmResult != null) return@withContext osrmResult

        // Fallback multi-point curved road approximation inside Barabardiya
        val fallbackPoints = buildList {
            for (i in 0 until waypoints.lastIndex) {
                val a = waypoints[i]
                val b = waypoints[i + 1]
                add(a)
                add(LatLngPoint((a.lat + b.lat) / 2.0 + 0.0014, (a.lng + b.lng) / 2.0 - 0.0010))
            }
            add(waypoints.last())
        }
        val dist = MunicipalityGeofence.estimateMultiPointRoadDistanceKm(waypoints)
        RouteResult(
            points = fallbackPoints,
            distanceKm = dist,
            estimatedMinutes = MunicipalityGeofence.estimateTravelMinutes(dist, vehicleType)
        )
    }

    suspend fun fetchOsmTile(z: Int, x: Int, y: Int): Bitmap? = withContext(Dispatchers.IO) {
        val key = "$z/$x/$y"
        tileCache.get(key)?.let { return@withContext it }
        if (failedTiles.contains(key)) return@withContext null

        return@withContext try {
            val url = "https://tile.openstreetmap.org/$z/$x/$y.png"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "BarbardiyaPathaoAndroid/1.0 (contact@barbardiyapathao.np)")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    failedTiles.add(key)
                    null
                } else {
                    val bytes = resp.body?.bytes() ?: return@withContext null
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    if (bmp != null) tileCache.put(key, bmp)
                    bmp
                }
            }
        } catch (_: Exception) {
            failedTiles.add(key)
            null
        }
    }
}
