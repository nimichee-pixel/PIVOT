package com.example.domain

import com.example.data.model.ConditionTier
import com.example.data.model.EstimateLineItem
import com.example.data.model.ProjectScale
import com.example.data.model.PropertySector
import kotlin.math.roundToInt

data class BaselineEstimateBundle(
    val title: String,
    val regionLabel: String,
    val regionMultiplier: Double,
    val items: List<EstimateLineItem>,
    val estimatedWeeks: Long,
    val estimatedArvUplift: Double,
    val summaryNote: String
)

data class PartnerJourneyStage(
    val id: String,
    val stepNumber: Int,
    val title: String,
    val phaseTag: String,
    val summary: String,
    val deliverables: List<String>,
    val lessonId: String,
    val videoLessonPromptTopic: String
)

object ProjectEstimatorEngine {

    fun resolveLocationMultiplier(locationQuery: String): Pair<Double, String> {
        val q = locationQuery.trim().lowercase()
        if (q.isBlank()) return 1.0 to "National Baseline (1.00x)"

        return when {
            listOf("san francisco", "sf ", "manhattan", "new york", "nyc", "brooklyn", "941", "100").any { it in q } ->
                1.38 to "Tier-1 Coastal Metro (1.38x)"

            listOf("los angeles", "san diego", "seattle", "boston", "washington", "dc", "honolulu", "hawaii", "california", "ca ", "900", "981", "021").any { it in q } ->
                1.26 to "High-Cost Metro (1.26x)"

            listOf("miami", "denver", "chicago", "austin", "portland", "new jersey", "nj", "connecticut", "massachusetts", "wa ", "co ").any { it in q } ->
                1.10 to "Growth Metro Index (1.10x)"

            listOf("dallas", "houston", "phoenix", "atlanta", "nashville", "charlotte", "raleigh", "tampa", "orlando", "las vegas", "tx ", "fl ", "az ").any { it in q } ->
                1.00 to "Balanced Sunbelt Index (1.00x)"

            listOf("ohio", "cleveland", "columbus", "detroit", "indianapolis", "st. louis", "kansas city", "memphis", "pittsburgh", "birmingham", "oklahoma", "midwest", "alabama").any { it in q } ->
                0.88 to "Value Midwest / South Index (0.88x)"

            q.any { it.isDigit() } -> {
                val firstDigit = q.firstOrNull { it.isDigit() }
                when (firstDigit) {
                    '0', '1' -> 1.18 to "Northeast ZIP Index (1.18x)"
                    '2', '3' -> 0.96 to "Southeast ZIP Index (0.96x)"
                    '4', '5', '6' -> 0.90 to "Central / Midwest ZIP Index (0.90x)"
                    '7' -> 0.98 to "South Central ZIP Index (0.98x)"
                    '8' -> 1.04 to "Mountain West ZIP Index (1.04x)"
                    '9' -> 1.24 to "West Coast ZIP Index (1.24x)"
                    else -> 1.0 to "National Baseline (1.00x)"
                }
            }

            else -> 1.0 to "Regional Baseline (1.00x)"
        }
    }

