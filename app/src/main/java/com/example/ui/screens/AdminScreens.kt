package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.ElectricRickshaw
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.geo.MunicipalityGeofence
import com.example.core.i18n.AppLanguage
import com.example.data.model.AdminAuditLog
import com.example.data.model.AdminUser
import com.example.data.model.ApprovalStatus
import com.example.data.model.CompanyExpense
import com.example.data.model.CompanySettings
import com.example.data.model.Complaint
import com.example.data.model.CustomerProfile
import com.example.data.model.DriverPresence
import com.example.data.model.DriverProfile
import com.example.data.model.LostAndFound
import com.example.data.model.PayoutOrRefundRequest
import com.example.data.model.PromotionCampaign
import com.example.data.model.Ride
import com.example.data.model.RideStatus
import com.example.data.model.VehicleType
import com.example.ui.components.BarbardiyaTopBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.map.BarabardiyaMapView
import com.example.ui.theme.MarigoldAccent

@Composable
fun AdminUnauthorizedScreen(
    userEmail: String,
    onSwitchToCustomer: () -> Unit,
    onSignOut: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.GppBad,
                    contentDescription = "Access Denied",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(56.dp)
                )
                Text(
                    text = "Company Admin Access Restricted",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
                Text(
                    text = "Signed in as $userEmail. Only pre-authorized BARBARDIYA PATHAO company Gmail accounts can enter the Company Admin Console.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(onClick = onSwitchToCustomer, modifier = Modifier.fillMaxWidth()) {
                    Text("Return to Customer App")
                }
                OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                    Text("Sign Out & Switch Google Account")
                }
            }
        }
    }
}

@Composable
fun AdminConsoleRootScreen(
    userEmail: String,
    customers: List<CustomerProfile>,
    drivers: List<DriverProfile>,
    liveDrivers: List<DriverPresence>,
    rides: List<Ride>,
    complaints: List<Complaint>,
    settings: CompanySettings,
    language: AppLanguage,
    adminUsers: List<AdminUser> = emptyList(),
    payouts: List<PayoutOrRefundRequest> = emptyList(),
    lostAndFound: List<LostAndFound> = emptyList(),
    auditLogs: List<AdminAuditLog> = emptyList(),
    expenses: List<CompanyExpense> = emptyList(),
    promotions: List<PromotionCampaign> = emptyList(),
    onApproveDriver: (String, Boolean, String?) -> Unit,
    onSuspendDriver: (DriverProfile) -> Unit = {},
    onToggleCustomerStatus: (CustomerProfile) -> Unit,
    onSaveSettings: (CompanySettings) -> Unit,
    onResolveComplaint: (String, String, String) -> Unit,
    onBroadcastNotification: (String, String, String, String) -> Unit,
    onVerifyRidePayment: (Ride) -> Unit = {},
    onProcessPayout: (PayoutOrRefundRequest, Boolean, String) -> Unit = { _, _, _ -> },
    onResolveLostFound: (String, String, String) -> Unit = { _, _, _ -> },
    onCreatePromo: (String, String, String, String, String, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onTogglePromo: (String, Boolean) -> Unit = { _, _ -> },
    onAddExpense: (String, String, String) -> Unit = { _, _, _ -> },
    onSaveAdminUser: (String, String, String, String, List<String>, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onRecordAudit: (String, String) -> Unit = { _, _ -> },
    onSwitchToCustomer: () -> Unit,
    onSignOut: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            BarbardiyaTopBar(
                title = "BARBARDIYA PATHAO Admin",
                subtitle = userEmail,
                language = language
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Filled.Analytics, contentDescription = "Overview") },
                    label = { Text("Dashboard") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Filled.People, contentDescription = "Users & Drivers") },
                    label = { Text("Users") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Filled.AccountBalance, contentDescription = "Finance") },
                    label = { Text("Finance") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Filled.Insights, contentDescription = "Governance & Heatmap") },
                    label = { Text("Ops") }
                )
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    icon = { Icon(Icons.Filled.Settings, contentDescription = "Settings") },
                    label = { Text("Settings") }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (selectedTab) {
                0 -> AdminDashboardTab(customers, drivers, rides, complaints)
                1 -> AdminUsersAndDriversTab(
                    customers = customers,
                    drivers = drivers,
                    onApproveDriver = onApproveDriver,
                    onSuspendDriver = onSuspendDriver,
                    onToggleCustomerStatus = onToggleCustomerStatus
                )
                2 -> AdminFinanceAndPayoutsTab(
                    rides = rides,
                    payouts = payouts,
                    expenses = expenses,
                    onVerifyRidePayment = onVerifyRidePayment,
                    onProcessPayout = onProcessPayout,
                    onAddExpense = onAddExpense,
                    onExportRecorded = { fmt ->
                        onRecordAudit("EXPORT_FINANCIAL_$fmt", "Exported $fmt financial report")
                    }
                )
                3 -> AdminOperationsAndRbacTab(
                    customers = customers,
                    drivers = drivers,
                    rides = rides,
                    adminUsers = adminUsers,
                    lostAndFound = lostAndFound,
                    promotions = promotions,
                    auditLogs = auditLogs,
                    onResolveLostFound = onResolveLostFound,
                    onCreatePromo = onCreatePromo,
                    onTogglePromo = onTogglePromo,
                    onSaveAdminUser = onSaveAdminUser
                )
                else -> AdminSettingsAndSupportTab(
                    userEmail = userEmail,
                    settings = settings,
                    liveDrivers = liveDrivers,
                    rides = rides,
                    complaints = complaints,
                    customers = customers,
                    drivers = drivers,
                    onSaveSettings = onSaveSettings,
                    onResolveComplaint = onResolveComplaint,
                    onBroadcastNotification = onBroadcastNotification,
                    onSwitchToCustomer = onSwitchToCustomer,
                    onSignOut = onSignOut
                )
            }
        }
    }
}

