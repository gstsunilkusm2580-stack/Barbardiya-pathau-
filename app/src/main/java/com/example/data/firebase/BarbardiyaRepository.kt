package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.core.geo.MunicipalityGeofence
import com.example.data.model.AdminUser
import com.example.data.model.AppNotification
import com.example.data.model.ApprovalStatus
import com.example.data.model.CompanySettings
import com.example.data.model.Complaint
import com.example.data.model.CustomerProfile
import com.example.data.model.DriverPresence
import com.example.data.model.DriverProfile
import com.example.data.model.PaymentMethod
import com.example.data.model.Ride
import com.example.data.model.RideStatus
import com.example.data.model.VehicleType
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class BarbardiyaRepository(
    internal val db: FirebaseFirestore,
    internal val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    internal fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    internal fun <T> Flow<T>.logAndRethrow(op: OperationType, path: String, uid: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, op, path)
            }
            throw error
        }

    // --- COMPANY SETTINGS ---
    fun observeCompanySettings(): Flow<CompanySettings> = flow {
        val uid = requireUserId()
        val docRef = db.collection("company_settings").document("config")
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            CompanySettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: CompanySettings()
                    } else {
                        CompanySettings()
                    }
                }
                .logAndRethrow(OperationType.GET, docRef.path, uid)
        )
    }

    suspend fun saveCompanySettings(settings: CompanySettings): Result<Unit> {
        val path = "company_settings/config"
        return try {
            val uid = requireUserId()
            val docRef = db.document(path)
            val existing = docRef.get().await()
            val payload = hashMapOf<String, Any>(
                "companyName" to settings.companyName.take(80).ifBlank { "BARBARDIYA PATHAO" },
                "bikeBaseFareNpr" to settings.bikeBaseFareNpr.coerceIn(0.0, 5000.0),
                "bikePerKmNpr" to settings.bikePerKmNpr.coerceIn(1.0, 1000.0),
                "autoBaseFareNpr" to settings.autoBaseFareNpr.coerceIn(0.0, 5000.0),
                "autoPerKmNpr" to settings.autoPerKmNpr.coerceIn(1.0, 1000.0),
                "minFareNpr" to settings.minFareNpr.coerceIn(20.0, 1000.0),
                "maxFareNpr" to settings.maxFareNpr.coerceIn(100.0, 50000.0),
                "commissionPercent" to settings.commissionPercent.coerceIn(0.0, 50.0),
                "cashEnabled" to settings.cashEnabled,
                "esewaEnabled" to settings.esewaEnabled,
                "khaltiEnabled" to settings.khaltiEnabled,
                "serviceActive" to settings.serviceActive,
                "maintenanceMode" to settings.maintenanceMode,
                "operatingHours" to settings.operatingHours.take(100),
                "cancellationPolicy" to settings.cancellationPolicy.take(240),
                "minAppVersion" to settings.minAppVersion.take(24),
                "boundaryName" to settings.boundaryName.take(100).ifBlank { MunicipalityGeofence.MUNICIPALITY_NAME },
                "minLat" to settings.minLat,
                "maxLat" to settings.maxLat,
                "minLng" to settings.minLng,
                "maxLng" to settings.maxLng,
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!existing.exists()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            } else {
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- CUSTOMER PROFILE ---
    fun observeCustomerProfile(customerId: String): Flow<CustomerProfile?> = flow {
        val uid = requireUserId()
        val path = "customers/$customerId"
        emitAll(
            db.collection("customers").document(customerId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            CustomerProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .logAndRethrow(OperationType.GET, path, uid)
        )
    }

    suspend fun upsertCustomerProfile(
        fullName: String,
        email: String,
        phone: String,
        phoneVerified: Boolean,
        wardNumber: Int,
        address: String,
        language: String,
        pinConfigured: Boolean = false,
        soundEnabled: Boolean = true,
        vibrationEnabled: Boolean = true,
        highContrastMode: Boolean = false
    ): Result<Unit> {
        var path = "customers/${auth.currentUser?.uid ?: "unauth"}"
        return try {
            val uid = requireUserId()
            path = "customers/$uid"
            val docRef = db.collection("customers").document(uid)
            val existing = docRef.get().await()
            val safeName = fullName.trim().take(80).ifBlank { "Barabardiya Rider" }
            val safeWard = wardNumber.coerceIn(1, 11).toLong()
            val safeLang = if (language == "ne") "ne" else "en"
            val myReferral = "BP-${uid.take(6).uppercase()}"
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "fullName" to safeName,
                    "email" to email.trim().take(120),
                    "phone" to phone.trim().take(20),
                    "phoneVerified" to phoneVerified,
                    "wardNumber" to safeWard,
                    "address" to address.trim().take(160),
                    "language" to safeLang,
                    "rating" to 5.0,
                    "totalRides" to 0L,
                    "accountStatus" to "ACTIVE",
                    "pinConfigured" to pinConfigured,
                    "referralCode" to myReferral,
                    "soundEnabled" to soundEnabled,
                    "vibrationEnabled" to vibrationEnabled,
                    "highContrastMode" to highContrastMode,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "fullName" to safeName,
                        "phone" to phone.trim().take(20),
                        "phoneVerified" to phoneVerified,
                        "wardNumber" to safeWard,
                        "address" to address.trim().take(160),
                        "language" to safeLang,
                        "pinConfigured" to pinConfigured,
                        "soundEnabled" to soundEnabled,
                        "vibrationEnabled" to vibrationEnabled,
                        "highContrastMode" to highContrastMode,
                        "referralCode" to myReferral,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- DRIVER PROFILE & PRESENCE ---
    fun observeDriverProfile(driverId: String): Flow<DriverProfile?> = flow {
        val uid = requireUserId()
        val path = "drivers/$driverId"
        emitAll(
            db.collection("drivers").document(driverId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            DriverProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .logAndRethrow(OperationType.GET, path, uid)
        )
    }

    suspend fun registerOrUpdateDriver(
        fullName: String,
        email: String,
        phone: String,
        phoneVerified: Boolean,
        vehicleType: VehicleType,
        vehicleModel: String,
        vehicleNumber: String,
        licenseNumber: String,
        citizenshipNumber: String,
        wardNumber: Int,
        address: String,
        lat: Double,
        lng: Double
    ): Result<Unit> {
        var path = "drivers/${auth.currentUser?.uid ?: "unauth"}"
        return try {
            val uid = requireUserId()
            path = "drivers/$uid"
            val inside = MunicipalityGeofence.isInsideBarabardiya(lat, lng)
            val safeName = fullName.trim().take(80).ifBlank { "Barabardiya Driver" }
            val safeModel = vehicleModel.trim().take(60).ifBlank {
                if (vehicleType == VehicleType.BIKE) "Commuter Bike" else "Passenger Auto"
            }
            val safePlate = vehicleNumber.trim().take(30).ifBlank { "Bhe 1 Pa 0000" }
            val safeLicense = licenseNumber.trim().take(40).ifBlank { "PENDING-LIC" }
            val safeCitizenship = citizenshipNumber.trim().take(40).ifBlank { "PENDING-CIT" }
            val safeWard = wardNumber.coerceIn(1, 11).toLong()
            val safeAddr = address.trim().take(160).ifBlank { "Barabardiya, Bardiya" }

            val driverRef = db.collection("drivers").document(uid)
            val presenceRef = db.collection("driver_presence").document(uid)
            val existingDriver = driverRef.get().await()
            val existingPresence = presenceRef.get().await()

            if (!existingDriver.exists()) {
                val driverPayload = mapOf(
                    "userId" to uid,
                    "fullName" to safeName,
                    "email" to email.trim().take(120),
                    "phone" to phone.trim().take(20),
                    "phoneVerified" to phoneVerified,
                    "vehicleType" to vehicleType.label,
                    "vehicleModel" to safeModel,
                    "vehicleNumber" to safePlate,
                    "licenseNumber" to safeLicense,
                    "citizenshipNumber" to safeCitizenship,
                    "wardNumber" to safeWard,
                    "address" to safeAddr,
                    "approvalStatus" to ApprovalStatus.PENDING.name,
                    "online" to false,
                    "currentLat" to lat,
                    "currentLng" to lng,
                    "insideMunicipality" to inside,
                    "rating" to 5.0,
                    "totalRides" to 0L,
                    "totalEarningsNpr" to 0.0,
                    "commissionDueNpr" to 0.0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                driverRef.set(driverPayload).await()
            } else {
                driverRef.update(
                    mapOf(
                        "fullName" to safeName,
                        "phone" to phone.trim().take(20),
                        "phoneVerified" to phoneVerified,
                        "vehicleType" to vehicleType.label,
                        "vehicleModel" to safeModel,
                        "vehicleNumber" to safePlate,
                        "licenseNumber" to safeLicense,
                        "citizenshipNumber" to safeCitizenship,
                        "wardNumber" to safeWard,
                        "address" to safeAddr,
                        "currentLat" to lat,
                        "currentLng" to lng,
                        "insideMunicipality" to inside,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            if (!existingPresence.exists()) {
                presenceRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "vehicleType" to vehicleType.label,
                        "vehicleModel" to safeModel,
                        "vehicleNumber" to safePlate,
                        "rating" to 5.0,
                        "totalRides" to 0L,
                        "approved" to false,
                        "online" to false,
                        "insideMunicipality" to inside,
                        "lat" to lat,
                        "lng" to lng,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                presenceRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "vehicleType" to vehicleType.label,
                        "vehicleModel" to safeModel,
                        "vehicleNumber" to safePlate,
                        "insideMunicipality" to inside,
                        "lat" to lat,
                        "lng" to lng,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDriverAvailability(
        online: Boolean,
        lat: Double,
        lng: Double
    ): Result<Unit> {
        var path = "drivers/${auth.currentUser?.uid ?: "unauth"}"
        return try {
            val uid = requireUserId()
            path = "drivers/$uid"
            val inside = MunicipalityGeofence.isInsideBarabardiya(lat, lng)
            val effectiveOnline = online && inside
            db.collection("drivers").document(uid).update(
                mapOf(
                    "online" to effectiveOnline,
                    "currentLat" to lat,
                    "currentLng" to lng,
                    "insideMunicipality" to inside,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("driver_presence").document(uid).update(
                mapOf(
                    "online" to effectiveOnline,
                    "lat" to lat,
                    "lng" to lng,
                    "insideMunicipality" to inside,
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
     * Strictly queries ONLY approved, online drivers located inside Barabardiya Municipality.
     * Matches firestore.rules allow list 1:1.
     */
    fun observeAvailableDriversInMunicipality(): Flow<List<DriverPresence>> = flow {
        val uid = requireUserId()
        val path = "driver_presence"
        emitAll(
            db.collection(path)
                .whereEqualTo("approved", true)
                .whereEqualTo("online", true)
                .whereEqualTo("insideMunicipality", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        DriverPresence::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { MunicipalityGeofence.isInsideBarabardiya(it.lat, it.lng) }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    // --- RIDES ---
    fun observeCustomerRides(customerId: String): Flow<List<Ride>> = flow {
        val uid = requireUserId()
        val path = "rides"
        emitAll(
            db.collection(path)
                .whereEqualTo("customerId", customerId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Ride::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeDriverRides(driverId: String): Flow<List<Ride>> = flow {
        val uid = requireUserId()
        val path = "rides"
        emitAll(
            db.collection(path)
                .whereEqualTo("driverId", driverId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Ride::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeOpenRideRequests(): Flow<List<Ride>> = flow {
        val uid = requireUserId()
        val path = "rides"
        emitAll(
            db.collection(path)
                .whereEqualTo("status", RideStatus.REQUESTED.name)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Ride::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter {
                            MunicipalityGeofence.isInsideBarabardiya(it.pickupLat, it.pickupLng) &&
                                MunicipalityGeofence.isInsideBarabardiya(it.dropoffLat, it.dropoffLng)
                        }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    suspend fun createRideRequest(
        customerName: String,
        customerPhone: String,
        vehicleType: VehicleType,
        pickupAddress: String,
        pickupLat: Double,
        pickupLng: Double,
        dropoffAddress: String,
        dropoffLat: Double,
        dropoffLng: Double,
        distanceKm: Double,
        estimatedMinutes: Int,
        offeredFareNpr: Double,
        paymentMethod: PaymentMethod,
        commissionPercent: Double,
        shareCustomerLiveLocation: Boolean,
        bookedForName: String? = null,
        bookedForPhone: String? = null,
        stopsSummary: String? = null,
        stopCount: Long = 0L,
        returnTrip: Boolean = false,
        scheduledLabel: String? = null,
        promoCode: String? = null,
        discountNpr: Double = 0.0,
        suggestedFareNpr: Double = offeredFareNpr
    ): Result<String> {
        var path = "rides"
        return try {
            val uid = requireUserId()
            require(MunicipalityGeofence.isInsideBarabardiya(pickupLat, pickupLng)) {
                "Pickup location is outside Barabardiya Municipality."
            }
            require(MunicipalityGeofence.isInsideBarabardiya(dropoffLat, dropoffLng)) {
                "Drop-off location is outside Barabardiya Municipality."
            }
            val docRef = db.collection("rides").document()
            path = docRef.path
            val rideCode = "BP-${Random.nextInt(1000, 9999)}-${docRef.id.take(4).uppercase()}"
            val safeFare = offeredFareNpr.coerceIn(10.0, 50000.0)
            val commission = ((safeFare * (commissionPercent / 100.0)) * 100.0).toLong() / 100.0
            val driverNet = (safeFare - commission).coerceAtLeast(0.0)
            val expiresAt = System.currentTimeMillis() + 10 * 60 * 1000L

            val payload = mutableMapOf<String, Any?>(
                "rideCode" to rideCode,
                "customerId" to uid,
                "customerName" to customerName.trim().take(80).ifBlank { "Customer" },
                "customerPhone" to customerPhone.trim().take(20),
                "bookedForName" to bookedForName?.trim()?.take(80)?.ifBlank { null },
                "bookedForPhone" to bookedForPhone?.trim()?.take(20)?.ifBlank { null },
                "vehicleType" to vehicleType.label,
                "pickupAddress" to pickupAddress.trim().take(200),
                "pickupLat" to pickupLat,
                "pickupLng" to pickupLng,
                "dropoffAddress" to dropoffAddress.trim().take(200),
                "dropoffLat" to dropoffLat,
                "dropoffLng" to dropoffLng,
                "stopsSummary" to stopsSummary?.trim()?.take(240)?.ifBlank { null },
                "stopCount" to stopCount.coerceAtLeast(0L),
                "returnTrip" to returnTrip,
                "scheduledLabel" to scheduledLabel?.trim()?.take(80)?.ifBlank { null },
                "promoCode" to promoCode?.trim()?.take(30)?.ifBlank { null },
                "discountNpr" to discountNpr.coerceAtLeast(0.0),
                "distanceKm" to distanceKm.coerceIn(0.2, 100.0),
                "estimatedMinutes" to estimatedMinutes.coerceIn(1, 300).toLong(),
                "suggestedFareNpr" to suggestedFareNpr.coerceIn(10.0, 50000.0),
                "offeredFareNpr" to safeFare,
                "finalFareNpr" to safeFare,
                "fareLocked" to false,
                "commissionNpr" to commission,
                "driverNetNpr" to driverNet,
                "paymentMethod" to paymentMethod.name,
                "paymentStatus" to "PENDING",
                "status" to RideStatus.REQUESTED.name,
                "expiresAtEpochMs" to expiresAt,
                "negotiationLog" to "Customer offered NPR ${safeFare.toInt()}",
                "shareCustomerLiveLocation" to shareCustomerLiveLocation,
                "customerLat" to pickupLat,
                "customerLng" to pickupLng,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            @Suppress("UNCHECKED_CAST")
            docRef.set(payload as Map<String, Any>).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun driverProposeCounterFare(
        rideId: String,
        driver: DriverProfile,
        counterFareNpr: Double
    ): Result<Unit> {
        val path = "rides/$rideId"
        return try {
            val uid = requireUserId()
            require(driver.approvalStatus == ApprovalStatus.APPROVED.name) {
                "Only approved drivers can propose fares."
            }
            db.document(path).update(
                mapOf(
                    "driverId" to uid,
                    "driverName" to driver.fullName.take(80),
                    "driverPhone" to driver.phone.take(20),
                    "vehicleNumber" to driver.vehicleNumber.take(30),
                    "counterFareNpr" to counterFareNpr.coerceIn(10.0, 50000.0),
                    "status" to RideStatus.COUNTER_OFFERED.name,
                    "driverLat" to driver.currentLat,
                    "driverLng" to driver.currentLng,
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

    suspend fun driverAcceptRide(
        rideId: String,
        driver: DriverProfile,
        offeredFareNpr: Double,
        commissionPercent: Double,
        customerId: String
    ): Result<Unit> {
        val path = "rides/$rideId"
        return try {
            val uid = requireUserId()
            require(driver.approvalStatus == ApprovalStatus.APPROVED.name) {
                "Only approved drivers can accept rides."
            }
            val commission = ((offeredFareNpr * (commissionPercent / 100.0)) * 100.0).toLong() / 100.0
            val driverNet = (offeredFareNpr - commission).coerceAtLeast(0.0)
            db.document(path).update(
                mapOf(
                    "driverId" to uid,
                    "driverName" to driver.fullName.take(80),
                    "driverPhone" to driver.phone.take(20),
                    "vehicleNumber" to driver.vehicleNumber.take(30),
                    "finalFareNpr" to offeredFareNpr,
                    "commissionNpr" to commission,
                    "driverNetNpr" to driverNet,
                    "status" to RideStatus.ACCEPTED.name,
                    "driverLat" to driver.currentLat,
                    "driverLng" to driver.currentLng,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            sendNotification(
                targetUserId = customerId,
                role = "CUSTOMER",
                title = "Driver Accepted Your Ride",
                body = "${driver.fullName} (${driver.vehicleNumber}) is on the way.",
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

    suspend fun customerRespondToCounterOffer(
        ride: Ride,
        accept: Boolean,
        commissionPercent: Double
    ): Result<Unit> {
        val path = "rides/${ride.id}"
        return try {
            requireUserId()
            if (accept) {
                val agreedFare = ride.counterFareNpr ?: ride.offeredFareNpr
                val commission = ((agreedFare * (commissionPercent / 100.0)) * 100.0).toLong() / 100.0
                val driverNet = (agreedFare - commission).coerceAtLeast(0.0)
                db.document(path).update(
                    mapOf(
                        "finalFareNpr" to agreedFare,
                        "commissionNpr" to commission,
                        "driverNetNpr" to driverNet,
                        "status" to RideStatus.ACCEPTED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                ride.driverId?.let { driverId ->
                    sendNotification(
                        targetUserId = driverId,
                        role = "DRIVER",
                        title = "Counter-Fare Accepted",
                        body = "Customer accepted NPR ${agreedFare.toInt()} for ride ${ride.rideCode}.",
                        type = "FARE_OFFER",
                        rideId = ride.id
                    )
                }
            } else {
                // Re-open request to other drivers
                db.document(path).update(
                    mapOf(
                        "status" to RideStatus.REQUESTED.name,
                        "counterFareNpr" to null,
                        "driverId" to null,
                        "driverName" to null,
                        "driverPhone" to null,
                        "vehicleNumber" to null,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRideProgress(
        rideId: String,
        newStatus: RideStatus,
        driverLat: Double? = null,
        driverLng: Double? = null,
        markPaid: Boolean = false
    ): Result<Unit> {
        val path = "rides/$rideId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any?>(
                "status" to newStatus.name,
                "driverLat" to driverLat,
                "driverLng" to driverLng,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (markPaid || newStatus == RideStatus.COMPLETED) {
                updates["paymentStatus"] = "PAID"
            }
            @Suppress("UNCHECKED_CAST")
            db.document(path).update(updates.filterValues { it != null } as Map<String, Any>).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCustomerRideLiveLocation(
        rideId: String,
        share: Boolean,
        lat: Double,
        lng: Double
    ): Result<Unit> {
        val path = "rides/$rideId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "shareCustomerLiveLocation" to share,
                    "customerLat" to lat,
                    "customerLng" to lng,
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

    suspend fun updateRidePaymentMethod(
        rideId: String,
        paymentMethod: PaymentMethod,
        markPaid: Boolean
    ): Result<Unit> {
        val path = "rides/$rideId"
        return try {
            requireUserId()
            val payload = mutableMapOf<String, Any>(
                "paymentMethod" to paymentMethod.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (markPaid) payload["paymentStatus"] = "PAID"
            db.document(path).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelRide(
        rideId: String,
        reason: String,
        cancelledBy: String
    ): Result<Unit> {
        val path = "rides/$rideId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "status" to RideStatus.CANCELLED.name,
                    "cancellationReason" to reason.trim().take(200).ifBlank { "Cancelled by user" },
                    "cancelledBy" to cancelledBy,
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

    suspend fun submitCustomerRatingForDriver(
        rideId: String,
        rating: Int,
        review: String
    ): Result<Unit> {
        val path = "rides/$rideId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "driverRating" to rating.coerceIn(1, 5).toLong(),
                    "driverReview" to review.trim().take(300),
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

    suspend fun submitDriverRatingForCustomer(
        rideId: String,
        rating: Int,
        review: String
    ): Result<Unit> {
        val path = "rides/$rideId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "customerRating" to rating.coerceIn(1, 5).toLong(),
                    "customerReview" to review.trim().take(300),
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

    // --- NOTIFICATIONS ---
    fun observeNotifications(userId: String): Flow<List<AppNotification>> = flow {
        val uid = requireUserId()
        val path = "notifications"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        AppNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    suspend fun sendNotification(
        targetUserId: String,
        role: String,
        title: String,
        body: String,
        type: String,
        rideId: String? = null
    ): Result<Unit> {
        var path = "notifications"
        return try {
            requireUserId()
            val docRef = db.collection("notifications").document()
            path = docRef.path
            val payload = mutableMapOf<String, Any?>(
                "userId" to targetUserId,
                "role" to role,
                "title" to title.trim().take(100),
                "body" to body.trim().take(300),
                "type" to type,
                "rideId" to rideId,
                "read" to false,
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

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val path = "notifications/$notificationId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "read" to true,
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

    // --- COMPLAINTS ---
    fun observeMyComplaints(userId: String): Flow<List<Complaint>> = flow {
        val uid = requireUserId()
        val path = "complaints"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Complaint::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    suspend fun submitComplaint(
        userRole: String,
        userName: String,
        rideId: String?,
        subject: String,
        description: String
    ): Result<Unit> {
        var path = "complaints"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("complaints").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "userRole" to userRole,
                "userName" to userName.trim().take(80).ifBlank { "User" },
                "rideId" to rideId,
                "subject" to subject.trim().take(120),
                "description" to description.trim().take(500),
                "status" to "OPEN",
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

    // --- ADMIN OPERATIONS (Guarded by isAdmin() in firestore.rules) ---
    suspend fun checkIsAdmin(uid: String, email: String?, emailVerified: Boolean): Boolean {
        if (emailVerified && email != null && AuthHelper.AUTHORIZED_ADMIN_EMAILS.contains(email)) {
            return true
        }
        return try {
            db.collection("admins").document(uid).get().await().exists()
        } catch (_: Exception) {
            false
        }
    }

    suspend fun ensureBootstrappedAdminDoc(email: String, displayName: String): Result<Unit> {
        var path = "admins"
        return try {
            val uid = requireUserId()
            path = "admins/$uid"
            val docRef = db.document(path)
            if (!docRef.get().await().exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "email" to email.take(120),
                        "displayName" to displayName.take(80).ifBlank { "Company Admin" },
                        "role" to "SUPER_ADMIN",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeAllCustomersAdmin(): Flow<List<CustomerProfile>> = flow {
        val uid = requireUserId()
        val path = "customers"
        emitAll(
            db.collection(path).snapshots()
                .map { it.toObjects(CustomerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeAllDriversAdmin(): Flow<List<DriverProfile>> = flow {
        val uid = requireUserId()
        val path = "drivers"
        emitAll(
            db.collection(path).snapshots()
                .map { it.toObjects(DriverProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeAllRidesAdmin(): Flow<List<Ride>> = flow {
        val uid = requireUserId()
        val path = "rides"
        emitAll(
            db.collection(path).snapshots()
                .map { snap ->
                    snap.toObjects(Ride::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeAllComplaintsAdmin(): Flow<List<Complaint>> = flow {
        val uid = requireUserId()
        val path = "complaints"
        emitAll(
            db.collection(path).snapshots()
                .map { snap ->
                    snap.toObjects(Complaint::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    suspend fun adminSetDriverApproval(
        driverId: String,
        approvalStatus: ApprovalStatus,
        reason: String? = null
    ): Result<Unit> {
        val path = "drivers/$driverId"
        return try {
            requireUserId()
            val approved = approvalStatus == ApprovalStatus.APPROVED
            val driverUpdate = mutableMapOf<String, Any>(
                "approvalStatus" to approvalStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!reason.isNullOrBlank()) {
                driverUpdate["rejectionReason"] = reason.trim().take(200)
            }
            if (!approved) {
                driverUpdate["online"] = false
            }
            db.document(path).update(driverUpdate).await()

            val presenceRef = db.collection("driver_presence").document(driverId)
            if (presenceRef.get().await().exists()) {
                val presenceUpdate = mutableMapOf<String, Any>(
                    "approved" to approved,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!approved) presenceUpdate["online"] = false
                presenceRef.update(presenceUpdate).await()
            }

            sendNotification(
                targetUserId = driverId,
                role = "DRIVER",
                title = "Driver Verification Update",
                body = when (approvalStatus) {
                    ApprovalStatus.APPROVED -> "Congratulations! Your driver account is approved."
                    ApprovalStatus.REJECTED -> "Verification rejected: ${reason ?: "Please check documents."}"
                    ApprovalStatus.SUSPENDED -> "Your driver account has been suspended."
                    ApprovalStatus.PENDING -> "Your account is under review."
                },
                type = "SYSTEM"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSetCustomerStatus(customerId: String, status: String): Result<Unit> {
        val path = "customers/$customerId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "accountStatus" to status,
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

    suspend fun adminResolveComplaint(
        complaintId: String,
        status: String,
        adminNote: String
    ): Result<Unit> {
        val path = "complaints/$complaintId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "status" to status,
                    "adminNote" to adminNote.trim().take(300),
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
}
