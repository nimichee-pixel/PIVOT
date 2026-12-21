package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ConditionTier
import com.example.data.model.EstimateLineItem
import com.example.data.model.FlipProject
import com.example.data.model.ProjectEstimate
import com.example.data.model.ProjectPhoto
import com.example.data.repository.AiEstimateState
import com.example.domain.FinancialCalculator
import com.example.domain.FloorPlanProcessor
import com.example.domain.ProjectEstimatorEngine
import com.example.ui.FlipViewModel
import com.example.ui.UiState
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.SlateTealDeep
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EstimatorScreen(
    activeProject: FlipProject?,
    estimatesState: UiState<List<ProjectEstimate>>,
    photosState: UiState<List<ProjectPhoto>>,
    viewModel: FlipViewModel
) {
    if (activeProject == null) {
        BoxEmptyHint("Create or join a project in Projects to run location & photo estimates with DIY vs. Pro labor pricing.")
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val aiState by viewModel.aiEstimateState.collectAsStateWithLifecycle()

    var locationInput by remember(activeProject.id) {
        mutableStateOf(activeProject.cityStateZip.ifBlank { activeProject.address })
    }
    var sqftInput by remember(activeProject.id) {
        mutableStateOf(activeProject.sqft.takeIf { it > 0L }?.toString() ?: "1600")
    }
    var selectedCondition by remember(activeProject.id) { mutableStateOf(ConditionTier.STANDARD_FLIP) }
    var notesInput by remember { mutableStateOf("") }
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var observedSummary by remember { mutableStateOf("") }

    val (resolvedMult, resolvedRegionLabel) = remember(locationInput) {
        ProjectEstimatorEngine.resolveLocationMultiplier(locationInput)
    }

    var activeRegionMult by remember(activeProject.id) { mutableDoubleStateOf(resolvedMult) }
    var estimatedWeeks by remember(activeProject.id) { mutableLongStateOf(6L) }
    var estimatedArvUplift by remember(activeProject.id) { mutableDoubleStateOf(35_000.0) }
    var draftTitle by remember(activeProject.id) { mutableStateOf("${activeProject.title} Estimate") }

    val draftItems = remember(activeProject.id) {
        val baseline = ProjectEstimatorEngine.buildBaselineEstimate(
            locationQuery = activeProject.cityStateZip.ifBlank { activeProject.address },
            sector = activeProject.sectorEnum(),
            scale = activeProject.scaleEnum(),
            sqftInput = activeProject.sqft.takeIf { it > 0L } ?: 1600L,
            condition = ConditionTier.STANDARD_FLIP,
            unitCount = activeProject.unitCount
        )
        activeRegionMult = baseline.regionMultiplier
        estimatedWeeks = baseline.estimatedWeeks
        estimatedArvUplift = baseline.estimatedArvUplift
        mutableStateListOf<EstimateLineItem>().apply { addAll(baseline.items) }
    }

    LaunchedEffect(aiState) {
        if (aiState is AiEstimateState.Success) {
            val out = (aiState as AiEstimateState.Success).output
            draftTitle = out.title
            observedSummary = out.observedConditionSummary
            activeRegionMult = out.regionMultiplier
            estimatedWeeks = out.estimatedWeeks
            estimatedArvUplift = out.estimatedArvUplift
            draftItems.clear()
            draftItems.addAll(out.items)
        }
    }

    var showAddLineDialog by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                FloorPlanProcessor.decodeUriBitmap(context, uri, maxDimensionPx = 960)
                    .onSuccess { bmp -> selectedBitmap = bmp }
            }
        }
    }

    val projectPhotos = (photosState as? UiState.Success)?.data.orEmpty()
    val savedEstimates = (estimatesState as? UiState.Success)?.data.orEmpty()

    val totalMaterial = draftItems.sumOf { it.materialCost }
    val totalProLabor = draftItems.sumOf { it.proLaborCost }
    val allProTotal = totalMaterial + totalProLabor
    val selectedTotal = draftItems.sumOf { it.effectiveCost() }
    val diySavings = (allProTotal - selectedTotal).coerceAtLeast(0.0)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Live Estimate Totals Banner
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateTealDeep),
                shape = MaterialTheme.shapes.large
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "PROJECT COST ESTIMATOR",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFFFB49E)
                            )
                            Text(
                                FinancialCalculator.formatCurrency(selectedTotal),
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(color = ProfitGreen, shape = RoundedCornerShape(10.dp)) {
                            Text(
                                "DIY Saves ${FinancialCalculator.formatCurrency(diySavings)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Materials", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f))
                            Text(FinancialCalculator.formatCurrency(totalMaterial), style = MaterialTheme.typography.titleSmall, color = Color.White)
                        }
                        Column {
                            Text("All-Pro Labor", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f))
                            Text(FinancialCalculator.formatCurrency(totalProLabor), style = MaterialTheme.typography.titleSmall, color = Color.White)
                        }
                        Column {
                            Text("Est. Timeline", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f))
                            Text("$estimatedWeeks wks", style = MaterialTheme.typography.titleSmall, color = Color.White)
                        }
                        Column {
                            Text("ARV Uplift", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f))
                            Text(FinancialCalculator.formatCurrency(estimatedArvUplift), style = MaterialTheme.typography.titleSmall, color = Color(0xFF5CD6A3))
                        }
                    }
                }
            }
        }

        // 2. Project Basics, Location Index & Photo Vision Card
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Basics, Location & Photo Inspection", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${activeProject.sectorEnum().label} • ${activeProject.scaleEnum().label} • $resolvedRegionLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = locationInput,
                            onValueChange = { locationInput = it },
                            label = { Text("City / State or ZIP") },
                            singleLine = true,
                            modifier = Modifier.weight(1.5f)
                        )
                        OutlinedTextField(
                            value = sqftInput,
                            onValueChange = { sqftInput = it },
                            label = { Text("Sq Ft") },
                            singleLine = true,
                            modifier = Modifier.weight(0.75f)
                        )
                    }

                    Text("Scope & Condition Level", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ConditionTier.entries.forEach { tier ->
                            FilterChip(
                                selected = selectedCondition == tier,
                                onClick = { selectedCondition = tier },
                                label = { Text(tier.label) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Optional Photo for AI Inspection", style = MaterialTheme.typography.labelLarge)
                        OutlinedButton(
                            onClick = {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.testTag("estimator_pick_photo_button")
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (selectedBitmap == null) "Attach Photo" else "Change Photo")
                        }
                    }

                    if (projectPhotos.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(projectPhotos, key = { it.id }) { p ->
                                val bmp = remember(p.imageBase64) { FloorPlanProcessor.decodeBase64Bitmap(p.imageBase64) }
                                if (bmp != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .border(
                                                width = if (selectedBitmap === bmp) 3.dp else 1.dp,
                                                color = if (selectedBitmap === bmp) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                            .clickable { selectedBitmap = bmp }
                                    ) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = p.caption.ifBlank { "Site photo" },
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        }
                    }

                    selectedBitmap?.let { bmp ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Selected inspection photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(72.dp).clip(RoundedCornerShape(10.dp))
                            )
                            Text(
                                "Photo attached — Gemini AI will inspect visible condition, surfaces, and trade scope for $locationInput.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { selectedBitmap = null }) { Text("Clear") }
                        }
                    }

                    OutlinedTextField(
                        value = notesInput,
                        onValueChange = { notesInput = it },
                        label = { Text("Special notes (e.g. open wall, quartz island, roof age)") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val sqft = (sqftInput.toLongOrNull() ?: 1600L).coerceIn(120L, 500_000L)
                                val baseline = ProjectEstimatorEngine.buildBaselineEstimate(
                                    locationQuery = locationInput,
                                    sector = activeProject.sectorEnum(),
                                    scale = activeProject.scaleEnum(),
                                    sqftInput = sqft,
                                    condition = selectedCondition,
                                    unitCount = activeProject.unitCount
                                )
                                draftTitle = "${activeProject.title} • ${baseline.title}"
                                observedSummary = baseline.summaryNote
                                activeRegionMult = baseline.regionMultiplier
                                estimatedWeeks = baseline.estimatedWeeks
                                estimatedArvUplift = baseline.estimatedArvUplift
                                draftItems.clear()
                                draftItems.addAll(baseline.items)
                            },
                            modifier = Modifier.weight(1f).testTag("estimator_baseline_button")
                        ) {
                            Icon(Icons.Default.Calculate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Regional Calc", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        Button(
                            enabled = aiState !is AiEstimateState.Loading,
                            onClick = {
                                val sqft = (sqftInput.toLongOrNull() ?: 1600L).coerceIn(120L, 500_000L)
                                viewModel.generateAiProjectEstimate(
                                    photoBitmap = selectedBitmap,
                                    locationQuery = locationInput,
                                    sqft = sqft,
                                    condition = selectedCondition,
                                    extraNotes = notesInput
                                )
                            },
                            modifier = Modifier.weight(1.25f).testTag("estimator_ai_photo_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (selectedBitmap != null) "AI Photo Estimate" else "AI Scope Estimate",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (aiState is AiEstimateState.Loading) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Analyzing ${if (selectedBitmap != null) "photo & " else ""}regional labor/materials for $locationInput...", style = MaterialTheme.typography.bodySmall)
                        }
                    } else if (aiState is AiEstimateState.Error) {
                        ErrorBanner((aiState as AiEstimateState.Error).message)
                    }

                    if (observedSummary.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = observedSummary,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }

        // 3. Trade-by-Trade DIY vs. Pro Labor Breakdown
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Materials, Labor & DIY Breakdown (${draftItems.size})", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Toggle any trade between DIY (material cost only) and Pro Crew.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { showAddLineDialog = true }) {
                            Icon(Icons.Default.Add, contentDescription = "Add custom estimate item")
                        }
                    }

                    draftItems.forEachIndexed { index, item ->
                        EstimateLineCard(
                            item = item,
                            onToggleDiy = { isDiy ->
                                draftItems[index] = item.copy(useDiy = isDiy)
                            },
                            onRemove = if (draftItems.size > 1) {
                                { draftItems.removeAt(index) }
                            } else null
                        )
                    }

                    HorizontalDivider()

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = draftItems.isNotEmpty(),
                            onClick = {
                                val sqft = (sqftInput.toLongOrNull() ?: 1600L).coerceIn(10L, 1_000_000L)
                                viewModel.saveProjectEstimate(
                                    title = draftTitle,
                                    locationQuery = locationInput,
                                    regionMultiplier = activeRegionMult,
                                    sqft = sqft,
                                    conditionTier = selectedCondition,
                                    aiObservedSummary = observedSummary,
                                    sourcePhotoBitmap = selectedBitmap,
                                    items = draftItems.toList(),
                                    estimatedWeeks = estimatedWeeks,
                                    estimatedArvUplift = estimatedArvUplift
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("save_estimate_button")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save Estimate")
                        }

                        OutlinedButton(
                            onClick = { viewModel.applyEstimateToProjectBudget(selectedTotal, estimatedArvUplift) },
                            modifier = Modifier.weight(1f).testTag("apply_estimate_budget_button")
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Set Rehab Budget", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    OutlinedButton(
                        onClick = { viewModel.pushEstimateItemsToMaterials(draftItems.toList()) },
                        modifier = Modifier.fillMaxWidth().testTag("push_estimate_materials_button")
                    ) {
                        Icon(Icons.Default.ShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Send Material Lines to Retailer Price Tracker")
                    }
                }
            }
        }

        // 4. Saved Estimates Synced to This Project Area
        if (savedEstimates.isNotEmpty()) {
            item {
                Text("Saved Project Estimates (${savedEstimates.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(savedEstimates, key = { it.id }) { est ->
                SavedEstimateCard(
                    estimate = est,
                    onToggleDiy = { itemId, isDiy -> viewModel.toggleEstimateItemDiy(est, itemId, isDiy) },
                    onApplyBudget = { viewModel.applyEstimateToProjectBudget(est.totalSelectedCost, est.estimatedArvUplift) },
                    onDelete = { viewModel.deleteEstimate(est.id) }
                )
            }
        }
    }

    if (showAddLineDialog) {
        AddEstimateLineDialog(
            onDismiss = { showAddLineDialog = false },
            onAdd = { item ->
                draftItems.add(item)
                showAddLineDialog = false
            }
        )
    }
}

