package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TeamRole(val label: String, val badge: String) {
    OWNER("Owner / Flipper", "Owner"),
    PARTNER("Partner", "Partner"),
    CONTRACTOR("General Contractor", "GC"),
    SUBCONTRACTOR("Subcontractor", "Sub"),
    INVESTOR("Financier / Investor", "Investor");

    companion object {
        fun fromRaw(raw: String?): TeamRole =
            entries.firstOrNull { it.name == raw } ?: CONTRACTOR
    }
}

enum class FlipPhase(val label: String, val stepIndex: Int) {
    ACQUISITION("Acquisition", 0),
    DEMO("Demo & Prep", 1),
    ROUGH_IN("Rough-In", 2),
    FINISHES("Finishes", 3),
    STAGING("Staging", 4),
    LISTED_SOLD("Listed / Sold", 5);

    companion object {
        fun fromRaw(raw: String?): FlipPhase =
            entries.firstOrNull { it.name == raw } ?: ACQUISITION
    }
}

enum class TaskStatus(val label: String) {
    TODAY("Done / Today"),
    TOMORROW("Tomorrow"),
    TODO("Backlog"),
    BLOCKED("Blocked"),
    DONE("Completed");

    companion object {
        fun fromRaw(raw: String?): TaskStatus =
            entries.firstOrNull { it.name == raw } ?: TODO
    }
}

enum class MaterialStatus(val label: String) {
    NEEDED("Needed"),
    ORDERED("Ordered"),
    DELIVERED("Delivered"),
    INSTALLED("Installed");

    companion object {
        fun fromRaw(raw: String?): MaterialStatus =
            entries.firstOrNull { it.name == raw } ?: NEEDED
    }
}

enum class Retailer(val label: String, val shortCode: String) {
    AMAZON("Amazon", "AMZ"),
    EBAY("eBay", "EBAY"),
    HOME_DEPOT("Home Depot", "HD"),
    LOWES("Lowe's", "LOW"),
    ESTIMATE("Baseline Est.", "EST");

    companion object {
        fun fromRaw(raw: String?): Retailer =
            entries.firstOrNull { it.name == raw } ?: ESTIMATE
    }
}

enum class PhotoTag(val label: String) {
    BEFORE("Before"),
    PROGRESS("Progress"),
    AFTER("After"),
    ISSUE("Issue");

    companion object {
        fun fromRaw(raw: String?): PhotoTag =
            entries.firstOrNull { it.name == raw } ?: PROGRESS
    }
}

enum class AutoReportCadence(val label: String) {
    MANUAL("On-Demand"),
    DAILY("Daily Digest"),
    WEEKLY("Weekly Brief"),
    MILESTONE("Phase Milestones");

    companion object {
        fun fromRaw(raw: String?): AutoReportCadence =
            entries.firstOrNull { it.name == raw } ?: WEEKLY
    }
}

enum class PropertySector(val label: String) {
    RESIDENTIAL("Residential"),
    COMMERCIAL("Commercial");

    companion object {
        fun fromRaw(raw: String?): PropertySector =
            entries.firstOrNull { it.name == raw } ?: RESIDENTIAL
    }
}

enum class ProjectScale(val label: String, val defaultSector: PropertySector) {
    SINGLE_ROOM("Single Room Makeover", PropertySector.RESIDENTIAL),
    WHOLE_HOME("Whole Home / Residential Unit", PropertySector.RESIDENTIAL),
    MULTI_FAMILY("Multi-Family Apartments", PropertySector.RESIDENTIAL),
    AIRBNB_RENTAL("Airbnb & Vacation Rental", PropertySector.RESIDENTIAL),
    HOSPITALITY("Hospitality & Resort", PropertySector.COMMERCIAL),
    HEALTHCARE_CLINIC("Hospital & Healthcare Clinic", PropertySector.COMMERCIAL),
    SENIOR_LIVING("Senior Living & Retirement Community", PropertySector.COMMERCIAL),
    ASSISTED_LIVING("Assisted Living Center", PropertySector.COMMERCIAL),
    GROUP_HOME_REHAB("Group Home, Rehab & Safe House", PropertySector.COMMERCIAL),
    COMMERCIAL_SUITE("Retail, Office & Commercial TI", PropertySector.COMMERCIAL);

