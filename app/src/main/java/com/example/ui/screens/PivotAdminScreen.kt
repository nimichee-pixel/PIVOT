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
        Box(modifier = Modifier.padding(padding).fillMaxSize().background(PivotLightBg1)) {
            when (selectedTab) {
                AdminTab.OPERATIONS -> AdminOperationsView(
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
                    realtors = state.compRealtors,
                    onAddRealtor = { showAddCompRealtorDialog = true }
                )
            }
        }
    }

    if (showInviteRunnerDialog) {
        var rName by remember { mutableStateOf("") }
        var rEmail by remember { mutableStateOf("") }
        var rPhone by remember { mutableStateOf("") }
        var rState by remember { mutableStateOf("MD") }
        var rZips by remember { mutableStateOf("") }
        AlertDialog(
            containerColor = Color.White,
            titleContentColor = PivotNavy,
            textContentColor = PivotNavy,
            onDismissRequest = { showInviteRunnerDialog = false },
            title = { Text("Invite Photo Runner", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = rName, onValueChange = { rName = it }, label = { Text("Runner Full Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = rEmail, onValueChange = { rEmail = it }, label = { Text("Email Address") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = rPhone, onValueChange = { rPhone = it }, label = { Text("Mobile Phone (Optional)") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = rState, onValueChange = { rState = it }, label = { Text("State") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = rZips, onValueChange = { rZips = it }, label = { Text("Covered ZIPs") }, placeholder = { Text("20901, 20910") }, modifier = Modifier.weight(2f))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (rName.isNotBlank() && rEmail.isNotBlank()) {
                            sessionViewModel.inviteRunner(
                                name = rName,
                                email = rEmail,
                                phone = rPhone,
                                state = rState,
                                coveredZips = rZips.split(",").map { it.trim() }.filter { it.isNotBlank() }
                            )
                            showInviteRunnerDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PivotNavy),
                    modifier = Modifier.testTag("confirm_invite_runner_button")
                ) {
                    Text("Send Invite Link")
                }
            },
            dismissButton = {
                TextButton(onClick = { showInviteRunnerDialog = false }) { Text("Cancel", color = Color.Gray) }
            }
        )
    }

    if (showNewOrderDialog) {
        var address by remember { mutableStateOf("") }
        var clientLender by remember { mutableStateOf("GroundWorks Valuation") }
        var reportType by remember { mutableStateOf("BPO") }
        var propertyCategory by remember { mutableStateOf("Residential") }
        var feeInput by remember { mutableStateOf("85") }
        var estValInput by remember { mutableStateOf("450000") }
        var mlsInput by remember { mutableStateOf("") }

        AlertDialog(
            containerColor = Color.White,
            titleContentColor = PivotNavy,
            textContentColor = PivotNavy,
            onDismissRequest = { showNewOrderDialog = false },
            title = { Text("New Valuation Order", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Property Address") }, modifier = Modifier.fillMaxWidth().testTag("new_order_address_input"))
                    OutlinedTextField(value = clientLender, onValueChange = { clientLender = it }, label = { Text("Vendor / Client") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = feeInput, onValueChange = { feeInput = it }, label = { Text("Fee ($)") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = estValInput, onValueChange = { estValInput = it }, label = { Text("Est. Value ($)") }, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = mlsInput, onValueChange = { mlsInput = it }, label = { Text("MLS # (Optional)") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = propertyCategory == "Residential",
                            onClick = { propertyCategory = "Residential" },
                            label = { Text("Residential", maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = propertyCategory == "Commercial",
                            onClick = { propertyCategory = "Commercial" },
                            label = { Text("Commercial", maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = reportType == "BPO",
                            onClick = { reportType = "BPO" },
                            label = { Text("BPO", maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = reportType == "PCR",
                            onClick = { reportType = "PCR" },
                            label = { Text("PCR", maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (address.isNotBlank()) {
                            sessionViewModel.createOrder(
                                address = address,
                                clientLender = clientLender,
                                reportType = reportType,
                                propertyCategory = propertyCategory,
                                fee = feeInput.toDoubleOrNull() ?: 85.0,
                                estimatedValue = estValInput.toDoubleOrNull() ?: 0.0,
                                mlsNumber = mlsInput
                            )
                            showNewOrderDialog = false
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
        var cName by remember { mutableStateOf("") }
        var cEmail by remember { mutableStateOf("") }
        AlertDialog(
            containerColor = Color.White,
            titleContentColor = PivotNavy,
            textContentColor = PivotNavy,
            onDismissRequest = { showAddCompRealtorDialog = false },
            title = { Text("Add Comp Realtor", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = cName, onValueChange = { cName = it }, label = { Text("Realtor Full Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = cEmail, onValueChange = { cEmail = it }, label = { Text("Email Address") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (cName.isNotBlank() && cEmail.isNotBlank()) {
                            sessionViewModel.addCompRealtor(cName, cEmail)
                            showAddCompRealtorDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PivotNavy),
                    modifier = Modifier.testTag("confirm_add_realtor_button")
                ) {
                    Text("Create Account")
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
    val totalPayoutDue = runners.sumOf { it.payoutBalance }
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
                    Text("Invite Runner", maxLines = 1)
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = PivotNavy),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(18.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Itemized Runner Payouts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("${runners.sumOf { it.completedCount }} completed inspections", style = MaterialTheme.typography.bodySmall, color = Color.LightGray)
                    }
                    Text(
                        text = "$${"%.0f".format(totalPayoutDue)}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF34D399)
                    )
                }
            }
        }

        items(runners, key = { it.id }) { runner ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(runner.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PivotNavy)
                        Text("$${"%.0f".format(runner.payoutBalance)} due", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFF059669))
                    }
                    Text("Email: ${runner.email}", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                    if (runner.phone.isNotBlank() || runner.state.isNotBlank()) {
                        val territory = buildString {
                            if (runner.phone.isNotBlank()) append(runner.phone)
                            if (runner.phone.isNotBlank() && runner.state.isNotBlank()) append(" • ")
                            if (runner.state.isNotBlank()) append(runner.state)
                        }
                        Text(territory, style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                    }
                    if (runner.coveredZips.isNotEmpty()) {
                        Text("ZIPs: ${runner.coveredZips.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = PivotSlateGray)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = Color(0xFFD1FAE5), shape = RoundedCornerShape(6.dp)) {
                            Text("Active Runner", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFF065F46), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                        Text("${runner.completedCount} completed", style = MaterialTheme.typography.labelSmall, color = PivotSlateGray)
                    }
                }
            }
        }
    }
}

@Composable
fun AdminCompRealtorsView(
    realtors: List<Pair<String, String>>,
    onAddRealtor: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Realtor Accounts", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PivotNavy)
                Button(onClick = onAddRealtor, colors = ButtonDefaults.buttonColors(containerColor = PivotNavy), shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Realtor", maxLines = 1)
                }
            }
        }

        items(realtors) { (name, email) ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PivotNavy)
                    Text("Email: $email", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                    Surface(color = Color(0xFFD1FAE5), shape = RoundedCornerShape(6.dp)) {
                        Text("Pro Plan – Active", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFF065F46), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }
        }
    }
}
