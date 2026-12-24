package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
                        .clickable { onOpenAdmin() }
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
                        .clickable { onOpenAdmin() }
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
            title = { Text("Sign In to PIVOT", fontWeight = FontWeight.Bold) },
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

                    TextButton(
                        onClick = {
                            sessionViewModel.clearMessages()
                            showLoginModal = false
                            showSignupModal = true
                        },
                        enabled = !state.isAuthBusy,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text("Don't have an account? Sign up as a Realtor / Broker", color = PivotNavy, fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        sessionViewModel.signInWithServer(emailInput) { session ->
                            showLoginModal = false
                            when (session.role) {
                                "admin" -> onOpenAdmin()
                                "photo_runner" -> onOpenRunner()
                                else -> onOpenRealtorNina()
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
        var businessName by remember { mutableStateOf("") }
        var selectedTier by remember { mutableStateOf("solo_149") }
        var promoCode by remember { mutableStateOf("") }
        var signupEmail by remember { mutableStateOf("") }

        AlertDialog(
            containerColor = Color.White,
            titleContentColor = PivotNavy,
            textContentColor = PivotSlateGray,
            onDismissRequest = { if (!state.isAuthBusy) showSignupModal = false },
            title = { Text("Subscribe as Realtor / Broker", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.heightIn(max = 460.dp)) {
                    OutlinedTextField(
                        value = businessName,
                        onValueChange = { businessName = it },
                        label = { Text("Brokerage / Business Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("signup_business_input")
                    )

                    OutlinedTextField(
                        value = signupEmail,
                        onValueChange = { signupEmail = it },
                        label = { Text("Realtor Email Address") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("signup_email_input")
                    )

                    Text("Select your monthly plan:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = PivotNavy)

                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (selectedTier == "solo_149") PivotLightBg2 else Color.White),
                        border = BorderStroke(1.5.dp, if (selectedTier == "solo_149") PivotNavy else Color.LightGray),
                        modifier = Modifier.fillMaxWidth().clickable { selectedTier = "solo_149" }
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Solo ($149/mo)", fontWeight = FontWeight.Bold, color = PivotNavy)
                            Text("Single Realtor / Broker automation & credential vault.", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (selectedTier == "team_299") PivotLightBg2 else Color.White),
                        border = BorderStroke(1.5.dp, if (selectedTier == "team_299") PivotNavy else Color.LightGray),
                        modifier = Modifier.fillMaxWidth().clickable { selectedTier = "team_299" }
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Team ($299/mo)", fontWeight = FontWeight.Bold, color = PivotNavy)
                            Text("Multiple agents, photo runners & shared order routing.", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (selectedTier == "enterprise") PivotLightBg2 else Color.White),
                        border = BorderStroke(1.5.dp, if (selectedTier == "enterprise") PivotNavy else Color.LightGray),
                        modifier = Modifier.fillMaxWidth().clickable { selectedTier = "enterprise" }
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Enterprise", fontWeight = FontWeight.Bold, color = PivotNavy)
                            Text("High-volume brokerage operations & custom onboarding.", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    OutlinedTextField(
                        value = promoCode,
                        onValueChange = { promoCode = it },
                        label = { Text("Promo / Founder Code (e.g. FOUNDER100)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("signup_promo_input")
                    )

                    if (promoCode.trim().uppercase() == "FOUNDER100") {
                        Surface(color = Color(0xFFD1FAE5), shape = RoundedCornerShape(6.dp)) {
                            Text("✓ FOUNDER100 Applied: $0/mo", color = Color(0xFF065F46), fontWeight = FontWeight.Bold, modifier = Modifier.padding(8.dp))
                        }
                    }

                    if (state.authErrorMessage != null) {
                        Text(state.authErrorMessage.orEmpty(), color = Color(0xFF991B1B), style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        sessionViewModel.signUpWithServer(
                            businessName = businessName,
                            email = signupEmail,
                            planTier = selectedTier,
                            promoCode = promoCode
                        ) {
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
                TextButton(onClick = { showSignupModal = false }, enabled = !state.isAuthBusy) {
                    Text("Cancel", color = Color.Gray)
                }
            }
        )
    }
}