    fun buildBaselineEstimate(
        locationQuery: String,
        sector: PropertySector,
        scale: ProjectScale,
        sqftInput: Long,
        condition: ConditionTier,
        unitCount: Long = 1L
    ): BaselineEstimateBundle {
        val (locMult, locLabel) = resolveLocationMultiplier(locationQuery)
        val safeSqft = sqftInput.coerceIn(120L, 500_000L).toDouble()
        val condMult = condition.multiplier
        val scaleFactor = when (scale) {
            ProjectScale.SINGLE_ROOM -> 0.55
            ProjectScale.WHOLE_HOME -> 1.0
            ProjectScale.MULTI_FAMILY -> 1.08
            ProjectScale.AIRBNB_RENTAL -> 1.05
            ProjectScale.HOSPITALITY -> 1.32
            ProjectScale.HEALTHCARE_CLINIC -> 1.45
            ProjectScale.SENIOR_LIVING -> 1.38
            ProjectScale.ASSISTED_LIVING -> 1.35
            ProjectScale.GROUP_HOME_REHAB -> 1.25
            ProjectScale.COMMERCIAL_SUITE -> 1.24
        }
        val combined = locMult * condMult * scaleFactor

        fun roundMoney(v: Double): Double = ((v / 25.0).roundToInt() * 25.0).coerceAtLeast(150.0)

        val rawItems = if (sector == PropertySector.COMMERCIAL || scale.defaultSector == PropertySector.COMMERCIAL) {
            val keys = unitCount.coerceAtLeast(1L).toDouble()
            listOf(
                EstimateLineItem(
                    id = "comm_demo",
                    category = "Demolition & Prep",
                    title = "Selective Demo, Haul-Away & Code Protection",
                    materialCost = roundMoney(safeSqft * 1.15 * combined),
                    proLaborCost = roundMoney(safeSqft * 2.85 * combined),
                    diyDifficulty = "Hard — Crew Recommended",
                    useDiy = false,
                    notes = "Commercial dust barriers, dumpster & haul-out"
                ),
                EstimateLineItem(
                    id = "comm_surfaces",
                    category = "Flooring & Wall Finishes",
                    title = "Commercial LVT, Wall Vinyl & Low-VOC Paint",
                    materialCost = roundMoney(safeSqft * 4.20 * combined),
                    proLaborCost = roundMoney(safeSqft * 3.95 * combined),
                    diyDifficulty = "Weekend DIY (Small Suites)",
                    useDiy = scale == ProjectScale.SINGLE_ROOM,
                    notes = "20mil wear-layer commercial LVP + eggshell finish"
                ),
                EstimateLineItem(
                    id = "comm_millwork",
                    category = "Millwork & Casegoods",
                    title = "Reception / Kitchenette Millwork & Quartz Tops",
                    materialCost = roundMoney((3400.0 + keys * 650.0) * combined),
                    proLaborCost = roundMoney((2600.0 + keys * 450.0) * combined),
                    diyDifficulty = "Pro Recommended",
                    useDiy = false,
                    notes = "ADA clearances & commercial grade hardware"
                ),
                EstimateLineItem(
                    id = "comm_bath",
                    category = "Plumbing & Restrooms",
                    title = "Bathrooms / Vanity, Tile Surround & Fixtures",
                    materialCost = roundMoney((2200.0 + keys * 850.0) * combined),
                    proLaborCost = roundMoney((2400.0 + keys * 750.0) * combined),
                    diyDifficulty = "Pro Recommended",
                    useDiy = false,
                    notes = "Commercial valve bodies, porcelain tile & mirrors"
                ),
                EstimateLineItem(
                    id = "comm_mep",
                    category = "Electrical, Fire & HVAC",
                    title = "LED Architectural Lighting, PTAC / HVAC & Life Safety",
                    materialCost = roundMoney(safeSqft * 2.90 * combined),
                    proLaborCost = roundMoney(safeSqft * 4.40 * combined),
                    diyDifficulty = "Licensed Trade Required",
                    useDiy = false,
                    notes = "Emergency egress lighting & dedicated circuits"
                ),
                EstimateLineItem(
                    id = "comm_facade",
                    category = "Exterior & Signage Prep",
                    title = "Facade Refresh, Entryway Glazing & Curb Appeal",
                    materialCost = roundMoney(2800.0 * combined),
                    proLaborCost = roundMoney(3100.0 * combined),
                    diyDifficulty = "Pro Recommended",
                    useDiy = false,
                    notes = "Pressure wash, exterior cladding & LED sconces"
                )
            )
        } else {
            val isSingleRoom = scale == ProjectScale.SINGLE_ROOM
            listOf(
                EstimateLineItem(
                    id = "res_demo",
                    category = "Demo & Prep",
                    title = if (isSingleRoom) "Room Strip-Out & Subfloor Prep" else "Interior Demo, Dumpster & Subfloor Prep",
                    materialCost = roundMoney((if (isSingleRoom) 450.0 else safeSqft * 0.85) * combined),
                    proLaborCost = roundMoney((if (isSingleRoom) 950.0 else safeSqft * 1.90) * combined),
                    diyDifficulty = "Easy DIY",
                    useDiy = true,
                    notes = "Tear-out carpet, dated trim & debris disposal"
                ),
                EstimateLineItem(
                    id = "res_paint",
                    category = "Interior Paint & Trim",
                    title = "Walls, Ceilings, Baseboards & Door Refresh",
                    materialCost = roundMoney(safeSqft * 0.80 * combined),
                    proLaborCost = roundMoney(safeSqft * 2.15 * combined),
                    diyDifficulty = "Easy DIY",
                    useDiy = true,
                    notes = "Primer + 2 coats Sherwin-Williams Alabaster / trim semi-gloss"
                ),
                EstimateLineItem(
                    id = "res_floor",
                    category = "Flooring",
                    title = "Waterproof LVP Flooring & Transitions",
                    materialCost = roundMoney(safeSqft * 3.10 * combined),
                    proLaborCost = roundMoney(safeSqft * 2.45 * combined),
                    diyDifficulty = "Weekend DIY",
                    useDiy = isSingleRoom,
                    notes = "Includes underlayment & 10% waste factor"
                ),
                EstimateLineItem(
                    id = "res_kitchen",
                    category = if (isSingleRoom) "Feature Cabinetry / Built-ins" else "Kitchen Remodel",
                    title = if (isSingleRoom) "Accent Millwork & Hardware Upgrade" else "Shaker Cabinets, Quartz Island & Appliance Package",
                    materialCost = roundMoney((if (isSingleRoom) 1200.0 else 8800.0 + safeSqft * 1.1) * combined),
                    proLaborCost = roundMoney((if (isSingleRoom) 900.0 else 4600.0) * combined),
                    diyDifficulty = "Moderate / Pro Recommended",
                    useDiy = false,
                    notes = "Soft-close cabinetry, quartz fabrication & sink hookup"
                ),
                EstimateLineItem(
                    id = "res_bath",
                    category = "Baths & Tile",
                    title = if (isSingleRoom) "Vanity, Mirror & Matte Black Fixtures" else "Bath Vanities, Tile Shower & Plumbing Trim",
                    materialCost = roundMoney((if (isSingleRoom) 850.0 else 3900.0 + safeSqft * 0.5) * combined),
                    proLaborCost = roundMoney((if (isSingleRoom) 750.0 else 4200.0) * combined),
                    diyDifficulty = "Moderate DIY (Vanity) / Pro (Tile)",
                    useDiy = false,
                    notes = "Waterproofing membrane, porcelain tile & new valves"
                ),
                EstimateLineItem(
                    id = "res_mep",
                    category = "Electrical & HVAC",
                    title = "Recessed LEDs, Fixtures, Panel & HVAC Service",
                    materialCost = roundMoney(safeSqft * 1.35 * combined),
                    proLaborCost = roundMoney(safeSqft * 2.35 * combined),
                    diyDifficulty = "Licensed Trade Required",
                    useDiy = false,
                    notes = "GFCI outlets, smart thermostat & ceiling fans"
                ),
                EstimateLineItem(
                    id = "res_ext",
                    category = "Exterior & Curb Appeal",
                    title = "Front Entry Paint, Landscaping & House Numbers",
                    materialCost = roundMoney((if (isSingleRoom) 300.0 else 1600.0) * combined),
                    proLaborCost = roundMoney((if (isSingleRoom) 350.0 else 1900.0) * combined),
                    diyDifficulty = "Easy DIY",
                    useDiy = true,
                    notes = "Mulch, exterior sconces & modern entry door hardware"
                )
            )
        }

        val totalSelected = rawItems.sumOf { it.effectiveCost() }
        val weeks = when {
            scale == ProjectScale.SINGLE_ROOM -> 2L
            condition == ConditionTier.COSMETIC -> 4L
            condition == ConditionTier.STANDARD_FLIP -> 8L
            condition == ConditionTier.FULL_GUT -> 14L
            else -> 16L
        }
        val arvUplift = (totalSelected * if (sector == PropertySector.COMMERCIAL) 1.65 else 1.52)

        return BaselineEstimateBundle(
            title = "${scale.label} (${condition.label})",
            regionLabel = locLabel,
            regionMultiplier = locMult,
            items = rawItems,
            estimatedWeeks = weeks,
            estimatedArvUplift = arvUplift,
            summaryNote = "Calibrated for ${safeSqft.toInt()} sq ft in ${locationQuery.ifBlank { "US National" }} ($locLabel)."
        )
    }