@Composable
private fun EstimateLineCard(
    item: EstimateLineItem,
    onToggleDiy: (Boolean) -> Unit,
    onRemove: (() -> Unit)?
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${item.category} • ${item.title}", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Material ${FinancialCalculator.formatCurrency(item.materialCost)} + Pro Labor ${FinancialCalculator.formatCurrency(item.proLaborCost)} • ${item.diyDifficulty}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (onRemove != null) {
                    IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Remove scope line", modifier = Modifier.size(16.dp))
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Active Cost: ${FinancialCalculator.formatCurrency(item.effectiveCost())} " +
                        if (item.useDiy) "(DIY — saves ${FinancialCalculator.formatCurrency(item.proLaborCost)})"
                        else "(Pro Crew)",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (item.useDiy) ProfitGreen else MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (item.useDiy) "DIY" else "Pro", style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.width(6.dp))
                    Switch(checked = item.useDiy, onCheckedChange = onToggleDiy)
                }
            }
            if (item.notes.isNotBlank()) {
                Text(item.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SavedEstimateCard(
    estimate: ProjectEstimate,
    onToggleDiy: (String, Boolean) -> Unit,
    onApplyBudget: () -> Unit,
    onDelete: () -> Unit
) {
    val parsed = remember(estimate.items) { estimate.parsedItems() }
    val allPro = estimate.totalMaterialCost + estimate.totalProLaborCost
    val savings = (allPro - estimate.totalSelectedCost).coerceAtLeast(0.0)

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(estimate.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "${estimate.locationQuery.ifBlank { "National" }} (${String.format("%.2fx", estimate.regionMultiplier)}) • ${estimate.sqft} sf • ${ConditionTier.fromRaw(estimate.conditionTier).label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete saved estimate", modifier = Modifier.size(18.dp))
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricColumn("Selected Total", FinancialCalculator.formatCurrency(estimate.totalSelectedCost))
                MetricColumn("DIY Saved", FinancialCalculator.formatCurrency(savings))
                MetricColumn("Timeline", "${estimate.estimatedWeeks} wks")
            }

            parsed.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${item.title} (${FinancialCalculator.formatCurrency(item.effectiveCost())})",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (item.useDiy) "DIY" else "Pro", style = MaterialTheme.typography.labelSmall)
                        Spacer(Modifier.width(4.dp))
                        Switch(checked = item.useDiy, onCheckedChange = { onToggleDiy(item.id, it) })
                    }
                }
            }

            OutlinedButton(onClick = onApplyBudget, modifier = Modifier.fillMaxWidth()) {
                Text("Use ${FinancialCalculator.formatCurrency(estimate.totalSelectedCost)} as Project Rehab Budget")
            }
        }
    }
}

@Composable
private fun AddEstimateLineDialog(
    onDismiss: () -> Unit,
    onAdd: (EstimateLineItem) -> Unit
) {
    var category by remember { mutableStateOf("Custom Trade") }
    var title by remember { mutableStateOf("") }
    var materialCost by remember { mutableStateOf("1200") }
    var proLaborCost by remember { mutableStateOf("1500") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom Scope Line") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Trade Category") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Item Description *") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = materialCost, onValueChange = { materialCost = it }, label = { Text("Materials $") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = proLaborCost, onValueChange = { proLaborCost = it }, label = { Text("Pro Labor $") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = {
                    onAdd(
                        EstimateLineItem(
                            id = "custom_${System.currentTimeMillis() % 100_000}",
                            category = category.trim().ifBlank { "Custom" },
                            title = title.trim(),
                            materialCost = (materialCost.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                            proLaborCost = (proLaborCost.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                            diyDifficulty = "Optional DIY",
                            useDiy = false,
                            notes = notes.trim()
                        )
                    )
                }
            ) { Text("Add Line") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
