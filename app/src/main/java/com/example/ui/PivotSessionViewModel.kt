package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.MlsAccessCredential
import com.example.data.model.OperationsLogEntry
import com.example.data.model.PivotChecklistItem
import com.example.data.model.PivotOrder
import com.example.data.model.PivotOrderStatus
import com.example.data.model.PivotPhotoItem
import com.example.data.model.PivotRunnerProfile
import com.example.data.model.VendorCredential
import com.example.data.remote.MlsAndAddressClient
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "PivotAgentVM"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class PivotSessionState(
    val orders: List<PivotOrder> = defaultPivotOrders(),
    val vendorCredentials: List<VendorCredential> = defaultVendorCredentials(),
    val mlsCredential: MlsAccessCredential = MlsAccessCredential(),
    val submissionPreference: String = "review", // "review" or "auto"
    val autoEnrollVendors: Boolean = true,
    val autoAcceptOrders: Boolean = true,
    val minFeeFilter: String = "65",
    val maxRadiusFilter: String = "25",
    val runners: List<PivotRunnerProfile> = defaultPivotRunners(),
    val compRealtors: List<Pair<String, String>> = listOf(
        Pair("Nina", "nina@reosbpo.com"),
        Pair("Sarah Jenkins", "sarah@jenkinsrealty.com")
    ),
    val activityLogs: List<OperationsLogEntry> = defaultActivityLogs(),
    val agentBusyOrderId: String? = null,
    val agentBusyAction: String? = null,
    val agentStreamingText: String = "",
    val agentErrorMessage: String? = null,
    val agentStatusMessage: String? = null
)

