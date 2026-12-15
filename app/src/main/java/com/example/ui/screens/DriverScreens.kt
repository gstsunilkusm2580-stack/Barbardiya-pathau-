package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.ElectricRickshaw
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Sos
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.geo.MunicipalityGeofence
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppStrings
import com.example.data.model.ApprovalStatus
import com.example.data.model.Complaint
import com.example.data.model.DriverProfile
import com.example.data.model.LatLngPoint
import com.example.data.model.Ride
import com.example.data.model.RideStatus
import com.example.data.model.VehicleType
import com.example.ui.components.BarbardiyaTopBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MunicipalityExclusivePill
import com.example.ui.components.StatusPill
import com.example.ui.components.dialPhone
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Map
import androidx.compose.runtime.LaunchedEffect
import com.example.data.location.NotificationFeedbackHelper
import com.example.data.model.ChatMessage
import com.example.data.model.GpsHealthState
import com.example.ui.map.BarabardiyaMapView
import com.example.ui.theme.MarigoldAccent

@Composable
fun DriverOnboardingScreen(
    existing: DriverProfile?,
    userEmail: String,
    userDisplayName: String,
    isBusy: Boolean,
    language: AppLanguage,
    onSubmitRegistration: (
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
    ) -> Unit,
    onSwitchToCustomer: () -> Unit,
    onSignOut: () -> Unit
) {
    var fullName by remember(existing) { mutableStateOf(existing?.fullName?.ifBlank { userDisplayName } ?: userDisplayName) }
    var phone by remember(existing) { mutableStateOf(existing?.phone.orEmpty()) }
    var phoneVerified by remember(existing) { mutableStateOf(existing?.phoneVerified ?: false) }
    var vehicleType by remember(existing) { mutableStateOf(VehicleType.fromRaw(existing?.vehicleType)) }
    var vehicleModel by remember(existing) { mutableStateOf(existing?.vehicleModel.orEmpty()) }
    var vehicleNumber by remember(existing) { mutableStateOf(existing?.vehicleNumber.orEmpty()) }
    var licenseNumber by remember(existing) { mutableStateOf(existing?.licenseNumber.orEmpty()) }
    var citizenshipNumber by remember(existing) { mutableStateOf(existing?.citizenshipNumber.orEmpty()) }
    var wardText by remember(existing) { mutableStateOf((existing?.wardNumber ?: 6L).toString()) }
    var address by remember(existing) { mutableStateOf(existing?.address ?: "Jayanagar, Barabardiya-6") }
    var selectedDocName by remember { mutableStateOf<String?>(null) }
    var showOtpDialog by remember { mutableStateOf(false) }

    // Zero-permission Photo Picker for Driver License / Bluebook attachment
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedDocName = uri.lastPathSegment ?: "Document image attached"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Driver Partner Registration", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        MunicipalityExclusivePill()

        if (existing?.approvalStatus == ApprovalStatus.REJECTED.name) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Text(
                    text = "Previous application rejected: ${existing.rejectionReason ?: "Please verify your license and vehicle details."}",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Text("Select Vehicle Category", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            FilterChip(
                selected = vehicleType == VehicleType.BIKE,
                onClick = { vehicleType = VehicleType.BIKE },
                label = { Text("Bike Driver") },
                leadingIcon = { Icon(Icons.Filled.DirectionsBike, contentDescription = null) },
                modifier = Modifier.weight(1f).testTag("select_bike_driver")
            )
            FilterChip(
                selected = vehicleType == VehicleType.AUTO,
                onClick = { vehicleType = VehicleType.AUTO },
                label = { Text("Auto Driver") },
                leadingIcon = { Icon(Icons.Filled.ElectricRickshaw, contentDescription = null) },
                modifier = Modifier.weight(1f).testTag("select_auto_driver")
            )
        }

        OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Legal Name") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it; phoneVerified = false },
                label = { Text("Mobile Number (+977)") },
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = { showOtpDialog = true }) {
                Icon(Icons.Filled.PhoneAndroid, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (phoneVerified) "Verified" else "OTP")
            }
        }
        OutlinedTextField(
            value = vehicleModel,
            onValueChange = { vehicleModel = it },
            label = { Text(if (vehicleType == VehicleType.BIKE) "Bike Model (e.g., Pulsar 150)" else "Auto Model (e.g., Bajaj RE / Piaggio)") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = vehicleNumber,
            onValueChange = { vehicleNumber = it },
            label = { Text("Vehicle Number Plate (e.g., Bhe 5 Pa 2418)") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = licenseNumber,
            onValueChange = { licenseNumber = it },
            label = { Text("Driving License Number") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = citizenshipNumber,
            onValueChange = { citizenshipNumber = it },
            label = { Text("Citizenship Number") },
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = wardText,
                onValueChange = { wardText = it.filter { c -> c.isDigit() }.take(2) },
                label = { Text("Ward (1-11)") },
                modifier = Modifier.width(110.dp)
            )
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Barabardiya Address") },
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedButton(
            onClick = {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(selectedDocName ?: "Attach License / Bluebook Photo (Optional)")
        }

        Button(
            onClick = {
                onSubmitRegistration(
                    fullName,
                    phone,
                    phoneVerified,
                    vehicleType,
                    vehicleModel,
                    vehicleNumber,
                    licenseNumber,
                    citizenshipNumber,
                    (wardText.toIntOrNull() ?: 6).coerceIn(1, 11),
                    address
                )
            },
            enabled = !isBusy,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("submit_driver_registration")
        ) {
            Icon(Icons.Filled.Badge, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Submit for Company Approval")
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onSwitchToCustomer, modifier = Modifier.weight(1f)) {
                Text("Customer App")
            }
            TextButton(onClick = onSignOut, modifier = Modifier.weight(1f)) {
                Text("Log Out")
            }
        }
    }

    if (showOtpDialog) {
        PhoneOtpVerificationDialog(
            initialPhone = phone,
            onVerified = { verified ->
                phone = verified
                phoneVerified = true
                showOtpDialog = false
            },
            onDismiss = { showOtpDialog = false }
        )
    }
}

@Composable
fun DriverDashboardScreen(
    driver: DriverProfile,
    openRequests: List<Ride>,
    activeRide: Ride?,
    currentGps: LatLngPoint,
    gpsInsideMunicipality: Boolean,
    unreadNotifications: Int,
    language: AppLanguage,
    gpsHealth: GpsHealthState = GpsHealthState(),
    offlineRideSummary: String = "",
    onToggleOnline: (Boolean) -> Unit,
    onAcceptRide: (Ride) -> Unit,
    onProposeCounterFare: (Ride, String) -> Unit,
    onOpenActiveRide: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenHeatmapZones: () -> Unit = {},
    onSosClick: () -> Unit,
    onEditRegistration: () -> Unit
) {
    val context = LocalContext.current
    val strings = AppStrings.forLanguage(language)
    val vehicleType = VehicleType.fromRaw(driver.vehicleType)
    val approval = ApprovalStatus.fromRaw(driver.approvalStatus)
    val dismissedRideIds = remember { mutableStateListOf<String>() }

    // Filter only open requests matching this driver's vehicle type & Barabardiya boundary
    val eligibleRequests = remember(openRequests, vehicleType, dismissedRideIds.size) {
        openRequests.filter {
            it.vehicleType == vehicleType.label &&
                !dismissedRideIds.contains(it.id) &&
                MunicipalityGeofence.isInsideBarabardiya(it.pickupLat, it.pickupLng) &&
                MunicipalityGeofence.isInsideBarabardiya(it.dropoffLat, it.dropoffLng)
        }
    }

    var counterTargetRide by remember { mutableStateOf<Ride?>(null) }
    var counterFareInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        val eligibleIdsCount = remember(openRequests) { openRequests.size }
        LaunchedEffect(eligibleIdsCount, driver.online, driver.onBreak) {
            if (driver.online && !driver.onBreak && eligibleIdsCount > 0) {
                NotificationFeedbackHelper.playNotificationAlert(context, soundEnabled = true, vibrateEnabled = true)
            }
        }

        // Dashboard Header (Bike Driver or Auto Driver Dashboard)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (vehicleType == VehicleType.BIKE) "Bike Driver Dashboard" else "Auto Driver Dashboard",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text("${driver.fullName} • ${driver.vehicleNumber}", style = MaterialTheme.typography.bodySmall)
            }
            Row {
                IconButton(onClick = onOpenHeatmapZones) {
                    Icon(Icons.Filled.Map, contentDescription = strings.demandHeatmap, tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onSosClick) {
                    Icon(Icons.Filled.Sos, contentDescription = strings.emergencySos, tint = MaterialTheme.colorScheme.error)
                }
                IconButton(onClick = onOpenNotifications) {
                    Icon(Icons.Filled.Notifications, contentDescription = strings.notifications)
                }
            }
        }

        if (!gpsHealth.internetConnected || gpsHealth.lowGpsSignal || gpsHealth.spoofSuspected || driver.onBreak) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (driver.onBreak) MaterialTheme.colorScheme.tertiaryContainer
                    else MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (driver.onBreak) {
                        Text("Break Mode Active — Ride notifications temporarily paused.", style = MaterialTheme.typography.labelLarge)
                    }
                    if (!gpsHealth.internetConnected) {
                        Text("Internet Offline: Cached trip recovery -> ${offlineRideSummary.ifBlank { "No cached trip" }}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (gpsHealth.lowGpsSignal) {
                        Text("Low GPS Signal (±${gpsHealth.accuracyMeters.toInt()}m)", style = MaterialTheme.typography.bodySmall)
                    }
                    if (gpsHealth.spoofSuspected) {
                        Text("Mock/Jump GPS warning detected", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Document Verification Gate
        if (approval != ApprovalStatus.APPROVED) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (approval == ApprovalStatus.PENDING) MaterialTheme.colorScheme.tertiaryContainer
                    else MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (approval == ApprovalStatus.PENDING) Icons.Filled.HourglassTop else Icons.Filled.Warning,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when (approval) {
                                ApprovalStatus.PENDING -> strings.approvalPending
                                ApprovalStatus.REJECTED -> strings.approvalRejected
                                ApprovalStatus.SUSPENDED -> "Account Suspended"
                                else -> ""
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = if (approval == ApprovalStatus.PENDING)
                            "Your personal and vehicle documents are under BARBARDIYA PATHAO company review. Only approved drivers can go online and receive ride requests."
                        else "Reason: ${driver.rejectionReason ?: "Contact BARBARDIYA PATHAO admin."}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedButton(onClick = onEditRegistration) {
                        Text("Review / Update Documents")
                    }
                }
            }
        } else {
            // Online / Offline Availability Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (driver.online) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (driver.online) "ONLINE • Receiving Barabardiya Rides" else "OFFLINE",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (gpsInsideMunicipality) "GPS verified inside Barabardiya Municipality"
                            else "Outside Barabardiya Municipality — move inside boundary to go online",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (gpsInsideMunicipality) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                        )
                    }
                    Switch(
                        checked = driver.online,
                        enabled = gpsInsideMunicipality,
                        onCheckedChange = onToggleOnline,
                        modifier = Modifier.testTag("driver_online_switch")
                    )
                }
            }
        }

        // Active Assigned Ride Banner
        if (activeRide != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenActiveRide)
                    .testTag("driver_active_ride_card"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Navigation, contentDescription = null, tint = MarigoldAccent, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Active Ride: ${activeRide.rideCode}", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("${activeRide.customerName} • ${activeRide.status} • NPR ${activeRide.finalFareNpr.toInt()}", color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodySmall)
                    }
                    StatusPill("OPEN", MarigoldAccent, Color(0xFF231702))
                }
            }
        }

        // Live GPS Map
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
        ) {
            BarabardiyaMapView(
                modifier = Modifier.fillMaxSize(),
                initialCenter = currentGps,
                activeDriverPoint = currentGps,
                activeDriverLabel = "You",
                pickupPoint = eligibleRequests.firstOrNull()?.let { LatLngPoint(it.pickupLat, it.pickupLng) },
                dropoffPoint = eligibleRequests.firstOrNull()?.let { LatLngPoint(it.dropoffLat, it.dropoffLng) }
            )
        }

        // Nearby Customer Requests (Approved Drivers Only)
        Text("Nearby Customer Requests (${if (approval == ApprovalStatus.APPROVED) eligibleRequests.size else 0})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (approval != ApprovalStatus.APPROVED) {
            EmptyStateCard(
                icon = Icons.Filled.Badge,
                title = "Approval Required",
                subtitle = "Once approved by BARBARDIYA PATHAO Admin, live ride requests inside Barabardiya will appear here."
            )
        } else if (!driver.online) {
            EmptyStateCard(
                icon = if (vehicleType == VehicleType.BIKE) Icons.Filled.DirectionsBike else Icons.Filled.ElectricRickshaw,
                title = "You are Offline",
                subtitle = "Turn ON availability above to receive nearby customer ride requests."
            )
        } else if (eligibleRequests.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Filled.DirectionsBike,
                title = "No open requests right now",
                subtitle = "Stay online inside Barabardiya Municipality to receive new requests."
            )
        } else {
            eligibleRequests.forEach { req ->
                val distToPickup = ((MunicipalityGeofence.haversineDistanceKm(
                    currentGps.lat, currentGps.lng, req.pickupLat, req.pickupLng
                ) * 10.0).toInt() / 10.0)
                Card(
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${req.customerName} • ${req.rideCode}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            StatusPill("NPR ${req.offeredFareNpr.toInt()}", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                        }
                        Text("Pickup ($distToPickup km away): ${req.pickupAddress}", style = MaterialTheme.typography.bodySmall)
                        Text("Drop-off: ${req.dropoffAddress}", style = MaterialTheme.typography.bodySmall)
                        Text("Trip: ${req.distanceKm} km • ~${req.estimatedMinutes} min • ${req.paymentMethod}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { dismissedRideIds.add(req.id) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(strings.rejectRide, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    counterTargetRide = req
                                    counterFareInput = (req.offeredFareNpr.toInt() + 20).toString()
                                },
                                modifier = Modifier.weight(1f).testTag("driver_counter_fare_button")
                            ) {
                                Text("Bid", maxLines = 1)
                            }
                            Button(
                                onClick = { onAcceptRide(req) },
                                modifier = Modifier.weight(1.2f).testTag("driver_accept_ride_button")
                            ) {
                                Text("Accept", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }

    counterTargetRide?.let { target ->
        AlertDialog(
            onDismissRequest = { counterTargetRide = null },
            title = { Text("Propose Counter-Fare") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Customer offered NPR ${target.offeredFareNpr.toInt()} for ${target.distanceKm} km.")
                    OutlinedTextField(
                        value = counterFareInput,
                        onValueChange = { counterFareInput = it },
                        label = { Text("Your Counter Fare (NPR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onProposeCounterFare(target, counterFareInput)
                    counterTargetRide = null
                }) {
                    Text("Send Bid")
                }
            },
            dismissButton = {
                TextButton(onClick = { counterTargetRide = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun DriverActiveRideScreen(
    ride: Ride,
    driverGps: LatLngPoint,
    language: AppLanguage,
    chatMessages: List<ChatMessage> = emptyList(),
    currentUserId: String = "",
    onSendChatMessage: (String) -> Unit = {},
    onAdvanceStatus: (RideStatus) -> Unit,
    onCancelRide: (String) -> Unit,
    onRateCustomer: (Int, String) -> Unit,
    onSosClick: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val strings = AppStrings.forLanguage(language)
    val status = RideStatus.fromRaw(ride.status)
    var stars by remember { mutableIntStateOf(5) }
    var review by remember { mutableStateOf("") }
    var showCancel by remember { mutableStateOf(false) }
    var showChat by remember { mutableStateOf(false) }

    val pickupPt = LatLngPoint(ride.pickupLat, ride.pickupLng)
    val dropoffPt = LatLngPoint(ride.dropoffLat, ride.dropoffLng)
    val customerLive = if (ride.shareCustomerLiveLocation && ride.customerLat != null && ride.customerLng != null) {
        LatLngPoint(ride.customerLat, ride.customerLng)
    } else null

    val routePreview = when (status) {
        RideStatus.ACCEPTED, RideStatus.ARRIVING -> listOf(driverGps, pickupPt)
        else -> listOf(pickupPt, dropoffPt)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        BarbardiyaTopBar(
            title = "Trip ${ride.rideCode}",
            subtitle = status.name.replace('_', ' '),
            canNavigateBack = true,
            onBack = onBack,
            language = language,
            trailingActions = {
                IconButton(onClick = onSosClick) {
                    Icon(Icons.Filled.Sos, contentDescription = strings.emergencySos, tint = MaterialTheme.colorScheme.error)
                }
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(235.dp)
            ) {
                BarabardiyaMapView(
                    modifier = Modifier.fillMaxSize(),
                    initialCenter = if (status == RideStatus.IN_PROGRESS) dropoffPt else pickupPt,
                    pickupPoint = pickupPt,
                    dropoffPoint = dropoffPt,
                    customerLivePoint = customerLive,
                    activeDriverPoint = driverGps,
                    activeDriverLabel = "Driver",
                    routePoints = routePreview
                )
            }

            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (!ride.bookedForName.isNullOrBlank())
                            "Passenger: ${ride.bookedForName} (Booked by ${ride.customerName})"
                        else "Passenger: ${ride.customerName}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Pickup: ${ride.pickupAddress}", style = MaterialTheme.typography.bodySmall)
                    if (!ride.stopsSummary.isNullOrBlank()) {
                        Text("Stops: ${ride.stopsSummary}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    Text("Destination: ${ride.dropoffAddress}", style = MaterialTheme.typography.bodySmall)
                    Text("Agreed Fare: NPR ${ride.finalFareNpr.toInt()} • Your Net: NPR ${ride.driverNetNpr.toInt()}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { dialPhone(context, ride.bookedForPhone?.ifBlank { ride.customerPhone } ?: ride.customerPhone) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.callCustomer, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { showChat = true },
                            modifier = Modifier.weight(1f).testTag("driver_chat_button")
                        ) {
                            Icon(Icons.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Chat", maxLines = 1)
                        }
                    }
                }
            }

            // Step-by-step Driver Trip Controls
            when (status) {
                RideStatus.ACCEPTED -> {
                    Button(
                        onClick = { onAdvanceStatus(RideStatus.ARRIVING) },
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("driver_arrived_button")
                    ) {
                        Text(strings.arrivedPickup)
                    }
                }
                RideStatus.ARRIVING -> {
                    Button(
                        onClick = { onAdvanceStatus(RideStatus.IN_PROGRESS) },
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("driver_start_ride_button")
                    ) {
                        Text(strings.startRide)
                    }
                }
                RideStatus.IN_PROGRESS -> {
                    Button(
                        onClick = { onAdvanceStatus(RideStatus.COMPLETED) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("driver_complete_ride_button")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("${strings.completeRide} (NPR ${ride.finalFareNpr.toInt()})")
                    }
                }
                RideStatus.COMPLETED -> {
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Ride Completed!", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(0xFF15803D))
                            Text("Payment: ${ride.paymentMethod} (${ride.paymentStatus}) • Net Earned: NPR ${ride.driverNetNpr.toInt()}")
                            if (ride.customerRating == null) {
                                Text("Rate Passenger", style = MaterialTheme.typography.labelLarge)
                                Row {
                                    (1..5).forEach { s ->
                                        IconButton(onClick = { stars = s }) {
                                            Icon(Icons.Filled.Star, contentDescription = "$s", tint = if (s <= stars) MarigoldAccent else MaterialTheme.colorScheme.outline)
                                        }
                                    }
                                }
                                OutlinedTextField(value = review, onValueChange = { review = it }, label = { Text("Passenger note (optional)") }, modifier = Modifier.fillMaxWidth())
                                Button(onClick = { onRateCustomer(stars, review) }, modifier = Modifier.fillMaxWidth()) {
                                    Text("Submit Customer Rating")
                                }
                            }
                        }
                    }
                }
                else -> {}
            }

            if (status in listOf(RideStatus.ACCEPTED, RideStatus.ARRIVING)) {
                OutlinedButton(
                    onClick = { showCancel = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Cancel, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Cancel Ride")
                }
            }
        }
    }

    if (showCancel) {
        AlertDialog(
            onDismissRequest = { showCancel = false },
            title = { Text("Cancel Accepted Ride") },
            text = { Text("Are you sure you want to cancel this ride?") },
            confirmButton = {
                Button(
                    onClick = {
                        showCancel = false
                        onCancelRide("Driver unable to reach pickup")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Confirm Cancel") }
            },
            dismissButton = {
                TextButton(onClick = { showCancel = false }) { Text("Keep Ride") }
            }
        )
    }

    if (showChat) {
        RideChatDialog(
            rideCode = ride.rideCode,
            messages = chatMessages,
            currentUserId = currentUserId,
            onSendMessage = onSendChatMessage,
            onDismiss = { showChat = false }
        )
    }
}

@Composable
fun DriverEarningsAndHistoryScreen(
    driver: DriverProfile,
    rides: List<Ride>,
    language: AppLanguage,
    onOpenOperationsAndWallet: () -> Unit = {},
    onSelectRide: (Ride) -> Unit
) {
    val completed = remember(rides) { rides.filter { it.status == RideStatus.COMPLETED.name } }
    val totalGross = completed.sumOf { it.finalFareNpr }
    val totalCommission = completed.sumOf { it.commissionNpr }
    val totalNet = completed.sumOf { it.driverNetNpr }

    Column(modifier = Modifier.fillMaxSize()) {
        BarbardiyaTopBar(title = "Driver Earnings & Trips", subtitle = "${completed.size} completed rides", language = language)
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = MarigoldAccent)
                            Spacer(Modifier.width(8.dp))
                            Text("Net Earnings", color = Color.White, style = MaterialTheme.typography.titleMedium)
                        }
                        Text("NPR ${totalNet.toInt()}", color = Color.White, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                        Text("Gross Fare: NPR ${totalGross.toInt()} • Company Commission: NPR ${totalCommission.toInt()}", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item {
                OutlinedButton(
                    onClick = onOpenOperationsAndWallet,
                    modifier = Modifier.fillMaxWidth().testTag("open_driver_wallet_stats_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Work Stats, Withdrawals & Incentive Progress")
                }
            }
            if (rides.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.History,
                        title = "No completed rides yet",
                        subtitle = "Accepted and completed rides in Barabardiya will appear here."
                    )
                }
            } else {
                items(rides, key = { it.id }) { ride ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectRide(ride) },
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("${ride.rideCode} • ${ride.customerName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                StatusPill(ride.status, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Text("${ride.pickupAddress} -> ${ride.dropoffAddress}", style = MaterialTheme.typography.bodySmall)
                            Text("Net: NPR ${ride.driverNetNpr.toInt()} (Fare NPR ${ride.finalFareNpr.toInt()})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DriverProfileAndSettingsScreen(
    driver: DriverProfile,
    complaints: List<Complaint>,
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    onEditRegistration: () -> Unit,
    onOpenSecurity: () -> Unit,
    onSubmitSupport: (String, String) -> Unit,
    onSwitchToCustomer: () -> Unit,
    onSignOut: () -> Unit
) {
    var subject by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Driver Profile & Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Card(shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(driver.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    StatusPill(driver.approvalStatus, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Text("Vehicle: ${driver.vehicleType} • ${driver.vehicleModel} (${driver.vehicleNumber})", style = MaterialTheme.typography.bodySmall)
                Text("License: ${driver.licenseNumber} • Citizenship: ${driver.citizenshipNumber}", style = MaterialTheme.typography.bodySmall)
                Text("Ward ${driver.wardNumber}, ${driver.address}", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = onEditRegistration, modifier = Modifier.fillMaxWidth()) {
                    Text("Update Vehicle & Verification Documents")
                }
            }
        }

        Card(shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onToggleLanguage, modifier = Modifier.fillMaxWidth()) {
                    Text("Switch Language (${if (language == AppLanguage.EN) "English -> नेपाली" else "नेपाली -> English"})")
                }
                OutlinedButton(onClick = onOpenSecurity, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Change Safety PIN & Password Recovery")
                }
                OutlinedButton(onClick = onSwitchToCustomer, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Switch to Customer Portal")
                }
            }
        }

        Card(shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Driver Support & Complaints (${complaints.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Issue details") }, modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = {
                        onSubmitSupport(subject, desc)
                        subject = ""
                        desc = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Submit Support Request") }
            }
        }

        OutlinedButton(
            onClick = onSignOut,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Filled.Logout, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Log Out")
        }
    }
}
