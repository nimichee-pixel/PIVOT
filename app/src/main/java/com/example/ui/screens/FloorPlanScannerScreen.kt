package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.model.FlipProject
import com.example.data.model.FloorPlanRoom
import com.example.data.model.FloorPlanScan
import com.example.domain.FloorPlanProcessor
import com.example.ui.FlipViewModel
import com.example.ui.UiState
import com.example.ui.theme.BlueprintNavy
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.TerracottaPrimary
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

private enum class VisualMeasureMode(val label: String) {
    CALIBRATE("1. Calibrate Scale"),
    LINE_LENGTH("2. Measure Line (ft)"),
    AREA_ZONE("3. Measure Area (sq ft)")
}

private data class MeasuredOverlay(
    val id: String,
    val label: String,
    val isArea: Boolean,
    val startNorm: Offset,
    val endNorm: Offset,
    val widthFt: Double,
    val heightFt: Double,
    val lengthOrAreaValue: Double
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FloorPlanScannerScreen(
    activeProject: FlipProject?,
    floorPlansState: UiState<List<FloorPlanScan>>,
    viewModel: FlipViewModel,
    initialVisualMeasureMode: Boolean = false
) {
    if (activeProject == null) {
        BoxEmptyHint("Create or join a flip project in Overview to scan floor plans, measure rooms visually, and generate material takeoffs.")
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var toolTab by remember(initialVisualMeasureMode) {
        mutableIntStateOf(if (initialVisualMeasureMode) 1 else 0)
    }

    var levelName by remember { mutableStateOf("Main Level") }
    var ceilingHeightText by remember { mutableStateOf("9") }
    var scannedBlueprintBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var scannedBlueprintBase64 by remember { mutableStateOf<String?>(null) }
    var cameraNotice by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var showAddRoomDialog by remember { mutableStateOf(false) }

    val draftRooms = remember {
        mutableStateListOf(
            FloorPlanRoom("Living Room", "Living", 18.0, 14.0, 252.0),
            FloorPlanRoom("Kitchen", "Kitchen", 14.0, 12.0, 168.0)
        )
    }

    fun processScanUri(uri: Uri) {
        scope.launch {
            FloorPlanProcessor.createBlueprintEdgeScanBase64(context, uri)
                .onSuccess { (b64, bmp) ->
                    scannedBlueprintBase64 = b64
                    scannedBlueprintBitmap = bmp
                    cameraNotice = null
                }
                .onFailure {
                    cameraNotice = it.localizedMessage ?: "Unable to process scan image."
                }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            processScanUri(uri)
        }
    }

    fun launchCameraScan() {
        val dir = File(context.cacheDir, "scans").apply { mkdirs() }
        val file = File(dir, "scan_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraScan()
        } else {
            cameraNotice = "Camera permission declined — you can still import a sketch/photo or measure rooms directly below."
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) processScanUri(uri)
    }

    val ceilingFt = (ceilingHeightText.toDoubleOrNull() ?: 9.0).coerceIn(6.0, 30.0)
    val totalSqft = draftRooms.sumOf { it.sqft }
    val perimeterFt = draftRooms.sumOf { 2.0 * (it.lengthFt + it.widthFt) }
    val wallSqft = perimeterFt * ceilingFt
    val savedPlans = (floorPlansState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Mode Switcher: 2D Floor Plan Scanner vs Visual Measurement Tool
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = toolTab == 0,
                    onClick = { toolTab = 0 },
                    label = { Text("2D Floor Plan Scanner") },
                    modifier = Modifier.testTag("scanner_mode_2d")
                )
                FilterChip(
                    selected = toolTab == 1,
                    onClick = { toolTab = 1 },
                    label = { Text("Visual Measure Tool") },
                    leadingIcon = { Icon(Icons.Default.Straighten, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("scanner_mode_measure")
                )
            }
        }

        if (toolTab == 1) {
            item {
                VisualMeasurementToolCard(
                    activeProject = activeProject,
                    onSendMeasuredRoom = { room ->
                        draftRooms.add(room)
                        toolTab = 0
                    },
                    onSyncProjectSqft = { sqftTotal ->
                        viewModel.updateActiveProject(
                            mapOf("sqft" to sqftTotal.toLong().coerceAtLeast(1L)),
                            "Updated ${activeProject.title} measured area to ${sqftTotal.toInt()} sq ft"
                        )
                    }
                )
            }
        } else {
            // Scanner Header & Camera / Import Blueprint Edge Converter
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Free Floor Plan Scanner", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Snap a room or paper floor plan to convert it into a high-contrast blueprint scan on-device, measure rooms in 2D, and auto-calculate flooring, paint, trim & drywall.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) launchCameraScan()
                                    else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("scan_camera_button")
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Scan Camera")
                            }
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("import_blueprint_button")
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Import Sketch")
                            }
                        }

                        if (cameraNotice != null) {
                            Text(
                                text = cameraNotice.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        if (scannedBlueprintBitmap != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("On-Device Blueprint Edge Scan", style = MaterialTheme.typography.labelLarge)
                                Image(
                                    bitmap = scannedBlueprintBitmap!!.asImageBitmap(),
                                    contentDescription = "Processed blueprint edge scan",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                        .clip(MaterialTheme.shapes.medium)
                                )
                            }
                        }
                    }
                }
            }

            // Interactive 2D Floor Plan Canvas + Room Measurements
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = levelName,
                                onValueChange = { levelName = it },
                                label = { Text("Level Name") },
                                modifier = Modifier.weight(1.6f)
                            )
                            OutlinedTextField(
                                value = ceilingHeightText,
                                onValueChange = { ceilingHeightText = it },
                                label = { Text("Ceiling (ft)") },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        FloorPlanBlueprintCanvas(
                            rooms = draftRooms,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .clip(MaterialTheme.shapes.medium)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MetricColumn("Floor Area", "${totalSqft.toInt()} sq ft")
                            MetricColumn("Perimeter", "${perimeterFt.toInt()} ln ft")
                            MetricColumn("Wall Area", "${wallSqft.toInt()} sq ft")
                        }

                        draftRooms.forEachIndexed { idx, room ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${room.name} (${room.roomType})", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${room.lengthFt} ft × ${room.widthFt} ft = ${room.sqft.toInt()} sq ft",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { draftRooms.removeAt(idx) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove room", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showAddRoomDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("add_room_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Room")
                            }
                            Button(
                                enabled = draftRooms.isNotEmpty() && levelName.isNotBlank(),
                                onClick = {
                                    viewModel.saveFloorPlanScan(
                                        levelName = levelName,
                                        ceilingHeightFt = ceilingFt,
                                        rooms = draftRooms.toList(),
                                        blueprintBase64 = scannedBlueprintBase64
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("save_floor_plan_button")
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save Plan")
                            }
                        }
                    }
                }
            }

            if (savedPlans.isNotEmpty()) {
                item {
                    Text("Saved Property Floor Plans", style = MaterialTheme.typography.titleMedium)
                }
                items(savedPlans, key = { it.id }) { plan ->
                    SavedFloorPlanCard(
                        plan = plan,
                        onGenerateTakeoff = { viewModel.generateTakeoffMaterials(plan) }
                    )
                }
            }
        }
    }

    if (showAddRoomDialog) {
        AddRoomDialog(
            onDismiss = { showAddRoomDialog = false },
            onAdd = { room ->
                draftRooms.add(room)
                showAddRoomDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VisualMeasurementToolCard(
    activeProject: FlipProject,
    onSendMeasuredRoom: (FloorPlanRoom) -> Unit,
    onSyncProjectSqft: (Double) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var mode by remember { mutableStateOf(VisualMeasureMode.CALIBRATE) }
    var knownReferenceFtText by remember { mutableStateOf("3.0") } // Standard door width = 3 ft
    var zoneNameInput by remember { mutableStateOf("Measured Room") }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }

    // Normalized [0..1] calibration endpoints
    var calStartNorm by remember { mutableStateOf(Offset(0.25f, 0.50f)) }
    var calEndNorm by remember { mutableStateOf(Offset(0.55f, 0.50f)) }

    // Active drag drawing normalized coordinates
    var activeDragStart by remember { mutableStateOf<Offset?>(null) }
    var activeDragEnd by remember { mutableStateOf<Offset?>(null) }
    val overlays = remember { mutableStateListOf<MeasuredOverlay>() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                FloorPlanProcessor.decodeUriBitmap(context, uri, maxDimensionPx = 1024)
                    .onSuccess { sourceBitmap = it }
            }
        }
    }

    val knownFt = (knownReferenceFtText.toDoubleOrNull() ?: 3.0).coerceIn(0.25, 200.0)
    val calNormDist = hypot((calEndNorm.x - calStartNorm.x).toDouble(), (calEndNorm.y - calStartNorm.y).toDouble())
        .coerceAtLeast(0.02)
    // Express coordinates normalized to canvas width; scale factor converts normalized span -> feet
    val aspect = if (canvasSize.width > 0) canvasSize.height.toDouble() / canvasSize.width.toDouble() else 0.75
    val calSpanWidthUnits = hypot(
        (calEndNorm.x - calStartNorm.x).toDouble(),
        ((calEndNorm.y - calStartNorm.y) * aspect)
    ).coerceAtLeast(0.02)
    val feetPerNormWidthUnit = knownFt / calSpanWidthUnits

    fun normToFt(dx: Float, dy: Float): Double {
        return hypot(dx.toDouble(), dy.toDouble() * aspect) * feetPerNormWidthUnit
    }

    val totalMeasuredArea = overlays.filter { it.isArea }.sumOf { it.lengthOrAreaValue }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Visual Measurement Tool", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "Calibrate against a known door (3 ft), ceiling (8–9 ft), or tile, then drag to measure walls & room sq ft directly on a photo or blueprint grid.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f).testTag("visual_measure_pick_photo")
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (sourceBitmap == null) "Pick Photo / Plan" else "Swap Photo")
                }
                if (sourceBitmap != null) {
                    OutlinedButton(onClick = { sourceBitmap = null }) { Text("Blueprint Grid") }
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VisualMeasureMode.entries.forEach { m ->
                    FilterChip(
                        selected = mode == m,
                        onClick = { mode = m },
                        label = { Text(m.label) },
                        modifier = Modifier.testTag("measure_mode_${m.name.lowercase()}")
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = knownReferenceFtText,
                    onValueChange = { knownReferenceFtText = it },
                    label = { Text("Reference Bar (ft)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = zoneNameInput,
                    onValueChange = { zoneNameInput = it },
                    label = { Text("Label (e.g. Wall / Suite)") },
                    singleLine = true,
                    modifier = Modifier.weight(1.3f)
                )
            }

            // Interactive Photo + Canvas Overlay
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(270.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(BlueprintNavy)
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(mode, knownFt, calStartNorm, calEndNorm) {
                        var draggingCalPoint: Int? = null
                        detectDragGestures(
                            onDragStart = { pos ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val norm = Offset((pos.x / w).coerceIn(0f, 1f), (pos.y / h).coerceIn(0f, 1f))
                                if (mode == VisualMeasureMode.CALIBRATE) {
                                    val dStart = hypot(norm.x - calStartNorm.x, norm.y - calStartNorm.y)
                                    val dEnd = hypot(norm.x - calEndNorm.x, norm.y - calEndNorm.y)
                                    if (dStart < 0.09f) {
                                        draggingCalPoint = 0
                                    } else if (dEnd < 0.09f) {
                                        draggingCalPoint = 1
                                    } else {
                                        draggingCalPoint = 2
                                        calStartNorm = norm
                                        calEndNorm = norm
                                    }
                                } else {
                                    activeDragStart = norm
                                    activeDragEnd = norm
                                }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val norm = Offset((change.position.x / w).coerceIn(0f, 1f), (change.position.y / h).coerceIn(0f, 1f))
                                if (mode == VisualMeasureMode.CALIBRATE) {
                                    when (draggingCalPoint) {
                                        0 -> calStartNorm = norm
                                        1, 2 -> calEndNorm = norm
                                    }
                                } else {
                                    activeDragEnd = norm
                                }
                            },
                            onDragEnd = {
                                val st = activeDragStart
                                val en = activeDragEnd
                                if (mode != VisualMeasureMode.CALIBRATE && st != null && en != null) {
                                    val wFt = abs(en.x - st.x).toDouble() * feetPerNormWidthUnit
                                    val hFt = abs(en.y - st.y).toDouble() * aspect * feetPerNormWidthUnit
                                    val isArea = mode == VisualMeasureMode.AREA_ZONE
                                    val value = if (isArea) wFt * hFt else normToFt(en.x - st.x, en.y - st.y)
                                    if (value > 0.15) {
                                        overlays.add(
                                            MeasuredOverlay(
                                                id = "m_${System.currentTimeMillis()}",
                                                label = zoneNameInput.ifBlank { if (isArea) "Measured Zone" else "Wall Span" },
                                                isArea = isArea,
                                                startNorm = st,
                                                endNorm = en,
                                                widthFt = wFt,
                                                heightFt = hFt,
                                                lengthOrAreaValue = value
                                            )
                                        )
                                    }
                                }
                                draggingCalPoint = null
                                activeDragStart = null
                                activeDragEnd = null
                            }
                        )
                    }
            ) {
                sourceBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Visual measurement photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (sourceBitmap == null) {
                        val step = 28.dp.toPx()
                        var gx = 0f
                        while (gx < size.width) {
                            drawLine(Color.White.copy(alpha = 0.08f), Offset(gx, 0f), Offset(gx, size.height), 1f)
                            gx += step
                        }
                        var gy = 0f
                        while (gy < size.height) {
                            drawLine(Color.White.copy(alpha = 0.08f), Offset(0f, gy), Offset(size.width, gy), 1f)
                            gy += step
                        }
                    }

                    fun toPx(n: Offset) = Offset(n.x * size.width, n.y * size.height)

                    // Calibration Reference Bar (Yellow)
                    val cs = toPx(calStartNorm)
                    val ce = toPx(calEndNorm)
                    drawLine(Color(0xFFFFD54F), cs, ce, 4.dp.toPx())
                    drawCircle(Color(0xFFFFD54F), radius = 9.dp.toPx(), center = cs)
                    drawCircle(Color(0xFFFFD54F), radius = 9.dp.toPx(), center = ce)

                    // Saved Overlays
                    overlays.forEach { ov ->
                        val p1 = toPx(ov.startNorm)
                        val p2 = toPx(ov.endNorm)
                        if (ov.isArea) {
                            val topLeft = Offset(min(p1.x, p2.x), min(p1.y, p2.y))
                            val sz = Size(abs(p2.x - p1.x), abs(p2.y - p1.y))
                            drawRect(TerracottaPrimary.copy(alpha = 0.28f), topLeft, sz)
                            drawRect(TerracottaPrimary, topLeft, sz, style = Stroke(2.5.dp.toPx()))
                        } else {
                            drawLine(Color(0xFF5CD6A3), p1, p2, 3.dp.toPx())
                            drawCircle(Color(0xFF5CD6A3), radius = 5.dp.toPx(), center = p1)
                            drawCircle(Color(0xFF5CD6A3), radius = 5.dp.toPx(), center = p2)
                        }
                    }

                    // Active Drag Preview
                    val ds = activeDragStart
                    val de = activeDragEnd
                    if (ds != null && de != null) {
                        val p1 = toPx(ds)
                        val p2 = toPx(de)
                        if (mode == VisualMeasureMode.AREA_ZONE) {
                            val topLeft = Offset(min(p1.x, p2.x), min(p1.y, p2.y))
                            val sz = Size(abs(p2.x - p1.x), abs(p2.y - p1.y))
                            drawRect(Color.White.copy(alpha = 0.22f), topLeft, sz)
                            drawRect(Color.White, topLeft, sz, style = Stroke(2.dp.toPx()))
                        } else {
                            drawLine(Color.White, p1, p2, 3.dp.toPx())
                        }
                    }
                }

                Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                ) {
                    Text(
                        text = if (mode == VisualMeasureMode.CALIBRATE) {
                            "Drag yellow bar to match ${String.format(Locale.US, "%.1f", knownFt)} ft reference (${String.format(Locale.US, "%.2f", calNormDist)} norm)"
                        } else {
                            "Drag across photo to measure ${if (mode == VisualMeasureMode.AREA_ZONE) "area (sq ft)" else "length (ft)"}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (overlays.isNotEmpty()) {
                Text("Recorded Measurements (${overlays.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                overlays.forEachIndexed { idx, ov ->
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ov.label, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (ov.isArea) {
                                        "${String.format(Locale.US, "%.1f", ov.widthFt)} ft × ${String.format(Locale.US, "%.1f", ov.heightFt)} ft = ${ov.lengthOrAreaValue.toInt()} sq ft"
                                    } else {
                                        "Linear Span: ${String.format(Locale.US, "%.1f", ov.lengthOrAreaValue)} ft"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ProfitGreen,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (ov.isArea) {
                                TextButton(
                                    onClick = {
                                        onSendMeasuredRoom(
                                            FloorPlanRoom(
                                                name = ov.label,
                                                roomType = "Measured",
                                                lengthFt = String.format(Locale.US, "%.1f", max(ov.widthFt, ov.heightFt)).toDouble(),
                                                widthFt = String.format(Locale.US, "%.1f", min(ov.widthFt, ov.heightFt)).toDouble(),
                                                sqft = ov.lengthOrAreaValue
                                            )
                                        )
                                    }
                                ) { Text("+2D Plan") }
                            }
                            IconButton(onClick = { overlays.removeAt(idx) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove measurement", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            if (totalMeasuredArea > 0.0) {
                Button(
                    onClick = { onSyncProjectSqft(totalMeasuredArea) },
                    modifier = Modifier.fillMaxWidth().testTag("sync_measured_sqft_button")
                ) {
                    Text("Update ${activeProject.title} Sq Ft (${totalMeasuredArea.toInt()} sq ft)")
                }
            }
        }
    }
}

@Composable
private fun FloorPlanBlueprintCanvas(
    rooms: List<FloorPlanRoom>,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.background(BlueprintNavy)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 28.dp.toPx()
            var x = 0f
            while (x < size.width) {
                drawLine(Color.White.copy(alpha = 0.08f), Offset(x, 0f), Offset(x, size.height), 1f)
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(Color.White.copy(alpha = 0.08f), Offset(0f, y), Offset(size.width, y), 1f)
                y += step
            }

            if (rooms.isEmpty()) return@Canvas

            val cols = max(1, kotlin.math.ceil(sqrt(rooms.size.toDouble())).toInt())
            val pad = 14.dp.toPx()
            val gap = 8.dp.toPx()
            val cellW = (size.width - pad * 2 - gap * (cols - 1)) / cols
            val rows = kotlin.math.ceil(rooms.size / cols.toFloat()).toInt().coerceAtLeast(1)
            val cellH = (size.height - pad * 2 - gap * (rows - 1)) / rows

            val maxDim = rooms.maxOf { max(it.lengthFt, it.widthFt) }.coerceAtLeast(1.0)

            rooms.forEachIndexed { index, room ->
                val col = index % cols
                val row = index / cols
                val originX = pad + col * (cellW + gap)
                val originY = pad + row * (cellH + gap)

                val rw = ((room.lengthFt / maxDim) * cellW).toFloat().coerceIn(cellW * 0.45f, cellW)
                val rh = ((room.widthFt / maxDim) * cellH).toFloat().coerceIn(cellH * 0.45f, cellH)
                val rx = originX + (cellW - rw) / 2f
                val ry = originY + (cellH - rh) / 2f

                drawRect(
                    color = TerracottaPrimary.copy(alpha = 0.22f),
                    topLeft = Offset(rx, ry),
                    size = Size(rw, rh)
                )
                drawRect(
                    color = Color(0xFFDCEEFF),
                    topLeft = Offset(rx, ry),
                    size = Size(rw, rh),
                    style = Stroke(width = 2.5.dp.toPx())
                )
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
        ) {
            Text(
                text = if (rooms.isEmpty()) "Add rooms to render 2D blueprint"
                else "${rooms.size} rooms scaled • ${rooms.joinToString(" · ") { "${it.name} ${it.lengthFt.toInt()}×${it.widthFt.toInt()}'" }}",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFDCEEFF)
            )
        }
    }
}

@Composable
private fun SavedFloorPlanCard(
    plan: FloorPlanScan,
    onGenerateTakeoff: () -> Unit
) {
    val bmp = remember(plan.blueprintBase64) { FloorPlanProcessor.decodeBase64Bitmap(plan.blueprintBase64) }
    val rooms = remember(plan.rooms) { plan.parsedRooms() }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(plan.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${rooms.size} rooms • ${plan.totalSqft.toInt()} sq ft • ${plan.ceilingHeightFt.toInt()} ft ceiling",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.extraSmall
                ) {
                    Text(
                        text = "${plan.wallSqft.toInt()} wall sf",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "${plan.name} blueprint scan",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .clip(MaterialTheme.shapes.small)
                )
            }

            Button(
                onClick = onGenerateTakeoff,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Auto-Fill Materials Takeoff")
            }
        }
    }
}

@Composable
private fun AddRoomDialog(
    onDismiss: () -> Unit,
    onAdd: (FloorPlanRoom) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("Bedroom") }
    var lengthText by remember { mutableStateOf("12") }
    var widthText by remember { mutableStateOf("11") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Measured Room") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Room Name * (e.g. Primary Suite)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = type, onValueChange = { type = it }, label = { Text("Room Type (Kitchen, Bath, Living)") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = lengthText, onValueChange = { lengthText = it }, label = { Text("Length (ft)") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = widthText, onValueChange = { widthText = it }, label = { Text("Width (ft)") }, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            val l = lengthText.toDoubleOrNull() ?: 0.0
            val w = widthText.toDoubleOrNull() ?: 0.0
            Button(
                enabled = name.isNotBlank() && l > 0.0 && w > 0.0,
                onClick = { onAdd(FloorPlanRoom(name.trim(), type.trim().ifBlank { "Room" }, l, w, l * w)) }
            ) { Text("Add Room") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
