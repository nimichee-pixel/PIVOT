package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PivotInspectorScreen(
    userRole: String = "nina", // "nina" or "runner"
    onLogout: () -> Unit
) {
    val firstName = if (userRole == "runner") "Photo Runner" else "Nina"
    var selectedTab by remember { mutableStateOf(InspectorTab.ORDERS) }

    var ordersList by remember {
        mutableStateOf(
            listOf(
                PivotOrder(
                    id = "ord_1",
                    address = "8421 Piney Branch Rd, Silver Spring, MD",
                    clientLender = "GroundWorks Valuation",
                    inspectionType = "Exterior Drive-By BPO & Occupancy",
                    fee = 75.0,
                    dueDate = "Today, 5:00 PM",
                    status = PivotOrderStatus.PENDING.name,
                    inspectorName = firstName,
                    checklistItems = listOf(
                        PivotChecklistItem("chk_1", "Exterior Front & Approach", false),
                        PivotChecklistItem("chk_2", "Roof & Foundation", false),
                        PivotChecklistItem("chk_3", "Interior Kitchen & Baths", false),
                        PivotChecklistItem("chk_4", "Neighborhood / Street Scene", true, "Quiet residential street, well-maintained homes."),
                        PivotChecklistItem("chk_5", "Repairs Needed / Deferred Maintenance", false)
                    ),
                    photos = listOf(
                        PivotPhotoItem("ph_1", "Street Scene", "sample_street.jpg", "Clear front view captured.")
                    ),
                    payoutStatus = "Pending Inspection"
                ),
                PivotOrder(
                    id = "ord_2",
                    address = "1420 15th St NW #402, Washington, DC",
                    clientLender = "Class Valuation",
                    inspectionType = "Interior & Exterior Comprehensive",
                    fee = 110.0,
                    dueDate = "Tomorrow, 12:00 PM",
                    status = PivotOrderStatus.PENDING.name,
                    inspectorName = firstName,
                    checklistItems = listOf(
                        PivotChecklistItem("chk_1", "Exterior Front & Approach", false),
                        PivotChecklistItem("chk_2", "Roof & Foundation", false),
                        PivotChecklistItem("chk_3", "Interior Kitchen & Baths", false),
                        PivotChecklistItem("chk_4", "Neighborhood / Street Scene", false),
                        PivotChecklistItem("chk_5", "Repairs Needed / Deferred Maintenance", false)
                    ),
                    photos = emptyList(),
                    payoutStatus = "Pending"
                )
            )
        )
    }

    var vendorCredentials by remember {
        mutableStateOf(
            mutableListOf(
                VendorCredential("vc_1", "Clear Capital", "https://portal.clearcapital.com", "nina_realtor@bpo.com", "••••••••", true),
                VendorCredential("vc_2", "ServiceLink", "https://vms.servicelink.com", "nina_realtor@bpo.com", "••••••••", true),
                VendorCredential("vc_3", "SingleSource", "https://singlesource.com", "nina_realtor@bpo.com", "••••••••", false)
            )
        )
    }

    var autoEnrollVendors by remember { mutableStateOf(true) }
    var autoAcceptOrders by remember { mutableStateOf(true) }
    var minFeeFilter by remember { mutableStateOf("65") }
    var maxRadiusFilter by remember { mutableStateOf("25") }
    var submissionPreference by remember { mutableStateOf("review") } // "review" or "auto"

    var activeInspectionOrder by remember { mutableStateOf<PivotOrder?>(null) }
    var showRouteMapModal by remember { mutableStateOf(false) }
    var showAddVendorModal by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Hello $firstName", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = PivotNavy)) },
                actions = {
                    TextButton(onClick = onLogout) {
                        Icon(Icons.Default.Logout, contentDescription = null, tint = PivotNavy, modifier = Modifier.size(18.dp))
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
                        icon = { Icon(tab.icon, contentDescription = null, tint = if (selectedTab == tab) PivotNavy else Color.Gray) },
                        label = { Text(tab.label, color = if (selectedTab == tab) PivotNavy else Color.Gray, style = MaterialTheme.typography.labelSmall) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = PivotLightBg2)
                    )
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize().background(PivotLightBg1)) {
            when (selectedTab) {
                InspectorTab.ORDERS -> InspectorOrdersView(
                    orders = ordersList,
                    onOpenInspection = { order -> activeInspectionOrder = order },
                    onOpenRouteMap = { showRouteMapModal = true }
                )
                InspectorTab.PHOTO_APP -> InspectorPhotoAppView(
                    orders = ordersList,
                    onOpenInspection = { order -> activeInspectionOrder = order }
                )
                InspectorTab.VALUATION_SETTINGS -> if (userRole != "runner") {
                    InspectorValuationSettingsView(
                        submissionPreference = submissionPreference,
                        onPreferenceChange = { submissionPreference = it }
                    )
                }
                InspectorTab.CREDENTIAL_VAULT -> if (userRole != "runner") {
                    InspectorCredentialVaultView(
                        credentials = vendorCredentials,
                        autoEnroll = autoEnrollVendors,
                        onAutoEnrollChange = { autoEnrollVendors = it },
                        autoAccept = autoAcceptOrders,
                        onAutoAcceptChange = { autoAcceptOrders = it },
                        minFee = minFeeFilter,
                        onMinFeeChange = { minFeeFilter = it },
                        maxRadius = maxRadiusFilter,
                        onMaxRadiusChange = { maxRadiusFilter = it },
                        onAddVendor = { showAddVendorModal = true }
                    )
                }
                InspectorTab.PAYMENTS -> if (userRole != "runner") {
                    InspectorPaymentsView(orders = ordersList)
                }
            }
        }
    }

    if (activeInspectionOrder != null) {
        InspectionWorkspaceModal(
            order = activeInspectionOrder!!,
            submissionPreference = submissionPreference,
            onUpdateOrder = { updated ->
                ordersList = ordersList.map { if (it.id == updated.id) updated else it }
                activeInspectionOrder = updated
            },
            onDismiss = { activeInspectionOrder = null }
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
                            Text("1. 8421 Piney Branch Rd, Silver Spring, MD (Due 5 PM)", fontWeight = FontWeight.Bold, color = PivotNavy)
                            Text("2. 1420 15th St NW #402, Washington, DC (Due Tomorrow 12 PM)", fontWeight = FontWeight.Bold, color = PivotNavy)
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
                    OutlinedTextField(value = vPass, onValueChange = { vPass = it }, label = { Text("Password") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (vName.isNotBlank() && vUser.isNotBlank()) {
                            vendorCredentials.add(VendorCredential("vc_${System.currentTimeMillis() % 10000}", vName, vUrl, vUser, "••••••••", true))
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
                        Surface(
                            color = when(order.status) {
                                PivotOrderStatus.COMPLETED.name -> Color(0xFFD1FAE5)
                                PivotOrderStatus.IN_PROGRESS.name -> Color(0xFFFEF3C7)
                                PivotOrderStatus.AUTO_SUBMITTED.name -> Color(0xFFE0E7FF)
                                else -> Color(0xFFE2E8F0)
                            },
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = order.status,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = when(order.status) {
                                    PivotOrderStatus.COMPLETED.name -> Color(0xFF065F46)
                                    PivotOrderStatus.IN_PROGRESS.name -> Color(0xFF92400E)
                                    PivotOrderStatus.AUTO_SUBMITTED.name -> Color(0xFF3730A3)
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
    submissionPreference: String,
    onPreferenceChange: (String) -> Unit
) {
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
                    Text("Preferred Submission Workflow", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PivotNavy)

                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onPreferenceChange("review") },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        RadioButton(selected = submissionPreference == "review", onClick = { onPreferenceChange("review") })
                        Column {
                            Text("Review Before Submitting", fontWeight = FontWeight.Bold, color = PivotNavy)
                            Text("Opens drafted valuation with comps, condition notes & attached photos for you to review and approve.", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onPreferenceChange("auto") },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        RadioButton(selected = submissionPreference == "auto", onClick = { onPreferenceChange("auto") })
                        Column {
                            Text("Direct Auto-Submit", fontWeight = FontWeight.Bold, color = PivotNavy)
                            Text("Automatically completes and submits valuation to the vendor when photos are marked complete.", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InspectorCredentialVaultView(
    credentials: List<VendorCredential>,
    autoEnroll: Boolean,
    onAutoEnrollChange: (Boolean) -> Unit,
    autoAccept: Boolean,
    onAutoAcceptChange: (Boolean) -> Unit,
    minFee: String,
    onMinFeeChange: (String) -> Unit,
    maxRadius: String,
    onMaxRadiusChange: (String) -> Unit,
    onAddVendor: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Credential Vault & Automation Rules", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PivotNavy)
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
                        Text("Credential Vault", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PivotNavy)
                        Button(onClick = onAddVendor, colors = ButtonDefaults.buttonColors(containerColor = PivotNavy), shape = RoundedCornerShape(16.dp)) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Vendor")
                        }
                    }

                    credentials.forEach { vc ->
                        Surface(color = PivotLightBg2, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(vc.vendorName, fontWeight = FontWeight.Bold, color = PivotNavy)
                                    Text("User: ${vc.username} • Pass: ${vc.maskedPass}", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                                }
                                Surface(color = Color(0xFFD1FAE5), shape = RoundedCornerShape(6.dp)) {
                                    Text("Connected", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFF065F46), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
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
    onUpdateOrder: (PivotOrder) -> Unit,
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
                    val newStatus = if (submissionPreference == "auto") PivotOrderStatus.AUTO_SUBMITTED.name else PivotOrderStatus.COMPLETED.name
                    val finalStatusLabel = if (submissionPreference == "auto") "Auto-Submitted to Vendor" else "Ready for Review"
                    val completedOrder = mutableOrder.copy(status = newStatus, payoutStatus = finalStatusLabel)
                    onUpdateOrder(completedOrder)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669))
            ) {
                Text(if (submissionPreference == "auto") "Complete & Auto-Submit" else "Complete Photos")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = Color.Gray) }
        }
    )
}
