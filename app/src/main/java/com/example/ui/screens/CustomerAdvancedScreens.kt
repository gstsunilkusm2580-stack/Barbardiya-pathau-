package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.geo.MunicipalityGeofence
import com.example.core.i18n.AppLanguage
import com.example.data.export.ReportExporter
import com.example.data.model.ChatMessage
import com.example.data.model.CustomerProfile
import com.example.data.model.FareOffer
import com.example.data.model.LostAndFound
import com.example.data.model.PassengerProfile
import com.example.data.model.PayoutOrRefundRequest
import com.example.data.model.PlaceSuggestion
import com.example.data.model.PromotionCampaign
import com.example.data.model.Ride
import com.example.data.model.SavedPlace
import com.example.data.model.ScheduledRide
import com.example.data.model.Wallet
import com.example.data.model.WalletTransaction
import com.example.ui.components.BarbardiyaTopBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.MarigoldAccent
import kotlinx.coroutines.delay

@Composable
fun CustomerWalletAndPaymentsScreen(
    wallet: Wallet?,
    transactions: List<WalletTransaction>,
    payoutRequests: List<PayoutOrRefundRequest>,
    rides: List<Ride>,
    language: AppLanguage,
    onSubmitTopUpOrRefund: (type: String, amountText: String, provider: String, accountDetails: String, rideId: String?) -> Unit,
    onBack: () -> Unit
) {
    var topUpAmt by remember { mutableStateOf("500") }
    var topUpProvider by remember { mutableStateOf("ESEWA") }
    var topUpRef by remember { mutableStateOf("") }
    var refundAmt by remember { mutableStateOf("100") }
    var refundReason by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) }

    val totalBalance = (wallet?.balanceNpr ?: 0.0) + (wallet?.refundBalanceNpr ?: 0.0) + (wallet?.promoCreditsNpr ?: 0.0)

    Column(modifier = Modifier.fillMaxSize()) {
        BarbardiyaTopBar(
            title = if (language == AppLanguage.EN) "Wallet & Payments" else "वालेट र भुक्तानी",
            subtitle = "NPR ${totalBalance.toInt()} Available",
            canNavigateBack = true,
            onBack = onBack,
            language = language
        )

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
                            Text("BARBARDIYA PATHAO Wallet", color = Color.White, style = MaterialTheme.typography.titleMedium)
                        }
                        Text("NPR ${totalBalance.toInt()}", color = Color.White, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Main: NPR ${(wallet?.balanceNpr ?: 0.0).toInt()} • Refunds: NPR ${(wallet?.refundBalanceNpr ?: 0.0).toInt()} • Promo: NPR ${(wallet?.promoCreditsNpr ?: 0.0).toInt()}",
                            color = Color.White.copy(alpha = 0.9f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        label = { Text("Top-up / Refund") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        label = { Text("Payment Ledger (${transactions.size + rides.count { it.paymentStatus == "PAID" }})") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (selectedTab == 0) {
                item {
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Request Wallet Top-up", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Send via eSewa / Khalti and enter transaction reference for instant admin verification.", style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("ESEWA", "KHALTI").forEach { p ->
                                    FilterChip(selected = topUpProvider == p, onClick = { topUpProvider = p }, label = { Text(p) })
                                }
                            }
                            OutlinedTextField(
                                value = topUpAmt,
                                onValueChange = { topUpAmt = it },
                                label = { Text("Amount (NPR)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = topUpRef,
                                onValueChange = { topUpRef = it },
                                label = { Text("$topUpProvider Tx Reference / Sender Phone") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    onSubmitTopUpOrRefund("CUSTOMER_TOPUP", topUpAmt, topUpProvider, topUpRef, null)
                                    topUpRef = ""
                                },
                                modifier = Modifier.fillMaxWidth().testTag("submit_wallet_topup_button")
                            ) { Text("Submit Top-up Request") }
                        }
                    }
                }

                item {
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Request Ride Refund", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = refundAmt,
                                onValueChange = { refundAmt = it },
                                label = { Text("Refund Amount (NPR)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = refundReason,
                                onValueChange = { refundReason = it },
                                label = { Text("Ride Code & Refund Reason") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedButton(
                                onClick = {
                                    onSubmitTopUpOrRefund("RIDE_REFUND", refundAmt, "WALLET", refundReason, rides.firstOrNull()?.id)
                                    refundReason = ""
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Request Refund to Wallet") }
                        }
                    }
                }

                if (payoutRequests.isNotEmpty()) {
                    item {
                        Text("Recent Top-up & Refund Requests", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    items(payoutRequests, key = { it.id }) { req ->
                        Card(shape = RoundedCornerShape(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${req.requestType.replace('_', ' ')} • NPR ${req.amountNpr.toInt()}", style = MaterialTheme.typography.labelLarge)
                                    Text("${req.provider} • ${req.accountDetails}", style = MaterialTheme.typography.bodySmall)
                                }
                                StatusPill(req.status, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }
                    }
                }
            } else {
                if (transactions.isEmpty() && rides.none { it.paymentStatus != "PENDING" }) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.AccountBalanceWallet,
                            title = "No transactions yet",
                            subtitle = "Wallet top-ups, refunds, and ride payments will appear here."
                        )
                    }
                }
                items(transactions, key = { it.id }) { tx ->
                    Card(shape = RoundedCornerShape(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tx.description.ifBlank { tx.txType }, style = MaterialTheme.typography.labelLarge)
                                Text("${tx.paymentMethod} • Ref: ${tx.referenceCode}", style = MaterialTheme.typography.bodySmall)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("NPR ${tx.amountNpr.toInt()}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                StatusPill(tx.status, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                    }
                }
                items(rides.filter { it.paymentStatus != "PENDING" }, key = { "r_${it.id}" }) { ride ->
                    Card(shape = RoundedCornerShape(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Ride ${ride.rideCode} (${ride.vehicleType})", style = MaterialTheme.typography.labelLarge)
                                Text("${ride.pickupAddress} -> ${ride.dropoffAddress}", style = MaterialTheme.typography.bodySmall)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("NPR ${ride.finalFareNpr.toInt()}", fontWeight = FontWeight.Bold)
                                StatusPill("${ride.paymentMethod} ${ride.paymentStatus}", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerPlannerHubScreen(
    customer: CustomerProfile?,
    savedPlaces: List<SavedPlace>,
    familyProfiles: List<PassengerProfile>,
    scheduledRides: List<ScheduledRide>,
    lostAndFound: List<LostAndFound>,
    promotions: List<PromotionCampaign>,
    highContrastMode: Boolean,
    language: AppLanguage,
    onSavePlace: (label: String, category: String, place: PlaceSuggestion) -> Unit,
    onDeletePlace: (String) -> Unit,
    onUseSavedPlaceAsDestination: (SavedPlace) -> Unit,
    onAddFamilyMember: (name: String, phone: String, relation: String, trustedEmergency: Boolean) -> Unit,
    onDeleteFamilyMember: (String) -> Unit,
    onCreateScheduledRide: (dateTime: String, recurringRule: String) -> Unit,
    onCancelScheduledRide: (String) -> Unit,
    onSubmitLostAndFound: (item: String, desc: String, phone: String) -> Unit,
    onToggleHighContrast: (Boolean) -> Unit,
    onRequestAccountDeletion: () -> Unit,
    onBack: () -> Unit
) {
    var activeSection by remember { mutableIntStateOf(0) }
    val tabs = listOf("Places", "Family", "Schedule", "Lost&Found", "Safety/Data")

    var placeLabel by remember { mutableStateOf("") }
    var placeCategory by remember { mutableStateOf("HOME") }
    var selectedCurated by remember {
        mutableStateOf(MunicipalityGeofence.CURATED_PLACES.first { it.insideMunicipality })
    }

    var famName by remember { mutableStateOf("") }
    var famPhone by remember { mutableStateOf("") }
    var famRelation by remember { mutableStateOf("Family") }
    var famTrusted by remember { mutableStateOf(true) }

    var schedDate by remember { mutableStateOf("Tomorrow 08:30 AM") }
    var schedRule by remember { mutableStateOf("DAILY") }

    var lostItem by remember { mutableStateOf("") }
    var lostDesc by remember { mutableStateOf("") }
    var lostPhone by remember { mutableStateOf(customer?.phone.orEmpty()) }
    var confirmDeleteDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        BarbardiyaTopBar(
            title = if (language == AppLanguage.EN) "Travel Planner & Safety" else "यात्रा योजना र सुरक्षा",
            subtitle = "Barabardiya Saved Places, Family & Privacy",
            canNavigateBack = true,
            onBack = onBack,
            language = language
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tabs.forEachIndexed { idx, label ->
                FilterChip(
                    selected = activeSection == idx,
                    onClick = { activeSection = idx },
                    label = { Text(label, maxLines = 1) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeSection) {
                0 -> {
                    item {
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.BookmarkAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Save Barabardiya Location", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                OutlinedTextField(value = placeLabel, onValueChange = { placeLabel = it }, label = { Text("Label (e.g., Home, School, Office)") }, modifier = Modifier.fillMaxWidth())
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("HOME", "WORK", "FAVORITE").forEach { cat ->
                                        FilterChip(selected = placeCategory == cat, onClick = { placeCategory = cat }, label = { Text(cat) })
                                    }
                                }
                                Text("Select Chowk / Ward inside Barabardiya:", style = MaterialTheme.typography.labelMedium)
                                MunicipalityGeofence.CURATED_PLACES.filter { it.insideMunicipality }.take(6).forEach { p ->
                                    FilterChip(
                                        selected = selectedCurated.id == p.id,
                                        onClick = { selectedCurated = p },
                                        label = { Text(p.name) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Button(
                                    onClick = {
                                        onSavePlace(placeLabel.ifBlank { placeCategory }, placeCategory, selectedCurated)
                                        placeLabel = ""
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Save Place Inside Municipality") }
                            }
                        }
                    }
                    items(savedPlaces, key = { it.id }) { sp ->
                        Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.clickable { onUseSavedPlaceAsDestination(sp) }) {
                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${sp.label} (${sp.category})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text(sp.address, style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(onClick = { onDeletePlace(sp.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.GroupAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Family & Emergency Contacts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                OutlinedTextField(value = famName, onValueChange = { famName = it }, label = { Text("Passenger Name") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = famPhone, onValueChange = { famPhone = it }, label = { Text("Phone (+977)") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = famRelation, onValueChange = { famRelation = it }, label = { Text("Relation (Family, Friend, Parent)") }, modifier = Modifier.fillMaxWidth())
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Trusted Emergency SOS Contact", style = MaterialTheme.typography.bodySmall)
                                    Switch(checked = famTrusted, onCheckedChange = { famTrusted = it })
                                }
                                Button(
                                    onClick = {
                                        if (famName.isNotBlank()) {
                                            onAddFamilyMember(famName, famPhone, famRelation, famTrusted)
                                            famName = ""
                                            famPhone = ""
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Add Family / Passenger Profile") }
                            }
                        }
                    }
                    items(familyProfiles, key = { it.id }) { fp ->
                        Card(shape = RoundedCornerShape(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${fp.name} (${fp.relation})", style = MaterialTheme.typography.labelLarge)
                                    Text("${fp.phone} ${if (fp.trustedEmergency) "• Trusted SOS" else ""}", style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(onClick = { onDeleteFamilyMember(fp.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                2 -> {
                    item {
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Schedule Current Route", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                OutlinedTextField(value = schedDate, onValueChange = { schedDate = it }, label = { Text("Date & Time (e.g., Mon 07:30 AM)") }, modifier = Modifier.fillMaxWidth())
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("ONCE", "DAILY", "WEEKDAYS").forEach { rule ->
                                        FilterChip(selected = schedRule == rule, onClick = { schedRule = rule }, label = { Text(rule) })
                                    }
                                }
                                Button(
                                    onClick = { onCreateScheduledRide(schedDate, schedRule) },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Save Scheduled Ride") }
                            }
                        }
                    }
                    items(scheduledRides, key = { it.id }) { sr ->
                        Card(shape = RoundedCornerShape(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${sr.scheduledDateTime} • ${sr.recurringRule}", style = MaterialTheme.typography.labelLarge)
                                    Text("${sr.vehicleType}: ${sr.pickupAddress} -> ${sr.dropoffAddress}", style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(onClick = { onCancelScheduledRide(sr.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Cancel", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                3 -> {
                    item {
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Inventory2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Report Lost & Found Item", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                OutlinedTextField(value = lostItem, onValueChange = { lostItem = it }, label = { Text("Lost Item Name") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = lostDesc, onValueChange = { lostDesc = it }, label = { Text("Description & Ride Details") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = lostPhone, onValueChange = { lostPhone = it }, label = { Text("Contact Phone") }, modifier = Modifier.fillMaxWidth())
                                Button(
                                    onClick = {
                                        if (lostItem.isNotBlank()) {
                                            onSubmitLostAndFound(lostItem, lostDesc, lostPhone)
                                            lostItem = ""
                                            lostDesc = ""
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Submit Lost Item Report") }
                            }
                        }
                    }
                    items(lostAndFound, key = { it.id }) { lf ->
                        Card(shape = RoundedCornerShape(14.dp)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(lf.itemTitle, style = MaterialTheme.typography.labelLarge)
                                    StatusPill(lf.status, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                                }
                                Text(lf.description, style = MaterialTheme.typography.bodySmall)
                                lf.adminNote?.let { Text("Admin: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
                            }
                        }
                    }
                }

                else -> {
                    item {
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.LocalOffer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Referral & Active Promos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                Text("Your Referral Code: ${customer?.referralCode?.ifBlank { "BP-SHARE" } ?: "BP-SHARE"}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                promotions.filter { it.active }.forEach { promo ->
                                    Text("• ${promo.code}: ${promo.title} (-NPR ${promo.discountNpr.toInt()})", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    item {
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Accessibility, Privacy & Account Deletion", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("High-Contrast Accessibility Mode", style = MaterialTheme.typography.labelLarge)
                                        Text("Enhances text legibility and borders", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Switch(checked = highContrastMode, onCheckedChange = onToggleHighContrast)
                                }
                                Text("Location Privacy: Your GPS is used strictly to verify Barabardiya Municipality boundaries and route your assigned ride.", style = MaterialTheme.typography.bodySmall)
                                Text("Account Status: ${customer?.accountStatus ?: "ACTIVE"}", style = MaterialTheme.typography.labelMedium)
                                OutlinedButton(
                                    onClick = { confirmDeleteDialog = true },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.Warning, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Request Customer Account Deletion")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmDeleteDialog) {
        AlertDialog(
            onDismissRequest = { confirmDeleteDialog = false },
            title = { Text("Request Account Deletion?") },
            text = { Text("Your profile will be marked DELETION_REQUESTED and queued for BARBARDIYA PATHAO administrator removal.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteDialog = false
                        onRequestAccountDeletion()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Submit Request") }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun RideOffersComparisonCard(
    ride: Ride,
    offers: List<FareOffer>,
    onReviseOffer: (String) -> Unit,
    onAcceptDriverOffer: (FareOffer) -> Unit,
    onExpireRide: () -> Unit
) {
    var reviseInput by remember(ride.offeredFareNpr) { mutableStateOf(ride.offeredFareNpr.toInt().toString()) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(ride.id, ride.status) {
        while (true) {
            nowMs = System.currentTimeMillis()
            if (ride.expiresAtEpochMs > 0L && nowMs > ride.expiresAtEpochMs) {
                onExpireRide()
                break
            }
            delay(5000L)
        }
    }

    val remainingSec = if (ride.expiresAtEpochMs > 0L) ((ride.expiresAtEpochMs - nowMs) / 1000L).coerceAtLeast(0L) else 0L
    val pendingOffers = offers.filter { it.status == "PENDING" }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Live Fare Negotiation (${pendingOffers.size} offers)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (remainingSec > 0) {
                    StatusPill("${remainingSec / 60}m ${remainingSec % 60}s", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                }
            }
            Text("Your Offer: NPR ${ride.offeredFareNpr.toInt()} • Suggested: NPR ${ride.suggestedFareNpr.toInt()}", style = MaterialTheme.typography.bodySmall)

            if (!ride.fareLocked) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = reviseInput,
                        onValueChange = { reviseInput = it.filter { c -> c.isDigit() } },
                        label = { Text("Revise Offer (NPR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = { onReviseOffer(reviseInput) }) {
                        Text("Update")
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = Color(0xFF15803D), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Agreed Fare Locked: NPR ${ride.finalFareNpr.toInt()}", style = MaterialTheme.typography.labelMedium, color = Color(0xFF15803D))
                }
            }

            if (pendingOffers.isNotEmpty()) {
                HorizontalDivider()
                pendingOffers.forEach { offer ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${offer.driverName} (${offer.vehicleNumber})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Star, contentDescription = null, tint = MarigoldAccent, modifier = Modifier.size(14.dp))
                                    Text("${offer.driverRating} • ${offer.distanceToPickupKm} km (${offer.etaMinutes} min)", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Button(
                                onClick = { onAcceptDriverOffer(offer) },
                                modifier = Modifier.testTag("accept_offer_${offer.driverId}")
                            ) {
                                Text("NPR ${offer.proposedFareNpr.toInt()}")
                            }
                        }
                    }
                }
            }
            ride.negotiationLog?.let { log ->
                Text("History: $log", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun RideChatDialog(
    rideCode: String,
    messages: List<ChatMessage>,
    currentUserId: String,
    onSendMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var msgText by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Chat, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("In-Ride Chat • $rideCode")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 240.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (messages.isEmpty()) {
                        item {
                            Text("Send a quick message to coordinate pickup inside Barabardiya.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    items(messages, key = { it.id }) { m ->
                        val mine = m.senderId == currentUserId
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (mine) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("${m.senderName} (${m.senderRole})", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Text(m.text, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = msgText,
                        onValueChange = { msgText = it },
                        placeholder = { Text("Type message...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        if (msgText.isNotBlank()) {
                            onSendMessage(msgText)
                            msgText = ""
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun RideReceiptDialog(
    ride: Ride,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val receiptText = remember(ride) { ReportExporter.buildRideReceiptText(ride) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Digital Ride Receipt")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(receiptText, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                val pdf = ReportExporter.exportRideReceiptPdf(context, ride)
                ReportExporter.shareExportedFile(
                    context = context,
                    file = pdf,
                    mimeType = "application/pdf",
                    subject = "BARBARDIYA PATHAO Receipt ${ride.rideCode}"
                )
            }) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("PDF Receipt")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(android.content.Intent.EXTRA_TEXT, receiptText)
                    }
                    context.startActivity(android.content.Intent.createChooser(shareIntent, "Share Ride Receipt"))
                }) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share")
                }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}
