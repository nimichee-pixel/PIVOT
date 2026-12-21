package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AiDesignResult
import com.example.data.model.AiDesignType
import com.example.data.model.FlipProject
import com.example.data.model.FloorPlanScan
import com.example.data.model.ProjectPhoto
import com.example.data.model.PropertySector
import com.example.data.repository.AiImageState
import com.example.data.repository.AiListingState
import com.example.domain.FloorPlanProcessor
import com.example.ui.FlipViewModel
import com.example.ui.UiState
import kotlinx.coroutines.launch

enum class AiStudioSubTab(val label: String) {
    LISTING("Listing AI"),
    RENO_PREVIEW("Before -> After"),
    VIRTUAL_STAGE("Virtual Stage"),
    FLOOR_SCANNER("Floor Scanner"),
    VISUAL_MEASURE("Visual Measure")
}

@Composable
fun AiStudioScreen(
    activeProject: FlipProject?,
    photosState: UiState<List<ProjectPhoto>>,
    floorPlansState: UiState<List<FloorPlanScan>>,
    aiDesignsState: UiState<List<AiDesignResult>>,
    viewModel: FlipViewModel,
    initialSubTab: AiStudioSubTab = AiStudioSubTab.LISTING
) {
    var subTab by remember(initialSubTab) { mutableStateOf(initialSubTab) }

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = subTab.ordinal,
            edgePadding = 12.dp,
            containerColor = MaterialTheme.colorScheme.background
        ) {
            AiStudioSubTab.entries.forEach { tab ->
                Tab(
                    selected = subTab == tab,
                    onClick = { subTab = tab },
                    text = { Text(tab.label, maxLines = 1) },
                    modifier = Modifier.testTag("ai_subtab_${tab.name.lowercase()}")
                )
            }
        }

        when (subTab) {
            AiStudioSubTab.LISTING -> ListingAssistantView(
                activeProject = activeProject,
                photosState = photosState,
                aiDesignsState = aiDesignsState,
                viewModel = viewModel
            )

            AiStudioSubTab.RENO_PREVIEW -> AiImageStudioView(
                mode = AiImageStudioMode.RENOVATION,
                activeProject = activeProject,
                photosState = photosState,
                floorPlansState = floorPlansState,
                aiDesignsState = aiDesignsState,
                viewModel = viewModel
            )

            AiStudioSubTab.VIRTUAL_STAGE -> AiImageStudioView(
                mode = AiImageStudioMode.STAGING,
                activeProject = activeProject,
                photosState = photosState,
                floorPlansState = floorPlansState,
                aiDesignsState = aiDesignsState,
                viewModel = viewModel
            )

            AiStudioSubTab.FLOOR_SCANNER -> FloorPlanScannerScreen(
                activeProject = activeProject,
                floorPlansState = floorPlansState,
                viewModel = viewModel,
                initialVisualMeasureMode = false
            )

            AiStudioSubTab.VISUAL_MEASURE -> FloorPlanScannerScreen(
                activeProject = activeProject,
                floorPlansState = floorPlansState,
                viewModel = viewModel,
                initialVisualMeasureMode = true
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ListingAssistantView(
    activeProject: FlipProject?,
    photosState: UiState<List<ProjectPhoto>>,
    aiDesignsState: UiState<List<AiDesignResult>>,
    viewModel: FlipViewModel
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val listingState by viewModel.aiListingState.collectAsStateWithLifecycle()

    if (activeProject == null) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("Create or select a flip project to generate an AI listing write-up.")
        }
        return
    }

    val projectPhotos = (photosState as? UiState.Success)?.data.orEmpty()
    val selectedPhotoIds = remember(activeProject.id) { mutableStateListOf<String>() }
    val pickedExtraBitmaps = remember(activeProject.id) { mutableStateListOf<Bitmap>() }
    var audienceTone by remember { mutableStateOf("MLS Turnkey Flip Listing") }
    var extraNotes by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                FloorPlanProcessor.decodeUriBitmap(context, uri, maxDimensionPx = 960)
                    .onSuccess { bmp -> if (pickedExtraBitmaps.size < 4) pickedExtraBitmaps.add(bmp) }
            }
        }
    }

    val savedListings = (aiDesignsState as? UiState.Success)?.data.orEmpty()
        .filter { it.typeEnum() == AiDesignType.LISTING_COPY }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("AI Listing Write-Up Assistant", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Generates MLS copy directly from your property photos, completed tasks, updates & saved finishes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text("Listing Audience & Style", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "MLS Turnkey Flip Listing",
                            "Luxury Modern Showcase",
                            "Move-In Ready Rental",
                            "Investor Exit Summary"
                        ).forEach { tone ->
                            FilterChip(
                                selected = audienceTone == tone,
                                onClick = { audienceTone = tone },
                                label = { Text(tone) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Attach Photos (${selectedPhotoIds.size + pickedExtraBitmaps.size}/4)",
                            style = MaterialTheme.typography.labelLarge
                        )
                        OutlinedButton(
                            onClick = {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pick Photo")
                        }
                    }

                    if (projectPhotos.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(projectPhotos, key = { it.id }) { photo ->
                                val bmp = remember(photo.imageBase64) { FloorPlanProcessor.decodeBase64Bitmap(photo.imageBase64) }
                                val isSel = photo.id in selectedPhotoIds
                                if (bmp != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(76.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .border(
                                                width = if (isSel) 3.dp else 1.dp,
                                                color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .clickable {
                                                if (isSel) selectedPhotoIds.remove(photo.id)
                                                else if (selectedPhotoIds.size + pickedExtraBitmaps.size < 4) selectedPhotoIds.add(photo.id)
                                            }
                                    ) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = photo.caption.ifBlank { "Project photo" },
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = extraNotes,
                        onValueChange = { extraNotes = it },
                        label = { Text("Extra Highlights (e.g. new HVAC, walkable to park)") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        enabled = listingState !is AiListingState.Loading,
                        onClick = {
                            val projectBitmaps = projectPhotos
                                .filter { it.id in selectedPhotoIds }
                                .mapNotNull { FloorPlanProcessor.decodeBase64Bitmap(it.imageBase64) }
                            val allBitmaps = (projectBitmaps + pickedExtraBitmaps).take(4)
                            viewModel.generateListingWriteUp(allBitmaps, audienceTone, extraNotes)
                        },
                        modifier = Modifier.fillMaxWidth().testTag("generate_listing_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Generate Listing Write-Up")
                    }
                }
            }
        }

        // Streaming / Output Card
        item {
            when (val state = listingState) {
                is AiListingState.Idle -> Unit
                is AiListingState.Loading -> {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text("Analyzing photos & completed scope of work...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                is AiListingState.Error -> ErrorBanner(state.message)
                is AiListingState.Streaming, is AiListingState.Success -> {
                    val output = if (state is AiListingState.Streaming) state.text else (state as AiListingState.Success).text
                    val isDone = state is AiListingState.Success
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (isDone) "Generated Listing Write-Up" else "Writing...",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                if (!isDone) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            }
                            Text(output, style = MaterialTheme.typography.bodyMedium)
                            if (isDone) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { viewModel.saveListingWriteUpToProject("${activeProject.title} Listing", output) },
                                        modifier = Modifier.weight(1f).testTag("save_listing_button")
                                    ) {
                                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Save")
                                    }
                                    OutlinedButton(
                                        onClick = { clipboard.setText(AnnotatedString(output)) }
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(16.dp))
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val share = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, "${activeProject.title} Property Listing")
                                                putExtra(Intent.EXTRA_TEXT, output)
                                            }
                                            context.startActivity(Intent.createChooser(share, "Share Listing"))
                                        }
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = "Share", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (savedListings.isNotEmpty()) {
            item { Text("Saved Listing Drafts (${savedListings.size})", style = MaterialTheme.typography.titleSmall) }
            items(savedListings, key = { it.id }) { draft ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(draft.title, style = MaterialTheme.typography.titleSmall)
                        Text(draft.generatedText, style = MaterialTheme.typography.bodySmall, maxLines = 6, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

private enum class AiImageStudioMode { RENOVATION, STAGING }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiImageStudioView(
    mode: AiImageStudioMode,
    activeProject: FlipProject?,
    photosState: UiState<List<ProjectPhoto>>,
    floorPlansState: UiState<List<FloorPlanScan>>,
    aiDesignsState: UiState<List<AiDesignResult>>,
    viewModel: FlipViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val imageState by viewModel.aiImageState.collectAsStateWithLifecycle()

    if (activeProject == null) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("Create or select a flip project first.")
        }
        return
    }

    var selectedType by remember(mode) {
        mutableStateOf(
            if (mode == AiImageStudioMode.RENOVATION) AiDesignType.RENO_EXTERIOR else AiDesignType.VIRTUAL_STAGE_ROOM
        )
    }
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var instruction by remember(mode) {
        mutableStateOf(
            if (mode == AiImageStudioMode.RENOVATION) {
                "White board-and-batten siding, matte black window frames, warm cedar porch columns, architectural charcoal shingles"
            } else {
                "Modern warm minimalist staging with cream linen sofa, oak coffee table, textured area rug, framed artwork, indoor olive tree"
            }
        )
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                FloorPlanProcessor.decodeUriBitmap(context, uri, maxDimensionPx = 1024)
                    .onSuccess { bmp -> selectedBitmap = bmp }
            }
        }
    }

    val photos = (photosState as? UiState.Success)?.data.orEmpty()
    val floorPlans = (floorPlansState as? UiState.Success)?.data.orEmpty()
    val savedImages = (aiDesignsState as? UiState.Success)?.data.orEmpty().filter {
        if (mode == AiImageStudioMode.RENOVATION) {
            it.typeEnum() == AiDesignType.RENO_EXTERIOR || it.typeEnum() == AiDesignType.RENO_INTERIOR
        } else {
            it.typeEnum() == AiDesignType.VIRTUAL_STAGE_ROOM || it.typeEnum() == AiDesignType.VIRTUAL_STAGE_FLOORPLAN
        }
    }

    val typeOptions = if (mode == AiImageStudioMode.RENOVATION) {
        listOf(AiDesignType.RENO_EXTERIOR, AiDesignType.RENO_INTERIOR)
    } else {
        listOf(AiDesignType.VIRTUAL_STAGE_ROOM, AiDesignType.VIRTUAL_STAGE_FLOORPLAN)
    }

    val isCommercial = activeProject.sectorEnum() == PropertySector.COMMERCIAL
    val presets = if (mode == AiImageStudioMode.RENOVATION) {
        if (isCommercial) {
            listOf(
                "Boutique Hotel Lobby" to "Warm stone reception desk, sculptural brass chandeliers, walnut wall paneling, terrazzo floor, lounge seating",
                "Commercial Hotel Suite" to "Upscale hospitality king guest room, upholstered headboard wall, crisp white bedding, task desk, warm oak flooring",
                "Modern Commercial Facade" to "Architectural cedar and dark metal cladding, large storefront glazing, clean exterior sconces, landscaped entry"
            )
        } else {
            listOf(
                "Modern Craftsman Exterior" to "White board-and-batten siding, matte black window trim, cedar beams, dark architectural roof, clean landscaping",
                "Chef's Quartz Kitchen" to "White shaker cabinets, white quartz waterfall island, brass pendant lights, white oak LVP floors, stainless range",
                "Spa Primary Bath" to "Frameless walk-in glass shower, fluted white oak double vanity, matte black faucets, warm limestone tile"
            )
        }
    } else {
        if (isCommercial) {
            listOf(
                "Hotel Guest Suite Stage" to "Hospitality boutique hotel king room staging with crisp white linens, bench, reading sconces, armchair, artwork",
                "Commercial Lounge / Lobby" to "Modern hotel lobby & co-working lounge staging with curved sofas, marble coffee tables, accent greenery",
                "3D Furnished Floor Plan" to "Furnished top-down architectural 3D floor plan for multi-room layout or hotel suite with bed, bath, desk & seating"
            )
        } else {
            listOf(
                "Warm Minimalist Room" to "Warm minimalist staging with linen sectional, white oak coffee table, woven rug, soft brass floor lamp, neutral art",
                "Modern Farmhouse Room" to "Modern farmhouse living staging with tufted sofa, reclaimed wood table, black iron accents, olive tree",
                "3D Furnished Floor Plan" to "Furnished top-down architectural 3D floor plan with bedrooms, living seating, dining set, kitchen island, oak floors"
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (mode == AiImageStudioMode.RENOVATION) "Before -> After Renovation Visualizer"
                        else "Virtual Room & Floor Plan Staging",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        if (mode == AiImageStudioMode.RENOVATION) {
                            "Pick a before photo and preview exterior or interior updates powered by Gemini Nano Banana 2.1."
                        } else {
                            "Virtually stage an empty room photo or furnish a 2D floor plan photo in seconds."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        typeOptions.forEach { t ->
                            FilterChip(
                                selected = selectedType == t,
                                onClick = { selectedType = t },
                                label = { Text(t.label) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("1. Choose Source Photo / Plan", style = MaterialTheme.typography.labelLarge)
                        Button(
                            onClick = {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.testTag("pick_ai_source_photo_button")
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pick Photo")
                        }
                    }

                    // Existing project photos + saved floor plan scans
                    if (photos.isNotEmpty() || floorPlans.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(photos, key = { "p_${it.id}" }) { photo ->
                                val bmp = remember(photo.imageBase64) { FloorPlanProcessor.decodeBase64Bitmap(photo.imageBase64) }
                                if (bmp != null) {
                                    SourceThumb(
                                        bitmap = bmp,
                                        label = photo.tag,
                                        selected = selectedBitmap === bmp,
                                        onClick = { selectedBitmap = bmp }
                                    )
                                }
                            }
                            items(floorPlans.filter { it.blueprintBase64.isNotBlank() }, key = { "fp_${it.id}" }) { fp ->
                                val bmp = remember(fp.blueprintBase64) { FloorPlanProcessor.decodeBase64Bitmap(fp.blueprintBase64) }
                                if (bmp != null) {
                                    SourceThumb(
                                        bitmap = bmp,
                                        label = fp.name,
                                        selected = selectedBitmap === bmp,
                                        onClick = {
                                            selectedBitmap = bmp
                                            if (mode == AiImageStudioMode.STAGING) {
                                                selectedType = AiDesignType.VIRTUAL_STAGE_FLOORPLAN
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    selectedBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Selected before image",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(MaterialTheme.shapes.medium)
                        )
                    }

                    Text("2. Style Presets & Custom Instructions", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        presets.forEach { (label, prompt) ->
                            FilterChip(
                                selected = instruction == prompt,
                                onClick = { instruction = prompt },
                                label = { Text(label) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = instruction,
                        onValueChange = { instruction = it },
                        label = { Text("Describe updates or staging style") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        enabled = selectedBitmap != null && imageState !is AiImageState.Loading,
                        onClick = {
                            val bmp = selectedBitmap ?: return@Button
                            viewModel.generateAiRenovationOrStaging(bmp, selectedType, instruction)
                        },
                        modifier = Modifier.fillMaxWidth().testTag("generate_ai_image_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (mode == AiImageStudioMode.RENOVATION) "Generate After Preview"
                            else "Virtually Stage Image"
                        )
                    }
                }
            }
        }

        // Loading / Success / Error Output
        item {
            when (val state = imageState) {
                is AiImageState.Idle -> Unit
                is AiImageState.Loading -> {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                "Generating architectural preview (typically 30–60s)...",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                is AiImageState.Error -> ErrorBanner(state.message)
                is AiImageState.Success -> {
                    var showBefore by remember(state) { mutableIntStateOf(1) }
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(state.designType.label, style = MaterialTheme.typography.titleMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(selected = showBefore == 0, onClick = { showBefore = 0 }, label = { Text("Before") })
                                    FilterChip(selected = showBefore == 1, onClick = { showBefore = 1 }, label = { Text("After AI") })
                                }
                            }
                            Image(
                                bitmap = (if (showBefore == 0) state.inputBitmap else state.outputBitmap).asImageBitmap(),
                                contentDescription = if (showBefore == 0) "Before photo" else "AI generated preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(230.dp)
                                    .clip(MaterialTheme.shapes.medium)
                            )
                            Button(
                                onClick = {
                                    viewModel.saveAiImageDesign(
                                        designType = state.designType,
                                        title = "${activeProject.title} • ${state.designType.label}",
                                        promptUsed = state.promptUsed,
                                        inputBitmap = state.inputBitmap,
                                        outputBitmap = state.outputBitmap,
                                        alsoAddToGallery = true
                                    )
                                },
                                modifier = Modifier.fillMaxWidth().testTag("save_ai_image_button")
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save Design & Add to Project Photos")
                            }
                        }
                    }
                }
            }
        }

        if (savedImages.isNotEmpty()) {
            item { Text("Saved Visual Previews (${savedImages.size})", style = MaterialTheme.typography.titleSmall) }
            items(savedImages, key = { it.id }) { item ->
                val outBmp = remember(item.outputImageBase64) { FloorPlanProcessor.decodeBase64Bitmap(item.outputImageBase64) }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall)
                        if (outBmp != null) {
                            Image(
                                bitmap = outBmp.asImageBitmap(),
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(175.dp)
                                    .clip(MaterialTheme.shapes.medium)
                            )
                        }
                        Text(item.promptUsed, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceThumb(
    bitmap: Bitmap,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(82.dp).clickable(onClick = onClick)
    ) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = label,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(76.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(10.dp)
                )
        )
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