class PivotSessionViewModel(
    private val mlsClient: MlsAndAddressClient = MlsAndAddressClient()
) : ViewModel() {

    private val _state = MutableStateFlow(PivotSessionState())
    val state: StateFlow<PivotSessionState> = _state.asStateFlow()

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun streamWithFallback(
        prompt: String,
        onChunk: (String) -> Unit
    ): String {
        suspend fun runStream(model: GenerativeModel): String {
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            return buffer.toString()
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { runStream(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { runStream(fallbackModel) }
    }

    private fun nowLabel(): String =
        SimpleDateFormat("h:mm a", Locale.US).format(Date())

    private fun prependLog(actionType: String, description: String, requiresSignOff: Boolean = false) {
        val entry = OperationsLogEntry(
            id = "op_${System.currentTimeMillis() % 100000}",
            timestamp = nowLabel(),
            actionType = actionType,
            description = description,
            requiresManualSignOff = requiresSignOff
        )
        _state.value = _state.value.copy(
            activityLogs = listOf(entry) + _state.value.activityLogs
        )
    }

    private fun updateOrderById(orderId: String, transform: (PivotOrder) -> PivotOrder) {
        _state.value = _state.value.copy(
            orders = _state.value.orders.map { if (it.id == orderId) transform(it) else it }
        )
    }

    fun clearAgentMessages() {
        _state.value = _state.value.copy(agentErrorMessage = null, agentStatusMessage = null)
    }

    fun setSubmissionPreference(pref: String) {
        _state.value = _state.value.copy(submissionPreference = pref)
        val label = if (pref == "auto") "Auto BPO Processing (Direct Auto-Submit)" else "Review First Before Submitting"
        prependLog("Processing Preference", "Realtor updated workflow preference to $label.")
    }

    fun setAutoEnroll(enabled: Boolean) {
        _state.value = _state.value.copy(autoEnrollVendors = enabled)
    }

    fun setAutoAccept(enabled: Boolean) {
        _state.value = _state.value.copy(autoAcceptOrders = enabled)
    }

    fun setMinFeeFilter(value: String) {
        _state.value = _state.value.copy(minFeeFilter = value)
    }

    fun setMaxRadiusFilter(value: String) {
        _state.value = _state.value.copy(maxRadiusFilter = value)
    }

    fun addVendorCredential(name: String, url: String, username: String) {
        val vc = VendorCredential(
            id = "vc_${System.currentTimeMillis() % 100000}",
            vendorName = name.trim(),
            portalUrl = url.trim(),
            username = username.trim(),
            maskedPass = "••••••••",
            isConnected = true
        )
        _state.value = _state.value.copy(vendorCredentials = _state.value.vendorCredentials + vc)
        prependLog("Vendor Vault", "Realtor saved credentials for ${vc.vendorName}.")
    }

    fun saveMlsCredential(boardName: String, endpointUrl: String, bearerToken: String) {
        val updated = MlsAccessCredential(
            boardName = boardName.trim().ifBlank { "RESO Web API MLS" },
            resoEndpointUrl = endpointUrl.trim(),
            bearerToken = bearerToken.trim(),
            lastSyncedStatus = "Credentials saved in vault"
        )
        _state.value = _state.value.copy(mlsCredential = updated)
        prependLog("MLS Vault", "Realtor loaded MLS access credentials (${updated.boardName}).")
    }

    fun inviteRunner(
        name: String,
        email: String,
        phone: String = "",
        state: String = "",
        coveredZips: List<String> = emptyList()
    ) {
        val profile = PivotRunnerProfile(
            id = "run_${System.currentTimeMillis() % 100000}",
            name = name.trim(),
            email = email.trim(),
            phone = phone.trim(),
            state = state.trim().uppercase(),
            coveredZips = coveredZips.map { it.trim() }.filter { it.isNotBlank() }
        )
        _state.value = _state.value.copy(runners = _state.value.runners + profile)
        prependLog("Runner Invite", "Invite credentials created for photo runner ${profile.name} (${profile.email}).")
    }

    fun createOrder(
        address: String,
        clientLender: String,
        reportType: String,
        propertyCategory: String,
        fee: Double,
        estimatedValue: Double,
        mlsNumber: String
    ) {
        val cleanType = if (reportType.equals("PCR", ignoreCase = true)) "PCR" else "BPO"
        val cleanCategory = if (propertyCategory.equals("Commercial", ignoreCase = true)) "Commercial" else "Residential"
        val newOrder = PivotOrder(
            id = "ord_${System.currentTimeMillis() % 100000}",
            address = address.trim(),
            clientLender = clientLender.trim().ifBlank { "GroundWorks Valuation" },
            inspectionType = "$cleanCategory $cleanType Inspection",
            reportType = cleanType,
            fee = fee.coerceAtLeast(0.0),
            dueDate = "Pending Schedule",
            status = PivotOrderStatus.PENDING.name,
            inspectorName = "Nina",
            mlsNumber = mlsNumber.trim(),
            checklistItems = listOf(
                PivotChecklistItem("chk_1", "Exterior Front & Approach", false),
                PivotChecklistItem("chk_2", "Roof & Foundation", false),
                PivotChecklistItem("chk_3", "Interior Kitchen & Baths", false),
                PivotChecklistItem("chk_4", "Neighborhood / Street Scene", false),
                PivotChecklistItem("chk_5", "Repairs Needed / Deferred Maintenance", false)
            ),
            photos = emptyList(),
            payoutStatus = "Pending Inspection",
            propertyCategory = cleanCategory,
            estimatedValue = estimatedValue.coerceAtLeast(0.0),
            autoAcceptEnabled = _state.value.autoAcceptOrders
        )
        _state.value = _state.value.copy(orders = listOf(newOrder) + _state.value.orders)
        prependLog("New Order", "Created $cleanCategory $cleanType order for ${newOrder.address} (${newOrder.clientLender}, $${newOrder.fee.toInt()}).")
    }

    fun toggleOrderAutoAccept(orderId: String) {
        val order = _state.value.orders.firstOrNull { it.id == orderId } ?: return
        val next = !order.autoAcceptEnabled
        updateOrderById(orderId) { it.copy(autoAcceptEnabled = next) }
        prependLog("Auto-Accept", "${if (next) "Enabled" else "Disabled"} auto-accept for ${order.address}.")
    }

    fun addCompRealtor(name: String, email: String) {
        _state.value = _state.value.copy(compRealtors = _state.value.compRealtors + Pair(name.trim(), email.trim()))
        prependLog("Realtor Account", "Provisioned active Pro account for ${name.trim()} (${email.trim()}).")
    }

    fun updateOrderFromField(updatedOrder: PivotOrder, completedPhotos: Boolean) {
        val currentPref = _state.value.submissionPreference
        val finalOrder = if (completedPhotos) {
            val status = PivotOrderStatus.IN_PROGRESS.name
            val payout = if (currentPref == "auto") "Running Auto BPO Processing" else "Preparing Draft for Review"
            updatedOrder.copy(status = status, payoutStatus = payout)
        } else {
            updatedOrder
        }
        updateOrderById(finalOrder.id) { finalOrder }
        if (completedPhotos) {
            prependLog(
                "Photos Complete",
                "${finalOrder.inspectorName} completed ${finalOrder.photos.size} photo(s) for ${finalOrder.address}. Triggering behind-the-scenes pipeline (${if (currentPref == "auto") "Auto BPO Processing" else "Review First"})."
            )
            runFullAgentPipeline(finalOrder.id, finalOrder.mlsNumber)
        }
    }

    fun approveRealtorReport(orderId: String) {
        val order = _state.value.orders.firstOrNull { it.id == orderId } ?: return
        val nextCount = order.submissionCount + 1
        updateOrderById(orderId) {
            it.copy(
                status = PivotOrderStatus.APPROVED.name,
                submissionCount = nextCount,
                payoutStatus = "Approved & Submitted (#$nextCount) • Monitoring QC"
            )
        }
        prependLog("Realtor Approval", "Realtor approved and submitted ${order.reportType} report (#$nextCount) for ${order.address}. Starting post-submission QC check.")
        runPostSubmitQcAndResubmit(orderId)
    }

    fun runFullAgentPipeline(orderId: String, mlsNumberOverride: String = "") {
        if (_state.value.agentBusyOrderId != null) return
        val initialOrder = _state.value.orders.firstOrNull { it.id == orderId } ?: return

        viewModelScope.launch {
            _state.value = _state.value.copy(
                agentBusyOrderId = orderId,
                agentBusyAction = "Step 1/4: Pulling MLS & property data...",
                agentStreamingText = "",
                agentErrorMessage = null,
                agentStatusMessage = null
            )
            try {
                // Step 1: MLS / Address Pull
                val mlsOk = executeMlsPull(initialOrder, mlsNumberOverride)
                if (!mlsOk) {
                    Log.w(TAG, "Pipeline continuing after MLS lookup issue for $orderId")
                }

                // Step 2: Draft BPO / PCR Report
                val afterMls = _state.value.orders.firstOrNull { it.id == orderId } ?: return@launch
                _state.value = _state.value.copy(
                    agentBusyAction = "Step 2/4: Drafting ${afterMls.reportType} report...",
                    agentStreamingText = ""
                )
                val drafted = executeDraftReport(afterMls)
                if (!drafted) return@launch

                // Step 3: Pre-Submit QC Audit
                val afterDraft = _state.value.orders.firstOrNull { it.id == orderId } ?: return@launch
                _state.value = _state.value.copy(
                    agentBusyAction = "Step 3/4: Running pre-submission QC...",
                    agentStreamingText = ""
                )
                val qcOk = executePreSubmitQc(afterDraft)
                if (!qcOk) return@launch

                // Step 4: Branch on Realtor preference
                val isAuto = _state.value.submissionPreference == "auto"
                if (isAuto) {
                    val latest = _state.value.orders.firstOrNull { it.id == orderId } ?: return@launch
                    val firstSub = latest.submissionCount + 1
                    updateOrderById(orderId) {
                        it.copy(
                            status = PivotOrderStatus.AUTO_SUBMITTED.name,
                            submissionCount = firstSub,
                            payoutStatus = "Auto-Submitted (#$firstSub) • Checking Post-Submit QC"
                        )
                    }
                    prependLog(
                        "Art • Auto-Submitted",
                        "Auto-submitted ${latest.reportType} (#$firstSub) for ${latest.address} to ${latest.clientLender}."
                    )

                    _state.value = _state.value.copy(
                        agentBusyAction = "Step 4/4: Post-submit QC, fix & resubmit...",
                        agentStreamingText = ""
                    )
                    val submittedOrder = _state.value.orders.firstOrNull { it.id == orderId } ?: return@launch
                    executePostSubmitQcAndResubmit(submittedOrder)
                    _state.value = _state.value.copy(
                        agentStatusMessage = "Full Auto BPO pipeline completed for ${latest.address} (MLS, draft, QC, submitted, post-submit QC fixed & resubmitted)."
                    )
                } else {
                    val latest = _state.value.orders.firstOrNull { it.id == orderId } ?: return@launch
                    updateOrderById(orderId) {
                        it.copy(
                            status = PivotOrderStatus.COMPLETED.name,
                            payoutStatus = "Ready for Realtor Review"
                        )
                    }
                    prependLog(
                        "Art • Ready for Review",
                        "Completed MLS pull, ${latest.reportType} draft & pre-submit QC for ${latest.address}. Paused for Realtor approval."
                    )
                    _state.value = _state.value.copy(
                        agentStatusMessage = "Paused at Review First: ${latest.reportType} draft & QC sent to Realtor portal for approval."
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Full pipeline timed out", e)
                _state.value = _state.value.copy(agentErrorMessage = "Agent pipeline timed out. Please retry the step.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Full pipeline failed", e)
                _state.value = _state.value.copy(agentErrorMessage = e.localizedMessage ?: "Agent pipeline failed.")
            } finally {
                _state.value = _state.value.copy(
                    agentBusyOrderId = null,
                    agentBusyAction = null,
                    agentStreamingText = ""
                )
            }
        }
    }

    fun pullMlsDataForOrder(orderId: String, mlsNumberOverride: String = "") {
        if (_state.value.agentBusyOrderId != null) return
        val order = _state.value.orders.firstOrNull { it.id == orderId } ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(
                agentBusyOrderId = orderId,
                agentBusyAction = "Pulling MLS data...",
                agentErrorMessage = null,
                agentStatusMessage = null
            )
            try {
                executeMlsPull(order, mlsNumberOverride)
            } catch (e: CancellationException) {
                throw e
            } finally {
                _state.value = _state.value.copy(agentBusyOrderId = null, agentBusyAction = null)
            }
        }
    }

    private suspend fun executeMlsPull(order: PivotOrder, mlsNumberOverride: String): Boolean {
        val mlsCred = _state.value.mlsCredential
        val effectiveMls = mlsNumberOverride.trim().ifBlank { order.mlsNumber.trim() }
        return if (mlsCred.isConfigured && effectiveMls.isNotBlank()) {
            val result = mlsClient.pullFromResoMls(
                endpointBaseUrl = mlsCred.resoEndpointUrl,
                bearerToken = mlsCred.bearerToken,
                mlsNumber = effectiveMls
            )
            result.fold(
                onSuccess = { pulled ->
                    val currency = NumberFormat.getCurrencyInstance(Locale.US)
                    val summary = buildString {
                        appendLine("MLS #${pulled.mlsNumber} (${pulled.sourceLabel})")
                        if (pulled.streetAddress.isNotBlank()) appendLine("Address: ${pulled.streetAddress}, ${pulled.cityStateZip}")
                        if (pulled.listPrice > 0) appendLine("List Price: ${currency.format(pulled.listPrice)}")
                        appendLine("Specs: ${pulled.beds} bd / ${pulled.baths} ba • ${pulled.sqft} sqft • Built ${pulled.yearBuilt}")
                        append("Lot: ${pulled.lotSqft} sqft • DOM: ${pulled.daysOnMarket}")
                    }
                    updateOrderById(order.id) {
                        it.copy(mlsNumber = pulled.mlsNumber, mlsDataSummary = summary)
                    }
                    _state.value = _state.value.copy(
                        mlsCredential = mlsCred.copy(lastSyncedStatus = "Last pull succeeded at ${nowLabel()}"),
                        agentStatusMessage = "Pulled live RESO MLS data for #${pulled.mlsNumber}."
                    )
                    prependLog("Art • MLS Pull", "Pulled RESO MLS #${pulled.mlsNumber} for ${order.address}.")
                    true
                },
                onFailure = { err ->
                    Log.e(TAG, "RESO MLS pull failed", err)
                    _state.value = _state.value.copy(
                        agentErrorMessage = "MLS pull failed: ${err.localizedMessage ?: "Check endpoint URL, token, and MLS ID."}"
                    )
                    false
                }
            )
        } else {
            val addrResult = mlsClient.lookupAddress(order.address)
            addrResult.fold(
                onSuccess = { matches ->
                    val top = matches.firstOrNull()
                    if (top != null) {
                        val note = if (!mlsCred.isConfigured) {
                            "Address verified via OpenStreetMap (add RESO MLS credentials in Realtor Vault for listing specs/comps)."
                        } else {
                            "Address verified via OpenStreetMap (enter an MLS # on this order to pull RESO listing details)."
                        }
                        val summary = "$note\nMatched: ${top.displayName}\nCoordinates: ${top.lat}, ${top.lon}"
                        updateOrderById(order.id) { it.copy(mlsDataSummary = summary) }
                        _state.value = _state.value.copy(
                            agentStatusMessage = "Verified property coordinates. Load RESO MLS credentials & MLS # for full listing pull."
                        )
                        prependLog("Art • Address Pull", "Verified address & coordinates for ${order.address}.")
                        true
                    } else {
                        _state.value = _state.value.copy(
                            agentErrorMessage = "No address matches found for ${order.address}."
                        )
                        false
                    }
                },
                onFailure = { err ->
                    Log.e(TAG, "Address lookup failed", err)
                    _state.value = _state.value.copy(
                        agentErrorMessage = "Property lookup failed: ${err.localizedMessage ?: "Network error."}"
                    )
                    false
                }
            )
        }
    }

    fun draftReportForOrder(orderId: String) {
        if (_state.value.agentBusyOrderId != null) return
        val order = _state.value.orders.firstOrNull { it.id == orderId } ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(
                agentBusyOrderId = orderId,
                agentBusyAction = "Drafting ${order.reportType} report...",
                agentStreamingText = "",
                agentErrorMessage = null,
                agentStatusMessage = null
            )
            try {
                executeDraftReport(order)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Draft report timed out", e)
                _state.value = _state.value.copy(agentErrorMessage = "Report drafting timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Draft report failed", e)
                _state.value = _state.value.copy(agentErrorMessage = e.localizedMessage ?: "Report drafting failed.")
            } finally {
                _state.value = _state.value.copy(
                    agentBusyOrderId = null,
                    agentBusyAction = null,
                    agentStreamingText = ""
                )
            }
        }
    }

    private suspend fun executeDraftReport(order: PivotOrder): Boolean {
        updateOrderById(order.id) { it.copy(status = PivotOrderStatus.IN_PROGRESS.name) }

        val checklistSummary = order.checklistItems.joinToString("\n") {
            "- ${it.category}: ${if (it.isCompleted) "Completed" else "Pending"}${if (it.notes.isNotBlank()) " (${it.notes})" else ""}"
        }
        val photoSummary = if (order.photos.isEmpty()) {
            "No photos attached yet."
        } else {
            order.photos.joinToString("\n") { "- [${it.category}] ${it.notes}" }
        }
        val mlsBlock = order.mlsDataSummary.ifBlank { "No MLS listing data pulled yet." }

        val prompt = """
            You are Art, the PIVOT Admin AI Operations Agent preparing a formal ${order.reportType} (${if (order.reportType == "PCR") "Property Condition Report" else "Broker Price Opinion"}) report behind the scenes for a Realtor.
            Order Details:
            - Property: ${order.address}
            - Vendor/Client: ${order.clientLender}
            - Assignment Type: ${order.inspectionType}
            - Fee: $${order.fee.toInt()} | Due: ${order.dueDate}
            MLS / Property Verification Data:
            $mlsBlock
            Checklist Status:
            $checklistSummary
            Field Photo Observations:
            $photoSummary

            Produce a concise, structured institutional ${order.reportType} draft with:
            1. Executive Summary & Occupancy/Exterior Condition
            2. Property Specs & MLS Verification Notes (clearly note any missing MLS fields—never fabricate facts)
            3. Checklist & Photo Completeness Review
            4. Market / Valuation Commentary (or Condition Rating Summary for PCR)
            5. Submission Readiness Checklist
        """.trimIndent()

        val report = streamWithFallback(prompt) { partial ->
            _state.value = _state.value.copy(agentStreamingText = partial)
        }
        if (report.isBlank()) {
            _state.value = _state.value.copy(agentErrorMessage = "Agent returned an empty report.")
            return false
        }
        val pref = _state.value.submissionPreference
        updateOrderById(order.id) {
            it.copy(
                generatedReportText = report,
                status = if (pref == "auto") PivotOrderStatus.IN_PROGRESS.name else PivotOrderStatus.COMPLETED.name,
                payoutStatus = if (pref == "auto") "Draft Ready (Auto Mode)" else "Ready for Realtor Review"
            )
        }
        _state.value = _state.value.copy(
            agentStatusMessage = "${order.reportType} report drafted for ${order.address}."
        )
        prependLog("Art • ${order.reportType} Draft", "Completed ${order.reportType} report draft for ${order.address}.")
        return true
    }

    fun runPreSubmitQc(orderId: String) {
        if (_state.value.agentBusyOrderId != null) return
        val order = _state.value.orders.firstOrNull { it.id == orderId } ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(
                agentBusyOrderId = orderId,
                agentBusyAction = "Running QC check...",
                agentStreamingText = "",
                agentErrorMessage = null,
                agentStatusMessage = null
            )
            try {
                executePreSubmitQc(order)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "QC audit timed out", e)
                _state.value = _state.value.copy(agentErrorMessage = "QC check timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "QC audit failed", e)
                _state.value = _state.value.copy(agentErrorMessage = e.localizedMessage ?: "QC check failed.")
            } finally {
                _state.value = _state.value.copy(
                    agentBusyOrderId = null,
                    agentBusyAction = null,
                    agentStreamingText = ""
                )
            }
        }
    }

    private suspend fun executePreSubmitQc(order: PivotOrder): Boolean {
        val prompt = """
            You are Art, the PIVOT Admin Quality Control (QC) Agent auditing a ${order.reportType} report before vendor submission.
            Property: ${order.address} | Vendor: ${order.clientLender}
            Completed Checklist Items: ${order.checklistItems.count { it.isCompleted }} / ${order.checklistItems.size}
            Missing Items: ${order.checklistItems.filter { !it.isCompleted }.joinToString(", ") { it.category }.ifBlank { "None" }}
            Attached Photos: ${order.photos.size} (${order.photos.joinToString("; ") { it.notes }.ifBlank { "None" }})
            MLS Summary: ${order.mlsDataSummary.ifBlank { "Not pulled" }}
            Draft Report:
            ${order.generatedReportText.ifBlank { "No report drafted yet." }}

            Return a crisp QC audit with:
            - Overall Status: PASS or ACTION NEEDED
            - Specific QC findings (missing photos, missing MLS fields, inconsistencies, formatting gaps)
            - Exact remediation actions taken or required before submitting to ${order.clientLender}.
        """.trimIndent()

        val findings = streamWithFallback(prompt) { partial ->
            _state.value = _state.value.copy(agentStreamingText = partial)
        }
        if (findings.isBlank()) {
            _state.value = _state.value.copy(agentErrorMessage = "QC audit returned an empty response.")
            return false
        }
        updateOrderById(order.id) { it.copy(qcFindingsText = findings) }
        _state.value = _state.value.copy(agentStatusMessage = "QC check completed for ${order.address}.")
        prependLog("Art • Pre-Submit QC", "Completed pre-submission QC audit on ${order.reportType} for ${order.address}.")
        return true
    }

    fun submitOrderReport(orderId: String) {
        val order = _state.value.orders.firstOrNull { it.id == orderId } ?: return
        val nextCount = order.submissionCount + 1
        val isAuto = _state.value.submissionPreference == "auto"
        val newStatus = if (isAuto) PivotOrderStatus.AUTO_SUBMITTED.name else PivotOrderStatus.APPROVED.name
        updateOrderById(orderId) {
            it.copy(
                status = newStatus,
                submissionCount = nextCount,
                payoutStatus = "${if (isAuto) "Auto-Submitted" else "Submitted"} (#$nextCount) • Monitoring QC"
            )
        }
        _state.value = _state.value.copy(
            agentStatusMessage = "Marked ${order.reportType} for ${order.address} as submitted (#$nextCount)."
        )
        prependLog(
            "Art • Report Submitted",
            "Submitted ${order.reportType} report (#$nextCount) for ${order.address} to ${order.clientLender}. Post-submission QC monitoring active."
        )
    }

    fun runPostSubmitQcAndResubmit(orderId: String) {
        if (_state.value.agentBusyOrderId != null) return
        val order = _state.value.orders.firstOrNull { it.id == orderId } ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(
                agentBusyOrderId = orderId,
                agentBusyAction = "Post-submit QC & auto-fixing...",
                agentStreamingText = "",
                agentErrorMessage = null,
                agentStatusMessage = null
            )
            try {
                executePostSubmitQcAndResubmit(order)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Post-submit QC timed out", e)
                _state.value = _state.value.copy(agentErrorMessage = "Post-submission QC timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Post-submit QC failed", e)
                _state.value = _state.value.copy(agentErrorMessage = e.localizedMessage ?: "Post-submission QC failed.")
            } finally {
                _state.value = _state.value.copy(
                    agentBusyOrderId = null,
                    agentBusyAction = null,
                    agentStreamingText = ""
                )
            }
        }
    }

    private suspend fun executePostSubmitQcAndResubmit(order: PivotOrder): Boolean {
        updateOrderById(order.id) { it.copy(status = PivotOrderStatus.QC_REVIEW.name) }

        val prompt = """
            You are Art, the PIVOT Admin Post-Submission QC & Resubmission Agent.
            This ${order.reportType} report for "${order.address}" (${order.clientLender}) has already been submitted (#${order.submissionCount.coerceAtLeast(1)}).
            Check the submitted report and field notes for any post-submission QC issues (lender compliance wording, unaddressed checklist items, missing MLS verification flags, valuation/condition clarity), then produce:
            1. Post-Submission QC Issues Detected
            2. Automated Fixes Applied
            3. Updated Resubmission-Ready ${order.reportType} Summary (do not fabricate comps or facts)

            MLS Data:
            ${order.mlsDataSummary.ifBlank { "Not pulled" }}
            Previous QC Notes:
            ${order.qcFindingsText.ifBlank { "None" }}
            Submitted Report:
            ${order.generatedReportText.ifBlank { "No report text attached." }}
        """.trimIndent()

        val revised = streamWithFallback(prompt) { partial ->
            _state.value = _state.value.copy(agentStreamingText = partial)
        }
        if (revised.isBlank()) {
            _state.value = _state.value.copy(agentErrorMessage = "Post-submission QC returned an empty response.")
            return false
        }
        val newCount = order.submissionCount.coerceAtLeast(1) + 1
        updateOrderById(order.id) {
            it.copy(
                qcFindingsText = "Post-Submission QC Fixed & Resubmitted (#$newCount)\n\n$revised",
                generatedReportText = revised,
                status = PivotOrderStatus.QC_AUTO_FIXED.name,
                submissionCount = newCount,
                payoutStatus = "QC Fixed & Resubmitted (#$newCount)"
            )
        }
        _state.value = _state.value.copy(
            agentStatusMessage = "Post-submit QC issues fixed and resubmitted (#$newCount) for ${order.address}."
        )
        prependLog(
            "Art • QC Fixed & Resubmitted",
            "Resolved post-submission QC findings and resubmitted ${order.reportType} (#$newCount) for ${order.address}."
        )
        return true
    }
}

private fun defaultPivotOrders(): List<PivotOrder> = listOf(
    PivotOrder(
        id = "ord_1",
        address = "8421 Piney Branch Rd, Silver Spring, MD",
        clientLender = "GroundWorks Valuation",
        inspectionType = "Exterior Drive-By BPO & Occupancy",
        reportType = "BPO",
        fee = 75.0,
        dueDate = "Today, 5:00 PM",
        status = PivotOrderStatus.PENDING.name,
        inspectorName = "Nina",
        mlsNumber = "MDMC2158490",
        checklistItems = listOf(
            PivotChecklistItem("chk_1", "Exterior Front & Approach", false),
            PivotChecklistItem("chk_2", "Roof & Foundation", false),
            PivotChecklistItem("chk_3", "Interior Kitchen & Baths", false),
            PivotChecklistItem("chk_4", "Neighborhood / Street Scene", true, "Quiet residential street, well-maintained homes."),
            PivotChecklistItem("chk_5", "Repairs Needed / Deferred Maintenance", false)
        ),
        photos = listOf(
            PivotPhotoItem("ph_1", "Street Scene", "sample_street.jpg", "Clear front view captured.")
        ),
        payoutStatus = "Pending Inspection",
        propertyCategory = "Residential",
        estimatedValue = 445000.0
    ),
    PivotOrder(
        id = "ord_2",
        address = "1420 15th St NW #402, Washington, DC",
        clientLender = "Class Valuation",
        inspectionType = "Property Condition Report (PCR)",
        reportType = "PCR",
        fee = 110.0,
        dueDate = "Tomorrow, 12:00 PM",
        status = PivotOrderStatus.PENDING.name,
        inspectorName = "Nina",
        mlsNumber = "",
        checklistItems = listOf(
            PivotChecklistItem("chk_1", "Exterior Front & Approach", false),
            PivotChecklistItem("chk_2", "Roof & Foundation", false),
            PivotChecklistItem("chk_3", "Interior Kitchen & Baths", false),
            PivotChecklistItem("chk_4", "Neighborhood / Street Scene", false),
            PivotChecklistItem("chk_5", "Repairs Needed / Deferred Maintenance", false)
        ),
        photos = emptyList(),
        payoutStatus = "Pending",
        propertyCategory = "Residential",
        estimatedValue = 525000.0
    )
)

private fun defaultPivotRunners(): List<PivotRunnerProfile> = listOf(
    PivotRunnerProfile(
        id = "r_1",
        name = "Marcus Vance",
        email = "marcus.runner@pivot.app",
        phone = "(301) 555-0192",
        state = "MD",
        coveredZips = listOf("20901", "20910", "21218"),
        completedCount = 4,
        payoutBalance = 680.0
    ),
    PivotRunnerProfile(
        id = "r_2",
        name = "Devon Miller",
        email = "devon.runner@pivot.app",
        phone = "(202) 555-8819",
        state = "DC",
        coveredZips = listOf("20005", "20001", "20009"),
        completedCount = 3,
        payoutBalance = 940.0
    )
)

private fun defaultVendorCredentials(): List<VendorCredential> = listOf(
    VendorCredential("vc_1", "Clear Capital", "https://portal.clearcapital.com", "nina_realtor@bpo.com", "••••••••", true),
    VendorCredential("vc_2", "ServiceLink", "https://vms.servicelink.com", "nina_realtor@bpo.com", "••••••••", true),
    VendorCredential("vc_3", "SingleSource", "https://singlesource.com", "nina_realtor@bpo.com", "••••••••", false)
)

private fun defaultActivityLogs(): List<OperationsLogEntry> = listOf(
    OperationsLogEntry("op_1", "10:48 AM", "Vendor Enrollment", "Updated Realtor portal connections for Clear Capital & ServiceLink.", false),
    OperationsLogEntry("op_2", "10:15 AM", "Order Accepted", "Claimed GroundWorks exterior BPO ($75) for Silver Spring, MD territory.", false),
    OperationsLogEntry("op_3", "09:30 AM", "Subscription Active", "Verified Pro Plan ($0.00 balance) for Nina.", false),
    OperationsLogEntry("op_4", "Yesterday", "Payout Tracking", "Dispatched weekly inspector payouts ($1,450.00 total) to ledger.", false)
)
