package com.example.ui.screens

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
import androidx.compose.ui.unit.sp
import com.example.R

val PivotNavy = Color(0xFF14213D)
val PivotSlateGray = Color(0xFF475569)
val PivotBorderGray = Color(0xFF94A3B8)
val PivotLightBg1 = Color(0xFFF8FAFC)
val PivotLightBg2 = Color(0xFFE8F0F8)

@Composable
fun PivotLandingScreen(
    onOpenRealtorNina: () -> Unit,
    onOpenRunner: () -> Unit,
    onOpenAdminKavi: () -> Unit
) {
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

            // Full-screen background image with ContentScale.Crop (object-cover)
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = "PIVOT Landing Artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Interactive Button Overlays
            if (isTabletOrDesktop) {
                // Desktop: Login at top-[4%] right-[11.5%] w-[8.5%] h-[6%] -> opens Login Modal
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = maxHeight * 0.04f, end = maxWidth * 0.115f)
                        .width(maxWidth * 0.085f)
                        .height(maxHeight * 0.06f)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { showLoginModal = true }
                        .testTag("login_pill_button")
                )

                // Desktop: Admin at top-[4%] right-[2%] w-[8.5%] h-[6%] -> opens Admin Hub
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = maxHeight * 0.04f, end = maxWidth * 0.02f)
                        .width(maxWidth * 0.085f)
                        .height(maxHeight * 0.06f)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onOpenAdminKavi() }
                        .testTag("admin_pill_button")
                )
            } else {
                // Mobile: Login at bottom-[3.2%] left-[8%] w-[40%] h-[6.5%] -> opens Login Modal
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = maxWidth * 0.08f, bottom = maxHeight * 0.032f)
                        .width(maxWidth * 0.40f)
                        .height(maxHeight * 0.065f)
                        .clip(RoundedCornerShape(28.dp))
                        .clickable { showLoginModal = true }
                        .testTag("mobile_login_button")
                )

                // Mobile: Admin at bottom-[3.2%] right-[8%] w-[40%] h-[6.5%] -> opens Admin Hub
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = maxWidth * 0.08f, bottom = maxHeight * 0.032f)
                        .width(maxWidth * 0.40f)
                        .height(maxHeight * 0.065f)
                        .clip(RoundedCornerShape(28.dp))
                        .clickable { onOpenAdminKavi() }
                        .testTag("mobile_admin_button")
                )
            }
        }
    }

    // Clean, Real-World Login Modal
    if (showLoginModal) {
        var emailInput by remember { mutableStateOf("nina@reosbpo.com") }
        var passwordInput by remember { mutableStateOf("••••••••••••") }

        AlertDialog(
            containerColor = Color.White,
            titleContentColor = PivotNavy,
            textContentColor = PivotSlateGray,
            onDismissRequest = { showLoginModal = false },
            title = { Text("Sign In to PIVOT", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text("Email Address", color = PivotSlateGray, fontWeight = FontWeight.Medium) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = PivotNavy, unfocusedTextColor = PivotNavy,
                            focusedLabelColor = PivotNavy, unfocusedLabelColor = PivotSlateGray,
                            cursorColor = PivotNavy, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text("Password", color = PivotSlateGray, fontWeight = FontWeight.Medium) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = PivotNavy, unfocusedTextColor = PivotNavy,
                            focusedLabelColor = PivotNavy, unfocusedLabelColor = PivotSlateGray,
                            cursorColor = PivotNavy, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(4.dp))
                    TextButton(
                        onClick = { showLoginModal = false; showSignupModal = true },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text("Don't have an account? Sign up as a Realtor / Broker", color = PivotNavy, fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLoginModal = false
                        val lower = emailInput.lowercase()
                        if (lower.contains("admin")) {
                            onOpenAdminKavi()
                        } else if (lower.contains("runner")) {
                            onOpenRunner()
                        } else {
                            onOpenRealtorNina()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PivotNavy)
                ) {
                    Text("Sign In")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLoginModal = false }) { Text("Cancel", color = Color.Gray) }
            }
        )
    }

    // Realtor / Broker Public Signup & Subscription Modal
    if (showSignupModal) {
        var selectedTier by remember { mutableStateOf("pro") } // "pro" or "all_in"
        var promoCode by remember { mutableStateOf("") }
        var signupEmail by remember { mutableStateOf("") }

        AlertDialog(
            containerColor = Color.White,
            titleContentColor = PivotNavy,
            textContentColor = PivotSlateGray,
            onDismissRequest = { showSignupModal = false },
            title = { Text("Subscribe as Realtor / Broker", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.heightIn(max = 420.dp)) {
                    Text("Select your monthly subscription tier:")

                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (selectedTier == "pro") PivotLightBg2 else Color.White),
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, if (selectedTier == "pro") PivotNavy else Color.LightGray),
                        modifier = Modifier.fillMaxWidth().clickable { selectedTier = "pro" }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Pro Self-Shoot ($79/mo)", fontWeight = FontWeight.Bold, color = PivotNavy)
                            Text("Automated Vendor Sign-Ups, Smart Order Auto-Accept, Credential Vault, Automated Valuation Completion, & in-app Photo & Router tool.", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (selectedTier == "all_in") PivotLightBg2 else Color.White),
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, if (selectedTier == "all_in") PivotNavy else Color.LightGray),
                        modifier = Modifier.fillMaxWidth().clickable { selectedTier = "all_in" }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("All-In Managed Photos (Coming Soon)", fontWeight = FontWeight.Bold, color = PivotNavy)
                            Text("Everything in Pro, plus dispatching PIVOT Photo Runners to capture property photos.", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    OutlinedTextField(
                        value = signupEmail,
                        onValueChange = { signupEmail = it },
                        label = { Text("Realtor Email Address") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = promoCode,
                        onValueChange = { promoCode = it },
                        label = { Text("Promo / Founder Code (e.g. FOUNDER100)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (promoCode.trim().uppercase() == "FOUNDER100") {
                        Surface(color = Color(0xFFD1FAE5), shape = RoundedCornerShape(6.dp)) {
                            Text("✓ FOUNDER100 Applied: $0/mo – Active Pro Access", color = Color(0xFF065F46), fontWeight = FontWeight.Bold, modifier = Modifier.padding(8.dp))
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignupModal = false
                        onOpenRealtorNina()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PivotNavy)
                ) {
                    Text(if (promoCode.trim().uppercase() == "FOUNDER100") "Activate Pro Access" else "Proceed to Secure Checkout")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignupModal = false }) { Text("Cancel", color = Color.Gray) }
            }
        )
    }
}