    companion object {
        fun fromRaw(raw: String?): ProjectScale =
            entries.firstOrNull { it.name == raw } ?: WHOLE_HOME
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val preferredRole: String = TeamRole.OWNER.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProjectInvite(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val ownerId: String = "",
    val projectTitle: String = "",
    val address: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FlipProject(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val memberRoles: Map<String, String> = emptyMap(),
    val inviteCode: String = "",
    val title: String = "",
    val address: String = "",
    val cityStateZip: String = "",
    val propertySector: String = PropertySector.RESIDENTIAL.name,
    val projectScale: String = ProjectScale.WHOLE_HOME.name,
    val unitCount: Long = 1L,
    val phase: String = FlipPhase.ACQUISITION.name,
    val mlsNumber: String = "",
    val mlsSource: String = "",
    val listPrice: Double = 0.0,
    val sqft: Long = 0L,
    val beds: Double = 0.0,
    val baths: Double = 0.0,
    val yearBuilt: Long = 0L,
    val lotSqft: Long = 0L,
    val daysOnMarket: Long = 0L,
    val purchasePrice: Double = 0.0,
    val closingCosts: Double = 0.0,
    val rehabBudget: Double = 0.0,
    val arvEstimate: Double = 0.0,
    val holdingMonths: Long = 4L,
    val monthlyHoldingCost: Double = 0.0,
    val sellingCostPct: Double = 6.0,
    val cashInvested: Double = 0.0,
    val financedAmount: Double = 0.0,
    val interestRatePct: Double = 9.5,
    val investorEmail: String = "",
    val autoReportCadence: String = AutoReportCadence.WEEKLY.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleFor(uid: String): TeamRole = TeamRole.fromRaw(memberRoles[uid])
    fun phaseEnum(): FlipPhase = FlipPhase.fromRaw(phase)
    fun cadenceEnum(): AutoReportCadence = AutoReportCadence.fromRaw(autoReportCadence)
    fun sectorEnum(): PropertySector = PropertySector.fromRaw(propertySector)
    fun scaleEnum(): ProjectScale = ProjectScale.fromRaw(projectScale)
}

@Keep
@IgnoreExtraProperties
data class DailyUpdate(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorRole: String = TeamRole.CONTRACTOR.name,
    val memberUids: List<String> = emptyList(),
    val tradeCategory: String = "General",
    val doneToday: String = "",
    val plannedTomorrow: String = "",
    val blocker: String = "",
    val photoBase64: String = "",
    val laborCost: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FlipTask(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val authorId: String = "",
    val memberUids: List<String> = emptyList(),
    val title: String = "",
    val phase: String = FlipPhase.DEMO.name,
    val assigneeName: String = "",
    val assigneeRole: String = TeamRole.CONTRACTOR.name,
    val status: String = TaskStatus.TODO.name,
    val dueLabel: String = "",
    val estimatedCost: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MaterialItem(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val authorId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val category: String = "General",
    val quantity: Double = 1.0,
    val unit: String = "each",
    val status: String = MaterialStatus.NEEDED.name,
    val amazonPrice: Double = 0.0,
    val ebayPrice: Double = 0.0,
    val homeDepotPrice: Double = 0.0,
    val lowesPrice: Double = 0.0,
    val selectedRetailer: String = Retailer.ESTIMATE.name,
    val actualUnitCost: Double = 0.0,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun effectiveUnitPrice(): Double {
        if (actualUnitCost > 0.0) return actualUnitCost
        return when (Retailer.fromRaw(selectedRetailer)) {
            Retailer.AMAZON -> amazonPrice
            Retailer.EBAY -> ebayPrice
            Retailer.HOME_DEPOT -> homeDepotPrice
            Retailer.LOWES -> lowesPrice
            Retailer.ESTIMATE -> bestQuote()?.second ?: 0.0
        }
    }

    fun totalLineCost(): Double = quantity * effectiveUnitPrice()

    fun bestQuote(): Pair<Retailer, Double>? {
        val quotes = listOfNotNull(
            amazonPrice.takeIf { it > 0.0 }?.let { Retailer.AMAZON to it },
            ebayPrice.takeIf { it > 0.0 }?.let { Retailer.EBAY to it },
            homeDepotPrice.takeIf { it > 0.0 }?.let { Retailer.HOME_DEPOT to it },
            lowesPrice.takeIf { it > 0.0 }?.let { Retailer.LOWES to it }
        )
        return quotes.minByOrNull { it.second }
    }
}

@Keep
@IgnoreExtraProperties
data class ProjectPhoto(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val memberUids: List<String> = emptyList(),
    val caption: String = "",
    val phase: String = FlipPhase.DEMO.name,
    val tag: String = PhotoTag.PROGRESS.name,
    val imageBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FloorPlanRoom(
    val name: String = "",
    val roomType: String = "Living",
    val lengthFt: Double = 0.0,
    val widthFt: Double = 0.0,
    val sqft: Double = 0.0
)

@Keep
@IgnoreExtraProperties
data class FloorPlanScan(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val authorId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "Main Level",
    val ceilingHeightFt: Double = 9.0,
    val totalSqft: Double = 0.0,
    val perimeterFt: Double = 0.0,
    val wallSqft: Double = 0.0,
    val rooms: List<Map<String, Any>> = emptyList(),
    val blueprintBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedRooms(): List<FloorPlanRoom> = rooms.map { map ->
        FloorPlanRoom(
            name = (map["name"] as? String).orEmpty(),
            roomType = (map["roomType"] as? String) ?: "Room",
            lengthFt = (map["lengthFt"] as? Number)?.toDouble() ?: 0.0,
            widthFt = (map["widthFt"] as? Number)?.toDouble() ?: 0.0,
            sqft = (map["sqft"] as? Number)?.toDouble() ?: 0.0
        )
    }
}

enum class BillingPlanOption(val label: String) {
    FREE_TIER("Free (No Fee Active)"),
    SIGNUP_ONLY("One-Time Sign-Up Fee"),
    MONTHLY_PRO("Monthly Pro Subscription"),
    SIGNUP_PLUS_MONTHLY("Sign-Up + Monthly Pro");

    companion object {
        fun fromRaw(raw: String?): BillingPlanOption =
            entries.firstOrNull { it.name == raw } ?: FREE_TIER
    }
}

data class ContractorLicense(
    val licenseType: String = "General Contractor",
    val licenseNumber: String = "",
    val state: String = "",
    val expires: String = "",
    val insuredAmount: String = ""
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "licenseType" to licenseType.trim().take(60),
        "licenseNumber" to licenseNumber.trim().take(60),
        "state" to state.trim().uppercase().take(20),
        "expires" to expires.trim().take(30),
        "insuredAmount" to insuredAmount.trim().take(40)
    )
}

@Keep
@IgnoreExtraProperties
data class ContractorProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessName: String = "",
    val contactName: String = "",
    val phone: String = "",
    val email: String = "",
    val serviceArea: String = "",
    val yearsExperience: Long = 0L,
    val skills: List<String> = emptyList(),
    val licenses: List<Map<String, Any>> = emptyList(),
    val licenseDocBase64: String = "",
    val bio: String = "",
    val rateInfo: String = "",
    val published: Boolean = false,
    val billingPlanSelected: String = BillingPlanOption.FREE_TIER.name,
    val signUpFeePaid: Boolean = false,
    val subscriptionActive: Boolean = false,
    val lastBillingTxRef: String = "",
    val cashAppTag: String = "",
    val venmoHandle: String = "",
    val paypalMeHandle: String = "",
    val zelleContact: String = "",
    val customPaymentUrl: String = "",
    val acceptedPaymentMethods: List<String> = emptyList(),
    val companyLogoBase64: String = "",
    val brandColorHex: String = "#1A4B84",
    val brandedInvoicesEnabled: Boolean = false,
    val aiCustomerLandingPageHtml: String = "",
    val aiCustomerAssistantGreeting: String = "",
    val instagramHandle: String = "",
    val facebookPage: String = "",
    val tiktokHandle: String = "",
    val linkedinProfile: String = "",
    val socialAutoPostEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedLicenses(): List<ContractorLicense> = licenses.map { m ->
        ContractorLicense(
            licenseType = (m["licenseType"] as? String).orEmpty(),
            licenseNumber = (m["licenseNumber"] as? String).orEmpty(),
            state = (m["state"] as? String).orEmpty(),
            expires = (m["expires"] as? String).orEmpty(),
            insuredAmount = (m["insuredAmount"] as? String).orEmpty()
        )
    }

    fun planEnum(): BillingPlanOption = BillingPlanOption.fromRaw(billingPlanSelected)

    fun activePaymentLabels(): List<String> = buildList {
        if (cashAppTag.isNotBlank()) add("Cash App")
        if (venmoHandle.isNotBlank()) add("Venmo")
        if (paypalMeHandle.isNotBlank()) add("PayPal")
        if (zelleContact.isNotBlank()) add("Zelle")
        if (customPaymentUrl.isNotBlank()) add("Pay Link")
    }
}

@Keep
@IgnoreExtraProperties
data class MonetizationConfig(
    @DocumentId val id: String = "",
    val adminUids: List<String> = emptyList(),
    val signUpFeeEnabled: Boolean = false,
    val signUpFeeAmountUsd: Double = 49.0,
    val signUpFeeProductId: String = "fliptrack_contractor_signup_fee",
    val monthlySubscriptionEnabled: Boolean = false,
    val monthlySubscriptionAmountUsd: Double = 29.0,
    val monthlySubscriptionProductId: String = "fliptrack_contractor_monthly",
    val requirePaymentForProfilePublish: Boolean = true,
    val billingNotes: String = "",
    val updatedByEmail: String = "",
    val investorStarterEnabled: Boolean = true,
    val investorStarterMonthlyUsd: Double = 49.0,
    val investorStarterProductId: String = "fliptrack_investor_starter_monthly",
    val partnerCopilotEnabled: Boolean = true,
    val partnerCopilotMonthlyUsd: Double = 149.0,
    val partnerCopilotProductId: String = "fliptrack_partner_copilot_monthly",
    val managedPartnershipEnabled: Boolean = true,
    val managedSetupRetainerUsd: Double = 950.0,
    val managedRetainerProductId: String = "fliptrack_managed_retainer",
    val managedFeePercentOfRehab: Double = 10.0,
    val managedMonthlyOversightUsd: Double = 495.0,
    val managedProfitSplitPct: Double = 20.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class FinishCategory(val label: String) {
    PAINT("Paint Color"),
    FLOORING("Flooring"),
    CABINETRY("Cabinetry"),
    COUNTERTOP("Countertop"),
    FIXTURES("Plumbing Fixtures"),
    LIGHTING("Lighting"),
    TILE("Tile & Backplash"),
    APPLIANCES("Appliances"),
    EXTERIOR("Exterior & Trim");

    companion object {
        fun fromRaw(raw: String?): FinishCategory =
            entries.firstOrNull { it.name == raw } ?: PAINT
    }
}

@Keep
@IgnoreExtraProperties
data class FinishSpec(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val authorId: String = "",
    val memberUids: List<String> = emptyList(),
    val category: String = FinishCategory.PAINT.name,
    val room: String = "",
    val brand: String = "",
    val productName: String = "",
    val colorCode: String = "",
    val hexColor: String = "#EDEAE0",
    val sheenOrFinish: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): FinishCategory = FinishCategory.fromRaw(category)
}

enum class AiDesignType(val label: String) {
    LISTING_COPY("Listing Write-Up"),
    RENO_EXTERIOR("Exterior Renovation Preview"),
    RENO_INTERIOR("Interior Renovation Preview"),
    VIRTUAL_STAGE_ROOM("Virtual Room Staging"),
    VIRTUAL_STAGE_FLOORPLAN("Virtual Floor Plan Staging");

    companion object {
        fun fromRaw(raw: String?): AiDesignType =
            entries.firstOrNull { it.name == raw } ?: LISTING_COPY
    }
}

@Keep
@IgnoreExtraProperties
data class AiDesignResult(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val memberUids: List<String> = emptyList(),
    val designType: String = AiDesignType.LISTING_COPY.name,
    val title: String = "",
    val promptUsed: String = "",
    val generatedText: String = "",
    val inputImageBase64: String = "",
    val outputImageBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun typeEnum(): AiDesignType = AiDesignType.fromRaw(designType)
}

enum class ConditionTier(val label: String, val multiplier: Double) {
    COSMETIC("Cosmetic Refresh", 0.60),
    STANDARD_FLIP("Standard Rehab", 1.0),
    FULL_GUT("Full Gut Remodel", 1.55),
    COMMERCIAL_TI("Commercial / Hotel TI", 1.85);

    companion object {
        fun fromRaw(raw: String?): ConditionTier =
            entries.firstOrNull { it.name == raw } ?: STANDARD_FLIP
    }
}

data class EstimateLineItem(
    val id: String = "",
    val category: String = "General",
    val title: String = "",
    val materialCost: Double = 0.0,
    val proLaborCost: Double = 0.0,
    val diyDifficulty: String = "Weekend DIY",
    val useDiy: Boolean = false,
    val notes: String = ""
) {
    fun effectiveCost(): Double = if (useDiy) materialCost else materialCost + proLaborCost
    fun diySavings(): Double = proLaborCost

    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "id" to id.take(60),
        "category" to category.trim().take(60),
        "title" to title.trim().take(120),
        "materialCost" to materialCost.coerceAtLeast(0.0),
        "proLaborCost" to proLaborCost.coerceAtLeast(0.0),
        "diyDifficulty" to diyDifficulty.trim().take(40),
        "useDiy" to useDiy,
        "notes" to notes.trim().take(240)
    )
}

@Keep
@IgnoreExtraProperties
data class ProjectEstimate(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val authorId: String = "",
    val memberUids: List<String> = emptyList(),
    val title: String = "",
    val locationQuery: String = "",
    val regionMultiplier: Double = 1.0,
    val propertySector: String = PropertySector.RESIDENTIAL.name,
    val projectScale: String = ProjectScale.WHOLE_HOME.name,
    val sqft: Long = 1500L,
    val conditionTier: String = ConditionTier.STANDARD_FLIP.name,
    val aiObservedSummary: String = "",
    val sourcePhotoBase64: String = "",
    val items: List<Map<String, Any>> = emptyList(),
    val totalMaterialCost: Double = 0.0,
    val totalProLaborCost: Double = 0.0,
    val totalSelectedCost: Double = 0.0,
    val estimatedWeeks: Long = 6L,
    val estimatedArvUplift: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedItems(): List<EstimateLineItem> = items.mapIndexed { idx, m ->
        EstimateLineItem(
            id = (m["id"] as? String).orEmpty().ifBlank { "item_$idx" },
            category = (m["category"] as? String) ?: "General",
            title = (m["title"] as? String).orEmpty(),
            materialCost = (m["materialCost"] as? Number)?.toDouble() ?: 0.0,
            proLaborCost = (m["proLaborCost"] as? Number)?.toDouble() ?: 0.0,
            diyDifficulty = (m["diyDifficulty"] as? String) ?: "Weekend DIY",
            useDiy = (m["useDiy"] as? Boolean) ?: false,
            notes = (m["notes"] as? String).orEmpty()
        )
    }
}

enum class ExpenseCategory(val label: String, val isRehabCategory: Boolean) {
    MATERIALS("Materials", true),
    LABOR("Contractor Labor", true),
    PERMITS("Permits & Inspections", true),
    CLOSING("Closing & Title", false),
    HOLDING("Holding / Utilities", false),
    FINANCING("Financing & Interest", false),
    MANAGEMENT_FEE("Mgmt / Partner Fee", false),
    OTHER("Other", true);

    companion object {
        fun fromRaw(raw: String?): ExpenseCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

@Keep
@IgnoreExtraProperties
data class AccountingExpense(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val authorId: String = "",
    val memberUids: List<String> = emptyList(),
    val title: String = "",
    val vendor: String = "",
    val category: String = ExpenseCategory.MATERIALS.name,
    val amount: Double = 0.0,
    val dateLabel: String = "",
    val paymentMethod: String = "Card",
    val taxDeductible: Boolean = true,
    val paid: Boolean = true,
    val receiptBase64: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): ExpenseCategory = ExpenseCategory.fromRaw(category)
}

enum class PartnerTier(
    val label: String,
    val badge: String,
    val summary: String
) {
    FREE_PREVIEW("Explorer (Free)", "Free", "Portfolio workspaces, 70% Rule & basic tracking"),
    STARTER_ACADEMY("Beginner Investor Academy", "Starter", "Step-by-step Purchase-to-Finance workflow + AI Video Tutorials"),
    COPILOT_PARTNER("Partner Co-Pilot Pro", "Co-Pilot", "AI Photo & Location Estimator, Virtual Staging & Unlimited Projects"),
    MANAGED_VIP("Turnkey Managed Flip", "Managed VIP", "We take the wheel: dedicated underwriting, crew & exit management");

    companion object {
        fun fromRaw(raw: String?): PartnerTier =
            entries.firstOrNull { it.name == raw } ?: FREE_PREVIEW
    }
}

enum class ManagedFeeModel(val label: String, val detail: String) {
    PERCENT_REHAB_10("10% of Rehab Budget", "Full GC vetting, draw audits & timeline control ($2,500 min)"),
    MONTHLY_495("$495 / mo Oversight", "Dedicated project manager, weekly site verification & accounting"),
    JV_SPLIT_20("20% Net Profit JV Split", "Aligned partnership structure — zero monthly oversight retainer");

    companion object {
        fun fromRaw(raw: String?): ManagedFeeModel =
            entries.firstOrNull { it.name == raw } ?: PERCENT_REHAB_10
    }
}

@Keep
@IgnoreExtraProperties
data class PartnerMembership(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tier: String = PartnerTier.FREE_PREVIEW.name,
    val referralCode: String = "",
    val referredByCode: String = "",
    val partnershipLinkUsed: String = "",
    val completedJourneySteps: List<String> = emptyList(),
    val completedLessonIds: List<String> = emptyList(),
    val active: Boolean = true,
    val playPurchaseToken: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun tierEnum(): PartnerTier = PartnerTier.fromRaw(tier)
}

@Keep
@IgnoreExtraProperties
data class ManagedProjectRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val projectId: String = "",
    val projectTitle: String = "",
    val propertyAddress: String = "",
    val location: String = "",
    val rehabBudget: Double = 0.0,
    val estimatedMgmtFeeUsd: Double = 2500.0,
    val setupRetainerUsd: Double = 950.0,
    val feeModel: String = ManagedFeeModel.PERCENT_REHAB_10.name,
    val partnershipCode: String = "",
    val contactPhone: String = "",
    val contactEmail: String = "",
    val notes: String = "",
    val retainerPaid: Boolean = false,
    val billingTxRef: String = "",
    val status: String = "SUBMITTED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun feeModelEnum(): ManagedFeeModel = ManagedFeeModel.fromRaw(feeModel)
}

object ContractorAndFinishPresets {
    val tradeSkills = listOf(
        "General Contracting",
        "Kitchen Remodel",
        "Bath & Tile",
        "Electrical",
        "Plumbing",
        "HVAC",
        "Framing & Carpentry",
        "Drywall & Texture",
        "Interior/Exterior Paint",
        "Flooring & LVP",
        "Roofing & Siding",
        "Windows & Doors",
        "Concrete & Masonry",
        "Landscaping",
        "Commercial TI & Hospitality"
    )

    data class PaintPreset(
        val brand: String,
        val name: String,
        val code: String,
        val hex: String,
        val defaultSheen: String
    )

    val popularFlipPaints = listOf(
        PaintPreset("Sherwin-Williams", "Alabaster", "SW 7008", "#EDEAE0", "Eggshell"),
        PaintPreset("Sherwin-Williams", "Agreeable Gray", "SW 7029", "#D1CBC1", "Eggshell"),
        PaintPreset("Benjamin Moore", "White Dove", "OC-17", "#F0EDE1", "Satin"),
        PaintPreset("Sherwin-Williams", "Pure White", "SW 7005", "#F3F2EB", "Semi-Gloss"),
        PaintPreset("Sherwin-Williams", "Iron Ore", "SW 7069", "#434341", "Satin"),
        PaintPreset("Sherwin-Williams", "Urbane Bronze", "SW 7048", "#54504A", "Satin"),
        PaintPreset("Benjamin Moore", "Hale Navy", "HC-154", "#3E4A59", "Satin"),
        PaintPreset("Sherwin-Williams", "Evergreen Fog", "SW 9130", "#95978A", "Eggshell")
    )
}

@Keep
@IgnoreExtraProperties
data class ContractorCustomer(
    @DocumentId val id: String = "",
    val contractorUid: String = "",
    val fullName: String = "",
    val companyName: String = "",
    val phone: String = "",
    val email: String = "",
    val propertyAddress: String = "",
    val cityStateZip: String = "",
    val projectSector: String = PropertySector.RESIDENTIAL.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun sectorEnum(): PropertySector = PropertySector.fromRaw(projectSector)
}

data class ContractorLineItem(
    val id: String = "",
    val category: String = "Labor & Materials",
    val description: String = "",
    val quantity: Double = 1.0,
    val unit: String = "job",
    val unitPrice: Double = 0.0,
    val isLabor: Boolean = false
) {
    fun lineTotal(): Double = quantity.coerceAtLeast(0.0) * unitPrice.coerceAtLeast(0.0)

    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "id" to id.take(60),
        "category" to category.trim().take(60).ifBlank { "Scope" },
        "description" to description.trim().take(180),
        "quantity" to quantity.coerceAtLeast(0.01),
        "unit" to unit.trim().take(24).ifBlank { "job" },
        "unitPrice" to unitPrice.coerceAtLeast(0.0),
        "isLabor" to isLabor
    )
}

enum class ContractorEstimateStatus(val label: String) {
    DRAFT("Draft"),
    SENT("Sent"),
    APPROVED("Approved"),
    CONVERTED("Invoiced");

    companion object {
        fun fromRaw(raw: String?): ContractorEstimateStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

@Keep
@IgnoreExtraProperties
data class ContractorEstimate(
    @DocumentId val id: String = "",
    val contractorUid: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val customerEmail: String = "",
    val propertyAddress: String = "",
    val title: String = "",
    val propertySector: String = PropertySector.RESIDENTIAL.name,
    val items: List<Map<String, Any>> = emptyList(),
    val subtotal: Double = 0.0,
    val taxPct: Double = 0.0,
    val taxAmount: Double = 0.0,
    val discountUsd: Double = 0.0,
    val totalAmount: Double = 0.0,
    val validUntilLabel: String = "",
    val notes: String = "",
    val status: String = ContractorEstimateStatus.DRAFT.name,
    val convertedInvoiceId: String = "",
    val companyLogoBase64: String = "",
    val brandColorHex: String = "#1A4B84",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedItems(): List<ContractorLineItem> = items.mapIndexed { idx, m ->
        ContractorLineItem(
            id = (m["id"] as? String).orEmpty().ifBlank { "line_$idx" },
            category = (m["category"] as? String) ?: "Scope",
            description = (m["description"] as? String).orEmpty(),
            quantity = (m["quantity"] as? Number)?.toDouble() ?: 1.0,
            unit = (m["unit"] as? String) ?: "job",
            unitPrice = (m["unitPrice"] as? Number)?.toDouble() ?: 0.0,
            isLabor = (m["isLabor"] as? Boolean) ?: false
        )
    }

    fun statusEnum(): ContractorEstimateStatus = ContractorEstimateStatus.fromRaw(status)
    fun sectorEnum(): PropertySector = PropertySector.fromRaw(propertySector)
}

enum class InvoiceStatus(val label: String) {
    UNPAID("Unpaid"),
    PARTIAL("Partial"),
    PAID("Paid"),
    VOID("Void");

    companion object {
        fun fromRaw(raw: String?): InvoiceStatus =
            entries.firstOrNull { it.name == raw } ?: UNPAID
    }
}

@Keep
@IgnoreExtraProperties
data class ContractorInvoice(
    @DocumentId val id: String = "",
    val contractorUid: String = "",
    val invoiceNumber: String = "",
    val sourceEstimateId: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val customerEmail: String = "",
    val propertyAddress: String = "",
    val title: String = "",
    val propertySector: String = PropertySector.RESIDENTIAL.name,
    val items: List<Map<String, Any>> = emptyList(),
    val subtotal: Double = 0.0,
    val taxPct: Double = 0.0,
    val taxAmount: Double = 0.0,
    val discountUsd: Double = 0.0,
    val totalAmount: Double = 0.0,
    val amountPaid: Double = 0.0,
    val balanceDue: Double = 0.0,
    val dueDateLabel: String = "",
    val notes: String = "",
    val status: String = InvoiceStatus.UNPAID.name,
    val cashAppTag: String = "",
    val venmoHandle: String = "",
    val paypalMeHandle: String = "",
    val zelleContact: String = "",
    val customPaymentUrl: String = "",
    val paymentNote: String = "",
    val companyLogoBase64: String = "",
    val brandColorHex: String = "#1A4B84",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedItems(): List<ContractorLineItem> = items.mapIndexed { idx, m ->
        ContractorLineItem(
            id = (m["id"] as? String).orEmpty().ifBlank { "line_$idx" },
            category = (m["category"] as? String) ?: "Scope",
            description = (m["description"] as? String).orEmpty(),
            quantity = (m["quantity"] as? Number)?.toDouble() ?: 1.0,
            unit = (m["unit"] as? String) ?: "job",
            unitPrice = (m["unitPrice"] as? Number)?.toDouble() ?: 0.0,
            isLabor = (m["isLabor"] as? Boolean) ?: false
        )
    }

    fun statusEnum(): InvoiceStatus = InvoiceStatus.fromRaw(status)
    fun sectorEnum(): PropertySector = PropertySector.fromRaw(propertySector)
}

object ContractorPaymentHelper {
    fun buildCashAppUrl(tag: String, amountUsd: Double): String {
        val clean = tag.trim().removePrefix("https://cash.app/").removePrefix("$").removePrefix("@").trim()
        if (clean.isBlank()) return ""
        return if (amountUsd > 0.0) {
            "https://cash.app/$$clean/${String.format(java.util.Locale.US, "%.2f", amountUsd)}"
        } else {
            "https://cash.app/$$clean"
        }
    }

    fun buildVenmoUrl(handle: String, amountUsd: Double, note: String): String {
        val clean = handle.trim().removePrefix("https://venmo.com/").removePrefix("u/").removePrefix("@").trim()
        if (clean.isBlank()) return ""
        val encodedNote = android.net.Uri.encode(note.ifBlank { "Project Buddy Invoice Payment" })
        return if (amountUsd > 0.0) {
            "https://venmo.com/$clean?txn=pay&amount=${String.format(java.util.Locale.US, "%.2f", amountUsd)}&note=$encodedNote"
        } else {
            "https://venmo.com/$clean"
        }
    }

    fun buildPayPalUrl(handle: String, amountUsd: Double): String {
        val clean = handle.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .removePrefix("paypal.me/")
            .removePrefix("paypal.com/paypalme/")
            .removePrefix("@")
            .trim('/')
        if (clean.isBlank()) return ""
        return if (amountUsd > 0.0) {
            "https://paypal.me/$clean/${String.format(java.util.Locale.US, "%.2f", amountUsd)}"
        } else {
            "https://paypal.me/$clean"
        }
    }

    fun buildNormalizedCustomUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return ""
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "https://$trimmed"
    }

    fun formatUsd(amount: Double): String =
        String.format(java.util.Locale.US, "$%,.2f", amount)
}

@Keep
@IgnoreExtraProperties
data class ContractorGig(
    @DocumentId val id: String = "",
    val posterUid: String = "",
    val posterName: String = "",
    val title: String = "",
    val description: String = "",
    val propertyAddress: String = "",
    val budgetUsd: Double = 0.0,
    val sector: String = PropertySector.RESIDENTIAL.name,
    val status: String = "PENDING_APPROVAL", // PENDING_APPROVAL, APPROVED_BID_BOARD, AWARDED, COMPLETED
    val photoBase64: String = "",
    val aiUpsellSuggestions: String = "",
    val aiRecommendedApproach: String = "",
    val approvedByManagerEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RetailerAccountLink(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val retailerName: String = "Home Depot Pro", // Home Depot Pro, Lowe's Pro
    val accountNumber: String = "",
    val loginEmail: String = "",
    val apiAccessToken: String = "",
    val connected: Boolean = true,
    val kickbackPercent: Double = 3.5,
    val totalOrdersCount: Long = 0L,
    val totalVolumeOrderedUsd: Double = 0.0,
    val totalCommissionEarnedUsd: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminKickbackRecord(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val retailerName: String = "",
    val orderNumber: String = "",
    val customerOrProjectName: String = "",
    val orderAmountUsd: Double = 0.0,
    val commissionPercent: Double = 3.5,
    val commissionEarnedUsd: Double = 0.0,
    val payoutStatus: String = "PENDING", // PENDING, PAID_OUT
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)


