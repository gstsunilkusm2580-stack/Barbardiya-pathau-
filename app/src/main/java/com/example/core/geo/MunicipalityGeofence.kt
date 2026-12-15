package com.example.core.geo

import com.example.data.model.CompanySettings
import com.example.data.model.FareBreakdown
import com.example.data.model.LatLngPoint
import com.example.data.model.PlaceSuggestion
import com.example.data.model.Ride
import com.example.data.model.VehicleType
import com.example.data.model.WardSector
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Official Barabardiya Municipality (बारबर्दिया नगरपालिका), Bardiya District, Nepal
 * geographical boundary polygon, Ward 1–11 sectors, fare breakdown & geofencing engine.
 */
object MunicipalityGeofence {

    val DEFAULT_CENTER = LatLngPoint(28.3185, 81.4280)
    const val MUNICIPALITY_NAME = "Barabardiya Municipality, Bardiya"
    const val MUNICIPALITY_NAME_NE = "बारबर्दिया नगरपालिका, बर्दिया"

    // Bounding box (matches firestore.rules isWithinBarabardiyaBounds)
    const val MIN_LAT = 28.220
    const val MAX_LAT = 28.440
    const val MIN_LNG = 81.330
    const val MAX_LNG = 81.530

    /**
     * Verified 20-vertex polygon tracing Barabardiya Municipality boundary (Wards 1-11).
     */
    val OFFICIAL_BOUNDARY_POLYGON: List<LatLngPoint> = listOf(
        LatLngPoint(28.4260, 81.4120),
        LatLngPoint(28.4210, 81.4450),
        LatLngPoint(28.4060, 81.4720),
        LatLngPoint(28.3840, 81.4940),
        LatLngPoint(28.3560, 81.5090),
        LatLngPoint(28.3290, 81.5150),
        LatLngPoint(28.3020, 81.5120),
        LatLngPoint(28.2790, 81.5040),
        LatLngPoint(28.2570, 81.4860),
        LatLngPoint(28.2420, 81.4610),
        LatLngPoint(28.2340, 81.4320),
        LatLngPoint(28.2360, 81.3990),
        LatLngPoint(28.2510, 81.3740),
        LatLngPoint(28.2730, 81.3560),
        LatLngPoint(28.2990, 81.3450),
        LatLngPoint(28.3260, 81.3490),
        LatLngPoint(28.3520, 81.3610),
        LatLngPoint(28.3790, 81.3750),
        LatLngPoint(28.4050, 81.3910),
        LatLngPoint(28.4260, 81.4120)
    )

    val WARD_SECTORS: List<WardSector> = listOf(
        WardSector(1, "Ward 1 • Babai / Kothiyaghat", LatLngPoint(28.3010, 81.3680), 0.65f),
        WardSector(2, "Ward 2 • Padnaha", LatLngPoint(28.2680, 81.3940), 0.55f),
        WardSector(3, "Ward 3 • Dhadhawar", LatLngPoint(28.3110, 81.4720), 0.70f),
        WardSector(4, "Ward 4 • Magaragadi", LatLngPoint(28.2950, 81.4020), 0.85f),
        WardSector(5, "Ward 5 • Ratanpur", LatLngPoint(28.3320, 81.3940), 0.60f),
        WardSector(6, "Ward 6 • Jayanagar Hub", LatLngPoint(28.3185, 81.4280), 0.95f),
        WardSector(7, "Ward 7 • Aurahi", LatLngPoint(28.2910, 81.4520), 0.58f),
        WardSector(8, "Ward 8 • Baniyabhar", LatLngPoint(28.3480, 81.4480), 0.78f),
        WardSector(9, "Ward 9 • Ramnagar", LatLngPoint(28.3620, 81.4220), 0.52f),
        WardSector(10, "Ward 10 • Simalghari", LatLngPoint(28.3740, 81.4620), 0.48f),
        WardSector(11, "Ward 11 • Baidi", LatLngPoint(28.2680, 81.4410), 0.62f)
    )

