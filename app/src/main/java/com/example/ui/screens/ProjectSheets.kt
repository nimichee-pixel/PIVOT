package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AutoReportCadence
import com.example.data.model.FlipPhase
import com.example.data.model.FlipProject
import com.example.data.model.ProjectScale
import com.example.data.model.PropertySector
import com.example.data.model.TeamRole
import com.example.data.remote.NominatimAddressResult
import com.example.notifications.InAppAlert
import com.example.ui.FlipViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateProjectDialog(
    addressResults: List<NominatimAddressResult>,
    isMlsBusy: Boolean,
    viewModel: FlipViewModel,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var propertySector by remember { mutableStateOf(PropertySector.RESIDENTIAL) }
    var projectScale by remember { mutableStateOf(ProjectScale.WHOLE_HOME) }
    var unitCount by remember { mutableStateOf("1") }
    var address by remember { mutableStateOf("") }
    var cityStateZip by remember { mutableStateOf("") }
    var mlsNumber by remember { mutableStateOf("") }
    var resoUrl by remember { mutableStateOf("") }
    var resoToken by remember { mutableStateOf("") }
    var listPrice by remember { mutableStateOf("") }
    var sqft by remember { mutableStateOf("") }
    var beds by remember { mutableStateOf("") }
    var baths by remember { mutableStateOf("") }
    var purchasePrice by remember { mutableStateOf("225000") }
    var rehabBudget by remember { mutableStateOf("55000") }
    var arvEstimate by remember { mutableStateOf("365000") }
    var holdingMonths by remember { mutableStateOf("4") }
    var investorEmail by remember { mutableStateOf("") }
    var showResoInputs by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Renovation Project") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Property Sector *", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PropertySector.entries.forEach { sector ->
                        FilterChip(
                            selected = propertySector == sector,
                            onClick = {
                                propertySector = sector
                                if (sector == PropertySector.COMMERCIAL && projectScale.defaultSector != PropertySector.COMMERCIAL) {
                                    projectScale = ProjectScale.HOSPITALITY
                                } else if (sector == PropertySector.RESIDENTIAL && projectScale.defaultSector != PropertySector.RESIDENTIAL) {
                                    projectScale = ProjectScale.WHOLE_HOME
                                }
                            },
                            label = { Text(sector.label) },
                            modifier = Modifier.testTag("sector_${sector.name.lowercase()}")
                        )
                    }
                }

                Text("Project Scope / Scale", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProjectScale.entries.forEach { scale ->
                        FilterChip(
                            selected = projectScale == scale,
                            onClick = {
                                projectScale = scale
                                propertySector = scale.defaultSector
                            },
                            label = { Text(scale.label) },
                            modifier = Modifier.testTag("scale_${scale.name.lowercase()}")
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Project Name *") },
                        modifier = Modifier.weight(1.6f)
                    )
                    OutlinedTextField(
                        value = unitCount,
                        onValueChange = { unitCount = it },
                        label = { Text("Rooms / Keys") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Street Address *") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { viewModel.lookupAddress("$address $cityStateZip") },
                        enabled = !isMlsBusy && address.isNotBlank()
                    ) {
                        if (isMlsBusy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Default.Search, contentDescription = "Verify Address", modifier = Modifier.size(18.dp))
                    }
                }
                if (addressResults.isNotEmpty()) {
                    addressResults.take(3).forEach { hit ->
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val det = hit.address
                                    val street = listOfNotNull(det?.houseNumber, det?.road).joinToString(" ")
                                    if (street.isNotBlank()) address = street
                                    val city = det?.city ?: det?.town ?: det?.village
                                    cityStateZip = listOfNotNull(
                                        city,
                                        listOfNotNull(det?.state, det?.postcode).joinToString(" ").takeIf { it.isNotBlank() }
                                    ).joinToString(", ")
                                    viewModel.clearAddressResults()
                                }
                        ) {
                            Text(
                                text = hit.displayName,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = cityStateZip,
                    onValueChange = { cityStateZip = it },
                    label = { Text("City, State, ZIP") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = mlsNumber,
                        onValueChange = { mlsNumber = it },
                        label = { Text("MLS # (optional)") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sqft,
                        onValueChange = { sqft = it },
                        label = { Text("Sq Ft") },
                        modifier = Modifier.weight(1f)
                    )
                }
                TextButton(onClick = { showResoInputs = !showResoInputs }) {
                    Text(if (showResoInputs) "Hide RESO MLS API Pull" else "Pull Live Data via RESO MLS API")
                }
                if (showResoInputs) {
                    OutlinedTextField(value = resoUrl, onValueChange = { resoUrl = it }, label = { Text("RESO OData Base URL (https://...)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = resoToken, onValueChange = { resoToken = it }, label = { Text("RESO Bearer Token") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        enabled = !isMlsBusy && resoUrl.isNotBlank() && resoToken.isNotBlank() && mlsNumber.isNotBlank(),
                        onClick = {
                            viewModel.pullFromResoMls(resoUrl, resoToken, mlsNumber) { pulled ->
                                if (pulled.streetAddress.isNotBlank()) address = pulled.streetAddress
                                if (pulled.cityStateZip.isNotBlank()) cityStateZip = pulled.cityStateZip
                                if (pulled.listPrice > 0) listPrice = pulled.listPrice.toInt().toString()
                                if (pulled.sqft > 0) sqft = pulled.sqft.toString()
                                if (pulled.beds > 0) beds = pulled.beds.toString()
                                if (pulled.baths > 0) baths = pulled.baths.toString()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Fetch MLS Record") }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = purchasePrice, onValueChange = { purchasePrice = it }, label = { Text("Purchase $") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = rehabBudget, onValueChange = { rehabBudget = it }, label = { Text("Rehab Budget $") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = arvEstimate, onValueChange = { arvEstimate = it }, label = { Text("Target ARV $") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = holdingMonths, onValueChange = { holdingMonths = it }, label = { Text("Hold Mos") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(
                    value = investorEmail,
                    onValueChange = { investorEmail = it },
                    label = { Text("Financier / Investor Email (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && address.isNotBlank(),
                onClick = {
                    val pPrice = purchasePrice.toDoubleOrNull() ?: 0.0
                    viewModel.createProject(
                        title = title,
                        address = address,
                        cityStateZip = cityStateZip,
                        propertySector = propertySector,
                        projectScale = projectScale,
                        unitCount = (unitCount.toLongOrNull() ?: 1L).coerceIn(1L, 10_000L),
                        phase = FlipPhase.ACQUISITION,
                        mlsNumber = mlsNumber,
                        mlsSource = if (resoUrl.isNotBlank()) "RESO API" else "Manual / Portal",
                        listPrice = listPrice.toDoubleOrNull() ?: pPrice,
                        sqft = sqft.toLongOrNull() ?: 0L,
                        beds = beds.toDoubleOrNull() ?: 0.0,
                        baths = baths.toDoubleOrNull() ?: 0.0,
                        yearBuilt = 0L,
                        lotSqft = 0L,
                        daysOnMarket = 0L,
                        purchasePrice = pPrice,
                        closingCosts = (pPrice * 0.025),
                        rehabBudget = rehabBudget.toDoubleOrNull() ?: 0.0,
                        arvEstimate = arvEstimate.toDoubleOrNull() ?: 0.0,
                        holdingMonths = (holdingMonths.toLongOrNull() ?: 4L).coerceIn(1L, 120L),
                        monthlyHoldingCost = 1800.0,
                        sellingCostPct = 6.0,
                        cashInvested = 0.0,
                        financedAmount = pPrice * 0.75,
                        interestRatePct = 9.5,
                        investorEmail = investorEmail,
                        autoReportCadence = AutoReportCadence.WEEKLY,
                        notes = ""
                    )
                    viewModel.clearAddressResults()
                    onDismiss()
                },
                modifier = Modifier.testTag("confirm_create_project_button")
            ) { Text("Create Project") }
        },
        dismissButton = {
            TextButton(onClick = { viewModel.clearAddressResults(); onDismiss() }) { Text("Cancel") }
        }
    )
}

@Composable
fun MlsLookupDialog(
    project: FlipProject,
    isMlsBusy: Boolean,
    viewModel: FlipViewModel,
    onDismiss: () -> Unit
) {
    var mlsNumber by remember { mutableStateOf(project.mlsNumber) }
    var resoUrl by remember { mutableStateOf("") }
    var resoToken by remember { mutableStateOf("") }
    var listPrice by remember { mutableStateOf(if (project.listPrice > 0) project.listPrice.toInt().toString() else "") }
    var sqft by remember { mutableStateOf(if (project.sqft > 0) project.sqft.toString() else "") }
    var beds by remember { mutableStateOf(if (project.beds > 0) project.beds.toString() else "") }
    var baths by remember { mutableStateOf(if (project.baths > 0) project.baths.toString() else "") }
    var yearBuilt by remember { mutableStateOf(if (project.yearBuilt > 0) project.yearBuilt.toString() else "") }
    var dom by remember { mutableStateOf(if (project.daysOnMarket > 0) project.daysOnMarket.toString() else "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("MLS Data Pull & Specs") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Connect a RESO Web API MLS feed to pull live listing data automatically, or enter verified MLS specs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(value = mlsNumber, onValueChange = { mlsNumber = it }, label = { Text("MLS Listing ID") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = resoUrl, onValueChange = { resoUrl = it }, label = { Text("RESO OData Base URL (optional)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = resoToken, onValueChange = { resoToken = it }, label = { Text("RESO Bearer Token (optional)") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(
                    enabled = !isMlsBusy && resoUrl.isNotBlank() && resoToken.isNotBlank() && mlsNumber.isNotBlank(),
                    onClick = {
                        viewModel.pullFromResoMls(resoUrl, resoToken, mlsNumber) { pulled ->
                            listPrice = pulled.listPrice.toInt().toString()
                            sqft = pulled.sqft.toString()
                            beds = pulled.beds.toString()
                            baths = pulled.baths.toString()
                            yearBuilt = pulled.yearBuilt.toString()
                            dom = pulled.daysOnMarket.toString()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isMlsBusy) "Pulling MLS..." else "Pull from RESO MLS API")
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = listPrice, onValueChange = { listPrice = it }, label = { Text("List Price $") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = sqft, onValueChange = { sqft = it }, label = { Text("Sq Ft") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = beds, onValueChange = { beds = it }, label = { Text("Beds") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = baths, onValueChange = { baths = it }, label = { Text("Baths") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = yearBuilt, onValueChange = { yearBuilt = it }, label = { Text("Year Built") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = dom, onValueChange = { dom = it }, label = { Text("Days on Mkt") }, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    viewModel.updateActiveProject(
                        mapOf(
                            "mlsNumber" to mlsNumber.trim().take(40),
                            "mlsSource" to if (resoUrl.isNotBlank()) "RESO Web API" else "Verified MLS",
                            "listPrice" to (listPrice.toDoubleOrNull() ?: project.listPrice).coerceAtLeast(0.0),
                            "sqft" to (sqft.toLongOrNull() ?: project.sqft).coerceIn(0L, 1_000_000L),
                            "beds" to (beds.toDoubleOrNull() ?: project.beds).coerceIn(0.0, 100.0),
                            "baths" to (baths.toDoubleOrNull() ?: project.baths).coerceIn(0.0, 100.0),
                            "yearBuilt" to (yearBuilt.toLongOrNull() ?: project.yearBuilt).coerceIn(0L, 2100L),
                            "daysOnMarket" to (dom.toLongOrNull() ?: project.daysOnMarket).coerceIn(0L, 10_000L)
                        ),
                        "Saved MLS property specs"
                    )
                    onDismiss()
                }
            ) { Text("Save MLS Specs") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JoinProjectDialog(
    onDismiss: () -> Unit,
    onJoin: (String, TeamRole) -> Unit
) {
    var code by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(TeamRole.CONTRACTOR) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Join Shared Flip Project") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Enter the 6-character invite code shared by the property owner to watch progress, log updates, or monitor investor metrics.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase() },
                    label = { Text("Project Invite Code *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Select Your Role", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(TeamRole.PARTNER, TeamRole.CONTRACTOR, TeamRole.SUBCONTRACTOR, TeamRole.INVESTOR)
                        .forEach { role ->
                            FilterChip(
                                selected = selectedRole == role,
                                onClick = { selectedRole = role },
                                label = { Text(role.badge) }
                            )
                        }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = code.trim().length >= 4,
                onClick = { onJoin(code.trim(), selectedRole) }
            ) { Text("Join Project") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun NotificationsAndProfileDialog(
    alerts: List<InAppAlert>,
    displayName: String,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onClearAlerts: () -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Live Alerts & Account") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Signed in as $displayName", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                if (!hasNotificationPermission) {
                    OutlinedButton(
                        onClick = onRequestNotificationPermission,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Enable Push Notifications")
                    }
                } else {
                    Text(
                        "Real-time status notifications are enabled for team updates and site photos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Recent Real-Time Alerts (${alerts.size})", style = MaterialTheme.typography.labelLarge)
                    if (alerts.isNotEmpty()) {
                        TextButton(onClick = onClearAlerts) { Text("Clear") }
                    }
                }

                if (alerts.isEmpty()) {
                    Text(
                        "No new alerts yet. Updates from contractors, partners, and investors will appear here in real time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    alerts.take(8).forEach { alert ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(alert.title, style = MaterialTheme.typography.labelLarge)
                                Text(alert.body, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
        dismissButton = {
            TextButton(onClick = onSignOut) {
                Text("Sign Out", color = MaterialTheme.colorScheme.error)
            }
        }
    )
}
