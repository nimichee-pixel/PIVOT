package com.example.data.remote

import android.net.Uri
import com.example.data.model.PayPerOrderPlan
import com.example.data.model.PivotChecklistItem
import com.example.data.model.PivotInvite
import com.example.data.model.PivotLoginResult
import com.example.data.model.PivotOrder
import com.example.data.model.PivotOrderStatus
import com.example.data.model.PivotPhotoItem
import com.example.data.model.PivotPlanTier
import com.example.data.model.PivotRouteStop
import com.example.data.model.PivotRunnerProfile
import com.example.data.model.VendorCredential
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class ServerHealthInfo(
    val ok: Boolean,
    val message: String,
    val mapboxConfigured: Boolean = false,
    val vroomConfigured: Boolean = false
)

class PivotApiHttpException(
    val statusCode: Int,
    override val message: String
) : IOException(message)

data class SignupResult(
    val tenantId: String,
    val email: String,
    val planTier: String,
    val message: String,
    val monthlyFee: Double? = null,
    val orderQuota: Int? = null,
    val planLockUntil: String = ""
)

data class PivotPlansResponse(
    val tiers: List<PivotPlanTier>,
    val payPerOrderPlan: PayPerOrderPlan
)

data class BillingEvaluationResult(
    val tenantId: String,
    val currentPlan: String,
    val recommendedPlan: String,
    val monthlyOrderCount: Int,
    val actionTaken: String,
    val lockedUntil: String,
    val message: String
)

data class ServerMlsLookupResult(
    val mlsId: String,
    val firstName: String,
    val lastName: String,
    val email: String,
    val phone: String,
    val office: String,
    val businessName: String,
    val address: String
)

data class InviteCreateResult(
    val email: String,
    val role: String,
    val token: String,
    val status: String
)

data class PhotoUploadResult(
    val photoId: String,
    val slotKey: String,
    val photoUrl: String,
    val message: String
)

/**
 * HTTP client for the live PIVOT DigitalOcean FastAPI + PostgreSQL backend.
 * Uses resilient JSONObject/JSONArray parsing so minor schema wrapper changes
 * never crash the client, and surfaces real HTTP/server errors transparently.
 */
