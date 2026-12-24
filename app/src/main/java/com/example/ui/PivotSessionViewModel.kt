package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.MlsAccessCredential
import com.example.data.model.OperationsLogEntry
import com.example.data.model.PayPerOrderPlan
import com.example.data.model.PivotInvite
import com.example.data.model.PivotLoginResult
import com.example.data.model.PivotOrder
import com.example.data.model.PivotOrderStatus
import com.example.data.model.PivotPlanTier
import com.example.data.model.PivotRouteStop
import com.example.data.model.PivotRunnerProfile
import com.example.data.model.VendorCredential
import com.example.data.model.defaultPivotPlanTiers
import com.example.data.remote.MlsAndAddressClient
import com.example.data.remote.PivotApiClient
import com.example.data.remote.ServerMlsLookupResult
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

private const val TAG = "PivotSessionVM"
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
    val currentUserEmail: String = "reosbpo@gmail.com",
    val currentUserName: String = "Nina",
    val currentUserRole: String = "admin",
    val tenantId: String = PivotApiClient.DEFAULT_TENANT_ID,
    val runnerRouteToken: String = "",
    val runnerId: String = "",
    val serverOnline: Boolean? = null,
    val serverStatusText: String = "Checking server…",
    val isSyncing: Boolean = false,
    val isAuthBusy: Boolean = false,
    val isUploadingPhoto: Boolean = false,
    val isLoadingRoute: Boolean = false,
    val authErrorMessage: String? = null,
    val syncErrorMessage: String? = null,
    val syncStatusMessage: String? = null,
    val lastOneTimeInviteToken: String? = null,
    val lastOneTimeInviteEmail: String? = null,
    val orders: List<PivotOrder> = emptyList(),
    val vendorCredentials: List<VendorCredential> = emptyList(),
    val invites: List<PivotInvite> = emptyList(),
    val routeStops: List<PivotRouteStop> = emptyList(),
    val mlsCredential: MlsAccessCredential = MlsAccessCredential(),
    val submissionPreference: String = "review", // "review" or "auto"
    val autoEnrollVendors: Boolean = true,
    val autoAcceptOrders: Boolean = true,
    val minFeeFilter: String = "65",
    val maxRadiusFilter: String = "25",
    val runners: List<PivotRunnerProfile> = emptyList(),
    val compRealtors: List<Pair<String, String>> = emptyList(),
    val activityLogs: List<OperationsLogEntry> = emptyList(),
    val agentBusyOrderId: String? = null,
    val agentBusyAction: String? = null,
    val agentStreamingText: String = "",
    val agentErrorMessage: String? = null,
    val agentStatusMessage: String? = null,
    val planTiers: List<PivotPlanTier> = defaultPivotPlanTiers(),
    val payPerOrderPlan: PayPerOrderPlan = PayPerOrderPlan(),
    val isSavingPlans: Boolean = false,
    val planSaveMessage: String? = null,
    val planErrorMessage: String? = null,
    val isEvaluatingBilling: Boolean = false,
    val billingStatusMessage: String? = null,
    val planLockUntil: String = "",
    val monthlyFee: Double? = null,
    val orderQuota: Int? = null,
    val isLookingUpMlsMember: Boolean = false,
    val mlsLookupMessage: String? = null,
    val assistantBusy: Boolean = false,
    val assistantReply: String = "",
    val assistantError: String? = null
)

