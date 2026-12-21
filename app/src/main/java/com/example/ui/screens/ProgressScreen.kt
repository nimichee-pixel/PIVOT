package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DailyUpdate
import com.example.data.model.FlipPhase
import com.example.data.model.FlipProject
import com.example.data.model.FlipTask
import com.example.data.model.TaskStatus
import com.example.data.model.TeamRole
import com.example.domain.FinancialCalculator
import com.example.domain.FloorPlanProcessor
import com.example.ui.FlipViewModel
import com.example.ui.UiState
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.WarningGold
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ProgressScreen(
    activeProject: FlipProject?,
    updatesState: UiState<List<DailyUpdate>>,
    tasksState: UiState<List<FlipTask>>,
    viewModel: FlipViewModel
) {
    if (activeProject == null) {
        BoxEmptyHint("Create or join a flip project in Overview to log daily progress.")
        return
    }

    val updates = (updatesState as? UiState.Success)?.data.orEmpty()
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    var filterTab by remember { mutableStateOf("ALL") }
    var showLogUpdateDialog by remember { mutableStateOf(false) }
    var showAddTaskDialog by remember { mutableStateOf(false) }

    val todayCount = tasks.count { TaskStatus.fromRaw(it.status) == TaskStatus.TODAY } + updates.size
    val tomorrowCount = tasks.count { TaskStatus.fromRaw(it.status) == TaskStatus.TOMORROW } +
        updates.count { it.plannedTomorrow.isNotBlank() }
    val blockedCount = tasks.count { TaskStatus.fromRaw(it.status) == TaskStatus.BLOCKED } +
        updates.count { it.blocker.isNotBlank() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Today / Tomorrow Summary Strip
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Daily Crew Pulse", style = MaterialTheme.typography.titleLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MetricColumn("Done Today", "$todayCount items")
                        MetricColumn("Tomorrow", "$tomorrowCount planned")
                        MetricColumn("Blockers", "$blockedCount flagged")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { showLogUpdateDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("post_daily_update_button")
                        ) {
                            Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Today / Tomorrow")
                        }
                        OutlinedButton(
                            onClick = { showAddTaskDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("add_task_button")
                        ) {
                            Icon(Icons.Default.AddTask, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Task")
                        }
                    }
                }
            }
        }

        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL" to "All Feed", "UPDATES" to "Daily Logs", "TASKS" to "Tasks", "BLOCKED" to "Blockers")
                    .forEach { (key, label) ->
                        FilterChip(
                            selected = filterTab == key,
                            onClick = { filterTab = key },
                            label = { Text(label) }
                        )
                    }
            }
        }

        if (updatesState is UiState.Error) {
            item { ErrorBanner(updatesState.message) }
        }
        if (tasksState is UiState.Error) {
            item { ErrorBanner(tasksState.message) }
        }

        if (filterTab == "ALL" || filterTab == "UPDATES" || filterTab == "BLOCKED") {
            val filteredUpdates = if (filterTab == "BLOCKED") {
                updates.filter { it.blocker.isNotBlank() }
            } else updates

            if (filteredUpdates.isNotEmpty()) {
                item {
                    Text("Team Today & Tomorrow Logs", style = MaterialTheme.typography.titleMedium)
                }
                items(filteredUpdates, key = { "upd_${it.id}" }) { upd ->
                    DailyUpdateCard(upd)
                }
            }
        }

        if (filterTab == "ALL" || filterTab == "TASKS" || filterTab == "BLOCKED") {
            val filteredTasks = if (filterTab == "BLOCKED") {
                tasks.filter { TaskStatus.fromRaw(it.status) == TaskStatus.BLOCKED }
            } else tasks

            if (filteredTasks.isNotEmpty()) {
                item {
                    Text("Renovation Task Board", style = MaterialTheme.typography.titleMedium)
                }
                items(filteredTasks, key = { "tsk_${it.id}" }) { task ->
                    FlipTaskRow(
                        task = task,
                        onCycleStatus = { viewModel.cycleTaskStatus(task) },
                        onMarkBlocked = { viewModel.setTaskStatus(task, TaskStatus.BLOCKED) }
                    )
                }
            }
        }

        if (updates.isEmpty() && tasks.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Text(
                        text = "No updates or tasks yet. Tap 'Today / Tomorrow' so contractors, subcontractors, partners, and investors can see daily site progress.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }
    }

    if (showLogUpdateDialog) {
        LogUpdateDialog(
            onDismiss = { showLogUpdateDialog = false },
            onSubmit = { trade, doneToday, plannedTomorrow, blocker, laborCost, photoB64 ->
                viewModel.postDailyUpdate(trade, doneToday, plannedTomorrow, blocker, laborCost, photoB64)
                showLogUpdateDialog = false
            }
        )
    }

    if (showAddTaskDialog) {
        AddTaskDialog(
            defaultPhase = activeProject.phaseEnum(),
            onDismiss = { showAddTaskDialog = false },
            onSubmit = { title, phase, assignee, role, status, due, cost ->
                viewModel.addTask(title, phase, assignee, role, status, due, cost)
                showAddTaskDialog = false
            }
        )
    }
}

