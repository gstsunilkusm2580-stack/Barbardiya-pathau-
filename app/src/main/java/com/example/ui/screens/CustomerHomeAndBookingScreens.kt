package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.ElectricRickshaw
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sos
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.geo.MunicipalityGeofence
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppStrings
import com.example.data.model.CompanySettings
import com.example.data.model.CustomerProfile
import com.example.data.model.DriverPresence
import com.example.data.model.LatLngPoint
import com.example.data.model.PaymentMethod
import com.example.data.model.PlaceSuggestion
import com.example.data.model.Ride
import com.example.data.model.RideStatus
import com.example.data.model.UiState
import com.example.data.model.VehicleType
import com.example.ui.components.BarbardiyaTopBar
import com.example.ui.components.BoundaryViolationBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MunicipalityExclusivePill
import com.example.ui.components.StatusPill
import com.example.ui.map.BarabardiyaMapView
import com.example.ui.theme.MarigoldAccent
import com.example.ui.viewmodel.BookingDraftState

@Composable
fun CustomerHomeScreen(
    customer: CustomerProfile?,
    nearbyDriversState: UiState<List<DriverPresence>>,
    activeRide: Ride?,
    draft: BookingDraftState,
    language: AppLanguage,
    unreadNotifications: Int,
    onToggleLanguage: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenLiveMap: () -> Unit,
    onOpenLocationPicker: (Boolean) -> Unit,
    onBookBike: () -> Unit,
    onBookAuto: () -> Unit,
    onResumeActiveRide: () -> Unit,
    onSelectQuickDestination: (PlaceSuggestion) -> Unit,
    onOpenWallet: () -> Unit = {},
    onOpenPlanner: () -> Unit = {},
    onSosClick: () -> Unit
) {
    val strings = AppStrings.forLanguage(language)
    val drivers = (nearbyDriversState as? UiState.Success)?.data.orEmpty()
    val bikeCount = drivers.count { it.vehicleType == VehicleType.BIKE.label }
    val autoCount = drivers.count { it.vehicleType == VehicleType.AUTO.label }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Greeting Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (language == AppLanguage.EN)
                        "Namaste, ${customer?.fullName?.ifBlank { "Rider" } ?: "Rider"}"
                    else "नमस्ते, ${customer?.fullName?.ifBlank { "यात्रु" } ?: "यात्रु"}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                MunicipalityExclusivePill(modifier = Modifier.padding(top = 4.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onSosClick,
                    modifier = Modifier.testTag("home_sos_button")
                ) {
                    Icon(Icons.Filled.Sos, contentDescription = strings.emergencySos, tint = MaterialTheme.colorScheme.error)
                }
                IconButton(
                    onClick = onOpenNotifications,
                    modifier = Modifier.testTag("home_notifications_button")
                ) {
                    Box {
                        Icon(Icons.Filled.Notifications, contentDescription = strings.notifications)
                        if (unreadNotifications > 0) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier
                                    .size(10.dp)
                                    .align(Alignment.TopEnd)
                            ) {}
                        }
                    }
                }
                TextButton(onClick = onToggleLanguage) {
                    Text(if (language == AppLanguage.EN) "नेपाली" else "EN")
                }
            }
        }

        // Active Ride Resume Banner
        if (activeRide != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("active_ride_banner")
                    .clickable(onClick = onResumeActiveRide),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (activeRide.vehicleType == VehicleType.AUTO.label)
                            Icons.Filled.ElectricRickshaw else Icons.Filled.DirectionsBike,
                        contentDescription = null,
                        tint = MarigoldAccent,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Active Ride • ${activeRide.rideCode}",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Status: ${activeRide.status} • NPR ${activeRide.finalFareNpr.toInt()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                    StatusPill("OPEN", MarigoldAccent, Color(0xFF231702))
                }
            }
        }

        // Hero Banner Card
        Card(
            shape = RoundedCornerShape(22.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Image(
                    painter = painterResource(id = R.drawable.img_barabardiya_hero_1796895726848),
                    contentDescription = "Barabardiya Municipality",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(145.dp),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(145.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xD90E3B2E), Color(0x550E3B2E))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = strings.brandNepali,
                        style = MaterialTheme.typography.titleLarge,
                        color = MarigoldAccent,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${drivers.size} approved drivers online inside Barabardiya\n($bikeCount Bikes • $autoCount Autos)",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White
                    )
                    OutlinedButton(
                        onClick = onOpenLiveMap,
                        border = BorderStroke(1.dp, Color.White),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("open_live_map_button")
                    ) {
                        Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Live Map", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Where to? Pickup & Drop-off Quick Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .clickable { onOpenLocationPicker(true) }
                        .padding(12.dp)
                        .testTag("home_pickup_selector"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.MyLocation, contentDescription = null, tint = Color(0xFF15803D))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.pickupLocation, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(draft.pickupAddress, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .clickable { onOpenLocationPicker(false) }
                        .padding(12.dp)
                        .testTag("home_dropoff_selector"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.dropoffLocation, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(draft.dropoffAddress, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Bike & Auto Booking Buttons
        Text(
            text = if (language == AppLanguage.EN) "Select Ride Service" else "सेवा छान्नुहोस्",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ServiceChoiceCard(
                modifier = Modifier.weight(1f),
                title = strings.bikeRide,
                subtitle = "$bikeCount nearby • Fast",
                imageRes = R.drawable.img_bike_ride_card_1796895726212,
                testTag = "book_bike_card",
                onClick = onBookBike
            )
            ServiceChoiceCard(
                modifier = Modifier.weight(1f),
                title = strings.autoRide,
                subtitle = "$autoCount nearby • Family",
                imageRes = R.drawable.img_auto_ride_card_1796895728148,
                testTag = "book_auto_card",
                onClick = onBookAuto
            )
        }

        // Quick Access Shortcuts: Wallet & Travel Planner
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onOpenWallet,
                modifier = Modifier.weight(1f).testTag("home_wallet_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(strings.walletTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onOpenPlanner,
                modifier = Modifier.weight(1f).testTag("home_planner_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Places & Family", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        // Popular Barabardiya Places
        Text(
            text = if (language == AppLanguage.EN) "Popular Wards & Chowks in Barabardiya" else "बारबर्दियाका प्रमुख स्थानहरू",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(MunicipalityGeofence.CURATED_PLACES.filter { it.insideMunicipality }) { place ->
                Card(
                    modifier = Modifier
                        .width(185.dp)
                        .clickable { onSelectQuickDestination(place) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusPill("Ward ${place.wardNumber}", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(place.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(place.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun ServiceChoiceCard(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    imageRes: Int,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .testTag(testTag)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
                    .clip(RoundedCornerShape(14.dp)),
                contentScale = ContentScale.Crop
            )
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
        }
    }
}

@Composable
fun CustomerLiveMapScreen(
    nearbyDrivers: List<DriverPresence>,
    draft: BookingDraftState,
    currentGps: LatLngPoint,
    language: AppLanguage,
    onBack: () -> Unit,
    onPickPickup: () -> Unit,
    onPickDropoff: () -> Unit,
    onBookRide: (VehicleType) -> Unit,
    onRadiusSelected: (Double?) -> Unit = {}
) {
    var filterVehicle by remember { mutableStateOf<VehicleType?>(null) }
    val filtered = remember(nearbyDrivers, filterVehicle, draft.nearbyRadiusKm, draft.pickupPoint) {
        nearbyDrivers.filter { driver ->
            val typeMatch = filterVehicle == null || driver.vehicleType == filterVehicle!!.label
            val distOk = draft.nearbyRadiusKm == null || MunicipalityGeofence.haversineDistanceKm(
                draft.pickupPoint.lat, draft.pickupPoint.lng, driver.lat, driver.lng
            ) <= draft.nearbyRadiusKm
            typeMatch && distOk
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        BarbardiyaTopBar(
            title = "Barabardiya Live Map",
            subtitle = "${filtered.size} approved drivers in municipality",
            canNavigateBack = true,
            onBack = onBack,
            language = language
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(selected = filterVehicle == null, onClick = { filterVehicle = null }, label = { Text("All (${nearbyDrivers.size})") })
            FilterChip(selected = filterVehicle == VehicleType.BIKE, onClick = { filterVehicle = VehicleType.BIKE }, label = { Text("Bike") })
            FilterChip(selected = filterVehicle == VehicleType.AUTO, onClick = { filterVehicle = VehicleType.AUTO }, label = { Text("Auto") })
            FilterChip(
                selected = draft.nearbyRadiusKm != null,
                onClick = {
                    val next = when (draft.nearbyRadiusKm) {
                        null -> 1.0
                        1.0 -> 3.0
                        3.0 -> 5.0
                        else -> null
                    }
                    onRadiusSelected(next)
                },
                label = { Text(if (draft.nearbyRadiusKm == null) "All Km" else "${draft.nearbyRadiusKm.toInt()}km") }
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            BarabardiyaMapView(
                modifier = Modifier.fillMaxSize(),
                initialCenter = MunicipalityGeofence.DEFAULT_CENTER,
                pickupPoint = draft.pickupPoint,
                dropoffPoint = draft.dropoffPoint,
                stopPoints = draft.stops.map { LatLngPoint(it.lat, it.lng) },
                customerLivePoint = currentGps,
                nearbyDrivers = filtered,
                nearbyRadiusKm = draft.nearbyRadiusKm,
                routePoints = draft.routeResult?.points.orEmpty()
            )
        }

        Surface(shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onPickPickup, modifier = Modifier.weight(1f)) {
                        Text("Set Pickup", maxLines = 1)
                    }
                    OutlinedButton(onClick = onPickDropoff, modifier = Modifier.weight(1f)) {
                        Text("Set Drop-off", maxLines = 1)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onBookRide(VehicleType.BIKE) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Book Bike")
                    }
                    Button(
                        onClick = { onBookRide(VehicleType.AUTO) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Book Auto")
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerLocationPickerScreen(
    selectingPickupInitially: Boolean,
    draft: BookingDraftState,
    searchResults: List<PlaceSuggestion>,
    language: AppLanguage,
    onSearchQueryChange: (String) -> Unit,
    onMapLocationPicked: (isPickup: Boolean, point: LatLngPoint, label: String?) -> Boolean,
    onDismissWarning: () -> Unit,
    onBack: () -> Unit,
    onProceedToBooking: () -> Unit
) {
    var selectingPickup by remember { mutableStateOf(selectingPickupInitially) }
    var searchText by remember { mutableStateOf("") }
    var mapCenterPin by remember {
        mutableStateOf(if (selectingPickupInitially) draft.pickupPoint else draft.dropoffPoint)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        BarbardiyaTopBar(
            title = if (selectingPickup) "Select Pickup" else "Select Drop-off",
            subtitle = "Barabardiya Municipality Only",
            canNavigateBack = true,
            onBack = onBack,
            language = language
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectingPickup,
                    onClick = {
                        selectingPickup = true
                        mapCenterPin = draft.pickupPoint
                    },
                    label = { Text("Pickup: ${draft.pickupAddress.substringBefore(",")}") },
                    modifier = Modifier.weight(1f).testTag("tab_pickup_mode")
                )
                FilterChip(
                    selected = !selectingPickup,
                    onClick = {
                        selectingPickup = false
                        mapCenterPin = draft.dropoffPoint
                    },
                    label = { Text("Drop-off: ${draft.dropoffAddress.substringBefore(",")}") },
                    modifier = Modifier.weight(1f).testTag("tab_dropoff_mode")
                )
            }

            OutlinedTextField(
                value = searchText,
                onValueChange = {
                    searchText = it
                    onSearchQueryChange(it)
                },
                placeholder = { Text("Search Barabardiya chowk, ward, or village...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("location_search_input")
            )

            draft.boundaryWarning?.let { warning ->
                BoundaryViolationBanner(message = warning, onDismiss = onDismissWarning)
            }
        }

        // Interactive Map with Tap & Drag-Pin Adjustment
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
        ) {
            BarabardiyaMapView(
                modifier = Modifier.fillMaxSize(),
                initialCenter = mapCenterPin,
                pickupPoint = draft.pickupPoint,
                dropoffPoint = draft.dropoffPoint,
                routePoints = draft.routeResult?.points.orEmpty(),
                interactivePinMode = true,
                onMapTapped = { tapped ->
                    onMapLocationPicked(selectingPickup, tapped, null)
                },
                onCenterChanged = { center ->
                    mapCenterPin = center
                }
            )
            Button(
                onClick = {
                    onMapLocationPicked(selectingPickup, mapCenterPin, null)
                },
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
                    .testTag("confirm_map_pin_button")
            ) {
                Icon(Icons.Filled.AddLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (selectingPickup) "Set Pin as Pickup" else "Set Pin as Drop-off", style = MaterialTheme.typography.labelMedium)
            }
        }

        // Search Suggestions List
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(searchResults, key = { it.id }) { place ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("place_suggestion_${place.id}")
                        .clickable {
                            val accepted = onMapLocationPicked(
                                selectingPickup,
                                LatLngPoint(place.lat, place.lng),
                                place.name
                            )
                            if (accepted && selectingPickup) {
                                selectingPickup = false
                            }
                        },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (place.insideMunicipality) MaterialTheme.colorScheme.surface
                        else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (place.insideMunicipality) Icons.Filled.LocationOn else Icons.Filled.Warning,
                            contentDescription = null,
                            tint = if (place.insideMunicipality) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(place.name, style = MaterialTheme.typography.labelLarge)
                            Text(place.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (place.insideMunicipality) {
                            StatusPill("Allowed", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        } else {
                            StatusPill("Outside", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        Surface(shadowElevation = 6.dp, color = MaterialTheme.colorScheme.surface) {
            Button(
                onClick = onProceedToBooking,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
                    .height(50.dp)
                    .testTag("confirm_locations_button")
            ) {
                Text("Confirm Locations & Continue")
            }
        }
    }
}

@Composable
fun CustomerRideBookingScreen(
    vehicleType: VehicleType,
    draft: BookingDraftState,
    nearbyDrivers: List<DriverPresence>,
    settings: CompanySettings,
    isBusy: Boolean,
    language: AppLanguage,
    onSelectVehicleType: (VehicleType) -> Unit,
    onOfferedFareChange: (String) -> Unit,
    onPaymentMethodSelect: (PaymentMethod) -> Unit,
    onToggleShareLive: (Boolean) -> Unit,
    onEditLocations: () -> Unit,
    onToggleBookForOther: (Boolean) -> Unit = {},
    onBookedForChanged: (String, String) -> Unit = { _, _ -> },
    onToggleReturnTrip: (Boolean) -> Unit = {},
    onAddStop: (PlaceSuggestion) -> Unit = {},
    onRemoveStop: (Int) -> Unit = {},
    onApplyPromo: (String) -> Unit = {},
    onScheduleThisRoute: () -> Unit = {},
    onRequestRide: () -> Unit,
    onBack: () -> Unit
) {
    val strings = AppStrings.forLanguage(language)
    var promoInput by remember(draft.promoCodeInput) { mutableStateOf(draft.promoCodeInput) }
    var showStopPicker by remember { mutableStateOf(false) }

    val eligibleDrivers = remember(nearbyDrivers, vehicleType, draft.pickupPoint) {
        nearbyDrivers
            .filter {
                it.vehicleType == vehicleType.label &&
                    it.approved &&
                    it.online &&
                    it.insideMunicipality &&
                    MunicipalityGeofence.isInsideBarabardiya(it.lat, it.lng)
            }
            .sortedBy {
                MunicipalityGeofence.haversineDistanceKm(
                    draft.pickupPoint.lat,
                    draft.pickupPoint.lng,
                    it.lat,
                    it.lng
                )
            }
    }
    val distKm = draft.routeResult?.distanceKm
        ?: MunicipalityGeofence.estimateRoadDistanceKm(draft.pickupPoint, draft.dropoffPoint)
    val etaMin = draft.routeResult?.estimatedMinutes
        ?: MunicipalityGeofence.estimateTravelMinutes(distKm, vehicleType)
    val breakdown = draft.fareBreakdown ?: MunicipalityGeofence.calculateFareBreakdown(
        distanceKm = distKm,
        vehicleType = vehicleType,
        stopCount = draft.stops.size,
        returnTrip = draft.returnTrip,
        promoDiscountNpr = draft.appliedPromo?.discountNpr ?: 0.0,
        settings = settings
    )
    val suggestedFare = breakdown.suggestedTotalNpr

    Column(modifier = Modifier.fillMaxSize()) {
        BarbardiyaTopBar(
            title = if (vehicleType == VehicleType.BIKE) strings.bookBike else strings.bookAuto,
            subtitle = "${distKm} km • ~${etaMin} min",
            canNavigateBack = true,
            onBack = onBack,
            language = language
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = vehicleType == VehicleType.BIKE,
                    onClick = { onSelectVehicleType(VehicleType.BIKE) },
                    label = { Text("Bike Ride") },
                    leadingIcon = { Icon(Icons.Filled.DirectionsBike, contentDescription = null) },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = vehicleType == VehicleType.AUTO,
                    onClick = { onSelectVehicleType(VehicleType.AUTO) },
                    label = { Text("Auto Ride") },
                    leadingIcon = { Icon(Icons.Filled.ElectricRickshaw, contentDescription = null) },
                    modifier = Modifier.weight(1f)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
                    .clip(RoundedCornerShape(18.dp))
            ) {
                BarabardiyaMapView(
                    modifier = Modifier.fillMaxSize(),
                    initialCenter = draft.pickupPoint,
                    pickupPoint = draft.pickupPoint,
                    dropoffPoint = draft.dropoffPoint,
                    stopPoints = draft.stops.map { LatLngPoint(it.lat, it.lng) },
                    nearbyDrivers = eligibleDrivers,
                    routePoints = draft.routeResult?.points.orEmpty()
                )
            }

            // Route, Multi-Stop & Return Trip Card
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Route & Stops", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        TextButton(onClick = onEditLocations) { Text("Edit Route") }
                    }
                    Text("Pickup: ${draft.pickupAddress}", style = MaterialTheme.typography.bodySmall)
                    draft.stops.forEachIndexed { idx, s ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Stop ${idx + 1}: ${s.name.substringBefore(" (")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                            TextButton(onClick = { onRemoveStop(idx) }) { Text("Remove") }
                        }
                    }
                    Text("Drop-off: ${draft.dropoffAddress}", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showStopPicker = !showStopPicker }, modifier = Modifier.weight(1f)) {
                            Text(if (showStopPicker) "Hide Stops" else "+ Add Stop (${draft.stops.size}/3)")
                        }
                        OutlinedButton(onClick = onScheduleThisRoute, modifier = Modifier.weight(1f)) {
                            Text("Schedule Later")
                        }
                    }
                    if (showStopPicker) {
                        MunicipalityGeofence.CURATED_PLACES.filter { it.insideMunicipality }.take(5).forEach { p ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    onAddStop(p)
                                    showStopPicker = false
                                },
                                label = { Text("+ ${p.name}") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(strings.returnJourney, style = MaterialTheme.typography.bodySmall)
                        Switch(checked = draft.returnTrip, onCheckedChange = onToggleReturnTrip)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(strings.bookForOther, style = MaterialTheme.typography.bodySmall)
                        Switch(checked = draft.bookForAnotherPerson, onCheckedChange = onToggleBookForOther)
                    }
                    if (draft.bookForAnotherPerson) {
                        OutlinedTextField(
                            value = draft.bookedForName,
                            onValueChange = { onBookedForChanged(it, draft.bookedForPhone) },
                            label = { Text("Passenger Name") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = draft.bookedForPhone,
                            onValueChange = { onBookedForChanged(draft.bookedForName, it) },
                            label = { Text("Passenger Phone (+977)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Transparent Fare Breakdown & Promo Card
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(strings.fareBreakdown, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Base Fare: NPR ${breakdown.baseFareNpr.toInt()} • Distance (${distKm} km): NPR ${breakdown.distanceFareNpr.toInt()}", style = MaterialTheme.typography.bodySmall)
                    if (breakdown.multiStopFeeNpr > 0) {
                        Text("Multi-stop Fee: NPR ${breakdown.multiStopFeeNpr.toInt()}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (draft.returnTrip) {
                        Text("Return Journey Multiplier: x${breakdown.returnTripMultiplier}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (breakdown.promoDiscountNpr > 0) {
                        Text("Promo Discount (${draft.appliedPromo?.code}): -NPR ${breakdown.promoDiscountNpr.toInt()}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF15803D))
                    }
                    Text("Suggested Fare: NPR ${suggestedFare.toInt()} • Est. Arrival & Duration: ~${etaMin} min", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = promoInput,
                            onValueChange = { promoInput = it },
                            label = { Text(strings.promoCodeLabel) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = { onApplyPromo(promoInput) }) {
                            Text("Apply")
                        }
                    }
                }
            }

            // Offer Fare (inDrive-style negotiation)
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.offerFareNpr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = draft.offeredFareNpr,
                        onValueChange = onOfferedFareChange,
                        label = { Text("Preferred Fare (NPR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("offer_fare_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            (suggestedFare - 20).coerceAtLeast(30.0),
                            suggestedFare,
                            suggestedFare + 20,
                            suggestedFare + 50
                        ).forEach { quick ->
                            FilterChip(
                                selected = draft.offeredFareNpr == quick.toInt().toString(),
                                onClick = { onOfferedFareChange(quick.toInt().toString()) },
                                label = { Text("रु.${quick.toInt()}") }
                            )
                        }
                    }
                }
            }

            // Payment Method Selection
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Payment Method", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        if (settings.cashEnabled) {
                            FilterChip(
                                selected = draft.paymentMethod == PaymentMethod.CASH,
                                onClick = { onPaymentMethodSelect(PaymentMethod.CASH) },
                                label = { Text(strings.cashPayment) }
                            )
                        }
                        FilterChip(
                            selected = draft.paymentMethod == PaymentMethod.WALLET,
                            onClick = { onPaymentMethodSelect(PaymentMethod.WALLET) },
                            label = { Text(strings.walletPayment) }
                        )
                        if (settings.esewaEnabled) {
                            FilterChip(
                                selected = draft.paymentMethod == PaymentMethod.ESEWA,
                                onClick = { onPaymentMethodSelect(PaymentMethod.ESEWA) },
                                label = { Text(strings.esewaPayment) }
                            )
                        }
                        if (settings.khaltiEnabled) {
                            FilterChip(
                                selected = draft.paymentMethod == PaymentMethod.KHALTI,
                                onClick = { onPaymentMethodSelect(PaymentMethod.KHALTI) },
                                label = { Text(strings.khaltiPayment) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Share Live GPS with Driver", style = MaterialTheme.typography.labelLarge)
                            Text("Helps assigned driver find your exact pickup spot", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = draft.shareLiveLocation,
                            onCheckedChange = onToggleShareLive
                        )
                    }
                }
            }

            // Nearby Eligible Drivers inside Barabardiya Municipality
            Text("${strings.nearbyDrivers} (${eligibleDrivers.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (eligibleDrivers.isEmpty()) {
                EmptyStateCard(
                    icon = if (vehicleType == VehicleType.BIKE) Icons.Filled.DirectionsBike else Icons.Filled.ElectricRickshaw,
                    title = strings.noDriversNearby,
                    subtitle = "You can still send your ride request; nearby drivers coming online inside Barabardiya will see it immediately."
                )
            } else {
                eligibleDrivers.forEach { d ->
                    val dKm = ((MunicipalityGeofence.haversineDistanceKm(
                        draft.pickupPoint.lat, draft.pickupPoint.lng, d.lat, d.lng
                    ) * 10.0).toInt() / 10.0)
                    Card(shape = RoundedCornerShape(14.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (vehicleType == VehicleType.BIKE) Icons.Filled.DirectionsBike else Icons.Filled.ElectricRickshaw,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(d.displayName, style = MaterialTheme.typography.labelLarge)
                                Text("${d.vehicleModel} • ${d.vehicleNumber}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("$dKm km away", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Star, contentDescription = null, tint = MarigoldAccent, modifier = Modifier.size(14.dp))
                                    Text("${d.rating}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surface) {
            Button(
                onClick = onRequestRide,
                enabled = !isBusy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
                    .height(52.dp)
                    .testTag("send_ride_request_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("${strings.requestRide} • NPR ${draft.offeredFareNpr}")
                }
            }
        }
    }
}