class PivotSessionViewModel(
    private val apiClient: PivotApiClient = PivotApiClient(),
    private val mlsClient: MlsAndAddressClient = MlsAndAddressClient()
) : ViewModel() {

    private val _state = MutableStateFlow(PivotSessionState())
    val state: StateFlow<PivotSessionState> = _state.asStateFlow()

    init {
        checkServerHealth()
        fetchPlansFromServer()
    }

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
            id = "op_${System.currentTimeMillis() % 100000}_${_state.value.activityLogs.size}",
            timestamp = nowLabel(),
            actionType = actionType,
            description = description,
            requiresManualSignOff = requiresSignOff
        )
        _state.value = _state.value.copy(
            activityLogs = listOf(entry) + _state.value.activityLogs.take(99)
        )
    }

    private fun updateOrderById(orderId: String, transform: (PivotOrder) -> PivotOrder) {
        _state.value = _state.value.copy(
            orders = _state.value.orders.map { if (it.id == orderId) transform(it) else it }
        )
    }

    fun clearMessages() {
        _state.value = _state.value.copy(
            syncErrorMessage = null,
            syncStatusMessage = null,
            authErrorMessage = null,
            agentErrorMessage = null,
            agentStatusMessage = null
        )
    }

    fun clearInviteTokenDialog() {
        _state.value = _state.value.copy(lastOneTimeInviteToken = null, lastOneTimeInviteEmail = null)
    }

    fun clearAgentMessages() {
        _state.value = _state.value.copy(agentErrorMessage = null, agentStatusMessage = null)
    }

    fun clearMlsLookupMessage() {
        _state.value = _state.value.copy(mlsLookupMessage = null)
    }

    fun clearArtAssistant() {
        _state.value = _state.value.copy(assistantReply = "", assistantError = null)
    }

    fun clearPlanMessages() {
        _state.value = _state.value.copy(planSaveMessage = null, planErrorMessage = null)
    }

    fun clearBillingMessage() {
        _state.value = _state.value.copy(billingStatusMessage = null)
    }

    fun fetchPlansFromServer(tenantIdOverride: String = "") {
        val tid = tenantIdOverride.ifBlank { _state.value.tenantId }
        viewModelScope.launch {
            apiClient.getPivotPlans(tid).fold(
                onSuccess = { response ->
                    val mergedTiers = response.tiers.ifEmpty { _state.value.planTiers }
                    _state.value = _state.value.copy(
                        planTiers = mergedTiers,
                        payPerOrderPlan = response.payPerOrderPlan
                    )
                },
                onFailure = { err ->
                    Log.w(TAG, "Could not load plans from server: ${err.localizedMessage}")
                }
            )
        }
    }

    fun updatePlanTier(updated: PivotPlanTier) {
        val nextTiers = _state.value.planTiers.map { if (it.id == updated.id) updated else it }
        _state.value = _state.value.copy(
            planTiers = nextTiers,
            isSavingPlans = true,
            planSaveMessage = null,
            planErrorMessage = null
        )
        viewModelScope.launch {
            try {
                apiClient.updatePivotPlans(
                    tenantId = _state.value.tenantId,
                    callerEmail = _state.value.currentUserEmail,
                    tiers = nextTiers,
                    payPerOrderPlan = _state.value.payPerOrderPlan
                ).fold(
                    onSuccess = { saved ->
                        _state.value = _state.value.copy(
                            planTiers = saved.tiers.ifEmpty { nextTiers },
                            payPerOrderPlan = saved.payPerOrderPlan,
                            planSaveMessage = "Saved ${updated.name} tier to server."
                        )
                        prependLog("Pricing Updated", "Saved ${updated.name} tier ($${updated.monthlyPrice}/mo) to server.")
                    },
                    onFailure = { err ->
                        _state.value = _state.value.copy(
                            planErrorMessage = err.localizedMessage ?: "Could not save plan changes to server."
                        )
                    }
                )
            } finally {
                _state.value = _state.value.copy(isSavingPlans = false)
            }
        }
    }

    fun updatePayPerOrderPlan(updated: PayPerOrderPlan) {
        _state.value = _state.value.copy(
            payPerOrderPlan = updated,
            isSavingPlans = true,
            planSaveMessage = null,
            planErrorMessage = null
        )
        viewModelScope.launch {
            try {
                apiClient.updatePivotPlans(
                    tenantId = _state.value.tenantId,
                    callerEmail = _state.value.currentUserEmail,
                    tiers = _state.value.planTiers,
                    payPerOrderPlan = updated
                ).fold(
                    onSuccess = { saved ->
                        _state.value = _state.value.copy(
                            planTiers = saved.tiers.ifEmpty { _state.value.planTiers },
                            payPerOrderPlan = saved.payPerOrderPlan,
                            planSaveMessage = "Saved Pay-Per-Order pricing to server."
                        )
                        prependLog("Pricing Updated", "Saved Pay-Per-Order ($${updated.bpoRate} BPO / $${updated.pcrRate} PCR, ${updated.lockDays}-day lock) to server.")
                    },
                    onFailure = { err ->
                        _state.value = _state.value.copy(
                            planErrorMessage = err.localizedMessage ?: "Could not save Pay-Per-Order pricing to server."
                        )
                    }
                )
            } finally {
                _state.value = _state.value.copy(isSavingPlans = false)
            }
        }
    }

    fun evaluateBillingOnServer(apply: Boolean = false) {
        if (_state.value.isEvaluatingBilling) return
        viewModelScope.launch {
            _state.value = _state.value.copy(isEvaluatingBilling = true, billingStatusMessage = null)
            try {
                apiClient.evaluateBilling(
                    tenantId = _state.value.tenantId,
                    apply = apply
                ).fold(
                    onSuccess = { res ->
                        _state.value = _state.value.copy(
                            billingStatusMessage = res.message,
                            planLockUntil = res.lockedUntil.ifBlank { _state.value.planLockUntil }
                        )
                        prependLog("Billing Check", if (apply) "Applied billing evaluation: ${res.message}" else "Previewed billing evaluation: ${res.message}")
                    },
                    onFailure = { err ->
                        _state.value = _state.value.copy(
                            billingStatusMessage = "Billing check failed: ${err.localizedMessage ?: "Server error"}"
                        )
                    }
                )
            } finally {
                _state.value = _state.value.copy(isEvaluatingBilling = false)
            }
        }
    }

    fun lookupMlsMemberForSignup(
        mlsId: String,
        onFound: (ServerMlsLookupResult) -> Unit
    ) {
        val cleanId = mlsId.trim()
        if (cleanId.isBlank()) {
            _state.value = _state.value.copy(mlsLookupMessage = "Enter your MLS ID # first.")
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(isLookingUpMlsMember = true, mlsLookupMessage = null)
            try {
                apiClient.lookupMlsMember(
                    mlsId = cleanId,
                    tenantId = _state.value.tenantId
                ).fold(
                    onSuccess = { member ->
                        _state.value = _state.value.copy(
                            mlsLookupMessage = "Found MLS profile for #${member.mlsId}. Review or edit any field below."
                        )
                        onFound(member)
                    },
                    onFailure = { err ->
                        _state.value = _state.value.copy(
                            mlsLookupMessage = err.localizedMessage
                                ?: "Could not auto-fill from MLS. Please type your details below."
                        )
                    }
                )
            } finally {
                _state.value = _state.value.copy(isLookingUpMlsMember = false)
            }
        }
    }

    fun askArtAssistant(taskType: String, promptText: String) {
        val cleanPrompt = promptText.trim()
        if (cleanPrompt.isBlank()) {
            _state.value = _state.value.copy(assistantError = "Enter a request for Art first.")
            return
        }
        if (_state.value.assistantBusy) return
        val tiersSummary = _state.value.planTiers.joinToString("; ") {
            "${it.name}: $${it.monthlyPrice}/mo (${it.orderRangeLabel})"
        }
        val payPerOrder = _state.value.payPerOrderPlan
        val fullPrompt = """
            You are Art, the PIVOT Admin operations assistant.
            Task mode: $taskType
            Current PIVOT Pricing Reference:
            - Monthly Plans (auto-adjust up if exceeded or down on slow months): $tiersSummary
            - Pay-Per-Order: $${payPerOrder.bpoRate} per BPO (interior/exterior), $${payPerOrder.pcrRate} per PCR, locked in for ${payPerOrder.lockDays} days once selected.

            Admin request:
            $cleanPrompt

            Respond clearly, concisely, and ready to copy/paste. Do not invent facts, addresses, or client data not provided.
        """.trimIndent()

        viewModelScope.launch {
            _state.value = _state.value.copy(
                assistantBusy = true,
                assistantReply = "",
                assistantError = null
            )
            try {
                val reply = streamWithFallback(fullPrompt) { partial ->
                    _state.value = _state.value.copy(assistantReply = partial)
                }
                if (reply.isBlank()) {
                    _state.value = _state.value.copy(assistantError = "Art returned an empty response. Try again.")
                } else {
                    prependLog("Art • $taskType", "Completed request: ${cleanPrompt.take(80)}")
                }
            } catch (e: TimeoutCancellationException) {
                _state.value = _state.value.copy(assistantError = "Art timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(assistantError = e.localizedMessage ?: "Art could not complete that request.")
            } finally {
                _state.value = _state.value.copy(assistantBusy = false)
            }
        }
    }

    fun checkServerHealth() {
        viewModelScope.launch {
            val result = apiClient.checkHealth()
            result.fold(
                onSuccess = { info ->
                    val routing = if (info.mapboxConfigured || info.vroomConfigured) "Routing Ready" else "Straight-line Routing"
                    _state.value = _state.value.copy(
                        serverOnline = info.ok,
                        serverStatusText = if (info.ok) "Connected • $routing" else info.message
                    )
                },
                onFailure = { err ->
                    _state.value = _state.value.copy(
                        serverOnline = false,
                        serverStatusText = "Offline: ${err.localizedMessage ?: "Unreachable"}"
                    )
                }
            )
        }
    }

    fun signInWithServer(
        email: String,
        onSignedIn: (PivotLoginResult) -> Unit
    ) {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank()) {
            _state.value = _state.value.copy(authErrorMessage = "Enter your email address.")
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(isAuthBusy = true, authErrorMessage = null)
            try {
                val loginResult = apiClient.login(cleanEmail)
                loginResult.fold(
                    onSuccess = { session ->
                        var routeToken = session.routeToken
                        var runnerId = ""
                        if (session.role == "photo_runner") {
                            val runnerLookup = apiClient.getRunnerByEmail(session.tenantId, cleanEmail).getOrNull()
                            if (runnerLookup != null) {
                                runnerId = runnerLookup.id
                                if (routeToken.isBlank()) routeToken = runnerLookup.routeToken
                            }
                        }
                        _state.value = _state.value.copy(
                            currentUserEmail = session.email,
                            currentUserName = session.displayName,
                            currentUserRole = session.role,
                            tenantId = session.tenantId,
                            runnerRouteToken = routeToken,
                            runnerId = runnerId,
                            authErrorMessage = null,
                            syncErrorMessage = null,
                            syncStatusMessage = "Signed in as ${session.displayName}"
                        )
                        prependLog("Sign In", "${session.email} signed in (${session.role}).")
                        onSignedIn(session)
                        when (session.role) {
                            "photo_runner" -> refreshRunnerBoard(routeToken)
                            "admin" -> refreshAdminWorkspace()
                            else -> refreshRealtorWorkspace()
                        }
                    },
                    onFailure = { err ->
                        _state.value = _state.value.copy(
                            authErrorMessage = err.localizedMessage ?: "Unable to sign in with server."
                        )
                    }
                )
            } finally {
                _state.value = _state.value.copy(isAuthBusy = false)
            }
        }
    }

    fun openAdminWorkspaceDirect() {
        _state.value = _state.value.copy(
            currentUserRole = "admin",
            syncErrorMessage = null
        )
        refreshAdminWorkspace()
    }

    fun signUpWithServer(
        firstName: String,
        lastName: String,
        brokerage: String,
        phone: String,
        email: String,
        address: String,
        mlsId: String,
        planTier: String,
        promoCode: String,
        onComplete: () -> Unit
    ) {
        val cleanMlsId = mlsId.trim()
        val cleanFirst = firstName.trim()
        val cleanLast = lastName.trim()
        val cleanBrokerage = brokerage.trim()
        val cleanEmail = email.trim()
        val cleanPhone = phone.trim()
        val cleanAddress = address.trim()

        if (cleanMlsId.isBlank() || cleanFirst.isBlank() || cleanLast.isBlank() || cleanBrokerage.isBlank() || cleanEmail.isBlank()) {
            _state.value = _state.value.copy(
                authErrorMessage = "Enter MLS ID #, first name, last name, brokerage, and email."
            )
            return
        }
        val displayFullName = "$cleanFirst $cleanLast".trim()
        viewModelScope.launch {
            _state.value = _state.value.copy(isAuthBusy = true, authErrorMessage = null)
            try {
                apiClient.signup(
                    businessName = cleanBrokerage,
                    email = cleanEmail,
                    planTier = planTier,
                    promoCode = promoCode,
                    firstName = cleanFirst,
                    lastName = cleanLast,
                    phone = cleanPhone,
                    address = cleanAddress,
                    mlsId = cleanMlsId
                ).fold(
                    onSuccess = { res ->
                        _state.value = _state.value.copy(
                            currentUserEmail = res.email,
                            currentUserName = displayFullName,
                            currentUserRole = "realtor",
                            tenantId = res.tenantId,
                            monthlyFee = res.monthlyFee,
                            orderQuota = res.orderQuota,
                            planLockUntil = res.planLockUntil,
                            mlsCredential = _state.value.mlsCredential.copy(
                                boardName = "MLS ID: $cleanMlsId",
                                lastSyncedStatus = "MLS ID saved on server"
                            ),
                            syncStatusMessage = buildString {
                                append("Account created (${res.planTier}).")
                                if (res.monthlyFee != null) append(" Fee: $${res.monthlyFee.toInt()}/mo.")
                                if (res.orderQuota != null) append(" Quota: ${res.orderQuota}.")
                                if (res.planLockUntil.isNotBlank()) append(" Locked until ${res.planLockUntil}.")
                            }
                        )
                        val extra = buildList {
                            add("MLS ID: $cleanMlsId")
                            if (cleanPhone.isNotBlank()) add("Phone: $cleanPhone")
                            if (cleanAddress.isNotBlank()) add("Address: $cleanAddress")
                            add("Plan: ${res.planTier}")
                            if (res.planLockUntil.isNotBlank()) add("Locked until: ${res.planLockUntil}")
                        }.joinToString(" • ")
                        prependLog("Signup", "New account for $displayFullName ($cleanBrokerage, ${res.email}) — $extra")
                        onComplete()
                        refreshRealtorWorkspace()
                    },
                    onFailure = { err ->
                        _state.value = _state.value.copy(
                            authErrorMessage = err.localizedMessage ?: "Signup failed."
                        )
                    }
                )
            } finally {
                _state.value = _state.value.copy(isAuthBusy = false)
            }
        }
    }

    fun logout() {
        _state.value = _state.value.copy(
            runnerRouteToken = "",
            runnerId = "",
            routeStops = emptyList(),
            syncErrorMessage = null,
            syncStatusMessage = null,
            agentErrorMessage = null,
            agentStatusMessage = null
        )
    }

    fun refreshAdminWorkspace() {
        viewModelScope.launch {
            val tid = _state.value.tenantId
            val caller = _state.value.currentUserEmail
            _state.value = _state.value.copy(isSyncing = true, syncErrorMessage = null)
            try {
                val errors = mutableListOf<String>()

                val health = apiClient.checkHealth().getOrNull()
                if (health != null) {
                    val routing = if (health.mapboxConfigured || health.vroomConfigured) "Routing Ready" else "Straight-line Routing"
                    _state.value = _state.value.copy(
                        serverOnline = health.ok,
                        serverStatusText = if (health.ok) "Connected • $routing" else health.message
                    )
                }

                val ordersRes = apiClient.getAdminOrders(tid)
                val draftsMap = apiClient.getDrafts(tid).getOrDefault(emptyMap())
                ordersRes.fold(
                    onSuccess = { list ->
                        val merged = list.map { ord ->
                            val existing = _state.value.orders.firstOrNull { it.id == ord.id }
                            ord.copy(
                                generatedReportText = draftsMap[ord.id]
                                    ?: existing?.generatedReportText
                                    ?: ord.generatedReportText,
                                mlsDataSummary = existing?.mlsDataSummary ?: ord.mlsDataSummary,
                                qcFindingsText = existing?.qcFindingsText ?: ord.qcFindingsText,
                                mlsNumber = ord.mlsNumber.ifBlank { existing?.mlsNumber.orEmpty() },
                                submissionCount = existing?.submissionCount ?: ord.submissionCount
                            )
                        }
                        _state.value = _state.value.copy(orders = merged)
                    },
                    onFailure = { errors.add("Orders: ${it.localizedMessage}") }
                )

                apiClient.getAdminRunners(tid).fold(
                    onSuccess = { _state.value = _state.value.copy(runners = it) },
                    onFailure = { errors.add("Runners: ${it.localizedMessage}") }
                )

                apiClient.getAdminVendors(tid).fold(
                    onSuccess = { _state.value = _state.value.copy(vendorCredentials = it) },
                    onFailure = { errors.add("Vendors: ${it.localizedMessage}") }
                )

                apiClient.getPivotSettings(tid).fold(
                    onSuccess = { auto ->
                        _state.value = _state.value.copy(submissionPreference = if (auto) "auto" else "review")
                    },
                    onFailure = { /* non-fatal */ }
                )

                apiClient.getPivotPlans(tid).fold(
                    onSuccess = { response ->
                        if (response.tiers.isNotEmpty()) {
                            _state.value = _state.value.copy(
                                planTiers = response.tiers,
                                payPerOrderPlan = response.payPerOrderPlan
                            )
                        }
                    },
                    onFailure = { errors.add("Plans: ${it.localizedMessage}") }
                )

                apiClient.listInvites(tid, caller).fold(
                    onSuccess = { invites ->
                        val realtors = invites
                            .filter { it.role.equals("realtor", ignoreCase = true) }
                            .map { it.email.substringBefore("@").replaceFirstChar { c -> c.uppercase() } to it.email }
                        _state.value = _state.value.copy(
                            invites = invites,
                            compRealtors = realtors
                        )
                    },
                    onFailure = { /* caller may not be owner email yet */ }
                )

                if (errors.isNotEmpty()) {
                    _state.value = _state.value.copy(syncErrorMessage = errors.joinToString("\n"))
                } else {
                    _state.value = _state.value.copy(syncStatusMessage = "Synced with server at ${nowLabel()}.")
                }
            } finally {
                _state.value = _state.value.copy(isSyncing = false)
            }
        }
    }

    fun refreshRealtorWorkspace() {
        viewModelScope.launch {
            val tid = _state.value.tenantId
            _state.value = _state.value.copy(isSyncing = true, syncErrorMessage = null)
            try {
                val errors = mutableListOf<String>()
                val draftsMap = apiClient.getDrafts(tid).getOrDefault(emptyMap())

                apiClient.getPivotOrders(tid).fold(
                    onSuccess = { list ->
                        val merged = list.map { ord ->
                            val existing = _state.value.orders.firstOrNull { it.id == ord.id }
                            ord.copy(
                                generatedReportText = draftsMap[ord.id]
                                    ?: existing?.generatedReportText
                                    ?: ord.generatedReportText
                            )
                        }
                        _state.value = _state.value.copy(orders = merged)
                    },
                    onFailure = { errors.add("Orders: ${it.localizedMessage}") }
                )

                apiClient.getPivotCredentials(tid).fold(
                    onSuccess = { _state.value = _state.value.copy(vendorCredentials = it) },
                    onFailure = { errors.add("Vault: ${it.localizedMessage}") }
                )

                apiClient.getPivotSettings(tid).fold(
                    onSuccess = { auto ->
                        _state.value = _state.value.copy(submissionPreference = if (auto) "auto" else "review")
                    },
                    onFailure = { errors.add("Settings: ${it.localizedMessage}") }
                )

                if (errors.isNotEmpty()) {
                    _state.value = _state.value.copy(syncErrorMessage = errors.joinToString("\n"))
                }
            } finally {
                _state.value = _state.value.copy(isSyncing = false)
            }
        }
    }

    fun refreshRunnerBoard(routeTokenOverride: String = "") {
        val token = routeTokenOverride.ifBlank { _state.value.runnerRouteToken }
        if (token.isBlank()) {
            _state.value = _state.value.copy(
                syncErrorMessage = "No runner board token assigned to this account yet."
            )
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(isSyncing = true, syncErrorMessage = null)
            try {
                apiClient.getRunnerBoard(token).fold(
                    onSuccess = { orders ->
                        _state.value = _state.value.copy(
                            orders = orders,
                            runnerRouteToken = token,
                            syncStatusMessage = "Loaded ${orders.size} assigned order(s)."
                        )
                    },
                    onFailure = { err ->
                        _state.value = _state.value.copy(
                            syncErrorMessage = "Runner board error: ${err.localizedMessage ?: "Failed to load orders."}"
                        )
                    }
                )
            } finally {
                _state.value = _state.value.copy(isSyncing = false)
            }
        }
    }

    fun setSubmissionPreference(pref: String) {
        val isAuto = pref == "auto"
        _state.value = _state.value.copy(submissionPreference = pref, syncErrorMessage = null)
        viewModelScope.launch {
            apiClient.updatePivotSettings(_state.value.tenantId, isAuto).fold(
                onSuccess = { saved ->
                    val label = if (saved) "Auto BPO Processing (Direct Auto-Submit)" else "Review First Before Submitting"
                    _state.value = _state.value.copy(
                        submissionPreference = if (saved) "auto" else "review",
                        syncStatusMessage = "Saved preference: $label"
                    )
                    prependLog("Processing Preference", "Saved auto_submit=$saved on server.")
                },
                onFailure = { err ->
                    _state.value = _state.value.copy(
                        syncErrorMessage = "Could not save setting: ${err.localizedMessage}"
                    )
                }
            )
        }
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

    fun savePortalCredentialToServer(
        portalKey: String,
        username: String,
        password: String
    ) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isSyncing = true, syncErrorMessage = null)
            try {
                apiClient.savePivotCredential(
                    tenantId = _state.value.tenantId,
                    portalKey = portalKey,
                    username = username,
                    password = password
                ).fold(
                    onSuccess = {
                        prependLog("Vendor Vault", "Encrypted and saved $portalKey credentials on server.")
                        _state.value = _state.value.copy(
                            syncStatusMessage = "Portal credentials encrypted and saved."
                        )
                        apiClient.getPivotCredentials(_state.value.tenantId).onSuccess { list ->
                            _state.value = _state.value.copy(vendorCredentials = list)
                        }
                    },
                    onFailure = { err ->
                        _state.value = _state.value.copy(
                            syncErrorMessage = "Credential save failed: ${err.localizedMessage}"
                        )
                    }
                )
            } finally {
                _state.value = _state.value.copy(isSyncing = false)
            }
        }
    }

    fun saveAdminVendorRule(
        portalName: String,
        username: String,
        password: String,
        minFee: Double?,
        zipFilters: List<String>
    ) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isSyncing = true, syncErrorMessage = null)
            try {
                apiClient.upsertAdminVendor(
                    tenantId = _state.value.tenantId,
                    portalName = portalName,
                    username = username,
                    password = password,
                    minFee = minFee,
                    zipFilters = zipFilters
                ).fold(
                    onSuccess = { saved ->
                        prependLog("Vendor Rule", "Updated ${saved.vendorName} settings on server.")
                        _state.value = _state.value.copy(syncStatusMessage = "Saved ${saved.vendorName} rules.")
                        apiClient.getAdminVendors(_state.value.tenantId).onSuccess { list ->
                            _state.value = _state.value.copy(vendorCredentials = list)
                        }
                    },
                    onFailure = { err ->
                        _state.value = _state.value.copy(
                            syncErrorMessage = "Vendor update failed: ${err.localizedMessage}"
                        )
                    }
                )
            } finally {
                _state.value = _state.value.copy(isSyncing = false)
            }
        }
    }

    fun saveMlsCredential(boardName: String, endpointUrl: String, bearerToken: String) {
        val updated = MlsAccessCredential(
            boardName = boardName.trim().ifBlank { "RESO Web API MLS" },
            resoEndpointUrl = endpointUrl.trim(),
            bearerToken = bearerToken.trim(),
            lastSyncedStatus = "Loaded for Art MLS pulls"
        )
        _state.value = _state.value.copy(mlsCredential = updated)
        prependLog("MLS Vault", "Loaded MLS access credentials (${updated.boardName}).")
    }

    fun createRunnerOnServer(
        name: String,
        email: String,
        phone: String,
        ratePerOrder: Double,
        coveredZips: List<String>
    ) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isSyncing = true, syncErrorMessage = null)
            try {
                apiClient.createRunner(
                    tenantId = _state.value.tenantId,
                    name = name,
                    phone = phone,
                    email = email,
                    ratePerOrder = ratePerOrder,
                    coveredZips = coveredZips
                ).fold(
                    onSuccess = { runner ->
                        _state.value = _state.value.copy(
                            runners = listOf(runner) + _state.value.runners,
                            syncStatusMessage = "Created runner ${runner.name} on server."
                        )
                        prependLog("Runner Created", "Added ${runner.name} covering ZIPs ${runner.coveredZips.joinToString(", ")}.")
                        // Also generate a PIVOT invite token if email is provided
                        if (email.isNotBlank()) {
                            apiClient.createInvite(
                                tenantId = _state.value.tenantId,
                                callerEmail = _state.value.currentUserEmail,
                                inviteeEmail = email,
                                role = "photo_runner"
                            ).onSuccess { invite ->
                                _state.value = _state.value.copy(
                                    lastOneTimeInviteEmail = invite.email,
                                    lastOneTimeInviteToken = invite.token
                                )
                                refreshAdminWorkspace()
                            }
                        }
                    },
                    onFailure = { err ->
                        _state.value = _state.value.copy(
                            syncErrorMessage = "Failed to add runner: ${err.localizedMessage}"
                        )
                    }
                )
            } finally {
                _state.value = _state.value.copy(isSyncing = false)
            }
        }
    }

    fun inviteRealtorOnServer(email: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isSyncing = true, syncErrorMessage = null)
            try {
                apiClient.createInvite(
                    tenantId = _state.value.tenantId,
                    callerEmail = _state.value.currentUserEmail,
                    inviteeEmail = email,
                    role = "realtor"
                ).fold(
                    onSuccess = { invite ->
                        _state.value = _state.value.copy(
                            lastOneTimeInviteEmail = invite.email,
                            lastOneTimeInviteToken = invite.token,
                            syncStatusMessage = "Invite created for ${invite.email}."
                        )
                        prependLog("Realtor Invite", "Created Realtor invite for ${invite.email}.")
                        refreshAdminWorkspace()
                    },
                    onFailure = { err ->
                        _state.value = _state.value.copy(
                            syncErrorMessage = "Invite failed: ${err.localizedMessage}"
                        )
                    }
                )
            } finally {
                _state.value = _state.value.copy(isSyncing = false)
            }
        }
    }

    fun createOrderOnServer(
        address: String,
        portalName: String,
        zipCode: String,
        orderType: String,
        fee: Double?,
        dueDateIso: String?,
        accessNotes: String?
    ) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isSyncing = true, syncErrorMessage = null)
            try {
                apiClient.createOrder(
                    tenantId = _state.value.tenantId,
                    portalName = portalName,
                    propertyAddress = address,
                    zipCode = zipCode,
                    orderType = orderType,
                    fee = fee,
                    dueDateIso = dueDateIso,
                    accessNotes = accessNotes
                ).fold(
                    onSuccess = { order ->
                        _state.value = _state.value.copy(
                            orders = listOf(order) + _state.value.orders,
                            syncStatusMessage = "Order created on server: ${order.address}"
                        )
                        prependLog("New Order", "Created ${order.reportType} order for ${order.address} (${order.clientLender}).")
                    },
                    onFailure = { err ->
                        _state.value = _state.value.copy(
                            syncErrorMessage = "Create order failed: ${err.localizedMessage}"
                        )
                    }
                )
            } finally {
                _state.value = _state.value.copy(isSyncing = false)
            }
        }
    }

    fun uploadOrderPhoto(
        orderId: String,
        slotKey: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ) {
        val routeToken = _state.value.runnerRouteToken.ifBlank {
            val assignedRunnerId = _state.value.orders.firstOrNull { it.id == orderId }?.assignedRunnerId
            _state.value.runners.firstOrNull { it.id == assignedRunnerId }?.routeToken
                ?: _state.value.runners.firstOrNull { it.routeToken.isNotBlank() }?.routeToken.orEmpty()
        }
        if (routeToken.isBlank()) {
            _state.value = _state.value.copy(
                syncErrorMessage = "No runner route token available to upload photos for this order."
            )
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(isUploadingPhoto = true, syncErrorMessage = null)
            try {
                apiClient.uploadRunnerPhoto(
                    routeToken = routeToken,
                    orderId = orderId,
                    slotKey = slotKey,
                    fileName = fileName,
                    mimeType = mimeType,
                    bytes = bytes
                ).fold(
                    onSuccess = { uploaded ->
                        _state.value = _state.value.copy(
                            syncStatusMessage = "Uploaded $slotKey photo."
                        )
                        prependLog("Photo Upload", "Uploaded $slotKey photo for order $orderId.")
                        apiClient.getRunnerOrderDetail(routeToken, orderId).onSuccess { detail ->
                            updateOrderById(orderId) { current ->
                                current.copy(
                                    photos = detail.photos,
                                    checklistItems = detail.checklistItems
                                )
                            }
                        }
                        if (uploaded.photoId.isNotBlank()) {
                            runServerPhotoQualityCheck(routeToken, orderId, uploaded.photoId)
                        }
                    },
                    onFailure = { err ->
                        _state.value = _state.value.copy(
                            syncErrorMessage = "Photo upload failed: ${err.localizedMessage}"
                        )
                    }
                )
            } finally {
                _state.value = _state.value.copy(isUploadingPhoto = false)
            }
        }
    }

    fun checkPhotoQuality(orderId: String, photoId: String) {
        val routeToken = _state.value.runnerRouteToken.ifBlank {
            _state.value.runners.firstOrNull { it.routeToken.isNotBlank() }?.routeToken.orEmpty()
        }
        if (routeToken.isBlank()) {
            _state.value = _state.value.copy(syncErrorMessage = "No runner route token available.")
            return
        }
        viewModelScope.launch {
            runServerPhotoQualityCheck(routeToken, orderId, photoId)
        }
    }

    private suspend fun runServerPhotoQualityCheck(routeToken: String, orderId: String, photoId: String) {
        apiClient.runPhotoVisionCheck(routeToken, orderId, photoId).fold(
            onSuccess = { summary ->
                updateOrderById(orderId) { ord ->
                    ord.copy(
                        photos = ord.photos.map {
                            if (it.id == photoId) it.copy(visionCheckSummary = summary) else it
                        }
                    )
                }
                _state.value = _state.value.copy(syncStatusMessage = "Photo check: $summary")
            },
            onFailure = { err ->
                _state.value = _state.value.copy(
                    syncErrorMessage = "Photo check failed: ${err.localizedMessage}"
                )
            }
        )
    }

    fun loadOptimizedRoute(lat: Double, lng: Double) {
        val activeRunnerId = _state.value.runnerId.ifBlank {
            _state.value.runners.firstOrNull { it.isActive }?.id.orEmpty()
        }
        if (activeRunnerId.isBlank()) {
            _state.value = _state.value.copy(
                syncErrorMessage = "No active runner profile found to compute a route."
            )
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoadingRoute = true, syncErrorMessage = null)
            try {
                apiClient.getOptimizedRoute(
                    tenantId = _state.value.tenantId,
                    runnerId = activeRunnerId,
                    lat = lat,
                    lng = lng
                ).fold(
                    onSuccess = { stops ->
                        _state.value = _state.value.copy(
                            routeStops = stops,
                            syncStatusMessage = "Loaded ${stops.size} routed stop(s)."
                        )
                    },
                    onFailure = { err ->
                        _state.value = _state.value.copy(
                            syncErrorMessage = "Route error: ${err.localizedMessage}"
                        )
                    }
                )
            } finally {
                _state.value = _state.value.copy(isLoadingRoute = false)
            }
        }
    }

    fun toggleOrderAutoAccept(orderId: String) {
        val order = _state.value.orders.firstOrNull { it.id == orderId } ?: return
        val next = !order.autoAcceptEnabled
        val targetStatus = if (next) "accepted" else "canceled"
        updateOrderById(orderId) { it.copy(autoAcceptEnabled = next, serverStatus = targetStatus) }
        viewModelScope.launch {
            apiClient.updateOrderStatus(_state.value.tenantId, orderId, targetStatus).onFailure { err ->
                _state.value = _state.value.copy(
                    syncErrorMessage = "Status update failed: ${err.localizedMessage}"
                )
            }
        }
    }

    fun updateOrderFromField(updatedOrder: PivotOrder, completedPhotos: Boolean) {
        val currentPref = _state.value.submissionPreference
        val finalOrder = if (completedPhotos) {
            updatedOrder.copy(
                status = PivotOrderStatus.IN_PROGRESS.name,
                serverStatus = "photos_received",
                payoutStatus = if (currentPref == "auto") "Running Auto BPO Processing" else "Preparing Draft for Review"
            )
        } else {
            updatedOrder
        }
        updateOrderById(finalOrder.id) { finalOrder }
        if (completedPhotos) {
            viewModelScope.launch {
                apiClient.updateOrderStatus(_state.value.tenantId, finalOrder.id, "photos_received")
            }
            prependLog(
                "Photos Complete",
                "${finalOrder.inspectorName} completed ${finalOrder.photos.size} photo(s) for ${finalOrder.address}."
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
                serverStatus = "submitted",
                submissionCount = nextCount,
                payoutStatus = "Approved & Submitted (#$nextCount) • Monitoring QC"
            )
        }
        viewModelScope.launch {
            apiClient.updateOrderStatus(_state.value.tenantId, orderId, "submitted")
        }
        prependLog("Realtor Approval", "Approved and submitted ${order.reportType} (#$nextCount) for ${order.address}.")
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
                executeMlsPull(initialOrder, mlsNumberOverride)

                val afterMls = _state.value.orders.firstOrNull { it.id == orderId } ?: return@launch
                _state.value = _state.value.copy(
                    agentBusyAction = "Step 2/4: Drafting ${afterMls.reportType} report...",
                    agentStreamingText = ""
                )
                if (!executeDraftReport(afterMls)) return@launch

                val afterDraft = _state.value.orders.firstOrNull { it.id == orderId } ?: return@launch
                _state.value = _state.value.copy(
                    agentBusyAction = "Step 3/4: Running pre-submission QC...",
                    agentStreamingText = ""
                )
                if (!executePreSubmitQc(afterDraft)) return@launch

                val isAuto = _state.value.submissionPreference == "auto"
                if (isAuto) {
                    val latest = _state.value.orders.firstOrNull { it.id == orderId } ?: return@launch
                    val firstSub = latest.submissionCount + 1
                    updateOrderById(orderId) {
                        it.copy(
                            status = PivotOrderStatus.AUTO_SUBMITTED.name,
                            serverStatus = "submitted",
                            submissionCount = firstSub,
                            payoutStatus = "Auto-Submitted (#$firstSub) • Checking Post-Submit QC"
                        )
                    }
                    apiClient.updateOrderStatus(_state.value.tenantId, orderId, "submitted")
                    prependLog("Art • Auto-Submitted", "Auto-submitted ${latest.reportType} (#$firstSub) for ${latest.address}.")

                    _state.value = _state.value.copy(
                        agentBusyAction = "Step 4/4: Post-submit QC, fix & resubmit...",
                        agentStreamingText = ""
                    )
                    val submittedOrder = _state.value.orders.firstOrNull { it.id == orderId } ?: return@launch
                    executePostSubmitQcAndResubmit(submittedOrder)
                    _state.value = _state.value.copy(
                        agentStatusMessage = "Full Auto BPO pipeline completed for ${latest.address}."
                    )
                } else {
                    val latest = _state.value.orders.firstOrNull { it.id == orderId } ?: return@launch
                    updateOrderById(orderId) {
                        it.copy(
                            status = PivotOrderStatus.COMPLETED.name,
                            serverStatus = "ai_drafted",
                            payoutStatus = "Ready for Realtor Review"
                        )
                    }
                    apiClient.updateOrderStatus(_state.value.tenantId, orderId, "ai_drafted")
                    prependLog("Art • Ready for Review", "Paused for Realtor approval on ${latest.address}.")
                    _state.value = _state.value.copy(
                        agentStatusMessage = "Paused at Review First: draft ready for Realtor approval."
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Full pipeline timed out", e)
                _state.value = _state.value.copy(agentErrorMessage = "Agent pipeline timed out. Please retry.")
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
                    updateOrderById(order.id) { it.copy(mlsNumber = pulled.mlsNumber, mlsDataSummary = summary) }
                    _state.value = _state.value.copy(
                        mlsCredential = mlsCred.copy(lastSyncedStatus = "Last pull succeeded at ${nowLabel()}"),
                        agentStatusMessage = "Pulled live RESO MLS data for #${pulled.mlsNumber}."
                    )
                    prependLog("Art • MLS Pull", "Pulled RESO MLS #${pulled.mlsNumber} for ${order.address}.")
                    true
                },
                onFailure = { err ->
                    _state.value = _state.value.copy(
                        agentErrorMessage = "MLS pull failed: ${err.localizedMessage ?: "Check endpoint URL, token, and MLS ID."}"
                    )
                    false
                }
            )
        } else {
            mlsClient.lookupAddress(order.address).fold(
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
                        _state.value = _state.value.copy(agentStatusMessage = "Verified property coordinates.")
                        prependLog("Art • Address Pull", "Verified address & coordinates for ${order.address}.")
                        true
                    } else {
                        _state.value = _state.value.copy(agentErrorMessage = "No address matches found for ${order.address}.")
                        false
                    }
                },
                onFailure = { err ->
                    _state.value = _state.value.copy(agentErrorMessage = "Property lookup failed: ${err.localizedMessage}")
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
                _state.value = _state.value.copy(agentErrorMessage = "Report drafting timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(agentErrorMessage = e.localizedMessage ?: "Report drafting failed.")
            } finally {
                _state.value = _state.value.copy(agentBusyOrderId = null, agentBusyAction = null, agentStreamingText = "")
            }
        }
    }

    private suspend fun executeDraftReport(order: PivotOrder): Boolean {
        val checklistSummary = order.checklistItems.joinToString("\n") {
            "- ${it.category}: ${if (it.isCompleted) "Completed" else "Pending"}"
        }
        val photoSummary = if (order.photos.isEmpty()) "No photos attached yet." else order.photos.joinToString("\n") {
            "- [${it.category}] ${it.notes.ifBlank { it.photoUrl }} ${if (it.visionCheckSummary.isNotBlank()) "(Check: ${it.visionCheckSummary})" else ""}"
        }
        val prompt = """
            You are Art, the PIVOT Admin AI Operations Agent preparing a formal ${order.reportType} report behind the scenes for a Realtor.
            Order Details:
            - Property: ${order.address}
            - Vendor/Client: ${order.clientLender}
            - Assignment Type: ${order.inspectionType}
            - Fee: $${order.fee.toInt()} | Due: ${order.dueDate}
            MLS / Property Verification Data:
            ${order.mlsDataSummary.ifBlank { "No MLS listing data pulled yet." }}
            Checklist Status:
            $checklistSummary
            Field Photo Observations:
            $photoSummary

            Produce a concise, structured institutional ${order.reportType} draft with:
            1. Executive Summary & Occupancy/Exterior Condition
            2. Property Specs & MLS Verification Notes (clearly note missing MLS fields—never fabricate facts)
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
                serverStatus = "ai_drafted",
                payoutStatus = if (pref == "auto") "Draft Ready (Auto Mode)" else "Ready for Realtor Review"
            )
        }
        apiClient.updateOrderStatus(_state.value.tenantId, order.id, "ai_drafted")
        _state.value = _state.value.copy(agentStatusMessage = "${order.reportType} report drafted for ${order.address}.")
        prependLog("Art • ${order.reportType} Draft", "Completed ${order.reportType} draft for ${order.address}.")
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
                _state.value = _state.value.copy(agentErrorMessage = "QC check timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(agentErrorMessage = e.localizedMessage ?: "QC check failed.")
            } finally {
                _state.value = _state.value.copy(agentBusyOrderId = null, agentBusyAction = null, agentStreamingText = "")
            }
        }
    }

    private suspend fun executePreSubmitQc(order: PivotOrder): Boolean {
        val prompt = """
            You are Art, the PIVOT Admin Quality Control (QC) Agent auditing a ${order.reportType} report before vendor submission.
            Property: ${order.address} | Vendor: ${order.clientLender}
            Completed Checklist Items: ${order.checklistItems.count { it.isCompleted }} / ${order.checklistItems.size}
            Missing Items: ${order.checklistItems.filter { !it.isCompleted }.joinToString(", ") { it.category }.ifBlank { "None" }}
            Attached Photos: ${order.photos.size}
            MLS Summary: ${order.mlsDataSummary.ifBlank { "Not pulled" }}
            Draft Report:
            ${order.generatedReportText.ifBlank { "No report drafted yet." }}

            Return a crisp QC audit with:
            - Overall Status: PASS or ACTION NEEDED
            - Specific QC findings
            - Exact remediation actions required before submitting to ${order.clientLender}.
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
        prependLog("Art • Pre-Submit QC", "Completed pre-submission QC audit for ${order.address}.")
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
                serverStatus = "submitted",
                submissionCount = nextCount,
                payoutStatus = "${if (isAuto) "Auto-Submitted" else "Submitted"} (#$nextCount) • Monitoring QC"
            )
        }
        viewModelScope.launch {
            apiClient.updateOrderStatus(_state.value.tenantId, orderId, "submitted")
        }
        _state.value = _state.value.copy(agentStatusMessage = "Marked ${order.reportType} submitted (#$nextCount).")
        prependLog("Art • Report Submitted", "Submitted ${order.reportType} (#$nextCount) for ${order.address}.")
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
                _state.value = _state.value.copy(agentErrorMessage = "Post-submission QC timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(agentErrorMessage = e.localizedMessage ?: "Post-submission QC failed.")
            } finally {
                _state.value = _state.value.copy(agentBusyOrderId = null, agentBusyAction = null, agentStreamingText = "")
            }
        }
    }

    private suspend fun executePostSubmitQcAndResubmit(order: PivotOrder): Boolean {
        val prompt = """
            You are Art, the PIVOT Admin Post-Submission QC & Resubmission Agent.
            This ${order.reportType} report for "${order.address}" (${order.clientLender}) has already been submitted (#${order.submissionCount.coerceAtLeast(1)}).
            Check for any post-submission QC issues, then produce:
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
                serverStatus = "submitted",
                submissionCount = newCount,
                payoutStatus = "QC Fixed & Resubmitted (#$newCount)"
            )
        }
        apiClient.updateOrderStatus(_state.value.tenantId, order.id, "submitted")
        _state.value = _state.value.copy(agentStatusMessage = "Post-submit QC fixed & resubmitted (#$newCount).")
        prependLog("Art • QC Fixed & Resubmitted", "Resolved post-submit QC & resubmitted ${order.reportType} (#$newCount) for ${order.address}.")
        return true
    }
}
