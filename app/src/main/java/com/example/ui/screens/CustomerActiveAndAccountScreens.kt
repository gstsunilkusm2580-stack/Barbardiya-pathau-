package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.ElectricRickshaw
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sos
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.SwapHoriz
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppStrings
import com.example.data.model.AppNotification
import com.example.data.model.CompanySettings
import com.example.data.model.Complaint
import com.example.data.model.CustomerProfile
import com.example.data.model.LatLngPoint
import com.example.data.model.PaymentMethod
import com.example.data.model.Ride
import com.example.data.model.RideStatus
import com.example.data.model.VehicleType
import com.example.ui.components.BarbardiyaTopBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.dialPhone
import com.example.ui.components.shareRideDetails
import com.example.ui.map.BarabardiyaMapView
import com.example.ui.theme.MarigoldAccent

import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.ReceiptLong
import com.example.data.model.ChatMessage
import com.example.data.model.FareOffer

@Composable
fun CustomerActiveRideScreen(
    ride: Ride,
    currentGps: LatLngPoint,
    settings: CompanySettings,
    language: AppLanguage,
    offers: List<FareOffer> = emptyList(),
    chatMessages: List<ChatMessage> = emptyList(),
    currentUserId: String = "",
    onRespondCounterOffer: (accept: Boolean) -> Unit,
    onAcceptDriverOffer: (FareOffer) -> Unit = {},
    onReviseOffer: (String) -> Unit = {},
    onExpireRide: () -> Unit = {},
    onSendChatMessage: (String) -> Unit = {},
    onToggleLiveShare: (Boolean) -> Unit,
    onConfirmPayment: (PaymentMethod) -> Unit,
    onConfirmPaymentWithRef: (PaymentMethod, String) -> Unit = { m, _ -> onConfirmPayment(m) },
    onCancelRide: (String) -> Unit,
    onSubmitRating: (Int, String) -> Unit,
    onSosClick: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val strings = AppStrings.forLanguage(language)
    val status = RideStatus.fromRaw(ride.status)

    var showCancelDialog by remember { mutableStateOf(false) }
    var showChatDialog by remember { mutableStateOf(false) }
    var showReceiptDialog by remember { mutableStateOf(false) }
    var digitalRefInput by remember { mutableStateOf("") }
    var cancelReason by remember { mutableStateOf("Driver taking too long") }
    var selectedStars by remember { mutableIntStateOf(5) }
    var reviewText by remember { mutableStateOf("") }

    val driverLivePoint = if (ride.driverLat != null && ride.driverLng != null) {
        LatLngPoint(ride.driverLat, ride.driverLng)
    } else null

    Column(modifier = Modifier.fillMaxSize()) {
        BarbardiyaTopBar(
            title = "Ride ${ride.rideCode}",
            subtitle = status.name.replace('_', ' '),
            canNavigateBack = true,
            onBack = onBack,
            language = language,
            trailingActions = {
                IconButton(onClick = { showReceiptDialog = true }) {
                    Icon(Icons.Filled.ReceiptLong, contentDescription = strings.rideReceipt)
                }
                IconButton(onClick = { shareRideDetails(context, ride) }) {
                    Icon(Icons.Filled.Share, contentDescription = strings.shareRide)
                }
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
            // Live Map Tracking Driver & Route
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
            ) {
                BarabardiyaMapView(
                    modifier = Modifier.fillMaxSize(),
                    initialCenter = driverLivePoint ?: LatLngPoint(ride.pickupLat, ride.pickupLng),
                    pickupPoint = LatLngPoint(ride.pickupLat, ride.pickupLng),
                    dropoffPoint = LatLngPoint(ride.dropoffLat, ride.dropoffLng),
                    customerLivePoint = if (ride.shareCustomerLiveLocation) currentGps else null,
                    activeDriverPoint = driverLivePoint,
                    activeDriverLabel = ride.driverName,
                    routePoints = listOf(
                        LatLngPoint(ride.pickupLat, ride.pickupLng),
                        LatLngPoint(ride.dropoffLat, ride.dropoffLng)
                    )
                )
            }

            // Driver Arrival Reminder Banner
            if (status == RideStatus.ARRIVING) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                ) {
                    Text(
                        text = "Driver Arrival Reminder: ${ride.driverName ?: "Your driver"} has arrived at ${ride.pickupAddress}.",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            // Multi-driver Competitive Offers & Fare Revision Card while searching
            if (status in listOf(RideStatus.REQUESTED, RideStatus.COUNTER_OFFERED)) {
                RideOffersComparisonCard(
                    ride = ride,
                    offers = offers,
                    onReviseOffer = onReviseOffer,
                    onAcceptDriverOffer = onAcceptDriverOffer,
                    onExpireRide = onExpireRide
                )
            }

            // Counter-Offer Negotiation Card (legacy quick accept)
            if (status == RideStatus.COUNTER_OFFERED) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Driver Counter-Fare Offer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${ride.driverName ?: "Driver"} (${ride.vehicleNumber ?: ""}) proposed NPR ${ride.counterFareNpr?.toInt() ?: ride.offeredFareNpr.toInt()} (your offer: NPR ${ride.offeredFareNpr.toInt()}).",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { onRespondCounterOffer(false) },
                                modifier = Modifier.weight(1f).testTag("reject_counter_offer")
                            ) {
                                Text("Decline")
                            }
                            Button(
                                onClick = { onRespondCounterOffer(true) },
                                modifier = Modifier.weight(1f).testTag("accept_counter_offer")
                            ) {
                                Text("Accept NPR ${ride.counterFareNpr?.toInt() ?: 0}")
                            }
                        }
                    }
                }
            }

            // Driver Details Card (when assigned)
            if (!ride.driverId.isNullOrBlank()) {
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(48.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (ride.vehicleType == VehicleType.AUTO.label)
                                            Icons.Filled.ElectricRickshaw else Icons.Filled.DirectionsBike,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ride.driverName ?: "Assigned Driver", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${ride.vehicleType} • ${ride.vehicleNumber ?: "Verified"}", style = MaterialTheme.typography.bodySmall)
                            }
                            StatusPill(status.name, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { dialPhone(context, ride.driverPhone.orEmpty()) },
                                modifier = Modifier.weight(1f).testTag("call_driver_button")
                            ) {
                                Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.callDriver, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { showChatDialog = true },
                                modifier = Modifier.weight(1f).testTag("customer_chat_button")
                            ) {
                                Icon(Icons.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Chat", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { shareRideDetails(context, ride) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Share", maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Ride Details & Live Sharing Toggle
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Trip Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Pickup: ${ride.pickupAddress}", style = MaterialTheme.typography.bodySmall)
                    Text("Drop-off: ${ride.dropoffAddress}", style = MaterialTheme.typography.bodySmall)
                    Text("Distance: ${ride.distanceKm} km • Fare: NPR ${ride.finalFareNpr.toInt()} (${ride.paymentMethod} • ${ride.paymentStatus})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    if (status != RideStatus.COMPLETED && status != RideStatus.CANCELLED) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Share my live location with driver", style = MaterialTheme.typography.bodySmall)
                            Switch(
                                checked = ride.shareCustomerLiveLocation,
                                onCheckedChange = onToggleLiveShare
                            )
                        }
                    }
                }
            }

            // Payment Screen section when Completed
            if (status == RideStatus.COMPLETED) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Payment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Ride Completed • Payment (${ride.paymentStatus})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text("Final Fare: NPR ${ride.finalFareNpr.toInt()}", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                        if (ride.paymentStatus != "PAID") {
                            OutlinedTextField(
                                value = digitalRefInput,
                                onValueChange = { digitalRefInput = it },
                                label = { Text("eSewa / Khalti Tx Ref (optional for Cash/Wallet)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (settings.cashEnabled) {
                                    Button(onClick = { onConfirmPayment(PaymentMethod.CASH) }, modifier = Modifier.weight(1f)) {
                                        Text("Cash", maxLines = 1)
                                    }
                                }
                                OutlinedButton(onClick = { onConfirmPayment(PaymentMethod.WALLET) }, modifier = Modifier.weight(1f)) {
                                    Text("Wallet", maxLines = 1)
                                }
                                if (settings.esewaEnabled) {
                                    OutlinedButton(onClick = { onConfirmPaymentWithRef(PaymentMethod.ESEWA, digitalRefInput) }, modifier = Modifier.weight(1f)) {
                                        Text("eSewa", maxLines = 1)
                                    }
                                }
                                if (settings.khaltiEnabled) {
                                    OutlinedButton(onClick = { onConfirmPaymentWithRef(PaymentMethod.KHALTI, digitalRefInput) }, modifier = Modifier.weight(1f)) {
                                        Text("Khalti", maxLines = 1)
                                    }
                                }
                            }
                        } else {
                            Text("Payment confirmed via ${ride.paymentMethod}.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF15803D))
                        }
                        OutlinedButton(onClick = { showReceiptDialog = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("View / Download PDF Receipt")
                        }
                    }
                }

                // Customer Rating & Review Screen section
                if (ride.driverRating == null) {
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Rate Your Driver", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                (1..5).forEach { star ->
                                    IconButton(onClick = { selectedStars = star }) {
                                        Icon(
                                            imageVector = Icons.Filled.Star,
                                            contentDescription = "$star stars",
                                            tint = if (star <= selectedStars) MarigoldAccent else MaterialTheme.colorScheme.outline,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = reviewText,
                                onValueChange = { reviewText = it },
                                label = { Text("Share feedback (optional)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { onSubmitRating(selectedStars, reviewText) },
                                modifier = Modifier.fillMaxWidth().testTag("submit_driver_rating_button")
                            ) {
                                Text("Submit Rating")
                            }
                        }
                    }
                } else {
                    Card(shape = RoundedCornerShape(16.dp)) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color(0xFF15803D))
                            Spacer(Modifier.width(8.dp))
                            Text("You rated this ride ${ride.driverRating}/5 stars.")
                        }
                    }
                }
            }

            // Cancel Option while active
            if (status in listOf(RideStatus.REQUESTED, RideStatus.COUNTER_OFFERED, RideStatus.ACCEPTED, RideStatus.ARRIVING)) {
                OutlinedButton(
                    onClick = { showCancelDialog = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth().testTag("customer_cancel_ride_button")
                ) {
                    Icon(Icons.Filled.Cancel, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(strings.cancelRide)
                }
            }
        }
    }

    if (showCancelDialog) {
        val reasons = listOf(
            "Driver taking too long",
            "Changed travel plan",
            "Entered wrong location",
            "Found another ride"
        )
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            title = { Text("Cancel Ride") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Select cancellation reason:")
                    reasons.forEach { reason ->
                        FilterChip(
                            selected = cancelReason == reason,
                            onClick = { cancelReason = reason },
                            label = { Text(reason) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCancelDialog = false
                        onCancelRide(cancelReason)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Confirm Cancel")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelDialog = false }) { Text("Keep Ride") }
            }
        )
    }

    if (showChatDialog) {
        RideChatDialog(
            rideCode = ride.rideCode,
            messages = chatMessages,
            currentUserId = currentUserId,
            onSendMessage = onSendChatMessage,
            onDismiss = { showChatDialog = false }
        )
    }

    if (showReceiptDialog) {
        RideReceiptDialog(ride = ride, onDismiss = { showReceiptDialog = false })
    }
}

@Composable
fun CustomerHistoryScreen(
    rides: List<Ride>,
    language: AppLanguage,
    onSelectRide: (Ride) -> Unit,
    onRebookRide: (Ride) -> Unit = {}
) {
    Column(modifier = Modifier.fillMaxSize()) {
        BarbardiyaTopBar(
            title = AppStrings.forLanguage(language).rideHistory,
            subtitle = "${rides.size} total rides",
            language = language
        )
        if (rides.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    icon = Icons.Filled.History,
                    title = "No rides yet",
                    subtitle = "Book your first Bike or Auto ride inside Barabardiya Municipality."
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(rides, key = { it.id }) { ride ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectRide(ride) },
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${ride.rideCode} • ${ride.vehicleType}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                StatusPill(ride.status, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Text("From: ${ride.pickupAddress}", style = MaterialTheme.typography.bodySmall)
                            Text("To: ${ride.dropoffAddress}", style = MaterialTheme.typography.bodySmall)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Fare: NPR ${ride.finalFareNpr.toInt()} (${ride.paymentMethod})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                TextButton(onClick = { onRebookRide(ride) }) {
                                    Text("Rebook")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationsScreen(
    notifications: List<AppNotification>,
    language: AppLanguage,
    onMarkRead: (String) -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        BarbardiyaTopBar(
            title = AppStrings.forLanguage(language).notifications,
            canNavigateBack = true,
            onBack = onBack,
            language = language
        )
        if (notifications.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    icon = Icons.Filled.Notifications,
                    title = "All caught up",
                    subtitle = "Ride updates, fare offers, and safety alerts will appear here."
                )
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(notifications, key = { it.id }) { n ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onMarkRead(n.id) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (n.read) MaterialTheme.colorScheme.surface
                            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text(n.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                StatusPill(n.type, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                            Text(n.body, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerProfileAndSettingsScreen(
    profile: CustomerProfile?,
    userEmail: String,
    userDisplayName: String,
    complaints: List<Complaint>,
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    onSaveProfile: (name: String, phone: String, verified: Boolean, ward: Int, address: String) -> Unit,
    onSubmitSupport: (subject: String, description: String) -> Unit,
    onOpenSecurity: () -> Unit,
    onSwitchToDriver: () -> Unit,
    onOpenAdminPortal: () -> Unit,
    isAdminVerified: Boolean,
    onOpenWallet: () -> Unit = {},
    onOpenPlanner: () -> Unit = {},
    onSignOut: () -> Unit
) {
    var fullName by remember(profile) { mutableStateOf(profile?.fullName?.ifBlank { userDisplayName } ?: userDisplayName) }
    var phone by remember(profile) { mutableStateOf(profile?.phone.orEmpty()) }
    var phoneVerified by remember(profile) { mutableStateOf(profile?.phoneVerified ?: false) }
    var wardText by remember(profile) { mutableStateOf((profile?.wardNumber ?: 6L).toString()) }
    var address by remember(profile) { mutableStateOf(profile?.address ?: "Jayanagar, Barabardiya-6") }
    var showOtpDialog by remember { mutableStateOf(false) }

    var supportSubject by remember { mutableStateOf("") }
    var supportDesc by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Profile & Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        // Profile Card
        Card(shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(userEmail, style = MaterialTheme.typography.labelLarge)
                        Text(
                            if (phoneVerified) "Mobile Verified: $phone" else "Mobile Verification Pending",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (phoneVerified) Color(0xFF15803D) else MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it; phoneVerified = false },
                        label = { Text("Mobile Number") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = { showOtpDialog = true }, modifier = Modifier.testTag("open_customer_otp")) {
                        Icon(Icons.Filled.PhoneAndroid, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Verify")
                    }
                }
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
                        label = { Text("Tole / Chowk") },
                        modifier = Modifier.weight(1f)
                    )
                }
                Button(
                    onClick = {
                        onSaveProfile(
                            fullName,
                            phone,
                            phoneVerified,
                            (wardText.toIntOrNull() ?: 6).coerceIn(1, 11),
                            address
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("save_customer_profile_button")
                ) {
                    Text("Save Customer Profile")
                }
            }
        }

        // Settings & Portal Controls
        Card(shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("App Settings & Portals", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = onToggleLanguage, modifier = Modifier.fillMaxWidth()) {
                    Text("Switch Language (${if (language == AppLanguage.EN) "English -> नेपाली" else "नेपाली -> English"})")
                }
                OutlinedButton(onClick = onOpenWallet, modifier = Modifier.fillMaxWidth()) {
                    Text("Wallet, Top-ups & Payment History")
                }
                OutlinedButton(onClick = onOpenPlanner, modifier = Modifier.fillMaxWidth()) {
                    Text("Saved Places, Family, Scheduled & Lost/Found")
                }
                OutlinedButton(onClick = onOpenSecurity, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Change Safety PIN & Password Recovery")
                }
                OutlinedButton(onClick = onSwitchToDriver, modifier = Modifier.fillMaxWidth().testTag("switch_to_driver_button")) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Switch to Driver Partner Portal")
                }
                if (isAdminVerified) {
                    Button(onClick = onOpenAdminPortal, modifier = Modifier.fillMaxWidth().testTag("open_admin_portal_button")) {
                        Text("Open BARBARDIYA PATHAO Admin Console")
                    }
                }
            }
        }

        // Customer Support & Complaints
        Card(shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Customer Support & Complaints (${complaints.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                OutlinedTextField(value = supportSubject, onValueChange = { supportSubject = it }, label = { Text("Subject") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = supportDesc, onValueChange = { supportDesc = it }, label = { Text("Describe issue") }, modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = {
                        onSubmitSupport(supportSubject, supportDesc)
                        supportSubject = ""
                        supportDesc = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Submit Ticket")
                }
                complaints.take(3).forEach { c ->
                    Text("• ${c.subject} [${c.status}]", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        OutlinedButton(
            onClick = onSignOut,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth().testTag("customer_logout_button")
        ) {
            Icon(Icons.Filled.Logout, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Log Out")
        }
    }

    if (showOtpDialog) {
        PhoneOtpVerificationDialog(
            initialPhone = phone,
            onVerified = { verifiedPhone ->
                phone = verifiedPhone
                phoneVerified = true
                showOtpDialog = false
                onSaveProfile(fullName, verifiedPhone, true, (wardText.toIntOrNull() ?: 6).coerceIn(1, 11), address)
            },
            onDismiss = { showOtpDialog = false }
        )
    }
}
