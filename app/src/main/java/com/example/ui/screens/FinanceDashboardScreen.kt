package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AccountingExpense
import com.example.data.model.AutoReportCadence
import com.example.data.model.ExpenseCategory
import com.example.data.model.FlipProject
import com.example.domain.FinancialCalculator
import com.example.domain.FinancialSummary
import com.example.domain.FloorPlanProcessor
import com.example.domain.RoiScenario
import com.example.domain.RoiTimelinePoint
import com.example.ui.FlipViewModel
import com.example.ui.UiState
import com.example.ui.theme.LossCrimson
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.SlateTealDeep
import com.example.ui.theme.TerracottaPrimary
import com.example.ui.theme.WarningGold
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

private enum class FinanceSubTab(val label: String) {
    ROI_GRAPH("ROI & Graph"),
    ACCOUNTING("Accounting"),
    PARTNER_FEES("Partner & Fees")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FinanceDashboardScreen(
    activeProject: FlipProject?,
    summary: FinancialSummary?,
    expensesState: UiState<List<AccountingExpense>>,
    viewModel: FlipViewModel
) {
    if (activeProject == null || summary == null) {
        BoxEmptyHint("Create or join a flip project in Overview to view ROI graphs, accounting ledgers, partner fee structures, and investor reports.")
        return
    }

    var selectedTab by remember { mutableStateOf(FinanceSubTab.ROI_GRAPH) }
    val partnerMembership by viewModel.partnerMembership.collectAsStateWithLifecycle()
    val monetizationConfig by viewModel.monetizationConfig.collectAsStateWithLifecycle()
    val managedRequestsState by viewModel.managedRequestsState.collectAsStateWithLifecycle()
    val billingStatus by viewModel.playBillingStatus.collectAsStateWithLifecycle()

    var showEditDealDialog by remember { mutableStateOf(false) }
    var showReportPreview by remember { mutableStateOf(false) }
    var showAddExpenseDialog by remember { mutableStateOf(false) }
    var showManagedIntakeDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab.ordinal) {
            FinanceSubTab.entries.forEach { tab ->
                Tab(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    text = { Text(tab.label, maxLines = 1) },
                    modifier = Modifier.testTag("finance_subtab_${tab.name.lowercase()}")
                )
            }
        }

