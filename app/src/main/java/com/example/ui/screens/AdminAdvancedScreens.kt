package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.geo.MunicipalityGeofence
import com.example.data.export.ReportExporter
import com.example.data.model.AdminAuditLog
import com.example.data.model.AdminUser
import com.example.data.model.ApprovalStatus
import com.example.data.model.CompanyExpense
import com.example.data.model.CustomerProfile
import com.example.data.model.DriverProfile
import com.example.data.model.LostAndFound
import com.example.data.model.PayoutOrRefundRequest
import com.example.data.model.PromotionCampaign
import com.example.data.model.Ride
import com.example.data.model.RideStatus
import com.example.data.model.VehicleType
import com.example.ui.components.StatusPill
import com.example.ui.map.BarabardiyaMapView
import com.example.ui.theme.MarigoldAccent

@Composable
fun AdminFinanceAndPayoutsTab(
    rides: List<Ride>,
    payouts: List<PayoutOrRefundRequest>,
    expenses: List<CompanyExpense>,
    onVerifyRidePayment: (Ride) -> Unit,
    onProcessPayout: (PayoutOrRefundRequest, Boolean, String) -> Unit,
    onAddExpense: (title: String, category: String, amountText: String) -> Unit,
    onExportRecorded: (format: String) -> Unit
) {
    val context = LocalContext.current
    var expTitle by remember { mutableStateOf("") }
    var expCategory by remember { mutableStateOf("OPERATIONS") }
    var expAmount by remember { mutableStateOf("") }

    val completedRides = remember(rides) { rides.filter { it.status == RideStatus.COMPLETED.name } }
    val grossVolume = completedRides.sumOf { it.finalFareNpr }
    val commissionTotal = completedRides.sumOf { it.commissionNpr }
    val expenseTotal = expenses.sumOf { it.amountNpr }
    val netProfit = commissionTotal - expenseTotal

    val pendingVerificationRides = remember(rides) {
        rides.filter { it.paymentStatus == "PENDING_VERIFICATION" }
    }
    val pendingPayouts = remember(payouts) { payouts.filter { it.status == "PENDING" } }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                "Financial Ledger, Settlements & Exports",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AccountBalance, contentDescription = null, tint = MarigoldAccent)
                        Spacer(Modifier.width(8.dp))
                        Text("Net Commission Profit", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "NPR ${netProfit.toInt()}",
                        color = Color.White,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Gross: NPR ${grossVolume.toInt()} • Comm: NPR ${commissionTotal.toInt()} • Expenses: NPR ${expenseTotal.toInt()}",
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        // Export Financial Reports (PDF / Excel / CSV)
        item {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Export Company Financial Reports", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                val file = ReportExporter.exportFinancialReportPdf(context, rides, expenses)
                                ReportExporter.shareExportedFile(context, file, "application/pdf", "Barbardiya Pathao Financial PDF")
                                onExportRecorded("PDF")
                            },
                            modifier = Modifier.weight(1f).testTag("admin_export_pdf_button")
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF")
                        }
                        OutlinedButton(
                            onClick = {
                                val file = ReportExporter.exportFinancialReportExcel(context, rides, expenses)
                                ReportExporter.shareExportedFile(context, file, "application/vnd.ms-excel", "Barbardiya Pathao Excel Report")
                                onExportRecorded("EXCEL")
                            },
                            modifier = Modifier.weight(1f).testTag("admin_export_excel_button")
                        ) {
                            Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Excel")
                        }
                        OutlinedButton(
                            onClick = {
                                val file = ReportExporter.exportFinancialReportCsv(context, rides, expenses)
                                ReportExporter.shareExportedFile(context, file, "text/csv", "Barbardiya Pathao CSV Report")
                                onExportRecorded("CSV")
                            },
                            modifier = Modifier.weight(1f).testTag("admin_export_csv_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("CSV")
                        }
                    }
                }
            }
        }

        // eSewa / Khalti Ride Payment Verification Queue
        item {
            Text(
                "Pending Digital Payment Verifications (${pendingVerificationRides.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        if (pendingVerificationRides.isEmpty()) {
            item {
                Text("No pending eSewa / Khalti ride verifications.", style = MaterialTheme.typography.bodySmall)
            }
        } else {
            items(pendingVerificationRides, key = { it.id }) { ride ->
                Card(shape = RoundedCornerShape(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${ride.rideCode} • ${ride.paymentMethod} NPR ${ride.finalFareNpr.toInt()}", fontWeight = FontWeight.Bold)
                            Text("Ref: ${ride.paymentReference ?: "N/A"} • ${ride.customerName}", style = MaterialTheme.typography.bodySmall)
                        }
                        Button(onClick = { onVerifyRidePayment(ride) }) {
                            Text("Verify")
                        }
                    }
                }
            }
        }

        // Payouts / TopUps / Refunds Queue
        item {
            Text(
                "Withdrawals, Wallet Top-ups & Refunds (${pendingPayouts.size} pending)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        items(payouts, key = { it.id }) { req ->
            Card(shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${req.requestType} • NPR ${req.amountNpr.toInt()}", fontWeight = FontWeight.Bold)
                        StatusPill(req.status, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                    Text("${req.userName} • ${req.provider}: ${req.accountDetails}", style = MaterialTheme.typography.bodySmall)
                    if (req.status == "PENDING") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onProcessPayout(req, false, "Rejected by finance admin") },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reject")
                            }
                            Button(
                                onClick = { onProcessPayout(req, true, "Settled via ${req.provider}") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Approve")
                            }
                        }
                    }
                }
            }
        }

        // Record Company Expense
        item {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Record Operating Expense", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = expTitle, onValueChange = { expTitle = it }, label = { Text("Expense Title (e.g. Office / Server / Promo)") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = expCategory, onValueChange = { expCategory = it }, label = { Text("Category") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(
                            value = expAmount,
                            onValueChange = { expAmount = it },
                            label = { Text("Amount NPR") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Button(
                        onClick = {
                            onAddExpense(expTitle, expCategory, expAmount)
                            expTitle = ""
                            expAmount = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Record Expense")
                    }
                }
            }
        }

        items(expenses, key = { it.id }) { exp ->
            Card(shape = RoundedCornerShape(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(exp.title, fontWeight = FontWeight.SemiBold)
                        Text("${exp.category} • By ${exp.recordedBy}", style = MaterialTheme.typography.labelSmall)
                    }
                    Text("NPR ${exp.amountNpr.toInt()}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
fun AdminOperationsAndRbacTab(
    customers: List<CustomerProfile>,
    drivers: List<DriverProfile>,
    rides: List<Ride>,
    adminUsers: List<AdminUser>,
    lostAndFound: List<LostAndFound>,
    promotions: List<PromotionCampaign>,
    auditLogs: List<AdminAuditLog>,
    onResolveLostFound: (id: String, status: String, note: String) -> Unit,
    onCreatePromo: (code: String, title: String, discountText: String, budgetText: String, expiry: String, firstOnly: Boolean) -> Unit,
    onTogglePromo: (promoId: String, active: Boolean) -> Unit,
    onSaveAdminUser: (uid: String, email: String, name: String, role: String, permissions: List<String>, active: Boolean) -> Unit
) {
    var section by remember { mutableIntStateOf(0) }
    val sections = listOf("Analytics & Map", "Promos & L&F", "RBAC & Logs")

    val wardHeatmap = remember(rides) { MunicipalityGeofence.computeWardDemand(rides) }
    val completed = remember(rides) { rides.filter { it.status == RideStatus.COMPLETED.name } }
    val bikeRides = completed.filter { it.vehicleType == VehicleType.BIKE.label }
    val autoRides = completed.filter { it.vehicleType == VehicleType.AUTO.label }
    val suspiciousAccounts = remember(customers, drivers, rides) {
        buildList {
            customers.filter { it.accountStatus == "DELETION_REQUESTED" }.forEach {
                add("Account Deletion Requested: ${it.fullName} (${it.email})")
            }
            drivers.filter { it.approvalStatus == ApprovalStatus.SUSPENDED.name }.forEach {
                add("Suspended Driver: ${it.fullName} (${it.vehicleNumber})")
            }
            val highCancelCustomers = rides.filter { it.status == RideStatus.CANCELLED.name && it.cancelledBy == "CUSTOMER" }
                .groupBy { it.customerName }
                .filter { it.value.size >= 3 }
            highCancelCustomers.forEach { (name, list) ->
                add("High Cancellation Pattern: $name (${list.size} cancelled rides)")
            }
        }
    }

    var promoCode by remember { mutableStateOf("BARBARDIYA50") }
    var promoTitle by remember { mutableStateOf("Festival Discount Inside Barabardiya") }
    var promoDiscount by remember { mutableStateOf("50") }
    var promoBudget by remember { mutableStateOf("10000") }
    var promoFirstOnly by remember { mutableStateOf(false) }

    var adminUid by remember { mutableStateOf("") }
    var adminEmail by remember { mutableStateOf("") }
    var adminName by remember { mutableStateOf("") }
    var adminRole by remember { mutableStateOf("OPERATOR") }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            sections.forEachIndexed { idx, label ->
                FilterChip(
                    selected = section == idx,
                    onClick = { section = idx },
                    label = { Text(label) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (section) {
                0 -> {
                    item {
                        Text("Ward Demand Heatmap & Service Comparison", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    item {
                        Box(modifier = Modifier.fillMaxWidth().height(220.dp)) {
                            BarabardiyaMapView(
                                modifier = Modifier.fillMaxSize(),
                                initialCenter = MunicipalityGeofence.DEFAULT_CENTER,
                                wardDemandHeatmap = wardHeatmap,
                                showWardSectors = true
                            )
                        }
                    }
                    item {
                        Card(shape = RoundedCornerShape(16.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Bike vs Auto Service Performance", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Bike Rides: ${bikeRides.size} completed • Gross NPR ${bikeRides.sumOf { it.finalFareNpr }.toInt()}")
                                LinearProgressIndicator(
                                    progress = { if (completed.isEmpty()) 0.5f else bikeRides.size.toFloat() / completed.size.toFloat() },
                                    modifier = Modifier.fillMaxWidth().height(8.dp)
                                )
                                Text("Auto Rides: ${autoRides.size} completed • Gross NPR ${autoRides.sumOf { it.finalFareNpr }.toInt()}")
                            }
                        }
                    }
                    item {
                        Card(shape = RoundedCornerShape(16.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Area-Wise Statistics (Wards 1-11)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                wardHeatmap.sortedByDescending { it.demandScore }.take(6).forEach { w ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Ward ${w.wardNumber}: ${w.name}", style = MaterialTheme.typography.bodySmall)
                                        Text("${(w.demandScore * 100).toInt()}% Demand", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Suspicious Account & Fraud Alerts (${suspiciousAccounts.size})", fontWeight = FontWeight.Bold)
                                }
                                if (suspiciousAccounts.isEmpty()) {
                                    Text("No suspicious activity detected.", style = MaterialTheme.typography.bodySmall)
                                } else {
                                    suspiciousAccounts.forEach { alert ->
                                        Text("• $alert", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Card(shape = RoundedCornerShape(16.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Top Driver Performance Comparison", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                drivers.sortedByDescending { it.totalRides }.take(6).forEach { d ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${d.fullName} (${d.vehicleType})", style = MaterialTheme.typography.bodySmall)
                                        Text("${d.totalRides} trips • ★${String.format("%.1f", d.rating)}", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        Card(shape = RoundedCornerShape(16.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.LocalOffer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Create Promo Campaign", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                OutlinedTextField(value = promoCode, onValueChange = { promoCode = it }, label = { Text("Promo Code") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = promoTitle, onValueChange = { promoTitle = it }, label = { Text("Campaign Title") }, modifier = Modifier.fillMaxWidth())
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = promoDiscount,
                                        onValueChange = { promoDiscount = it },
                                        label = { Text("Discount NPR") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = promoBudget,
                                        onValueChange = { promoBudget = it },
                                        label = { Text("Budget NPR") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("First Ride Only")
                                    Switch(checked = promoFirstOnly, onCheckedChange = { promoFirstOnly = it })
                                }
                                Button(
                                    onClick = { onCreatePromo(promoCode, promoTitle, promoDiscount, promoBudget, "2026-12-31", promoFirstOnly) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Launch Promo Campaign")
                                }
                            }
                        }
                    }

                    items(promotions, key = { it.id }) { p ->
                        Card(shape = RoundedCornerShape(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${p.code} (-NPR ${p.discountNpr.toInt()})", fontWeight = FontWeight.Bold)
                                    Text("${p.title} • Used: ${p.usedCount} • Budget NPR ${p.budgetNpr.toInt()}", style = MaterialTheme.typography.bodySmall)
                                }
                                Switch(checked = p.active, onCheckedChange = { onTogglePromo(p.id, it) })
                            }
                        }
                    }

                    item {
                        Text("Lost & Found Tickets (${lostAndFound.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    items(lostAndFound, key = { it.id }) { item ->
                        Card(shape = RoundedCornerShape(14.dp)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(item.itemTitle, fontWeight = FontWeight.Bold)
                                    StatusPill(item.status, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                                }
                                Text("${item.userName} (${item.contactPhone}): ${item.description}", style = MaterialTheme.typography.bodySmall)
                                if (item.status != "RESOLVED") {
                                    Button(onClick = { onResolveLostFound(item.id, "RESOLVED", "Item returned/closed by Admin") }) {
                                        Text("Mark Resolved")
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    item {
                        Card(shape = RoundedCornerShape(16.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Authorize Company Admin (RBAC)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                OutlinedTextField(value = adminUid, onValueChange = { adminUid = it }, label = { Text("Firebase User UID") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = adminEmail, onValueChange = { adminEmail = it }, label = { Text("Company Gmail") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = adminName, onValueChange = { adminName = it }, label = { Text("Full Name") }, modifier = Modifier.fillMaxWidth())
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("SUPER_ADMIN", "OPERATOR", "FINANCE", "SUPPORT").forEach { role ->
                                        FilterChip(
                                            selected = adminRole == role,
                                            onClick = { adminRole = role },
                                            label = { Text(role, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        if (adminUid.isNotBlank() && adminEmail.isNotBlank()) {
                                            val perms = when (adminRole) {
                                                "SUPER_ADMIN" -> listOf("ALL")
                                                "FINANCE" -> listOf("FINANCE", "EXPORTS", "PAYOUTS")
                                                "SUPPORT" -> listOf("COMPLAINTS", "LOST_FOUND")
                                                else -> listOf("DRIVERS", "RIDES", "MONITOR")
                                            }
                                            onSaveAdminUser(adminUid.trim(), adminEmail.trim(), adminName.ifBlank { "Staff" }, adminRole, perms, true)
                                            adminUid = ""
                                            adminEmail = ""
                                            adminName = ""
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Grant / Update Admin Role")
                                }
                            }
                        }
                    }

                    item {
                        Text("Authorized Company Admins (${adminUsers.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    items(adminUsers, key = { it.id }) { a ->
                        Card(shape = RoundedCornerShape(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${a.displayName} (${a.role})", fontWeight = FontWeight.Bold)
                                    Text(a.email, style = MaterialTheme.typography.bodySmall)
                                    Text("Perms: ${a.permissions.joinToString(", ")}", style = MaterialTheme.typography.labelSmall)
                                }
                                Switch(
                                    checked = a.active,
                                    onCheckedChange = { active ->
                                        onSaveAdminUser(a.userId, a.email, a.displayName, a.role, a.permissions, active)
                                    }
                                )
                            }
                        }
                    }

                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(6.dp))
                            Text("Immutable Admin Audit & Login Logs (${auditLogs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                    items(auditLogs.take(40), key = { it.id }) { log ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(log.action, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                Text(log.details, style = MaterialTheme.typography.bodySmall)
                                Text("By: ${log.adminEmail}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
