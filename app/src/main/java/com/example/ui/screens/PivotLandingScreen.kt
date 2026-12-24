package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.PayPerOrderPlan
import com.example.data.model.PivotPlanTier
import com.example.ui.PivotSessionViewModel

val PivotNavy = Color(0xFF14213D)
val PivotSlateGray = Color(0xFF475569)
val PivotBorderGray = Color(0xFF94A3B8)
val PivotLightBg1 = Color(0xFFF8FAFC)
val PivotLightBg2 = Color(0xFFE8F0F8)

@Composable
fun PivotLandingScreen(
    sessionViewModel: PivotSessionViewModel,
    onOpenRealtorNina: () -> Unit,
    onOpenRunner: () -> Unit,
    onOpenAdmin: () -> Unit
) {
    val state by sessionViewModel.state.collectAsStateWithLifecycle()
    var showLoginModal by remember { mutableStateOf(false) }
    var adminLoginRequested by remember { mutableStateOf(false) }
    var loginRoleError by remember { mutableStateOf<String?>(null) }
    var showSignupModal by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF14213D))
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
        ) {
            val maxWidth = maxWidth
            val maxHeight = maxHeight
            val isTabletOrDesktop = maxWidth >= 600.dp
            val imageRes = if (isTabletOrDesktop) R.drawable.landing_desktop else R.drawable.landing_mobile

            Image(
                painter = painterResource(id = imageRes),
                contentDescription = "PIVOT Landing Artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            if (isTabletOrDesktop) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = maxHeight * 0.04f, end = maxWidth * 0.115f)
                        .width(maxWidth * 0.085f)
                        .height(maxHeight * 0.06f)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable {
                            sessionViewModel.clearMessages()
                            adminLoginRequested = false
                            loginRoleError = null
                            showLoginModal = true
                        }
                        .testTag("login_pill_button")
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = maxHeight * 0.04f, end = maxWidth * 0.02f)
                        .width(maxWidth * 0.085f)
                        .height(maxHeight * 0.06f)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable {
                            sessionViewModel.clearMessages()
                            adminLoginRequested = true
                            loginRoleError = null
                            showLoginModal = true
                        }
                        .testTag("admin_pill_button")
                )
            } else {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = maxWidth * 0.08f, bottom = maxHeight * 0.032f)
                        .width(maxWidth * 0.40f)
                        .height(maxHeight * 0.065f)
                        .clip(RoundedCornerShape(28.dp))
                        .clickable {
                            sessionViewModel.clearMessages()
                            adminLoginRequested = false
                            loginRoleError = null
                            showLoginModal = true
                        }
                        .testTag("mobile_login_button")
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = maxWidth * 0.08f, bottom = maxHeight * 0.032f)
                        .width(maxWidth * 0.40f)
                        .height(maxHeight * 0.065f)
                        .clip(RoundedCornerShape(28.dp))
                        .clickable {
                            sessionViewModel.clearMessages()
                            adminLoginRequested = true
                            loginRoleError = null
                            showLoginModal = true
                        }
                        .testTag("mobile_admin_button")
                )
            }
        }
    }

    if (showLoginModal) {
        var emailInput by remember { mutableStateOf(state.currentUserEmail) }

        AlertDialog(
            containerColor = Color.White,
            titleContentColor = PivotNavy,
            textContentColor = PivotSlateGray,
            onDismissRequest = { if (!state.isAuthBusy) showLoginModal = false },
            title = { Text(if (adminLoginRequested) "Admin Sign In" else "Sign In to PIVOT", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        color = when (state.serverOnline) {
                            true -> Color(0xFFD1FAE5)
                            false -> Color(0xFFFEE2E2)
                            null -> PivotLightBg2
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.serverStatusText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = when (state.serverOnline) {
                                true -> Color(0xFF065F46)
                                false -> Color(0xFF991B1B)
                                null -> PivotNavy
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text("Email Address", color = PivotSlateGray, fontWeight = FontWeight.Medium) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = PivotNavy, unfocusedTextColor = PivotNavy,
                            focusedLabelColor = PivotNavy, unfocusedLabelColor = PivotSlateGray,
                            cursorColor = PivotNavy, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("login_email_input")
                    )

                    val combinedError = loginRoleError ?: state.authErrorMessage
                    if (combinedError != null) {
                        Surface(color = Color(0xFFFEE2E2), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = combinedError,
                                color = Color(0xFF991B1B),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (!adminLoginRequested) {
                        TextButton(
                            onClick = {
                                sessionViewModel.clearMessages()
                                showLoginModal = false
                                showSignupModal = true
                            },
                            enabled = !state.isAuthBusy,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text("Sign Up", color = PivotNavy, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        loginRoleError = null
                        sessionViewModel.signInWithServer(emailInput) { session ->
                            if (adminLoginRequested && session.role != "admin") {
                                loginRoleError = "This email does not have Admin access."
                            } else {
                                showLoginModal = false
                                when (session.role) {
                                    "admin" -> onOpenAdmin()
                                    "photo_runner" -> onOpenRunner()
                                    else -> onOpenRealtorNina()
                                }
                            }
                        }
                    },
                    enabled = !state.isAuthBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = PivotNavy),
                    modifier = Modifier.testTag("login_submit_button")
                ) {
                    if (state.isAuthBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(if (state.isAuthBusy) "Signing In..." else "Sign In")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLoginModal = false }, enabled = !state.isAuthBusy) {
                    Text("Cancel", color = Color.Gray)
                }
            }
        )
    }

    if (showSignupModal) {
        var mlsId by remember { mutableStateOf("") }
        var firstName by remember { mutableStateOf("") }
        var lastName by remember { mutableStateOf("") }
        var brokerage by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var signupEmail by remember { mutableStateOf("") }
        var address by remember { mutableStateOf("") }
        var selectedTierId by remember { mutableStateOf(state.planTiers.firstOrNull()?.id ?: "starter_79") }
        var promoCode by remember { mutableStateOf("") }
        var showPricingDialog by remember { mutableStateOf(false) }

        val selectedPlanLabel = remember(selectedTierId, state.planTiers, state.payPerOrderPlan) {
            if (selectedTierId == "pay_per_order") {
                "Pay Per Order — $${state.payPerOrderPlan.bpoRate} BPO / $${state.payPerOrderPlan.pcrRate} PCR"
            } else {
                val tier = state.planTiers.firstOrNull { it.id == selectedTierId }
                if (tier != null) "${tier.name} — $${tier.monthlyPrice}/mo (${tier.orderRangeLabel})" else "Select a plan"
            }
        }

        val textFieldColors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = PivotNavy, unfocusedTextColor = PivotNavy,
            focusedLabelColor = PivotNavy, unfocusedLabelColor = PivotSlateGray,
            cursorColor = PivotNavy, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White
        )

        AlertDialog(
            containerColor = Color.White,
            titleContentColor = PivotNavy,
            textContentColor = PivotSlateGray,
            onDismissRequest = {
                if (!state.isAuthBusy) {
                    sessionViewModel.clearMlsLookupMessage()
                    showSignupModal = false
                }
            },
            title = { Text("Sign Up", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 480.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = mlsId,
                            onValueChange = { mlsId = it },
                            label = { Text("MLS ID # *") },
                            singleLine = true,
                            colors = textFieldColors,
                            modifier = Modifier.weight(1f).testTag("signup_mls_id_input")
                        )
                        Button(
                            onClick = {
                                sessionViewModel.lookupMlsMemberForSignup(mlsId) { member ->
                                    if (member.firstName.isNotBlank()) firstName = member.firstName
                                    if (member.lastName.isNotBlank()) lastName = member.lastName
                                    val resolvedBrokerage = member.businessName.ifBlank { member.office }
                                    if (resolvedBrokerage.isNotBlank()) brokerage = resolvedBrokerage
                                    if (member.phone.isNotBlank()) phone = member.phone
                                    if (member.email.isNotBlank()) signupEmail = member.email
                                    if (member.address.isNotBlank()) address = member.address
                                }
                            },
                            enabled = !state.isLookingUpMlsMember && !state.isAuthBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = PivotNavy),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("signup_mls_lookup_button")
                        ) {
                            if (state.isLookingUpMlsMember) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            } else {
                                Text("Lookup", maxLines = 1)
                            }
                        }
                    }

                    if (state.mlsLookupMessage != null) {
                        Surface(color = PivotLightBg2, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = state.mlsLookupMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = PivotNavy,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = firstName,
                            onValueChange = { firstName = it },
                            label = { Text("First Name *") },
                            singleLine = true,
                            colors = textFieldColors,
                            modifier = Modifier.weight(1f).testTag("signup_first_name_input")
                        )
                        OutlinedTextField(
                            value = lastName,
                            onValueChange = { lastName = it },
                            label = { Text("Last Name *") },
                            singleLine = true,
                            colors = textFieldColors,
                            modifier = Modifier.weight(1f).testTag("signup_last_name_input")
                        )
                    }

                    OutlinedTextField(
                        value = brokerage,
                        onValueChange = { brokerage = it },
                        label = { Text("Brokerage *") },
                        singleLine = true,
                        colors = textFieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("signup_business_input")
                    )

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone Number") },
                        singleLine = true,
                        colors = textFieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("signup_phone_input")
                    )

                    OutlinedTextField(
                        value = signupEmail,
                        onValueChange = { signupEmail = it },
                        label = { Text("Email Address *") },
                        singleLine = true,
                        colors = textFieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("signup_email_input")
                    )

                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Address") },
                        singleLine = true,
                        colors = textFieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("signup_address_input")
                    )

                    Surface(
                        color = PivotLightBg2,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, PivotBorderGray.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Selected Plan",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = PivotSlateGray
                            )
                            Text(
                                text = selectedPlanLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = PivotNavy
                            )
                            TextButton(
                                onClick = {
                                    sessionViewModel.fetchPlansFromServer()
                                    showPricingDialog = true
                                },
                                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("signup_view_pricing_button")
                            ) {
                                Text(
                                    text = "View Pricing & Plans",
                                    color = Color(0xFF059669),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = promoCode,
                        onValueChange = { promoCode = it },
                        label = { Text("Promo") },
                        singleLine = true,
                        colors = textFieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("signup_promo_input")
                    )

                    if (promoCode.trim().uppercase() == "FOUNDER100") {
                        Surface(color = Color(0xFFD1FAE5), shape = RoundedCornerShape(6.dp)) {
                            Text("✓ FOUNDER100 Applied: $0/mo", color = Color(0xFF065F46), fontWeight = FontWeight.Bold, modifier = Modifier.padding(8.dp))
                        }
                    }

                    if (state.authErrorMessage != null) {
                        Surface(color = Color(0xFFFEE2E2), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = state.authErrorMessage.orEmpty(),
                                color = Color(0xFF991B1B),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        sessionViewModel.signUpWithServer(
                            firstName = firstName,
                            lastName = lastName,
                            brokerage = brokerage,
                            phone = phone,
                            email = signupEmail,
                            address = address,
                            mlsId = mlsId,
                            planTier = selectedTierId,
                            promoCode = promoCode
                        ) {
                            sessionViewModel.clearMlsLookupMessage()
                            showSignupModal = false
                            onOpenRealtorNina()
                        }
                    },
                    enabled = !state.isAuthBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = PivotNavy),
                    modifier = Modifier.testTag("signup_submit_button")
                ) {
                    Text(
                        when {
                            state.isAuthBusy -> "Creating..."
                            promoCode.trim().uppercase() == "FOUNDER100" -> "Activate Access"
                            else -> "Create Account"
                        }
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        sessionViewModel.clearMlsLookupMessage()
                        showSignupModal = false
                    },
                    enabled = !state.isAuthBusy
                ) {
                    Text("Cancel", color = Color.Gray)
                }
            }
        )

        if (showPricingDialog) {
            PricingAndPlansDialog(
                tiers = state.planTiers,
                payPerOrderPlan = state.payPerOrderPlan,
                selectedTierId = selectedTierId,
                onSelectTier = { newId ->
                    selectedTierId = newId
                    showPricingDialog = false
                },
                onDismiss = { showPricingDialog = false }
            )
        }
    }
}