        when (selectedTab) {
            FinanceSubTab.ROI_GRAPH -> RoiAndReportingContent(
                activeProject = activeProject,
                summary = summary,
                viewModel = viewModel,
                onEditDeal = { showEditDealDialog = true },
                onPreviewReport = { showReportPreview = true }
            )

            FinanceSubTab.ACCOUNTING -> AccountingLedgerContent(
                activeProject = activeProject,
                summary = summary,
                expensesState = expensesState,
                viewModel = viewModel,
                onOpenAddExpense = { showAddExpenseDialog = true }
            )

            FinanceSubTab.PARTNER_FEES -> PartnerTiersAndManagedContent(
                activeProject = activeProject,
                financialSummary = summary,
                membership = partnerMembership,
                config = monetizationConfig,
                managedRequestsState = managedRequestsState,
                billingStatus = billingStatus,
                viewModel = viewModel,
                onOpenManagedIntake = { showManagedIntakeDialog = true }
            )
        }
    }

    if (showReportPreview) {
        val context = LocalContext.current
        val reportText = viewModel.buildInvestorReport().orEmpty()
        AlertDialog(
            onDismissRequest = { showReportPreview = false },
            title = { Text("Investor Brief Preview") },
            text = {
                Text(
                    text = reportText,
                    style = MaterialTheme.typography.labelSmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, reportText)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share Investor Brief"))
                        showReportPreview = false
                    }
                ) { Text("Share") }
            },
            dismissButton = {
                TextButton(onClick = { showReportPreview = false }) { Text("Close") }
            }
        )
    }

    if (showEditDealDialog) {
        EditDealFinancialsDialog(
            project = activeProject,
            onDismiss = { showEditDealDialog = false },
            onSave = { updates ->
                viewModel.updateActiveProject(updates, "Deal financials updated")
                showEditDealDialog = false
            }
        )
    }

    if (showAddExpenseDialog) {
        AddExpenseDialog(
            onDismiss = { showAddExpenseDialog = false },
            onSave = { title, vendor, category, amount, dateLabel, method, taxDeductible, paid, receiptB64, notes ->
                viewModel.addAccountingExpense(
                    title = title,
                    vendor = vendor,
                    category = category,
                    amount = amount,
                    dateLabel = dateLabel,
                    paymentMethod = method,
                    taxDeductible = taxDeductible,
                    paid = paid,
                    receiptBase64 = receiptB64,
                    notes = notes
                )
                showAddExpenseDialog = false
            }
        )
    }

    if (showManagedIntakeDialog) {
        ManagedPartnershipIntakeDialog(
            project = activeProject,
            summary = summary,
            config = monetizationConfig,
            onDismiss = { showManagedIntakeDialog = false },
            onSubmit = { model, location, phone, email, notes ->
                viewModel.submitManagedProjectRequest(model, location, phone, email, notes)
                showManagedIntakeDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoiAndReportingContent(
    activeProject: FlipProject,
    summary: FinancialSummary,
    viewModel: FlipViewModel,
    onEditDeal: () -> Unit,
    onPreviewReport: () -> Unit
) {
    val context = LocalContext.current
    var investorEmailInput by remember(activeProject.id) { mutableStateOf(activeProject.investorEmail) }
    var selectedCadence by remember(activeProject.id) { mutableStateOf(activeProject.cadenceEnum()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Rehab Budget vs Actual Spend Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateTealDeep),
                shape = MaterialTheme.shapes.large
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "RENOVATION BUDGET VS. ACTUAL",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFFFB49E)
                            )
                            Text(
                                "${FinancialCalculator.formatCurrency(summary.actualRehabSpend)} / ${FinancialCalculator.formatCurrency(summary.rehabBudget)}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                        }
                        Surface(
                            color = if (summary.isOverBudget) LossCrimson else ProfitGreen,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (summary.isOverBudget) "OVER BUDGET" else "${(summary.budgetUtilizationPct * 100).toInt()}% USED",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    BudgetStackedBar(
                        rehabBudget = summary.rehabBudget,
                        materialsCommitted = summary.materialsCommittedCost,
                        laborAndExpensesSpend = summary.laborActualSpend + summary.loggedRehabExpenses,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(18.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        LightMetric("Materials", FinancialCalculator.formatCurrency(summary.materialsCommittedCost))
                        LightMetric("Labor & Ledger", FinancialCalculator.formatCurrency(summary.laborActualSpend + summary.loggedRehabExpenses))
                        LightMetric("Remaining", FinancialCalculator.formatCurrency(summary.budgetRemaining))
                    }

                    Text(
                        text = "Planned Materials: ${FinancialCalculator.formatCurrency(summary.materialsPlannedCost)} • Pending Task Est: ${FinancialCalculator.formatCurrency(summary.tasksEstimatedCost)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }
            }
        }

        // 2. Interactive ROI Graph Card (Scenario Bars + Month-by-Month Equity Curve)
        item {
            RoiGraphCard(summary = summary)
        }

        // 3. Deal Economics & 70% Rule Check
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Deal Assumptions & 70% Rule", style = MaterialTheme.typography.titleMedium)
                        IconButton(onClick = onEditDeal) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit financial assumptions")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MetricColumn("Purchase", FinancialCalculator.formatCurrency(summary.purchasePrice))
                        MetricColumn("Target ARV", FinancialCalculator.formatCurrency(activeProject.arvEstimate))
                        MetricColumn("Hold (${activeProject.holdingMonths}m)", FinancialCalculator.formatCurrency(summary.holdingCostTotal + summary.financingCostTotal))
                    }

                    val pass70 = summary.equityGapVs70Rule >= 0.0
                    Surface(
                        color = if (pass70) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "70% Rule Max Offer: ${FinancialCalculator.formatCurrency(summary.maxAllowableOffer70Rule)} " +
                                if (pass70) "(+${FinancialCalculator.formatCurrency(summary.equityGapVs70Rule)} under MAO)"
                                else "(${FinancialCalculator.formatCurrency(summary.equityGapVs70Rule)} above MAO)",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (pass70) ProfitGreen else LossCrimson,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        // 4. Multi-Scenario Rate on Return Matrix
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.TrendingUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Rate on Return Scenarios", style = MaterialTheme.typography.titleLarge)
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RoiScenarioCard(summary.conservativeScenario, accent = WarningGold)
                RoiScenarioCard(summary.baseScenario, accent = ProfitGreen, highlight = true)
                RoiScenarioCard(summary.optimisticScenario, accent = MaterialTheme.colorScheme.primary)
            }
        }

        // 5. Automated Investor Reporting
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Automated Investor Reporting", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Keep your financier or equity partner updated with live budget burn, accounting totals, site photos, and ROI projections.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = investorEmailInput,
                        onValueChange = { investorEmailInput = it },
                        label = { Text("Investor / Financier Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Automated Digest Cadence", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AutoReportCadence.entries.forEach { cadence ->
                            FilterChip(
                                selected = selectedCadence == cadence,
                                onClick = {
                                    selectedCadence = cadence
                                    viewModel.updateActiveProject(
                                        mapOf(
                                            "investorEmail" to investorEmailInput.trim(),
                                            "autoReportCadence" to cadence.name
                                        ),
                                        "Investor report cadence set to ${cadence.label}"
                                    )
                                },
                                label = { Text(cadence.label) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                viewModel.updateActiveProject(
                                    mapOf(
                                        "investorEmail" to investorEmailInput.trim(),
                                        "autoReportCadence" to selectedCadence.name
                                    )
                                )
                                val report = viewModel.buildInvestorReport().orEmpty()
                                val recipient = investorEmailInput.trim()
                                val intent = if (recipient.isNotBlank()) {
                                    Intent(Intent.ACTION_SENDTO).apply {
                                        data = Uri.parse("mailto:${Uri.encode(recipient)}")
                                        putExtra(Intent.EXTRA_SUBJECT, "Project Buddy Investor Brief: ${activeProject.title}")
                                        putExtra(Intent.EXTRA_TEXT, report)
                                    }
                                } else {
                                    Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Project Buddy Investor Brief: ${activeProject.title}")
                                        putExtra(Intent.EXTRA_TEXT, report)
                                    }
                                }
                                context.startActivity(Intent.createChooser(intent, "Send Investor Report"))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("send_investor_report_button")
                        ) {
                            Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Send Report")
                        }
                        OutlinedButton(
                            onClick = onPreviewReport,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Preview Brief")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoiGraphCard(summary: FinancialSummary) {
    var graphMode by remember { mutableIntStateOf(0) } // 0 = Scenario ROI %, 1 = Monthly Equity Curve

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.ShowChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("ROI Performance Graph", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = graphMode == 0,
                    onClick = { graphMode = 0 },
                    label = { Text("Scenario ROI %") },
                    modifier = Modifier.testTag("roi_graph_mode_bars")
                )
                FilterChip(
                    selected = graphMode == 1,
                    onClick = { graphMode = 1 },
                    label = { Text("Equity & Profit Curve") },
                    modifier = Modifier.testTag("roi_graph_mode_curve")
                )
            }

            if (graphMode == 0) {
                val scenarios = listOf(summary.conservativeScenario, summary.baseScenario, summary.optimisticScenario)
                RoiScenarioBarChart(
                    scenarios = scenarios,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    LegendDot("Simple ROI", Color(0xFF2B6CB0))
                    LegendDot("Cash-on-Cash", ProfitGreen)
                    LegendDot("Annualized", TerracottaPrimary)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    scenarios.forEach { s ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(s.label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                FinancialCalculator.formatPercent(s.simpleRoiPct),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            } else {
                RoiEquityCurveCanvas(
                    points = summary.roiTimeline,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(185.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    LegendDot("Property Value", ProfitGreen)
                    LegendDot("Invested Cost", TerracottaPrimary)
                }
                val startPt = summary.roiTimeline.firstOrNull()
                val endPt = summary.roiTimeline.lastOrNull()
                if (startPt != null && endPt != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MetricColumn("Month 0 Basis", FinancialCalculator.formatCurrency(startPt.cumulativeInvested))
                        MetricColumn("Exit ARV (M${endPt.month})", FinancialCalculator.formatCurrency(endPt.projectedPropertyValue))
                        MetricColumn("Exit Net Profit", FinancialCalculator.formatCurrency(endPt.projectedNetProfit))
                    }
                }
            }
        }
    }
}

@Composable
private fun RoiScenarioBarChart(
    scenarios: List<RoiScenario>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val values = scenarios.flatMap { listOf(it.simpleRoiPct, it.cashOnCashPct, it.annualizedRoiPct) }
        val maxVal = max(values.maxOrNull() ?: 30.0, 20.0).toFloat()
        val minVal = min(values.minOrNull() ?: 0.0, 0.0).toFloat()
        val range = (maxVal - minVal).coerceAtLeast(10f)
        val zeroY = size.height * (maxVal / range)

        // Grid lines + zero baseline
        for (i in 0..4) {
            val gy = (i / 4f) * size.height
            drawLine(
                color = Color.Gray.copy(alpha = 0.2f),
                start = Offset(0f, gy),
                end = Offset(size.width, gy),
                strokeWidth = 1.dp.toPx()
            )
        }
        drawLine(
            color = Color.DarkGray.copy(alpha = 0.55f),
            start = Offset(0f, zeroY),
            end = Offset(size.width, zeroY),
            strokeWidth = 1.5.dp.toPx()
        )

        val groupCount = scenarios.size.coerceAtLeast(1)
        val groupW = size.width / groupCount
        val barW = (groupW * 0.20f).coerceAtLeast(10.dp.toPx())
        val gap = barW * 0.35f
        val barColors = listOf(Color(0xFF2B6CB0), ProfitGreen, TerracottaPrimary)

        scenarios.forEachIndexed { gIdx, s ->
            val metrics = listOf(s.simpleRoiPct, s.cashOnCashPct, s.annualizedRoiPct)
            val totalBarsW = metrics.size * barW + (metrics.size - 1) * gap
            val startX = gIdx * groupW + (groupW - totalBarsW) / 2f

            metrics.forEachIndexed { bIdx, pct ->
                val bx = startX + bIdx * (barW + gap)
                val barH = ((kotlin.math.abs(pct).toFloat() / range) * size.height).coerceAtLeast(4.dp.toPx())
                val topY = if (pct >= 0) (zeroY - barH) else zeroY
                val c = if (pct < 0) LossCrimson else barColors[bIdx]
                drawRoundRect(
                    color = c,
                    topLeft = Offset(bx, topY.coerceIn(0f, size.height - 4f)),
                    size = Size(barW, barH.coerceAtMost(size.height)),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun RoiEquityCurveCanvas(
    points: List<RoiTimelinePoint>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (points.size < 2) return@Canvas
        val allVals = points.flatMap { listOf(it.cumulativeInvested, it.projectedPropertyValue) }
        val maxVal = (allVals.maxOrNull() ?: 100_000.0).coerceAtLeast(1.0)
        val minVal = (allVals.minOrNull() ?: 0.0) * 0.92
        val span = (maxVal - minVal).coerceAtLeast(1.0)

        for (i in 0..4) {
            val gy = (i / 4f) * size.height
            drawLine(Color.Gray.copy(alpha = 0.2f), Offset(0f, gy), Offset(size.width, gy), 1.dp.toPx())
        }

        val stepX = size.width / (points.size - 1).coerceAtLeast(1)
        fun yFor(v: Double): Float {
            val norm = ((v - minVal) / span).toFloat().coerceIn(0f, 1f)
            return size.height - (norm * (size.height - 16.dp.toPx()) + 8.dp.toPx())
        }

        val costPath = Path()
        val valPath = Path()
        points.forEachIndexed { idx, pt ->
            val px = idx * stepX
            val cy = yFor(pt.cumulativeInvested)
            val vy = yFor(pt.projectedPropertyValue)
            if (idx == 0) {
                costPath.moveTo(px, cy)
                valPath.moveTo(px, vy)
            } else {
                costPath.lineTo(px, cy)
                valPath.lineTo(px, vy)
            }
        }

        drawPath(costPath, color = TerracottaPrimary, style = Stroke(width = 3.dp.toPx()))
        drawPath(valPath, color = ProfitGreen, style = Stroke(width = 3.5.dp.toPx()))

        points.forEachIndexed { idx, pt ->
            val px = idx * stepX
            drawCircle(TerracottaPrimary, radius = 3.5.dp.toPx(), center = Offset(px, yFor(pt.cumulativeInvested)))
            drawCircle(ProfitGreen, radius = 4.dp.toPx(), center = Offset(px, yFor(pt.projectedPropertyValue)))
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Canvas(modifier = Modifier.size(10.dp)) { drawCircle(color) }
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountingLedgerContent(
    activeProject: FlipProject,
    summary: FinancialSummary,
    expensesState: UiState<List<AccountingExpense>>,
    viewModel: FlipViewModel,
    onOpenAddExpense: () -> Unit
) {
    val context = LocalContext.current
    val expenses = (expensesState as? UiState.Success)?.data.orEmpty()
    var filterCategory by remember { mutableStateOf<ExpenseCategory?>(null) }

    val filtered = remember(expenses, filterCategory) {
        if (filterCategory == null) expenses else expenses.filter { it.categoryEnum() == filterCategory }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Accounting KPI Header
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateTealDeep),
                shape = MaterialTheme.shapes.large
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("ACCOUNTING & EXPENSE LEDGER", style = MaterialTheme.typography.labelMedium, color = Color(0xFFFFB49E))
                            Text(
                                FinancialCalculator.formatCurrency(summary.loggedRehabExpenses + summary.loggedNonRehabExpenses),
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Button(
                            onClick = onOpenAddExpense,
                            modifier = Modifier.testTag("open_add_expense_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Log Expense")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        LightMetric("Rehab CapEx", FinancialCalculator.formatCurrency(summary.loggedRehabExpenses))
                        LightMetric("Tax Deductible", FinancialCalculator.formatCurrency(summary.taxDeductibleTotal))
                        LightMetric("Unpaid Bills", FinancialCalculator.formatCurrency(summary.unpaidExpensesTotal))
                    }

                    OutlinedButton(
                        onClick = {
                            val csv = viewModel.buildAccountingCsv().orEmpty()
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(Intent.EXTRA_SUBJECT, "Project Buddy Accounting CSV: ${activeProject.title}")
                                putExtra(Intent.EXTRA_TEXT, csv)
                            }
                            context.startActivity(Intent.createChooser(intent, "Export Accounting CSV"))
                        },
                        modifier = Modifier.fillMaxWidth().testTag("export_accounting_csv_button")
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export Accounting CSV for CPA / Partner", color = Color.White)
                    }
                }
            }
        }

        // Category Breakdown Card
        if (summary.expenseBreakdownByCategory.isNotEmpty()) {
            item {
                val maxCat = (summary.expenseBreakdownByCategory.values.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Spend by Category", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        summary.expenseBreakdownByCategory.entries.sortedByDescending { it.value }.forEach { (cat, amt) ->
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(cat.label, style = MaterialTheme.typography.labelMedium)
                                    Text(FinancialCalculator.formatCurrency(amt), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                                Canvas(modifier = Modifier.fillMaxWidth().height(8.dp)) {
                                    drawRoundRect(Color.Gray.copy(alpha = 0.16f), size = size, cornerRadius = CornerRadius(4.dp.toPx()))
                                    val w = ((amt / maxCat).toFloat() * size.width).coerceIn(4.dp.toPx(), size.width)
                                    drawRoundRect(
                                        color = if (cat.isRehabCategory) TerracottaPrimary else SlateTealDeep,
                                        size = Size(w, size.height),
                                        cornerRadius = CornerRadius(4.dp.toPx())
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Category Filter Chips
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = filterCategory == null,
                    onClick = { filterCategory = null },
                    label = { Text("All (${expenses.size})") }
                )
                ExpenseCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = filterCategory == cat,
                        onClick = { filterCategory = if (filterCategory == cat) null else cat },
                        label = { Text(cat.label) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("No Expenses Logged Yet", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Log invoices, permits, draw fees, utility bills & receipts to track tax deductions and live net ROI.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { exp ->
                ExpenseRowCard(
                    expense = exp,
                    onTogglePaid = { viewModel.toggleExpensePaid(exp) },
                    onDelete = { viewModel.deleteAccountingExpense(exp.id) }
                )
            }
        }
    }
}

@Composable
private fun ExpenseRowCard(
    expense: AccountingExpense,
    onTogglePaid: () -> Unit,
    onDelete: () -> Unit
) {
    val receiptBmp = remember(expense.receiptBase64) { FloorPlanProcessor.decodeBase64Bitmap(expense.receiptBase64) }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(expense.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "${expense.categoryEnum().label} • ${expense.vendor.ifBlank { "Direct" }} • ${expense.dateLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    FinancialCalculator.formatCurrency(expense.amount),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = expense.paid,
                        onClick = onTogglePaid,
                        label = { Text(if (expense.paid) "Paid (${expense.paymentMethod})" else "Unpaid — Tap Paid") }
                    )
                    if (expense.taxDeductible) {
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(8.dp)) {
                            Text("Tax Deductible", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                        }
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete expense", modifier = Modifier.size(18.dp))
                }
            }

            if (receiptBmp != null) {
                Image(
                    bitmap = receiptBmp.asImageBitmap(),
                    contentDescription = "Receipt for ${expense.title}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(110.dp).clip(MaterialTheme.shapes.small)
                )
            }
            if (expense.notes.isNotBlank()) {
                Text(expense.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddExpenseDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, ExpenseCategory, Double, String, String, Boolean, Boolean, String?, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }

    var title by remember { mutableStateOf("") }
    var vendor by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ExpenseCategory.MATERIALS) }
    var amountText by remember { mutableStateOf("") }
    var dateLabel by remember { mutableStateOf(today) }
    var paymentMethod by remember { mutableStateOf("Business Card") }
    var taxDeductible by remember { mutableStateOf(true) }
    var paid by remember { mutableStateOf(true) }
    var receiptB64 by remember { mutableStateOf<String?>(null) }
    var notes by remember { mutableStateOf("") }

    val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                FloorPlanProcessor.compressUriToBase64(context, uri, maxDimensionPx = 768, jpegQuality = 65)
                    .onSuccess { receiptB64 = it }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Accounting Expense") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Expense Title * (e.g. City Rehab Permit)") }, modifier = Modifier.fillMaxWidth())
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = amountText, onValueChange = { amountText = it }, label = { Text("Amount $ *") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = dateLabel, onValueChange = { dateLabel = it }, label = { Text("Date") }, modifier = Modifier.weight(1f))
                    }
                }
                item {
                    OutlinedTextField(value = vendor, onValueChange = { vendor = it }, label = { Text("Vendor / Payee") }, modifier = Modifier.fillMaxWidth())
                }
                item {
                    Text("Category", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ExpenseCategory.entries.forEach { cat ->
                            FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.label) })
                        }
                    }
                }
                item {
                    OutlinedTextField(value = paymentMethod, onValueChange = { paymentMethod = it }, label = { Text("Payment Method (ACH / Card / Draw)") }, modifier = Modifier.fillMaxWidth())
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Tax Deductible", style = MaterialTheme.typography.labelLarge)
                        Switch(checked = taxDeductible, onCheckedChange = { taxDeductible = it })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Paid", style = MaterialTheme.typography.labelLarge)
                        Switch(checked = paid, onCheckedChange = { paid = it })
                    }
                }
                item {
                    OutlinedButton(
                        onClick = { receiptPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (receiptB64 == null) "Attach Receipt Photo" else "Receipt Photo Attached")
                    }
                }
                item {
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Memo / Invoice #") }, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            val amt = amountText.toDoubleOrNull() ?: 0.0
            Button(
                enabled = title.isNotBlank() && amt > 0.0,
                onClick = { onSave(title, vendor, category, amt, dateLabel, paymentMethod, taxDeductible, paid, receiptB64, notes) },
                modifier = Modifier.testTag("confirm_add_expense_button")
            ) { Text("Save Expense") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun BudgetStackedBar(
    rehabBudget: Double,
    materialsCommitted: Double,
    laborAndExpensesSpend: Double,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val total = maxOf(rehabBudget, materialsCommitted + laborAndExpensesSpend, 1.0)
        val matW = ((materialsCommitted / total) * size.width).toFloat().coerceIn(0f, size.width)
        val labW = ((laborAndExpensesSpend / total) * size.width).toFloat().coerceIn(0f, size.width - matW)

        drawRoundRect(
            color = Color.White.copy(alpha = 0.16f),
            size = size,
            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
        )
        if (matW > 0f) {
            drawRoundRect(
                color = TerracottaPrimary,
                size = Size(matW, size.height),
                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
            )
        }
        if (labW > 0f) {
            drawRect(
                color = Color(0xFF5CD6A3),
                topLeft = Offset(matW, 0f),
                size = Size(labW, size.height)
            )
        }
    }
}

@Composable
private fun LightMetric(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.72f))
        Text(value, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun RoiScenarioCard(
    scenario: RoiScenario,
    accent: Color,
    highlight: Boolean = false
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (highlight) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surface
        ),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(scenario.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(scenario.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    text = FinancialCalculator.formatCurrency(scenario.netProfit),
                    style = MaterialTheme.typography.titleLarge,
                    color = if (scenario.netProfit >= 0) accent else LossCrimson,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricColumn("ARV", FinancialCalculator.formatCurrency(scenario.arv))
                MetricColumn("Simple ROI", FinancialCalculator.formatPercent(scenario.simpleRoiPct))
                MetricColumn("Cash-on-Cash", FinancialCalculator.formatPercent(scenario.cashOnCashPct))
                MetricColumn("Annualized", FinancialCalculator.formatPercent(scenario.annualizedRoiPct))
            }
        }
    }
}

@Composable
private fun EditDealFinancialsDialog(
    project: FlipProject,
    onDismiss: () -> Unit,
    onSave: (Map<String, Any>) -> Unit
) {
    var purchase by remember { mutableStateOf(project.purchasePrice.toString()) }
    var closing by remember { mutableStateOf(project.closingCosts.toString()) }
    var rehab by remember { mutableStateOf(project.rehabBudget.toString()) }
    var arv by remember { mutableStateOf(project.arvEstimate.toString()) }
    var months by remember { mutableStateOf(project.holdingMonths.toString()) }
    var monthlyHold by remember { mutableStateOf(project.monthlyHoldingCost.toString()) }
    var cash by remember { mutableStateOf(project.cashInvested.toString()) }
    var financed by remember { mutableStateOf(project.financedAmount.toString()) }
    var rate by remember { mutableStateOf(project.interestRatePct.toString()) }
    var sellingPct by remember { mutableStateOf(project.sellingCostPct.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Financial Model") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = purchase, onValueChange = { purchase = it }, label = { Text("Purchase $") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = arv, onValueChange = { arv = it }, label = { Text("Target ARV $") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = rehab, onValueChange = { rehab = it }, label = { Text("Rehab Budget $") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = closing, onValueChange = { closing = it }, label = { Text("Closing $") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = months, onValueChange = { months = it }, label = { Text("Hold Mos") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = monthlyHold, onValueChange = { monthlyHold = it }, label = { Text("Hold $/mo") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = cash, onValueChange = { cash = it }, label = { Text("Cash In $") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = financed, onValueChange = { financed = it }, label = { Text("Loan $") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = rate, onValueChange = { rate = it }, label = { Text("Loan %") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = sellingPct, onValueChange = { sellingPct = it }, label = { Text("Sell Cost %") }, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        mapOf(
                            "purchasePrice" to (purchase.toDoubleOrNull() ?: project.purchasePrice).coerceAtLeast(0.0),
                            "closingCosts" to (closing.toDoubleOrNull() ?: project.closingCosts).coerceAtLeast(0.0),
                            "rehabBudget" to (rehab.toDoubleOrNull() ?: project.rehabBudget).coerceAtLeast(0.0),
                            "arvEstimate" to (arv.toDoubleOrNull() ?: project.arvEstimate).coerceAtLeast(0.0),
                            "holdingMonths" to (months.toLongOrNull() ?: project.holdingMonths).coerceIn(1L, 120L),
                            "monthlyHoldingCost" to (monthlyHold.toDoubleOrNull() ?: project.monthlyHoldingCost).coerceAtLeast(0.0),
                            "cashInvested" to (cash.toDoubleOrNull() ?: project.cashInvested).coerceAtLeast(0.0),
                            "financedAmount" to (financed.toDoubleOrNull() ?: project.financedAmount).coerceAtLeast(0.0),
                            "interestRatePct" to (rate.toDoubleOrNull() ?: project.interestRatePct).coerceIn(0.0, 30.0),
                            "sellingCostPct" to (sellingPct.toDoubleOrNull() ?: project.sellingCostPct).coerceIn(0.0, 25.0)
                        )
                    )
                }
            ) { Text("Save Model") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
