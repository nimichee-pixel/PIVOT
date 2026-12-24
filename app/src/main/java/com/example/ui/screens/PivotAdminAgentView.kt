package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.PivotOrder
import com.example.data.model.PivotOrderStatus
import com.example.ui.PivotSessionState

@Composable
fun AdminAiAgentView(
    state: PivotSessionState,
    initialAssistantMode: String = "Draft Email",
    initialAssistantPrompt: String = "",
    onConsumeInitialPrompt: () -> Unit = {},
    onAskArt: (taskType: String, promptText: String) -> Unit,
    onClearArt: () -> Unit,
    onRunFullPipeline: (orderId: String, mlsOverride: String) -> Unit,
    onPullMls: (orderId: String, mlsOverride: String) -> Unit,
    onDraftReport: (orderId: String) -> Unit,
    onRunQc: (orderId: String) -> Unit,
    onSubmitReport: (orderId: String) -> Unit,
    onPostSubmitQcAndResubmit: (orderId: String) -> Unit,
    onToggleAutoAccept: (orderId: String) -> Unit,
    onDismissMessages: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var selectedMode by remember { mutableStateOf(initialAssistantMode) }
    var promptInput by remember { mutableStateOf(initialAssistantPrompt) }
    var copiedNotice by remember { mutableStateOf(false) }

    LaunchedEffect(initialAssistantPrompt, initialAssistantMode) {
        if (initialAssistantPrompt.isNotBlank()) {
            selectedMode = initialAssistantMode
            promptInput = initialAssistantPrompt
            onConsumeInitialPrompt()
        }
    }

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
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color(0xFF34D399))
                        Text("Art", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = if (state.mlsCredential.isConfigured) Color(0xFF059669) else Color(0xFFD97706),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (state.mlsCredential.isConfigured) "MLS Vault: Loaded" else "MLS Vault: Not Set",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        Surface(
                            color = Color(0xFF1E3A8A),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (state.submissionPreference == "auto") "Mode: Auto BPO" else "Mode: Review First",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            val modes = listOf("Draft Email", "Edit Text", "Pricing Copy", "Ops Help")
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth().testTag("art_assistant_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Ask Art", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PivotNavy)
                        Text("Emails • Editing • Pricing • Ops", style = MaterialTheme.typography.labelSmall, color = PivotSlateGray)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        modes.forEach { mode ->
                            FilterChip(
                                selected = selectedMode == mode,
                                onClick = { selectedMode = mode },
                                label = { Text(mode, maxLines = 1) },
                                modifier = Modifier.testTag("art_mode_${mode.lowercase().replace(' ', '_')}")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = promptInput,
                        onValueChange = { promptInput = it },
                        label = { Text("Tell Art what you need...") },
                        placeholder = {
                            Text(
                                when (selectedMode) {
                                    "Draft Email" -> "Write a welcome email for a new brokerage signing up on the Starter plan"
                                    "Edit Text" -> "Polish this announcement for clarity and tone..."
                                    "Pricing Copy" -> "Suggest short, compelling benefits for the Pro plan"
                                    else -> "Help plan runner dispatch for a busy Friday"
                                }
                            )
                        },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth().testTag("art_prompt_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                copiedNotice = false
                                onAskArt(selectedMode, promptInput)
                            },
                            enabled = !state.assistantBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                            modifier = Modifier.weight(1f).testTag("art_ask_button")
                        ) {
                            if (state.assistantBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                                Spacer(Modifier.width(6.dp))
                                Text("Writing...", maxLines = 1)
                            } else {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Ask Art", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                        if (promptInput.isNotBlank() || state.assistantReply.isNotBlank() || state.assistantError != null) {
                            OutlinedButton(
                                onClick = {
                                    promptInput = ""
                                    copiedNotice = false
                                    onClearArt()
                                },
                                enabled = !state.assistantBusy,
                                modifier = Modifier.testTag("art_clear_button")
                            ) {
                                Text("Clear", maxLines = 1)
                            }
                        }
                    }

                    if (state.assistantError != null) {
                        Surface(color = Color(0xFFFEE2E2), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = state.assistantError,
                                color = Color(0xFF991B1B),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (state.assistantReply.isNotBlank()) {
                        Surface(color = PivotLightBg1, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Art's Draft", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = PivotNavy)
                                    TextButton(
                                        onClick = {
                                            clipboardManager.setText(AnnotatedString(state.assistantReply))
                                            copiedNotice = true
                                        },
                                        modifier = Modifier.testTag("art_copy_button")
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy Art draft", tint = PivotNavy, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (copiedNotice) "Copied" else "Copy", color = PivotNavy, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Text(
                                    text = state.assistantReply,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.DarkGray
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.agentErrorMessage != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFEE2E2)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("agent_error_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = state.agentErrorMessage,
                            color = Color(0xFF991B1B),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissMessages) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss error", tint = Color(0xFF991B1B))
                        }
                    }
                }
            }
        }

        if (state.agentStatusMessage != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFD1FAE5)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("agent_status_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = state.agentStatusMessage,
                            color = Color(0xFF065F46),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissMessages) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss message", tint = Color(0xFF065F46))
                        }
                    }
                }
            }
        }

        items(state.orders, key = { it.id }) { order ->
            AdminAgentOrderCard(
                order = order,
                isBusy = state.agentBusyOrderId == order.id,
                busyAction = if (state.agentBusyOrderId == order.id) state.agentBusyAction else null,
                streamingText = if (state.agentBusyOrderId == order.id) state.agentStreamingText else "",
                anyBusy = state.agentBusyOrderId != null,
                onRunFullPipeline = { mlsOverride -> onRunFullPipeline(order.id, mlsOverride) },
                onPullMls = { mlsOverride -> onPullMls(order.id, mlsOverride) },
                onDraftReport = { onDraftReport(order.id) },
                onRunQc = { onRunQc(order.id) },
                onSubmitReport = { onSubmitReport(order.id) },
                onPostSubmitQcAndResubmit = { onPostSubmitQcAndResubmit(order.id) },
                onToggleAutoAccept = { onToggleAutoAccept(order.id) }
            )
        }
    }
}

