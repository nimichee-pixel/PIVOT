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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.OperationsLogEntry
import com.example.data.model.PayPerOrderPlan
import com.example.data.model.PivotInvite
import com.example.data.model.PivotPlanTier
import com.example.data.model.PivotRunnerProfile
import com.example.data.model.VendorCredential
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
    var showVendorRulesDialog by remember { mutableStateOf(false) }
    var showPricingEditorDialog by remember { mutableStateOf(false) }
    var artInitialMode by remember { mutableStateOf("Draft Email") }
    var artInitialPrompt by remember { mutableStateOf("") }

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
                        vendorCount = state.vendorCredentials.size,
                        logs = state.activityLogs,
                        onInviteRunner = { showInviteRunnerDialog = true },
                        onAddCompRealtor = { showAddCompRealtorDialog = true },
                        onNewOrder = { showNewOrderDialog = true },
                        onOpenVendorRules = { showVendorRulesDialog = true },
                        onOpenPricingEditor = { showPricingEditorDialog = true }
                    )
                    AdminTab.AI_AGENT -> AdminAiAgentView(
                        state = state,
                        initialAssistantMode = artInitialMode,
                        initialAssistantPrompt = artInitialPrompt,
                        onConsumeInitialPrompt = { artInitialPrompt = "" },
                        onAskArt = { taskType, prompt -> sessionViewModel.askArtAssistant(taskType, prompt) },
                        onClearArt = { sessionViewModel.clearArtAssistant() },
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

    if (showVendorRulesDialog) {
        AdminVendorRulesDialog(
            vendors = state.vendorCredentials,
            onSaveVendor = { portalName, username, password, minFee, zips ->
                sessionViewModel.saveAdminVendorRule(portalName, username, password, minFee, zips)
            },
            onDismiss = { showVendorRulesDialog = false }
        )
    }

    if (showPricingEditorDialog) {
        AdminPricingEditorDialog(
            tiers = state.planTiers,
            payPerOrderPlan = state.payPerOrderPlan,
            isSaving = state.isSavingPlans,
            saveMessage = state.planSaveMessage,
            errorMessage = state.planErrorMessage,
            isEvaluatingBilling = state.isEvaluatingBilling,
            billingStatusMessage = state.billingStatusMessage,
            onSaveTier = { updated -> sessionViewModel.updatePlanTier(updated) },
            onSavePayPerOrder = { updated -> sessionViewModel.updatePayPerOrderPlan(updated) },
            onEvaluateBilling = { apply -> sessionViewModel.evaluateBillingOnServer(apply) },
            onDraftWithArt = { promptText ->
                showPricingEditorDialog = false
                sessionViewModel.clearPlanMessages()
                artInitialMode = "Pricing Copy"
                artInitialPrompt = promptText
                selectedTab = AdminTab.AI_AGENT
            },
            onDismiss = {
                sessionViewModel.clearPlanMessages()
                sessionViewModel.clearBillingMessage()
                showPricingEditorDialog = false
            }
        )
    }
}