    val CURATED_PLACES: List<PlaceSuggestion> = listOf(
        PlaceSuggestion(
            id = "bp_jayanagar",
            name = "Jayanagar Chowk (Municipality Center)",
            address = "Jayanagar, Barabardiya-6, Bardiya",
            wardNumber = 6,
            lat = 28.3185,
            lng = 81.4280,
            insideMunicipality = true
        ),
        PlaceSuggestion(
            id = "bp_office",
            name = "Barabardiya Municipality Office",
            address = "Municipality Office, Jayanagar, Barabardiya-6",
            wardNumber = 6,
            lat = 28.3212,
            lng = 81.4310,
            insideMunicipality = true
        ),
        PlaceSuggestion(
            id = "bp_hospital",
            name = "Barabardiya Municipal Hospital",
            address = "Jayanagar Hospital Road, Barabardiya-6",
            wardNumber = 6,
            lat = 28.3162,
            lng = 81.4245,
            insideMunicipality = true
        ),
        PlaceSuggestion(
            id = "bp_magaragadi",
            name = "Magaragadi Bazaar",
            address = "Magaragadi, Barabardiya-4, Bardiya",
            wardNumber = 4,
            lat = 28.2950,
            lng = 81.4020,
            insideMunicipality = true
        ),
        PlaceSuggestion(
            id = "bp_padnaha",
            name = "Padnaha Chowk",
            address = "Padnaha, Barabardiya-2, Bardiya",
            wardNumber = 2,
            lat = 28.2680,
            lng = 81.3940,
            insideMunicipality = true
        ),
        PlaceSuggestion(
            id = "bp_baniyabhar",
            name = "Baniyabhar Bazaar",
            address = "Baniyabhar, Barabardiya-8, Bardiya",
            wardNumber = 8,
            lat = 28.3480,
            lng = 81.4480,
            insideMunicipality = true
        ),
        PlaceSuggestion(
            id = "bp_dhadhawar",
            name = "Dhadhawar Market",
            address = "Dhadhawar, Barabardiya-3, Bardiya",
            wardNumber = 3,
            lat = 28.3110,
            lng = 81.4720,
            insideMunicipality = true
        ),
        PlaceSuggestion(
            id = "bp_ratanpur",
            name = "Ratanpur Chok",
            address = "Ratanpur, Barabardiya-5, Bardiya",
            wardNumber = 5,
            lat = 28.3320,
            lng = 81.3940,
            insideMunicipality = true
        ),
        PlaceSuggestion(
            id = "bp_babai_bridge",
            name = "Babai Bridge East Gate",
            address = "Kothiyaghat Road, Barabardiya-1, Bardiya",
            wardNumber = 1,
            lat = 28.3010,
            lng = 81.3680,
            insideMunicipality = true
        ),
        PlaceSuggestion(
            id = "bp_ramnagar",
            name = "Ramnagar",
            address = "Ramnagar, Barabardiya-9, Bardiya",
            wardNumber = 9,
            lat = 28.3620,
            lng = 81.4220,
            insideMunicipality = true
        ),
        PlaceSuggestion(
            id = "bp_simalghari",
            name = "Simalghari",
            address = "Simalghari, Barabardiya-10, Bardiya",
            wardNumber = 10,
            lat = 28.3740,
            lng = 81.4620,
            insideMunicipality = true
        ),
        PlaceSuggestion(
            id = "bp_baidi",
            name = "Baidi / Khairichandanpur",
            address = "Baidi, Barabardiya-11, Bardiya",
            wardNumber = 11,
            lat = 28.2680,
            lng = 81.4410,
            insideMunicipality = true
        ),
        PlaceSuggestion(
            id = "bp_aurahi",
            name = "Aurahi Chowk",
            address = "Aurahi, Barabardiya-7, Bardiya",
            wardNumber = 7,
            lat = 28.2910,
            lng = 81.4520,
            insideMunicipality = true
        ),
        PlaceSuggestion(
            id = "out_gulariya",
            name = "Gulariya Bazaar (Outside Boundary)",
            address = "Gulariya Municipality, Bardiya",
            wardNumber = 0,
            lat = 28.2058,
            lng = 81.3450,
            insideMunicipality = false
        ),
        PlaceSuggestion(
            id = "out_bansgadhi",
            name = "Bansgadhi Bazaar (Outside Boundary)",
            address = "Bansgadhi Municipality, Bardiya",
            wardNumber = 0,
            lat = 28.2530,
            lng = 81.5520,
            insideMunicipality = false
        ),
        PlaceSuggestion(
            id = "out_nepalgunj",
            name = "Nepalgunj (Outside Boundary)",
            address = "Nepalgunj Sub-Metropolitan City, Banke",
            wardNumber = 0,
            lat = 28.0500,
            lng = 81.6167,
            insideMunicipality = false
        ),
        PlaceSuggestion(
            id = "out_kathmandu",
            name = "Kathmandu (Outside Boundary)",
            address = "Kathmandu Metropolitan City",
            wardNumber = 0,
            lat = 27.7172,
            lng = 85.3240,
            insideMunicipality = false
        )
    )

