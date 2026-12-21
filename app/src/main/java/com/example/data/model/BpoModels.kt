package com.example.data.model

import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.Timestamp
import androidx.annotation.Keep

enum class BpoPortal(val displayName: String, val loginUrl: String) {
    GROUNDWORKS("GroundWorks", "https://portal.groundworks-id.com"),
    CLASS_VALUATION("Class Valuation", "https://portal.classvaluation.com"),
    CLEAR_CAPITAL("Clear Capital", "https://www.clearcapital.com/portal");

    companion object {
        fun fromRaw(raw: String?): BpoPortal =
            entries.firstOrNull { it.name == raw } ?: GROUNDWORKS
    }
}

enum class PropertyCategory(val label: String) {
    RESIDENTIAL("Residential BPO & Inspection"),
    COMMERCIAL("Commercial BPO & Valuation");

    companion object {
        fun fromRaw(raw: String?): PropertyCategory =
            entries.firstOrNull { it.name == raw } ?: RESIDENTIAL
    }
}

enum class BpoJobStatus(val label: String) {
    WATCHING("24/7 Portal Watching"),
    ACCEPTED("Accepted Automatically"),
    ASSIGNED_TO_RUNNER("Assigned to Runner"),
    INSPECTION_COMPLETED("Inspection Completed"),
    AI_VERIFIED("Gemini AI Verified"),
    QC_AUTO_FIXED("AI QC Auto-Fixed"),
    SUBMITTED("Submitted to Portal");

    companion object {
        fun fromRaw(raw: String?): BpoJobStatus =
            entries.firstOrNull { it.name == raw } ?: WATCHING
    }
}

enum class InspectionPhotoCategory(val label: String) {
    EXTERIOR_FRONT("Exterior Front & Approach"),
    EXTERIOR_REAR("Exterior Rear & Yard"),
    STREET_SCENE("Street Scene & Neighborhood"),
    ADDRESS_NUMBERS("House / Unit Address Numbers"),
    INTERIOR("Interior Rooms & Condition");
}

@Keep
@IgnoreExtraProperties
data class TenantProfile(
    @DocumentId val id: String = "",
    val tenantId: String = "",
    val brokerageName: String = "",
    val ownerEmail: String = "",
    val coveredStates: List<String> = listOf("MD", "VA", "DC"),
    val coveredZips: List<String> = listOf("20901", "20910", "21201"),
    val groundWorksUser: String = "",
    val groundWorksPass: String = "",
    val classValuationUser: String = "",
    val classValuationPass: String = "",
    val clearCapitalUser: String = "",
    val clearCapitalPass: String = "",
    val stripeSubscriptionStatus: String = "ACTIVE_TIER_1",
    val monthlyJobLimit: Int = 250,
    val currentJobsCount: Int = 38,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BpoJob(
    @DocumentId val id: String = "",
    val tenantId: String = "tenant_default",
    val portalName: String = BpoPortal.GROUNDWORKS.name,
    val propertyCategory: String = PropertyCategory.RESIDENTIAL.name,
    val propertyAddress: String = "1234 Maplewood Dr",
    val city: String = "Silver Spring",
    val state: String = "MD",
    val zipCode: String = "20901",
    val fee: Double = 75.0,
    val inspectionType: String = "Exterior Drive-By BPO & Occupancy",
    val status: String = BpoJobStatus.WATCHING.name,
    val runnerId: String = "",
    val runnerName: String = "Marcus Vance (Local Runner)",
    val latestTwoFactorCode: String = "849201",
    val autoAcceptEnabled: Boolean = true,
    val estimatedValue: Double = 425000.0,
    val generatedReportText: String = "",
    val qcIssuesDetected: String = "None. All comp adjustments and photo sharpness verified.",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val scheduledDate: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RunnerAssignment(
    @DocumentId val id: String = "",
    val tenantId: String = "tenant_default",
    val runnerName: String = "Marcus Vance",
    val runnerPhone: String = "(301) 555-0192",
    val assignedState: String = "MD",
    val assignedZips: List<String> = listOf("20901", "20910", "20902"),
    val activeOrdersCount: Int = 3,
    val payoutBalanceTotal: Double = 420.0,
    val isAvailable: Boolean = true
)

@Keep
@IgnoreExtraProperties
data class InspectionPhotoItem(
    @DocumentId val id: String = "",
    val jobId: String = "",
    val category: String = InspectionPhotoCategory.EXTERIOR_FRONT.name,
    val photoUrl: String = "",
    val isAiPassed: Boolean = false,
    val aiScore: Int = 0,
    val aiFeedback: String = "Pending capture and Gemini AI analysis",
    @ServerTimestamp val capturedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TwilioSmsLog(
    @DocumentId val id: String = "",
    val tenantId: String = "tenant_default",
    val recipientPhone: String = "",
    val messageText: String = "",
    val status: String = "SENT_SUCCESS",
    @ServerTimestamp val sentAt: Timestamp? = null
)
