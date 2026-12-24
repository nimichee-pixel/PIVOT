package com.example.data.model

import androidx.annotation.Keep

enum class PivotOrderStatus(val label: String) {
    PENDING("Awaiting Photos"),
    IN_PROGRESS("Drafting Report"),
    COMPLETED("Ready for Review"),
    AUTO_SUBMITTED("Auto-Submitted"),
    APPROVED("Submitted"),
    QC_REVIEW("Post-Submit QC"),
    QC_AUTO_FIXED("QC Fixed & Resubmitted");

    companion object {
        fun fromRaw(raw: String?): PivotOrderStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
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
    val realtorEmail: String = "nina@reosbpo.com",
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
    val autoAcceptEnabled: Boolean = true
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
    val payoutBalance: Double = 0.0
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
    val notes: String
)

@Keep
data class VendorCredential(
    val id: String,
    val vendorName: String,
    val portalUrl: String,
    val username: String,
    val maskedPass: String,
    val isConnected: Boolean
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
