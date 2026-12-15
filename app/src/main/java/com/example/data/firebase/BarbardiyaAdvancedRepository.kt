package com.example.data.firebase

import com.example.core.geo.MunicipalityGeofence
import com.example.data.model.AdminAuditLog
import com.example.data.model.AdminUser
import com.example.data.model.ApprovalStatus
import com.example.data.model.ChatMessage
import com.example.data.model.CompanyExpense
import com.example.data.model.DriverProfile
import com.example.data.model.FareOffer
import com.example.data.model.LostAndFound
import com.example.data.model.PassengerProfile
import com.example.data.model.PaymentMethod
import com.example.data.model.PayoutOrRefundRequest
import com.example.data.model.PromotionCampaign
import com.example.data.model.Ride
import com.example.data.model.RideStatus
import com.example.data.model.SavedPlace
import com.example.data.model.ScheduledRide
import com.example.data.model.Wallet
import com.example.data.model.WalletTransaction
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

// --- MULTI-DRIVER FARE OFFERS & ATOMIC RIDE CLAIMING ---

fun BarbardiyaRepository.observeRideOffers(rideId: String): Flow<List<FareOffer>> = flow {
    val uid = requireUserId()
    val path = "rides/$rideId/offers"
    emitAll(
        db.collection("rides").document(rideId).collection("offers")
            .snapshots()
            .map { snap ->
                snap.toObjects(FareOffer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.proposedFareNpr }
            }
            .logAndRethrow(OperationType.LIST, path, uid)
    )
}

