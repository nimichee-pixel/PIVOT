package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ContractorCustomer
import com.example.data.model.ContractorEstimate
import com.example.data.model.ContractorEstimateStatus
import com.example.data.model.ContractorInvoice
import com.example.data.model.ContractorLineItem
import com.example.data.model.ContractorPaymentHelper
import com.example.data.model.ContractorProfile
import com.example.data.model.InvoiceStatus
import com.example.data.model.PropertySector
import com.example.ui.FlipViewModel
import com.example.ui.UiState
import com.example.ui.theme.SlateTealDeep

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContractorPaymentPlatformsCard(
    cashAppTag: String,
    onCashAppChange: (String) -> Unit,
    venmoHandle: String,
    onVenmoChange: (String) -> Unit,
    paypalMeHandle: String,
    onPayPalChange: (String) -> Unit,
    zelleContact: String,
    onZelleChange: (String) -> Unit,
    customPaymentUrl: String,
    onCustomUrlChange: (String) -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text("Client Payment Platforms (Free Links)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Connect Cash App, Venmo, PayPal, Zelle, or a custom payment link so clients can pay your project invoices in one tap.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = cashAppTag,
                onValueChange = onCashAppChange,
                label = { Text("Cash App \$Cashtag (e.g. \$SummitBuild)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("payment_cashapp_input")
            )
            OutlinedTextField(
                value = venmoHandle,
                onValueChange = onVenmoChange,
                label = { Text("Venmo @Handle (e.g. @SummitBuild)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("payment_venmo_input")
            )
            OutlinedTextField(
                value = paypalMeHandle,
                onValueChange = onPayPalChange,
                label = { Text("PayPal.me Username (e.g. summitbuild)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("payment_paypal_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = zelleContact,
                    onValueChange = onZelleChange,
                    label = { Text("Zelle Email / Phone") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = customPaymentUrl,
                    onValueChange = onCustomUrlChange,
                    label = { Text("Custom Pay URL") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            val connected = buildList {
                if (cashAppTag.isNotBlank()) add("Cash App")
                if (venmoHandle.isNotBlank()) add("Venmo")
                if (paypalMeHandle.isNotBlank()) add("PayPal")
                if (zelleContact.isNotBlank()) add("Zelle")
                if (customPaymentUrl.isNotBlank()) add("Pay Link")
            }
            if (connected.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    connected.forEach { method ->
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(16.dp)) {
                            Text(
                                text = "$method Ready",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContractorCustomersView(
    customersState: UiState<List<ContractorCustomer>>,
    viewModel: FlipViewModel,
    onCreateEstimateForCustomer: (ContractorCustomer) -> Unit
) {
    val context = LocalContext.current
    val customers = (customersState as? UiState.Success)?.data.orEmpty()
    var searchQuery by remember { mutableStateOf("") }
    var editingCustomer by remember { mutableStateOf<ContractorCustomer?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val filtered = remember(customers, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) customers
        else customers.filter {
            it.fullName.lowercase().contains(q) ||
                it.companyName.lowercase().contains(q) ||
                it.propertyAddress.lowercase().contains(q) ||
                it.phone.lowercase().contains(q) ||
                it.email.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = SlateTealDeep)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Customer Contact Directory", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text(
                                "${customers.size} saved residential & commercial clients",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                        Button(
                            onClick = { showCreateDialog = true },
                            modifier = Modifier.testTag("add_customer_button")
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Client")
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search contacts by name, company, phone, or site") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("customer_search_input")
            )
        }

        if (customersState is UiState.Error) {
            item { ErrorBanner(customersState.message) }
        }

        if (filtered.isEmpty() && customersState !is UiState.Loading) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (customers.isEmpty()) "No Customer Contacts Yet" else "No Matching Contacts",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Store client phone numbers, emails, job-site addresses, and project notes for 1-tap quotes and invoicing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { customer ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(customer.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                if (customer.companyName.isNotBlank()) {
                                    Text(
                                        customer.companyName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp)) {
                                Text(
                                    customer.sectorEnum().label,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (customer.propertyAddress.isNotBlank() || customer.cityStateZip.isNotBlank()) {
                            Text(
                                text = listOf(customer.propertyAddress, customer.cityStateZip)
                                    .filter { it.isNotBlank() }
                                    .joinToString(", "),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (customer.phone.isNotBlank() || customer.email.isNotBlank()) {
                            Text(
                                text = listOf(customer.phone, customer.email)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (customer.notes.isNotBlank()) {
                            Text(
                                text = customer.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = { onCreateEstimateForCustomer(customer) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("New Estimate")
                            }
                            if (customer.phone.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${customer.phone}")))
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Call")
                                }
                            }
                            if (customer.email.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${Uri.encode(customer.email)}"))
                                        context.startActivity(Intent.createChooser(intent, "Email Customer"))
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Email")
                                }
                            }
                            IconButton(onClick = { editingCustomer = customer }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit customer")
                            }
                            IconButton(onClick = { viewModel.deleteContractorCustomer(customer.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete customer")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog || editingCustomer != null) {
        CustomerEditorDialog(
            initial = editingCustomer,
            onDismiss = {
                showCreateDialog = false
                editingCustomer = null
            },
            onSave = { fullName, company, phone, email, address, cityZip, sector, notes ->
                viewModel.saveContractorCustomer(
                    customerId = editingCustomer?.id,
                    fullName = fullName,
                    companyName = company,
                    phone = phone,
                    email = email,
                    propertyAddress = address,
                    cityStateZip = cityZip,
                    projectSector = sector,
                    notes = notes
                )
                showCreateDialog = false
                editingCustomer = null
            }
        )
    }
}

@Composable
private fun CustomerEditorDialog(
    initial: ContractorCustomer?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, PropertySector, String) -> Unit
) {
    var fullName by remember(initial) { mutableStateOf(initial?.fullName.orEmpty()) }
    var companyName by remember(initial) { mutableStateOf(initial?.companyName.orEmpty()) }
    var phone by remember(initial) { mutableStateOf(initial?.phone.orEmpty()) }
    var email by remember(initial) { mutableStateOf(initial?.email.orEmpty()) }
    var propertyAddress by remember(initial) { mutableStateOf(initial?.propertyAddress.orEmpty()) }
    var cityStateZip by remember(initial) { mutableStateOf(initial?.cityStateZip.orEmpty()) }
    var sector by remember(initial) { mutableStateOf(initial?.sectorEnum() ?: PropertySector.RESIDENTIAL) }
    var notes by remember(initial) { mutableStateOf(initial?.notes.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Customer Contact" else "Edit Customer Contact") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 430.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Client Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("customer_name_input")
                )
                OutlinedTextField(
                    value = companyName,
                    onValueChange = { companyName = it },
                    label = { Text("Company / Property Group (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = propertyAddress,
                    onValueChange = { propertyAddress = it },
                    label = { Text("Site Street Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cityStateZip,
                    onValueChange = { cityStateZip = it },
                    label = { Text("City, State ZIP") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PropertySector.entries.forEach { s ->
                        FilterChip(
                            selected = sector == s,
                            onClick = { sector = s },
                            label = { Text(s.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Client / Job Notes") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = fullName.isNotBlank(),
                onClick = {
                    onSave(fullName, companyName, phone, email, propertyAddress, cityStateZip, sector, notes)
                },
                modifier = Modifier.testTag("save_customer_button")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContractorEstimatesView(
    estimatesState: UiState<List<ContractorEstimate>>,
    customers: List<ContractorCustomer>,
    prefillCustomer: ContractorCustomer?,
    onClearPrefill: () -> Unit,
    viewModel: FlipViewModel,
    onConvertedToInvoice: () -> Unit
) {
    val context = LocalContext.current
    val estimates = (estimatesState as? UiState.Success)?.data.orEmpty()
    var showBuilder by remember(prefillCustomer) { mutableStateOf(prefillCustomer != null) }
    var editingEstimate by remember { mutableStateOf<ContractorEstimate?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = SlateTealDeep)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Client Estimates & Quotes", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Text(
                            "Build itemized bids and convert approved estimates into payable invoices in one tap.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            editingEstimate = null
                            showBuilder = true
                        },
                        modifier = Modifier.testTag("new_contractor_estimate_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Quote")
                    }
                }
            }
        }

        if (estimatesState is UiState.Error) {
            item { ErrorBanner(estimatesState.message) }
        }

        if (estimates.isEmpty() && estimatesState !is UiState.Loading) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("No Client Estimates Yet", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Create a quote for a saved customer or new lead, send it by email/text, and tap 'Convert to Invoice' when ready.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(estimates, key = { it.id }) { est ->
                val status = est.statusEnum()
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(est.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "${est.customerName} • ${est.sectorEnum().label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (est.propertyAddress.isNotBlank()) {
                                    Text(est.propertyAddress, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    ContractorPaymentHelper.formatUsd(est.totalAmount),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Surface(
                                    color = if (status == ContractorEstimateStatus.CONVERTED) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        status.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        HorizontalDivider()
                        est.parsedItems().take(4).forEach { li ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    "${li.description} (${li.quantity} ${li.unit})",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    ContractorPaymentHelper.formatUsd(li.lineTotal()),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        if (status != ContractorEstimateStatus.CONVERTED) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    ContractorEstimateStatus.DRAFT,
                                    ContractorEstimateStatus.SENT,
                                    ContractorEstimateStatus.APPROVED
                                ).forEach { st ->
                                    FilterChip(
                                        selected = status == st,
                                        onClick = { viewModel.updateContractorEstimateStatus(est.id, st) },
                                        label = { Text(st.label) }
                                    )
                                }
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (status != ContractorEstimateStatus.CONVERTED) {
                                Button(
                                    onClick = {
                                        viewModel.convertEstimateToInvoice(est)
                                        onConvertedToInvoice()
                                    },
                                    modifier = Modifier.testTag("convert_estimate_invoice_button")
                                ) {
                                    Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Convert to Invoice")
                                }
                            } else {
                                OutlinedButton(onClick = onConvertedToInvoice) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("View Invoices")
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    val body = viewModel.buildShareableContractorEstimateText(est)
                                    val intent = if (est.customerEmail.isNotBlank()) {
                                        Intent(Intent.ACTION_SENDTO).apply {
                                            data = Uri.parse("mailto:${Uri.encode(est.customerEmail)}")
                                            putExtra(Intent.EXTRA_SUBJECT, "Estimate: ${est.title}")
                                            putExtra(Intent.EXTRA_TEXT, body)
                                        }
                                    } else {
                                        Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "Estimate: ${est.title}")
                                            putExtra(Intent.EXTRA_TEXT, body)
                                        }
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Send Estimate"))
                                }
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Send")
                            }

                            if (status != ContractorEstimateStatus.CONVERTED) {
                                IconButton(onClick = {
                                    editingEstimate = est
                                    showBuilder = true
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit estimate")
                                }
                            }
                            IconButton(onClick = { viewModel.deleteContractorEstimate(est.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete estimate")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBuilder) {
        QuoteOrInvoiceBuilderDialog(
            isInvoiceMode = false,
            customers = customers,
            initialCustomer = prefillCustomer,
            initialEstimate = editingEstimate,
            onDismiss = {
                showBuilder = false
                editingEstimate = null
                onClearPrefill()
            },
            onSave = { custId, custName, custPhone, custEmail, address, title, sector, items, taxPct, discountUsd, dateLabel, notes ->
                viewModel.saveContractorEstimate(
                    estimateId = editingEstimate?.id,
                    customerId = custId,
                    customerName = custName,
                    customerPhone = custPhone,
                    customerEmail = custEmail,
                    propertyAddress = address,
                    title = title,
                    propertySector = sector,
                    items = items,
                    taxPct = taxPct,
                    discountUsd = discountUsd,
                    validUntilLabel = dateLabel,
                    notes = notes,
                    status = editingEstimate?.statusEnum() ?: ContractorEstimateStatus.DRAFT
                )
                showBuilder = false
                editingEstimate = null
                onClearPrefill()
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContractorInvoicesView(
    invoicesState: UiState<List<ContractorInvoice>>,
    customers: List<ContractorCustomer>,
    ownProfile: ContractorProfile?,
    viewModel: FlipViewModel,
    onOpenPaymentSetup: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val invoices = (invoicesState as? UiState.Success)?.data.orEmpty()
    var showNewInvoiceDialog by remember { mutableStateOf(false) }
    var paymentTargetInvoice by remember { mutableStateOf<ContractorInvoice?>(null) }

    val totalBilled = invoices.filter { it.statusEnum() != InvoiceStatus.VOID }.sumOf { it.totalAmount }
    val totalCollected = invoices.filter { it.statusEnum() != InvoiceStatus.VOID }.sumOf { it.amountPaid }
    val totalOutstanding = invoices.filter { it.statusEnum() != InvoiceStatus.VOID }.sumOf { it.balanceDue }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = SlateTealDeep)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Invoices & Payment Collection", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text(
                                "Send invoices with live Cash App, Venmo, PayPal & Zelle payment options.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { showNewInvoiceDialog = true },
                            modifier = Modifier.testTag("new_contractor_invoice_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New Invoice")
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Billed", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f))
                            Text(ContractorPaymentHelper.formatUsd(totalBilled), style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Column {
                            Text("Collected", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f))
                            Text(ContractorPaymentHelper.formatUsd(totalCollected), style = MaterialTheme.typography.titleSmall, color = Color(0xFFB6F2C5), fontWeight = FontWeight.Bold)
                        }
                        Column {
                            Text("Outstanding", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f))
                            Text(ContractorPaymentHelper.formatUsd(totalOutstanding), style = MaterialTheme.typography.titleSmall, color = Color(0xFFFFD3B8), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (invoicesState is UiState.Error) {
            item { ErrorBanner(invoicesState.message) }
        }

        if (invoices.isEmpty() && invoicesState !is UiState.Loading) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("No Invoices Created Yet", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Convert any estimate from the Estimates tab or tap 'New Invoice' above to bill a client and accept Cash App, Venmo, or PayPal.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(invoices, key = { it.id }) { inv ->
                val status = inv.statusEnum()
                val cashApp = inv.cashAppTag.ifBlank { ownProfile?.cashAppTag.orEmpty() }
                val venmo = inv.venmoHandle.ifBlank { ownProfile?.venmoHandle.orEmpty() }
                val paypal = inv.paypalMeHandle.ifBlank { ownProfile?.paypalMeHandle.orEmpty() }
                val zelle = inv.zelleContact.ifBlank { ownProfile?.zelleContact.orEmpty() }
                val customUrl = inv.customPaymentUrl.ifBlank { ownProfile?.customPaymentUrl.orEmpty() }
                val amountToPay = if (inv.balanceDue > 0.0) inv.balanceDue else inv.totalAmount

                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${inv.invoiceNumber} • ${inv.title}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "${inv.customerName} • ${inv.dueDateLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (inv.propertyAddress.isNotBlank()) {
                                    Text(inv.propertyAddress, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    ContractorPaymentHelper.formatUsd(inv.balanceDue),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (status == InvoiceStatus.PAID) Color(0xFF1E6E3E) else MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    "of ${ContractorPaymentHelper.formatUsd(inv.totalAmount)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    color = when (status) {
                                        InvoiceStatus.PAID -> Color(0xFFD5F5E3)
                                        InvoiceStatus.PARTIAL -> Color(0xFFFFF3CD)
                                        else -> MaterialTheme.colorScheme.errorContainer
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        status.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        if (status != InvoiceStatus.PAID && status != InvoiceStatus.VOID) {
                            val hasPayPlatform = cashApp.isNotBlank() || venmo.isNotBlank() ||
                                paypal.isNotBlank() || zelle.isNotBlank() || customUrl.isNotBlank()
                            if (hasPayPlatform) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            "Collect Payment via Connected Platforms (${ContractorPaymentHelper.formatUsd(amountToPay)})",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (cashApp.isNotBlank()) {
                                                OutlinedButton(
                                                    onClick = {
                                                        val url = ContractorPaymentHelper.buildCashAppUrl(cashApp, amountToPay)
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                                ) {
                                                    Text("Cash App")
                                                    Spacer(Modifier.width(4.dp))
                                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                                }
                                            }
                                            if (venmo.isNotBlank()) {
                                                OutlinedButton(
                                                    onClick = {
                                                        val url = ContractorPaymentHelper.buildVenmoUrl(venmo, amountToPay, inv.invoiceNumber)
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                                ) {
                                                    Text("Venmo")
                                                    Spacer(Modifier.width(4.dp))
                                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                                }
                                            }
                                            if (paypal.isNotBlank()) {
                                                OutlinedButton(
                                                    onClick = {
                                                        val url = ContractorPaymentHelper.buildPayPalUrl(paypal, amountToPay)
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                                ) {
                                                    Text("PayPal")
                                                    Spacer(Modifier.width(4.dp))
                                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                                }
                                            }
                                            if (zelle.isNotBlank()) {
                                                OutlinedButton(
                                                    onClick = {
                                                        clipboard.setText(AnnotatedString(zelle))
                                                        Toast.makeText(context, "Copied Zelle handle: $zelle", Toast.LENGTH_SHORT).show()
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                                ) {
                                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Zelle: $zelle")
                                                }
                                            }
                                            if (customUrl.isNotBlank()) {
                                                OutlinedButton(
                                                    onClick = {
                                                        val url = ContractorPaymentHelper.buildNormalizedCustomUrl(customUrl)
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                                ) {
                                                    Text("Pay Link")
                                                    Spacer(Modifier.width(4.dp))
                                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                OutlinedButton(onClick = onOpenPaymentSetup, modifier = Modifier.fillMaxWidth()) {
                                    Text("Connect Cash App, Venmo or PayPal in My Profile")
                                }
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (status != InvoiceStatus.PAID) {
                                Button(
                                    onClick = { paymentTargetInvoice = inv },
                                    modifier = Modifier.testTag("record_invoice_payment_button")
                                ) {
                                    Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Record Payment")
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    val body = viewModel.buildShareableContractorInvoiceText(inv)
                                    val intent = if (inv.customerEmail.isNotBlank()) {
                                        Intent(Intent.ACTION_SENDTO).apply {
                                            data = Uri.parse("mailto:${Uri.encode(inv.customerEmail)}")
                                            putExtra(Intent.EXTRA_SUBJECT, "Invoice ${inv.invoiceNumber}: ${inv.title}")
                                            putExtra(Intent.EXTRA_TEXT, body)
                                        }
                                    } else {
                                        Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "Invoice ${inv.invoiceNumber}: ${inv.title}")
                                            putExtra(Intent.EXTRA_TEXT, body)
                                        }
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Send Invoice & Payment Links"))
                                }
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Send Invoice")
                            }
                            IconButton(onClick = { viewModel.deleteContractorInvoice(inv.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete invoice")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewInvoiceDialog) {
        QuoteOrInvoiceBuilderDialog(
            isInvoiceMode = true,
            customers = customers,
            initialCustomer = null,
            initialEstimate = null,
            onDismiss = { showNewInvoiceDialog = false },
            onSave = { custId, custName, custPhone, custEmail, address, title, sector, items, taxPct, discountUsd, dateLabel, notes ->
                viewModel.saveContractorInvoice(
                    customerId = custId,
                    customerName = custName,
                    customerPhone = custPhone,
                    customerEmail = custEmail,
                    propertyAddress = address,
                    title = title,
                    propertySector = sector,
                    items = items,
                    taxPct = taxPct,
                    discountUsd = discountUsd,
                    dueDateLabel = dateLabel,
                    notes = notes
                )
                showNewInvoiceDialog = false
            }
        )
    }

    paymentTargetInvoice?.let { inv ->
        var amountInput by remember(inv.id) { mutableStateOf(String.format(java.util.Locale.US, "%.2f", inv.totalAmount)) }
        AlertDialog(
            onDismissRequest = { paymentTargetInvoice = null },
            title = { Text("Record Payment • ${inv.invoiceNumber}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Total: ${ContractorPaymentHelper.formatUsd(inv.totalAmount)} • Previously Paid: ${ContractorPaymentHelper.formatUsd(inv.amountPaid)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        label = { Text("Total Amount Paid ($)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { amountInput = String.format(java.util.Locale.US, "%.2f", inv.totalAmount * 0.5) },
                            modifier = Modifier.weight(1f)
                        ) { Text("50% Deposit") }
                        OutlinedButton(
                            onClick = { amountInput = String.format(java.util.Locale.US, "%.2f", inv.totalAmount) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Paid in Full") }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val paid = amountInput.toDoubleOrNull() ?: inv.totalAmount
                        viewModel.recordInvoicePayment(inv, paid)
                        paymentTargetInvoice = null
                    }
                ) { Text("Save Payment") }
            },
            dismissButton = {
                TextButton(onClick = { paymentTargetInvoice = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun QuoteOrInvoiceBuilderDialog(
    isInvoiceMode: Boolean,
    customers: List<ContractorCustomer>,
    initialCustomer: ContractorCustomer?,
    initialEstimate: ContractorEstimate?,
    onDismiss: () -> Unit,
    onSave: (
        customerId: String,
        customerName: String,
        customerPhone: String,
        customerEmail: String,
        propertyAddress: String,
        title: String,
        sector: PropertySector,
        items: List<ContractorLineItem>,
        taxPct: Double,
        discountUsd: Double,
        dateLabel: String,
        notes: String
    ) -> Unit
) {
    var selectedCustomerId by remember { mutableStateOf(initialEstimate?.customerId ?: initialCustomer?.id.orEmpty()) }
    var customerName by remember { mutableStateOf(initialEstimate?.customerName ?: initialCustomer?.fullName.orEmpty()) }
    var customerPhone by remember { mutableStateOf(initialEstimate?.customerPhone ?: initialCustomer?.phone.orEmpty()) }
    var customerEmail by remember { mutableStateOf(initialEstimate?.customerEmail ?: initialCustomer?.email.orEmpty()) }
    var propertyAddress by remember {
        mutableStateOf(
            initialEstimate?.propertyAddress ?: listOfNotNull(
                initialCustomer?.propertyAddress?.takeIf { it.isNotBlank() },
                initialCustomer?.cityStateZip?.takeIf { it.isNotBlank() }
            ).joinToString(", ")
        )
    }
    var title by remember { mutableStateOf(initialEstimate?.title.orEmpty()) }
    var sector by remember { mutableStateOf(initialEstimate?.sectorEnum() ?: initialCustomer?.sectorEnum() ?: PropertySector.RESIDENTIAL) }
    var taxPctInput by remember { mutableStateOf((initialEstimate?.taxPct ?: 0.0).toString()) }
    var discountInput by remember { mutableStateOf((initialEstimate?.discountUsd ?: 0.0).toString()) }
    var dateLabel by remember {
        mutableStateOf(
            initialEstimate?.validUntilLabel?.ifBlank { null }
                ?: if (isInvoiceMode) "Due Upon Receipt" else "Valid for 30 days"
        )
    }
    var notes by remember { mutableStateOf(initialEstimate?.notes.orEmpty()) }

    val lineItems = remember {
        mutableStateListOf<ContractorLineItem>().apply {
            val existing = initialEstimate?.parsedItems().orEmpty()
            if (existing.isNotEmpty()) addAll(existing)
            else add(ContractorLineItem(id = "line_1", category = "Labor & Materials", description = "", quantity = 1.0, unit = "job", unitPrice = 0.0))
        }
    }

    val subtotal = lineItems.sumOf { it.lineTotal() }
    val taxPct = taxPctInput.toDoubleOrNull()?.coerceIn(0.0, 30.0) ?: 0.0
    val discount = discountInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val taxable = (subtotal - discount).coerceAtLeast(0.0)
    val total = taxable + (taxable * taxPct / 100.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    isInvoiceMode -> "Create Client Invoice"
                    initialEstimate != null -> "Edit Estimate"
                    else -> "Create Client Estimate"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (customers.isNotEmpty()) {
                    Text("Quick-Pick Saved Customer", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(customers, key = { it.id }) { cust ->
                            FilterChip(
                                selected = selectedCustomerId == cust.id,
                                onClick = {
                                    selectedCustomerId = cust.id
                                    customerName = cust.fullName
                                    customerPhone = cust.phone
                                    customerEmail = cust.email
                                    propertyAddress = listOf(cust.propertyAddress, cust.cityStateZip)
                                        .filter { it.isNotBlank() }
                                        .joinToString(", ")
                                    sector = cust.sectorEnum()
                                },
                                label = { Text(cust.fullName) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Job / Scope Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("builder_title_input")
                )
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text("Client Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("builder_customer_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customerPhone,
                        onValueChange = { customerPhone = it },
                        label = { Text("Phone") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = customerEmail,
                        onValueChange = { customerEmail = it },
                        label = { Text("Email") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = propertyAddress,
                    onValueChange = { propertyAddress = it },
                    label = { Text("Job Site Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PropertySector.entries.forEach { s ->
                        FilterChip(
                            selected = sector == s,
                            onClick = { sector = s },
                            label = { Text(s.label) }
                        )
                    }
                }

                HorizontalDivider()
                Text("Line Items", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                lineItems.forEachIndexed { idx, item ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = item.description,
                                    onValueChange = { v -> lineItems[idx] = item.copy(description = v) },
                                    label = { Text("Item #${idx + 1} Description *") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                if (lineItems.size > 1) {
                                    IconButton(onClick = { lineItems.removeAt(idx) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Remove line")
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = if (item.quantity == item.quantity.toInt().toDouble()) item.quantity.toInt().toString() else item.quantity.toString(),
                                    onValueChange = { v -> lineItems[idx] = item.copy(quantity = v.toDoubleOrNull() ?: 1.0) },
                                    label = { Text("Qty") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.7f)
                                )
                                OutlinedTextField(
                                    value = item.unit,
                                    onValueChange = { v -> lineItems[idx] = item.copy(unit = v) },
                                    label = { Text("Unit") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.8f)
                                )
                                OutlinedTextField(
                                    value = if (item.unitPrice == 0.0) "" else item.unitPrice.toString(),
                                    onValueChange = { v -> lineItems[idx] = item.copy(unitPrice = v.toDoubleOrNull() ?: 0.0) },
                                    label = { Text("Price $") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        lineItems.add(
                            ContractorLineItem(
                                id = "line_${lineItems.size + 1}",
                                description = "",
                                quantity = 1.0,
                                unit = "job",
                                unitPrice = 0.0
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Line Item")
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = taxPctInput,
                        onValueChange = { taxPctInput = it },
                        label = { Text("Tax %") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = discountInput,
                        onValueChange = { discountInput = it },
                        label = { Text("Discount $") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = dateLabel,
                    onValueChange = { dateLabel = it },
                    label = { Text(if (isInvoiceMode) "Due Terms" else "Quote Valid Until") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Terms / Payment Instructions") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Total: ${ContractorPaymentHelper.formatUsd(total)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && customerName.isNotBlank() && lineItems.any { it.description.isNotBlank() },
                onClick = {
                    onSave(
                        selectedCustomerId,
                        customerName,
                        customerPhone,
                        customerEmail,
                        propertyAddress,
                        title,
                        sector,
                        lineItems.filter { it.description.isNotBlank() },
                        taxPct,
                        discount,
                        dateLabel,
                        notes
                    )
                },
                modifier = Modifier.testTag("save_quote_invoice_button")
            ) { Text(if (isInvoiceMode) "Create Invoice" else "Save Estimate") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
