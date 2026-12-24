package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.OperationsLogEntry
import com.example.data.model.PivotInvite
import com.example.data.model.PivotRunnerProfile
import com.example.ui.PivotSessionViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PivotAdminScreen(
    sessionViewModel: PivotSessionViewModel,
    onLogout: () -> Unit
) {
    val state by sessionViewModel.state.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableStateOf(AdminTab.OPERATIONS) }

    var showInviteRunnerDialog by remember { mutableStateOf(false) }
    var showAddCompRealtorDialog by remember { mutableStateOf(false) }
    var showNewOrderDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Admin Hub", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = PivotNavy)) },
                actions = {
                    IconButton(
                        onClick = { sessionViewModel.refreshAdminWorkspace() },
                        enabled = !state.isSyncing,
                        modifier = Modifier.testTag("admin_refresh_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Sync server", tint = PivotNavy)
                    }
                    TextButton(onClick = onLogout, modifier = Modifier.testTag("admin_logout_button")) {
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
                AdminTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label, tint = if (selectedTab == tab) PivotNavy else Color.Gray) },
                        label = { Text(tab.label, color = if (selectedTab == tab) PivotNavy else Color.Gray, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = PivotLightBg2),
                        modifier = Modifier.testTag("admin_tab_${tab.name.lowercase()}")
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

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (selectedTab) {
                    AdminTab.OPERATIONS -> AdminOperationsView(
                        serverOnline = state.serverOnline,
                        serverStatusText = state.serverStatusText,
                        logs = state.activityLogs,
                        onInviteRunner = { showInviteRunnerDialog = true },
                        onAddCompRealtor = { showAddCompRealtorDialog = true },
                        onNewOrder = { showNewOrderDialog = true }
                    )
                    AdminTab.AI_AGENT -> AdminAiAgentView(
                        state = state,
                        onRunFullPipeline = { orderId, mlsOverride -> sessionViewModel.runFullAgentPipeline(orderId, mlsOverride) },
                        onPullMls = { orderId, mlsOverride -> sessionViewModel.pullMlsDataForOrder(orderId, mlsOverride) },
                        onDraftReport = { orderId -> sessionViewModel.draftReportForOrder(orderId) },
                        onRunQc = { orderId -> sessionViewModel.runPreSubmitQc(orderId) },
                        onSubmitReport = { orderId -> sessionViewModel.submitOrderReport(orderId) },
                        onPostSubmitQcAndResubmit = { orderId -> sessionViewModel.runPostSubmitQcAndResubmit(orderId) },
                        onToggleAutoAccept = { orderId -> sessionViewModel.toggleOrderAutoAccept(orderId) },
                        onDismissMessages = { sessionViewModel.clearAgentMessages() }
                    )
                    AdminTab.RUNNERS -> AdminRunnersManagementView(
                        runners = state.runners,
                        onInviteRunner = { showInviteRunnerDialog = true }
                    )
                    AdminTab.REALTORS -> AdminCompRealtorsView(
                        invites = state.invites,
                        onAddRealtor = { showAddCompRealtorDialog = true }
                    )
                }
            }
        }
    }

    if (state.lastOneTimeInviteToken != null) {
        AlertDialog(
            containerColor = Color.White,
            titleContentColor = PivotNavy,
            textContentColor = PivotNavy,
            onDismissRequest = { sessionViewModel.clearInviteTokenDialog() },
            title = { Text("One-Time Invite Token", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Save this invite token for ${state.lastOneTimeInviteEmail.orEmpty()} now—the server will not display it again.", style = MaterialTheme.typography.bodySmall)
                    Surface(color = PivotLightBg2, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = state.lastOneTimeInviteToken.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = PivotNavy,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { sessionViewModel.clearInviteTokenDialog() },
                    colors = ButtonDefaults.buttonColors(containerColor = PivotNavy)
                ) { Text("Done") }
            }
        )
    }

    if (showInviteRunnerDialog) {
        var rName by remember { mutableStateOf("") }
        var rEmail by remember { mutableStateOf("") }
        var rPhone by remember { mutableStateOf("") }
        var rRate by remember { mutableStateOf("45") }
        var rZips by remember { mutableStateOf("") }
        AlertDialog(
            containerColor = Color.White,
            titleContentColor = PivotNavy,
            textContentColor = PivotNavy,
            onDismissRequest = { showInviteRunnerDialog = false },
            title = { Text("Add & Invite Photo Runner", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = rName, onValueChange = { rName = it }, label = { Text("Runner Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = rEmail, onValueChange = { rEmail = it }, label = { Text("Email Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = rPhone, onValueChange = { rPhone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = rRate, onValueChange = { rRate = it }, label = { Text("Rate ($)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(
                        value = rZips,
                        onValueChange = { rZips = it },
                        label = { Text("Covered ZIPs (comma-separated)") },
                        placeholder = { Text("20901, 20910") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (rName.isNotBlank()) {
                            sessionViewModel.createRunnerOnServer(
                                name = rName,
                                email = rEmail,
                                phone = rPhone,
                                ratePerOrder = rRate.toDoubleOrNull() ?: 0.0,
                                coveredZips = rZips.split(",").map { it.trim() }.filter { it.isNotBlank() }
                            )
                            showInviteRunnerDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PivotNavy),
                    modifier = Modifier.testTag("confirm_invite_runner_button")
                ) {
                    Text("Save Runner")
                }
            },
            dismissButton = {
                TextButton(onClick = { showInviteRunnerDialog = false }) { Text("Cancel", color = Color.Gray) }
            }
        )
    }

    if (showNewOrderDialog) {
        var address by remember { mutableStateOf("") }
        var zipCode by remember { mutableStateOf("") }
        var portalName by remember { mutableStateOf("groundworks") }
        var orderType by remember { mutableStateOf("BPO") }
        var feeInput by remember { mutableStateOf("85") }
        var dueDateInput by remember { mutableStateOf("") }
        var accessNotes by remember { mutableStateOf("") }
        var validationError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            containerColor = Color.White,
            titleContentColor = PivotNavy,
            textContentColor = PivotNavy,
            onDismissRequest = { showNewOrderDialog = false },
            title = { Text("New Valuation Order", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Property Address *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("new_order_address_input"))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = zipCode, onValueChange = { zipCode = it.filter(Char::isDigit).take(5) }, label = { Text("ZIP (5 digits) *") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = feeInput, onValueChange = { feeInput = it }, label = { Text("Fee ($)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = portalName == "groundworks",
                            onClick = { portalName = "groundworks" },
                            label = { Text("GroundWorks", maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = portalName == "class_valuation",
                            onClick = { portalName = "class_valuation" },
                            label = { Text("Class Val", maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = orderType == "BPO",
                            onClick = { orderType = "BPO" },
                            label = { Text("BPO", maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = orderType == "APPRAISAL",
                            onClick = { orderType = "APPRAISAL" },
                            label = { Text("APPRAISAL", maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(value = dueDateInput, onValueChange = { dueDateInput = it }, label = { Text("Due Date (YYYY-MM-DD, optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = accessNotes, onValueChange = { accessNotes = it }, label = { Text("Access Notes (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (validationError != null) {
                        Text(validationError.orEmpty(), color = Color(0xFF991B1B), style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            address.isBlank() -> validationError = "Enter a property address."
                            zipCode.length != 5 -> validationError = "ZIP code must be exactly 5 digits."
                            else -> {
                                sessionViewModel.createOrderOnServer(
                                    address = address,
                                    portalName = portalName,
                                    zipCode = zipCode,
                                    orderType = orderType,
                                    fee = feeInput.toDoubleOrNull(),
                                    dueDateIso = dueDateInput.ifBlank { null },
                                    accessNotes = accessNotes.ifBlank { null }
                                )
                                showNewOrderDialog = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PivotNavy),
                    modifier = Modifier.testTag("confirm_new_order_button")
                ) {
                    Text("Create Order")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewOrderDialog = false }) { Text("Cancel", color = Color.Gray) }
            }
        )
    }

    if (showAddCompRealtorDialog) {
        var cEmail by remember { mutableStateOf("") }
        AlertDialog(
            containerColor = Color.White,
            titleContentColor = PivotNavy,
            textContentColor = PivotNavy,
            onDismissRequest = { showAddCompRealtorDialog = false },
            title = { Text("Invite Realtor", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = cEmail, onValueChange = { cEmail = it }, label = { Text("Realtor Email Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Creates a server invite and shows the one-time invite token.", style = MaterialTheme.typography.bodySmall, color = PivotSlateGray)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (cEmail.isNotBlank()) {
                            sessionViewModel.inviteRealtorOnServer(cEmail)
                            showAddCompRealtorDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PivotNavy),
                    modifier = Modifier.testTag("confirm_add_realtor_button")
                ) {
                    Text("Create Invite")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddCompRealtorDialog = false }) { Text("Cancel", color = Color.Gray) }
            }
        )
    }
}

enum class AdminTab(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    OPERATIONS("Operations", Icons.Default.Dashboard),
    AI_AGENT("Art", Icons.Default.AutoAwesome),
    RUNNERS("Photo Runners", Icons.Default.DirectionsRun),
    REALTORS("Realtors", Icons.Default.People)
}

@Composable
fun AdminOperationsView(
    serverOnline: Boolean?,
    serverStatusText: String,
    logs: List<OperationsLogEntry>,
    onInviteRunner: () -> Unit,
    onAddCompRealtor: () -> Unit,
    onNewOrder: () -> Unit
) {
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
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Operations", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onInviteRunner,
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = PivotNavy),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("admin_invite_runner_button")
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("+ Invite Runner", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        Button(
                            onClick = onAddCompRealtor,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669), contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("admin_add_realtor_button")
                        ) {
                            Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("+ Add Realtor", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }

        item {
            Surface(
                color = when (serverOnline) {
                    true -> Color(0xFFD1FAE5)
                    false -> Color(0xFFFEE2E2)
                    null -> PivotLightBg2
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = serverStatusText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = when (serverOnline) {
                        true -> Color(0xFF065F46)
                        false -> Color(0xFF991B1B)
                        null -> PivotNavy
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent Activity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PivotNavy)
                OutlinedButton(
                    onClick = onNewOrder,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("admin_new_order_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Order", maxLines = 1)
                }
            }
        }

        if (logs.isEmpty()) {
            item {
                Text("No activity logged in this session yet.", style = MaterialTheme.typography.bodySmall, color = PivotSlateGray)
            }
        }

        items(logs, key = { it.id }) { log ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(log.actionType, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PivotNavy)
                        Text(log.timestamp, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                    Text(log.description, style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                }
            }
        }
    }
}

@Composable
fun AdminRunnersManagementView(
    runners: List<PivotRunnerProfile>,
    onInviteRunner: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Photo Runners", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PivotNavy)
                Button(onClick = onInviteRunner, colors = ButtonDefaults.buttonColors(containerColor = PivotNavy), shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Runner", maxLines = 1)
                }
            }
        }

        if (runners.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("No runners found on server yet.", style = MaterialTheme.typography.bodySmall, color = PivotSlateGray, modifier = Modifier.padding(18.dp))
                }
            }
        }

        items(runners, key = { it.id.ifBlank { it.name + it.email } }) { runner ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(runner.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PivotNavy)
                        if (runner.ratePerOrder > 0) {
                            Text("$${"%.0f".format(runner.ratePerOrder)}/order", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFF059669))
                        }
                    }
                    if (runner.email.isNotBlank()) Text("Email: ${runner.email}", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                    if (runner.phone.isNotBlank()) Text("Phone: ${runner.phone}", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                    if (runner.coveredZips.isNotEmpty()) {
                        Text("ZIPs: ${runner.coveredZips.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = PivotSlateGray)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = if (runner.isActive) Color(0xFFD1FAE5) else Color(0xFFE2E8F0),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (runner.isActive) "Active Runner" else "Inactive",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (runner.isActive) Color(0xFF065F46) else Color(0xFF334155),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (runner.routeToken.isNotBlank()) {
                            Text("Board Link Ready", style = MaterialTheme.typography.labelSmall, color = PivotNavy)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminCompRealtorsView(
    invites: List<PivotInvite>,
    onAddRealtor: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Realtor & Runner Invites", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PivotNavy)
                Button(onClick = onAddRealtor, colors = ButtonDefaults.buttonColors(containerColor = PivotNavy), shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Invite", maxLines = 1)
                }
            }
        }

        if (invites.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("No invites synced from server yet.", style = MaterialTheme.typography.bodySmall, color = PivotSlateGray, modifier = Modifier.padding(18.dp))
                }
            }
        }

        items(invites, key = { it.id }) { invite ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(invite.email, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PivotNavy)
                    Text("Role: ${invite.role.replace('_', ' ')}", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                    Surface(
                        color = when (invite.status.lowercase()) {
                            "accepted" -> Color(0xFFD1FAE5)
                            "expired" -> Color(0xFFFEE2E2)
                            else -> Color(0xFFFEF3C7)
                        },
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = invite.status.replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = PivotNavy,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