@Composable
private fun AdminDashboardTab(
    customers: List<CustomerProfile>,
    drivers: List<DriverProfile>,
    rides: List<Ride>,
    complaints: List<Complaint>
) {
    val bikeDrivers = drivers.count { it.vehicleType == VehicleType.BIKE.label }
    val autoDrivers = drivers.count { it.vehicleType == VehicleType.AUTO.label }
    val pendingApprovals = drivers.count { it.approvalStatus == ApprovalStatus.PENDING.name }
    val activeRides = rides.count {
        it.status in listOf(
            RideStatus.REQUESTED.name,
            RideStatus.COUNTER_OFFERED.name,
            RideStatus.ACCEPTED.name,
            RideStatus.ARRIVING.name,
            RideStatus.IN_PROGRESS.name
        )
    }
    val completedRides = rides.filter { it.status == RideStatus.COMPLETED.name }
    val cancelledCount = rides.count { it.status == RideStatus.CANCELLED.name }
    val grossRevenue = completedRides.sumOf { it.finalFareNpr }
    val companyCommission = completedRides.sumOf { it.commissionNpr }
    val driverPayout = completedRides.sumOf { it.driverNetNpr }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Operations & Analytics", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            AdminKpiCard("Customers", "${customers.size}", "Registered", Modifier.weight(1f))
            AdminKpiCard("Drivers", "${drivers.size}", "$bikeDrivers Bike • $autoDrivers Auto", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            AdminKpiCard("Pending KYC", "$pendingApprovals", "Awaiting approval", Modifier.weight(1f))
            AdminKpiCard("Active Rides", "$activeRides", "${completedRides.size} Done • $cancelledCount Cancel", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            AdminKpiCard("Company Comm.", "NPR ${companyCommission.toInt()}", "Gross NPR ${grossRevenue.toInt()}", Modifier.weight(1f))
            AdminKpiCard("Driver Payout", "NPR ${driverPayout.toInt()}", "${complaints.count { it.status == "OPEN" }} Open Tickets", Modifier.weight(1f))
        }

        // Ride Breakdown Bar Chart
        Card(shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Ride Analytics Breakdown", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                val maxVal = listOf(activeRides, completedRides.size, cancelledCount, 1).max().toFloat()
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                ) {
                    val barW = size.width / 5f
                    val items = listOf(
                        Triple(activeRides.toFloat(), Color(0xFF0F766E), 0.5f),
                        Triple(completedRides.size.toFloat(), Color(0xFF15803D), 2f),
                        Triple(cancelledCount.toFloat(), Color(0xFFC62828), 3.5f)
                    )
                    items.forEach { (value, color, xIdx) ->
                        val h = ((value / maxVal) * (size.height - 16f)).coerceAtLeast(8f)
                        drawRect(
                            color = color,
                            topLeft = Offset(xIdx * barW, size.height - h),
                            size = Size(barW, h)
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    Text("Active ($activeRides)", style = MaterialTheme.typography.labelSmall)
                    Text("Completed (${completedRides.size})", style = MaterialTheme.typography.labelSmall)
                    Text("Cancelled ($cancelledCount)", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun AdminKpiCard(title: String, value: String, subtitle: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AdminUsersAndDriversTab(
    customers: List<CustomerProfile>,
    drivers: List<DriverProfile>,
    onApproveDriver: (String, Boolean, String?) -> Unit,
    onSuspendDriver: (DriverProfile) -> Unit,
    onToggleCustomerStatus: (CustomerProfile) -> Unit
) {
    var mode by remember { mutableIntStateOf(0) } // 0 = Drivers, 1 = Customers
    var driverFilter by remember { mutableStateOf("ALL") } // ALL, PENDING, BIKE, AUTO
    var rejectTarget by remember { mutableStateOf<DriverProfile?>(null) }
    var rejectReason by remember { mutableStateOf("Document photo/number unclear") }

    val filteredDrivers = remember(drivers, driverFilter) {
        when (driverFilter) {
            "PENDING" -> drivers.filter { it.approvalStatus == ApprovalStatus.PENDING.name }
            "BIKE" -> drivers.filter { it.vehicleType == VehicleType.BIKE.label }
            "AUTO" -> drivers.filter { it.vehicleType == VehicleType.AUTO.label }
            else -> drivers
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(selected = mode == 0, onClick = { mode = 0 }, label = { Text("Drivers (${drivers.size})") }, modifier = Modifier.weight(1f))
            FilterChip(selected = mode == 1, onClick = { mode = 1 }, label = { Text("Customers (${customers.size})") }, modifier = Modifier.weight(1f))
        }

        if (mode == 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("ALL", "PENDING", "BIKE", "AUTO").forEach { tag ->
                    FilterChip(
                        selected = driverFilter == tag,
                        onClick = { driverFilter = tag },
                        label = { Text(tag) }
                    )
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filteredDrivers.isEmpty()) {
                    item {
                        EmptyStateCard(Icons.Filled.DirectionsBike, "No drivers in filter", "Registered Bike & Auto drivers will appear here.")
                    }
                } else {
                    items(filteredDrivers, key = { it.userId }) { d ->
                        Card(shape = RoundedCornerShape(16.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("${d.fullName} (${d.vehicleType})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    StatusPill(d.approvalStatus, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                                Text("${d.vehicleModel} • ${d.vehicleNumber}", style = MaterialTheme.typography.bodySmall)
                                Text("License: ${d.licenseNumber} (Exp ${d.licenseExpiry}) • Cit: ${d.citizenshipNumber}", style = MaterialTheme.typography.bodySmall)
                                Text("Phone: ${d.phone} • Ward ${d.wardNumber} • Zone: ${d.preferredZone}", style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { rejectTarget = d },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Reject")
                                    }
                                    Button(
                                        onClick = { onApproveDriver(d.userId, true, null) },
                                        modifier = Modifier.weight(1f).testTag("admin_approve_driver_${d.userId}")
                                    ) {
                                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Approve")
                                    }
                                }
                                if (d.approvalStatus == ApprovalStatus.APPROVED.name || d.approvalStatus == ApprovalStatus.SUSPENDED.name) {
                                    OutlinedButton(
                                        onClick = { onSuspendDriver(d) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(if (d.approvalStatus == ApprovalStatus.SUSPENDED.name) "Reactivate Driver" else "Suspend Driver")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(customers, key = { it.userId }) { c ->
                    Card(shape = RoundedCornerShape(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(c.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${c.email} • ${c.phone}", style = MaterialTheme.typography.bodySmall)
                                Text("Ward ${c.wardNumber} • Status: ${c.accountStatus}", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(onClick = { onToggleCustomerStatus(c) }) {
                                Text(if (c.accountStatus == "ACTIVE") "Suspend" else "Activate")
                            }
                        }
                    }
                }
            }
        }
    }

    rejectTarget?.let { driver ->
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            title = { Text("Reject Driver Application") },
            text = {
                OutlinedTextField(
                    value = rejectReason,
                    onValueChange = { rejectReason = it },
                    label = { Text("Rejection Reason") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onApproveDriver(driver.userId, false, rejectReason)
                        rejectTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Confirm Reject") }
            },
            dismissButton = {
                TextButton(onClick = { rejectTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminLiveMonitorAndRidesTab(
    liveDrivers: List<DriverPresence>,
    rides: List<Ride>
) {
    var statusFilter by remember { mutableStateOf("ALL") } // ALL, ACTIVE, COMPLETED, CANCELLED
    val filteredRides = remember(rides, statusFilter) {
        when (statusFilter) {
            "ACTIVE" -> rides.filter { it.status !in listOf(RideStatus.COMPLETED.name, RideStatus.CANCELLED.name) }
            "COMPLETED" -> rides.filter { it.status == RideStatus.COMPLETED.name }
            "CANCELLED" -> rides.filter { it.status == RideStatus.CANCELLED.name }
            else -> rides
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(215.dp)
        ) {
            BarabardiyaMapView(
                modifier = Modifier.fillMaxSize(),
                initialCenter = MunicipalityGeofence.DEFAULT_CENTER,
                nearbyDrivers = liveDrivers
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("ALL", "ACTIVE", "COMPLETED", "CANCELLED").forEach { tag ->
                FilterChip(selected = statusFilter == tag, onClick = { statusFilter = tag }, label = { Text(tag) })
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filteredRides, key = { it.id }) { ride ->
                Card(shape = RoundedCornerShape(14.dp)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("${ride.rideCode} • ${ride.vehicleType}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            StatusPill(ride.status, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Text("Customer: ${ride.customerName} | Driver: ${ride.driverName ?: "Unassigned"}", style = MaterialTheme.typography.bodySmall)
                        Text("${ride.pickupAddress} -> ${ride.dropoffAddress}", style = MaterialTheme.typography.bodySmall)
                        Text("Fare: NPR ${ride.finalFareNpr.toInt()} • Comm: NPR ${ride.commissionNpr.toInt()} • ${ride.paymentMethod}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminSettingsAndSupportTab(
    userEmail: String,
    settings: CompanySettings,
    liveDrivers: List<DriverPresence>,
    rides: List<Ride>,
    complaints: List<Complaint>,
    customers: List<CustomerProfile>,
    drivers: List<DriverProfile>,
    onSaveSettings: (CompanySettings) -> Unit,
    onResolveComplaint: (String, String, String) -> Unit,
    onBroadcastNotification: (String, String, String, String) -> Unit,
    onSwitchToCustomer: () -> Unit,
    onSignOut: () -> Unit
) {
    var bikeBase by remember(settings) { mutableStateOf(settings.bikeBaseFareNpr.toInt().toString()) }
    var bikePerKm by remember(settings) { mutableStateOf(settings.bikePerKmNpr.toInt().toString()) }
    var autoBase by remember(settings) { mutableStateOf(settings.autoBaseFareNpr.toInt().toString()) }
    var autoPerKm by remember(settings) { mutableStateOf(settings.autoPerKmNpr.toInt().toString()) }
    var minFare by remember(settings) { mutableStateOf(settings.minFareNpr.toInt().toString()) }
    var maxFare by remember(settings) { mutableStateOf(settings.maxFareNpr.toInt().toString()) }
    var commission by remember(settings) { mutableStateOf(settings.commissionPercent.toInt().toString()) }
    var operatingHours by remember(settings) { mutableStateOf(settings.operatingHours) }
    var cancellationPolicy by remember(settings) { mutableStateOf(settings.cancellationPolicy) }
    var minAppVersion by remember(settings) { mutableStateOf(settings.minAppVersion) }
    var cashOn by remember(settings) { mutableStateOf(settings.cashEnabled) }
    var esewaOn by remember(settings) { mutableStateOf(settings.esewaEnabled) }
    var khaltiOn by remember(settings) { mutableStateOf(settings.khaltiEnabled) }
    var serviceActive by remember(settings) { mutableStateOf(settings.serviceActive) }
    var maintenanceMode by remember(settings) { mutableStateOf(settings.maintenanceMode) }

    var broadcastTitle by remember { mutableStateOf("") }
    var broadcastBody by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Live Map Monitor Snapshot inside Settings/Monitor hub
        Card(shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Live Barabardiya Fleet Monitor (${liveDrivers.size} online)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Box(modifier = Modifier.fillMaxWidth().height(190.dp)) {
                    BarabardiyaMapView(
                        modifier = Modifier.fillMaxSize(),
                        initialCenter = MunicipalityGeofence.DEFAULT_CENTER,
                        nearbyDrivers = liveDrivers
                    )
                }
                Text("Total tracked rides: ${rides.size} • Active: ${rides.count { it.status !in listOf(RideStatus.COMPLETED.name, RideStatus.CANCELLED.name, RideStatus.EXPIRED.name) }}", style = MaterialTheme.typography.bodySmall)
            }
        }

        Card(shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Fare, Policy & Payment Settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = bikeBase, onValueChange = { bikeBase = it }, label = { Text("Bike Base NPR") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = bikePerKm, onValueChange = { bikePerKm = it }, label = { Text("Bike /km NPR") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = autoBase, onValueChange = { autoBase = it }, label = { Text("Auto Base NPR") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = autoPerKm, onValueChange = { autoPerKm = it }, label = { Text("Auto /km NPR") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = minFare, onValueChange = { minFare = it }, label = { Text("Min Fare NPR") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = maxFare, onValueChange = { maxFare = it }, label = { Text("Max Fare NPR") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = commission, onValueChange = { commission = it }, label = { Text("Company Commission (%)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = operatingHours, onValueChange = { operatingHours = it }, label = { Text("Operating Hours") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = cancellationPolicy, onValueChange = { cancellationPolicy = it }, label = { Text("Cancellation Policy") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = minAppVersion, onValueChange = { minAppVersion = it }, label = { Text("Minimum App Version") }, modifier = Modifier.fillMaxWidth())

                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Cash Payment Enabled")
                    Switch(checked = cashOn, onCheckedChange = { cashOn = it })
                }
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("eSewa Payment Enabled")
                    Switch(checked = esewaOn, onCheckedChange = { esewaOn = it })
                }
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Khalti Payment Enabled")
                    Switch(checked = khaltiOn, onCheckedChange = { khaltiOn = it })
                }
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Barabardiya Service Active")
                    Switch(checked = serviceActive, onCheckedChange = { serviceActive = it })
                }
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Emergency Maintenance Mode")
                    Switch(checked = maintenanceMode, onCheckedChange = { maintenanceMode = it })
                }
                Button(
                    onClick = {
                        onSaveSettings(
                            settings.copy(
                                bikeBaseFareNpr = bikeBase.toDoubleOrNull() ?: 35.0,
                                bikePerKmNpr = bikePerKm.toDoubleOrNull() ?: 18.0,
                                autoBaseFareNpr = autoBase.toDoubleOrNull() ?: 50.0,
                                autoPerKmNpr = autoPerKm.toDoubleOrNull() ?: 28.0,
                                minFareNpr = minFare.toDoubleOrNull() ?: 30.0,
                                maxFareNpr = maxFare.toDoubleOrNull() ?: 3500.0,
                                commissionPercent = commission.toDoubleOrNull() ?: 10.0,
                                operatingHours = operatingHours,
                                cancellationPolicy = cancellationPolicy,
                                minAppVersion = minAppVersion,
                                cashEnabled = cashOn,
                                esewaEnabled = esewaOn,
                                khaltiEnabled = khaltiOn,
                                serviceActive = serviceActive,
                                maintenanceMode = maintenanceMode
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("admin_save_settings_button")
                ) {
                    Text("Save Company Configuration")
                }
            }
        }

        // Municipality Boundary Info
        Card(shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Municipality Boundary Geofence", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Active Area: ${settings.boundaryName}", style = MaterialTheme.typography.bodySmall)
                Text("Lat: ${settings.minLat} .. ${settings.maxLat} | Lng: ${settings.minLng} .. ${settings.maxLng}", style = MaterialTheme.typography.labelSmall)
                Text("Polygon vertices: ${MunicipalityGeofence.OFFICIAL_BOUNDARY_POLYGON.size} verified points (Wards 1–11)", style = MaterialTheme.typography.bodySmall)
            }
        }

        // Complaints Management
        Card(shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Customer & Driver Complaints (${complaints.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (complaints.isEmpty()) {
                    Text("No open complaints.", style = MaterialTheme.typography.bodySmall)
                } else {
                    complaints.forEach { c ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("${c.userRole}: ${c.subject}", style = MaterialTheme.typography.labelLarge)
                                    StatusPill(c.status, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                                }
                                Text(c.description, style = MaterialTheme.typography.bodySmall)
                                if (c.status != "RESOLVED") {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = { onResolveComplaint(c.id, "IN_REVIEW", "Investigating") }) {
                                            Text("In Review")
                                        }
                                        Button(onClick = { onResolveComplaint(c.id, "RESOLVED", "Resolved by Admin ($userEmail)") }) {
                                            Text("Resolve")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Notifications Broadcast
        Card(shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Broadcast Notification", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = broadcastTitle, onValueChange = { broadcastTitle = it }, label = { Text("Announcement Title") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = broadcastBody, onValueChange = { broadcastBody = it }, label = { Text("Message") }, modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = {
                        if (broadcastTitle.isNotBlank() && broadcastBody.isNotBlank()) {
                            customers.forEach { c ->
                                onBroadcastNotification(c.userId, "CUSTOMER", broadcastTitle, broadcastBody)
                            }
                            drivers.forEach { d ->
                                onBroadcastNotification(d.userId, "DRIVER", broadcastTitle, broadcastBody)
                            }
                            broadcastTitle = ""
                            broadcastBody = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Send to All Users (${customers.size + drivers.size})")
                }
            }
        }

        OutlinedButton(onClick = onSwitchToCustomer, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.SwapHoriz, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Switch to Customer App")
        }
        OutlinedButton(
            onClick = onSignOut,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Filled.Logout, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Admin Logout")
        }
    }
}
