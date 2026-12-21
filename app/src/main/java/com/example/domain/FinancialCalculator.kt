package com.example.domain

import com.example.data.model.AccountingExpense
import com.example.data.model.DailyUpdate
import com.example.data.model.ExpenseCategory
import com.example.data.model.FlipPhase
import com.example.data.model.FlipProject
import com.example.data.model.FlipTask
import com.example.data.model.MaterialItem
import com.example.data.model.MaterialStatus
import com.example.data.model.TaskStatus
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.pow

data class RoiScenario(
    val label: String,
    val subtitle: String,
    val arv: Double,
    val rehabCost: Double,
    val totalAllInCost: Double,
    val sellingCosts: Double,
    val holdingAndFinancingCost: Double,
    val netProfit: Double,
    val simpleRoiPct: Double,
    val cashOnCashPct: Double,
    val annualizedRoiPct: Double
)

data class RoiTimelinePoint(
    val month: Int,
    val cumulativeInvested: Double,
    val projectedPropertyValue: Double,
    val projectedNetProfit: Double,
    val cumulativeRoiPct: Double
)

data class FinancialSummary(
    val purchasePrice: Double,
    val closingCosts: Double,
    val rehabBudget: Double,
    val materialsPlannedCost: Double,
    val materialsCommittedCost: Double,
    val laborActualSpend: Double,
    val loggedRehabExpenses: Double,
    val loggedNonRehabExpenses: Double,
    val taxDeductibleTotal: Double,
    val unpaidExpensesTotal: Double,
    val expenseBreakdownByCategory: Map<ExpenseCategory, Double>,
    val tasksEstimatedCost: Double,
    val actualRehabSpend: Double,
    val budgetRemaining: Double,
    val budgetUtilizationPct: Float,
    val isOverBudget: Boolean,
    val holdingCostTotal: Double,
    val financingCostTotal: Double,
    val sellingCostsBase: Double,
    val maxAllowableOffer70Rule: Double,
    val equityGapVs70Rule: Double,
    val cashBasis: Double,
    val baseScenario: RoiScenario,
    val conservativeScenario: RoiScenario,
    val optimisticScenario: RoiScenario,
    val roiTimeline: List<RoiTimelinePoint>
)

object FinancialCalculator {

    private val currencyFormat: NumberFormat = NumberFormat.getCurrencyInstance(Locale.US).apply {
        maximumFractionDigits = 0
    }

    fun formatCurrency(amount: Double): String = currencyFormat.format(amount)

    fun formatPercent(pct: Double): String = String.format(Locale.US, "%.1f%%", pct)

