package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppStrings
import com.example.data.firebase.AuthHelper
import com.example.data.firebase.BarbardiyaRepository
import com.example.data.location.LocationProvider
import com.example.data.location.PreferencesManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Surface
import com.example.data.model.AdminAuditLog
import com.example.data.model.AdminUser
import com.example.data.model.CompanyExpense
import com.example.data.model.DriverProfile
import com.example.data.model.LostAndFound
import com.example.data.model.PaymentMethod
import com.example.data.model.PayoutOrRefundRequest
import com.example.data.model.PromotionCampaign
import com.example.data.model.Ride
import com.example.data.model.RideStatus
import com.example.data.model.UiState
import com.example.data.model.UserPortal
import com.example.data.model.VehicleType
import com.example.ui.components.SosConfirmDialog
import com.example.ui.components.dialPhone
import com.example.ui.screens.AccountSecurityScreen
import com.example.ui.screens.AdminConsoleRootScreen
import com.example.ui.screens.AdminUnauthorizedScreen
import com.example.ui.screens.CustomerActiveRideScreen
import com.example.ui.screens.CustomerHistoryScreen
import com.example.ui.screens.CustomerHomeScreen
import com.example.ui.screens.CustomerLiveMapScreen
import com.example.ui.screens.CustomerLocationPickerScreen
import com.example.ui.screens.CustomerPlannerHubScreen
import com.example.ui.screens.CustomerProfileAndSettingsScreen
import com.example.ui.screens.CustomerRideBookingScreen
import com.example.ui.screens.CustomerWalletAndPaymentsScreen
import com.example.ui.screens.DriverActiveRideScreen
import com.example.ui.screens.DriverDashboardScreen
import com.example.ui.screens.DriverEarningsAndHistoryScreen
import com.example.ui.screens.DriverHeatmapAndZoneScreen
import com.example.ui.screens.DriverOnboardingScreen
import com.example.ui.screens.DriverOperationsAndWalletScreen
import com.example.ui.screens.DriverProfileAndSettingsScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.WelcomeAuthScreen
import com.example.ui.theme.BarbardiyaPathaoTheme
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private object AppRoutes {
    const val CUSTOMER_HOME = "customer_home"
    const val CUSTOMER_LIVE_MAP = "customer_live_map"
    const val CUSTOMER_LOCATION_PICKER = "customer_location_picker/{isPickup}"
    const val CUSTOMER_BOOKING = "customer_booking/{vehicleType}"
    const val CUSTOMER_ACTIVE_RIDE = "customer_active_ride/{rideId}"
    const val CUSTOMER_HISTORY = "customer_history"
    const val CUSTOMER_NOTIFICATIONS = "customer_notifications"
    const val CUSTOMER_PROFILE = "customer_profile"
    const val CUSTOMER_WALLET = "customer_wallet"
    const val CUSTOMER_PLANNER = "customer_planner"
    const val ACCOUNT_SECURITY = "account_security"

    const val DRIVER_DASHBOARD = "driver_dashboard"
    const val DRIVER_EARNINGS = "driver_earnings"
    const val DRIVER_PROFILE = "driver_profile"
    const val DRIVER_ACTIVE_RIDE = "driver_active_ride/{rideId}"
    const val DRIVER_NOTIFICATIONS = "driver_notifications"
    const val DRIVER_HEATMAP = "driver_heatmap"
    const val DRIVER_OPERATIONS = "driver_operations"

    fun locationPicker(isPickup: Boolean) = "customer_location_picker/$isPickup"
    fun booking(vehicleType: VehicleType) = "customer_booking/${vehicleType.name}"
    fun customerActiveRide(rideId: String) = "customer_active_ride/$rideId"
    fun driverActiveRide(rideId: String) = "driver_active_ride/$rideId"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BarbardiyaPathaoRoot()
        }
    }
}

