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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.geo.MunicipalityGeofence
import com.example.core.i18n.AppLanguage
import com.example.data.model.DriverProfile
import com.example.data.model.GpsHealthState
import com.example.data.model.LatLngPoint
import com.example.data.model.PayoutOrRefundRequest
import com.example.data.model.Ride
import com.example.data.model.RideStatus
import com.example.data.model.Wallet
import com.example.data.model.WalletTransaction
import com.example.ui.components.BarbardiyaTopBar
import com.example.ui.components.StatusPill
import com.example.ui.map.BarabardiyaMapView
import com.example.ui.theme.MarigoldAccent

@Composable
fun DriverHeatmapAndZoneScreen(
    driver: DriverProfile,
    openRequests: List<Ride>,
    allDriverRides: List<Ride>,
    currentGps: LatLngPoint,
    gpsHealth: GpsHealthState,
    offlineRideSummary: String,
    language: AppLanguage,
    onSaveOperationalSettings: (onBreak: Boolean, preferredZone: String, licenseExpiry: String, maintenanceKm: Long) -> Unit,
    onBack: () -> Unit
) {
    val combinedRides = remember(openRequests, allDriverRides) { openRequests + allDriverRides }
    val wardHeatmap = remember(combinedRides) { MunicipalityGeofence.computeWardDemand(combinedRides) }

    var onBreak by remember(driver) { mutableStateOf(driver.onBreak) }
    var preferredZone by remember(driver) { mutableStateOf(driver.preferredZone) }
    var licenseExpiry by remember(driver) { mutableStateOf(driver.licenseExpiry) }
    var maintenanceText by remember(driver) { mutableStateOf(driver.maintenanceDueKm.toString()) }

    val zoneOptions = listOf(
        "All Barabardiya Wards",
        "Ward 6 • Jayanagar Hub",
        "Ward 4 • Magaragadi",
        "Ward 8 • Baniyabhar",
        "Ward 3 • Dhadhawar",
        "Ward 1 • Babai / Kothiyaghat"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        BarbardiyaTopBar(
            title = "Demand Heatmap & Duty Zones",
            subtitle = "Wards 1-11 Inside Barabardiya",
            canNavigateBack = true,
            onBack = onBack,
            language = language
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!gpsHealth.internetConnected || gpsHealth.lowGpsSignal || gpsHealth.spoofSuspected) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (!gpsHealth.internetConnected) Icons.Filled.WifiOff else Icons.Filled.SignalCellularAlt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Connectivity & GPS Diagnostics", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                            }
                            if (!gpsHealth.internetConnected) {
                                Text("• Internet connection lost. Active trip cached offline for recovery.", style = MaterialTheme.typography.bodySmall)
                            }
                            if (gpsHealth.lowGpsSignal) {
                                Text("• Low GPS signal (±${gpsHealth.accuracyMeters.toInt()}m). Move to open sky.", style = MaterialTheme.typography.bodySmall)
                            }
                            if (gpsHealth.spoofSuspected) {
                                Text("• Unusual GPS jump / mock location detected.", style = MaterialTheme.typography.bodySmall)
                            }
                            if (offlineRideSummary.isNotBlank()) {
                                Text("Cached Trip: $offlineRideSummary", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(235.dp)
                ) {
                    BarabardiyaMapView(
                        modifier = Modifier.fillMaxSize(),
                        initialCenter = currentGps,
                        activeDriverPoint = currentGps,
                        activeDriverLabel = "You",
                        wardDemandHeatmap = wardHeatmap,
                        showWardSectors = true,
                        gpsAccuracyMeters = gpsHealth.accuracyMeters
                    )
                }
            }

            item {
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Coffee, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Break Mode (Temporary Pause)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Pause new ride notifications while staying logged in", style = MaterialTheme.typography.bodySmall)
                            }
                            Switch(checked = onBreak, onCheckedChange = { onBreak = it })
                        }

                        Text("Preferred Operating Area", style = MaterialTheme.typography.labelLarge)
                        zoneOptions.forEach { z ->
                            FilterChip(
                                selected = preferredZone == z,
                                onClick = { preferredZone = z },
                                label = { Text(z) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = licenseExpiry,
                                onValueChange = { licenseExpiry = it },
                                label = { Text("License Expiry") },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = maintenanceText,
                                onValueChange = { maintenanceText = it.filter { c -> c.isDigit() } },
                                label = { Text("Service Due (km)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Button(
                            onClick = {
                                onSaveOperationalSettings(
                                    onBreak,
                                    preferredZone,
                                    licenseExpiry,
                                    maintenanceText.toLongOrNull() ?: 2500L
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Save Duty Zone & Reminders") }
                    }
                }
            }

            item {
                Text("High Demand Sectors Inside Barabardiya", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            items(wardHeatmap.sortedByDescending { it.demandScore }, key = { it.wardNumber }) { ward ->
                val pct = (ward.demandScore * 100).toInt()
                Card(shape = RoundedCornerShape(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ward.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            LinearProgressIndicator(
                                progress = { ward.demandScore },
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        StatusPill(
                            label = if (pct >= 75) "HIGH ($pct%)" else "MED ($pct%)",
                            containerColor = if (pct >= 75) Color(0xFFFEE2E2) else MaterialTheme.colorScheme.primaryContainer,
                            contentColor = if (pct >= 75) Color(0xFFB91C1C) else MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DriverOperationsAndWalletScreen(
    driver: DriverProfile,
    rides: List<Ride>,
    wallet: Wallet?,
    transactions: List<WalletTransaction>,
    payoutRequests: List<PayoutOrRefundRequest>,
    language: AppLanguage,
    onRequestWithdrawal: (amountText: String, provider: String, accountDetails: String) -> Unit,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var withdrawAmt by remember { mutableStateOf("500") }
    var withdrawProvider by remember { mutableStateOf("ESEWA") }
    var withdrawAccount by remember { mutableStateOf(driver.phone) }

    val completed = remember(rides) { rides.filter { it.status == RideStatus.COMPLETED.name } }
    val todayRides = completed.take(5)
    val weekNet = completed.sumOf { it.driverNetNpr }
    val incentiveTarget = 20
    val incentiveProgress = (completed.size.toFloat() / incentiveTarget.toFloat()).coerceIn(0f, 1f)

    Column(modifier = Modifier.fillMaxSize()) {
        BarbardiyaTopBar(
            title = "Driver Work Stats & Wallet",
            subtitle = "${completed.size} completed • ${driver.onlineMinutesToday}m online today",
            canNavigateBack = true,
            onBack = onBack,
            language = language
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(selected = selectedTab == 0, onClick = { selectedTab = 0 }, label = { Text("Performance") }, modifier = Modifier.weight(1f))
            FilterChip(selected = selectedTab == 1, onClick = { selectedTab = 1 }, label = { Text("Withdrawals") }, modifier = Modifier.weight(1f))
            FilterChip(selected = selectedTab == 2, onClick = { selectedTab = 2 }, label = { Text("Incentives") }, modifier = Modifier.weight(1f))
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    item {
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Daily / Weekly / Monthly Summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Today: ${todayRides.size} rides • Online Hours: ${driver.onlineMinutesToday / 60}h ${driver.onlineMinutesToday % 60}m", style = MaterialTheme.typography.bodySmall)
                                Text("Weekly Net: NPR ${weekNet.toInt()} • Monthly Total Rides: ${completed.size}", style = MaterialTheme.typography.bodySmall)
                                Text("Preferred Zone: ${driver.preferredZone}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Build, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Compliance & Maintenance Reminders", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                Text("• Driving License Expiry: ${driver.licenseExpiry} (Status: ${driver.approvalStatus})", style = MaterialTheme.typography.bodySmall)
                                Text("• Vehicle Next Servicing Due: ${driver.maintenanceDueKm} km remaining", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = MarigoldAccent)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Available Driver Wallet", color = Color.White, style = MaterialTheme.typography.titleMedium)
                                }
                                Text("NPR ${(wallet?.balanceNpr ?: 0.0).toInt()}", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                Text("Earned: NPR ${(wallet?.totalEarnedNpr ?: driver.totalEarningsNpr).toInt()} • Cash Rides: ${completed.count { it.paymentMethod == "CASH" }}", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    item {
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Withdraw Earnings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("ESEWA", "KHALTI", "BANK").forEach { p ->
                                        FilterChip(selected = withdrawProvider == p, onClick = { withdrawProvider = p }, label = { Text(p) })
                                    }
                                }
                                OutlinedTextField(
                                    value = withdrawAmt,
                                    onValueChange = { withdrawAmt = it },
                                    label = { Text("Withdrawal Amount (NPR)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = withdrawAccount,
                                    onValueChange = { withdrawAccount = it },
                                    label = { Text("$withdrawProvider ID / Bank Account") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = { onRequestWithdrawal(withdrawAmt, withdrawProvider, withdrawAccount) },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Request Payout") }
                            }
                        }
                    }
                    items(payoutRequests, key = { it.id }) { req ->
                        Card(shape = RoundedCornerShape(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("Payout NPR ${req.amountNpr.toInt()} (${req.provider})", style = MaterialTheme.typography.labelLarge)
                                    Text(req.accountDetails, style = MaterialTheme.typography.bodySmall)
                                }
                                StatusPill(req.status, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }
                    }
                    items(transactions, key = { it.id }) { tx ->
                        Card(shape = RoundedCornerShape(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tx.description.ifBlank { tx.txType }, style = MaterialTheme.typography.labelLarge)
                                    Text("${tx.paymentMethod} • ${tx.referenceCode}", style = MaterialTheme.typography.bodySmall)
                                }
                                Text("NPR ${tx.amountNpr.toInt()}", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                else -> {
                    item {
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = MarigoldAccent)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Weekly Driver Incentive Challenge", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                Text("Complete $incentiveTarget rides inside Barabardiya to unlock NPR 500 bonus!", style = MaterialTheme.typography.bodySmall)
                                LinearProgressIndicator(progress = { incentiveProgress }, modifier = Modifier.fillMaxWidth())
                                Text("${completed.size} / $incentiveTarget rides • Bonus Accrued: NPR ${driver.incentiveBonusNpr.toInt()}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    item {
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Driver Referral Program", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Invite Bike & Auto drivers in Barabardiya Municipality with your referral code:", style = MaterialTheme.typography.bodySmall)
                                Text(driver.referralCode.ifBlank { "BPD-${driver.userId.take(5).uppercase()}" }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}
