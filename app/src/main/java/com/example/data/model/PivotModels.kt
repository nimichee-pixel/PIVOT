package com.example.data.model

import androidx.annotation.Keep

enum class PivotOrderStatus(val label: String) {
    PENDING("Awaiting Photos"),
    IN_PROGRESS("Drafting Valuation"),
    COMPLETED("Ready for Review"),
    AUTO_SUBMITTED("Auto-Submitted"),
    APPROVED("Submitted");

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
    val fee: Double,
    val dueDate: String,
    val status: String,
    val inspectorName: String,
    val checklistItems: List<PivotChecklistItem>,
    val photos: List<PivotPhotoItem>,
    val payoutStatus: String = "Pending"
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
data class KaviLogEntry(
    val id: String,
    val timestamp: String,
    val actionType: String,
    val description: String,
    val requiresManualSignOff: Boolean = false
)