class PivotApiClient(
    val baseUrl: String = DEFAULT_BASE_URL,
    val defaultTenantId: String = DEFAULT_TENANT_ID
) {
    companion object {
        const val DEFAULT_BASE_URL = "http://157.230.9.130:8001"
        const val DEFAULT_TENANT_ID = "4d68df8b-9de4-411a-a529-086ce00dbce4"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun cleanBase(): String = baseUrl.trim().trimEnd('/')

    private fun encodeQuery(value: String): String = Uri.encode(value)

    private fun buildUrl(path: String, query: Map<String, String> = emptyMap()): String {
        val base = "${cleanBase()}$path"
        if (query.isEmpty()) return base
        val qs = query.entries.joinToString("&") { (k, v) ->
            "${encodeQuery(k)}=${encodeQuery(v)}"
        }
        return "$base?$qs"
    }

    private suspend fun executeJson(
        method: String,
        url: String,
        bodyJson: JSONObject? = null,
        headers: Map<String, String> = emptyMap()
    ): String = executeRawJson(method, url, bodyJson?.toString(), headers)

    private suspend fun executeRawJson(
        method: String,
        url: String,
        rawJsonBody: String?,
        headers: Map<String, String> = emptyMap()
    ): String = withContext(Dispatchers.IO) {
        val builder = Request.Builder().url(url)
        headers.forEach { (k, v) ->
            if (v.isNotBlank()) builder.header(k, v)
        }
        when (method.uppercase()) {
            "GET" -> builder.get()
            "POST" -> builder.post((rawJsonBody ?: "{}").toRequestBody(JSON_MEDIA_TYPE))
            "PUT" -> builder.put((rawJsonBody ?: "{}").toRequestBody(JSON_MEDIA_TYPE))
            else -> throw IllegalArgumentException("Unsupported method: $method")
        }
        client.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = extractErrorMessage(raw, response.code)
                throw PivotApiHttpException(response.code, detail)
            }
            raw
        }
    }

    private fun extractErrorMessage(rawBody: String, code: Int): String {
        val fallback = "Server returned HTTP $code"
        if (rawBody.isBlank()) return fallback
        return try {
            val obj = JSONObject(rawBody)
            when (val detail = obj.opt("detail")) {
                is String -> "HTTP $code: $detail"
                is JSONArray -> {
                    val first = detail.optJSONObject(0)
                    val msg = first?.optString("msg").orEmpty()
                    if (msg.isNotBlank()) "HTTP $code: $msg" else fallback
                }
                else -> obj.optString("message").ifBlank { obj.optString("error").ifBlank { fallback } }
            }
        } catch (_: Exception) {
            "HTTP $code: ${rawBody.take(160)}"
        }
    }

    private fun extractArray(raw: String, vararg candidateKeys: String): JSONArray {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return JSONArray()
        if (trimmed.startsWith("[")) return JSONArray(trimmed)
        val obj = JSONObject(trimmed)
        for (key in candidateKeys) {
            val arr = obj.optJSONArray(key)
            if (arr != null) return arr
        }
        val keys = obj.keys()
        while (keys.hasNext()) {
            val arr = obj.optJSONArray(keys.next())
            if (arr != null) return arr
        }
        return JSONArray()
    }

    private fun JSONObject.firstString(vararg keys: String): String {
        for (k in keys) {
            if (has(k) && !isNull(k)) {
                val v = optString(k, "").trim()
                if (v.isNotBlank() && v != "null") return v
            }
        }
        return ""
    }

    private fun JSONObject.firstDouble(vararg keys: String): Double {
        for (k in keys) {
            if (has(k) && !isNull(k)) {
                val num = optDouble(k, Double.NaN)
                if (!num.isNaN()) return num
                val parsed = optString(k, "").replace("$", "").replace(",", "").toDoubleOrNull()
                if (parsed != null) return parsed
            }
        }
        return 0.0
    }

    private fun JSONObject.firstStringList(vararg keys: String): List<String> {
        for (k in keys) {
            val arr = optJSONArray(k)
            if (arr != null) {
                return buildList {
                    for (i in 0 until arr.length()) {
                        val s = arr.optString(i, "").trim()
                        if (s.isNotBlank()) add(s)
                    }
                }
            }
            val csv = optString(k, "").trim()
            if (csv.isNotBlank() && csv != "null") {
                return csv.split(",").map { it.trim() }.filter { it.isNotBlank() }
            }
        }
        return emptyList()
    }

    private fun extractRouteTokenFromUrl(boardUrl: String): String {
        if (boardUrl.isBlank()) return ""
        val cleaned = boardUrl.trim().trimEnd('/')
        return cleaned.substringAfterLast("/runner/").substringAfterLast("/runner-board/").substringBefore("?").takeIf {
            it.isNotBlank() && it != cleaned
        } ?: ""
    }

    private fun normalizePortalLabel(portal: String): String = when (portal.lowercase()) {
        "groundworks" -> "GroundWorks Valuation"
        "class_valuation", "classvaluation" -> "Class Valuation"
        "clear_capital", "clearcapital" -> "Clear Capital"
        "servicelink" -> "ServiceLink"
        "singlesource" -> "SingleSource"
        else -> portal.replace('_', ' ').replaceFirstChar { it.uppercase() }.ifBlank { "Vendor Portal" }
    }

    suspend fun checkHealth(): Result<ServerHealthInfo> = runCatching {
        val raw = executeJson("GET", buildUrl("/health"))
        val obj = JSONObject(raw)
        val status = obj.firstString("status").ifBlank { "ok" }
        val ok = status.equals("ok", ignoreCase = true) || obj.optBoolean("ok", false)
        ServerHealthInfo(
            ok = ok,
            message = if (ok) "Server online" else "Server status: $status",
            mapboxConfigured = obj.optBoolean("mapbox_configured", obj.optBoolean("mapbox", false)),
            vroomConfigured = obj.optBoolean("vroom_configured", obj.optBoolean("vroom", false))
        )
    }

    suspend fun getPivotPlans(tenantId: String = defaultTenantId): Result<PivotPlansResponse> = runCatching {
        val raw = executeJson(
            method = "GET",
            url = buildUrl("/api/pivot/plans"),
            headers = mapOf("X-Tenant-ID" to tenantId)
        )
        parsePlansResponse(raw)
    }

    suspend fun updatePivotPlans(
        tenantId: String = defaultTenantId,
        callerEmail: String,
        tiers: List<PivotPlanTier>,
        payPerOrderPlan: PayPerOrderPlan
    ): Result<PivotPlansResponse> = runCatching {
        val bodyArray = JSONArray().apply {
            tiers.forEach { tier ->
                put(JSONObject().apply {
                    put("key", tier.id)
                    put("name", tier.name)
                    put("price", tier.monthlyPrice)
                    if (tier.orderMin != null) put("order_min", tier.orderMin) else put("order_min", JSONObject.NULL)
                    if (tier.orderMax != null) put("order_max", tier.orderMax) else put("order_max", JSONObject.NULL)
                    put("max_orders", tier.maxOrders)
                    put("bpo_rate", JSONObject.NULL)
                    put("pcr_rate", JSONObject.NULL)
                    put("lock_days", JSONObject.NULL)
                    put("benefits", JSONArray(tier.benefits))
                })
            }
            put(JSONObject().apply {
                put("key", "pay_per_order")
                put("name", "Pay Per Order")
                put("price", JSONObject.NULL)
                put("order_min", JSONObject.NULL)
                put("order_max", JSONObject.NULL)
                put("max_orders", JSONObject.NULL)
                put("bpo_rate", payPerOrderPlan.bpoRate)
                put("pcr_rate", payPerOrderPlan.pcrRate)
                put("lock_days", payPerOrderPlan.lockDays)
                put("benefits", JSONArray(payPerOrderPlan.benefits))
            })
        }
        val raw = executeRawJson(
            method = "PUT",
            url = buildUrl("/api/pivot/plans"),
            rawJsonBody = bodyArray.toString(),
            headers = mapOf(
                "X-Tenant-ID" to tenantId,
                "X-Caller-Email" to callerEmail.trim().lowercase()
            )
        )
        if (raw.trim().startsWith("{") || raw.trim().startsWith("[")) {
            parsePlansResponse(raw)
        } else {
            PivotPlansResponse(tiers = tiers, payPerOrderPlan = payPerOrderPlan)
        }
    }

    private fun parsePlansResponse(raw: String): PivotPlansResponse {
        val arr = extractArray(raw, "plans")
        val tiers = mutableListOf<PivotPlanTier>()
        var payPerOrder = PayPerOrderPlan()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val key = item.firstString("key", "id")
            val benefits = item.firstStringList("benefits")
            if (key == "pay_per_order") {
                val bpo = if (item.has("bpo_rate") && !item.isNull("bpo_rate")) item.optDouble("bpo_rate", 8.0).toInt() else 8
                val pcr = if (item.has("pcr_rate") && !item.isNull("pcr_rate")) item.optDouble("pcr_rate", 3.0).toInt() else 3
                val lockDays = if (item.has("lock_days") && !item.isNull("lock_days")) item.optInt("lock_days", 30) else 30
                payPerOrder = PayPerOrderPlan(
                    bpoRate = bpo,
                    pcrRate = pcr,
                    lockDays = lockDays,
                    benefits = benefits.ifEmpty { PayPerOrderPlan().benefits }
                )
            } else if (key.isNotBlank()) {
                val orderMin = if (item.has("order_min") && !item.isNull("order_min")) item.optInt("order_min") else null
                val orderMax = if (item.has("order_max") && !item.isNull("order_max")) item.optInt("order_max") else null
                val maxOrders = if (item.has("max_orders") && !item.isNull("max_orders")) item.optInt("max_orders") else (orderMax ?: 0)
                val price = if (item.has("price") && !item.isNull("price")) item.optDouble("price", 0.0).toInt() else 0
                val rangeLabel = when {
                    orderMin != null && orderMax != null && orderMin <= 1 -> "Up to $orderMax orders/mo"
                    orderMin != null && orderMax != null -> "$orderMin–$orderMax orders/mo"
                    maxOrders > 0 -> "Up to $maxOrders orders/mo"
                    else -> "Monthly plan"
                }
                tiers.add(
                    PivotPlanTier(
                        id = key,
                        name = item.firstString("name").ifBlank { key.replace('_', ' ').replaceFirstChar { it.uppercase() } },
                        monthlyPrice = price,
                        orderRangeLabel = rangeLabel,
                        maxOrders = maxOrders,
                        benefits = benefits,
                        orderMin = orderMin,
                        orderMax = orderMax
                    )
                )
            }
        }
        return PivotPlansResponse(tiers = tiers, payPerOrderPlan = payPerOrder)
    }

    suspend fun evaluateBilling(
        tenantId: String = defaultTenantId,
        apply: Boolean = false
    ): Result<BillingEvaluationResult> = runCatching {
        val payload = JSONObject().apply {
            put("tenant_id", tenantId)
            put("apply", apply)
        }
        val raw = executeJson(
            method = "POST",
            url = buildUrl("/api/pivot/billing/evaluate"),
            bodyJson = payload,
            headers = mapOf("X-Tenant-ID" to tenantId)
        )
        val obj = if (raw.trim().startsWith("{")) JSONObject(raw) else JSONObject()
        val currentPlan = obj.firstString("current_plan", "plan_tier", "plan")
        val recommendedPlan = obj.firstString("recommended_plan", "new_plan", "target_plan").ifBlank { currentPlan }
        val orderCount = when {
            obj.has("monthly_order_count") && !obj.isNull("monthly_order_count") -> obj.optInt("monthly_order_count")
            obj.has("order_count") && !obj.isNull("order_count") -> obj.optInt("order_count")
            else -> 0
        }
        val actionTaken = obj.firstString("action", "status", "result").ifBlank { "evaluated" }
        val lockedUntil = obj.firstString("plan_lock_until", "locked_until")
        val msg = obj.firstString("message", "reason").ifBlank {
            buildString {
                append("Orders this month: $orderCount • Current: $currentPlan")
                if (recommendedPlan.isNotBlank() && recommendedPlan != currentPlan) {
                    append(" • Recommended: $recommendedPlan")
                }
                if (lockedUntil.isNotBlank()) append(" • Locked until $lockedUntil")
            }
        }
        BillingEvaluationResult(
            tenantId = obj.firstString("tenant_id").ifBlank { tenantId },
            currentPlan = currentPlan,
            recommendedPlan = recommendedPlan,
            monthlyOrderCount = orderCount,
            actionTaken = actionTaken,
            lockedUntil = lockedUntil,
            message = msg
        )
    }

    suspend fun lookupMlsMember(
        mlsId: String,
        tenantId: String = defaultTenantId
    ): Result<ServerMlsLookupResult> = runCatching {
        val cleanId = mlsId.trim()
        require(cleanId.isNotBlank()) { "Enter your MLS ID # first." }
        val raw = try {
            executeJson(
                method = "GET",
                url = buildUrl("/api/pivot/mls-lookup", mapOf("mls_id" to cleanId)),
                headers = mapOf("X-Tenant-ID" to tenantId)
            )
        } catch (e: PivotApiHttpException) {
            when (e.statusCode) {
                503 -> throw PivotApiHttpException(503, "MLS lookup isn't configured on the server yet. Please type your details below — every field is editable.")
                404 -> throw PivotApiHttpException(404, "No MLS member found for ID #$cleanId. Please type your details below.")
                else -> throw e
            }
        }
        val obj = if (raw.trim().startsWith("{")) JSONObject(raw) else JSONObject()
        val office = obj.firstString("office")
        val businessName = obj.firstString("business_name").ifBlank { office }
        ServerMlsLookupResult(
            mlsId = obj.firstString("mls_id").ifBlank { cleanId },
            firstName = obj.firstString("first_name"),
            lastName = obj.firstString("last_name"),
            email = obj.firstString("email"),
            phone = obj.firstString("phone"),
            office = office,
            businessName = businessName,
            address = obj.firstString("address")
        )
    }

    suspend fun signup(
        businessName: String,
        email: String,
        planTier: String,
        promoCode: String = "",
        firstName: String = "",
        lastName: String = "",
        phone: String = "",
        address: String = "",
        mlsId: String = ""
    ): Result<SignupResult> = runCatching {
        val payload = JSONObject().apply {
            put("business_name", businessName.trim())
            put("email", email.trim())
            put("plan_tier", planTier.trim())
            if (firstName.isNotBlank()) put("first_name", firstName.trim())
            if (lastName.isNotBlank()) put("last_name", lastName.trim())
            if (phone.isNotBlank()) put("phone", phone.trim())
            if (address.isNotBlank()) put("address", address.trim())
            if (mlsId.isNotBlank()) put("mls_id", mlsId.trim())
            if (promoCode.isNotBlank()) put("promo_code", promoCode.trim().uppercase())
        }
        val raw = try {
            executeJson("POST", buildUrl("/api/pivot/signup"), payload)
        } catch (e: PivotApiHttpException) {
            when (e.statusCode) {
                400 -> throw PivotApiHttpException(400, "Selected plan tier is invalid. Please pick a plan from Pricing & Plans.")
                409 -> throw PivotApiHttpException(409, "An account with this email already exists. Try signing in instead.")
                else -> throw e
            }
        }
        val obj = if (raw.trim().startsWith("{")) JSONObject(raw) else JSONObject()
        val monthlyFee = if (obj.has("monthly_fee") && !obj.isNull("monthly_fee")) obj.optDouble("monthly_fee") else null
        val orderQuota = if (obj.has("order_quota") && !obj.isNull("order_quota")) obj.optInt("order_quota") else null
        SignupResult(
            tenantId = obj.firstString("tenant_id", "id").ifBlank { defaultTenantId },
            email = obj.firstString("email").ifBlank { email.trim() },
            planTier = obj.firstString("plan_tier", "plan").ifBlank { planTier },
            message = obj.firstString("message", "status").ifBlank { "Account created." },
            monthlyFee = monthlyFee,
            orderQuota = orderQuota,
            planLockUntil = obj.firstString("plan_lock_until", "locked_until")
        )
    }

    suspend fun login(email: String): Result<PivotLoginResult> = runCatching {
        val cleanEmail = email.trim().lowercase()
        require(cleanEmail.isNotBlank()) { "Enter your email address." }
        val payload = JSONObject().apply { put("email", cleanEmail) }
        val raw = executeJson("POST", buildUrl("/api/pivot/login"), payload)
        val obj = JSONObject(raw)
        val role = obj.firstString("role").lowercase().ifBlank { "realtor" }
        val tenantId = obj.firstString("tenant_id", "tenantId").ifBlank { defaultTenantId }
        val boardUrl = obj.firstString("board_url", "board_link", "runner_board_url", "runner_url")
        val routeToken = obj.firstString("route_token", "token")
            .ifBlank { extractRouteTokenFromUrl(boardUrl) }
        val displayName = obj.firstString("name", "display_name", "business_name")
            .ifBlank { cleanEmail.substringBefore("@").replaceFirstChar { it.uppercase() } }
        PivotLoginResult(
            email = cleanEmail,
            role = role,
            tenantId = tenantId,
            displayName = displayName,
            routeToken = routeToken,
            boardUrl = boardUrl
        )
    }

    suspend fun getRunnerByEmail(tenantId: String, email: String): Result<PivotRunnerProfile> = runCatching {
        val url = buildUrl(
            "/api/admin/runner-by-email",
            mapOf("tenant_id" to tenantId, "email" to email.trim())
        )
        val raw = executeJson("GET", url)
        val obj = JSONObject(raw)
        parseRunner(obj.optJSONObject("runner") ?: obj)
    }

    suspend fun getAdminRunners(tenantId: String): Result<List<PivotRunnerProfile>> = runCatching {
        val url = buildUrl("/api/admin/runners", mapOf("tenant_id" to tenantId))
        val raw = executeJson("GET", url)
        val arr = extractArray(raw, "runners", "items", "data")
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(parseRunner(obj))
            }
        }
    }

    suspend fun createRunner(
        tenantId: String,
        name: String,
        phone: String,
        email: String,
        ratePerOrder: Double,
        coveredZips: List<String>
    ): Result<PivotRunnerProfile> = runCatching {
        val payload = JSONObject().apply {
            put("tenant_id", tenantId)
            put("name", name.trim())
            if (phone.isNotBlank()) put("phone", phone.trim())
            if (email.isNotBlank()) put("email", email.trim())
            if (ratePerOrder > 0.0) put("rate_per_order", ratePerOrder)
            put("covered_zips", JSONArray(coveredZips))
            put("is_active", true)
        }
        val raw = executeJson("POST", buildUrl("/api/admin/runners"), payload)
        val obj = JSONObject(raw)
        parseRunner(obj.optJSONObject("runner") ?: obj)
    }

    suspend fun getAdminVendors(tenantId: String): Result<List<VendorCredential>> = runCatching {
        val url = buildUrl("/api/admin/vendors", mapOf("tenant_id" to tenantId))
        val raw = executeJson("GET", url)
        val arr = extractArray(raw, "vendors", "items", "data")
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(parseVendor(obj))
            }
        }
    }

    suspend fun upsertAdminVendor(
        tenantId: String,
        portalName: String,
        username: String,
        password: String,
        minFee: Double?,
        zipFilters: List<String>
    ): Result<VendorCredential> = runCatching {
        val payload = JSONObject().apply {
            put("tenant_id", tenantId)
            put("portal_name", portalName.trim())
            put("username", username.trim())
            if (password.isNotBlank()) put("password", password)
            if (minFee != null) put("min_fee", minFee)
            if (zipFilters.isNotEmpty()) put("zip_filters", JSONArray(zipFilters))
            put("is_active", true)
        }
        val raw = executeJson("POST", buildUrl("/api/admin/vendors"), payload)
        val obj = JSONObject(raw)
        parseVendor(obj.optJSONObject("vendor") ?: obj)
    }

    suspend fun getAdminOrders(tenantId: String): Result<List<PivotOrder>> = runCatching {
        val url = buildUrl("/api/admin/orders", mapOf("tenant_id" to tenantId))
        val raw = executeJson("GET", url)
        val arr = extractArray(raw, "orders", "items", "data")
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(parseOrder(obj))
            }
        }
    }

    suspend fun getPivotOrders(tenantId: String, limit: Int = 50, offset: Int = 0): Result<List<PivotOrder>> = runCatching {
        val url = buildUrl(
            "/api/pivot/orders",
            mapOf("limit" to limit.coerceIn(1, 200).toString(), "offset" to offset.coerceAtLeast(0).toString())
        )
        val raw = executeJson("GET", url, headers = mapOf("X-Tenant-ID" to tenantId))
        val arr = extractArray(raw, "orders", "items", "data")
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(parseOrder(obj))
            }
        }
    }

    suspend fun createOrder(
        tenantId: String,
        portalName: String,
        propertyAddress: String,
        zipCode: String,
        orderType: String,
        fee: Double?,
        dueDateIso: String?,
        accessNotes: String?
    ): Result<PivotOrder> = runCatching {
        val cleanZip = zipCode.filter { it.isDigit() }
        require(cleanZip.length == 5) { "ZIP code must be exactly 5 digits." }
        val normalizedType = if (orderType.equals("APPRAISAL", ignoreCase = true)) "APPRAISAL" else "BPO"
        val payload = JSONObject().apply {
            put("tenant_id", tenantId)
            put("portal_name", portalName.trim())
            put("property_address", propertyAddress.trim())
            put("zip_code", cleanZip)
            put("order_type", normalizedType)
            if (fee != null && fee > 0.0) put("fee", fee)
            if (!dueDateIso.isNullOrBlank()) put("due_date", dueDateIso.trim())
            if (!accessNotes.isNullOrBlank()) put("access_notes", accessNotes.trim())
        }
        val raw = executeJson("POST", buildUrl("/api/admin/orders"), payload)
        val obj = JSONObject(raw)
        parseOrder(obj.optJSONObject("order") ?: obj)
    }

    suspend fun updateOrderStatus(
        tenantId: String,
        orderId: String,
        serverStatus: String
    ): Result<Unit> = runCatching {
        val payload = JSONObject().apply {
            put("tenant_id", tenantId)
            put("status", serverStatus)
        }
        executeJson("POST", buildUrl("/api/admin/orders/${encodeQuery(orderId)}/status"), payload)
        Unit
    }

    suspend fun getPivotCredentials(tenantId: String): Result<List<VendorCredential>> = runCatching {
        val raw = executeJson(
            "GET",
            buildUrl("/api/pivot/credentials"),
            headers = mapOf("X-Tenant-ID" to tenantId)
        )
        val arr = extractArray(raw, "credentials", "portals", "items", "data")
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(parseVendor(obj))
            }
        }
    }

    suspend fun savePivotCredential(
        tenantId: String,
        portalKey: String,
        username: String,
        password: String
    ): Result<Unit> = runCatching {
        val cleanPortal = portalKey.trim().lowercase()
        require(cleanPortal == "groundworks" || cleanPortal == "class_valuation") {
            "Portal must be groundworks or class_valuation."
        }
        require(username.isNotBlank() && password.isNotBlank()) {
            "Enter both username and password."
        }
        val payload = JSONObject().apply {
            put("portal_name", cleanPortal)
            put("username", username.trim())
            put("password", password)
        }
        executeJson(
            "POST",
            buildUrl("/api/pivot/credentials"),
            payload,
            headers = mapOf("X-Tenant-ID" to tenantId)
        )
        Unit
    }

    suspend fun getPivotSettings(tenantId: String): Result<Boolean> = runCatching {
        val raw = executeJson(
            "GET",
            buildUrl("/api/pivot/settings"),
            headers = mapOf("X-Tenant-ID" to tenantId)
        )
        val obj = JSONObject(raw)
        obj.optBoolean("auto_submit", false)
    }

    suspend fun updatePivotSettings(tenantId: String, autoSubmit: Boolean): Result<Boolean> = runCatching {
        val payload = JSONObject().apply { put("auto_submit", autoSubmit) }
        val raw = executeJson(
            "PUT",
            buildUrl("/api/pivot/settings"),
            payload,
            headers = mapOf("X-Tenant-ID" to tenantId)
        )
        val obj = if (raw.trim().startsWith("{")) JSONObject(raw) else JSONObject()
        obj.optBoolean("auto_submit", autoSubmit)
    }

    suspend fun listInvites(tenantId: String, callerEmail: String): Result<List<PivotInvite>> = runCatching {
        val raw = executeJson(
            "GET",
            buildUrl("/api/pivot/admin"),
            headers = mapOf("X-Tenant-ID" to tenantId, "X-Caller-Email" to callerEmail)
        )
        val arr = extractArray(raw, "invites", "items", "data")
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    PivotInvite(
                        id = obj.firstString("id", "invite_id").ifBlank { "inv_$i" },
                        email = obj.firstString("email"),
                        role = obj.firstString("role").ifBlank { "photo_runner" },
                        status = obj.firstString("status").ifBlank { "pending" },
                        createdAt = obj.firstString("created_at", "createdAt")
                    )
                )
            }
        }
    }

    suspend fun createInvite(
        tenantId: String,
        callerEmail: String,
        inviteeEmail: String,
        role: String
    ): Result<InviteCreateResult> = runCatching {
        val normalizedRole = if (role.equals("realtor", ignoreCase = true)) "realtor" else "photo_runner"
        val payload = JSONObject().apply {
            put("email", inviteeEmail.trim())
            put("role", normalizedRole)
        }
        val raw = executeJson(
            "POST",
            buildUrl("/api/pivot/admin"),
            payload,
            headers = mapOf("X-Tenant-ID" to tenantId, "X-Caller-Email" to callerEmail)
        )
        val obj = JSONObject(raw)
        InviteCreateResult(
            email = obj.firstString("email").ifBlank { inviteeEmail.trim() },
            role = obj.firstString("role").ifBlank { normalizedRole },
            token = obj.firstString("token", "invite_token", "route_token"),
            status = obj.firstString("status").ifBlank { "pending" }
        )
    }

    suspend fun getDrafts(tenantId: String): Result<Map<String, String>> = runCatching {
        val url = buildUrl("/api/drafts", mapOf("tenant_id" to tenantId))
        val raw = executeJson("GET", url)
        val arr = extractArray(raw, "drafts", "items", "data")
        buildMap {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val orderId = obj.firstString("order_id", "orderId")
                val text = obj.firstString("draft_text", "content", "report_text", "body", "summary", "text")
                if (orderId.isNotBlank() && text.isNotBlank() && !containsKey(orderId)) {
                    put(orderId, text)
                }
            }
        }
    }

    suspend fun getRunnerBoard(routeToken: String): Result<List<PivotOrder>> = runCatching {
        val url = buildUrl("/api/runner-board/${encodeQuery(routeToken)}")
        val raw = executeJson("GET", url)
        val arr = extractArray(raw, "orders", "items", "data")
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(parseOrder(obj))
            }
        }
    }

    suspend fun getRunnerOrderDetail(routeToken: String, orderId: String): Result<PivotOrder> = runCatching {
        val url = buildUrl("/api/runner-board/${encodeQuery(routeToken)}/orders/${encodeQuery(orderId)}")
        val raw = executeJson("GET", url)
        val obj = JSONObject(raw)
        parseOrder(obj.optJSONObject("order") ?: obj)
    }

    suspend fun uploadRunnerPhoto(
        routeToken: String,
        orderId: String,
        slotKey: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): Result<PhotoUploadResult> = withContext(Dispatchers.IO) {
        runCatching {
            val url = buildUrl(
                "/api/runner-board/${encodeQuery(routeToken)}/orders/${encodeQuery(orderId)}/photos"
            )
            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("slot_key", slotKey)
                .addFormDataPart(
                    "file",
                    fileName,
                    bytes.toRequestBody(mimeType.toMediaType())
                )
                .build()
            val req = Request.Builder().url(url).post(multipart).build()
            client.newCall(req).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException(extractErrorMessage(raw, response.code))
                }
                val obj = if (raw.trim().startsWith("{")) JSONObject(raw) else JSONObject()
                val photoObj = obj.optJSONObject("photo") ?: obj
                val photoId = photoObj.firstString("id", "photo_id")
                val storedName = photoObj.firstString("filename", "file_name")
                val photoUrl = photoObj.firstString("url", "photo_url").ifBlank {
                    if (storedName.isNotBlank()) "${cleanBase()}/api/photos/${encodeQuery(orderId)}/${encodeQuery(storedName)}" else ""
                }
                PhotoUploadResult(
                    photoId = photoId,
                    slotKey = photoObj.firstString("slot_key").ifBlank { slotKey },
                    photoUrl = photoUrl,
                    message = obj.firstString("message").ifBlank { "Photo uploaded." }
                )
            }
        }
    }

    suspend fun runPhotoVisionCheck(
        routeToken: String,
        orderId: String,
        photoId: String
    ): Result<String> = runCatching {
        val url = buildUrl(
            "/api/runner-board/${encodeQuery(routeToken)}/orders/${encodeQuery(orderId)}/photos/${encodeQuery(photoId)}/vision-check"
        )
        val raw = executeJson("POST", url, JSONObject())
        val obj = if (raw.trim().startsWith("{")) JSONObject(raw) else JSONObject()
        val passed = if (obj.has("passed")) obj.optBoolean("passed") else obj.optBoolean("ok", true)
        val summary = obj.firstString("summary", "feedback", "notes", "message", "result")
        when {
            summary.isNotBlank() -> summary
            passed -> "Photo check passed."
            else -> "Photo needs attention—please retake clearly."
        }
    }

    suspend fun getOptimizedRoute(
        tenantId: String,
        runnerId: String,
        lat: Double,
        lng: Double,
        maxStops: Int = 20,
        dueWithinHours: Int = 24
    ): Result<List<PivotRouteStop>> = runCatching {
        val url = buildUrl(
            "/api/runner/${encodeQuery(runnerId)}/optimized-route",
            mapOf(
                "lat" to lat.toString(),
                "lng" to lng.toString(),
                "tenant_id" to tenantId,
                "max_stops" to maxStops.toString(),
                "due_within_hours" to dueWithinHours.toString()
            )
        )
        val raw = executeJson("GET", url)
        val arr = extractArray(raw, "stops", "route", "orders", "items", "data")
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val address = obj.firstString("property_address", "address")
                val gMaps = obj.firstString("google_maps_url", "google_url", "maps_url")
                    .ifBlank {
                        if (address.isNotBlank()) "https://www.google.com/maps/search/?api=1&query=${encodeQuery(address)}" else ""
                    }
                val aMaps = obj.firstString("apple_maps_url", "apple_url")
                add(
                    PivotRouteStop(
                        stopNumber = obj.optInt("stop", obj.optInt("sequence", i + 1)),
                        orderId = obj.firstString("order_id", "id"),
                        address = address,
                        zipCode = obj.firstString("zip_code", "zip"),
                        dueDate = obj.firstString("due_date"),
                        googleMapsUrl = gMaps,
                        appleMapsUrl = aMaps
                    )
                )
            }
        }
    }

    private fun parseRunner(obj: JSONObject): PivotRunnerProfile = PivotRunnerProfile(
        id = obj.firstString("id", "runner_id"),
        name = obj.firstString("name").ifBlank { "Photo Runner" },
        email = obj.firstString("email"),
        phone = obj.firstString("phone"),
        coveredZips = obj.firstStringList("covered_zips", "zips"),
        ratePerOrder = obj.firstDouble("rate_per_order", "rate"),
        routeToken = obj.firstString("route_token", "token"),
        isActive = obj.optBoolean("is_active", true)
    )

    private fun parseVendor(obj: JSONObject): VendorCredential {
        val rawPortal = obj.firstString("portal_name", "portal", "vendor_name")
        val portalUrl = when (rawPortal.lowercase()) {
            "groundworks" -> "https://portal.groundworks-id.com"
            "class_valuation", "classvaluation" -> "https://portal.classvaluation.com"
            "clear_capital", "clearcapital" -> "https://www.clearcapital.com/portal"
            else -> ""
        }
        return VendorCredential(
            id = obj.firstString("id", "vendor_id").ifBlank { rawPortal.lowercase().ifBlank { "vc" } },
            vendorName = normalizePortalLabel(rawPortal),
            portalUrl = portalUrl,
            username = obj.firstString("username", "login"),
            maskedPass = "••••••••",
            isConnected = obj.optBoolean("is_active", true),
            minFee = obj.firstDouble("min_fee"),
            zipFilters = obj.firstStringList("zip_filters", "zips")
        )
    }

    private fun parseOrder(obj: JSONObject): PivotOrder {
        val id = obj.firstString("id", "order_id")
        val portalRaw = obj.firstString("portal_name", "portal", "client_lender")
        val serverStatus = obj.firstString("status").ifBlank { "accepted" }
        val orderType = obj.firstString("order_type", "report_type").uppercase().ifBlank { "BPO" }
        val productCode = obj.firstString("product_code", "inspection_type")
        val zip = obj.firstString("zip_code", "zip")
        val addr = obj.firstString("property_address", "address")
        val fullAddress = if (zip.isNotBlank() && !addr.contains(zip)) "$addr $zip" else addr
        val photosArr = obj.optJSONArray("photos")
        val photos = if (photosArr != null) {
            buildList {
                for (i in 0 until photosArr.length()) {
                    val p = photosArr.optJSONObject(i) ?: continue
                    val fn = p.firstString("filename", "file_name")
                    val pUrl = p.firstString("url", "photo_url").ifBlank {
                        if (fn.isNotBlank()) "${cleanBase()}/api/photos/${encodeQuery(id)}/${encodeQuery(fn)}" else ""
                    }
                    add(
                        PivotPhotoItem(
                            id = p.firstString("id", "photo_id").ifBlank { "ph_$i" },
                            category = p.firstString("slot_key", "category").replace('_', ' ')
                                .replaceFirstChar { it.uppercase() }.ifBlank { "Property Photo" },
                            photoUrl = pUrl,
                            notes = p.firstString("notes", "vision_notes", "filename"),
                            slotKey = p.firstString("slot_key").ifBlank { "exterior_front" },
                            visionCheckSummary = p.firstString("vision_check_summary", "vision_status", "vision_feedback")
                        )
                    )
                }
            }
        } else {
            emptyList()
        }

        val slotsArr = obj.optJSONArray("photo_slots") ?: obj.optJSONArray("slots")
        val checklist = if (slotsArr != null && slotsArr.length() > 0) {
            buildList {
                for (i in 0 until slotsArr.length()) {
                    val s = slotsArr.optJSONObject(i)
                    if (s != null) {
                        val key = s.firstString("slot_key", "key", "id").ifBlank { "slot_$i" }
                        val label = s.firstString("label", "title", "name").ifBlank {
                            key.replace('_', ' ').replaceFirstChar { it.uppercase() }
                        }
                        add(
                            PivotChecklistItem(
                                id = key,
                                category = label,
                                isCompleted = s.optBoolean("completed", s.optBoolean("uploaded", false))
                            )
                        )
                    } else {
                        val key = slotsArr.optString(i, "")
                        if (key.isNotBlank()) {
                            add(
                                PivotChecklistItem(
                                    id = key,
                                    category = key.replace('_', ' ').replaceFirstChar { it.uppercase() },
                                    isCompleted = photos.any { it.slotKey == key }
                                )
                            )
                        }
                    }
                }
            }
        } else {
            defaultChecklistFor(photos)
        }

        return PivotOrder(
            id = id,
            address = fullAddress.ifBlank { "Order $id" },
            clientLender = normalizePortalLabel(portalRaw),
            inspectionType = productCode.ifBlank { "$orderType Inspection" },
            reportType = if (orderType == "APPRAISAL") "PCR" else "BPO",
            fee = obj.firstDouble("fee"),
            dueDate = obj.firstString("due_date").ifBlank { "TBD" },
            status = PivotOrderStatus.fromRaw(serverStatus).name,
            inspectorName = obj.firstString("assigned_runner_name", "runner_name").ifBlank { "Assigned Inspector" },
            mlsNumber = obj.firstString("mls_number"),
            generatedReportText = obj.firstString("draft_text", "report_text"),
            checklistItems = checklist,
            photos = photos,
            payoutStatus = serverStatus.replace('_', ' ').replaceFirstChar { it.uppercase() },
            propertyCategory = "Residential",
            estimatedValue = obj.firstDouble("estimated_value"),
            autoAcceptEnabled = serverStatus != "canceled",
            zipCode = zip,
            portalName = portalRaw,
            portalOrderId = obj.firstString("portal_order_id"),
            assignedRunnerId = obj.firstString("assigned_runner_id"),
            accessNotes = obj.firstString("access_notes"),
            serverStatus = serverStatus
        )
    }

    private fun defaultChecklistFor(photos: List<PivotPhotoItem>): List<PivotChecklistItem> = listOf(
        PivotChecklistItem("exterior_front", "Exterior Front & Approach", photos.any { it.slotKey == "exterior_front" }),
        PivotChecklistItem("exterior_rear", "Exterior Rear", photos.any { it.slotKey == "exterior_rear" }),
        PivotChecklistItem("street_scene", "Street Scene", photos.any { it.slotKey == "street_scene" }),
        PivotChecklistItem("address_numbers", "Address Numbers", photos.any { it.slotKey == "address_numbers" }),
        PivotChecklistItem("interior_kitchen", "Interior Kitchen / Condition", photos.any { it.slotKey == "interior_kitchen" })
    )
}
