package com.example.data.model

import androidx.annotation.Keep

enum class PivotOrderStatus(val label: String) {
    PENDING("Awaiting Photos"),
    IN_PROGRESS("Drafting Report"),
    COMPLETED("Ready for Review"),
    AUTO_SUBMITTED("Auto-Submitted"),
    APPROVED("Submitted"),
    QC_REVIEW("Post-Submit QC"),
    QC_AUTO_FIXED("QC Fixed & Resubmitted"),
    CANCELED("Canceled");

    companion object {
        fun fromRaw(raw: String?): PivotOrderStatus = when (raw?.lowercase()) {
            "accepted" -> PENDING
            "runner_dispatched" -> PENDING
            "photos_received" -> IN_PROGRESS
            "ai_drafted" -> COMPLETED
            "portal_draft_saved" -> COMPLETED
            "submitted" -> APPROVED
            "canceled", "cancelled" -> CANCELED
            else -> entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
        }

        fun toServerStatus(local: String): String = when (local) {
            PENDING.name -> "accepted"
            IN_PROGRESS.name -> "photos_received"
            COMPLETED.name -> "ai_drafted"
            QC_REVIEW.name -> "portal_draft_saved"
            AUTO_SUBMITTED.name, APPROVED.name, QC_AUTO_FIXED.name -> "submitted"
            CANCELED.name -> "canceled"
            else -> "accepted"
        }
    }
}

@Keep
data class PivotOrder(
    val id: String,
    val address: String,
    val clientLender: String,
    val inspectionType: String,
    val reportType: String = "BPO",
    val fee: Double,
    val dueDate: String,
    val status: String,
    val inspectorName: String,
    val realtorEmail: String = "",
    val mlsNumber: String = "",
    val mlsDataSummary: String = "",
    val generatedReportText: String = "",
    val qcFindingsText: String = "",
    val submissionCount: Int = 0,
    val checklistItems: List<PivotChecklistItem>,
    val photos: List<PivotPhotoItem>,
    val payoutStatus: String = "Pending",
    val propertyCategory: String = "Residential",
    val estimatedValue: Double = 0.0,
    val autoAcceptEnabled: Boolean = true,
    val zipCode: String = "",
    val portalName: String = "",
    val portalOrderId: String = "",
    val assignedRunnerId: String = "",
    val accessNotes: String = "",
    val serverStatus: String = ""
)

@Keep
data class PivotRunnerProfile(
    val id: String,
    val name: String,
    val email: String,
    val phone: String = "",
    val state: String = "",
    val coveredZips: List<String> = emptyList(),
    val completedCount: Int = 0,
    val payoutBalance: Double = 0.0,
    val ratePerOrder: Double = 0.0,
    val routeToken: String = "",
    val isActive: Boolean = true
)

@Keep
data class PivotChecklistItem(
    val id: String,
    val category: String,
    val isCompleted: Boolean,
    val notes: String = ""
)

@Keep
data class PivotPhotoItem(
    val id: String,
    val category: String,
    val photoUrl: String,
    val notes: String,
    val slotKey: String = "exterior_front",
    val visionCheckSummary: String = ""
)

@Keep
data class VendorCredential(
    val id: String,
    val vendorName: String,
    val portalUrl: String,
    val username: String,
    val maskedPass: String,
    val isConnected: Boolean,
    val minFee: Double = 0.0,
    val zipFilters: List<String> = emptyList()
)

@Keep
data class MlsAccessCredential(
    val boardName: String = "",
    val resoEndpointUrl: String = "",
    val bearerToken: String = "",
    val lastSyncedStatus: String = ""
) {
    val isConfigured: Boolean
        get() = resoEndpointUrl.isNotBlank() && bearerToken.isNotBlank()

    val maskedToken: String
        get() = when {
            bearerToken.isBlank() -> "Not Set"
            bearerToken.length <= 6 -> "••••••"
            else -> "••••••${bearerToken.takeLast(4)}"
        }
}

@Keep
data class OperationsLogEntry(
    val id: String,
    val timestamp: String,
    val actionType: String,
    val description: String,
    val requiresManualSignOff: Boolean = false
)

@Keep
data class PivotInvite(
    val id: String,
    val email: String,
    val role: String,
    val status: String,
    val createdAt: String = ""
)

@Keep
data class PivotRouteStop(
    val stopNumber: Int,
    val orderId: String,
    val address: String,
    val zipCode: String,
    val dueDate: String,
    val googleMapsUrl: String,
    val appleMapsUrl: String
)

@Keep
data class PivotLoginResult(
    val email: String,
    val role: String, // "admin", "realtor", "photo_runner"
    val tenantId: String,
    val displayName: String,
    val routeToken: String = "",
    val boardUrl: String = ""
)

@Keep
data class PivotPlanTier(
    val id: String,
    val name: String,
    val monthlyPrice: Int,
    val orderRangeLabel: String,
    val maxOrders: Int,
    val benefits: List<String>,
    val orderMin: Int? = null,
    val orderMax: Int? = null
)

@Keep
data class PayPerOrderPlan(
    val bpoRate: Int = 8,
    val pcrRate: Int = 3,
    val lockDays: Int = 30,
    val benefits: List<String> = listOf(
        "No monthly subscription required",
        "Flat rate per interior/exterior BPO and PCR order",
        "Full order routing, photo capture & vendor vault access",
        "Locked in for 30 days once selected"
    )
)

fun defaultPivotPlanTiers(): List<PivotPlanTier> = listOf(
    PivotPlanTier(
        id = "starter_79",
        name = "Starter",
        monthlyPrice = 79,
        orderRangeLabel = "Up to 50 orders/mo",
        maxOrders = 50,
        benefits = listOf(
            "Automated vendor portal watching & order routing",
            "In-app Photo App & GPS route optimization",
            "Secure Credential Vault & MLS ID integration",
            "Choice of Review First or Auto BPO Processing",
            "Auto-adjusts up if you exceed 50 orders"
        ),
        orderMin = 1,
        orderMax = 50
    ),
    PivotPlanTier(
        id = "prime_149",
        name = "Prime",
        monthlyPrice = 149,
        orderRangeLabel = "51–100 orders/mo",
        maxOrders = 100,
        benefits = listOf(
            "Everything in Starter",
            "Priority order routing across multiple ZIP territories",
            "Automated BPO & PCR preparation with QC checks",
            "Post-submission QC monitoring & resubmission handling",
            "Auto-adjusts up on busy months or down on slow months"
        ),
        orderMin = 51,
        orderMax = 100
    ),
    PivotPlanTier(
        id = "pro_219",
        name = "Pro",
        monthlyPrice = 219,
        orderRangeLabel = "101–175 orders/mo",
        maxOrders = 175,
        benefits = listOf(
            "Everything in Prime",
            "High-volume order queue & faster turnaround tracking",
            "Multi-vendor rules (GroundWorks, Class Valuation & more)",
            "Photo runner dispatch & territory assignments",
            "Auto-adjusts up on busy months or down on slow months"
        ),
        orderMin = 101,
        orderMax = 175
    ),
    PivotPlanTier(
        id = "executive_350",
        name = "Executive",
        monthlyPrice = 350,
        orderRangeLabel = "176–300 orders/mo",
        maxOrders = 300,
        benefits = listOf(
            "Everything in Pro",
            "Brokerage-scale team & multi-agent order capacity",
            "Dedicated operations support & priority QC review",
            "Comprehensive valuation order history & reporting",
            "Flexible tier adjustment during slower months"
        ),
        orderMin = 176,
        orderMax = 300
    )
)