    fun calculate(
        project: FlipProject,
        materials: List<MaterialItem>,
        updates: List<DailyUpdate>,
        tasks: List<FlipTask>,
        expenses: List<AccountingExpense> = emptyList()
    ): FinancialSummary {
        val materialsPlanned = materials.sumOf { it.totalLineCost() }
        val materialsCommitted = materials
            .filter {
                val st = MaterialStatus.fromRaw(it.status)
                st == MaterialStatus.ORDERED || st == MaterialStatus.DELIVERED || st == MaterialStatus.INSTALLED
            }
            .sumOf { it.totalLineCost() }
        val laborActual = updates.sumOf { it.laborCost }
        val tasksPendingEst = tasks
            .filter { TaskStatus.fromRaw(it.status) != TaskStatus.DONE }
            .sumOf { it.estimatedCost }

        val loggedRehabExpenses = expenses
            .filter { it.categoryEnum().isRehabCategory }
            .sumOf { it.amount }
        val loggedNonRehabExpenses = expenses
            .filter { !it.categoryEnum().isRehabCategory }
            .sumOf { it.amount }
        val taxDeductibleTotal = expenses
            .filter { it.taxDeductible }
            .sumOf { it.amount }
        val unpaidExpensesTotal = expenses
            .filter { !it.paid }
            .sumOf { it.amount }
        val categoryBreakdown = expenses.groupBy { it.categoryEnum() }
            .mapValues { (_, list) -> list.sumOf { it.amount } }

        val actualRehabSpend = materialsCommitted + laborActual + loggedRehabExpenses
        val rehabBudget = max(project.rehabBudget, 0.0)
        val budgetRemaining = rehabBudget - actualRehabSpend
        val utilization = if (rehabBudget > 0.0) (actualRehabSpend / rehabBudget).toFloat() else 0f

        val months = max(project.holdingMonths.toInt(), 1)
        val holdingCostTotal = project.monthlyHoldingCost * months
        val financingCostTotal = project.financedAmount * (project.interestRatePct / 100.0) * (months / 12.0)
        val totalCarryAndExtra = holdingCostTotal + financingCostTotal + loggedNonRehabExpenses

        val effectiveCashInvested = if (project.cashInvested > 0.0) {
            project.cashInvested + loggedNonRehabExpenses
        } else {
            max(
                project.purchasePrice + project.closingCosts + rehabBudget + totalCarryAndExtra - project.financedAmount,
                1.0
            )
        }

        val activeRehabForBase = max(rehabBudget, actualRehabSpend)

        val base = computeScenario(
            label = "Base Case",
            subtitle = "Target ARV & budget",
            arv = project.arvEstimate,
            rehabCost = activeRehabForBase,
            project = project,
            holdingAndFinancing = totalCarryAndExtra,
            cashInvested = effectiveCashInvested,
            months = months
        )

        val conservative = computeScenario(
            label = "Conservative",
            subtitle = "-10% ARV / +15% Rehab",
            arv = project.arvEstimate * 0.90,
            rehabCost = activeRehabForBase * 1.15,
            project = project,
            holdingAndFinancing = totalCarryAndExtra + project.monthlyHoldingCost,
            cashInvested = effectiveCashInvested + (activeRehabForBase * 0.15),
            months = months + 1
        )

        val optimistic = computeScenario(
            label = "Optimistic",
            subtitle = "+6% ARV / -5% Rehab",
            arv = project.arvEstimate * 1.06,
            rehabCost = activeRehabForBase * 0.95,
            project = project,
            holdingAndFinancing = totalCarryAndExtra,
            cashInvested = effectiveCashInvested,
            months = months
        )

        val mao70 = (project.arvEstimate * 0.70) - activeRehabForBase
        val equityGap = mao70 - project.purchasePrice

        val timeline = buildRoiTimeline(
            project = project,
            activeRehab = activeRehabForBase,
            holdingAndFinancing = totalCarryAndExtra,
            sellingCostBase = base.sellingCosts,
            months = months
        )

        return FinancialSummary(
            purchasePrice = project.purchasePrice,
            closingCosts = project.closingCosts,
            rehabBudget = rehabBudget,
            materialsPlannedCost = materialsPlanned,
            materialsCommittedCost = materialsCommitted,
            laborActualSpend = laborActual,
            loggedRehabExpenses = loggedRehabExpenses,
            loggedNonRehabExpenses = loggedNonRehabExpenses,
            taxDeductibleTotal = taxDeductibleTotal,
            unpaidExpensesTotal = unpaidExpensesTotal,
            expenseBreakdownByCategory = categoryBreakdown,
            tasksEstimatedCost = tasksPendingEst,
            actualRehabSpend = actualRehabSpend,
            budgetRemaining = budgetRemaining,
            budgetUtilizationPct = utilization,
            isOverBudget = rehabBudget > 0.0 && actualRehabSpend > rehabBudget,
            holdingCostTotal = holdingCostTotal,
            financingCostTotal = financingCostTotal,
            sellingCostsBase = base.sellingCosts,
            maxAllowableOffer70Rule = mao70,
            equityGapVs70Rule = equityGap,
            cashBasis = effectiveCashInvested,
            baseScenario = base,
            conservativeScenario = conservative,
            optimisticScenario = optimistic,
            roiTimeline = timeline
        )
    }

