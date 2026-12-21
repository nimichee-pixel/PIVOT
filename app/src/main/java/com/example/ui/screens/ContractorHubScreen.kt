package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material3.TopAppBar
import com.example.data.model.PropertySector
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.billing.PlayBillingStatus
import com.example.data.model.BillingPlanOption
import com.example.data.model.ContractorAndFinishPresets
import com.example.data.model.ContractorCustomer
import com.example.data.model.ContractorLicense
import com.example.data.model.ContractorProfile
import com.example.data.model.MonetizationConfig
import com.example.domain.FloorPlanProcessor
import com.example.ui.FlipViewModel
import com.example.ui.UiState
import kotlinx.coroutines.launch

private enum class ContractorHubTab(val label: String) {
    MY_PROFILE("My Profile & Pay"),
    CUSTOMERS("Customers"),
    ESTIMATES("Estimates"),
    INVOICES("Invoices"),
    DIRECTORY("Directory"),
    GIG_BID_BOARD("Gigs & Bid Board"),
    AI_CUSTOMER_PAGE("AI Customer Homepage"),
    RETAILER_ACCOUNTS("HD & Lowe's Pro"),
    BACKEND_CONTROLS("Backend Controls")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContractorHubScreen(
    viewModel: FlipViewModel,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    val ownProfile by viewModel.ownContractorProfile.collectAsStateWithLifecycle()
    val monetizationConfig by viewModel.monetizationConfig.collectAsStateWithLifecycle()
    val directoryState by viewModel.publishedContractorsState.collectAsStateWithLifecycle()
    val customersState by viewModel.contractorCustomersState.collectAsStateWithLifecycle()
    val estimatesState by viewModel.contractorEstimatesState.collectAsStateWithLifecycle()
    val invoicesState by viewModel.contractorInvoicesState.collectAsStateWithLifecycle()
    val billingStatus by viewModel.playBillingStatus.collectAsStateWithLifecycle()
    val gigsState by viewModel.contractorGigsState.collectAsStateWithLifecycle()
    val retailerAccountsState by viewModel.retailerAccountsState.collectAsStateWithLifecycle()
    val adminKickbacksState by viewModel.adminKickbacksState.collectAsStateWithLifecycle()
    val isAdmin = viewModel.isMonetizationAdmin()

    val tabs = remember(isAdmin) {
        if (isAdmin) ContractorHubTab.entries
        else listOf(
            ContractorHubTab.MY_PROFILE,
            ContractorHubTab.CUSTOMERS,
            ContractorHubTab.ESTIMATES,
            ContractorHubTab.INVOICES,
            ContractorHubTab.DIRECTORY,
            ContractorHubTab.GIG_BID_BOARD,
            ContractorHubTab.AI_CUSTOMER_PAGE,
            ContractorHubTab.RETAILER_ACCOUNTS
        )
    }
    var selectedTab by remember { mutableStateOf(ContractorHubTab.MY_PROFILE) }
    var prefillCustomerForEstimate by remember { mutableStateOf<ContractorCustomer?>(null) }

    val customers = (customersState as? UiState.Success)?.data.orEmpty()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Contractor Suite & CRM") },
                navigationIcon = {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("contractor_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            ScrollableTabRow(
                selectedTabIndex = tabs.indexOf(selectedTab).coerceAtLeast(0),
                edgePadding = 12.dp
            ) {
                tabs.forEach { tab ->
                    Tab(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        text = { Text(tab.label, maxLines = 1) },
                        modifier = Modifier.testTag("contractor_tab_${tab.name.lowercase()}")
                    )
                }
            }

            when (selectedTab) {
                ContractorHubTab.MY_PROFILE -> ContractorSignUpForm(
                    ownProfile = ownProfile,
                    config = monetizationConfig,
                    billingStatus = billingStatus,
                    viewModel = viewModel
                )

                ContractorHubTab.CUSTOMERS -> ContractorCustomersView(
                    customersState = customersState,
                    viewModel = viewModel,
                    onCreateEstimateForCustomer = { cust ->
                        prefillCustomerForEstimate = cust
                        selectedTab = ContractorHubTab.ESTIMATES
                    }
                )

                ContractorHubTab.ESTIMATES -> ContractorEstimatesView(
                    estimatesState = estimatesState,
                    customers = customers,
                    prefillCustomer = prefillCustomerForEstimate,
                    onClearPrefill = { prefillCustomerForEstimate = null },
                    viewModel = viewModel,
                    onConvertedToInvoice = { selectedTab = ContractorHubTab.INVOICES }
                )

                ContractorHubTab.INVOICES -> ContractorInvoicesView(
                    invoicesState = invoicesState,
                    customers = customers,
                    ownProfile = ownProfile,
                    viewModel = viewModel,
                    onOpenPaymentSetup = { selectedTab = ContractorHubTab.MY_PROFILE }
                )

                ContractorHubTab.DIRECTORY -> ContractorDirectoryView(directoryState = directoryState)

                ContractorHubTab.GIG_BID_BOARD -> ContractorGigAndBidBoardView(
                    gigsState = gigsState,
                    viewModel = viewModel
                )

                ContractorHubTab.AI_CUSTOMER_PAGE -> AiCustomerHomepageView(
                    ownProfile = ownProfile,
                    viewModel = viewModel
                )

                ContractorHubTab.RETAILER_ACCOUNTS -> RetailerAccountsAndKickbacksView(
                    retailerAccountsState = retailerAccountsState,
                    adminKickbacksState = adminKickbacksState,
                    viewModel = viewModel
                )

                ContractorHubTab.BACKEND_CONTROLS -> BackendMonetizationControlsView(
                    config = monetizationConfig,
                    viewModel = viewModel
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContractorSignUpForm(
    ownProfile: ContractorProfile?,
    config: MonetizationConfig?,
    billingStatus: PlayBillingStatus,
    viewModel: FlipViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var businessName by remember(ownProfile) { mutableStateOf(ownProfile?.businessName.orEmpty()) }
    var contactName by remember(ownProfile) { mutableStateOf(ownProfile?.contactName ?: viewModel.currentDisplayName()) }
    var phone by remember(ownProfile) { mutableStateOf(ownProfile?.phone.orEmpty()) }
    var email by remember(ownProfile) { mutableStateOf(ownProfile?.email.orEmpty()) }
    var serviceArea by remember(ownProfile) { mutableStateOf(ownProfile?.serviceArea.orEmpty()) }
    var yearsExp by remember(ownProfile) { mutableStateOf(ownProfile?.yearsExperience?.takeIf { it > 0 }?.toString() ?: "5") }
    var rateInfo by remember(ownProfile) { mutableStateOf(ownProfile?.rateInfo.orEmpty()) }
    var bio by remember(ownProfile) { mutableStateOf(ownProfile?.bio.orEmpty()) }
    var cashAppTag by remember(ownProfile) { mutableStateOf(ownProfile?.cashAppTag.orEmpty()) }
    var venmoHandle by remember(ownProfile) { mutableStateOf(ownProfile?.venmoHandle.orEmpty()) }
    var paypalMeHandle by remember(ownProfile) { mutableStateOf(ownProfile?.paypalMeHandle.orEmpty()) }
    var zelleContact by remember(ownProfile) { mutableStateOf(ownProfile?.zelleContact.orEmpty()) }
    var customPaymentUrl by remember(ownProfile) { mutableStateOf(ownProfile?.customPaymentUrl.orEmpty()) }

    val selectedSkills = remember(ownProfile) {
        mutableStateListOf<String>().apply { addAll(ownProfile?.skills.orEmpty()) }
    }
    var customSkill by remember { mutableStateOf("") }

    val licenses = remember(ownProfile) {
        mutableStateListOf<ContractorLicense>().apply { addAll(ownProfile?.parsedLicenses().orEmpty()) }
    }
    var newLicType by remember { mutableStateOf("General Contractor") }
    var newLicNum by remember { mutableStateOf("") }
    var newLicState by remember { mutableStateOf("") }
    var newLicExp by remember { mutableStateOf("") }
    var newInsured by remember { mutableStateOf("") }
    var licenseDocBase64 by remember(ownProfile) { mutableStateOf(ownProfile?.licenseDocBase64.orEmpty()) }

    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                FloorPlanProcessor.compressUriToBase64(context, uri, maxDimensionPx = 900, jpegQuality = 70)
                    .onSuccess { b64 -> licenseDocBase64 = b64 }
            }
        }
    }

    val signUpOn = config?.signUpFeeEnabled == true
    val monthlyOn = config?.monthlySubscriptionEnabled == true
    val requirePay = config?.requirePaymentForProfilePublish ?: true

    val activePlan = when {
        signUpOn && monthlyOn -> BillingPlanOption.SIGNUP_PLUS_MONTHLY
        signUpOn -> BillingPlanOption.SIGNUP_ONLY
        monthlyOn -> BillingPlanOption.MONTHLY_PRO
        else -> BillingPlanOption.FREE_TIER
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Live Backend Fee Status Banner
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (!signUpOn && !monthlyOn) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Badge, contentDescription = null)
                        Text("Membership & Fee Controls", style = MaterialTheme.typography.titleSmall)
                    }
                    Text(
                        buildString {
                            append("Sign-Up Fee: ")
                            append(if (signUpOn) "ON ($${config?.signUpFeeAmountUsd?.toInt()})" else "OFF")
                            append("  •  Monthly Sub: ")
                            append(if (monthlyOn) "ON ($${config?.monthlySubscriptionAmountUsd?.toInt()}/mo)" else "OFF")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (ownProfile?.published == true) {
                        Text(
                            "Status: Published in Contractor Directory",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else if ((signUpOn || monthlyOn) && requirePay) {
                        Text(
                            "Save your profile below and complete active Play Billing fee/subscription to publish.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        // Business & Contact Info
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Contractor Sign-Up Details", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = businessName, onValueChange = { businessName = it }, label = { Text("Company / Trade Name *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = contactName, onValueChange = { contactName = it }, label = { Text("Contact Name *") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = serviceArea, onValueChange = { serviceArea = it }, label = { Text("Service City / Area") }, modifier = Modifier.weight(1.4f))
                        OutlinedTextField(value = yearsExp, onValueChange = { yearsExp = it }, label = { Text("Yrs Exp") }, modifier = Modifier.weight(0.6f))
                    }
                    OutlinedTextField(value = rateInfo, onValueChange = { rateInfo = it }, label = { Text("Rates / Terms (e.g. $85/hr or Bid)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Work Experience & Flip Portfolio Bio") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        // Work Skills
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Work Skills & Trades (${selectedSkills.size})", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ContractorAndFinishPresets.tradeSkills.forEach { skill ->
                            val picked = skill in selectedSkills
                            FilterChip(
                                selected = picked,
                                onClick = {
                                    if (picked) selectedSkills.remove(skill)
                                    else selectedSkills.add(skill)
                                },
                                label = { Text(skill) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = customSkill,
                            onValueChange = { customSkill = it },
                            label = { Text("Add Custom Skill") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            enabled = customSkill.isNotBlank(),
                            onClick = {
                                val s = customSkill.trim()
                                if (s !in selectedSkills) selectedSkills.add(s)
                                customSkill = ""
                            }
                        ) { Text("Add") }
                    }
                }
            }
        }

        // Licenses & Document Upload
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Licenses, EPA Certs & Insurance", style = MaterialTheme.typography.titleMedium)

                    licenses.forEachIndexed { idx, lic ->
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${lic.licenseType} • #${lic.licenseNumber}", style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        listOfNotNull(
                                            lic.state.takeIf { it.isNotBlank() }?.let { "State: $it" },
                                            lic.expires.takeIf { it.isNotBlank() }?.let { "Exp: $it" },
                                            lic.insuredAmount.takeIf { it.isNotBlank() }?.let { "Insured: $it" }
                                        ).joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                IconButton(onClick = { licenses.removeAt(idx) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete license")
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = newLicType, onValueChange = { newLicType = it }, label = { Text("License Type") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = newLicNum, onValueChange = { newLicNum = it }, label = { Text("License #") }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = newLicState, onValueChange = { newLicState = it }, label = { Text("State") }, modifier = Modifier.weight(0.7f))
                        OutlinedTextField(value = newLicExp, onValueChange = { newLicExp = it }, label = { Text("Exp Date") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = newInsured, onValueChange = { newInsured = it }, label = { Text("Ins. Limit") }, modifier = Modifier.weight(1f))
                    }
                    OutlinedButton(
                        enabled = newLicNum.isNotBlank(),
                        onClick = {
                            licenses.add(ContractorLicense(newLicType, newLicNum, newLicState, newLicExp, newInsured))
                            newLicNum = ""; newLicState = ""; newLicExp = ""; newInsured = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add License Entry")
                    }

                    // Upload License / Certificate Photo
                    OutlinedButton(
                        onClick = {
                            docPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth().testTag("upload_license_doc_button")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (licenseDocBase64.isBlank()) "Upload License / Insurance Photo" else "Replace Uploaded License Photo")
                    }

                    val docBmp = remember(licenseDocBase64) { FloorPlanProcessor.decodeBase64Bitmap(licenseDocBase64) }
                    if (docBmp != null) {
                        Image(
                            bitmap = docBmp.asImageBitmap(),
                            contentDescription = "Uploaded contractor license document",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(10.dp))
                        )
                    }
                }
            }
        }

        // Play Billing Fee / Subscription Checkout (Driven by Backend Toggles)
        if (signUpOn || monthlyOn) {
            item {
                val activity = context as? Activity
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Contractor Plan Checkout (Google Play Billing)", style = MaterialTheme.typography.titleMedium)
                        when (billingStatus) {
                            is PlayBillingStatus.Ready -> Text(
                                billingStatus.infoMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            is PlayBillingStatus.Error -> Text(
                                billingStatus.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            else -> Text("Connecting to Google Play Billing...", style = MaterialTheme.typography.bodySmall)
                        }

                        if (signUpOn) {
                            Button(
                                enabled = activity != null && ownProfile?.signUpFeePaid != true,
                                onClick = {
                                    activity?.let {
                                        viewModel.launchPlayBillingCheckout(it, config?.signUpFeeProductId ?: "fliptrack_contractor_signup_fee")
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("pay_signup_fee_button")
                            ) {
                                Text(
                                    if (ownProfile?.signUpFeePaid == true) "Sign-Up Fee Paid"
                                    else "Pay One-Time Sign-Up Fee ($${config?.signUpFeeAmountUsd?.toInt() ?: 49})"
                                )
                            }
                        }
                        if (monthlyOn) {
                            Button(
                                enabled = activity != null && ownProfile?.subscriptionActive != true,
                                onClick = {
                                    activity?.let {
                                        viewModel.launchPlayBillingCheckout(it, config?.monthlySubscriptionProductId ?: "fliptrack_contractor_monthly")
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("subscribe_monthly_button")
                            ) {
                                Text(
                                    if (ownProfile?.subscriptionActive == true) "Monthly Subscription Active"
                                    else "Start Monthly Subscription ($${config?.monthlySubscriptionAmountUsd?.toInt() ?: 29}/mo)"
                                )
                            }
                        }
                    }
                }
            }
        }

        // Connected Free Client Payment Platforms
        item {
            ContractorPaymentPlatformsCard(
                cashAppTag = cashAppTag,
                onCashAppChange = { cashAppTag = it },
                venmoHandle = venmoHandle,
                onVenmoChange = { venmoHandle = it },
                paypalMeHandle = paypalMeHandle,
                onPayPalChange = { paypalMeHandle = it },
                zelleContact = zelleContact,
                onZelleChange = { zelleContact = it },
                customPaymentUrl = customPaymentUrl,
                onCustomUrlChange = { customPaymentUrl = it }
            )
        }

        // Save / Publish Actions
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    enabled = businessName.isNotBlank() && contactName.isNotBlank(),
                    onClick = {
                        viewModel.saveContractorProfile(
                            businessName = businessName,
                            contactName = contactName,
                            phone = phone,
                            email = email,
                            serviceArea = serviceArea,
                            yearsExperience = yearsExp.toIntOrNull() ?: 0,
                            skills = selectedSkills.toList(),
                            licenses = licenses.toList(),
                            licenseDocBase64 = licenseDocBase64.ifBlank { null },
                            bio = bio,
                            rateInfo = rateInfo,
                            publishRequested = false,
                            billingPlanSelected = activePlan,
                            cashAppTag = cashAppTag,
                            venmoHandle = venmoHandle,
                            paypalMeHandle = paypalMeHandle,
                            zelleContact = zelleContact,
                            customPaymentUrl = customPaymentUrl
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("Save Draft") }

                Button(
                    enabled = businessName.isNotBlank() && contactName.isNotBlank(),
                    onClick = {
                        viewModel.saveContractorProfile(
                            businessName = businessName,
                            contactName = contactName,
                            phone = phone,
                            email = email,
                            serviceArea = serviceArea,
                            yearsExperience = yearsExp.toIntOrNull() ?: 0,
                            skills = selectedSkills.toList(),
                            licenses = licenses.toList(),
                            licenseDocBase64 = licenseDocBase64.ifBlank { null },
                            bio = bio,
                            rateInfo = rateInfo,
                            publishRequested = true,
                            billingPlanSelected = activePlan,
                            cashAppTag = cashAppTag,
                            venmoHandle = venmoHandle,
                            paypalMeHandle = paypalMeHandle,
                            zelleContact = zelleContact,
                            customPaymentUrl = customPaymentUrl
                        )
                    },
                    modifier = Modifier.weight(1f).testTag("publish_contractor_profile_button")
                ) { Text("Save & Publish") }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContractorDirectoryView(directoryState: UiState<List<ContractorProfile>>) {
    val context = LocalContext.current
    val contractors = (directoryState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (directoryState is UiState.Error) {
            item { ErrorBanner(directoryState.message) }
        }
        if (contractors.isEmpty() && directoryState !is UiState.Loading) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("No Published Contractors Yet", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Contractors who complete sign-up and publish their profile appear here with verified skills & license numbers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(contractors, key = { it.id }) { c ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(c.businessName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${c.contactName} • ${c.serviceArea.ifBlank { "Local" }} • ${c.yearsExperience} yrs",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (c.licenses.isNotEmpty() || c.licenseDocBase64.isNotBlank()) {
                                Icon(Icons.Default.Verified, contentDescription = "Licensed", tint = MaterialTheme.colorScheme.primary)
                            }
                        }

                        if (c.skills.isNotEmpty()) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                c.skills.take(8).forEach { sk ->
                                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(16.dp)) {
                                        Text(sk, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                                    }
                                }
                            }
                        }

                        c.parsedLicenses().take(3).forEach { lic ->
                            Text(
                                "License: ${lic.licenseType} #${lic.licenseNumber} (${lic.state})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }

                        if (c.bio.isNotBlank()) {
                            Text(c.bio, style = MaterialTheme.typography.bodySmall)
                        }

                        val payMethods = c.activePaymentLabels()
                        if (payMethods.isNotEmpty()) {
                            Text(
                                "Accepts: ${payMethods.joinToString(" • ")}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (c.phone.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${c.phone}")))
                                    }
                                ) {
                                    Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Call")
                                }
                            }
                            if (c.email.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${c.email}"))
                                        context.startActivity(Intent.createChooser(intent, "Email Contractor"))
                                    }
                                ) {
                                    Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Email")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackendMonetizationControlsView(
    config: MonetizationConfig?,
    viewModel: FlipViewModel
) {
    var signUpEnabled by remember(config) { mutableStateOf(config?.signUpFeeEnabled ?: false) }
    var signUpAmount by remember(config) { mutableStateOf((config?.signUpFeeAmountUsd ?: 49.0).toInt().toString()) }
    var signUpSku by remember(config) { mutableStateOf(config?.signUpFeeProductId ?: "fliptrack_contractor_signup_fee") }

    var monthlyEnabled by remember(config) { mutableStateOf(config?.monthlySubscriptionEnabled ?: false) }
    var monthlyAmount by remember(config) { mutableStateOf((config?.monthlySubscriptionAmountUsd ?: 29.0).toInt().toString()) }
    var monthlySku by remember(config) { mutableStateOf(config?.monthlySubscriptionProductId ?: "fliptrack_contractor_monthly") }

    var requirePayment by remember(config) { mutableStateOf(config?.requirePaymentForProfilePublish ?: true) }
    var billingNotes by remember(config) { mutableStateOf(config?.billingNotes.orEmpty()) }

    var investorStarterEnabled by remember(config) { mutableStateOf(config?.investorStarterEnabled ?: true) }
    var investorStarterAmount by remember(config) { mutableStateOf((config?.investorStarterMonthlyUsd ?: 49.0).toInt().toString()) }
    var investorStarterSku by remember(config) { mutableStateOf(config?.investorStarterProductId ?: "fliptrack_investor_starter_monthly") }

    var partnerCopilotEnabled by remember(config) { mutableStateOf(config?.partnerCopilotEnabled ?: true) }
    var partnerCopilotAmount by remember(config) { mutableStateOf((config?.partnerCopilotMonthlyUsd ?: 149.0).toInt().toString()) }
    var partnerCopilotSku by remember(config) { mutableStateOf(config?.partnerCopilotProductId ?: "fliptrack_partner_copilot_monthly") }

    var managedEnabled by remember(config) { mutableStateOf(config?.managedPartnershipEnabled ?: true) }
    var managedRetainerUsd by remember(config) { mutableStateOf((config?.managedSetupRetainerUsd ?: 950.0).toInt().toString()) }
    var managedRetainerSku by remember(config) { mutableStateOf(config?.managedRetainerProductId ?: "fliptrack_managed_retainer") }
    var managedRehabPct by remember(config) { mutableStateOf((config?.managedFeePercentOfRehab ?: 10.0).toString()) }
    var managedOversightUsd by remember(config) { mutableStateOf((config?.managedMonthlyOversightUsd ?: 495.0).toInt().toString()) }
    var managedProfitPct by remember(config) { mutableStateOf((config?.managedProfitSplitPct ?: 20.0).toString()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Backend Fee & Subscription Feature Toggles", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Turn contractor fees, partner subscriptions, and turnkey management fee models ON or OFF live across all connected devices.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Contractor Sign-Up Fee", style = MaterialTheme.typography.titleSmall)
                            Text("One-time onboarding fee via Play Billing", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = signUpEnabled,
                            onCheckedChange = { signUpEnabled = it },
                            modifier = Modifier.testTag("toggle_signup_fee_switch")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = signUpAmount, onValueChange = { signUpAmount = it }, label = { Text("Fee USD ($)") }, modifier = Modifier.weight(0.8f))
                        OutlinedTextField(value = signUpSku, onValueChange = { signUpSku = it }, label = { Text("Play Product ID") }, modifier = Modifier.weight(1.4f))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Contractor Monthly Subscription", style = MaterialTheme.typography.titleSmall)
                            Text("Recurring monthly directory access", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = monthlyEnabled,
                            onCheckedChange = { monthlyEnabled = it },
                            modifier = Modifier.testTag("toggle_monthly_sub_switch")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = monthlyAmount, onValueChange = { monthlyAmount = it }, label = { Text("Monthly USD ($)") }, modifier = Modifier.weight(0.8f))
                        OutlinedTextField(value = monthlySku, onValueChange = { monthlySku = it }, label = { Text("Play Sub ID") }, modifier = Modifier.weight(1.4f))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Gate Directory Publish on Payment", style = MaterialTheme.typography.titleSmall)
                            Text("Require active fee/sub before listing goes public", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = requirePayment,
                            onCheckedChange = { requirePayment = it },
                            modifier = Modifier.testTag("toggle_require_payment_switch")
                        )
                    }
                }
            }
        }

        // Investor / Partner Platform Revenue Tiers
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Partner Platform & Turnkey Fee Structure", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Beginner Investor Academy", style = MaterialTheme.typography.titleSmall)
                            Text("Pipeline & AI video tutorials subscription", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = investorStarterEnabled, onCheckedChange = { investorStarterEnabled = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = investorStarterAmount, onValueChange = { investorStarterAmount = it }, label = { Text("$/mo") }, modifier = Modifier.weight(0.7f))
                        OutlinedTextField(value = investorStarterSku, onValueChange = { investorStarterSku = it }, label = { Text("Starter SKU") }, modifier = Modifier.weight(1.5f))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Partner Co-Pilot Pro", style = MaterialTheme.typography.titleSmall)
                            Text("Photo/Location Estimator, ROI Graph & Multi-Area", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = partnerCopilotEnabled, onCheckedChange = { partnerCopilotEnabled = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = partnerCopilotAmount, onValueChange = { partnerCopilotAmount = it }, label = { Text("$/mo") }, modifier = Modifier.weight(0.7f))
                        OutlinedTextField(value = partnerCopilotSku, onValueChange = { partnerCopilotSku = it }, label = { Text("Co-Pilot SKU") }, modifier = Modifier.weight(1.5f))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Turnkey Managed Flip ('We Take the Wheel')", style = MaterialTheme.typography.titleSmall)
                            Text("Retainer + Rehab % / Monthly Oversight / JV Split", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = managedEnabled, onCheckedChange = { managedEnabled = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = managedRetainerUsd, onValueChange = { managedRetainerUsd = it }, label = { Text("Retainer $") }, modifier = Modifier.weight(0.7f))
                        OutlinedTextField(value = managedRetainerSku, onValueChange = { managedRetainerSku = it }, label = { Text("Retainer SKU") }, modifier = Modifier.weight(1.5f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = managedRehabPct, onValueChange = { managedRehabPct = it }, label = { Text("Rehab Fee %") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = managedOversightUsd, onValueChange = { managedOversightUsd = it }, label = { Text("Oversight $/mo") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = managedProfitPct, onValueChange = { managedProfitPct = it }, label = { Text("JV Split %") }, modifier = Modifier.weight(1f))
                    }

                    OutlinedTextField(
                        value = billingNotes,
                        onValueChange = { billingNotes = it },
                        label = { Text("Admin Billing Notes") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            viewModel.saveMonetizationConfig(
                                signUpFeeEnabled = signUpEnabled,
                                signUpFeeAmountUsd = signUpAmount.toDoubleOrNull() ?: 49.0,
                                signUpFeeProductId = signUpSku,
                                monthlySubscriptionEnabled = monthlyEnabled,
                                monthlySubscriptionAmountUsd = monthlyAmount.toDoubleOrNull() ?: 29.0,
                                monthlySubscriptionProductId = monthlySku,
                                requirePaymentForProfilePublish = requirePayment,
                                billingNotes = billingNotes,
                                investorStarterEnabled = investorStarterEnabled,
                                investorStarterMonthlyUsd = investorStarterAmount.toDoubleOrNull() ?: 49.0,
                                investorStarterProductId = investorStarterSku,
                                partnerCopilotEnabled = partnerCopilotEnabled,
                                partnerCopilotMonthlyUsd = partnerCopilotAmount.toDoubleOrNull() ?: 149.0,
                                partnerCopilotProductId = partnerCopilotSku,
                                managedPartnershipEnabled = managedEnabled,
                                managedSetupRetainerUsd = managedRetainerUsd.toDoubleOrNull() ?: 950.0,
                                managedRetainerProductId = managedRetainerSku,
                                managedFeePercentOfRehab = managedRehabPct.toDoubleOrNull() ?: 10.0,
                                managedMonthlyOversightUsd = managedOversightUsd.toDoubleOrNull() ?: 495.0,
                                managedProfitSplitPct = managedProfitPct.toDoubleOrNull() ?: 20.0
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("save_backend_controls_button")
                    ) {
                        Text("Save Backend Controls")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContractorGigAndBidBoardView(
    gigsState: UiState<List<com.example.data.model.ContractorGig>>,
    viewModel: FlipViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isAdmin = viewModel.isMonetizationAdmin()
    val gigs = (gigsState as? UiState.Success)?.data.orEmpty()

    var showPostGigDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("AI Scope Bid Board & Gig Uploads", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Upload job photos & descriptions. AI automatically suggests the optimal scope, upsells features customers may miss (e.g. premium hardware, smart automation), and prepares bids for contractor review once approved by a manager.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(
                        onClick = { showPostGigDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("post_new_gig_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Upload New Gig / Project Opportunity")
                    }
                }
            }
        }

        if (gigs.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("No Gigs Listed on the Bid Board Yet", style = MaterialTheme.typography.titleSmall)
                        Text("Post a gig above to generate AI scope recommendations and commercial opportunities.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            items(gigs, key = { it.id }) { gig ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(gig.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Surface(
                                color = if (gig.status == "APPROVED_BID_BOARD") com.example.ui.theme.ProfitGreen.copy(alpha = 0.2f) else MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(gig.status, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                            }
                        }
                        Text("${gig.propertyAddress} • Budget: ${com.example.data.model.ContractorPaymentHelper.formatUsd(gig.budgetUsd)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(gig.description, style = MaterialTheme.typography.bodyMedium)

                        if (gig.aiUpsellSuggestions.isNotBlank()) {
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("AI Upsell & Scope Recommendations", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    Text(gig.aiUpsellSuggestions, style = MaterialTheme.typography.bodySmall)
                                    Text(gig.aiRecommendedApproach, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        if (isAdmin && gig.status == "PENDING_APPROVAL") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { viewModel.approveGig(gig.id, "APPROVED_BID_BOARD") },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Manager Approve for Bid Board") }
                                OutlinedButton(
                                    onClick = { viewModel.approveGig(gig.id, "REJECTED") },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Reject", color = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPostGigDialog) {
        var gigTitle by remember { mutableStateOf("") }
        var gigDesc by remember { mutableStateOf("") }
        var gigAddress by remember { mutableStateOf("") }
        var gigBudget by remember { mutableStateOf("15000") }
        var photoUri by remember { mutableStateOf<Uri?>(null) }
        var base64Photo by remember { mutableStateOf("") }

        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                photoUri = uri
                scope.launch {
                    FloorPlanProcessor.compressUriToBase64(context, uri).onSuccess { base64Photo = it }
                }
            }
        }

        AlertDialog(
            onDismissRequest = { showPostGigDialog = false },
            title = { Text("Upload Gig & AI Scope Estimator") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(value = gigTitle, onValueChange = { gigTitle = it }, label = { Text("Project / Gig Title *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = gigAddress, onValueChange = { gigAddress = it }, label = { Text("Property Address / Location *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = gigBudget, onValueChange = { gigBudget = it }, label = { Text("Estimated Budget ($)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = gigDesc, onValueChange = { gigDesc = it }, label = { Text("Scope Description *") }, minLines = 2, modifier = Modifier.fillMaxWidth())

                    OutlinedButton(
                        onClick = { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(androidx.compose.material.icons.Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (photoUri == null) "Attach Gig Photo" else "Photo Attached Successfully")
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = gigTitle.isNotBlank() && gigAddress.isNotBlank() && gigDesc.isNotBlank(),
                    onClick = {
                        viewModel.createContractorGig(
                            title = gigTitle,
                            description = gigDesc,
                            address = gigAddress,
                            budget = gigBudget.toDoubleOrNull() ?: 10000.0,
                            sector = PropertySector.RESIDENTIAL,
                            photoBase64 = base64Photo
                        )
                        showPostGigDialog = false
                    }
                ) { Text("Post Gig (AI Analysis)") }
            },
            dismissButton = { TextButton(onClick = { showPostGigDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun RetailerAccountsAndKickbacksView(
    retailerAccountsState: UiState<List<com.example.data.model.RetailerAccountLink>>,
    adminKickbacksState: UiState<List<com.example.data.model.AdminKickbackRecord>>,
    viewModel: FlipViewModel
) {
    val isAdmin = viewModel.isMonetizationAdmin()
    val accounts = (retailerAccountsState as? UiState.Success)?.data.orEmpty()
    val kickbacks = (adminKickbacksState as? UiState.Success)?.data.orEmpty()

    var showLinkDialog by remember { mutableStateOf(false) }
    var selectedRetailer by remember { mutableStateOf("Home Depot Pro") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Home Depot Pro & Lowe's Pro Account Linking", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Link your Home Depot Pro or Lowe's Pro accounts to save projects, assign customers, order materials, and automatically track 3.5% kickbacks and commissions for admin account holders.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { selectedRetailer = "Home Depot Pro"; showLinkDialog = true },
                            modifier = Modifier.weight(1f)
                        ) { Text("Link Home Depot Pro") }
                        OutlinedButton(
                            onClick = { selectedRetailer = "Lowe's Pro"; showLinkDialog = true },
                            modifier = Modifier.weight(1f)
                        ) { Text("Link Lowe's Pro") }
                    }
                }
            }
        }

        if (accounts.isNotEmpty()) {
            item { Text("Linked Retailer Pro Accounts (${accounts.size})", style = MaterialTheme.typography.titleMedium) }
            items(accounts, key = { it.id }) { acc ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(acc.retailerName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Account #: ${acc.accountNumber} • Email: ${acc.loginEmail}", style = MaterialTheme.typography.bodySmall)
                        Text("Kickback Commission Rate: ${acc.kickbackPercent}% on Orders", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        if (isAdmin) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Admin Kickback & Commission Dashboard", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        val totalKickbacks = kickbacks.sumOf { it.commissionEarnedUsd }
                        val totalVolume = kickbacks.sumOf { it.orderAmountUsd }
                        Text("Total Order Volume: ${com.example.data.model.ContractorPaymentHelper.formatUsd(totalVolume)}", style = MaterialTheme.typography.bodyMedium)
                        Text("Total Kickbacks Earned (3.5%): ${com.example.data.model.ContractorPaymentHelper.formatUsd(totalKickbacks)}", style = MaterialTheme.typography.titleSmall, color = com.example.ui.theme.ProfitGreen, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showLinkDialog) {
        var accountNumber by remember { mutableStateOf("") }
        var loginEmail by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showLinkDialog = false },
            title = { Text("Link $selectedRetailer Account") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = accountNumber, onValueChange = { accountNumber = it }, label = { Text("Pro Account / Card # *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = loginEmail, onValueChange = { loginEmail = it }, label = { Text("Account Login Email *") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    enabled = accountNumber.isNotBlank() && loginEmail.isNotBlank(),
                    onClick = {
                        viewModel.linkRetailerAccount(selectedRetailer, accountNumber, loginEmail)
                        showLinkDialog = false
                    }
                ) { Text("Link Account") }
            },
            dismissButton = { TextButton(onClick = { showLinkDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun AiCustomerHomepageView(
    ownProfile: ContractorProfile?,
    viewModel: FlipViewModel
) {
    var showConfirmDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("AI Customer Homepage & Assistant Generator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Would you like me to create your homepage for your customers? Our AI assistant will automatically generate a professional business landing page and customer update assistant based on your sign-up profile information.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                        onClick = { showConfirmDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("generate_ai_homepage_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Yes, Create My Customer Homepage & AI Assistant")
                    }
                }
            }
        }

        if (ownProfile != null && ownProfile.aiCustomerLandingPageHtml.isNotBlank()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Generated Customer Homepage Preview", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(ownProfile.businessName.ifBlank { "My Business" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text("Service Area: ${ownProfile.serviceArea.ifBlank { "Local" }}", style = MaterialTheme.typography.bodySmall)
                                Text("Specialties: ${ownProfile.skills.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
                                Text("Bio: ${ownProfile.bio}", style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(4.dp))
                                Surface(color = com.example.ui.theme.ProfitGreen.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                                    Text("AI Assistant Greeting: ${ownProfile.aiCustomerAssistantGreeting}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(8.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = { Text("Generate Customer Homepage") },
            text = { Text("Would you like AI to analyze your profile and instantly build your company's branded customer landing page and AI update assistant?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.generateAiCustomerHomepage(
                            businessName = ownProfile?.businessName?.ifBlank { "Project Buddy Pro" } ?: "Project Buddy Pro",
                            serviceArea = ownProfile?.serviceArea ?: "Local Area",
                            skills = ownProfile?.skills.orEmpty(),
                            bio = ownProfile?.bio ?: "Professional remodeling and construction services."
                        )
                        showConfirmDialog = false
                    }
                ) { Text("Create Homepage") }
            },
            dismissButton = { TextButton(onClick = { showConfirmDialog = false }) { Text("Cancel") } }
        )
    }
}


