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