    fun isInsideBarabardiya(lat: Double, lng: Double): Boolean {
        if (lat < MIN_LAT || lat > MAX_LAT || lng < MIN_LNG || lng > MAX_LNG) {
            return false
        }
        val poly = OFFICIAL_BOUNDARY_POLYGON
        var inside = false
        var j = poly.size - 1
        for (i in poly.indices) {
            val xi = poly[i].lat
            val yi = poly[i].lng
            val xj = poly[j].lat
            val yj = poly[j].lng
            val intersect = ((yi > lng) != (yj > lng)) &&
                (lat < (xj - xi) * (lng - yi) / ((yj - yi).takeIf { it != 0.0 } ?: 1e-12) + xi)
            if (intersect) inside = !inside
            j = i
        }
        return inside
    }

    fun haversineDistanceKm(
        lat1: Double,
        lng1: Double,
        lat2: Double,
        lng2: Double
    ): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return (earthRadiusKm * c).coerceAtLeast(0.2)
    }

    fun estimateRoadDistanceKm(p1: LatLngPoint, p2: LatLngPoint): Double {
        val raw = haversineDistanceKm(p1.lat, p1.lng, p2.lat, p2.lng) * 1.22
        return ((raw * 10.0).roundToInt() / 10.0).coerceAtLeast(0.4)
    }

    fun estimateMultiPointRoadDistanceKm(points: List<LatLngPoint>): Double {
        if (points.size < 2) return 0.4
        var total = 0.0
        for (i in 0 until points.lastIndex) {
            total += haversineDistanceKm(
                points[i].lat, points[i].lng,
                points[i + 1].lat, points[i + 1].lng
            ) * 1.22
        }
        return ((total * 10.0).roundToInt() / 10.0).coerceAtLeast(0.4)
    }

    fun estimateTravelMinutes(distanceKm: Double, vehicleType: VehicleType): Int {
        val avgSpeedKmH = if (vehicleType == VehicleType.BIKE) 30.0 else 22.0
        return ((distanceKm / avgSpeedKmH) * 60.0).roundToInt().coerceAtLeast(3)
    }

    fun calculateSuggestedFareNpr(
        distanceKm: Double,
        vehicleType: VehicleType,
        settings: CompanySettings
    ): Double {
        val raw = when (vehicleType) {
            VehicleType.BIKE -> settings.bikeBaseFareNpr + (distanceKm * settings.bikePerKmNpr)
            VehicleType.AUTO -> settings.autoBaseFareNpr + (distanceKm * settings.autoPerKmNpr)
        }
        val minAllowed = settings.minFareNpr.coerceAtLeast(25.0)
        val maxAllowed = settings.maxFareNpr.coerceAtLeast(minAllowed)
        return (((raw / 5.0).roundToInt()) * 5).toDouble().coerceIn(minAllowed, maxAllowed)
    }

    fun calculateFareBreakdown(
        distanceKm: Double,
        vehicleType: VehicleType,
        stopCount: Int,
        returnTrip: Boolean,
        promoDiscountNpr: Double,
        settings: CompanySettings
    ): FareBreakdown {
        val base = if (vehicleType == VehicleType.BIKE) settings.bikeBaseFareNpr else settings.autoBaseFareNpr
        val perKm = if (vehicleType == VehicleType.BIKE) settings.bikePerKmNpr else settings.autoPerKmNpr
        val distFare = ((distanceKm * perKm) / 5.0).roundToInt() * 5.0
        val stopFee = (stopCount.coerceAtLeast(0) * 15.0)
        val multiplier = if (returnTrip) 1.85 else 1.0
        val gross = (base + distFare + stopFee) * multiplier
        val minAllowed = settings.minFareNpr.coerceAtLeast(25.0)
        val maxAllowed = settings.maxFareNpr.coerceAtLeast(minAllowed)
        val discounted = (gross - promoDiscountNpr.coerceAtLeast(0.0)).coerceIn(minAllowed, maxAllowed)
        val roundedTotal = (((discounted / 5.0).roundToInt()) * 5).toDouble().coerceIn(minAllowed, maxAllowed)
        return FareBreakdown(
            baseFareNpr = base,
            distanceFareNpr = distFare,
            multiStopFeeNpr = stopFee,
            returnTripMultiplier = multiplier,
            promoDiscountNpr = promoDiscountNpr.coerceAtLeast(0.0),
            suggestedTotalNpr = roundedTotal,
            minAllowedNpr = minAllowed,
            maxAllowedNpr = maxAllowed
        )
    }

    fun computeWardDemand(rides: List<Ride>): List<WardSector> {
        if (rides.isEmpty()) return WARD_SECTORS
        val counts = mutableMapOf<Int, Int>()
        rides.forEach { ride ->
            val nearest = WARD_SECTORS.minByOrNull {
                haversineDistanceKm(ride.pickupLat, ride.pickupLng, it.center.lat, it.center.lng)
            }
            if (nearest != null) {
                counts[nearest.wardNumber] = (counts[nearest.wardNumber] ?: 0) + 1
            }
        }
        val maxCount = (counts.values.maxOrNull() ?: 1).coerceAtLeast(1)
        return WARD_SECTORS.map { sector ->
            val c = counts[sector.wardNumber] ?: 0
            val score = (0.25f + 0.75f * (c.toFloat() / maxCount.toFloat())).coerceIn(0.25f, 1.0f)
            sector.copy(demandScore = score)
        }
    }

    /**
     * Checks whether a GPS jump between consecutive readings is physically implausible (> 140 km/h)
     * inside municipal roads, helping flag suspected mock GPS spoofing.
     */
    fun isPlausibleGpsJump(
        prev: LatLngPoint?,
        next: LatLngPoint,
        elapsedSeconds: Double
    ): Boolean {
        if (prev == null || elapsedSeconds <= 0.5) return true
        val km = haversineDistanceKm(prev.lat, prev.lng, next.lat, next.lng)
        if (km < 0.25) return true
        val speedKmH = (km / elapsedSeconds) * 3600.0
        return speedKmH <= 140.0
    }

    fun nearestWard(lat: Double, lng: Double): WardSector =
        WARD_SECTORS.minBy { haversineDistanceKm(lat, lng, it.center.lat, it.center.lng) }

    fun nearestPlaceLabel(lat: Double, lng: Double): String {
        if (!isInsideBarabardiya(lat, lng)) {
            return "Outside Barabardiya Municipality (${formatCoord(lat)}, ${formatCoord(lng)})"
        }
        val nearest = CURATED_PLACES
            .filter { it.insideMunicipality }
            .minByOrNull { haversineDistanceKm(lat, lng, it.lat, it.lng) }
        return if (nearest != null) {
            val distKm = haversineDistanceKm(lat, lng, nearest.lat, nearest.lng)
            if (distKm < 0.8) {
                nearest.address
            } else {
                "Near ${nearest.name}, Ward ${nearest.wardNumber}, Barabardiya"
            }
        } else {
            "Barabardiya Municipality (${formatCoord(lat)}, ${formatCoord(lng)})"
        }
    }

    private fun formatCoord(v: Double): String = ((v * 10000.0).roundToInt() / 10000.0).toString()
}
