package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.geo.MunicipalityGeofence
import com.example.core.i18n.AppLanguage
import com.example.data.firebase.BarbardiyaRepository
import com.example.data.firebase.addPassengerProfile
import com.example.data.firebase.adminAddExpense
import com.example.data.firebase.adminAddOrUpdateAdminUser
import com.example.data.firebase.adminCreatePromotion
import com.example.data.firebase.adminCreditDriverBonusOrVerifyPayment
import com.example.data.firebase.adminProcessPayoutOrRefund
import com.example.data.firebase.adminResolveLostAndFound
import com.example.data.firebase.adminTogglePromotion
import com.example.data.firebase.cancelScheduledRide
import com.example.data.firebase.createScheduledRide
import com.example.data.firebase.customerAcceptDriverOffer
import com.example.data.firebase.customerReviseRideOffer
import com.example.data.firebase.deletePassengerProfile
import com.example.data.firebase.deleteSavedPlace
import com.example.data.firebase.driverClaimRideAtomic
import com.example.data.firebase.driverSubmitOrReviseOffer
import com.example.data.firebase.ensureWalletDoc
import com.example.data.firebase.incrementPromoUsage
import com.example.data.firebase.markRideExpired
import com.example.data.firebase.observeAdminAuditLogs
import com.example.data.firebase.observeAllAdmins
import com.example.data.firebase.observeAllLostFoundAdmin
import com.example.data.firebase.observeAllPayoutsAdmin
import com.example.data.firebase.observeChatMessages
import com.example.data.firebase.observeCompanyExpenses
import com.example.data.firebase.observeMyLostAndFound
import com.example.data.firebase.observeMyPayoutOrRefundRequests
import com.example.data.firebase.observeMyWallet
import com.example.data.firebase.observeMyWalletTransactions
import com.example.data.firebase.observePassengerProfiles
import com.example.data.firebase.observePromotions
import com.example.data.firebase.observeRideOffers
import com.example.data.firebase.observeSavedPlaces
import com.example.data.firebase.observeScheduledRides
import com.example.data.firebase.payRideWithWalletAtomic
import com.example.data.firebase.recordAdminAudit
import com.example.data.firebase.requestCustomerAccountDeletion
import com.example.data.firebase.saveFavoritePlace
import com.example.data.firebase.sendChatMessage
import com.example.data.firebase.submitLostAndFound
import com.example.data.firebase.submitPayoutOrRefundRequest
import com.example.data.firebase.submitRideDigitalPaymentVerification
import com.example.data.firebase.updateDriverBreakAndZone
import com.example.data.location.LocationProvider
import com.example.data.location.LocationRoutingService
import com.example.data.location.PreferencesManager
import com.example.data.model.AdminAuditLog
import com.example.data.model.AdminUser
import com.example.data.model.AppNotification
import com.example.data.model.ApprovalStatus
import com.example.data.model.ChatMessage
import com.example.data.model.CompanyExpense
import com.example.data.model.CompanySettings
import com.example.data.model.Complaint
import com.example.data.model.CustomerProfile
import com.example.data.model.DriverPresence
import com.example.data.model.DriverProfile
import com.example.data.model.FareBreakdown
import com.example.data.model.FareOffer
import com.example.data.model.GpsHealthState
import com.example.data.model.LatLngPoint
import com.example.data.model.LostAndFound
import com.example.data.model.PassengerProfile
import com.example.data.model.PaymentMethod
import com.example.data.model.PayoutOrRefundRequest
import com.example.data.model.PlaceSuggestion
import com.example.data.model.PromotionCampaign
import com.example.data.model.Ride
import com.example.data.model.RideStatus
import com.example.data.model.RouteResult
import com.example.data.model.SavedPlace
import com.example.data.model.ScheduledRide
import com.example.data.model.UiState
import com.example.data.model.UserPortal
import com.example.data.model.VehicleType
import com.example.data.model.Wallet
import com.example.data.model.WalletTransaction
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BookingDraftState(
    val vehicleType: VehicleType = VehicleType.BIKE,
    val pickupPoint: LatLngPoint = LatLngPoint(28.3185, 81.4280),
    val pickupAddress: String = "Jayanagar Chowk, Barabardiya-6",
    val dropoffPoint: LatLngPoint = LatLngPoint(28.2950, 81.4020),
    val dropoffAddress: String = "Magaragadi Bazaar, Barabardiya-4",
    val stops: List<PlaceSuggestion> = emptyList(),
    val bookForAnotherPerson: Boolean = false,
    val bookedForName: String = "",
    val bookedForPhone: String = "",
    val returnTrip: Boolean = false,
    val promoCodeInput: String = "",
    val appliedPromo: PromotionCampaign? = null,
    val fareBreakdown: FareBreakdown? = null,
    val nearbyRadiusKm: Double? = null,
    val routeResult: RouteResult? = null,
    val offeredFareNpr: String = "100",
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val shareLiveLocation: Boolean = true,
    val boundaryWarning: String? = null,
    val isCalculatingRoute: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: BarbardiyaRepository,
    private val locationProvider: LocationProvider,
    private val prefsManager: PreferencesManager,
    val currentUserId: String,
    val userEmail: String,
    val userDisplayName: String,
    val emailVerified: Boolean,
    initialPortal: UserPortal
) : ViewModel() {

    private companion object {
        const val TAG = "MainViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }

    private fun <T> Flow<T>.asUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    private val _activePortal = MutableStateFlow(initialPortal)
    val activePortal: StateFlow<UserPortal> = _activePortal.asStateFlow()

    private val _isAdminVerified = MutableStateFlow(false)
    val isAdminVerified: StateFlow<Boolean> = _isAdminVerified.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _currentGpsPoint = MutableStateFlow(MunicipalityGeofence.DEFAULT_CENTER)
    val currentGpsPoint: StateFlow<LatLngPoint> = _currentGpsPoint.asStateFlow()

    private val _gpsInsideMunicipality = MutableStateFlow(true)
    val gpsInsideMunicipality: StateFlow<Boolean> = _gpsInsideMunicipality.asStateFlow()

    private val _gpsHealth = MutableStateFlow(GpsHealthState())
    val gpsHealth: StateFlow<GpsHealthState> = _gpsHealth.asStateFlow()

    private val _bookingDraft = MutableStateFlow(BookingDraftState())
    val bookingDraft: StateFlow<BookingDraftState> = _bookingDraft.asStateFlow()

    private val _searchResults = MutableStateFlow<List<PlaceSuggestion>>(
        MunicipalityGeofence.CURATED_PLACES.filter { it.insideMunicipality }
    )
    val searchResults: StateFlow<List<PlaceSuggestion>> = _searchResults.asStateFlow()

    private val _watchedRideId = MutableStateFlow<String?>(null)

    val language: StateFlow<AppLanguage> = prefsManager.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AppLanguage.EN)

    val highContrastMode: StateFlow<Boolean> = prefsManager.highContrastFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val offlineRideSummary: StateFlow<String> = prefsManager.offlineRideCacheFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), "")

    val companySettings: StateFlow<CompanySettings> = repository.observeCompanySettings()
        .catch { emit(CompanySettings()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CompanySettings())

    val customerProfile: StateFlow<UiState<CustomerProfile?>> =
        repository.observeCustomerProfile(currentUserId).asUiState("customer profile")

    val driverProfile: StateFlow<UiState<DriverProfile?>> =
        repository.observeDriverProfile(currentUserId).asUiState("driver profile")

    val nearbyDrivers: StateFlow<UiState<List<DriverPresence>>> =
        repository.observeAvailableDriversInMunicipality().asUiState("nearby drivers")

    val customerRides: StateFlow<UiState<List<Ride>>> =
        repository.observeCustomerRides(currentUserId).asUiState("customer rides")

    val driverRides: StateFlow<UiState<List<Ride>>> =
        repository.observeDriverRides(currentUserId).asUiState("driver rides")

    val openRideRequests: StateFlow<UiState<List<Ride>>> =
        repository.observeOpenRideRequests().asUiState("open ride requests")

    val notifications: StateFlow<UiState<List<AppNotification>>> =
        repository.observeNotifications(currentUserId).asUiState("notifications")

    val myComplaints: StateFlow<UiState<List<Complaint>>> =
        repository.observeMyComplaints(currentUserId).asUiState("complaints")

    val myWallet: StateFlow<Wallet?> = repository.observeMyWallet(currentUserId)
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val myWalletTransactions: StateFlow<List<WalletTransaction>> =
        repository.observeMyWalletTransactions(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val myPayoutRequests: StateFlow<List<PayoutOrRefundRequest>> =
        repository.observeMyPayoutOrRefundRequests(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val savedPlaces: StateFlow<List<SavedPlace>> =
        repository.observeSavedPlaces(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val passengerProfiles: StateFlow<List<PassengerProfile>> =
        repository.observePassengerProfiles(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val scheduledRides: StateFlow<List<ScheduledRide>> =
        repository.observeScheduledRides(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val myLostAndFound: StateFlow<List<LostAndFound>> =
        repository.observeMyLostAndFound(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val promotions: StateFlow<List<PromotionCampaign>> =
        repository.observePromotions()
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val watchedRideOffers: StateFlow<List<FareOffer>> =
        _watchedRideId.flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else repository.observeRideOffers(id).catch { emit(emptyList()) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val watchedChatMessages: StateFlow<List<ChatMessage>> =
        _watchedRideId.flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else repository.observeChatMessages(id).catch { emit(emptyList()) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    // Admin-only streams: strictly gated on verified admin state
    val adminCustomers: StateFlow<UiState<List<CustomerProfile>>> =
        _isAdminVerified.flatMapLatest { isAdmin ->
            if (isAdmin) repository.observeAllCustomersAdmin().map<List<CustomerProfile>, UiState<List<CustomerProfile>>> { UiState.Success(it) }
                .catch { e -> emit(UiState.Error(e.message ?: "Admin customer load error")) }
            else flowOf(UiState.Success(emptyList()))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val adminDrivers: StateFlow<UiState<List<DriverProfile>>> =
        _isAdminVerified.flatMapLatest { isAdmin ->
            if (isAdmin) repository.observeAllDriversAdmin().map<List<DriverProfile>, UiState<List<DriverProfile>>> { UiState.Success(it) }
                .catch { e -> emit(UiState.Error(e.message ?: "Admin driver load error")) }
            else flowOf(UiState.Success(emptyList()))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val adminRides: StateFlow<UiState<List<Ride>>> =
        _isAdminVerified.flatMapLatest { isAdmin ->
            if (isAdmin) repository.observeAllRidesAdmin().map<List<Ride>, UiState<List<Ride>>> { UiState.Success(it) }
                .catch { e -> emit(UiState.Error(e.message ?: "Admin ride load error")) }
            else flowOf(UiState.Success(emptyList()))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val adminComplaints: StateFlow<UiState<List<Complaint>>> =
        _isAdminVerified.flatMapLatest { isAdmin ->
            if (isAdmin) repository.observeAllComplaintsAdmin().map<List<Complaint>, UiState<List<Complaint>>> { UiState.Success(it) }
                .catch { e -> emit(UiState.Error(e.message ?: "Admin complaints load error")) }
            else flowOf(UiState.Success(emptyList()))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val adminUsers: StateFlow<List<AdminUser>> =
        _isAdminVerified.flatMapLatest { isAdmin ->
            if (isAdmin) repository.observeAllAdmins().catch { emit(emptyList()) }
            else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val adminPayouts: StateFlow<List<PayoutOrRefundRequest>> =
        _isAdminVerified.flatMapLatest { isAdmin ->
            if (isAdmin) repository.observeAllPayoutsAdmin().catch { emit(emptyList()) }
            else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val adminLostFound: StateFlow<List<LostAndFound>> =
        _isAdminVerified.flatMapLatest { isAdmin ->
            if (isAdmin) repository.observeAllLostFoundAdmin().catch { emit(emptyList()) }
            else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val adminAuditLogs: StateFlow<List<AdminAuditLog>> =
        _isAdminVerified.flatMapLatest { isAdmin ->
            if (isAdmin) repository.observeAdminAuditLogs().catch { emit(emptyList()) }
            else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val adminExpenses: StateFlow<List<CompanyExpense>> =
        _isAdminVerified.flatMapLatest { isAdmin ->
            if (isAdmin) repository.observeCompanyExpenses().catch { emit(emptyList()) }
            else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    init {
        verifyAdminAccess()
        refreshRoute()
        startGpsTrackingIfPermitted()
        observeNetworkHealth()
        ensureWalletExists()
        cacheActiveTripsForOfflineRecovery()
    }

    private fun ensureWalletExists() {
        viewModelScope.launch {
            repository.ensureWalletDoc(_activePortal.value.name)
        }
    }

    private fun observeNetworkHealth() {
        viewModelScope.launch {
            locationProvider.observeNetworkConnected().collect { connected ->
                _gpsHealth.value = _gpsHealth.value.copy(internetConnected = connected)
            }
        }
    }

    private fun cacheActiveTripsForOfflineRecovery() {
        viewModelScope.launch {
            driverRides.collect { state ->
                val active = (state as? UiState.Success)?.data?.firstOrNull {
                    it.status in listOf(RideStatus.ACCEPTED.name, RideStatus.ARRIVING.name, RideStatus.IN_PROGRESS.name)
                }
                if (active != null) {
                    val summary = "${active.rideCode} | ${active.customerName} (${active.customerPhone}) | " +
                        "Pickup: ${active.pickupAddress} -> Drop-off: ${active.dropoffAddress} | NPR ${active.finalFareNpr.toInt()}"
                    prefsManager.cacheOfflineRideSummary(summary)
                }
            }
        }
    }

    fun switchPortal(portal: UserPortal) {
        _activePortal.value = portal
        if (portal == UserPortal.ADMIN) {
            verifyAdminAccess()
        }
    }

    fun verifyAdminAccess() {
        viewModelScope.launch {
            val ok = repository.checkIsAdmin(currentUserId, userEmail, emailVerified)
            _isAdminVerified.value = ok
            if (ok) {
                repository.ensureBootstrappedAdminDoc(userEmail, userDisplayName)
                repository.recordAdminAudit(userEmail, "ADMIN_LOGIN", "Admin portal verified for $userEmail")
            }
        }
    }

    fun startGpsTrackingIfPermitted() {
        if (!locationProvider.hasLocationPermission()) return
        viewModelScope.launch {
            val initial = locationProvider.getCurrentLocationOrNull()
            if (initial != null) {
                val inside = MunicipalityGeofence.isInsideBarabardiya(initial.lat, initial.lng)
                _gpsInsideMunicipality.value = inside
                if (inside) {
                    _currentGpsPoint.value = initial
                }
            }
            locationProvider.observeLocationReadings(6000L).collect { reading ->
                val inside = MunicipalityGeofence.isInsideBarabardiya(reading.point.lat, reading.point.lng)
                _gpsInsideMunicipality.value = inside
                _gpsHealth.value = _gpsHealth.value.copy(
                    accuracyMeters = reading.accuracyMeters,
                    lowGpsSignal = reading.accuracyMeters > 45f,
                    spoofSuspected = reading.isMockOrJump
                )
                if (inside && !reading.isMockOrJump) {
                    _currentGpsPoint.value = reading.point
                }
            }
        }
    }

    fun watchRide(rideId: String?) {
        _watchedRideId.value = rideId
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch { prefsManager.setLanguage(lang) }
    }

    fun setHighContrastMode(enabled: Boolean) {
        viewModelScope.launch { prefsManager.setHighContrast(enabled) }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun clearBoundaryWarning() {
        _bookingDraft.value = _bookingDraft.value.copy(boundaryWarning = null)
    }

    fun searchPlaces(query: String) {
        viewModelScope.launch {
            _searchResults.value = LocationRoutingService.searchLocations(query)
        }
    }

    fun setVehicleType(vehicleType: VehicleType) {
        _bookingDraft.value = _bookingDraft.value.copy(vehicleType = vehicleType)
        refreshRoute()
    }

    fun setOfferedFare(fareText: String) {
        _bookingDraft.value = _bookingDraft.value.copy(offeredFareNpr = fareText)
    }

    fun setPaymentMethod(method: PaymentMethod) {
        _bookingDraft.value = _bookingDraft.value.copy(paymentMethod = method)
    }

    fun setShareLiveLocation(share: Boolean) {
        _bookingDraft.value = _bookingDraft.value.copy(shareLiveLocation = share)
    }

    fun setNearbyRadiusKm(radiusKm: Double?) {
        _bookingDraft.value = _bookingDraft.value.copy(nearbyRadiusKm = radiusKm)
    }

    fun toggleBookForAnotherPerson(enabled: Boolean) {
        _bookingDraft.value = _bookingDraft.value.copy(bookForAnotherPerson = enabled)
    }

    fun setBookedForDetails(name: String, phone: String) {
        _bookingDraft.value = _bookingDraft.value.copy(bookedForName = name, bookedForPhone = phone)
    }

    fun toggleReturnTrip(enabled: Boolean) {
        _bookingDraft.value = _bookingDraft.value.copy(returnTrip = enabled)
        refreshRoute()
    }

    fun addIntermediateStop(place: PlaceSuggestion): Boolean {
        if (!place.insideMunicipality || !MunicipalityGeofence.isInsideBarabardiya(place.lat, place.lng)) {
            _bookingDraft.value = _bookingDraft.value.copy(
                boundaryWarning = "Stop rejected: Stop location must be inside Barabardiya Municipality."
            )
            return false
        }
        val current = _bookingDraft.value.stops
        if (current.size >= 3) {
            _actionMessage.value = "Maximum 3 intermediate stops allowed."
            return false
        }
        _bookingDraft.value = _bookingDraft.value.copy(stops = current + place)
        refreshRoute()
        return true
    }

    fun removeIntermediateStop(index: Int) {
        val current = _bookingDraft.value.stops.toMutableList()
        if (index in current.indices) {
            current.removeAt(index)
            _bookingDraft.value = _bookingDraft.value.copy(stops = current)
            refreshRoute()
        }
    }

    fun applyPromoCode(codeInput: String, customerRidesCount: Int) {
        val normalized = codeInput.trim().uppercase()
        if (normalized.isBlank()) {
            _bookingDraft.value = _bookingDraft.value.copy(promoCodeInput = "", appliedPromo = null)
            refreshRoute()
            return
        }
        val match = promotions.value.firstOrNull {
            it.active && it.code.equals(normalized, ignoreCase = true)
        }
        if (match == null) {
            _actionMessage.value = "Invalid or inactive promo code."
            return
        }
        if (match.firstRideOnly && customerRidesCount > 0) {
            _actionMessage.value = "Promo ${match.code} is valid for first ride only."
            return
        }
        if (match.usedCount * match.discountNpr >= match.budgetNpr) {
            _actionMessage.value = "Promo campaign budget has been reached."
            return
        }
        _bookingDraft.value = _bookingDraft.value.copy(promoCodeInput = normalized, appliedPromo = match)
        _actionMessage.value = "Promo ${match.code} applied (-NPR ${match.discountNpr.toInt()})"
        refreshRoute()
    }

    fun clearPromo() {
        _bookingDraft.value = _bookingDraft.value.copy(promoCodeInput = "", appliedPromo = null)
        refreshRoute()
    }

    fun rebookFromRide(ride: Ride) {
        _bookingDraft.value = _bookingDraft.value.copy(
            vehicleType = VehicleType.fromRaw(ride.vehicleType),
            pickupPoint = LatLngPoint(ride.pickupLat, ride.pickupLng),
            pickupAddress = ride.pickupAddress,
            dropoffPoint = LatLngPoint(ride.dropoffLat, ride.dropoffLng),
            dropoffAddress = ride.dropoffAddress,
            stops = emptyList(),
            returnTrip = ride.returnTrip,
            boundaryWarning = null
        )
        refreshRoute()
        _actionMessage.value = "Loaded previous route for rebooking"
    }

    fun selectPickupLocation(point: LatLngPoint, addressLabel: String? = null): Boolean {
        if (!MunicipalityGeofence.isInsideBarabardiya(point.lat, point.lng)) {
            _bookingDraft.value = _bookingDraft.value.copy(
                boundaryWarning = "Pickup rejected: Selected location is outside Barabardiya Municipality. Service operates inside Barabardiya Municipality only."
            )
            return false
        }
        val label = addressLabel ?: MunicipalityGeofence.nearestPlaceLabel(point.lat, point.lng)
        _bookingDraft.value = _bookingDraft.value.copy(
            pickupPoint = point,
            pickupAddress = label,
            boundaryWarning = null
        )
        refreshRoute()
        return true
    }

    fun selectDropoffLocation(point: LatLngPoint, addressLabel: String? = null): Boolean {
        if (!MunicipalityGeofence.isInsideBarabardiya(point.lat, point.lng)) {
            _bookingDraft.value = _bookingDraft.value.copy(
                boundaryWarning = "Drop-off rejected: Destination is outside Barabardiya Municipality. Only rides within Barabardiya Municipality are permitted."
            )
            return false
        }
        val label = addressLabel ?: MunicipalityGeofence.nearestPlaceLabel(point.lat, point.lng)
        _bookingDraft.value = _bookingDraft.value.copy(
            dropoffPoint = point,
            dropoffAddress = label,
            boundaryWarning = null
        )
        refreshRoute()
        return true
    }

    fun refreshRoute() {
        val draft = _bookingDraft.value
        val waypoints = buildList {
            add(draft.pickupPoint)
            draft.stops.forEach { add(LatLngPoint(it.lat, it.lng)) }
            add(draft.dropoffPoint)
        }
        viewModelScope.launch {
            _bookingDraft.value = _bookingDraft.value.copy(isCalculatingRoute = true)
            val route = LocationRoutingService.fetchRouteForWaypoints(waypoints, draft.vehicleType)
            val breakdown = MunicipalityGeofence.calculateFareBreakdown(
                distanceKm = route.distanceKm,
                vehicleType = draft.vehicleType,
                stopCount = draft.stops.size,
                returnTrip = draft.returnTrip,
                promoDiscountNpr = draft.appliedPromo?.discountNpr ?: 0.0,
                settings = companySettings.value
            )
            _bookingDraft.value = _bookingDraft.value.copy(
                routeResult = route,
                fareBreakdown = breakdown,
                offeredFareNpr = breakdown.suggestedTotalNpr.toInt().toString(),
                isCalculatingRoute = false
            )
        }
    }

    fun saveCustomerProfile(
        fullName: String,
        phone: String,
        phoneVerified: Boolean,
        wardNumber: Int,
        address: String,
        pinConfigured: Boolean = false,
        soundEnabled: Boolean = true,
        vibrationEnabled: Boolean = true
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.upsertCustomerProfile(
                fullName = fullName,
                email = userEmail,
                phone = phone,
                phoneVerified = phoneVerified,
                wardNumber = wardNumber,
                address = address,
                language = language.value.code,
                pinConfigured = pinConfigured,
                soundEnabled = soundEnabled,
                vibrationEnabled = vibrationEnabled,
                highContrastMode = highContrastMode.value
            )
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) "Customer profile saved"
            else res.exceptionOrNull()?.localizedMessage ?: "Failed to save profile"
        }
    }

    fun saveDriverRegistration(
        fullName: String,
        phone: String,
        phoneVerified: Boolean,
        vehicleType: VehicleType,
        vehicleModel: String,
        vehicleNumber: String,
        licenseNumber: String,
        citizenshipNumber: String,
        wardNumber: Int,
        address: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val gps = _currentGpsPoint.value
            val res = repository.registerOrUpdateDriver(
                fullName = fullName,
                email = userEmail,
                phone = phone,
                phoneVerified = phoneVerified,
                vehicleType = vehicleType,
                vehicleModel = vehicleModel,
                vehicleNumber = vehicleNumber,
                licenseNumber = licenseNumber,
                citizenshipNumber = citizenshipNumber,
                wardNumber = wardNumber,
                address = address,
                lat = gps.lat,
                lng = gps.lng
            )
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) {
                "Driver application submitted for company approval"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to submit driver application"
            }
        }
    }

    fun toggleDriverOnline(goOnline: Boolean, driver: DriverProfile) {
        if (driver.approvalStatus != ApprovalStatus.APPROVED.name) {
            _actionMessage.value = "Only company-approved drivers can go online."
            return
        }
        val gps = _currentGpsPoint.value
        if (goOnline && !MunicipalityGeofence.isInsideBarabardiya(gps.lat, gps.lng)) {
            _actionMessage.value = "Cannot go online outside Barabardiya Municipality."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateDriverAvailability(goOnline, gps.lat, gps.lng)
            if (res.isSuccess && !goOnline && driver.online) {
                repository.updateDriverBreakAndZone(
                    onBreak = false,
                    preferredZone = driver.preferredZone,
                    licenseExpiry = driver.licenseExpiry,
                    maintenanceDueKm = driver.maintenanceDueKm,
                    onlineMinutesDelta = 15L
                )
            }
            _isBusy.value = false
            if (res.isFailure) {
                _actionMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Availability update failed"
            }
        }
    }

    fun updateDriverOperationalSettings(
        onBreak: Boolean,
        preferredZone: String,
        licenseExpiry: String,
        maintenanceDueKm: Long
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateDriverBreakAndZone(
                onBreak = onBreak,
                preferredZone = preferredZone,
                licenseExpiry = licenseExpiry,
                maintenanceDueKm = maintenanceDueKm
            )
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) "Driver duty settings updated"
            else res.exceptionOrNull()?.localizedMessage ?: "Update failed"
        }
    }

    fun submitRideRequest(customer: CustomerProfile?, onCreated: (String) -> Unit) {
        val draft = _bookingDraft.value
        val settings = companySettings.value
        if (!settings.serviceActive || settings.maintenanceMode) {
            _actionMessage.value = if (settings.maintenanceMode) {
                "Platform is currently in scheduled maintenance mode."
            } else {
                "Ride service is temporarily paused by company administrator."
            }
            return
        }
        if (!MunicipalityGeofence.isInsideBarabardiya(draft.pickupPoint.lat, draft.pickupPoint.lng) ||
            !MunicipalityGeofence.isInsideBarabardiya(draft.dropoffPoint.lat, draft.dropoffPoint.lng)
        ) {
            _bookingDraft.value = draft.copy(
                boundaryWarning = "Outside Barabardiya Municipality! Both pickup and drop-off must be inside Barabardiya."
            )
            return
        }
        val minAllowed = settings.minFareNpr.coerceAtLeast(20.0)
        val maxAllowed = settings.maxFareNpr.coerceAtLeast(minAllowed)
        val fare = draft.offeredFareNpr.toDoubleOrNull()
        if (fare == null || fare < minAllowed || fare > maxAllowed) {
            _actionMessage.value = "Fare must be between NPR ${minAllowed.toInt()} and NPR ${maxAllowed.toInt()}."
            return
        }
        val dist = draft.routeResult?.distanceKm
            ?: MunicipalityGeofence.estimateRoadDistanceKm(draft.pickupPoint, draft.dropoffPoint)
        val eta = draft.routeResult?.estimatedMinutes
            ?: MunicipalityGeofence.estimateTravelMinutes(dist, draft.vehicleType)
        val stopsText = if (draft.stops.isEmpty()) null else draft.stops.joinToString(" -> ") { it.name.substringBefore(" (") }

        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createRideRequest(
                customerName = customer?.fullName?.ifBlank { userDisplayName } ?: userDisplayName.ifBlank { "Customer" },
                customerPhone = customer?.phone.orEmpty(),
                vehicleType = draft.vehicleType,
                pickupAddress = draft.pickupAddress,
                pickupLat = draft.pickupPoint.lat,
                pickupLng = draft.pickupPoint.lng,
                dropoffAddress = draft.dropoffAddress,
                dropoffLat = draft.dropoffPoint.lat,
                dropoffLng = draft.dropoffPoint.lng,
                distanceKm = dist,
                estimatedMinutes = eta,
                offeredFareNpr = fare,
                paymentMethod = draft.paymentMethod,
                commissionPercent = settings.commissionPercent,
                shareCustomerLiveLocation = draft.shareLiveLocation,
                bookedForName = if (draft.bookForAnotherPerson) draft.bookedForName else null,
                bookedForPhone = if (draft.bookForAnotherPerson) draft.bookedForPhone else null,
                stopsSummary = stopsText,
                stopCount = draft.stops.size.toLong(),
                returnTrip = draft.returnTrip,
                promoCode = draft.appliedPromo?.code,
                discountNpr = draft.appliedPromo?.discountNpr ?: 0.0,
                suggestedFareNpr = draft.fareBreakdown?.suggestedTotalNpr ?: fare
            )
            draft.appliedPromo?.let { promo ->
                if (res.isSuccess) repository.incrementPromoUsage(promo.id)
            }
            _isBusy.value = false
            res.onSuccess { rideId ->
                _actionMessage.value = "Ride request sent to nearby drivers in Barabardiya"
                onCreated(rideId)
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to create ride request"
            }
        }
    }

    fun driverProposeCounterFare(ride: Ride, driver: DriverProfile, fareText: String) {
        val fare = fareText.toDoubleOrNull()
        if (fare == null || fare < 20.0) {
            _actionMessage.value = "Enter a valid counter fare (NPR)."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val offerRes = repository.driverSubmitOrReviseOffer(ride, driver, fare)
            val legacyRes = repository.driverProposeCounterFare(ride.id, driver, fare)
            _isBusy.value = false
            _actionMessage.value = if (offerRes.isSuccess || legacyRes.isSuccess) {
                "Fare offer NPR ${fare.toInt()} sent to customer"
            } else {
                offerRes.exceptionOrNull()?.localizedMessage ?: "Could not propose fare"
            }
        }
    }

    fun customerReviseOffer(ride: Ride, fareText: String) {
        val fare = fareText.toDoubleOrNull()
        if (fare == null || fare < 20.0) {
            _actionMessage.value = "Enter a valid fare (NPR)."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.customerReviseRideOffer(ride, fare)
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) "Offer revised to NPR ${fare.toInt()}"
            else res.exceptionOrNull()?.localizedMessage ?: "Could not revise offer"
        }
    }

    fun customerAcceptDriverOffer(ride: Ride, offer: FareOffer) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.customerAcceptDriverOffer(
                ride = ride,
                offer = offer,
                allOffers = watchedRideOffers.value,
                commissionPercent = companySettings.value.commissionPercent
            )
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) {
                "Agreed & locked fare NPR ${offer.proposedFareNpr.toInt()} with ${offer.driverName}!"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Could not accept offer"
            }
        }
    }

    fun driverAcceptRide(ride: Ride, driver: DriverProfile) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.driverClaimRideAtomic(
                rideId = ride.id,
                driver = driver,
                commissionPercent = companySettings.value.commissionPercent,
                customerId = ride.customerId
            )
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) "Ride claimed & fare locked! Navigate to pickup."
            else res.exceptionOrNull()?.localizedMessage ?: "Ride already claimed or unavailable"
        }
    }

    fun customerRespondToCounterOffer(ride: Ride, accept: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.customerRespondToCounterOffer(
                ride = ride,
                accept = accept,
                commissionPercent = companySettings.value.commissionPercent
            )
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) {
                if (accept) "Driver fare accepted! Driver is on the way." else "Counter-offer declined."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to update counter-offer"
            }
        }
    }

    fun expireRideIfNeeded(ride: Ride) {
        val now = System.currentTimeMillis()
        if (ride.status in listOf(RideStatus.REQUESTED.name, RideStatus.COUNTER_OFFERED.name) &&
            ride.expiresAtEpochMs > 0L && now > ride.expiresAtEpochMs
        ) {
            viewModelScope.launch {
                repository.markRideExpired(ride.id)
            }
        }
    }

    fun advanceRideStatus(ride: Ride, nextStatus: RideStatus) {
        val gps = _currentGpsPoint.value
        val stepPoint = when (nextStatus) {
            RideStatus.ARRIVING -> LatLngPoint(ride.pickupLat, ride.pickupLng)
            RideStatus.IN_PROGRESS -> LatLngPoint(
                (ride.pickupLat + ride.dropoffLat) / 2.0,
                (ride.pickupLng + ride.dropoffLng) / 2.0
            )
            RideStatus.COMPLETED -> LatLngPoint(ride.dropoffLat, ride.dropoffLng)
            else -> gps
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateRideProgress(
                rideId = ride.id,
                newStatus = nextStatus,
                driverLat = stepPoint.lat,
                driverLng = stepPoint.lng,
                markPaid = nextStatus == RideStatus.COMPLETED && ride.paymentMethod == PaymentMethod.CASH.name
            )
            if (res.isSuccess && nextStatus == RideStatus.ARRIVING) {
                repository.sendNotification(
                    targetUserId = ride.customerId,
                    role = "CUSTOMER",
                    title = "Driver Arrived at Pickup",
                    body = "${ride.driverName ?: "Your driver"} has arrived at ${ride.pickupAddress}.",
                    type = "DRIVER_ARRIVED",
                    rideId = ride.id
                )
            }
            _isBusy.value = false
            if (res.isFailure) {
                _actionMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Status update failed"
            }
        }
    }

    fun toggleCustomerRideLiveShare(ride: Ride, share: Boolean) {
        val pt = _currentGpsPoint.value
        viewModelScope.launch {
            repository.updateCustomerRideLiveLocation(ride.id, share, pt.lat, pt.lng)
        }
    }

    fun confirmRidePayment(ride: Ride, method: PaymentMethod, referenceCode: String = "") {
        viewModelScope.launch {
            _isBusy.value = true
            val res = when (method) {
                PaymentMethod.CASH -> repository.updateRidePaymentMethod(ride.id, method, markPaid = true)
                PaymentMethod.WALLET -> repository.payRideWithWalletAtomic(ride)
                PaymentMethod.ESEWA, PaymentMethod.KHALTI ->
                    repository.submitRideDigitalPaymentVerification(ride, method, referenceCode)
            }
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) {
                when (method) {
                    PaymentMethod.WALLET -> "Paid NPR ${ride.finalFareNpr.toInt()} via Wallet"
                    PaymentMethod.CASH -> "Cash payment recorded"
                    else -> "${method.displayName} reference submitted for verification"
                }
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Payment update failed"
            }
        }
    }

    fun sendInRideChat(rideId: String, senderRole: String, text: String) {
        viewModelScope.launch {
            val res = repository.sendChatMessage(
                rideId = rideId,
                senderRole = senderRole,
                senderName = userDisplayName.ifBlank { senderRole },
                text = text
            )
            if (res.isFailure) {
                _actionMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Message failed"
            }
        }
    }

    fun requestWalletTopUpOrRefund(
        requestType: String,
        amountText: String,
        provider: String,
        accountDetails: String,
        rideId: String? = null
    ) {
        val amt = amountText.toDoubleOrNull()
        if (amt == null || amt < 10.0) {
            _actionMessage.value = "Enter a valid amount (minimum NPR 10)."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitPayoutOrRefundRequest(
                userName = userDisplayName.ifBlank { userEmail },
                requestType = requestType,
                amountNpr = amt,
                provider = provider,
                accountDetails = accountDetails,
                rideId = rideId
            )
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) "Request submitted for admin processing"
            else res.exceptionOrNull()?.localizedMessage ?: "Request failed"
        }
    }

    fun saveFavoritePlace(label: String, category: String, place: PlaceSuggestion) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveFavoritePlace(label, category, place.address, place.lat, place.lng)
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) "Saved $label"
            else res.exceptionOrNull()?.localizedMessage ?: "Could not save place"
        }
    }

    fun deleteSavedPlace(placeId: String) {
        viewModelScope.launch { repository.deleteSavedPlace(placeId) }
    }

    fun addFamilyMember(name: String, phone: String, relation: String, trustedEmergency: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addPassengerProfile(name, phone, relation, trustedEmergency)
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) "Passenger profile added"
            else res.exceptionOrNull()?.localizedMessage ?: "Failed to add profile"
        }
    }

    fun deleteFamilyMember(profileId: String) {
        viewModelScope.launch { repository.deletePassengerProfile(profileId) }
    }

    fun scheduleRide(dateTime: String, recurringRule: String) {
        val draft = _bookingDraft.value
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createScheduledRide(
                vehicleType = draft.vehicleType.label,
                pickupAddress = draft.pickupAddress,
                pickupLat = draft.pickupPoint.lat,
                pickupLng = draft.pickupPoint.lng,
                dropoffAddress = draft.dropoffAddress,
                dropoffLat = draft.dropoffPoint.lat,
                dropoffLng = draft.dropoffPoint.lng,
                scheduledDateTime = dateTime,
                recurringRule = recurringRule
            )
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) "Scheduled ride saved ($recurringRule)"
            else res.exceptionOrNull()?.localizedMessage ?: "Scheduling failed"
        }
    }

    fun cancelScheduledRide(id: String) {
        viewModelScope.launch { repository.cancelScheduledRide(id) }
    }

    fun submitLostAndFound(itemTitle: String, description: String, contactPhone: String, rideId: String? = null) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitLostAndFound(
                userName = userDisplayName.ifBlank { "Customer" },
                rideId = rideId,
                itemTitle = itemTitle,
                description = description,
                contactPhone = contactPhone
            )
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) "Lost & Found report submitted"
            else res.exceptionOrNull()?.localizedMessage ?: "Failed to submit report"
        }
    }

    fun requestAccountDeletion() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.requestCustomerAccountDeletion()
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) "Account deletion request submitted to Admin."
            else res.exceptionOrNull()?.localizedMessage ?: "Request failed"
        }
    }

    fun cancelRide(ride: Ride, reason: String, cancelledBy: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.cancelRide(ride.id, reason, cancelledBy)
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) "Ride cancelled"
            else res.exceptionOrNull()?.localizedMessage ?: "Could not cancel ride"
        }
    }

    fun rateDriver(rideId: String, rating: Int, review: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitCustomerRatingForDriver(rideId, rating, review)
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) "Thank you for rating your ride!"
            else res.exceptionOrNull()?.localizedMessage ?: "Rating failed"
        }
    }

    fun rateCustomer(rideId: String, rating: Int, review: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitDriverRatingForCustomer(rideId, rating, review)
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) "Customer rating submitted"
            else res.exceptionOrNull()?.localizedMessage ?: "Rating failed"
        }
    }

    fun triggerEmergencySos(ride: Ride?, role: String) {
        viewModelScope.launch {
            val gps = _currentGpsPoint.value
            val rideLabel = ride?.rideCode ?: "No active ride"
            val res = repository.submitComplaint(
                userRole = role,
                userName = userDisplayName.ifBlank { "User" },
                rideId = ride?.id,
                subject = "EMERGENCY SOS ALERT ($rideLabel)",
                description = "SOS triggered at coordinates (${gps.lat}, ${gps.lng}) inside Barabardiya Municipality."
            )
            repository.sendNotification(
                targetUserId = currentUserId,
                role = role,
                title = "SOS Alert Recorded",
                body = "Emergency alert logged for $rideLabel. Contact local police (100) if in immediate danger.",
                type = "SAFETY",
                rideId = ride?.id
            )
            _actionMessage.value = if (res.isSuccess) {
                "SOS Alert logged & sent to BARBARDIYA PATHAO safety team!"
            } else {
                "SOS trigger failed"
            }
        }
    }

    fun submitSupportComplaint(role: String, subject: String, description: String, rideId: String? = null) {
        if (subject.isBlank() || description.isBlank()) {
            _actionMessage.value = "Please enter subject and description."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitComplaint(role, userDisplayName, rideId, subject, description)
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) "Support ticket submitted"
            else res.exceptionOrNull()?.localizedMessage ?: "Failed to submit"
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repository.markNotificationRead(id) }
    }

    // --- ADMIN ACTIONS ---
    fun adminApproveDriver(driverId: String, approve: Boolean, reason: String? = null) {
        viewModelScope.launch {
            _isBusy.value = true
            val status = if (approve) ApprovalStatus.APPROVED else ApprovalStatus.REJECTED
            val res = repository.adminSetDriverApproval(driverId, status, reason)
            if (res.isSuccess) {
                repository.recordAdminAudit(
                    userEmail,
                    if (approve) "APPROVE_DRIVER" else "REJECT_DRIVER",
                    "Driver $driverId -> ${status.name} ${reason.orEmpty()}"
                )
            }
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) {
                if (approve) "Driver approved" else "Driver rejected"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Action failed"
            }
        }
    }

    fun adminSuspendOrReactivateDriver(driver: DriverProfile) {
        val next = if (driver.approvalStatus == ApprovalStatus.SUSPENDED.name) ApprovalStatus.APPROVED else ApprovalStatus.SUSPENDED
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminSetDriverApproval(driver.userId, next, "Admin toggle")
            if (res.isSuccess) {
                repository.recordAdminAudit(userEmail, "DRIVER_STATUS_CHANGE", "${driver.fullName} -> ${next.name}")
            }
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) "Driver status set to ${next.name}"
            else res.exceptionOrNull()?.localizedMessage ?: "Action failed"
        }
    }

    fun adminToggleCustomerStatus(customer: CustomerProfile) {
        val next = if (customer.accountStatus == "ACTIVE") "SUSPENDED" else "ACTIVE"
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminSetCustomerStatus(customer.userId, next)
            if (res.isSuccess) {
                repository.recordAdminAudit(userEmail, "CUSTOMER_STATUS_CHANGE", "${customer.fullName} -> $next")
            }
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) "Customer status set to $next"
            else res.exceptionOrNull()?.localizedMessage ?: "Action failed"
        }
    }

    fun adminSaveSettings(updated: CompanySettings) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveCompanySettings(updated)
            if (res.isSuccess) {
                repository.recordAdminAudit(
                    userEmail,
                    "UPDATE_SETTINGS",
                    "ServiceActive=${updated.serviceActive}, Maintenance=${updated.maintenanceMode}, Comm=${updated.commissionPercent}%"
                )
            }
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) "Company settings updated"
            else res.exceptionOrNull()?.localizedMessage ?: "Failed to update settings"
        }
    }

    fun adminResolveComplaint(complaintId: String, status: String, note: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminResolveComplaint(complaintId, status, note)
            if (res.isSuccess) {
                repository.recordAdminAudit(userEmail, "RESOLVE_COMPLAINT", "Complaint $complaintId -> $status")
            }
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) "Complaint updated"
            else res.exceptionOrNull()?.localizedMessage ?: "Failed to update complaint"
        }
    }

    fun adminBroadcastNotification(targetUserId: String, role: String, title: String, body: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.sendNotification(targetUserId, role, title, body, "SYSTEM")
            if (res.isSuccess) {
                repository.recordAdminAudit(userEmail, "BROADCAST_ANNOUNCEMENT", "$role: $title")
            }
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) "Announcement sent"
            else res.exceptionOrNull()?.localizedMessage ?: "Failed to send announcement"
        }
    }

    fun adminAddOrUpdateAdmin(uid: String, email: String, name: String, role: String, permissions: List<String>, active: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminAddOrUpdateAdminUser(uid, email, name, role, permissions, active)
            if (res.isSuccess) {
                repository.recordAdminAudit(userEmail, "MANAGE_ADMIN_ROLE", "$email -> $role (active=$active)")
            }
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) "Admin account saved"
            else res.exceptionOrNull()?.localizedMessage ?: "Failed to update admin"
        }
    }

    fun adminProcessPayout(req: PayoutOrRefundRequest, approve: Boolean, note: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminProcessPayoutOrRefund(req, approve, note)
            if (res.isSuccess) {
                repository.recordAdminAudit(userEmail, "PROCESS_${req.requestType}", "${req.userName} NPR ${req.amountNpr.toInt()} -> $approve")
            }
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) "Request ${if (approve) "approved" else "rejected"}"
            else res.exceptionOrNull()?.localizedMessage ?: "Failed to process request"
        }
    }

    fun adminResolveLostFound(reportId: String, status: String, note: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminResolveLostAndFound(reportId, status, note)
            if (res.isSuccess) {
                repository.recordAdminAudit(userEmail, "RESOLVE_LOST_FOUND", "$reportId -> $status")
            }
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) "Lost & Found updated"
            else res.exceptionOrNull()?.localizedMessage ?: "Update failed"
        }
    }

    fun adminCreatePromo(code: String, title: String, discountText: String, budgetText: String, expiry: String, firstOnly: Boolean) {
        val disc = discountText.toDoubleOrNull() ?: 25.0
        val bud = budgetText.toDoubleOrNull() ?: 5000.0
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminCreatePromotion(code, title, disc, bud, expiry, firstOnly)
            if (res.isSuccess) {
                repository.recordAdminAudit(userEmail, "CREATE_PROMO", "Promo $code (NPR $disc, budget $bud)")
            }
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) "Promo $code launched"
            else res.exceptionOrNull()?.localizedMessage ?: "Promo creation failed"
        }
    }

    fun adminTogglePromo(promoId: String, active: Boolean) {
        viewModelScope.launch {
            repository.adminTogglePromotion(promoId, active)
            repository.recordAdminAudit(userEmail, "TOGGLE_PROMO", "$promoId -> active=$active")
        }
    }

    fun adminAddExpense(title: String, category: String, amountText: String) {
        val amt = amountText.toDoubleOrNull()
        if (title.isBlank() || amt == null || amt <= 0.0) {
            _actionMessage.value = "Enter valid expense title and amount."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminAddExpense(title, category, amt, userEmail)
            if (res.isSuccess) {
                repository.recordAdminAudit(userEmail, "ADD_EXPENSE", "$title ($category) NPR ${amt.toInt()}")
            }
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) "Expense recorded"
            else res.exceptionOrNull()?.localizedMessage ?: "Expense record failed"
        }
    }

    fun adminVerifyRidePayment(ride: Ride) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminCreditDriverBonusOrVerifyPayment(ride = ride)
            if (res.isSuccess) {
                repository.recordAdminAudit(userEmail, "VERIFY_DIGITAL_PAYMENT", "${ride.rideCode} (${ride.paymentMethod}) verified")
            }
            _isBusy.value = false
            _actionMessage.value = if (res.isSuccess) "Payment marked PAID for ${ride.rideCode}"
            else res.exceptionOrNull()?.localizedMessage ?: "Verification failed"
        }
    }

    fun adminNotifyAudit(action: String, details: String) {
        viewModelScope.launch {
            repository.recordAdminAudit(userEmail, action, details)
        }
    }
}