@Composable
private fun AdminAgentOrderCard(
    order: PivotOrder,
    isBusy: Boolean,
    busyAction: String?,
    streamingText: String,
    anyBusy: Boolean,
    onRunFullPipeline: (String) -> Unit,
    onPullMls: (String) -> Unit,
    onDraftReport: () -> Unit,
    onRunQc: () -> Unit,
    onSubmitReport: () -> Unit,
    onPostSubmitQcAndResubmit: () -> Unit,
    onToggleAutoAccept: () -> Unit
) {
    var mlsInput by remember(order.id, order.mlsNumber) { mutableStateOf(order.mlsNumber) }
    var showDetails by remember(order.id) { mutableStateOf(false) }
    val statusEnum = PivotOrderStatus.fromRaw(order.status)

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().testTag("agent_order_card_${order.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Surface(color = PivotLightBg2, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = "${order.reportType} • ${order.clientLender}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = PivotNavy,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    color = when (statusEnum) {
                        PivotOrderStatus.QC_AUTO_FIXED, PivotOrderStatus.COMPLETED -> Color(0xFFD1FAE5)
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
                        color = PivotNavy,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(order.address, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PivotNavy)
            val estValText = if (order.estimatedValue > 0) " • Est: $${"%,.0f".format(order.estimatedValue)}" else ""
            Text(
                text = "${order.propertyCategory}$estValText • Photos: ${order.photos.size} • Checklist: ${order.checklistItems.count { it.isCompleted }}/${order.checklistItems.size} • Submissions: ${order.submissionCount}",
                style = MaterialTheme.typography.bodySmall,
                color = PivotSlateGray
            )
            FilterChip(
                selected = order.autoAcceptEnabled,
                onClick = onToggleAutoAccept,
                label = { Text(if (order.autoAcceptEnabled) "Auto-Accept: On" else "Auto-Accept: Off", maxLines = 1) },
                leadingIcon = {
                    Icon(
                        imageVector = if (order.autoAcceptEnabled) Icons.Default.CheckCircle else Icons.Default.PauseCircleOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.testTag("agent_auto_accept_${order.id}")
            )

            OutlinedTextField(
                value = mlsInput,
                onValueChange = { mlsInput = it },
                label = { Text("MLS # (for RESO pull)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("agent_mls_input_${order.id}")
            )

            if (isBusy) {
                Surface(color = PivotLightBg2, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = PivotNavy)
                            Text(busyAction ?: "Working...", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = PivotNavy)
                        }
                        if (streamingText.isNotBlank()) {
                            Text(
                                text = streamingText.takeLast(300),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.DarkGray
                            )
                        }
                    }
                }
            }

            Button(
                onClick = { onRunFullPipeline(mlsInput) },
                enabled = !anyBusy,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                modifier = Modifier.fillMaxWidth().testTag("agent_run_pipeline_${order.id}")
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Run Full Pipeline", fontWeight = FontWeight.Bold, maxLines = 1)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onPullMls(mlsInput) },
                    enabled = !anyBusy,
                    modifier = Modifier.weight(1f).testTag("agent_pull_mls_${order.id}")
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Pull MLS", maxLines = 1)
                }
                Button(
                    onClick = onDraftReport,
                    enabled = !anyBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = PivotNavy),
                    modifier = Modifier.weight(1f).testTag("agent_draft_${order.id}")
                ) {
                    Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Draft ${order.reportType}", maxLines = 1)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onRunQc,
                    enabled = !anyBusy,
                    modifier = Modifier.weight(1f).testTag("agent_qc_${order.id}")
                ) {
                    Icon(Icons.Default.FactCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Run QC", maxLines = 1)
                }
                Button(
                    onClick = onSubmitReport,
                    enabled = !anyBusy && order.generatedReportText.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                    modifier = Modifier.weight(1f).testTag("agent_submit_${order.id}")
                ) {
                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Submit", maxLines = 1)
                }
            }

            Button(
                onClick = onPostSubmitQcAndResubmit,
                enabled = !anyBusy && (order.submissionCount > 0 || order.generatedReportText.isNotBlank()),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A8A)),
                modifier = Modifier.fillMaxWidth().testTag("agent_post_qc_${order.id}")
            ) {
                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Post-Submit QC, Fix & Resubmit", maxLines = 1)
            }

            if (order.mlsDataSummary.isNotBlank() || order.generatedReportText.isNotBlank() || order.qcFindingsText.isNotBlank()) {
                TextButton(
                    onClick = { showDetails = !showDetails },
                    modifier = Modifier.align(Alignment.End).testTag("agent_toggle_output_${order.id}")
                ) {
                    Text(if (showDetails) "Hide Outputs" else "View MLS / Report / QC", color = PivotNavy, fontWeight = FontWeight.Bold)
                }
            }

            if (showDetails) {
                if (order.mlsDataSummary.isNotBlank()) {
                    Surface(color = PivotLightBg2, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("MLS / Property Data", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = PivotNavy)
                            Text(order.mlsDataSummary, style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                        }
                    }
                }
                if (order.generatedReportText.isNotBlank()) {
                    Surface(color = PivotLightBg1, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${order.reportType} Report", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = PivotNavy)
                            Text(order.generatedReportText, style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                        }
                    }
                }
                if (order.qcFindingsText.isNotBlank()) {
                    Surface(color = Color(0xFFFEF3C7), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("QC Audit & Resubmission Log", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color(0xFF92400E))
                            Text(order.qcFindingsText, style = MaterialTheme.typography.bodySmall, color = Color(0xFF78350F))
                        }
                    }
                }
            }
        }
    }
}
