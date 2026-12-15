package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserPortal {
    CUSTOMER,
    DRIVER,
    ADMIN
}

enum class VehicleType(val label: String) {
    BIKE("BIKE"),
    AUTO("AUTO");

    companion object {
        fun fromRaw(raw: String?): VehicleType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BIKE
    }
}

enum class PaymentMethod(val displayName: String) {
    CASH("Cash"),
    ESEWA("eSewa"),
    KHALTI("Khalti"),
    WALLET("Wallet");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CASH
    }
}

enum class RideStatus {
    REQUESTED,
    COUNTER_OFFERED,
    ACCEPTED,
    ARRIVING,
    IN_PROGRESS,
    COMPLETED,
    CANCELLED,
    EXPIRED;

    companion object {
        fun fromRaw(raw: String?): RideStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: REQUESTED
    }
}

enum class ApprovalStatus {
    PENDING,
    APPROVED,
    REJECTED,
    SUSPENDED;

    companion object {
        fun fromRaw(raw: String?): ApprovalStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class LatLngPoint(
    val lat: Double,
    val lng: Double
)

data class PlaceSuggestion(
    val id: String,
    val name: String,
    val address: String,
    val wardNumber: Int,
    val lat: Double,
    val lng: Double,
    val insideMunicipality: Boolean
)

data class RouteResult(
    val points: List<LatLngPoint>,
    val distanceKm: Double,
    val estimatedMinutes: Int
)

data class FareBreakdown(
    val baseFareNpr: Double,
    val distanceFareNpr: Double,
    val multiStopFeeNpr: Double,
    val returnTripMultiplier: Double,
    val promoDiscountNpr: Double,
    val suggestedTotalNpr: Double,
    val minAllowedNpr: Double,
    val maxAllowedNpr: Double
)

data class WardSector(
    val wardNumber: Int,
    val name: String,
    val center: LatLngPoint,
    val demandScore: Float = 0.4f
)

data class GpsHealthState(
    val accuracyMeters: Float = 12f,
    val lowGpsSignal: Boolean = false,
    val internetConnected: Boolean = true,
    val spoofSuspected: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class AdminUser(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = "SUPER_ADMIN",
    val permissions: List<String> = listOf("ALL"),
    val active: Boolean = true,
    @ServerTimestamp val lastLoginAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val phoneVerified: Boolean = false,
    val wardNumber: Long = 6L,
    val address: String = "Jayanagar, Barabardiya-6",
    val language: String = "en",
    val rating: Double = 5.0,
    val totalRides: Long = 0L,
    val accountStatus: String = "ACTIVE",
    val pinConfigured: Boolean = false,
    val referralCode: String = "",
    val referredBy: String = "",
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val highContrastMode: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DriverProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val phoneVerified: Boolean = false,
    val vehicleType: String = "BIKE",
    val vehicleModel: String = "",
    val vehicleNumber: String = "",
    val licenseNumber: String = "",
    val citizenshipNumber: String = "",
    val licenseExpiry: String = "2028-12-31",
    val maintenanceDueKm: Long = 2500L,
    val wardNumber: Long = 6L,
    val preferredZone: String = "All Barabardiya Wards",
    val address: String = "Barabardiya, Bardiya",
    val approvalStatus: String = "PENDING",
    val online: Boolean = false,
    val onBreak: Boolean = false,
    val onlineMinutesToday: Long = 0L,
    val currentLat: Double = 28.3185,
    val currentLng: Double = 81.4280,
    val insideMunicipality: Boolean = true,
    val rating: Double = 5.0,
    val totalRides: Long = 0L,
    val totalEarningsNpr: Double = 0.0,
    val commissionDueNpr: Double = 0.0,
    val referralCode: String = "",
    val incentiveBonusNpr: Double = 0.0,
    val rejectionReason: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DriverPresence(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val vehicleType: String = "BIKE",
    val vehicleModel: String = "",
    val vehicleNumber: String = "",
    val rating: Double = 5.0,
    val totalRides: Long = 0L,
    val approved: Boolean = false,
    val online: Boolean = false,
    val onBreak: Boolean = false,
    val insideMunicipality: Boolean = true,
    val lat: Double = 28.3185,
    val lng: Double = 81.4280,
    val preferredZone: String = "All Barabardiya Wards",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Ride(
    @DocumentId val id: String = "",
    val rideCode: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val bookedForName: String? = null,
    val bookedForPhone: String? = null,
    val driverId: String? = null,
    val driverName: String? = null,
    val driverPhone: String? = null,
    val vehicleType: String = "BIKE",
    val vehicleNumber: String? = null,
    val pickupAddress: String = "",
    val pickupLat: Double = 28.3185,
    val pickupLng: Double = 81.4280,
    val dropoffAddress: String = "",
    val dropoffLat: Double = 28.2950,
    val dropoffLng: Double = 81.4020,
    val stopsSummary: String? = null,
    val stopCount: Long = 0L,
    val returnTrip: Boolean = false,
    val scheduledLabel: String? = null,
    val promoCode: String? = null,
    val discountNpr: Double = 0.0,
    val distanceKm: Double = 1.0,
    val estimatedMinutes: Long = 5L,
    val suggestedFareNpr: Double = 60.0,
    val offeredFareNpr: Double = 60.0,
    val counterFareNpr: Double? = null,
    val finalFareNpr: Double = 60.0,
    val fareLocked: Boolean = false,
    val commissionNpr: Double = 6.0,
    val driverNetNpr: Double = 54.0,
    val paymentMethod: String = "CASH",
    val paymentStatus: String = "PENDING",
    val paymentReference: String? = null,
    val status: String = "REQUESTED",
    val expiresAtEpochMs: Long = 0L,
    val negotiationLog: String? = null,
    val shareCustomerLiveLocation: Boolean = true,
    val customerLat: Double? = null,
    val customerLng: Double? = null,
    val driverLat: Double? = null,
    val driverLng: Double? = null,
    val cancellationReason: String? = null,
    val cancelledBy: String? = null,
    val customerRating: Long? = null,
    val customerReview: String? = null,
    val driverRating: Long? = null,
    val driverReview: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FareOffer(
    @DocumentId val id: String = "",
    val rideId: String = "",
    val driverId: String = "",
    val driverName: String = "",
    val driverPhone: String = "",
    val vehicleType: String = "BIKE",
    val vehicleModel: String = "",
    val vehicleNumber: String = "",
    val driverRating: Double = 5.0,
    val distanceToPickupKm: Double = 0.5,
    val etaMinutes: Long = 4L,
    val proposedFareNpr: Double = 100.0,
    val status: String = "PENDING",
    val expiresAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val rideId: String = "",
    val senderId: String = "",
    val senderRole: String = "CUSTOMER",
    val senderName: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Wallet(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "CUSTOMER",
    val balanceNpr: Double = 0.0,
    val refundBalanceNpr: Double = 0.0,
    val promoCreditsNpr: Double = 0.0,
    val totalEarnedNpr: Double = 0.0,
    val totalCommissionNpr: Double = 0.0,
    val cashCollectedNpr: Double = 0.0,
    val digitalEarningsNpr: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WalletTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "CUSTOMER",
    val txType: String = "RIDE_PAYMENT",
    val amountNpr: Double = 0.0,
    val paymentMethod: String = "CASH",
    val referenceCode: String = "",
    val status: String = "COMPLETED",
    val rideId: String? = null,
    val description: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PayoutOrRefundRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val requestType: String = "DRIVER_WITHDRAWAL",
    val amountNpr: Double = 0.0,
    val provider: String = "ESEWA",
    val accountDetails: String = "",
    val rideId: String? = null,
    val status: String = "PENDING",
    val adminNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedPlace(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val category: String = "FAVORITE",
    val address: String = "",
    val lat: Double = 28.3185,
    val lng: Double = 81.4280,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PassengerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val relation: String = "Family",
    val trustedEmergency: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ScheduledRide(
    @DocumentId val id: String = "",
    val userId: String = "",
    val vehicleType: String = "BIKE",
    val pickupAddress: String = "",
    val pickupLat: Double = 28.3185,
    val pickupLng: Double = 81.4280,
    val dropoffAddress: String = "",
    val dropoffLat: Double = 28.2950,
    val dropoffLng: Double = 81.4020,
    val scheduledDateTime: String = "",
    val recurringRule: String = "ONCE",
    val status: String = "SCHEDULED",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LostAndFound(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val rideId: String? = null,
    val itemTitle: String = "",
    val description: String = "",
    val contactPhone: String = "",
    val status: String = "OPEN",
    val adminNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PromotionCampaign(
    @DocumentId val id: String = "",
    val code: String = "",
    val title: String = "",
    val discountNpr: Double = 25.0,
    val firstRideOnly: Boolean = false,
    val expiryDate: String = "2026-12-31",
    val budgetNpr: Double = 10000.0,
    val usedCount: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminAuditLog(
    @DocumentId val id: String = "",
    val adminId: String = "",
    val adminEmail: String = "",
    val action: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CompanyExpense(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = "OPERATIONS",
    val amountNpr: Double = 0.0,
    val recordedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "CUSTOMER",
    val title: String = "",
    val body: String = "",
    val type: String = "SYSTEM",
    val rideId: String? = null,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Complaint(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userRole: String = "CUSTOMER",
    val userName: String = "",
    val rideId: String? = null,
    val subject: String = "",
    val description: String = "",
    val status: String = "OPEN",
    val adminNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CompanySettings(
    @DocumentId val id: String = "config",
    val companyName: String = "BARBARDIYA PATHAO",
    val bikeBaseFareNpr: Double = 35.0,
    val bikePerKmNpr: Double = 18.0,
    val autoBaseFareNpr: Double = 50.0,
    val autoPerKmNpr: Double = 28.0,
    val minFareNpr: Double = 30.0,
    val maxFareNpr: Double = 3500.0,
    val commissionPercent: Double = 10.0,
    val cashEnabled: Boolean = true,
    val esewaEnabled: Boolean = true,
    val khaltiEnabled: Boolean = true,
    val serviceActive: Boolean = true,
    val maintenanceMode: Boolean = false,
    val operatingHours: String = "05:00 AM - 10:00 PM",
    val cancellationPolicy: String = "Free cancellation within 3 mins; repeated abuses may restrict account.",
    val minAppVersion: String = "1.0.0",
    val boundaryName: String = "Barabardiya Municipality, Bardiya",
    val minLat: Double = 28.220,
    val maxLat: Double = 28.440,
    val minLng: Double = 81.330,
    val maxLng: Double = 81.530,
    val updatedBy: String = "system",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