@Composable
private fun PricingAndPlansDialog(
    tiers: List<PivotPlanTier>,
    payPerOrderPlan: PayPerOrderPlan,
    selectedTierId: String,
    onSelectTier: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var expandedPlanId by remember { mutableStateOf<String?>(selectedTierId) }

    AlertDialog(
        containerColor = Color.White,
        titleContentColor = PivotNavy,
        textContentColor = PivotSlateGray,
        onDismissRequest = onDismiss,
        title = { Text("Pricing & Plans", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Tap any plan to view benefits. Monthly plans roll up to the next tier when exceeded and adjust down during slower months.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PivotSlateGray
                )

                tiers.forEach { tier ->
                    val isSelected = selectedTierId == tier.id
                    val isExpanded = expandedPlanId == tier.id
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) PivotLightBg2 else Color.White
                        ),
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) PivotNavy else PivotBorderGray.copy(alpha = 0.6f)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandedPlanId = if (isExpanded) null else tier.id }
                            .testTag("pricing_tier_${tier.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = tier.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PivotNavy
                                        )
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = "Selected plan",
                                                tint = Color(0xFF059669),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = tier.orderRangeLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PivotSlateGray
                                    )
                                }
                                Text(
                                    text = "$${tier.monthlyPrice}/mo",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PivotNavy
                                )
                                Icon(
                                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (isExpanded) "Collapse benefits" else "View benefits",
                                    tint = PivotNavy,
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }

                            if (isExpanded) {
                                HorizontalDivider(color = PivotBorderGray.copy(alpha = 0.35f))
                                Text(
                                    text = "Plan Benefits",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PivotNavy
                                )
                                tier.benefits.forEach { benefit ->
                                    Text(
                                        text = "• $benefit",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PivotSlateGray
                                    )
                                }
                                Button(
                                    onClick = { onSelectTier(tier.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = PivotNavy),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp)
                                        .testTag("select_plan_${tier.id}")
                                ) {
                                    Text(if (isSelected) "Selected: ${tier.name}" else "Select ${tier.name}")
                                }
                            }
                        }
                    }
                }

                val isPayPerOrderSelected = selectedTierId == "pay_per_order"
                val isPayPerOrderExpanded = expandedPlanId == "pay_per_order"
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isPayPerOrderSelected) Color(0xFFD1FAE5).copy(alpha = 0.45f) else PivotLightBg1
                    ),
                    border = BorderStroke(
                        width = if (isPayPerOrderSelected) 2.dp else 1.dp,
                        color = if (isPayPerOrderSelected) Color(0xFF059669) else PivotBorderGray.copy(alpha = 0.6f)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandedPlanId = if (isPayPerOrderExpanded) null else "pay_per_order" }
                        .testTag("pricing_tier_pay_per_order")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Pay Per Order",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = PivotNavy
                                    )
                                    if (isPayPerOrderSelected) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Selected plan",
                                            tint = Color(0xFF059669),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "$${payPerOrderPlan.bpoRate} BPO (int/ext) • $${payPerOrderPlan.pcrRate} PCR",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PivotSlateGray
                                )
                            }
                            Surface(color = Color(0xFFFEF3C7), shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = "${payPerOrderPlan.lockDays}-day lock",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF92400E),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                            Icon(
                                imageVector = if (isPayPerOrderExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (isPayPerOrderExpanded) "Collapse benefits" else "View benefits",
                                tint = PivotNavy,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }

                        if (isPayPerOrderExpanded) {
                            HorizontalDivider(color = PivotBorderGray.copy(alpha = 0.35f))
                            Text(
                                text = "Once selected, this Pay-Per-Order plan is locked in for ${payPerOrderPlan.lockDays} days.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF92400E)
                            )
                            payPerOrderPlan.benefits.forEach { benefit ->
                                Text(
                                    text = "• $benefit",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PivotSlateGray
                                )
                            }
                            Button(
                                onClick = { onSelectTier("pay_per_order") },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                                    .testTag("select_plan_pay_per_order")
                            ) {
                                Text(if (isPayPerOrderSelected) "Selected: Pay Per Order" else "Select Pay Per Order")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = PivotNavy, fontWeight = FontWeight.Bold)
            }
        }
    )
}