@Composable
private fun DailyUpdateCard(update: DailyUpdate) {
    val bmp = remember(update.photoBase64) { FloorPlanProcessor.decodeBase64Bitmap(update.photoBase64) }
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.extraSmall
                    ) {
                        Text(
                            text = TeamRole.fromRaw(update.authorRole).badge,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(update.authorName, style = MaterialTheme.typography.titleSmall)
                }
                Text(
                    text = update.tradeCategory,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("DONE TODAY", style = MaterialTheme.typography.labelMedium, color = ProfitGreen)
                    Text(update.doneToday, style = MaterialTheme.typography.bodyMedium)
                }
            }

            if (update.plannedTomorrow.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("PLANNED TOMORROW", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(update.plannedTomorrow, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            if (update.blocker.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = "Blocker",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = update.blocker,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Daily progress photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(MaterialTheme.shapes.small)
                )
            }

            if (update.laborCost > 0.0) {
                Text(
                    text = "Logged Labor Spend: ${FinancialCalculator.formatCurrency(update.laborCost)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FlipTaskRow(
    task: FlipTask,
    onCycleStatus: () -> Unit,
    onMarkBlocked: () -> Unit
) {
    val st = TaskStatus.fromRaw(task.status)
    val icon = if (st == TaskStatus.DONE) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked
    val tint = when (st) {
        TaskStatus.DONE -> ProfitGreen
        TaskStatus.BLOCKED -> MaterialTheme.colorScheme.error
        TaskStatus.TODAY -> MaterialTheme.colorScheme.primary
        TaskStatus.TOMORROW -> WarningGold
        TaskStatus.TODO -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCycleStatus)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = "Toggle task status", tint = tint, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(task.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    text = "${FlipPhase.fromRaw(task.phase).label} • ${TeamRole.fromRaw(task.assigneeRole).badge}" +
                        if (task.assigneeName.isNotBlank()) " (${task.assigneeName})" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Surface(
                    color = tint.copy(alpha = 0.14f),
                    shape = MaterialTheme.shapes.extraSmall
                ) {
                    Text(
                        text = st.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = tint,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                if (st != TaskStatus.BLOCKED && st != TaskStatus.DONE) {
                    Text(
                        text = "Flag Blocker",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .clickable(onClick = onMarkBlocked)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LogUpdateDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String, Double, String?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val trades = listOf("General", "Demo", "Framing", "Electrical", "Plumbing", "HVAC", "Drywall", "Flooring", "Paint", "Inspection", "Finance")
    var trade by remember { mutableStateOf("General") }
    var expandedTrade by remember { mutableStateOf(false) }
    var doneToday by remember { mutableStateOf("") }
    var plannedTomorrow by remember { mutableStateOf("") }
    var blocker by remember { mutableStateOf("") }
    var laborText by remember { mutableStateOf("") }
    var photoBase64 by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                FloorPlanProcessor.compressUriToBase64(context, uri)
                    .onSuccess { photoBase64 = it }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Post Today / Tomorrow Update") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExposedDropdownMenuBox(expanded = expandedTrade, onExpandedChange = { expandedTrade = it }) {
                    OutlinedTextField(
                        value = trade,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Trade / Area") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedTrade) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expandedTrade, onDismissRequest = { expandedTrade = false }) {
                        trades.forEach { t ->
                            DropdownMenuItem(text = { Text(t) }, onClick = { trade = t; expandedTrade = false })
                        }
                    }
                }
                OutlinedTextField(
                    value = doneToday,
                    onValueChange = { doneToday = it },
                    label = { Text("What was done today *") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = plannedTomorrow,
                    onValueChange = { plannedTomorrow = it },
                    label = { Text("What is planned tomorrow") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = blocker,
                    onValueChange = { blocker = it },
                    label = { Text("Blocker / Decision needed (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = laborText,
                    onValueChange = { laborText = it },
                    label = { Text("Labor / Crew Cost Today ($)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (photoBase64 == null) "Attach Progress Photo" else "Photo Attached ✓")
                }
            }
        },
        confirmButton = {
            Button(
                enabled = doneToday.isNotBlank(),
                onClick = {
                    onSubmit(
                        trade,
                        doneToday,
                        plannedTomorrow,
                        blocker,
                        laborText.toDoubleOrNull() ?: 0.0,
                        photoBase64
                    )
                }
            ) {
                Text("Post Update")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTaskDialog(
    defaultPhase: FlipPhase,
    onDismiss: () -> Unit,
    onSubmit: (String, FlipPhase, String, TeamRole, TaskStatus, String, Double) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var assigneeName by remember { mutableStateOf("") }
    var phase by remember { mutableStateOf(defaultPhase) }
    var role by remember { mutableStateOf(TeamRole.CONTRACTOR) }
    var status by remember { mutableStateOf(TaskStatus.TODAY) }
    var estCost by remember { mutableStateOf("") }
    var expandPhase by remember { mutableStateOf(false) }
    var expandStatus by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Renovation Task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task title *") },
                    modifier = Modifier.fillMaxWidth()
                )
                ExposedDropdownMenuBox(expanded = expandPhase, onExpandedChange = { expandPhase = it }) {
                    OutlinedTextField(
                        value = phase.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Phase") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandPhase) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expandPhase, onDismissRequest = { expandPhase = false }) {
                        FlipPhase.entries.forEach { p ->
                            DropdownMenuItem(text = { Text(p.label) }, onClick = { phase = p; expandPhase = false })
                        }
                    }
                }
                ExposedDropdownMenuBox(expanded = expandStatus, onExpandedChange = { expandStatus = it }) {
                    OutlinedTextField(
                        value = status.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Schedule Slot") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandStatus) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expandStatus, onDismissRequest = { expandStatus = false }) {
                        listOf(TaskStatus.TODAY, TaskStatus.TOMORROW, TaskStatus.TODO, TaskStatus.DONE).forEach { s ->
                            DropdownMenuItem(text = { Text(s.label) }, onClick = { status = s; expandStatus = false })
                        }
                    }
                }
                OutlinedTextField(
                    value = assigneeName,
                    onValueChange = { assigneeName = it },
                    label = { Text("Assigned Contractor / Sub") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = estCost,
                    onValueChange = { estCost = it },
                    label = { Text("Estimated Labor/Permit Cost ($)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = {
                    onSubmit(title, phase, assigneeName, role, status, "", estCost.toDoubleOrNull() ?: 0.0)
                }
            ) { Text("Add Task") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun BoxEmptyHint(text: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