suspend fun BarbardiyaRepository.driverSubmitOrReviseOffer(
    ride: Ride,
    driver: DriverProfile,
    proposedFareNpr: Double
): Result<Unit> {
    val path = "rides/${ride.id}/offers/${driver.userId}"
    return try {
        val uid = requireUserId()
        require(driver.approvalStatus == ApprovalStatus.APPROVED.name) {
            "Only company-approved drivers can submit fare offers."
        }
        val safeFare = proposedFareNpr.coerceIn(10.0, 50000.0)
        val distToPickup = MunicipalityGeofence.haversineDistanceKm(
            driver.currentLat, driver.currentLng, ride.pickupLat, ride.pickupLng
        )
        val etaMin = ((distToPickup / 25.0) * 60.0).toLong().coerceAtLeast(2L)
        val offerRef = db.document(path)
        val existing = offerRef.get().await()
        val expiresAt = System.currentTimeMillis() + 5 * 60 * 1000L

        if (!existing.exists()) {
            offerRef.set(
                mapOf(
                    "rideId" to ride.id,
                    "driverId" to uid,
                    "driverName" to driver.fullName.take(80).ifBlank { "Driver" },
                    "driverPhone" to driver.phone.take(20),
                    "vehicleType" to driver.vehicleType,
                    "vehicleModel" to driver.vehicleModel.take(60),
                    "vehicleNumber" to driver.vehicleNumber.take(30),
                    "driverRating" to driver.rating.coerceIn(1.0, 5.0),
                    "distanceToPickupKm" to ((distToPickup * 10.0).toInt() / 10.0),
                    "etaMinutes" to etaMin,
                    "proposedFareNpr" to safeFare,
                    "status" to "PENDING",
                    "expiresAtEpochMs" to expiresAt,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            offerRef.update(
                mapOf(
                    "proposedFareNpr" to safeFare,
                    "distanceToPickupKm" to ((distToPickup * 10.0).toInt() / 10.0),
                    "etaMinutes" to etaMin,
                    "status" to "PENDING",
                    "expiresAtEpochMs" to expiresAt,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        // Notify customer
        sendNotification(
            targetUserId = ride.customerId,
            role = "CUSTOMER",
            title = "New Driver Fare Offer",
            body = "${driver.fullName} offered NPR ${safeFare.toInt()} (${etaMin}m away) for ${ride.rideCode}.",
            type = "FARE_OFFER",
            rideId = ride.id
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, path)
        Result.failure(e)
    }
}

suspend fun BarbardiyaRepository.customerReviseRideOffer(
    ride: Ride,
    newFareNpr: Double
): Result<Unit> {
    val path = "rides/${ride.id}"
    return try {
        requireUserId()
        require(!ride.fareLocked) { "Final fare is locked and cannot be changed." }
        val safeFare = newFareNpr.coerceIn(10.0, 50000.0)
        val commission = ((safeFare * 0.10) * 100.0).toLong() / 100.0
        val driverNet = (safeFare - commission).coerceAtLeast(0.0)
        val prevLog = ride.negotiationLog.orEmpty()
        val updatedLog = "$prevLog | Customer revised offer to NPR ${safeFare.toInt()}".take(450)
        db.document(path).update(
            mapOf(
                "offeredFareNpr" to safeFare,
                "finalFareNpr" to safeFare,
                "commissionNpr" to commission,
                "driverNetNpr" to driverNet,
                "negotiationLog" to updatedLog,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, path)
        Result.failure(e)
    }
}

/**
 * Atomically claims a ride for the driver inside a Firestore transaction so two drivers
 * can never accept/claim the same ride simultaneously.
 */
suspend fun BarbardiyaRepository.driverClaimRideAtomic(
    rideId: String,
    driver: DriverProfile,
    commissionPercent: Double,
    customerId: String
): Result<Unit> {
    val path = "rides/$rideId"
    return try {
        val uid = requireUserId()
        require(driver.approvalStatus == ApprovalStatus.APPROVED.name) {
            "Only approved drivers can accept rides."
        }
        val rideRef = db.document(path)
        var acceptedCode = ""
        db.runTransaction { tx ->
            val snap = tx.get(rideRef)
            val status = snap.getString("status") ?: ""
            val existingDriver = snap.getString("driverId")
            if (status !in listOf(RideStatus.REQUESTED.name, RideStatus.COUNTER_OFFERED.name)) {
                throw IllegalStateException("Ride is no longer open ($status).")
            }
            if (!existingDriver.isNullOrBlank() && existingDriver != uid) {
                throw IllegalStateException("Another driver already claimed this ride.")
            }
            val agreedFare = snap.getDouble("offeredFareNpr") ?: 60.0
            val commission = ((agreedFare * (commissionPercent / 100.0)) * 100.0).toLong() / 100.0
            val driverNet = (agreedFare - commission).coerceAtLeast(0.0)
            acceptedCode = snap.getString("rideCode") ?: rideId
            val oldLog = snap.getString("negotiationLog").orEmpty()
            tx.update(
                rideRef,
                mapOf(
                    "driverId" to uid,
                    "driverName" to driver.fullName.take(80),
                    "driverPhone" to driver.phone.take(20),
                    "vehicleNumber" to driver.vehicleNumber.take(30),
                    "finalFareNpr" to agreedFare,
                    "fareLocked" to true,
                    "commissionNpr" to commission,
                    "driverNetNpr" to driverNet,
                    "negotiationLog" to "$oldLog | Accepted by ${driver.fullName} at NPR ${agreedFare.toInt()} (Locked)",
                    "status" to RideStatus.ACCEPTED.name,
                    "driverLat" to driver.currentLat,
                    "driverLng" to driver.currentLng,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            null
        }.await()

        sendNotification(
            targetUserId = customerId,
            role = "CUSTOMER",
            title = "Ride Confirmed ($acceptedCode)",
            body = "${driver.fullName} (${driver.vehicleNumber}) accepted and locked your fare.",
            type = "RIDE_ACCEPTED",
            rideId = rideId
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, path)
        Result.failure(e)
    }
}

/**
 * Customer picks one competing driver FareOffer from subcollection, locks fare, and rejects others.
 */
suspend fun BarbardiyaRepository.customerAcceptDriverOffer(
    ride: Ride,
    offer: FareOffer,
    allOffers: List<FareOffer>,
    commissionPercent: Double
): Result<Unit> {
    val path = "rides/${ride.id}"
    return try {
        requireUserId()
        val rideRef = db.document(path)
        val commission = ((offer.proposedFareNpr * (commissionPercent / 100.0)) * 100.0).toLong() / 100.0
        val driverNet = (offer.proposedFareNpr - commission).coerceAtLeast(0.0)
        db.runTransaction { tx ->
            val snap = tx.get(rideRef)
            val status = snap.getString("status") ?: ""
            if (status !in listOf(RideStatus.REQUESTED.name, RideStatus.COUNTER_OFFERED.name)) {
                throw IllegalStateException("Ride already assigned ($status).")
            }
            val oldLog = snap.getString("negotiationLog").orEmpty()
            tx.update(
                rideRef,
                mapOf(
                    "driverId" to offer.driverId,
                    "driverName" to offer.driverName.take(80),
                    "driverPhone" to offer.driverPhone.take(20),
                    "vehicleNumber" to offer.vehicleNumber.take(30),
                    "counterFareNpr" to offer.proposedFareNpr,
                    "finalFareNpr" to offer.proposedFareNpr,
                    "fareLocked" to true,
                    "commissionNpr" to commission,
                    "driverNetNpr" to driverNet,
                    "negotiationLog" to "$oldLog | Agreed with ${offer.driverName} at NPR ${offer.proposedFareNpr.toInt()} (Locked)",
                    "status" to RideStatus.ACCEPTED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            null
        }.await()

        // Mark offer statuses
        allOffers.forEach { o ->
            val next = if (o.id == offer.id) "ACCEPTED" else "REJECTED"
            runCatching {
                db.collection("rides").document(ride.id).collection("offers").document(o.id)
                    .update(mapOf("status" to next, "updatedAt" to FieldValue.serverTimestamp()))
                    .await()
            }
        }

        sendNotification(
            targetUserId = offer.driverId,
            role = "DRIVER",
            title = "Offer Accepted!",
            body = "Customer confirmed your offer of NPR ${offer.proposedFareNpr.toInt()} for ${ride.rideCode}.",
            type = "RIDE_ACCEPTED",
            rideId = ride.id
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, path)
        Result.failure(e)
    }
}

suspend fun BarbardiyaRepository.markRideExpired(rideId: String): Result<Unit> {
    val path = "rides/$rideId"
    return try {
        requireUserId()
        db.document(path).update(
            mapOf(
                "status" to RideStatus.EXPIRED.name,
                "cancellationReason" to "No driver accepted before request timeout",
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}

// --- IN-RIDE CHAT ---

fun BarbardiyaRepository.observeChatMessages(rideId: String): Flow<List<ChatMessage>> = flow {
    val uid = requireUserId()
    val path = "rides/$rideId/messages"
    emitAll(
        db.collection("rides").document(rideId).collection("messages")
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.seconds ?: 0L }
            }
            .logAndRethrow(OperationType.LIST, path, uid)
    )
}

suspend fun BarbardiyaRepository.sendChatMessage(
    rideId: String,
    senderRole: String,
    senderName: String,
    text: String
): Result<Unit> {
    var path = "rides/$rideId/messages"
    return try {
        val uid = requireUserId()
        val trimmed = text.trim().take(500)
        require(trimmed.isNotEmpty()) { "Message cannot be empty." }
        val docRef = db.collection("rides").document(rideId).collection("messages").document()
        path = docRef.path
        docRef.set(
            mapOf(
                "rideId" to rideId,
                "senderId" to uid,
                "senderRole" to senderRole,
                "senderName" to senderName.take(80).ifBlank { senderRole },
                "text" to trimmed,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, path)
        Result.failure(e)
    }
}

// --- WALLETS, TRANSACTIONS & PAYOUT/REFUND REQUESTS ---

fun BarbardiyaRepository.observeMyWallet(userId: String): Flow<Wallet?> = flow {
    val uid = requireUserId()
    val path = "wallets/$userId"
    emitAll(
        db.collection("wallets").document(userId)
            .snapshots()
            .map { snap ->
                if (snap.exists()) snap.toObject(Wallet::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                else null
            }
            .logAndRethrow(OperationType.GET, path, uid)
    )
}

suspend fun BarbardiyaRepository.ensureWalletDoc(role: String): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    val path = "wallets/$uid"
    return try {
        val ref = db.document(path)
        if (!ref.get().await().exists()) {
            ref.set(
                mapOf(
                    "userId" to uid,
                    "role" to role,
                    "balanceNpr" to 0.0,
                    "refundBalanceNpr" to 0.0,
                    "promoCreditsNpr" to 0.0,
                    "totalEarnedNpr" to 0.0,
                    "totalCommissionNpr" to 0.0,
                    "cashCollectedNpr" to 0.0,
                    "digitalEarningsNpr" to 0.0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}

fun BarbardiyaRepository.observeMyWalletTransactions(userId: String): Flow<List<WalletTransaction>> = flow {
    val uid = requireUserId()
    val path = "wallet_transactions"
    emitAll(
        db.collection(path)
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(WalletTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logAndRethrow(OperationType.LIST, path, uid)
    )
}

fun BarbardiyaRepository.observeMyPayoutOrRefundRequests(userId: String): Flow<List<PayoutOrRefundRequest>> = flow {
    val uid = requireUserId()
    val path = "payout_requests"
    emitAll(
        db.collection(path)
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(PayoutOrRefundRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logAndRethrow(OperationType.LIST, path, uid)
    )
}

suspend fun BarbardiyaRepository.submitPayoutOrRefundRequest(
    userName: String,
    requestType: String,
    amountNpr: Double,
    provider: String,
    accountDetails: String,
    rideId: String? = null
): Result<Unit> {
    var path = "payout_requests"
    return try {
        val uid = requireUserId()
        val safeAmt = amountNpr.coerceIn(10.0, 50000.0)
        val docRef = db.collection("payout_requests").document()
        path = docRef.path
        val payload = mutableMapOf<String, Any?>(
            "userId" to uid,
            "userName" to userName.take(80).ifBlank { "User" },
            "requestType" to requestType,
            "amountNpr" to safeAmt,
            "provider" to provider,
            "accountDetails" to accountDetails.trim().take(120),
            "rideId" to rideId,
            "status" to "PENDING",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        @Suppress("UNCHECKED_CAST")
        docRef.set(payload as Map<String, Any>).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, path)
        Result.failure(e)
    }
}

suspend fun BarbardiyaRepository.submitRideDigitalPaymentVerification(
    ride: Ride,
    method: PaymentMethod,
    referenceCode: String
): Result<Unit> {
    val path = "rides/${ride.id}"
    return try {
        val uid = requireUserId()
        val status = if (method == PaymentMethod.CASH) "PAID" else "PENDING_VERIFICATION"
        db.document(path).update(
            mapOf(
                "paymentMethod" to method.name,
                "paymentStatus" to status,
                "paymentReference" to referenceCode.trim().take(80).ifBlank { "REF-${ride.rideCode}" },
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        val txRef = db.collection("wallet_transactions").document()
        txRef.set(
            mapOf(
                "userId" to uid,
                "role" to "CUSTOMER",
                "txType" to "RIDE_PAYMENT",
                "amountNpr" to ride.finalFareNpr,
                "paymentMethod" to method.name,
                "referenceCode" to referenceCode.trim().take(80).ifBlank { ride.rideCode },
                "status" to status,
                "rideId" to ride.id,
                "description" to "Ride ${ride.rideCode} payment via ${method.displayName}",
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, path)
        Result.failure(e)
    }
}

suspend fun BarbardiyaRepository.payRideWithWalletAtomic(ride: Ride): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    val walletRef = db.collection("wallets").document(uid)
    val rideRef = db.collection("rides").document(ride.id)
    return try {
        db.runTransaction { tx ->
            val wSnap = tx.get(walletRef)
            val bal = wSnap.getDouble("balanceNpr") ?: 0.0
            val refBal = wSnap.getDouble("refundBalanceNpr") ?: 0.0
            val promo = wSnap.getDouble("promoCreditsNpr") ?: 0.0
            val totalAvailable = bal + refBal + promo
            val fare = ride.finalFareNpr
            if (totalAvailable < fare) {
                throw IllegalStateException("Insufficient wallet balance (NPR ${totalAvailable.toInt()} < NPR ${fare.toInt()}).")
            }
            var remaining = fare
            val usePromo = minOf(promo, remaining)
            remaining -= usePromo
            val useRefund = minOf(refBal, remaining)
            remaining -= useRefund
            val useBal = minOf(bal, remaining)

            tx.update(
                walletRef,
                mapOf(
                    "balanceNpr" to (bal - useBal).coerceAtLeast(0.0),
                    "refundBalanceNpr" to (refBal - useRefund).coerceAtLeast(0.0),
                    "promoCreditsNpr" to (promo - usePromo).coerceAtLeast(0.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            tx.update(
                rideRef,
                mapOf(
                    "paymentMethod" to PaymentMethod.WALLET.name,
                    "paymentStatus" to "PAID",
                    "paymentReference" to "WALLET-${ride.rideCode}",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            null
        }.await()

        db.collection("wallet_transactions").document().set(
            mapOf(
                "userId" to uid,
                "role" to "CUSTOMER",
                "txType" to "WALLET_DEDUCTION",
                "amountNpr" to ride.finalFareNpr,
                "paymentMethod" to PaymentMethod.WALLET.name,
                "referenceCode" to "WALLET-${ride.rideCode}",
                "status" to "COMPLETED",
                "rideId" to ride.id,
                "description" to "Paid ride ${ride.rideCode} from wallet",
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, rideRef.path)
        Result.failure(e)
    }
}

// --- SAVED PLACES, PASSENGER PROFILES, SCHEDULED RIDES, LOST & FOUND, PROMOTIONS ---

fun BarbardiyaRepository.observeSavedPlaces(userId: String): Flow<List<SavedPlace>> = flow {
    val uid = requireUserId()
    val path = "saved_places"
    emitAll(
        db.collection(path).whereEqualTo("userId", userId)
            .snapshots()
            .map { it.toObjects(SavedPlace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.LIST, path, uid)
    )
}

suspend fun BarbardiyaRepository.saveFavoritePlace(
    label: String,
    category: String,
    address: String,
    lat: Double,
    lng: Double
): Result<Unit> {
    var path = "saved_places"
    return try {
        val uid = requireUserId()
        require(MunicipalityGeofence.isInsideBarabardiya(lat, lng)) {
            "Saved location must be inside Barabardiya Municipality."
        }
        val doc = db.collection("saved_places").document()
        path = doc.path
        doc.set(
            mapOf(
                "userId" to uid,
                "label" to label.trim().take(50).ifBlank { "Saved Place" },
                "category" to category,
                "address" to address.trim().take(160),
                "lat" to lat,
                "lng" to lng,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, path)
        Result.failure(e)
    }
}

suspend fun BarbardiyaRepository.deleteSavedPlace(placeId: String): Result<Unit> = try {
    requireUserId()
    db.collection("saved_places").document(placeId).delete().await()
    Result.success(Unit)
} catch (e: Exception) {
    Result.failure(e)
}

fun BarbardiyaRepository.observePassengerProfiles(userId: String): Flow<List<PassengerProfile>> = flow {
    val uid = requireUserId()
    val path = "passenger_profiles"
    emitAll(
        db.collection(path).whereEqualTo("userId", userId)
            .snapshots()
            .map { it.toObjects(PassengerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.LIST, path, uid)
    )
}

suspend fun BarbardiyaRepository.addPassengerProfile(
    name: String,
    phone: String,
    relation: String,
    trustedEmergency: Boolean
): Result<Unit> {
    var path = "passenger_profiles"
    return try {
        val uid = requireUserId()
        val doc = db.collection("passenger_profiles").document()
        path = doc.path
        doc.set(
            mapOf(
                "userId" to uid,
                "name" to name.trim().take(80),
                "phone" to phone.trim().take(20),
                "relation" to relation.trim().take(30),
                "trustedEmergency" to trustedEmergency,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, path)
        Result.failure(e)
    }
}

suspend fun BarbardiyaRepository.deletePassengerProfile(profileId: String): Result<Unit> = try {
    requireUserId()
    db.collection("passenger_profiles").document(profileId).delete().await()
    Result.success(Unit)
} catch (e: Exception) {
    Result.failure(e)
}

fun BarbardiyaRepository.observeScheduledRides(userId: String): Flow<List<ScheduledRide>> = flow {
    val uid = requireUserId()
    val path = "scheduled_rides"
    emitAll(
        db.collection(path).whereEqualTo("userId", userId)
            .snapshots()
            .map { it.toObjects(ScheduledRide::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.LIST, path, uid)
    )
}

suspend fun BarbardiyaRepository.createScheduledRide(
    vehicleType: String,
    pickupAddress: String,
    pickupLat: Double,
    pickupLng: Double,
    dropoffAddress: String,
    dropoffLat: Double,
    dropoffLng: Double,
    scheduledDateTime: String,
    recurringRule: String
): Result<Unit> {
    var path = "scheduled_rides"
    return try {
        val uid = requireUserId()
        require(MunicipalityGeofence.isInsideBarabardiya(pickupLat, pickupLng)) {
            "Pickup must be inside Barabardiya Municipality."
        }
        require(MunicipalityGeofence.isInsideBarabardiya(dropoffLat, dropoffLng)) {
            "Dropoff must be inside Barabardiya Municipality."
        }
        val doc = db.collection("scheduled_rides").document()
        path = doc.path
        doc.set(
            mapOf(
                "userId" to uid,
                "vehicleType" to vehicleType,
                "pickupAddress" to pickupAddress.take(180),
                "pickupLat" to pickupLat,
                "pickupLng" to pickupLng,
                "dropoffAddress" to dropoffAddress.take(180),
                "dropoffLat" to dropoffLat,
                "dropoffLng" to dropoffLng,
                "scheduledDateTime" to scheduledDateTime.trim().take(50),
                "recurringRule" to recurringRule,
                "status" to "SCHEDULED",
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, path)
        Result.failure(e)
    }
}

suspend fun BarbardiyaRepository.cancelScheduledRide(schedId: String): Result<Unit> = try {
    requireUserId()
    db.collection("scheduled_rides").document(schedId).delete().await()
    Result.success(Unit)
} catch (e: Exception) {
    Result.failure(e)
}

fun BarbardiyaRepository.observeMyLostAndFound(userId: String): Flow<List<LostAndFound>> = flow {
    val uid = requireUserId()
    val path = "lost_found"
    emitAll(
        db.collection(path).whereEqualTo("userId", userId)
            .snapshots()
            .map { it.toObjects(LostAndFound::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.LIST, path, uid)
    )
}

suspend fun BarbardiyaRepository.submitLostAndFound(
    userName: String,
    rideId: String?,
    itemTitle: String,
    description: String,
    contactPhone: String
): Result<Unit> {
    var path = "lost_found"
    return try {
        val uid = requireUserId()
        val doc = db.collection("lost_found").document()
        path = doc.path
        val payload = mutableMapOf<String, Any?>(
            "userId" to uid,
            "userName" to userName.take(80).ifBlank { "Customer" },
            "rideId" to rideId,
            "itemTitle" to itemTitle.trim().take(100),
            "description" to description.trim().take(400),
            "contactPhone" to contactPhone.trim().take(20),
            "status" to "OPEN",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        @Suppress("UNCHECKED_CAST")
        doc.set(payload as Map<String, Any>).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, path)
        Result.failure(e)
    }
}

fun BarbardiyaRepository.observePromotions(): Flow<List<PromotionCampaign>> = flow {
    val uid = requireUserId()
    val path = "promotions"
    emitAll(
        db.collection(path)
            .snapshots()
            .map { it.toObjects(PromotionCampaign::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.LIST, path, uid)
    )
}

suspend fun BarbardiyaRepository.incrementPromoUsage(promoId: String): Result<Unit> = try {
    requireUserId()
    val ref = db.collection("promotions").document(promoId)
    db.runTransaction { tx ->
        val snap = tx.get(ref)
        val current = snap.getLong("usedCount") ?: 0L
        tx.update(ref, mapOf("usedCount" to (current + 1L), "updatedAt" to FieldValue.serverTimestamp()))
        null
    }.await()
    Result.success(Unit)
} catch (e: Exception) {
    Result.failure(e)
}

suspend fun BarbardiyaRepository.requestCustomerAccountDeletion(): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    val path = "customers/$uid"
    return try {
        db.document(path).update(
            mapOf(
                "accountStatus" to "DELETION_REQUESTED",
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, path)
        Result.failure(e)
    }
}

suspend fun BarbardiyaRepository.updateDriverBreakAndZone(
    onBreak: Boolean,
    preferredZone: String,
    licenseExpiry: String,
    maintenanceDueKm: Long,
    onlineMinutesDelta: Long = 0L
): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    return try {
        val driverRef = db.collection("drivers").document(uid)
        val snap = driverRef.get().await()
        val prevMinutes = snap.getLong("onlineMinutesToday") ?: 0L
        driverRef.update(
            mapOf(
                "onBreak" to onBreak,
                "preferredZone" to preferredZone.take(60),
                "licenseExpiry" to licenseExpiry.take(30),
                "maintenanceDueKm" to maintenanceDueKm.coerceAtLeast(0L),
                "onlineMinutesToday" to (prevMinutes + onlineMinutesDelta).coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        val presRef = db.collection("driver_presence").document(uid)
        if (presRef.get().await().exists()) {
            presRef.update(
                mapOf(
                    "onBreak" to onBreak,
                    "preferredZone" to preferredZone.take(60),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }
}

// --- ADMIN ADVANCED STREAMS & ATOMIC OPERATIONS ---

fun BarbardiyaRepository.observeAllAdmins(): Flow<List<AdminUser>> = flow {
    val uid = requireUserId()
    val path = "admins"
    emitAll(
        db.collection(path).snapshots()
            .map { it.toObjects(AdminUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.LIST, path, uid)
    )
}

fun BarbardiyaRepository.observeAllPayoutsAdmin(): Flow<List<PayoutOrRefundRequest>> = flow {
    val uid = requireUserId()
    val path = "payout_requests"
    emitAll(
        db.collection(path).snapshots()
            .map {
                it.toObjects(PayoutOrRefundRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { r -> r.createdAt?.seconds ?: 0L }
            }
            .logAndRethrow(OperationType.LIST, path, uid)
    )
}

fun BarbardiyaRepository.observeAllLostFoundAdmin(): Flow<List<LostAndFound>> = flow {
    val uid = requireUserId()
    val path = "lost_found"
    emitAll(
        db.collection(path).snapshots()
            .map {
                it.toObjects(LostAndFound::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { l -> l.createdAt?.seconds ?: 0L }
            }
            .logAndRethrow(OperationType.LIST, path, uid)
    )
}

fun BarbardiyaRepository.observeAdminAuditLogs(): Flow<List<AdminAuditLog>> = flow {
    val uid = requireUserId()
    val path = "admin_audit_logs"
    emitAll(
        db.collection(path).snapshots()
            .map {
                it.toObjects(AdminAuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { a -> a.createdAt?.seconds ?: 0L }
            }
            .logAndRethrow(OperationType.LIST, path, uid)
    )
}

fun BarbardiyaRepository.observeCompanyExpenses(): Flow<List<CompanyExpense>> = flow {
    val uid = requireUserId()
    val path = "company_expenses"
    emitAll(
        db.collection(path).snapshots()
            .map {
                it.toObjects(CompanyExpense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { e -> e.createdAt?.seconds ?: 0L }
            }
            .logAndRethrow(OperationType.LIST, path, uid)
    )
}

suspend fun BarbardiyaRepository.recordAdminAudit(
    adminEmail: String,
    action: String,
    details: String
) {
    val uid = auth.currentUser?.uid ?: return
    runCatching {
        db.collection("admin_audit_logs").document().set(
            mapOf(
                "adminId" to uid,
                "adminEmail" to adminEmail.take(120),
                "action" to action.take(80),
                "details" to details.take(300),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }
}

suspend fun BarbardiyaRepository.adminAddOrUpdateAdminUser(
    targetUid: String,
    email: String,
    displayName: String,
    role: String,
    permissions: List<String>,
    active: Boolean
): Result<Unit> {
    val path = "admins/$targetUid"
    return try {
        requireUserId()
        val ref = db.document(path)
        val existing = ref.get().await()
        if (!existing.exists()) {
            ref.set(
                mapOf(
                    "userId" to targetUid.trim(),
                    "email" to email.trim().take(120),
                    "displayName" to displayName.trim().take(80).ifBlank { "Company Admin" },
                    "role" to role,
                    "permissions" to permissions,
                    "active" to active,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            ref.update(
                mapOf(
                    "email" to email.trim().take(120),
                    "displayName" to displayName.trim().take(80),
                    "role" to role,
                    "permissions" to permissions,
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, path)
        Result.failure(e)
    }
}

suspend fun BarbardiyaRepository.adminProcessPayoutOrRefund(
    req: PayoutOrRefundRequest,
    approve: Boolean,
    adminNote: String
): Result<Unit> {
    val reqRef = db.collection("payout_requests").document(req.id)
    val walletRef = db.collection("wallets").document(req.userId)
    return try {
        requireUserId()
        val nextStatus = if (approve) "APPROVED" else "REJECTED"
        db.runTransaction { tx ->
            val rSnap = tx.get(reqRef)
            if (rSnap.getString("status") != "PENDING") {
                throw IllegalStateException("Request already processed.")
            }
            val wSnap = tx.get(walletRef)
            tx.update(
                reqRef,
                mapOf(
                    "status" to nextStatus,
                    "adminNote" to adminNote.trim().take(200),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (approve) {
                val curBal = wSnap.getDouble("balanceNpr") ?: 0.0
                val curRef = wSnap.getDouble("refundBalanceNpr") ?: 0.0
                if (!wSnap.exists()) {
                    tx.set(
                        walletRef,
                        mapOf(
                            "userId" to req.userId,
                            "role" to if (req.requestType == "DRIVER_WITHDRAWAL") "DRIVER" else "CUSTOMER",
                            "balanceNpr" to if (req.requestType == "CUSTOMER_TOPUP") req.amountNpr else 0.0,
                            "refundBalanceNpr" to if (req.requestType == "RIDE_REFUND") req.amountNpr else 0.0,
                            "promoCreditsNpr" to 0.0,
                            "totalEarnedNpr" to 0.0,
                            "totalCommissionNpr" to 0.0,
                            "cashCollectedNpr" to 0.0,
                            "digitalEarningsNpr" to 0.0,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    when (req.requestType) {
                        "CUSTOMER_TOPUP" -> tx.update(
                            walletRef,
                            mapOf("balanceNpr" to curBal + req.amountNpr, "updatedAt" to FieldValue.serverTimestamp())
                        )
                        "RIDE_REFUND" -> tx.update(
                            walletRef,
                            mapOf("refundBalanceNpr" to curRef + req.amountNpr, "updatedAt" to FieldValue.serverTimestamp())
                        )
                        "DRIVER_WITHDRAWAL" -> tx.update(
                            walletRef,
                            mapOf(
                                "balanceNpr" to (curBal - req.amountNpr).coerceAtLeast(0.0),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }
            null
        }.await()

        db.collection("wallet_transactions").document().set(
            mapOf(
                "userId" to req.userId,
                "role" to if (req.requestType == "DRIVER_WITHDRAWAL") "DRIVER" else "CUSTOMER",
                "txType" to req.requestType,
                "amountNpr" to req.amountNpr,
                "paymentMethod" to req.provider,
                "referenceCode" to req.accountDetails.take(40),
                "status" to nextStatus,
                "rideId" to req.rideId,
                "description" to "${req.requestType} ($nextStatus): ${adminNote.take(80)}",
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, reqRef.path)
        Result.failure(e)
    }
}

suspend fun BarbardiyaRepository.adminResolveLostAndFound(
    reportId: String,
    status: String,
    adminNote: String
): Result<Unit> = try {
    requireUserId()
    db.collection("lost_found").document(reportId).update(
        mapOf(
            "status" to status,
            "adminNote" to adminNote.trim().take(240),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    ).await()
    Result.success(Unit)
} catch (e: Exception) {
    Result.failure(e)
}

suspend fun BarbardiyaRepository.adminCreatePromotion(
    code: String,
    title: String,
    discountNpr: Double,
    budgetNpr: Double,
    expiryDate: String,
    firstRideOnly: Boolean
): Result<Unit> {
    var path = "promotions"
    return try {
        requireUserId()
        val doc = db.collection("promotions").document()
        path = doc.path
        doc.set(
            mapOf(
                "code" to code.trim().uppercase().take(24),
                "title" to title.trim().take(80),
                "discountNpr" to discountNpr.coerceIn(5.0, 1000.0),
                "budgetNpr" to budgetNpr.coerceIn(100.0, 1000000.0),
                "expiryDate" to expiryDate.trim().take(20),
                "firstRideOnly" to firstRideOnly,
                "usedCount" to 0L,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, path)
        Result.failure(e)
    }
}

suspend fun BarbardiyaRepository.adminTogglePromotion(promoId: String, active: Boolean): Result<Unit> = try {
    requireUserId()
    db.collection("promotions").document(promoId).update(
        mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp())
    ).await()
    Result.success(Unit)
} catch (e: Exception) {
    Result.failure(e)
}

suspend fun BarbardiyaRepository.adminAddExpense(
    title: String,
    category: String,
    amountNpr: Double,
    recordedBy: String
): Result<Unit> = try {
    requireUserId()
    db.collection("company_expenses").document().set(
        mapOf(
            "title" to title.trim().take(100),
            "category" to category.trim().take(40),
            "amountNpr" to amountNpr.coerceIn(1.0, 10000000.0),
            "recordedBy" to recordedBy.take(80),
            "createdAt" to FieldValue.serverTimestamp()
        )
    ).await()
    Result.success(Unit)
} catch (e: Exception) {
    Result.failure(e)
}

suspend fun BarbardiyaRepository.adminCreditDriverBonusOrVerifyPayment(
    ride: Ride? = null,
    driverId: String? = null,
    bonusNpr: Double = 0.0
): Result<Unit> {
    return try {
        requireUserId()
        if (ride != null) {
            db.collection("rides").document(ride.id).update(
                mapOf(
                    "paymentStatus" to "PAID",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        if (!driverId.isNullOrBlank() && bonusNpr > 0.0) {
            val wRef = db.collection("wallets").document(driverId)
            db.runTransaction { tx ->
                val snap = tx.get(wRef)
                val bal = snap.getDouble("balanceNpr") ?: 0.0
                val earned = snap.getDouble("totalEarnedNpr") ?: 0.0
                if (!snap.exists()) {
                    tx.set(
                        wRef,
                        mapOf(
                            "userId" to driverId,
                            "role" to "DRIVER",
                            "balanceNpr" to bonusNpr,
                            "refundBalanceNpr" to 0.0,
                            "promoCreditsNpr" to 0.0,
                            "totalEarnedNpr" to bonusNpr,
                            "totalCommissionNpr" to 0.0,
                            "cashCollectedNpr" to 0.0,
                            "digitalEarningsNpr" to bonusNpr,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.update(
                        wRef,
                        mapOf(
                            "balanceNpr" to bal + bonusNpr,
                            "totalEarnedNpr" to earned + bonusNpr,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                null
            }.await()
        }
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }
}
