package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.FlipPhase
import com.example.data.model.FlipProject
import com.example.data.model.PhotoTag
import com.example.data.model.ProjectPhoto
import com.example.data.model.ProjectScale
import com.example.data.model.PropertySector
import com.example.data.model.TeamRole
import com.example.domain.FinancialCalculator
import com.example.domain.FinancialSummary
import com.example.domain.FloorPlanProcessor
import com.example.ui.FlipViewModel
import com.example.ui.UiState
import com.example.ui.theme.SlateTealDeep
import com.example.ui.theme.TerracottaPrimary
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun OverviewScreen(
    projectsState: UiState<List<FlipProject>>,
    activeProject: FlipProject?,
    photosState: UiState<List<ProjectPhoto>>,
    financialSummary: FinancialSummary?,
    viewModel: FlipViewModel,
    onOpenNewProject: () -> Unit,
    onOpenJoinProject: () -> Unit,
    onOpenMlsDialog: () -> Unit,
    onOpenFinanceTab: () -> Unit,
    onOpenEstimator: () -> Unit,
    onOpenPartnerHub: () -> Unit,
    onOpenFinishes: () -> Unit,
    onOpenAiStudio: () -> Unit,
    onOpenFloorScanner: () -> Unit,
    onOpenVisualMeasure: () -> Unit,
    onOpenContractorHub: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var photoCaption by remember { mutableStateOf("") }
    var photoTag by remember { mutableStateOf(PhotoTag.PROGRESS) }
    var showPhasePicker by remember { mutableStateOf(false) }
    var showSectorPicker by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingPhotoUri = uri
            photoCaption = ""
        }
    }

    val projects = (projectsState as? UiState.Success)?.data.orEmpty()
    val photos = (photosState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Project Selector & Action Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onOpenNewProject,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("new_project_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Project")
                }
                OutlinedButton(
                    onClick = onOpenJoinProject,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("join_flip_button")
                ) {
                    Icon(Icons.Default.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Join Code")
                }
            }
        }

        if (projects.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Project Areas (${projects.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(onClick = onOpenNewProject) {
                            Text("+ New Area")
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(projects, key = { it.id }) { proj ->
                            val isSel = proj.id == activeProject?.id
                            Card(
                                onClick = { viewModel.selectProject(proj.id) },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSel) SlateTealDeep else MaterialTheme.colorScheme.surface
                                ),
                                elevation = CardDefaults.cardElevation(defaultElevation = if (isSel) 3.dp else 1.dp),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.width(220.dp).testTag("project_area_card_${proj.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = if (isSel) TerracottaPrimary else MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                proj.sectorEnum().label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isSel) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Text(
                                            if (isSel) "ACTIVE AREA" else proj.phaseEnum().label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSel) Color(0xFFFFB49E) else MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        proj.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isSel) Color.White else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        proj.address.ifBlank { proj.scaleEnum().label },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isSel) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (projectsState is UiState.Error) {
            item {
                ErrorBanner(message = projectsState.message)
            }
        }

        if (activeProject == null && projectsState !is UiState.Loading) {
            item {
                EmptyFlipStateCard(
                    onCreateClick = onOpenNewProject,
                    onJoinClick = onOpenJoinProject
                )
            }
        } else if (activeProject != null) {
            // Active Flip Hero Banner
            item {
                val phase = activeProject.phaseEnum()
                val progress = (phase.stepIndex + 1) / FlipPhase.entries.size.toFloat()
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = SlateTealDeep),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        color = TerracottaPrimary,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = phase.label.uppercase(),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    Surface(
                                        color = Color.White.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.clickable { showSectorPicker = true }
                                    ) {
                                        val units = if (activeProject.unitCount > 1) " • ${activeProject.unitCount} units" else ""
                                        Text(
                                            text = "${activeProject.sectorEnum().label} • ${activeProject.scaleEnum().label}$units",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = activeProject.title,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = buildString {
                                        append(activeProject.address)
                                        if (activeProject.cityStateZip.isNotBlank()) {
                                            append(", ${activeProject.cityStateZip}")
                                        }
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                            }
                            IconButton(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Join my Project Buddy project '${activeProject.title}' (${activeProject.address}) using invite code: ${activeProject.inviteCode}"
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Project Invite"))
                                }
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Share Invite Code", tint = Color.White)
                            }
                        }

                        LinearProgressIndicator(
                            progress = { progress },
                            color = TerracottaPrimary,
                            trackColor = Color.White.copy(alpha = 0.2f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = Color.White.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.clickable {
                                    clipboard.setText(AnnotatedString(activeProject.inviteCode))
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "INVITE: ${activeProject.inviteCode}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Icon(
                                        Icons.Default.ContentCopy,
                                        contentDescription = "Copy invite code",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            TextButton(onClick = { showPhasePicker = true }) {
                                Text("Advance Phase", color = Color(0xFFFFB49E))
                            }
                        }

                        // Crew Role Summary
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = Color.White.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Text(
                                    text = "${activeProject.memberUids.size} Team Members",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            activeProject.memberRoles.values.distinct().forEach { roleRaw ->
                                val r = TeamRole.fromRaw(roleRaw)
                                Surface(
                                    color = Color.White.copy(alpha = 0.10f),
                                    shape = RoundedCornerShape(20.dp)
                                ) {
                                    Text(
                                        text = r.badge,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White.copy(alpha = 0.9f),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Snapshot Financials Card
            if (financialSummary != null) {
                item {
                    Card(
                        onClick = onOpenFinanceTab,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Deal Snapshot", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Open Finance →",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                MetricColumn("ARV Target", FinancialCalculator.formatCurrency(activeProject.arvEstimate))
                                MetricColumn("Rehab Spend", FinancialCalculator.formatCurrency(financialSummary.actualRehabSpend))
                                MetricColumn(
                                    "Base ROI",
                                    FinancialCalculator.formatPercent(financialSummary.baseScenario.simpleRoiPct)
                                )
                                MetricColumn(
                                    "Net Profit",
                                    FinancialCalculator.formatCurrency(financialSummary.baseScenario.netProfit)
                                )
                            }
                        }
                    }
                }
            }

            // Quick Feature Launchers (Estimator, Partner Pipeline, Visual Measure, ROI/Accounting, AI Studio, Finishes, Floor Scan, Contractors)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onOpenPartnerHub,
                            modifier = Modifier.weight(1f).testTag("overview_partner_hub_button")
                        ) { Text("Partner & Tutorials", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        OutlinedButton(
                            onClick = onOpenEstimator,
                            modifier = Modifier.weight(1f).testTag("overview_estimator_button")
                        ) { Text("Project Estimator", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenVisualMeasure,
                            modifier = Modifier.weight(1f).testTag("overview_visual_measure_button")
                        ) { Text("Visual Measure", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        OutlinedButton(
                            onClick = onOpenFinanceTab,
                            modifier = Modifier.weight(1f).testTag("overview_accounting_button")
                        ) { Text("ROI & Accounting", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenAiStudio,
                            modifier = Modifier.weight(1f).testTag("overview_ai_studio_button")
                        ) { Text("AI Studio & Stage", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        OutlinedButton(
                            onClick = onOpenFinishes,
                            modifier = Modifier.weight(1f).testTag("overview_finishes_button")
                        ) { Text("Paint & Finishes", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenFloorScanner,
                            modifier = Modifier.weight(1f).testTag("overview_scanner_button")
                        ) { Text("Floor Plan Scan", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        OutlinedButton(
                            onClick = onOpenContractorHub,
                            modifier = Modifier.weight(1f).testTag("overview_contractors_button")
                        ) { Text("Contractor Suite", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
            }

            // MLS Property Data Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Apartment,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("MLS & Property Specs", style = MaterialTheme.typography.titleMedium)
                            }
                            TextButton(onClick = onOpenMlsDialog) {
                                Text("Pull / Edit MLS")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MetricColumn("MLS #", activeProject.mlsNumber.ifBlank { "Not Linked" })
                            MetricColumn("List Price", FinancialCalculator.formatCurrency(activeProject.listPrice))
                            MetricColumn("Sq Ft", if (activeProject.sqft > 0) "${activeProject.sqft}" else "—")
                            MetricColumn(
                                "Bed/Bath",
                                if (activeProject.beds > 0 || activeProject.baths > 0) {
                                    "${activeProject.beds.toInt()}/${activeProject.baths}"
                                } else "—"
                            )
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Zillow", "Redfin", "Realtor").forEach { portal ->
                                OutlinedButton(
                                    onClick = {
                                        val query = "${activeProject.address} ${activeProject.cityStateZip} ${activeProject.mlsNumber}".trim()
                                        val url = viewModel.buildExternalListingUrl(portal, query)
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(portal, style = MaterialTheme.typography.labelMedium)
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Site Progress Photos Section
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Site Progress Photos (${photos.size})", style = MaterialTheme.typography.titleMedium)
                            Button(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("upload_photo_button")
                            ) {
                                Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Photo")
                            }
                        }

                        if (photos.isEmpty()) {
                            Text(
                                text = "Share before, demo, rough-in, and finished photos so partners and investors can watch progress live.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(photos, key = { it.id }) { photo ->
                                    PhotoCard(photo)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Phase Selector Dialog
    if (showPhasePicker && activeProject != null) {
        AlertDialog(
            onDismissRequest = { showPhasePicker = false },
            title = { Text("Update Flip Phase") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlipPhase.entries.forEach { phase ->
                        val selected = activeProject.phaseEnum() == phase
                        Surface(
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.updateActiveProject(
                                        mapOf("phase" to phase.name),
                                        "Phase moved to ${phase.label}"
                                    )
                                    showPhasePicker = false
                                }
                        ) {
                            Text(
                                text = "${phase.stepIndex + 1}. ${phase.label}",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPhasePicker = false }) { Text("Close") }
            }
        )
    }

    if (showSectorPicker && activeProject != null) {
        var pickedSector by remember(activeProject.id) { mutableStateOf(activeProject.sectorEnum()) }
        var pickedScale by remember(activeProject.id) { mutableStateOf(activeProject.scaleEnum()) }
        var unitsInput by remember(activeProject.id) { mutableStateOf(activeProject.unitCount.toString()) }
        AlertDialog(
            onDismissRequest = { showSectorPicker = false },
            title = { Text("Property Sector & Scale") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Sector", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PropertySector.entries.forEach { s ->
                            FilterChip(
                                selected = pickedSector == s,
                                onClick = { pickedSector = s },
                                label = { Text(s.label) }
                            )
                        }
                    }
                    Text("Scope / Scale (Room to Hotel)", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ProjectScale.entries.forEach { sc ->
                            FilterChip(
                                selected = pickedScale == sc,
                                onClick = { pickedScale = sc; pickedSector = sc.defaultSector },
                                label = { Text(sc.label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = unitsInput,
                        onValueChange = { unitsInput = it },
                        label = { Text("Rooms / Units / Hotel Keys") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateActiveProject(
                            mapOf(
                                "propertySector" to pickedSector.name,
                                "projectScale" to pickedScale.name,
                                "unitCount" to (unitsInput.toLongOrNull() ?: 1L).coerceIn(1L, 10_000L)
                            ),
                            "Updated to ${pickedSector.label} • ${pickedScale.label}"
                        )
                        showSectorPicker = false
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSectorPicker = false }) { Text("Cancel") } }
        )
    }

    // Pending Photo Caption Dialog
    if (pendingPhotoUri != null && activeProject != null) {
        var expandedTag by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { pendingPhotoUri = null },
            title = { Text("Upload Site Photo") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ExposedDropdownMenuBox(
                        expanded = expandedTag,
                        onExpandedChange = { expandedTag = it }
                    ) {
                        OutlinedTextField(
                            value = photoTag.label,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Photo Tag") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedTag) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = expandedTag,
                            onDismissRequest = { expandedTag = false }
                        ) {
                            PhotoTag.entries.forEach { tag ->
                                DropdownMenuItem(
                                    text = { Text(tag.label) },
                                    onClick = {
                                        photoTag = tag
                                        expandedTag = false
                                    }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = photoCaption,
                        onValueChange = { photoCaption = it },
                        label = { Text("Caption (e.g. Kitchen framing complete)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val uri = pendingPhotoUri ?: return@Button
                        pendingPhotoUri = null
                        scope.launch {
                            FloorPlanProcessor.compressUriToBase64(context, uri)
                                .onSuccess { b64 ->
                                    viewModel.uploadProjectPhoto(
                                        caption = photoCaption,
                                        phase = activeProject.phaseEnum(),
                                        tag = photoTag,
                                        imageBase64 = b64
                                    )
                                }
                        }
                    }
                ) {
                    Text("Upload")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPhotoUri = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PhotoCard(photo: ProjectPhoto) {
    val bmp = remember(photo.imageBase64) { FloorPlanProcessor.decodeBase64Bitmap(photo.imageBase64) }
    Card(
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .width(210.dp)
            .height(175.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = photo.caption.ifBlank { "Site photo" },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                        )
                    )
            )
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
            ) {
                Text(
                    text = PhotoTag.fromRaw(photo.tag).label,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                if (photo.caption.isNotBlank()) {
                    Text(
                        text = photo.caption,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${photo.authorName} • ${FlipPhase.fromRaw(photo.phase).label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun MetricColumn(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun EmptyFlipStateCard(
    onCreateClick: () -> Unit,
    onJoinClick: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_flip_1796595321760),
                contentDescription = "House flip starter illustration",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(MaterialTheme.shapes.medium)
            )
            Icon(
                Icons.Default.HomeWork,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
            Text("Start Your First Project", style = MaterialTheme.typography.headlineSmall)
            Text(
                text = "Create a residential remodel, commercial build, or investment project—and collaborate with clients, contractors, or partners via invite code.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(onClick = onCreateClick, modifier = Modifier.weight(1f)) {
                    Text("New Project")
                }
                OutlinedButton(onClick = onJoinClick, modifier = Modifier.weight(1f)) {
                    Text("Enter Code")
                }
            }
        }
    }
}

@Composable
fun ErrorBanner(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(12.dp)
        )
    }
}
