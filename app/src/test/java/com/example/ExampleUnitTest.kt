package com.example

import com.example.core.geo.MunicipalityGeofence
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppStrings
import com.example.data.location.LocationRoutingService
import com.example.data.model.ApprovalStatus
import com.example.data.model.CompanySettings
import com.example.data.model.LatLngPoint
import com.example.data.model.PaymentMethod
import com.example.data.model.RideStatus
import com.example.data.model.VehicleType
import com.example.data.export.ReportExporter
import com.example.data.model.CompanyExpense
import com.example.data.model.Ride
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `geofence accepts all curated places inside Barabardiya Municipality`() {
        val insidePlaces = MunicipalityGeofence.CURATED_PLACES.filter { it.insideMunicipality }
        assertTrue(insidePlaces.size >= 10)
        insidePlaces.forEach { place ->
            assertTrue(
                "Expected ${place.name} to be inside Barabardiya Municipality",
                MunicipalityGeofence.isInsideBarabardiya(place.lat, place.lng)
            )
        }
    }

    @Test
    fun `geofence rejects locations outside Barabardiya Municipality`() {
        val outsidePlaces = MunicipalityGeofence.CURATED_PLACES.filter { !it.insideMunicipality }
        assertTrue(outsidePlaces.size >= 4)
        outsidePlaces.forEach { place ->
            assertFalse(
                "Expected ${place.name} to be rejected outside Barabardiya Municipality",
                MunicipalityGeofence.isInsideBarabardiya(place.lat, place.lng)
            )
        }
        // Explicit checks for Kathmandu, Nepalgunj, Gulariya, Bansgadhi
        assertFalse(MunicipalityGeofence.isInsideBarabardiya(27.7172, 85.3240))
        assertFalse(MunicipalityGeofence.isInsideBarabardiya(28.0500, 81.6167))
        assertFalse(MunicipalityGeofence.isInsideBarabardiya(28.2058, 81.3450))
        assertFalse(MunicipalityGeofence.isInsideBarabardiya(28.2530, 81.5520))
    }

    @Test
    fun `distance and fare calculation work accurately for Bike and Auto`() {
        val jayanagar = LatLngPoint(28.3185, 81.4280)
        val magaragadi = LatLngPoint(28.2950, 81.4020)
        val distKm = MunicipalityGeofence.estimateRoadDistanceKm(jayanagar, magaragadi)
        assertTrue("Distance between Jayanagar and Magaragadi should exceed 2 km", distKm > 2.0)

        val settings = CompanySettings()
        val bikeFare = MunicipalityGeofence.calculateSuggestedFareNpr(distKm, VehicleType.BIKE, settings)
        val autoFare = MunicipalityGeofence.calculateSuggestedFareNpr(distKm, VehicleType.AUTO, settings)

        assertTrue("Auto fare should exceed Bike fare for same trip", autoFare > bikeFare)
        assertTrue("Minimum fare should be at least 30 NPR", bikeFare >= 30.0)
        assertTrue("Bike travel ETA should be positive", MunicipalityGeofence.estimateTravelMinutes(distKm, VehicleType.BIKE) >= 3)
        assertTrue("Auto travel ETA should be >= Bike ETA", MunicipalityGeofence.estimateTravelMinutes(distKm, VehicleType.AUTO) >= MunicipalityGeofence.estimateTravelMinutes(distKm, VehicleType.BIKE))
    }

    @Test
    fun `multi-stop distance, fare breakdown, ward demand, and gps spoof check work accurately`() {
        val p1 = LatLngPoint(28.3185, 81.4280)
        val p2 = LatLngPoint(28.3480, 81.4480)
        val p3 = LatLngPoint(28.2950, 81.4020)
        val multiDist = MunicipalityGeofence.estimateMultiPointRoadDistanceKm(listOf(p1, p2, p3))
        val directDist = MunicipalityGeofence.estimateRoadDistanceKm(p1, p3)
        assertTrue("Multi-stop route distance must exceed direct route", multiDist > directDist)

        val settings = CompanySettings()
        val oneWay = MunicipalityGeofence.calculateFareBreakdown(multiDist, VehicleType.BIKE, 1, false, 0.0, settings)
        val returnTrip = MunicipalityGeofence.calculateFareBreakdown(multiDist, VehicleType.BIKE, 1, true, 20.0, settings)
        assertEquals(15.0, oneWay.multiStopFeeNpr, 0.01)
        assertEquals(1.85, returnTrip.returnTripMultiplier, 0.01)
        assertTrue("Return trip fare should be higher than one-way fare", returnTrip.suggestedTotalNpr > oneWay.suggestedTotalNpr)

        val sampleRides = listOf(
            Ride(id = "r1", rideCode = "BP-101", pickupLat = 28.3185, pickupLng = 81.4280, status = "COMPLETED", finalFareNpr = 120.0, commissionNpr = 12.0),
            Ride(id = "r2", rideCode = "BP-102", pickupLat = 28.3186, pickupLng = 81.4281, status = "COMPLETED", finalFareNpr = 180.0, commissionNpr = 18.0)
        )
        val wardDemand = MunicipalityGeofence.computeWardDemand(sampleRides)
        val ward6 = wardDemand.first { it.wardNumber == 6 }
        assertTrue("Ward 6 should reflect peak demand score", ward6.demandScore >= 0.99f)

        assertTrue(MunicipalityGeofence.isPlausibleGpsJump(p1, LatLngPoint(28.3190, 81.4285), 5.0))
        assertFalse(MunicipalityGeofence.isPlausibleGpsJump(p1, LatLngPoint(27.7172, 85.3240), 2.0))
    }

    @Test
    fun `report exporters format receipt, csv, and excel spreadsheetml cleanly`() {
        val ride = Ride(
            id = "r1",
            rideCode = "BP-901",
            customerName = "Sita Tharu",
            customerPhone = "9800000001",
            bookedForName = "Ramesh Tharu",
            driverName = "Bikash Chaudhary",
            vehicleType = "AUTO",
            vehicleNumber = "Lu 1 Ha 1234",
            pickupAddress = "Jayanagar, Barabardiya-6",
            stopsSummary = "Baniyabhar Bazaar",
            dropoffAddress = "Magaragadi, Barabardiya-4",
            distanceKm = 4.2,
            estimatedMinutes = 12,
            returnTrip = true,
            promoCode = "FEST25",
            discountNpr = 25.0,
            finalFareNpr = 220.0,
            commissionNpr = 22.0,
            driverNetNpr = 198.0,
            paymentMethod = "ESEWA",
            paymentStatus = "PAID",
            status = "COMPLETED"
        )
        val receipt = ReportExporter.buildRideReceiptText(ride)
        assertTrue(receipt.contains("BP-901"))
        assertTrue(receipt.contains("Ramesh Tharu"))
        assertTrue(receipt.contains("Baniyabhar Bazaar"))
        assertTrue(receipt.contains("NPR 220"))

        val expenses = listOf(CompanyExpense(id = "e1", title = "Office Rent", category = "OFFICE", amountNpr = 100.0, recordedBy = "admin"))
        val csv = ReportExporter.buildFinancialCsv(listOf(ride), expenses)
        assertTrue(csv.contains("RideCode,Service,Status"))
        assertTrue(csv.contains("\"BP-901\""))
        assertTrue(csv.contains("Office Rent"))

        val excel = ReportExporter.buildFinancialExcelXml(listOf(ride), expenses)
        assertTrue(excel.contains("<Workbook"))
        assertTrue(excel.contains("Rides"))
        assertTrue(excel.contains("BP-901"))
    }

    @Test
    fun `searchLocations finds Barabardiya places and flags outside matches`() = runBlocking {
        val jayanagarResults = LocationRoutingService.searchLocations("Jayanagar")
        assertTrue(jayanagarResults.any { it.insideMunicipality && it.name.contains("Jayanagar") })

        val kathmanduResults = LocationRoutingService.searchLocations("Kathmandu")
        assertTrue(kathmanduResults.any { !it.insideMunicipality && it.name.contains("Kathmandu") })
    }

    @Test
    fun `enum parsers and bilingual strings resolve safely`() {
        assertEquals(VehicleType.AUTO, VehicleType.fromRaw("auto"))
        assertEquals(VehicleType.BIKE, VehicleType.fromRaw("unknown"))
        assertEquals(PaymentMethod.WALLET, PaymentMethod.fromRaw("WALLET"))
        assertEquals(PaymentMethod.ESEWA, PaymentMethod.fromRaw("ESEWA"))
        assertEquals(RideStatus.EXPIRED, RideStatus.fromRaw("expired"))
        assertEquals(RideStatus.COUNTER_OFFERED, RideStatus.fromRaw("counter_offered"))
        assertEquals(ApprovalStatus.SUSPENDED, ApprovalStatus.fromRaw("suspended"))
        assertEquals("BARBARDIYA PATHAO", AppStrings.forLanguage(AppLanguage.EN).brandName)
        assertEquals("बाराबर्दिया पठाओ", AppStrings.forLanguage(AppLanguage.NE).brandNepali)
    }
}
