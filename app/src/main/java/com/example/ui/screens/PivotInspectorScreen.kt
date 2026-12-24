package com.example.ui.screens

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.*
import com.example.ui.PivotSessionViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PivotInspectorScreen(
    userRole: String = "nina", // "nina" or "runner"
    sessionViewModel: PivotSessionViewModel,
    onLogout: () -> Unit
) {
    val firstName = if (userRole == "runner") "Photo Runner" else "Nina"
    val state by sessionViewModel.state.collectAsStateWithLifecycle()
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
        Box(modifier = Modifier.padding(padding).fillMaxSize().background(PivotLightBg1)) {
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

    if (activeInspectionOrder != null) {
        InspectionWorkspaceModal(
            order = activeInspectionOrder,
            submissionPreference = state.submissionPreference,
            onUpdateOrder = { updated, completed ->
                sessionViewModel.updateOrderFromField(updated, completedPhotos = completed)
            },
            onDismiss = { activeInspectionOrderId = null }
        )
    }

    if (showRouteMapModal) {
        AlertDialog(
            containerColor = Color.White,
            titleContentColor = PivotNavy,
            textContentColor = Color.DarkGray,
            onDismissRequest = { showRouteMapModal = false },
            title = { Text("Orders & Router", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(color = PivotLightBg2, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.orders.forEachIndexed { idx, order ->
                                Text("${idx + 1}. ${order.address} (Due ${order.dueDate})", fontWeight = FontWeight.Bold, color = PivotNavy)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showRouteMapModal = false }, colors = ButtonDefaults.buttonColors(containerColor = PivotNavy)) {
                    Text("Close")
                }
            }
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
        var vName by remember { mutableStateOf("") }
        var vUrl by remember { mutableStateOf("https://") }
        var vUser by remember { mutableStateOf("") }
        var vPass by remember { mutableStateOf("") }

        AlertDialog(
            containerColor = Color.White,
            titleContentColor = PivotNavy,
            textContentColor = PivotNavy,
            onDismissRequest = { showAddVendorModal = false },
            title = { Text("Add Vendor Credential", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = vName, onValueChange = { vName = it }, label = { Text("Vendor Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = vUrl, onValueChange = { vUrl = it }, label = { Text("Portal URL") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = vUser, onValueChange = { vUser = it }, label = { Text("Username") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = vPass,
                        onValueChange = { vPass = it },
                        label = { Text("Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (vName.isNotBlank() && vUser.isNotBlank()) {
                            sessionViewModel.addVendorCredential(vName, vUrl, vUser)
                            showAddVendorModal = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PivotNavy)
                ) {
                    Text("Save & Connect")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddVendorModal = false }) { Text("Cancel", color = Color.Gray) }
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

        items(orders) { order ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth().clickable { onOpenInspection(order) }
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = PivotLightBg2,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(order.clientLender, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), color = PivotNavy, fontWeight = FontWeight.Bold)
                        }
                        Text("$${order.fee.toInt()}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color(0xFF059669))
                    }

                    Text(order.address, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PivotNavy)
                    Text("${order.inspectionType} • Due: ${order.dueDate}", style = MaterialTheme.typography.bodyMedium, color = Color.DarkGray)

                    HorizontalDivider(color = PivotBorderGray.copy(alpha = 0.5f))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        val statusEnum = PivotOrderStatus.fromRaw(order.status)
                        Surface(
                            color = when (statusEnum) {
                                PivotOrderStatus.COMPLETED, PivotOrderStatus.QC_AUTO_FIXED -> Color(0xFFD1FAE5)
                                PivotOrderStatus.IN_PROGRESS, PivotOrderStatus.QC_REVIEW -> Color(0xFFFEF3C7)
                                PivotOrderStatus.AUTO_SUBMITTED, PivotOrderStatus.APPROVED -> Color(0xFFE0E7FF)
                                else -> Color(0xFFE2E8F0)
                            },
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = statusEnum.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = when (statusEnum) {
                                    PivotOrderStatus.COMPLETED, PivotOrderStatus.QC_AUTO_FIXED -> Color(0xFF065F46)
                                    PivotOrderStatus.IN_PROGRESS, PivotOrderStatus.QC_REVIEW -> Color(0xFF92400E)
                                    PivotOrderStatus.AUTO_SUBMITTED, PivotOrderStatus.APPROVED -> Color(0xFF3730A3)
                                    else -> Color(0xFF334155)
                                },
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

        items(orders) { order ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth().clickable { onOpenInspection(order) }
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(order.address, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PivotNavy)
                    Text("Client: ${order.clientLender} • Fee: $${order.fee.toInt()}", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                    Button(
                        onClick = { onOpenInspection(order) },
                        colors = ButtonDefaults.buttonColors(containerColor = PivotNavy),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Capture Property Photos")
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

        // Dedicated MLS Access Card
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
                                Text(
                                    text = mlsCredential.boardName.ifBlank { "RESO Web API MLS" },
                                    fontWeight = FontWeight.Bold,
                                    color = PivotNavy
                                )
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
                            Text("Add Vendor")
                        }
                    }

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
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Automated Vendor Enrollment", fontWeight = FontWeight.SemiBold, color = PivotNavy)
                        }
                        Switch(checked = autoEnroll, onCheckedChange = onAutoEnrollChange)
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Smart Order Auto-Accept", fontWeight = FontWeight.SemiBold, color = PivotNavy)
                        }
                        Switch(checked = autoAccept, onCheckedChange = onAutoAcceptChange)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = minFee,
                            onValueChange = onMinFeeChange,
                            label = { Text("Min Fee ($)") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxRadius,
                            onValueChange = onMaxRadiusChange,
                            label = { Text("Max Radius (Miles)") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun InspectorPaymentsView(orders: List<PivotOrder>) {
    val totalEarned = orders.filter { it.status == PivotOrderStatus.APPROVED.name || it.status == PivotOrderStatus.AUTO_SUBMITTED.name }.sumOf { it.fee }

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

        items(orders) { order ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(order.address, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PivotNavy)
                        Text("$${order.fee.toInt()}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(0xFF059669))
                    }
                    Text("Client: ${order.clientLender}", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                    Text("Status: ${order.payoutStatus}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = PivotNavy)
                }
            }
        }
    }
}

@Composable
fun InspectionWorkspaceModal(
    order: PivotOrder,
    submissionPreference: String,
    onUpdateOrder: (PivotOrder, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var mutableOrder by remember { mutableStateOf(order) }
    var notesInput by remember { mutableStateOf("") }

    AlertDialog(
        containerColor = Color.White,
        titleContentColor = PivotNavy,
        textContentColor = Color.DarkGray,
        onDismissRequest = onDismiss,
        title = { Text("Photo App Workspace", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth().height(440.dp)) {
                item {
                    Text(mutableOrder.address, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PivotNavy)
                    Text("Type: ${mutableOrder.inspectionType}", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                    Spacer(Modifier.height(4.dp))
                    Text("Checklist Items:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                }

                items(mutableOrder.checklistItems) { chk ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Checkbox(
                                checked = chk.isCompleted,
                                onCheckedChange = { checked ->
                                    val updatedChecklist = mutableOrder.checklistItems.map { if (it.id == chk.id) it.copy(isCompleted = checked) else it }
                                    mutableOrder = mutableOrder.copy(checklistItems = updatedChecklist)
                                }
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(chk.category, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(4.dp))
                    Text("Photo Capture:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                    OutlinedTextField(
                        value = notesInput,
                        onValueChange = { notesInput = it },
                        label = { Text("Condition Observation") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (notesInput.isNotBlank()) {
                                val newPhoto = PivotPhotoItem("ph_${System.currentTimeMillis()}", "Exterior/Interior", "photo.jpg", notesInput)
                                mutableOrder = mutableOrder.copy(photos = mutableOrder.photos + newPhoto)
                                notesInput = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PivotNavy),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Capture Photo")
                    }

                    Text("Attached Photos (${mutableOrder.photos.size}):", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    mutableOrder.photos.forEach { p ->
                        Surface(color = PivotLightBg2, shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                            Text("📸 [${p.category}] ${p.notes}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp))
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