@Composable
private fun AdminPricingEditorDialog(
    tiers: List<PivotPlanTier>,
    payPerOrderPlan: PayPerOrderPlan,
    isSaving: Boolean,
    saveMessage: String?,
    errorMessage: String?,
    isEvaluatingBilling: Boolean,
    billingStatusMessage: String?,
    onSaveTier: (PivotPlanTier) -> Unit,
    onSavePayPerOrder: (PayPerOrderPlan) -> Unit,
    onEvaluateBilling: (apply: Boolean) -> Unit,
    onDraftWithArt: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var editingId by remember { mutableStateOf(tiers.firstOrNull()?.id ?: "pay_per_order") }
    val selectedTier = tiers.firstOrNull { it.id == editingId }

    var tierName by remember(editingId, selectedTier?.name) { mutableStateOf(selectedTier?.name.orEmpty()) }
    var tierPrice by remember(editingId, selectedTier?.monthlyPrice) { mutableStateOf(selectedTier?.monthlyPrice?.toString().orEmpty()) }
    var tierOrderMin by remember(editingId, selectedTier?.orderMin) { mutableStateOf(selectedTier?.orderMin?.toString().orEmpty()) }
    var tierMaxOrders by remember(editingId, selectedTier?.maxOrders) { mutableStateOf(selectedTier?.maxOrders?.toString().orEmpty()) }
    var tierBenefits by remember(editingId, selectedTier?.benefits) { mutableStateOf(selectedTier?.benefits?.joinToString("\n").orEmpty()) }

    var bpoRate by remember(payPerOrderPlan) { mutableStateOf(payPerOrderPlan.bpoRate.toString()) }
    var pcrRate by remember(payPerOrderPlan) { mutableStateOf(payPerOrderPlan.pcrRate.toString()) }
    var lockDays by remember(payPerOrderPlan) { mutableStateOf(payPerOrderPlan.lockDays.toString()) }
    var ppoBenefits by remember(payPerOrderPlan) { mutableStateOf(payPerOrderPlan.benefits.joinToString("\n")) }

    AlertDialog(
        containerColor = Color.White,
        titleContentColor = PivotNavy,
        textContentColor = PivotNavy,
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text("Plans & Pricing Editor", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp)
            ) {
                item {
                    Text(
                        text = "Changes save directly to the live PIVOT server and update Sign Up for all users.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PivotSlateGray
                    )
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        tiers.chunked(2).forEach { rowTiers ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                rowTiers.forEach { tier ->
                                    FilterChip(
                                        selected = editingId == tier.id,
                                        onClick = { editingId = tier.id },
                                        label = { Text("${tier.name} $${tier.monthlyPrice}", maxLines = 1) },
                                        modifier = Modifier.weight(1f).testTag("edit_plan_chip_${tier.id}")
                                    )
                                }
                            }
                        }
                        FilterChip(
                            selected = editingId == "pay_per_order",
                            onClick = { editingId = "pay_per_order" },
                            label = { Text("Pay Per Order ($${payPerOrderPlan.bpoRate} BPO / $${payPerOrderPlan.pcrRate} PCR)", maxLines = 1) },
                            modifier = Modifier.fillMaxWidth().testTag("edit_plan_chip_pay_per_order")
                        )
                    }
                }

                if (editingId != "pay_per_order" && selectedTier != null) {
                    item {
                        OutlinedTextField(value = tierName, onValueChange = { tierName = it }, label = { Text("Plan Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = tierPrice,
                                onValueChange = { tierPrice = it.filter(Char::isDigit) },
                                label = { Text("Price ($/mo)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = tierOrderMin,
                                onValueChange = { tierOrderMin = it.filter(Char::isDigit) },
                                label = { Text("Min Orders") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = tierMaxOrders,
                                onValueChange = { tierMaxOrders = it.filter(Char::isDigit) },
                                label = { Text("Max Orders") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = tierBenefits,
                            onValueChange = { tierBenefits = it },
                            label = { Text("Benefits (one per line)") },
                            minLines = 4,
                            maxLines = 8,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = bpoRate,
                                onValueChange = { bpoRate = it.filter(Char::isDigit) },
                                label = { Text("BPO ($)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = pcrRate,
                                onValueChange = { pcrRate = it.filter(Char::isDigit) },
                                label = { Text("PCR ($)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = lockDays,
                                onValueChange = { lockDays = it.filter(Char::isDigit) },
                                label = { Text("Lock Days") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = ppoBenefits,
                            onValueChange = { ppoBenefits = it },
                            label = { Text("Benefits (one per line)") },
                            minLines = 4,
                            maxLines = 8,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                item {
                    TextButton(
                        onClick = {
                            val prompt = if (editingId == "pay_per_order") {
                                "Rewrite crisp, compelling bullet benefits for PIVOT's Pay Per Order plan ($${bpoRate.ifBlank { "8" }} per interior/exterior BPO, $${pcrRate.ifBlank { "3" }} per PCR, ${lockDays.ifBlank { "30" }}-day lock-in)."
                            } else {
                                val range = if (tierOrderMin.isNotBlank() && tierMaxOrders.isNotBlank()) "$tierOrderMin–$tierMaxOrders orders/mo" else "up to $tierMaxOrders orders/mo"
                                "Rewrite crisp, compelling bullet benefits for PIVOT's $tierName monthly plan ($${tierPrice}/mo, $range, auto-adjusts up or down based on volume)."
                            }
                            onDraftWithArt(prompt)
                        },
                        modifier = Modifier.testTag("pricing_draft_with_art_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color(0xFF059669), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Draft benefits with Art", color = Color(0xFF059669), fontWeight = FontWeight.Bold)
                    }
                }

                item { HorizontalDivider(color = PivotBorderGray.copy(alpha = 0.4f)) }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Monthly Billing Check", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = PivotNavy)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { onEvaluateBilling(false) },
                                enabled = !isEvaluatingBilling,
                                modifier = Modifier.weight(1f).testTag("billing_preview_button")
                            ) {
                                Text("Preview", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onEvaluateBilling(true) },
                                enabled = !isEvaluatingBilling,
                                modifier = Modifier.weight(1f).testTag("billing_apply_button")
                            ) {
                                Text("Apply Tier", maxLines = 1)
                            }
                        }
                        if (isEvaluatingBilling) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = PivotNavy)
                        }
                        if (billingStatusMessage != null) {
                            Surface(color = PivotLightBg2, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Text(billingStatusMessage, color = PivotNavy, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                            }
                        }
                    }
                }

                if (errorMessage != null) {
                    item {
                        Surface(color = Color(0xFFFEE2E2), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(errorMessage, color = Color(0xFF991B1B), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                        }
                    }
                }

                if (saveMessage != null) {
                    item {
                        Surface(color = Color(0xFFD1FAE5), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(saveMessage, color = Color(0xFF065F46), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(10.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (editingId == "pay_per_order") {
                        val updated = PayPerOrderPlan(
                            bpoRate = bpoRate.toIntOrNull() ?: payPerOrderPlan.bpoRate,
                            pcrRate = pcrRate.toIntOrNull() ?: payPerOrderPlan.pcrRate,
                            lockDays = lockDays.toIntOrNull() ?: payPerOrderPlan.lockDays,
                            benefits = ppoBenefits.lines().map { it.trim() }.filter { it.isNotBlank() }
                        )
                        onSavePayPerOrder(updated)
                    } else if (selectedTier != null) {
                        val minVal = tierOrderMin.toIntOrNull() ?: selectedTier.orderMin
                        val maxVal = tierMaxOrders.toIntOrNull() ?: selectedTier.maxOrders
                        val rangeLabel = when {
                            minVal != null && minVal <= 1 -> "Up to $maxVal orders/mo"
                            minVal != null -> "$minVal–$maxVal orders/mo"
                            else -> "Up to $maxVal orders/mo"
                        }
                        val updated = selectedTier.copy(
                            name = tierName.trim().ifBlank { selectedTier.name },
                            monthlyPrice = tierPrice.toIntOrNull() ?: selectedTier.monthlyPrice,
                            orderRangeLabel = rangeLabel,
                            maxOrders = maxVal,
                            orderMin = minVal,
                            orderMax = maxVal,
                            benefits = tierBenefits.lines().map { it.trim() }.filter { it.isNotBlank() }
                        )
                        onSaveTier(updated)
                    }
                },
                enabled = !isSaving,
                colors = ButtonDefaults.buttonColors(containerColor = PivotNavy),
                modifier = Modifier.testTag("save_pricing_plan_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(Modifier.width(6.dp))
                    Text("Saving...")
                } else {
                    Text("Save Plan")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) { Text("Close", color = Color.Gray) }
        }
    )
}

@Composable
private fun AdminVendorRulesDialog(
    vendors: List<VendorCredential>,
    onSaveVendor: (portalName: String, username: String, password: String, minFee: Double?, zipFilters: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var portalName by remember { mutableStateOf("groundworks") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var minFeeInput by remember { mutableStateOf("65") }
    var zipFiltersInput by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        containerColor = Color.White,
        titleContentColor = PivotNavy,
        textContentColor = PivotNavy,
        onDismissRequest = onDismiss,
        title = { Text("Vendor Rules", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp)
            ) {
                if (vendors.isNotEmpty()) {
                    item {
                        Text("Active Portals (tap to edit)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = PivotNavy)
                    }
                    items(vendors, key = { it.id }) { vc ->
                        Surface(
                            color = PivotLightBg2,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(vc.vendorName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PivotNavy)
                                    Text("User: ${vc.username.ifBlank { "Not set" }}", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                                    val feeLabel = if (vc.minFee > 0) "Min $${"%.0f".format(vc.minFee)}" else "No min fee"
                                    val zipLabel = if (vc.zipFilters.isNotEmpty()) vc.zipFilters.joinToString(", ") else "All ZIPs"
                                    Text("$feeLabel • $zipLabel", style = MaterialTheme.typography.labelSmall, color = PivotSlateGray)
                                }
                                TextButton(onClick = {
                                    portalName = vc.vendorName.lowercase().replace(" valuation", "").replace(' ', '_')
                                        .let { if (it == "groundworks") "groundworks" else if (it.startsWith("class")) "class_valuation" else it }
                                    username = vc.username
                                    password = ""
                                    minFeeInput = if (vc.minFee > 0) "%.0f".format(vc.minFee) else ""
                                    zipFiltersInput = vc.zipFilters.joinToString(", ")
                                    validationError = null
                                }) {
                                    Text("Edit", color = PivotNavy, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    item { HorizontalDivider(color = PivotBorderGray.copy(alpha = 0.4f)) }
                }

                item {
                    Text("Add or Update Rule", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = PivotNavy)
                }
                item {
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
                }
                item {
                    OutlinedTextField(
                        value = portalName,
                        onValueChange = { portalName = it },
                        label = { Text("Portal Key *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("vendor_portal_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Portal Username *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("vendor_username_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password (leave blank to keep existing)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth().testTag("vendor_password_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = minFeeInput,
                        onValueChange = { minFeeInput = it },
                        label = { Text("Minimum Fee ($)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("vendor_min_fee_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = zipFiltersInput,
                        onValueChange = { zipFiltersInput = it },
                        label = { Text("ZIP Filters (comma-separated)") },
                        placeholder = { Text("20901, 20910") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("vendor_zips_input")
                    )
                }
                if (validationError != null) {
                    item {
                        Text(validationError.orEmpty(), color = Color(0xFF991B1B), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (portalName.isBlank() || username.isBlank()) {
                        validationError = "Enter both portal key and username."
                    } else {
                        val zips = zipFiltersInput.split(",").map { it.trim() }.filter { it.isNotBlank() }
                        onSaveVendor(portalName, username, password, minFeeInput.toDoubleOrNull(), zips)
                        password = ""
                        validationError = null
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PivotNavy),
                modifier = Modifier.testTag("save_admin_vendor_button")
            ) { Text("Save Rule") }
        },
        dismissButton = {
            TextButton(onClick = { password = ""; onDismiss() }) { Text("Close", color = Color.Gray) }
        }
    )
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
    vendorCount: Int,
    logs: List<OperationsLogEntry>,
    onInviteRunner: () -> Unit,
    onAddCompRealtor: () -> Unit,
    onNewOrder: () -> Unit,
    onOpenVendorRules: () -> Unit,
    onOpenPricingEditor: () -> Unit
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenVendorRules,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("admin_vendor_rules_button")
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Vendor Rules ($vendorCount)", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onNewOrder,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("admin_new_order_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Order", maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = onOpenPricingEditor,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("admin_pricing_editor_button")
                ) {
                    Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Plans & Pricing", maxLines = 1)
                }
            }
        }

        item {
            Text("Recent Activity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PivotNavy)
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