    private fun buildRoiTimeline(
        project: FlipProject,
        activeRehab: Double,
        holdingAndFinancing: Double,
        sellingCostBase: Double,
        months: Int
    ): List<RoiTimelinePoint> {
        val totalMonths = months.coerceIn(1, 36)
        val initialCost = project.purchasePrice + project.closingCosts
        val startVal = max(project.purchasePrice, project.listPrice.takeIf { it > 0 } ?: project.purchasePrice)
        val endVal = max(project.arvEstimate, startVal)
        val uplift = endVal - startVal

        return (0..totalMonths).map { m ->
            val fraction = m.toDouble() / totalMonths.toDouble()
            // Rehab ramps mostly in middle months; holding accrues linearly
            val rehabProgress = when {
                m == 0 -> 0.0
                m == totalMonths -> 1.0
                else -> (fraction * 1.12).coerceAtMost(1.0)
            }
            val exitCost = if (m == totalMonths) sellingCostBase else 0.0
            val invested = initialCost + (activeRehab * rehabProgress) + (holdingAndFinancing * fraction) + exitCost
            // Value uplift accelerates as finishes complete
            val valueCurve = fraction.pow(1.2)
            val propVal = startVal + (uplift * valueCurve)
            val netProfit = propVal - invested
            val roiPct = if (invested > 0.0) (netProfit / invested) * 100.0 else 0.0
            RoiTimelinePoint(
                month = m,
                cumulativeInvested = invested,
                projectedPropertyValue = propVal,
                projectedNetProfit = netProfit,
                cumulativeRoiPct = roiPct
            )
        }
    }

    private fun computeScenario(
        label: String,
        subtitle: String,
        arv: Double,
        rehabCost: Double,
        project: FlipProject,
        holdingAndFinancing: Double,
        cashInvested: Double,
        months: Int
    ): RoiScenario {
        val sellingCosts = arv * (project.sellingCostPct / 100.0)
        val totalAllIn = project.purchasePrice + project.closingCosts + rehabCost + holdingAndFinancing + sellingCosts
        val netProfit = arv - totalAllIn
        val projectBasis = max(project.purchasePrice + project.closingCosts + rehabCost, 1.0)
        val simpleRoi = (netProfit / projectBasis) * 100.0
        val cashOnCash = (netProfit / max(cashInvested, 1.0)) * 100.0
        val years = months / 12.0
        val annualizedRoi = if (years > 0.0 && cashOnCash > -99.0) {
            ((1.0 + (cashOnCash / 100.0)).coerceAtLeast(0.01).pow(1.0 / years) - 1.0) * 100.0
        } else {
            cashOnCash
        }

        return RoiScenario(
            label = label,
            subtitle = subtitle,
            arv = arv,
            rehabCost = rehabCost,
            totalAllInCost = totalAllIn,
            sellingCosts = sellingCosts,
            holdingAndFinancingCost = holdingAndFinancing,
            netProfit = netProfit,
            simpleRoiPct = simpleRoi,
            cashOnCashPct = cashOnCash,
            annualizedRoiPct = annualizedRoi
        )
    }

    fun buildInvestorReportText(
        project: FlipProject,
        summary: FinancialSummary,
        tasks: List<FlipTask>,
        updates: List<DailyUpdate>,
        materials: List<MaterialItem>,
        photoCount: Int,
        expenses: List<AccountingExpense> = emptyList()
    ): String {
        val dateLabel = SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date())
        val doneTasks = tasks.count { TaskStatus.fromRaw(it.status) == TaskStatus.DONE }
        val completionPct = if (tasks.isEmpty()) 0 else (doneTasks * 100 / tasks.size)
        val latestUpdate = updates.firstOrNull()
        val phaseLabel = FlipPhase.fromRaw(project.phase).label