    val purchaseToFinanceStages: List<PartnerJourneyStage> = listOf(
        PartnerJourneyStage(
            id = "STAGE_1_DEAL",
            stepNumber = 1,
            title = "1. Find Deal & 70% Rule Screen",
            phaseTag = "Purchase Prep",
            summary = "Pull MLS comps, estimate ARV, and ensure your Maximum Allowable Offer (70% ARV - Rehab) leaves healthy margin.",
            deliverables = listOf(
                "Verify 3 sold comps within 0.5 miles",
                "Check location multiplier & rough rehab band",
                "Confirm residential or commercial zoning"
            ),
            lessonId = "lesson_deal_screen",
            videoLessonPromptTopic = "How beginner house flippers find profitable properties and apply the 70% ARV rule safely before making an offer"
        ),
        PartnerJourneyStage(
            id = "STAGE_2_OFFER",
            stepNumber = 2,
            title = "2. Offer, Inspection & Scope Lock",
            phaseTag = "Under Contract",
            summary = "Walk the property with our Visual Measure & Photo AI Estimator to turn visual defects into an exact line-item rehab bid.",
            deliverables = listOf(
                "Photograph exterior, kitchen, baths & mechanicals",
                "Run Photo + Location AI Estimator (DIY vs Pro)",
                "Lock inspection contingencies & earnest money terms"
            ),
            lessonId = "lesson_offer_inspection",
            videoLessonPromptTopic = "Walking a distressed flip property during inspection and building a room-by-room rehab budget from photos"
        ),
        PartnerJourneyStage(
            id = "STAGE_3_FINANCE",
            stepNumber = 3,
            title = "3. Financing, Draws & Capital Stack",
            phaseTag = "Purchase to Finance",
            summary = "Structure cash vs. hard-money / DSCR financing, set up draw milestones, and invite your equity partner or financier to Project Buddy.",
            deliverables = listOf(
                "Configure Cash Invested, Loan Amount & Hold Months",
                "Set Automated Investor Report cadence",
                "Verify ROI Graph break-even & cash reserves"
            ),
            lessonId = "lesson_financing_draws",
            videoLessonPromptTopic = "Structuring flip financing, lender rehab draw schedules, holding cost reserves, and sharing live ROI dashboards with investors"
        ),
        PartnerJourneyStage(
            id = "STAGE_4_CREW",
            stepNumber = 4,
            title = "4. Vet Contractors & Materials Takeoff",
            phaseTag = "Pre-Construction",
            summary = "Verify GC/trade licenses in Contractor Hub, assign DIY vs Pro tasks, and generate Amazon/eBay/Home Depot/Lowe's material carts.",
            deliverables = listOf(
                "Invite crew via Project Invite Code",
                "Compare retailer prices & set Needed -> Ordered",
                "Save Paint Colors & Finishes spec sheet"
            ),
            lessonId = "lesson_contractors_takeoff",
            videoLessonPromptTopic = "Hiring licensed contractors, avoiding change-order traps, and ordering materials efficiently across multiple retailers"
        ),
        PartnerJourneyStage(
            id = "STAGE_5_EXECUTION",
            stepNumber = 5,
            title = "5. Daily Execution & Bookkeeping",
            phaseTag = "Active Rehab",
            summary = "Track Done Today / Tomorrow updates, capture before/after photos, and log tax-deductible receipts in Accounting & Ledger.",
            deliverables = listOf(
                "Require daily photo check-ins from crew",
                "Log every vendor invoice in Accounting Ledger",
                "Compare actual spend vs. budget weekly"
            ),
            lessonId = "lesson_accounting_execution",
            videoLessonPromptTopic = "Managing daily rehab progress, documenting receipts for tax deductions, and keeping flip budgets on track"
        ),
        PartnerJourneyStage(
            id = "STAGE_6_EXIT",
            stepNumber = 6,
            title = "6. Virtual Stage, List & Exit / Refi",
            phaseTag = "Sale or Refinance",
            summary = "Virtually stage rooms & floor plans with AI, generate MLS copy, and export the buyer paint/finish sheet & final ROI report.",
            deliverables = listOf(
                "Generate AI Before -> After & Virtual Staging photos",
                "Publish AI MLS listing description",
                "Send final P&L & Investor ROI settlement"
            ),
            lessonId = "lesson_exit_refi",
            videoLessonPromptTopic = "Staging, pricing, and listing a finished flip or refinancing into a long-term rental (BRRRR) for maximum return"
        )
    )
}
