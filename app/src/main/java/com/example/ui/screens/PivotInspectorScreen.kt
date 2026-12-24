package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.*
import com.example.ui.PivotSessionViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PivotInspectorScreen(
    userRole: String = "nina", // "nina" or "runner"
    sessionViewModel: PivotSessionViewModel,
    onLogout: () -> Unit
) {
    val state by sessionViewModel.state.collectAsStateWithLifecycle()
    val firstName = if (userRole == "runner") "Photo Runner" else state.currentUserName.substringBefore(" ").ifBlank { "Nina" }
    var selectedTab by remember { mutableStateOf(InspectorTab.ORDERS) }

    var activeInspectionOrderId by remember { mutableStateOf<String?>(null) }
    val activeInspectionOrder = activeInspectionOrderId?.let { id -> state.orders.firstOrNull { it.id == id } }
    var showRouteMapModal by remember { mutableStateOf(false) }
    var showAddVendorModal by remember { mutableStateOf(false) }
    var showMlsAccessModal by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Hello $firstName", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = PivotNavy)) },
                actions = {
                    IconButton(
                        onClick = {
                            if (userRole == "runner") sessionViewModel.refreshRunnerBoard()
                            else sessionViewModel.refreshRealtorWorkspace()
                        },
                        enabled = !state.isSyncing,
                        modifier = Modifier.testTag("inspector_refresh_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Sync orders", tint = PivotNavy)
                    }
                    TextButton(onClick = onLogout, modifier = Modifier.testTag("inspector_logout_button")) {
                        Icon(Icons.Default.Logout, contentDescription = "Log out", tint = PivotNavy, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Logout", color = PivotNavy, fontWeight = FontWeight.SemiBold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                val tabs = if (userRole == "runner") {
                    listOf(InspectorTab.ORDERS, InspectorTab.PHOTO_APP)
                } else {
                    InspectorTab.entries
                }
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label, tint = if (selectedTab == tab) PivotNavy else Color.Gray) },
                        label = { Text(tab.label, color = if (selectedTab == tab) PivotNavy else Color.Gray, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = PivotLightBg2),
                        modifier = Modifier.testTag("inspector_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize().background(PivotLightBg1)) {
            if (state.isSyncing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = PivotNavy)
            }
            if (state.syncErrorMessage != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFEE2E2)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(state.syncErrorMessage.orEmpty(), color = Color(0xFF991B1B), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = { sessionViewModel.clearMessages() }) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss error", tint = Color(0xFF991B1B))
                        }
                    }
                }
            }
            if (state.syncStatusMessage != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFD1FAE5)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(state.syncStatusMessage.orEmpty(), color = Color(0xFF065F46), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = { sessionViewModel.clearMessages() }) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss message", tint = Color(0xFF065F46))
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (selectedTab) {
                    InspectorTab.ORDERS -> InspectorOrdersView(
                        orders = state.orders,
                        onOpenInspection = { order -> activeInspectionOrderId = order.id },
                        onOpenRouteMap = { showRouteMapModal = true }
                    )
                    InspectorTab.PHOTO_APP -> InspectorPhotoAppView(
                        orders = state.orders,
                        onOpenInspection = { order -> activeInspectionOrderId = order.id }
                    )
                    InspectorTab.VALUATION_SETTINGS -> if (userRole != "runner") {
                        InspectorValuationSettingsView(
                            orders = state.orders,
                            submissionPreference = state.submissionPreference,
                            onPreferenceChange = { sessionViewModel.setSubmissionPreference(it) },
                            onApproveReport = { orderId -> sessionViewModel.approveRealtorReport(orderId) }
                        )
                    }
                    InspectorTab.CREDENTIAL_VAULT -> if (userRole != "runner") {
                        InspectorCredentialVaultView(
                            mlsCredential = state.mlsCredential,
                            credentials = state.vendorCredentials,
                            autoEnroll = state.autoEnrollVendors,
                            onAutoEnrollChange = { sessionViewModel.setAutoEnroll(it) },
                            autoAccept = state.autoAcceptOrders,
                            onAutoAcceptChange = { sessionViewModel.setAutoAccept(it) },
                            minFee = state.minFeeFilter,
                            onMinFeeChange = { sessionViewModel.setMinFeeFilter(it) },
                            maxRadius = state.maxRadiusFilter,
                            onMaxRadiusChange = { sessionViewModel.setMaxRadiusFilter(it) },
                            onConfigureMls = { showMlsAccessModal = true },
                            onAddVendor = { showAddVendorModal = true }
                        )
                    }
                    InspectorTab.PAYMENTS -> if (userRole != "runner") {
                        InspectorPaymentsView(orders = state.orders)
                    }
                }
            }
        }
    }

    if (activeInspectionOrder != null) {
        InspectionWorkspaceModal(
            order = activeInspectionOrder,
            submissionPreference = state.submissionPreference,
            isUploading = state.isUploadingPhoto,
            onUploadPhotoBytes = { slotKey, fileName, mimeType, bytes ->
                sessionViewModel.uploadOrderPhoto(activeInspectionOrder.id, slotKey, fileName, mimeType, bytes)
            },
            onCheckPhotoQuality = { photoId ->
                sessionViewModel.checkPhotoQuality(activeInspectionOrder.id, photoId)
            },
            onUpdateOrder = { updated, completed ->
                sessionViewModel.updateOrderFromField(updated, completedPhotos = completed)
            },
            onDismiss = { activeInspectionOrderId = null }
        )
    }

    if (showRouteMapModal) {
        RouteOptimizerDialog(
            stops = state.routeStops,
            orders = state.orders,
            isLoading = state.isLoadingRoute,
            onComputeRoute = { lat, lng -> sessionViewModel.loadOptimizedRoute(lat, lng) },
            onDismiss = { showRouteMapModal = false }
        )
    }

    if (showMlsAccessModal) {
        var boardName by remember { mutableStateOf(state.mlsCredential.boardName) }
        var endpointUrl by remember { mutableStateOf(state.mlsCredential.resoEndpointUrl.ifBlank { "https://" }) }
        var bearerToken by remember { mutableStateOf(state.mlsCredential.bearerToken) }

        AlertDialog(
            containerColor = Color.White,
            titleContentColor = PivotNavy,
            textContentColor = PivotNavy,
            onDismissRequest = { showMlsAccessModal = false },
            title = { Text("MLS Access Credentials", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = boardName,
                        onValueChange = { boardName = it },
                        label = { Text("MLS Board Name (e.g., Bright MLS)") },
                        modifier = Modifier.fillMaxWidth().testTag("mls_board_input")
                    )
                    OutlinedTextField(
                        value = endpointUrl,
                        onValueChange = { endpointUrl = it },
                        label = { Text("RESO Web API Endpoint URL") },
                        placeholder = { Text("https://api.examplemls.com/OData") },
                        modifier = Modifier.fillMaxWidth().testTag("mls_endpoint_input")
                    )
                    OutlinedTextField(
                        value = bearerToken,
                        onValueChange = { bearerToken = it },
                        label = { Text("Access / Bearer Token") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth().testTag("mls_token_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (endpointUrl.isNotBlank() && bearerToken.isNotBlank()) {
                            sessionViewModel.saveMlsCredential(boardName, endpointUrl, bearerToken)
                            showMlsAccessModal = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PivotNavy),
                    modifier = Modifier.testTag("save_mls_credentials_button")
                ) {
                    Text("Save MLS Access")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMlsAccessModal = false }) { Text("Cancel", color = Color.Gray) }
            }
        )
    }

    if (showAddVendorModal) {
        var portalKey by remember { mutableStateOf("groundworks") }
        var vUser by remember { mutableStateOf("") }
        var vPass by remember { mutableStateOf("") }

        AlertDialog(
            containerColor = Color.White,
            titleContentColor = PivotNavy,
            textContentColor = PivotNavy,
            onDismissRequest = { showAddVendorModal = false },
            title = { Text("Connect Vendor Portal", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = portalKey == "groundworks",
                            onClick = { portalKey = "groundworks" },
                            label = { Text("GroundWorks", maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = portalKey == "class_valuation",
                            onClick = { portalKey = "class_valuation" },
                            label = { Text("Class Valuation", maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(value = vUser, onValueChange = { vUser = it }, label = { Text("Portal Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = vPass,
                        onValueChange = { vPass = it },
                        label = { Text("Portal Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Passwords are encrypted on the server and never returned to the device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PivotSlateGray
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (vUser.isNotBlank() && vPass.isNotBlank()) {
                            sessionViewModel.savePortalCredentialToServer(portalKey, vUser, vPass)
                            vPass = ""
                            showAddVendorModal = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PivotNavy),
                    modifier = Modifier.testTag("save_vendor_credential_button")
                ) {
                    Text("Save & Encrypt")
                }
            },
            dismissButton = {
                TextButton(onClick = { vPass = ""; showAddVendorModal = false }) { Text("Cancel", color = Color.Gray) }
            }
        )
    }
}

enum class InspectorTab(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    ORDERS("Orders & Router", Icons.Default.Assignment),
    PHOTO_APP("Photo App", Icons.Default.CameraAlt),
    VALUATION_SETTINGS("Valuation & Settings", Icons.Default.Settings),
    CREDENTIAL_VAULT("Credential Vault", Icons.Default.VpnKey),
    PAYMENTS("CRM & Billing", Icons.Default.Payments)
}

@SuppressLint("MissingPermission")
private fun readCurrentLocation(
    context: android.content.Context,
    onResult: (Location?) -> Unit
) {
    val lm = context.getSystemService(LocationManager::class.java)
    if (lm == null) {
        onResult(null)
        return
    }
    val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    if (!hasFine && !hasCoarse) {
        onResult(null)
        return
    }

    val bestLastKnown = listOfNotNull(
        if (hasFine && lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) else null,
        if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) else null,
        lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
    ).maxByOrNull { it.time }

    if (bestLastKnown != null && (System.currentTimeMillis() - bestLastKnown.time) < 5 * 60_000L) {
        onResult(bestLastKnown)
        return
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val provider = when {
            hasFine && lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            else -> null
        }
        if (provider != null) {
            lm.getCurrentLocation(provider, CancellationSignal(), context.mainExecutor) { loc ->
                onResult(loc ?: bestLastKnown)
            }
            return
        }
    }
    onResult(bestLastKnown)
}

@Composable
private fun RouteOptimizerDialog(
    stops: List<PivotRouteStop>,
    orders: List<PivotOrder>,
    isLoading: Boolean,
    onComputeRoute: (Double, Double) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var latInput by remember { mutableStateOf("38.9907") }
    var lngInput by remember { mutableStateOf("-77.0261") }
    var gpsStatus by remember { mutableStateOf<String?>(null) }
    var isFetchingGps by remember { mutableStateOf(false) }

    val triggerGpsRead = {
        isFetchingGps = true
        gpsStatus = "Getting device location..."
        readCurrentLocation(context) { loc ->
            isFetchingGps = false
            if (loc != null) {
                latInput = "%.5f".format(loc.latitude)
                lngInput = "%.5f".format(loc.longitude)
                gpsStatus = "GPS location loaded."
                onComputeRoute(loc.latitude, loc.longitude)
            } else {
                gpsStatus = "No GPS fix available. Turn on Location or enter coordinates manually."
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            triggerGpsRead()
        } else {
            gpsStatus = "Location permission denied. Enter coordinates manually to optimize."
        }
    }

    AlertDialog(
        containerColor = Color.White,
        titleContentColor = PivotNavy,
        textContentColor = Color.DarkGray,
        onDismissRequest = onDismiss,
        title = { Text("Orders & Router", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.heightIn(max = 440.dp)) {
                OutlinedButton(
                    onClick = {
                        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (hasFine || hasCoarse) {
                            triggerGpsRead()
                        } else {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    },
                    enabled = !isFetchingGps && !isLoading,
                    modifier = Modifier.fillMaxWidth().testTag("use_my_gps_button")
                ) {
                    if (isFetchingGps) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = PivotNavy)
                        Spacer(Modifier.width(6.dp))
                    } else {
                        Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp), tint = PivotNavy)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(if (isFetchingGps) "Finding GPS..." else "Use My GPS", color = PivotNavy, fontWeight = FontWeight.Bold)
                }

                if (gpsStatus != null) {
                    Text(
                        text = gpsStatus.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (gpsStatus!!.contains("loaded", ignoreCase = true)) Color(0xFF065F46) else PivotSlateGray
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = latInput, onValueChange = { latInput = it }, label = { Text("Start Lat") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = lngInput, onValueChange = { lngInput = it }, label = { Text("Start Lng") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Button(
                    onClick = {
                        val lat = latInput.toDoubleOrNull()
                        val lng = lngInput.toDoubleOrNull()
                        if (lat != null && lng != null) onComputeRoute(lat, lng)
                    },
                    enabled = !isLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = PivotNavy),
                    modifier = Modifier.fillMaxWidth().testTag("optimize_route_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(if (isLoading) "Calculating..." else "Optimize Driving Order")
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (stops.isNotEmpty()) {
                        items(stops) { stop ->
                            Surface(color = PivotLightBg2, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${stop.stopNumber}. ${stop.address}", fontWeight = FontWeight.Bold, color = PivotNavy)
                                    if (stop.dueDate.isNotBlank()) Text("Due: ${stop.dueDate}", style = MaterialTheme.typography.bodySmall)
                                    if (stop.googleMapsUrl.startsWith("https://")) {
                                        TextButton(
                                            onClick = {
                                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(stop.googleMapsUrl))
                                                context.startActivity(intent)
                                            },
                                            contentPadding = PaddingValues(0.dp)
                                        ) {
                                            Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp), tint = PivotNavy)
                                            Spacer(Modifier.width(4.dp))
                                            Text("Open in Google Maps", color = PivotNavy, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    } else if (orders.isNotEmpty()) {
                        items(orders) { order ->
                            Surface(color = PivotLightBg2, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    "${order.address} (Due ${order.dueDate})",
                                    fontWeight = FontWeight.Medium,
                                    color = PivotNavy,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    } else {
                        item {
                            Text("No active stops loaded yet.", style = MaterialTheme.typography.bodySmall, color = PivotSlateGray)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = PivotNavy)) { Text("Close") }
        }
    )
}

@Composable
fun InspectorOrdersView(
    orders: List<PivotOrder>,
    onOpenInspection: (PivotOrder) -> Unit,
    onOpenRouteMap: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Orders & Router", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PivotNavy)
                Button(
                    onClick = onOpenRouteMap,
                    colors = ButtonDefaults.buttonColors(containerColor = PivotNavy),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Route Map")
                }
            }
        }

        if (orders.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("No orders assigned yet", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PivotNavy)
                        Text("Tap the refresh icon at the top to sync with the server.", style = MaterialTheme.typography.bodySmall, color = PivotSlateGray)
                    }
                }
            }
        }

        items(orders, key = { it.id }) { order ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth().clickable { onOpenInspection(order) }
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = PivotLightBg2, shape = RoundedCornerShape(6.dp)) {
                            Text(order.clientLender, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), color = PivotNavy, fontWeight = FontWeight.Bold)
                        }
                        if (order.fee > 0) {
                            Text("$${order.fee.toInt()}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color(0xFF059669))
                        }
                    }

                    Text(order.address, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PivotNavy)
                    Text("${order.inspectionType} • Due: ${order.dueDate}", style = MaterialTheme.typography.bodyMedium, color = Color.DarkGray)
                    if (order.accessNotes.isNotBlank()) {
                        Text("Access: ${order.accessNotes}", style = MaterialTheme.typography.bodySmall, color = PivotSlateGray)
                    }

                    HorizontalDivider(color = PivotBorderGray.copy(alpha = 0.5f))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        val statusEnum = PivotOrderStatus.fromRaw(order.status)
                        Surface(
                            color = when (statusEnum) {
                                PivotOrderStatus.COMPLETED, PivotOrderStatus.QC_AUTO_FIXED -> Color(0xFFD1FAE5)
                                PivotOrderStatus.IN_PROGRESS, PivotOrderStatus.QC_REVIEW -> Color(0xFFFEF3C7)
                                PivotOrderStatus.AUTO_SUBMITTED, PivotOrderStatus.APPROVED -> Color(0xFFE0E7FF)
                                PivotOrderStatus.CANCELED -> Color(0xFFFEE2E2)
                                else -> Color(0xFFE2E8F0)
                            },
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = statusEnum.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = PivotNavy,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Button(
                            onClick = { onOpenInspection(order) },
                            colors = ButtonDefaults.buttonColors(containerColor = PivotNavy),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Open Photo App")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InspectorPhotoAppView(
    orders: List<PivotOrder>,
    onOpenInspection: (PivotOrder) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Photo App", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PivotNavy)
        }

        if (orders.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "No orders available for photo capture yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PivotSlateGray,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        }

        items(orders, key = { it.id }) { order ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth().clickable { onOpenInspection(order) }
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(order.address, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PivotNavy)
                    Text("Client: ${order.clientLender} • Photos: ${order.photos.size}", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                    Button(
                        onClick = { onOpenInspection(order) },
                        colors = ButtonDefaults.buttonColors(containerColor = PivotNavy),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Capture / Upload Photos")
                    }
                }
            }
        }
    }
}

@Composable
fun InspectorValuationSettingsView(
    orders: List<PivotOrder>,
    submissionPreference: String,
    onPreferenceChange: (String) -> Unit,
    onApproveReport: (String) -> Unit
) {
    val reviewReadyOrders = orders.filter { it.generatedReportText.isNotBlank() }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Valuation Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PivotNavy)
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("BPO / PCR Processing Preference", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PivotNavy)

                    Row(
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().clickable { onPreferenceChange("review") },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        RadioButton(selected = submissionPreference == "review", onClick = { onPreferenceChange("review") })
                        Column {
                            Text("Review First Before Submitting", fontWeight = FontWeight.Bold, color = PivotNavy)
                            Text("Holds completed reports for your approval before final vendor submission.", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().clickable { onPreferenceChange("auto") },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        RadioButton(selected = submissionPreference == "auto", onClick = { onPreferenceChange("auto") })
                        Column {
                            Text("Auto BPO Processing (Direct Auto-Submit)", fontWeight = FontWeight.Bold, color = PivotNavy)
                            Text("Completes, quality-checks, submits, and resolves post-submission QC automatically.", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                        }
                    }
                }
            }
        }

        if (reviewReadyOrders.isNotEmpty()) {
            item {
                Text("Reports Ready for Review", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PivotNavy)
            }
            items(reviewReadyOrders, key = { it.id }) { order ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${order.reportType} • ${order.address}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PivotNavy, modifier = Modifier.weight(1f))
                            Surface(color = PivotLightBg2, shape = RoundedCornerShape(6.dp)) {
                                Text(PivotOrderStatus.fromRaw(order.status).label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = PivotNavy, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                        }
                        Surface(color = PivotLightBg1, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = order.generatedReportText.take(600) + if (order.generatedReportText.length > 600) "…" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.DarkGray,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        if (order.status != PivotOrderStatus.APPROVED.name && order.status != PivotOrderStatus.AUTO_SUBMITTED.name && order.status != PivotOrderStatus.QC_AUTO_FIXED.name) {
                            Button(
                                onClick = { onApproveReport(order.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                                modifier = Modifier.fillMaxWidth().testTag("realtor_approve_${order.id}")
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Approve & Submit ${order.reportType}", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InspectorCredentialVaultView(
    mlsCredential: MlsAccessCredential,
    credentials: List<VendorCredential>,
    autoEnroll: Boolean,
    onAutoEnrollChange: (Boolean) -> Unit,
    autoAccept: Boolean,
    onAutoAcceptChange: (Boolean) -> Unit,
    minFee: String,
    onMinFeeChange: (String) -> Unit,
    maxRadius: String,
    onMaxRadiusChange: (String) -> Unit,
    onConfigureMls: () -> Unit,
    onAddVendor: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Credential Vault", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PivotNavy)
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.HomeWork, contentDescription = null, tint = PivotNavy)
                            Text("MLS Access", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PivotNavy)
                        }
                        Button(
                            onClick = onConfigureMls,
                            colors = ButtonDefaults.buttonColors(containerColor = PivotNavy),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.testTag("configure_mls_button")
                        ) {
                            Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (mlsCredential.isConfigured) "Update MLS" else "Load MLS")
                        }
                    }

                    Surface(color = PivotLightBg2, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                                Text(mlsCredential.boardName.ifBlank { "RESO Web API MLS" }, fontWeight = FontWeight.Bold, color = PivotNavy)
                                Text(
                                    text = if (mlsCredential.isConfigured) {
                                        "Token: ${mlsCredential.maskedToken} • ${mlsCredential.lastSyncedStatus}"
                                    } else {
                                        "Add your RESO endpoint URL and access token for live pulls."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.DarkGray
                                )
                            }
                            Surface(
                                color = if (mlsCredential.isConfigured) Color(0xFFD1FAE5) else Color(0xFFFEF3C7),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = if (mlsCredential.isConfigured) "Loaded" else "Setup Needed",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (mlsCredential.isConfigured) Color(0xFF065F46) else Color(0xFF92400E),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Vendor Portals", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PivotNavy)
                        Button(
                            onClick = onAddVendor,
                            colors = ButtonDefaults.buttonColors(containerColor = PivotNavy),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.testTag("add_vendor_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Connect")
                        }
                    }

                    if (credentials.isEmpty()) {
                        Text("No vendor portal logins saved yet.", style = MaterialTheme.typography.bodySmall, color = PivotSlateGray)
                    } else {
                        credentials.forEach { vc ->
                            Surface(color = PivotLightBg2, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                                        Text(vc.vendorName, fontWeight = FontWeight.Bold, color = PivotNavy)
                                        Text("User: ${vc.username} • Pass: ${vc.maskedPass}", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                                    }
                                    Surface(color = if (vc.isConnected) Color(0xFFD1FAE5) else Color(0xFFE2E8F0), shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = if (vc.isConnected) "Connected" else "Saved",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (vc.isConnected) Color(0xFF065F46) else Color(0xFF334155),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Automation Rules", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PivotNavy)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Automated Vendor Enrollment", fontWeight = FontWeight.SemiBold, color = PivotNavy, modifier = Modifier.weight(1f))
                        Switch(checked = autoEnroll, onCheckedChange = onAutoEnrollChange)
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Smart Order Auto-Accept", fontWeight = FontWeight.SemiBold, color = PivotNavy, modifier = Modifier.weight(1f))
                        Switch(checked = autoAccept, onCheckedChange = onAutoAcceptChange)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(value = minFee, onValueChange = onMinFeeChange, label = { Text("Min Fee ($)") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = maxRadius, onValueChange = onMaxRadiusChange, label = { Text("Max Radius (Miles)") }, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun InspectorPaymentsView(orders: List<PivotOrder>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = PivotNavy),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Realtor CRM & Subscription Status", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Subscription Status", style = MaterialTheme.typography.bodySmall, color = Color.LightGray)
                            Text("Pro Plan – Active", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(0xFF34D399))
                        }
                        Column {
                            Text("Balance", style = MaterialTheme.typography.bodySmall, color = Color.LightGray)
                            Text("$0.00", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color(0xFF34D399))
                        }
                    }
                }
            }
        }

        item {
            Text("Valuation Order History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PivotNavy)
        }

        if (orders.isEmpty()) {
            item {
                Text("No orders synced yet.", style = MaterialTheme.typography.bodySmall, color = PivotSlateGray)
            }
        }

        items(orders, key = { it.id }) { order ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(order.address, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PivotNavy, modifier = Modifier.weight(1f))
                        if (order.fee > 0) Text("$${order.fee.toInt()}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(0xFF059669))
                    }
                    Text("Client: ${order.clientLender}", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                    Text("Status: ${PivotOrderStatus.fromRaw(order.status).label}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = PivotNavy)
                }
            }
        }
    }
}

@Composable
fun InspectionWorkspaceModal(
    order: PivotOrder,
    submissionPreference: String,
    isUploading: Boolean,
    onUploadPhotoBytes: (slotKey: String, fileName: String, mimeType: String, bytes: ByteArray) -> Unit,
    onCheckPhotoQuality: (photoId: String) -> Unit,
    onUpdateOrder: (PivotOrder, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var mutableOrder by remember(order.id, order.photos.size) { mutableStateOf(order) }
    var selectedSlotKey by remember { mutableStateOf(order.checklistItems.firstOrNull()?.id ?: "exterior_front") }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null && bytes.isNotEmpty()) {
                val ext = if (mime.contains("png")) "png" else "jpg"
                onUploadPhotoBytes(selectedSlotKey, "${selectedSlotKey}_${System.currentTimeMillis()}.$ext", mime, bytes)
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null && bytes.isNotEmpty()) {
                onUploadPhotoBytes(selectedSlotKey, "${selectedSlotKey}_${System.currentTimeMillis()}.jpg", "image/jpeg", bytes)
            }
        }
    }

    AlertDialog(
        containerColor = Color.White,
        titleContentColor = PivotNavy,
        textContentColor = Color.DarkGray,
        onDismissRequest = onDismiss,
        title = { Text("Photo App Workspace", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth().height(460.dp)) {
                item {
                    Text(mutableOrder.address, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PivotNavy)
                    Text("Type: ${mutableOrder.inspectionType}", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                    Spacer(Modifier.height(4.dp))
                    Text("Select Photo Slot:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                }

                items(mutableOrder.checklistItems) { chk ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (selectedSlotKey == chk.id) PivotLightBg2 else Color.Transparent, RoundedCornerShape(8.dp))
                            .clickable { selectedSlotKey = chk.id }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selectedSlotKey == chk.id, onClick = { selectedSlotKey = chk.id })
                        Text(
                            text = if (chk.isCompleted) "✓ ${chk.category}" else chk.category,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = PivotNavy
                        )
                    }
                }

                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val scansDir = File(context.cacheDir, "scans").apply { mkdirs() }
                                val file = File(scansDir, "capture_${System.currentTimeMillis()}.jpg")
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                pendingCameraUri = uri
                                cameraLauncher.launch(uri)
                            },
                            enabled = !isUploading,
                            colors = ButtonDefaults.buttonColors(containerColor = PivotNavy),
                            modifier = Modifier.weight(1f).testTag("take_photo_button")
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Camera", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isUploading,
                            modifier = Modifier.weight(1f).testTag("pick_photo_button")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Gallery", maxLines = 1)
                        }
                    }

                    if (isUploading) {
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = PivotNavy)
                            Text("Uploading photo to server...", style = MaterialTheme.typography.bodySmall, color = PivotNavy)
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text("Uploaded Photos (${mutableOrder.photos.size}):", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    mutableOrder.photos.forEach { p ->
                        Surface(color = PivotLightBg2, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("[${p.category}] ${p.notes.ifBlank { p.slotKey }}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = PivotNavy)
                                if (p.visionCheckSummary.isNotBlank()) {
                                    Text("Quality Check: ${p.visionCheckSummary}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF065F46))
                                } else if (p.id.isNotBlank()) {
                                    TextButton(
                                        onClick = { onCheckPhotoQuality(p.id) },
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Text("Check Photo Quality", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = PivotNavy)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onUpdateOrder(mutableOrder, true)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                modifier = Modifier.testTag("complete_photos_button")
            ) {
                Text(if (submissionPreference == "auto") "Complete & Auto-Submit" else "Complete Photos")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = Color.Gray) }
        }
    )
}