        return buildString {
            appendLine("PROJECT BUDDY INVESTOR BRIEF — $dateLabel")
            appendLine("==========================================")
            appendLine("Property: ${project.title} (${project.sectorEnum().label} • ${project.scaleEnum().label})")
            appendLine("Address: ${project.address}${if (project.cityStateZip.isNotBlank()) ", ${project.cityStateZip}" else ""}")
            if (project.mlsNumber.isNotBlank()) {
                appendLine("MLS #: ${project.mlsNumber} | ${project.sqft} sq ft | ${project.beds} bd / ${project.baths} ba")
            }
            appendLine("Current Phase: $phaseLabel ($completionPct% tasks complete, $photoCount progress photos)")
            appendLine()
            appendLine("BUDGET VS. ACTUAL SPEND")
            appendLine("• Purchase Price: ${formatCurrency(summary.purchasePrice)}")
            appendLine("• Rehab Budget:   ${formatCurrency(summary.rehabBudget)}")
            appendLine("• Actual Spend:   ${formatCurrency(summary.actualRehabSpend)} (${(summary.budgetUtilizationPct * 100).toInt()}%)")
            appendLine("  - Committed Materials (${materials.size} items): ${formatCurrency(summary.materialsCommittedCost)}")
            appendLine("  - Logged Labor: ${formatCurrency(summary.laborActualSpend)}")
            appendLine("  - Ledger Rehab Expenses: ${formatCurrency(summary.loggedRehabExpenses)}")
            appendLine("• Non-Rehab Carry/Closing Ledger: ${formatCurrency(summary.loggedNonRehabExpenses)}")
            appendLine("• Tax-Deductible Logged (${expenses.size} entries): ${formatCurrency(summary.taxDeductibleTotal)}")
            appendLine("• Remaining Rehab Budget: ${formatCurrency(summary.budgetRemaining)}")
            appendLine()
            appendLine("RATE OF RETURN SCENARIOS (${project.holdingMonths}-mo hold)")
            listOf(summary.conservativeScenario, summary.baseScenario, summary.optimisticScenario).forEach { s ->
                appendLine("• ${s.label} (${s.subtitle}):")
                appendLine("  ARV ${formatCurrency(s.arv)} | Net Profit ${formatCurrency(s.netProfit)}")
                appendLine("  Simple ROI ${formatPercent(s.simpleRoiPct)} | Cash-on-Cash ${formatPercent(s.cashOnCashPct)} | Annualized ${formatPercent(s.annualizedRoiPct)}")
            }
            if (latestUpdate != null) {
                appendLine()
                appendLine("LATEST SITE UPDATE (${latestUpdate.authorName} - ${latestUpdate.tradeCategory})")
                appendLine("• Done Today: ${latestUpdate.doneToday}")
                if (latestUpdate.plannedTomorrow.isNotBlank()) {
                    appendLine("• Planned Tomorrow: ${latestUpdate.plannedTomorrow}")
                }
                if (latestUpdate.blocker.isNotBlank()) {
                    appendLine("• Flagged Blocker: ${latestUpdate.blocker}")
                }
            }
            appendLine()
            appendLine("Report Cadence: ${project.cadenceEnum().label} | Invite Code: ${project.inviteCode}")
        }
    }

    fun buildAccountingCsvReport(
        project: FlipProject,
        expenses: List<AccountingExpense>,
        summary: FinancialSummary?
    ): String = buildString {
        appendLine("Project Buddy Accounting Ledger — ${project.title}")
        appendLine("Address,${project.address.replace(",", " ")}")
        if (summary != null) {
            appendLine("Rehab Budget,${summary.rehabBudget}")
            appendLine("Actual Rehab Spend,${summary.actualRehabSpend}")
            appendLine("Tax Deductible Total,${summary.taxDeductibleTotal}")
            appendLine("Unpaid Payables,${summary.unpaidExpensesTotal}")
        }
        appendLine()
        appendLine("Date,Title,Vendor,Category,Amount,PaymentMethod,TaxDeductible,Paid,Notes")
        expenses.forEach { e ->
            fun esc(s: String) = "\"${s.replace("\"", "\"\"")}\""
            appendLine(
                listOf(
                    esc(e.dateLabel),
                    esc(e.title),
                    esc(e.vendor),
                    esc(e.categoryEnum().label),
                    String.format(Locale.US, "%.2f", e.amount),
                    esc(e.paymentMethod),
                    if (e.taxDeductible) "Yes" else "No",
                    if (e.paid) "Paid" else "Unpaid",
                    esc(e.notes)
                ).joinToString(",")
            )
        }
    }
}