@Composable
fun BarbardiyaPathaoRoot() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val prefsManager = remember { PreferencesManager(appContext) }

    var splashFinished by rememberSaveable { mutableStateOf(false) }
    var selectedPortal by rememberSaveable { mutableStateOf(UserPortal.CUSTOMER) }
    var autoSignInAttempted by rememberSaveable { mutableStateOf(false) }

    val authUser by AuthHelper.authStateFlow().collectAsStateWithLifecycle(
        initialValue = Firebase.auth.currentUser
    )
    val language by prefsManager.languageFlow.collectAsStateWithLifecycle(
        initialValue = AppLanguage.EN
    )
    val highContrast by prefsManager.highContrastFlow.collectAsStateWithLifecycle(
        initialValue = false
    )

    BarbardiyaPathaoTheme(highContrast = highContrast) {
        if (!splashFinished) {
            SplashScreen(onFinished = { splashFinished = true })
            return@BarbardiyaPathaoTheme
        }

        val user = authUser
        if (user == null) {
            LaunchedEffect(Unit) {
                if (!autoSignInAttempted) {
                    autoSignInAttempted = true
                    AuthHelper.attemptAutoSignIn(
                        context = context,
                        credentialManager = credentialManager,
                        scope = scope,
                        onAuthSuccess = {},
                        onUnauthenticated = {}
                    )
                }
            }
            WelcomeAuthScreen(
                selectedPortal = selectedPortal,
                onPortalSelected = { selectedPortal = it },
                language = language,
                onToggleLanguage = {
                    scope.launch {
                        val next = if (language == AppLanguage.EN) AppLanguage.NE else AppLanguage.EN
                        prefsManager.setLanguage(next)
                    }
                },
                onAuthSuccess = {}
            )
            return@BarbardiyaPathaoTheme
        }

        // Re-create ViewModel cleanly per authenticated Google user UID
        key(user.uid) {
            val vm: MainViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val db = FirebaseFirestore.getInstance(
                            appContext.getString(R.string.firestore_database_id)
                        )
                        MainViewModel(
                            repository = BarbardiyaRepository(db),
                            locationProvider = LocationProvider(appContext),
                            prefsManager = prefsManager,
                            currentUserId = user.uid,
                            userEmail = user.email.orEmpty(),
                            userDisplayName = user.displayName.orEmpty(),
                            emailVerified = user.isEmailVerified,
                            initialPortal = selectedPortal
                        )
                    }
                }
            )

            AuthenticatedBarbardiyaShell(
                vm = vm,
                onSignOutComplete = {
                    autoSignInAttempted = true
                    AuthHelper.signOut(credentialManager, scope)
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedBarbardiyaShell(
    vm: MainViewModel,
    onSignOutComplete: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    // Request runtime location & notifications permissions cleanly
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val fineGranted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted || coarseGranted) {
            vm.startGpsTrackingIfPermitted()
        }
    }

    LaunchedEffect(Unit) {
        val perms = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        permissionLauncher.launch(perms)
    }

    val activePortal by vm.activePortal.collectAsStateWithLifecycle()
    val isAdminVerified by vm.isAdminVerified.collectAsStateWithLifecycle()
    val language by vm.language.collectAsStateWithLifecycle()
    val actionMessage by vm.actionMessage.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val currentGps by vm.currentGpsPoint.collectAsStateWithLifecycle()
    val gpsInside by vm.gpsInsideMunicipality.collectAsStateWithLifecycle()
    val bookingDraft by vm.bookingDraft.collectAsStateWithLifecycle()
    val searchResults by vm.searchResults.collectAsStateWithLifecycle()
    val companySettings by vm.companySettings.collectAsStateWithLifecycle()

    val customerState by vm.customerProfile.collectAsStateWithLifecycle()
    val driverState by vm.driverProfile.collectAsStateWithLifecycle()
    val nearbyDriversState by vm.nearbyDrivers.collectAsStateWithLifecycle()
    val customerRidesState by vm.customerRides.collectAsStateWithLifecycle()
    val driverRidesState by vm.driverRides.collectAsStateWithLifecycle()
    val openRequestsState by vm.openRideRequests.collectAsStateWithLifecycle()
    val notificationsState by vm.notifications.collectAsStateWithLifecycle()
    val myComplaintsState by vm.myComplaints.collectAsStateWithLifecycle()

    val adminCustomersState by vm.adminCustomers.collectAsStateWithLifecycle()
    val adminDriversState by vm.adminDrivers.collectAsStateWithLifecycle()
    val adminRidesState by vm.adminRides.collectAsStateWithLifecycle()
    val adminComplaintsState by vm.adminComplaints.collectAsStateWithLifecycle()
    val adminUsers by vm.adminUsers.collectAsStateWithLifecycle()
    val adminPayouts by vm.adminPayouts.collectAsStateWithLifecycle()
    val adminLostFound by vm.adminLostFound.collectAsStateWithLifecycle()
    val adminAuditLogs by vm.adminAuditLogs.collectAsStateWithLifecycle()
    val adminExpenses by vm.adminExpenses.collectAsStateWithLifecycle()
    val promotions by vm.promotions.collectAsStateWithLifecycle()

    val customerProfile = (customerState as? UiState.Success)?.data
    val driverProfile = (driverState as? UiState.Success)?.data
    val nearbyDrivers = (nearbyDriversState as? UiState.Success)?.data.orEmpty()
    val customerRides = (customerRidesState as? UiState.Success)?.data.orEmpty()
    val driverRides = (driverRidesState as? UiState.Success)?.data.orEmpty()
    val openRequests = (openRequestsState as? UiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val myComplaints = (myComplaintsState as? UiState.Success)?.data.orEmpty()
    val unreadCount = notifications.count { !it.read }

    var showSosDialog by remember { mutableStateOf(false) }

    LaunchedEffect(actionMessage) {
        actionMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.clearMessage()
        }
    }

    val activeCustomerRide = remember(customerRides) {
        customerRides.firstOrNull {
            it.status !in listOf(RideStatus.COMPLETED.name, RideStatus.CANCELLED.name, RideStatus.EXPIRED.name)
        }
    }
    val activeDriverRide = remember(driverRides) {
        driverRides.firstOrNull {
            it.status !in listOf(RideStatus.COMPLETED.name, RideStatus.CANCELLED.name, RideStatus.EXPIRED.name)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { outerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPadding)
        ) {
            if ((companySettings.maintenanceMode || !companySettings.serviceActive) && activePortal != UserPortal.ADMIN) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (companySettings.maintenanceMode)
                            "Platform Maintenance Mode: New bookings are temporarily paused (${companySettings.operatingHours})."
                        else
                            "Barabardiya service is currently paused by Company Admin.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (activePortal) {
                    UserPortal.CUSTOMER -> {
                        CustomerPortalFlow(
                            vm = vm,
                            customerProfile = customerProfile,
                            nearbyDriversState = nearbyDriversState,
                            nearbyDrivers = nearbyDrivers,
                            customerRides = customerRides,
                            activeRide = activeCustomerRide,
                            notifications = notifications,
                            unreadCount = unreadCount,
                            complaints = myComplaints,
                            bookingDraft = bookingDraft,
                            searchResults = searchResults,
                            companySettings = companySettings,
                            currentGps = currentGps,
                            isBusy = isBusy,
                            isAdminVerified = isAdminVerified,
                            language = language,
                            onOpenSos = { showSosDialog = true },
                            onSignOut = onSignOutComplete
                        )
                    }

                    UserPortal.DRIVER -> {
                        BackHandler {
                            vm.switchPortal(UserPortal.CUSTOMER)
                        }
                        DriverPortalFlow(
                            vm = vm,
                            driverState = driverState,
                            driverProfile = driverProfile,
                            driverRides = driverRides,
                            activeRide = activeDriverRide,
                            openRequests = openRequests,
                            notifications = notifications,
                            unreadCount = unreadCount,
                            complaints = myComplaints,
                            currentGps = currentGps,
                            gpsInside = gpsInside,
                            isBusy = isBusy,
                            language = language,
                            onOpenSos = { showSosDialog = true },
                            onSignOut = onSignOutComplete
                        )
                    }

                    UserPortal.ADMIN -> {
                        BackHandler {
                            vm.switchPortal(UserPortal.CUSTOMER)
                        }
                        if (!isAdminVerified) {
                            AdminUnauthorizedScreen(
                                userEmail = vm.userEmail,
                                onSwitchToCustomer = { vm.switchPortal(UserPortal.CUSTOMER) },
                                onSignOut = onSignOutComplete
                            )
                        } else {
                            AdminConsoleRootScreen(
                                userEmail = vm.userEmail,
                                customers = (adminCustomersState as? UiState.Success)?.data.orEmpty(),
                                drivers = (adminDriversState as? UiState.Success)?.data.orEmpty(),
                                liveDrivers = nearbyDrivers,
                                rides = (adminRidesState as? UiState.Success)?.data.orEmpty(),
                                complaints = (adminComplaintsState as? UiState.Success)?.data.orEmpty(),
                                settings = companySettings,
                                language = language,
                                adminUsers = adminUsers,
                                payouts = adminPayouts,
                                lostAndFound = adminLostFound,
                                auditLogs = adminAuditLogs,
                                expenses = adminExpenses,
                                promotions = promotions,
                                onApproveDriver = { id, approve, reason ->
                                    vm.adminApproveDriver(id, approve, reason)
                                },
                                onSuspendDriver = { driver ->
                                    vm.adminSuspendOrReactivateDriver(driver)
                                },
                                onToggleCustomerStatus = { c ->
                                    vm.adminToggleCustomerStatus(c)
                                },
                                onSaveSettings = { updated ->
                                    vm.adminSaveSettings(updated)
                                },
                                onResolveComplaint = { id, status, note ->
                                    vm.adminResolveComplaint(id, status, note)
                                },
                                onBroadcastNotification = { uid, role, title, body ->
                                    vm.adminBroadcastNotification(uid, role, title, body)
                                },
                                onVerifyRidePayment = { ride ->
                                    vm.adminVerifyRidePayment(ride)
                                },
                                onProcessPayout = { req, approve, note ->
                                    vm.adminProcessPayout(req, approve, note)
                                },
                                onResolveLostFound = { id, status, note ->
                                    vm.adminResolveLostFound(id, status, note)
                                },
                                onCreatePromo = { code, title, disc, bud, exp, firstOnly ->
                                    vm.adminCreatePromo(code, title, disc, bud, exp, firstOnly)
                                },
                                onTogglePromo = { promoId, active ->
                                    vm.adminTogglePromo(promoId, active)
                                },
                                onAddExpense = { title, cat, amt ->
                                    vm.adminAddExpense(title, cat, amt)
                                },
                                onSaveAdminUser = { uid, email, name, role, perms, active ->
                                    vm.adminAddOrUpdateAdmin(uid, email, name, role, perms, active)
                                },
                                onRecordAudit = { action, details ->
                                    vm.adminNotifyAudit(action, details)
                                },
                                onSwitchToCustomer = { vm.switchPortal(UserPortal.CUSTOMER) },
                                onSignOut = onSignOutComplete
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSosDialog) {
        val currentRide = if (activePortal == UserPortal.DRIVER) activeDriverRide else activeCustomerRide
        SosConfirmDialog(
            onConfirmSos = {
                showSosDialog = false
                vm.triggerEmergencySos(currentRide, activePortal.name)
            },
            onCallPolice = {
                showSosDialog = false
                dialPhone(context, "100")
            },
            onDismiss = { showSosDialog = false }
        )
    }
}

@Composable
private fun CustomerPortalFlow(
    vm: MainViewModel,
    customerProfile: com.example.data.model.CustomerProfile?,
    nearbyDriversState: UiState<List<com.example.data.model.DriverPresence>>,
    nearbyDrivers: List<com.example.data.model.DriverPresence>,
    customerRides: List<Ride>,
    activeRide: Ride?,
    notifications: List<com.example.data.model.AppNotification>,
    unreadCount: Int,
    complaints: List<com.example.data.model.Complaint>,
    bookingDraft: com.example.ui.viewmodel.BookingDraftState,
    searchResults: List<com.example.data.model.PlaceSuggestion>,
    companySettings: com.example.data.model.CompanySettings,
    currentGps: com.example.data.model.LatLngPoint,
    isBusy: Boolean,
    isAdminVerified: Boolean,
    language: AppLanguage,
    onOpenSos: () -> Unit,
    onSignOut: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val strings = AppStrings.forLanguage(language)

    val topLevelRoutes = setOf(
        AppRoutes.CUSTOMER_HOME,
        AppRoutes.CUSTOMER_HISTORY,
        AppRoutes.CUSTOMER_PROFILE
    )

    val wallet by vm.myWallet.collectAsStateWithLifecycle()
    val walletTransactions by vm.myWalletTransactions.collectAsStateWithLifecycle()
    val payoutRequests by vm.myPayoutRequests.collectAsStateWithLifecycle()
    val savedPlaces by vm.savedPlaces.collectAsStateWithLifecycle()
    val familyProfiles by vm.passengerProfiles.collectAsStateWithLifecycle()
    val scheduledRides by vm.scheduledRides.collectAsStateWithLifecycle()
    val lostAndFound by vm.myLostAndFound.collectAsStateWithLifecycle()
    val promotions by vm.promotions.collectAsStateWithLifecycle()
    val highContrastMode by vm.highContrastMode.collectAsStateWithLifecycle()
    val watchedOffers by vm.watchedRideOffers.collectAsStateWithLifecycle()
    val watchedChat by vm.watchedChatMessages.collectAsStateWithLifecycle()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (currentRoute in topLevelRoutes) {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentRoute == AppRoutes.CUSTOMER_HOME,
                        onClick = {
                            navController.navigate(AppRoutes.CUSTOMER_HOME) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Filled.Home, contentDescription = strings.home) },
                        label = { Text(strings.home) },
                        modifier = Modifier.testTag("nav_customer_home")
                    )
                    NavigationBarItem(
                        selected = currentRoute == AppRoutes.CUSTOMER_HISTORY,
                        onClick = {
                            navController.navigate(AppRoutes.CUSTOMER_HISTORY) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Filled.History, contentDescription = strings.rideHistory) },
                        label = { Text(strings.rideHistory) },
                        modifier = Modifier.testTag("nav_customer_history")
                    )
                    NavigationBarItem(
                        selected = currentRoute == AppRoutes.CUSTOMER_PROFILE,
                        onClick = {
                            navController.navigate(AppRoutes.CUSTOMER_PROFILE) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Filled.Person, contentDescription = strings.profile) },
                        label = { Text(strings.profile) },
                        modifier = Modifier.testTag("nav_customer_profile")
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AppRoutes.CUSTOMER_HOME,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(AppRoutes.CUSTOMER_HOME) {
                CustomerHomeScreen(
                    customer = customerProfile,
                    nearbyDriversState = nearbyDriversState,
                    activeRide = activeRide,
                    draft = bookingDraft,
                    language = language,
                    unreadNotifications = unreadCount,
                    onToggleLanguage = {
                        vm.setLanguage(if (language == AppLanguage.EN) AppLanguage.NE else AppLanguage.EN)
                    },
                    onOpenNotifications = { navController.navigate(AppRoutes.CUSTOMER_NOTIFICATIONS) },
                    onOpenLiveMap = { navController.navigate(AppRoutes.CUSTOMER_LIVE_MAP) },
                    onOpenLocationPicker = { isPickup ->
                        navController.navigate(AppRoutes.locationPicker(isPickup))
                    },
                    onBookBike = {
                        vm.setVehicleType(VehicleType.BIKE)
                        navController.navigate(AppRoutes.booking(VehicleType.BIKE))
                    },
                    onBookAuto = {
                        vm.setVehicleType(VehicleType.AUTO)
                        navController.navigate(AppRoutes.booking(VehicleType.AUTO))
                    },
                    onResumeActiveRide = {
                        activeRide?.let { navController.navigate(AppRoutes.customerActiveRide(it.id)) }
                    },
                    onSelectQuickDestination = { place ->
                        vm.selectDropoffLocation(
                            com.example.data.model.LatLngPoint(place.lat, place.lng),
                            place.name
                        )
                        navController.navigate(AppRoutes.booking(bookingDraft.vehicleType))
                    },
                    onOpenWallet = { navController.navigate(AppRoutes.CUSTOMER_WALLET) },
                    onOpenPlanner = { navController.navigate(AppRoutes.CUSTOMER_PLANNER) },
                    onSosClick = onOpenSos
                )
            }

            composable(AppRoutes.CUSTOMER_LIVE_MAP) {
                CustomerLiveMapScreen(
                    nearbyDrivers = nearbyDrivers,
                    draft = bookingDraft,
                    currentGps = currentGps,
                    language = language,
                    onBack = { navController.popBackStack() },
                    onPickPickup = { navController.navigate(AppRoutes.locationPicker(true)) },
                    onPickDropoff = { navController.navigate(AppRoutes.locationPicker(false)) },
                    onBookRide = { type ->
                        vm.setVehicleType(type)
                        navController.navigate(AppRoutes.booking(type))
                    },
                    onRadiusSelected = { vm.setNearbyRadiusKm(it) }
                )
            }

            composable(
                route = AppRoutes.CUSTOMER_LOCATION_PICKER,
                arguments = listOf(navArgument("isPickup") { type = NavType.BoolType })
            ) { entry ->
                val isPickup = entry.arguments?.getBoolean("isPickup") ?: true
                CustomerLocationPickerScreen(
                    selectingPickupInitially = isPickup,
                    draft = bookingDraft,
                    searchResults = searchResults,
                    language = language,
                    onSearchQueryChange = { q -> vm.searchPlaces(q) },
                    onMapLocationPicked = { pickingPickup, point, label ->
                        if (pickingPickup) vm.selectPickupLocation(point, label)
                        else vm.selectDropoffLocation(point, label)
                    },
                    onDismissWarning = { vm.clearBoundaryWarning() },
                    onBack = { navController.popBackStack() },
                    onProceedToBooking = {
                        navController.navigate(AppRoutes.booking(bookingDraft.vehicleType))
                    }
                )
            }

            composable(
                route = AppRoutes.CUSTOMER_BOOKING,
                arguments = listOf(navArgument("vehicleType") { type = NavType.StringType })
            ) { entry ->
                val typeArg = VehicleType.fromRaw(entry.arguments?.getString("vehicleType"))
                LaunchedEffect(typeArg) {
                    if (bookingDraft.vehicleType != typeArg) {
                        vm.setVehicleType(typeArg)
                    }
                }
                CustomerRideBookingScreen(
                    vehicleType = bookingDraft.vehicleType,
                    draft = bookingDraft,
                    nearbyDrivers = nearbyDrivers,
                    settings = companySettings,
                    isBusy = isBusy,
                    language = language,
                    onSelectVehicleType = { vm.setVehicleType(it) },
                    onOfferedFareChange = { vm.setOfferedFare(it) },
                    onPaymentMethodSelect = { vm.setPaymentMethod(it) },
                    onToggleShareLive = { vm.setShareLiveLocation(it) },
                    onEditLocations = { navController.navigate(AppRoutes.locationPicker(true)) },
                    onToggleBookForOther = { vm.toggleBookForAnotherPerson(it) },
                    onBookedForChanged = { n, p -> vm.setBookedForDetails(n, p) },
                    onToggleReturnTrip = { vm.toggleReturnTrip(it) },
                    onAddStop = { vm.addIntermediateStop(it) },
                    onRemoveStop = { vm.removeIntermediateStop(it) },
                    onApplyPromo = { code -> vm.applyPromoCode(code, customerRides.size) },
                    onScheduleThisRoute = { navController.navigate(AppRoutes.CUSTOMER_PLANNER) },
                    onRequestRide = {
                        vm.submitRideRequest(customerProfile) { rideId ->
                            navController.navigate(AppRoutes.customerActiveRide(rideId)) {
                                popUpTo(AppRoutes.CUSTOMER_HOME)
                            }
                        }
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = AppRoutes.CUSTOMER_ACTIVE_RIDE,
                arguments = listOf(navArgument("rideId") { type = NavType.StringType })
            ) { entry ->
                val rideId = entry.arguments?.getString("rideId").orEmpty()
                LaunchedEffect(rideId) {
                    vm.watchRide(rideId)
                }
                val ride = customerRides.firstOrNull { it.id == rideId } ?: activeRide
                if (ride == null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    CustomerActiveRideScreen(
                        ride = ride,
                        currentGps = currentGps,
                        settings = companySettings,
                        language = language,
                        offers = watchedOffers,
                        chatMessages = watchedChat,
                        currentUserId = vm.currentUserId,
                        onRespondCounterOffer = { accept ->
                            vm.customerRespondToCounterOffer(ride, accept)
                        },
                        onAcceptDriverOffer = { offer ->
                            vm.customerAcceptDriverOffer(ride, offer)
                        },
                        onReviseOffer = { fareText ->
                            vm.customerReviseOffer(ride, fareText)
                        },
                        onExpireRide = {
                            vm.expireRideIfNeeded(ride)
                        },
                        onSendChatMessage = { text ->
                            vm.sendInRideChat(ride.id, "CUSTOMER", text)
                        },
                        onToggleLiveShare = { share ->
                            vm.toggleCustomerRideLiveShare(ride, share)
                        },
                        onConfirmPayment = { method ->
                            vm.confirmRidePayment(ride, method)
                        },
                        onConfirmPaymentWithRef = { method, ref ->
                            vm.confirmRidePayment(ride, method, ref)
                        },
                        onCancelRide = { reason ->
                            vm.cancelRide(ride, reason, "CUSTOMER")
                        },
                        onSubmitRating = { stars, review ->
                            vm.rateDriver(ride.id, stars, review)
                        },
                        onSosClick = onOpenSos,
                        onBack = { navController.popBackStack() }
                    )
                }
            }

            composable(AppRoutes.CUSTOMER_HISTORY) {
                CustomerHistoryScreen(
                    rides = customerRides,
                    language = language,
                    onSelectRide = { ride ->
                        navController.navigate(AppRoutes.customerActiveRide(ride.id))
                    },
                    onRebookRide = { ride ->
                        vm.rebookFromRide(ride)
                        navController.navigate(AppRoutes.booking(VehicleType.fromRaw(ride.vehicleType)))
                    }
                )
            }

            composable(AppRoutes.CUSTOMER_NOTIFICATIONS) {
                NotificationsScreen(
                    notifications = notifications,
                    language = language,
                    onMarkRead = { vm.markNotificationRead(it) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(AppRoutes.CUSTOMER_WALLET) {
                CustomerWalletAndPaymentsScreen(
                    wallet = wallet,
                    transactions = walletTransactions,
                    payoutRequests = payoutRequests,
                    rides = customerRides,
                    language = language,
                    onSubmitTopUpOrRefund = { type, amt, prov, details, rId ->
                        vm.requestWalletTopUpOrRefund(type, amt, prov, details, rId)
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(AppRoutes.CUSTOMER_PLANNER) {
                CustomerPlannerHubScreen(
                    customer = customerProfile,
                    savedPlaces = savedPlaces,
                    familyProfiles = familyProfiles,
                    scheduledRides = scheduledRides,
                    lostAndFound = lostAndFound,
                    promotions = promotions,
                    highContrastMode = highContrastMode,
                    language = language,
                    onSavePlace = { label, category, place -> vm.saveFavoritePlace(label, category, place) },
                    onDeletePlace = { vm.deleteSavedPlace(it) },
                    onUseSavedPlaceAsDestination = { saved ->
                        vm.selectDropoffLocation(
                            com.example.data.model.LatLngPoint(saved.lat, saved.lng),
                            saved.address
                        )
                        navController.navigate(AppRoutes.booking(bookingDraft.vehicleType))
                    },
                    onAddFamilyMember = { name, phone, rel, emergency ->
                        vm.addFamilyMember(name, phone, rel, emergency)
                    },
                    onDeleteFamilyMember = { vm.deleteFamilyMember(it) },
                    onCreateScheduledRide = { dt, rule -> vm.scheduleRide(dt, rule) },
                    onCancelScheduledRide = { vm.cancelScheduledRide(it) },
                    onSubmitLostAndFound = { item, desc, phone ->
                        vm.submitLostAndFound(item, desc, phone, activeRide?.id)
                    },
                    onToggleHighContrast = { vm.setHighContrastMode(it) },
                    onRequestAccountDeletion = { vm.requestAccountDeletion() },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(AppRoutes.CUSTOMER_PROFILE) {
                CustomerProfileAndSettingsScreen(
                    profile = customerProfile,
                    userEmail = vm.userEmail,
                    userDisplayName = vm.userDisplayName,
                    complaints = complaints,
                    language = language,
                    onToggleLanguage = {
                        vm.setLanguage(if (language == AppLanguage.EN) AppLanguage.NE else AppLanguage.EN)
                    },
                    onSaveProfile = { name, phone, verified, ward, address ->
                        vm.saveCustomerProfile(
                            fullName = name,
                            phone = phone,
                            phoneVerified = verified,
                            wardNumber = ward,
                            address = address,
                            pinConfigured = customerProfile?.pinConfigured ?: false
                        )
                    },
                    onSubmitSupport = { subject, desc ->
                        vm.submitSupportComplaint("CUSTOMER", subject, desc, activeRide?.id)
                    },
                    onOpenSecurity = { navController.navigate(AppRoutes.ACCOUNT_SECURITY) },
                    onSwitchToDriver = { vm.switchPortal(UserPortal.DRIVER) },
                    onOpenAdminPortal = { vm.switchPortal(UserPortal.ADMIN) },
                    isAdminVerified = isAdminVerified,
                    onOpenWallet = { navController.navigate(AppRoutes.CUSTOMER_WALLET) },
                    onOpenPlanner = { navController.navigate(AppRoutes.CUSTOMER_PLANNER) },
                    onSignOut = onSignOut
                )
            }

            composable(AppRoutes.ACCOUNT_SECURITY) {
                AccountSecurityScreen(
                    email = vm.userEmail,
                    pinConfigured = customerProfile?.pinConfigured ?: false,
                    language = language,
                    onBack = { navController.popBackStack() },
                    onSaveSecurityPin = { _ ->
                        vm.saveCustomerProfile(
                            fullName = customerProfile?.fullName ?: vm.userDisplayName,
                            phone = customerProfile?.phone.orEmpty(),
                            phoneVerified = customerProfile?.phoneVerified ?: false,
                            wardNumber = (customerProfile?.wardNumber ?: 6L).toInt(),
                            address = customerProfile?.address ?: "Jayanagar, Barabardiya-6",
                            pinConfigured = true
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun DriverPortalFlow(
    vm: MainViewModel,
    driverState: UiState<DriverProfile?>,
    driverProfile: DriverProfile?,
    driverRides: List<Ride>,
    activeRide: Ride?,
    openRequests: List<Ride>,
    notifications: List<com.example.data.model.AppNotification>,
    unreadCount: Int,
    complaints: List<com.example.data.model.Complaint>,
    currentGps: com.example.data.model.LatLngPoint,
    gpsInside: Boolean,
    isBusy: Boolean,
    language: AppLanguage,
    onOpenSos: () -> Unit,
    onSignOut: () -> Unit
) {
    if (driverState is UiState.Loading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    var editingRegistration by rememberSaveable { mutableStateOf(false) }

    if (driverProfile == null || editingRegistration) {
        BackHandler(enabled = editingRegistration && driverProfile != null) {
            editingRegistration = false
        }
        DriverOnboardingScreen(
            existing = driverProfile,
            userEmail = vm.userEmail,
            userDisplayName = vm.userDisplayName,
            isBusy = isBusy,
            language = language,
            onSubmitRegistration = { fullName, phone, phoneVerified, vehicleType, vehicleModel, vehicleNumber, licenseNumber, citizenshipNumber, wardNumber, address ->
                vm.saveDriverRegistration(
                    fullName = fullName,
                    phone = phone,
                    phoneVerified = phoneVerified,
                    vehicleType = vehicleType,
                    vehicleModel = vehicleModel,
                    vehicleNumber = vehicleNumber,
                    licenseNumber = licenseNumber,
                    citizenshipNumber = citizenshipNumber,
                    wardNumber = wardNumber,
                    address = address
                )
                editingRegistration = false
            },
            onSwitchToCustomer = {
                editingRegistration = false
                vm.switchPortal(UserPortal.CUSTOMER)
            },
            onSignOut = onSignOut
        )
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val topLevelRoutes = setOf(
        AppRoutes.DRIVER_DASHBOARD,
        AppRoutes.DRIVER_EARNINGS,
        AppRoutes.DRIVER_PROFILE
    )

    val gpsHealth by vm.gpsHealth.collectAsStateWithLifecycle()
    val offlineRideSummary by vm.offlineRideSummary.collectAsStateWithLifecycle()
    val wallet by vm.myWallet.collectAsStateWithLifecycle()
    val walletTransactions by vm.myWalletTransactions.collectAsStateWithLifecycle()
    val payoutRequests by vm.myPayoutRequests.collectAsStateWithLifecycle()
    val watchedChat by vm.watchedChatMessages.collectAsStateWithLifecycle()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (currentRoute in topLevelRoutes) {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentRoute == AppRoutes.DRIVER_DASHBOARD,
                        onClick = {
                            navController.navigate(AppRoutes.DRIVER_DASHBOARD) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Filled.DirectionsBike, contentDescription = "Dashboard") },
                        label = { Text("Dashboard") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == AppRoutes.DRIVER_EARNINGS,
                        onClick = {
                            navController.navigate(AppRoutes.DRIVER_EARNINGS) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Filled.AccountBalanceWallet, contentDescription = "Earnings") },
                        label = { Text("Earnings") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == AppRoutes.DRIVER_PROFILE,
                        onClick = {
                            navController.navigate(AppRoutes.DRIVER_PROFILE) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Filled.Person, contentDescription = "Profile") },
                        label = { Text("Profile") }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AppRoutes.DRIVER_DASHBOARD,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(AppRoutes.DRIVER_DASHBOARD) {
                DriverDashboardScreen(
                    driver = driverProfile,
                    openRequests = openRequests,
                    activeRide = activeRide,
                    currentGps = currentGps,
                    gpsInsideMunicipality = gpsInside,
                    unreadNotifications = unreadCount,
                    language = language,
                    gpsHealth = gpsHealth,
                    offlineRideSummary = offlineRideSummary,
                    onToggleOnline = { goOnline -> vm.toggleDriverOnline(goOnline, driverProfile) },
                    onAcceptRide = { ride ->
                        vm.driverAcceptRide(ride, driverProfile)
                        navController.navigate(AppRoutes.driverActiveRide(ride.id))
                    },
                    onProposeCounterFare = { ride, fareText ->
                        vm.driverProposeCounterFare(ride, driverProfile, fareText)
                    },
                    onOpenActiveRide = {
                        activeRide?.let { navController.navigate(AppRoutes.driverActiveRide(it.id)) }
                    },
                    onOpenNotifications = { navController.navigate(AppRoutes.DRIVER_NOTIFICATIONS) },
                    onOpenHeatmapZones = { navController.navigate(AppRoutes.DRIVER_HEATMAP) },
                    onSosClick = onOpenSos,
                    onEditRegistration = { editingRegistration = true }
                )
            }

            composable(
                route = AppRoutes.DRIVER_ACTIVE_RIDE,
                arguments = listOf(navArgument("rideId") { type = NavType.StringType })
            ) { entry ->
                val rideId = entry.arguments?.getString("rideId").orEmpty()
                LaunchedEffect(rideId) {
                    vm.watchRide(rideId)
                }
                val ride = driverRides.firstOrNull { it.id == rideId } ?: activeRide
                if (ride == null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    DriverActiveRideScreen(
                        ride = ride,
                        driverGps = currentGps,
                        language = language,
                        chatMessages = watchedChat,
                        currentUserId = vm.currentUserId,
                        onSendChatMessage = { text -> vm.sendInRideChat(ride.id, "DRIVER", text) },
                        onAdvanceStatus = { nextStatus -> vm.advanceRideStatus(ride, nextStatus) },
                        onCancelRide = { reason -> vm.cancelRide(ride, reason, "DRIVER") },
                        onRateCustomer = { stars, review -> vm.rateCustomer(ride.id, stars, review) },
                        onSosClick = onOpenSos,
                        onBack = { navController.popBackStack() }
                    )
                }
            }

            composable(AppRoutes.DRIVER_EARNINGS) {
                DriverEarningsAndHistoryScreen(
                    driver = driverProfile,
                    rides = driverRides,
                    language = language,
                    onOpenOperationsAndWallet = { navController.navigate(AppRoutes.DRIVER_OPERATIONS) },
                    onSelectRide = { ride ->
                        navController.navigate(AppRoutes.driverActiveRide(ride.id))
                    }
                )
            }

            composable(AppRoutes.DRIVER_HEATMAP) {
                DriverHeatmapAndZoneScreen(
                    driver = driverProfile,
                    openRequests = openRequests,
                    allDriverRides = driverRides,
                    currentGps = currentGps,
                    gpsHealth = gpsHealth,
                    offlineRideSummary = offlineRideSummary,
                    language = language,
                    onSaveOperationalSettings = { onBreak, zone, expiry, maintKm ->
                        vm.updateDriverOperationalSettings(onBreak, zone, expiry, maintKm)
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(AppRoutes.DRIVER_OPERATIONS) {
                DriverOperationsAndWalletScreen(
                    driver = driverProfile,
                    rides = driverRides,
                    wallet = wallet,
                    transactions = walletTransactions,
                    payoutRequests = payoutRequests,
                    language = language,
                    onRequestWithdrawal = { amt, provider, account ->
                        vm.requestWalletTopUpOrRefund(
                            requestType = "DRIVER_WITHDRAWAL",
                            amountText = amt,
                            provider = provider,
                            accountDetails = account
                        )
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(AppRoutes.DRIVER_NOTIFICATIONS) {
                NotificationsScreen(
                    notifications = notifications,
                    language = language,
                    onMarkRead = { vm.markNotificationRead(it) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(AppRoutes.DRIVER_PROFILE) {
                DriverProfileAndSettingsScreen(
                    driver = driverProfile,
                    complaints = complaints,
                    language = language,
                    onToggleLanguage = {
                        vm.setLanguage(if (language == AppLanguage.EN) AppLanguage.NE else AppLanguage.EN)
                    },
                    onEditRegistration = { editingRegistration = true },
                    onOpenSecurity = { navController.navigate(AppRoutes.ACCOUNT_SECURITY) },
                    onSubmitSupport = { subject, desc ->
                        vm.submitSupportComplaint("DRIVER", subject, desc, activeRide?.id)
                    },
                    onSwitchToCustomer = { vm.switchPortal(UserPortal.CUSTOMER) },
                    onSignOut = onSignOut
                )
            }

            composable(AppRoutes.ACCOUNT_SECURITY) {
                AccountSecurityScreen(
                    email = vm.userEmail,
                    pinConfigured = false,
                    language = language,
                    onBack = { navController.popBackStack() },
                    onSaveSecurityPin = { _ -> }
                )
            }
        }
    }
}
