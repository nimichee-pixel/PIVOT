package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Palette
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ContractorAndFinishPresets
import com.example.data.model.FinishCategory
import com.example.data.model.FinishSpec
import com.example.data.model.FlipProject
import com.example.ui.FlipViewModel
import com.example.ui.UiState

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun FinishesScreen(
    activeProject: FlipProject?,
    finishesState: UiState<List<FinishSpec>>,
    viewModel: FlipViewModel
) {
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }
    var showSendDialog by remember { mutableStateOf(false) }

    if (activeProject == null) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                "Select or create a flip project on Overview to save paint colors & finishes.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val finishes = (finishesState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Paint Colors & Finishes", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Save exact paint codes, sheens, flooring & hardware to send to your buyer or renter.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { showAddDialog = true },
                            modifier = Modifier.weight(1f).testTag("add_finish_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Finish")
                        }
                        OutlinedButton(
                            onClick = { showSendDialog = true },
                            modifier = Modifier.weight(1f).testTag("send_finishes_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Send to Buyer/Renter")
                        }
                    }
                }
            }
        }

        // Quick-add Paint Color Presets
        item {
            Text("Quick-Add Popular Flip Paint Colors", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ContractorAndFinishPresets.popularFlipPaints, key = { it.code }) { preset ->
                    val swatchColor = parseHexColorOrDefault(preset.hex)
                    Card(
                        onClick = {
                            viewModel.addFinishSpec(
                                category = FinishCategory.PAINT,
                                room = "Main Living / Hallway",
                                brand = preset.brand,
                                productName = preset.name,
                                colorCode = preset.code,
                                hexColor = preset.hex,
                                sheenOrFinish = preset.defaultSheen,
                                notes = "Saved from flip paint palette"
                            )
                        },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(1.dp, Color.Black.copy(alpha = 0.2f), CircleShape)
                            )
                            Column {
                                Text(preset.name, style = MaterialTheme.typography.labelLarge)
                                Text(
                                    "${preset.brand} • ${preset.code}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        if (finishesState is UiState.Error) {
            item { ErrorBanner(finishesState.message) }
        }

        if (finishes.isEmpty() && finishesState !is UiState.Loading) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("No Saved Finishes Yet", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Tap a quick paint swatch above or add custom paint, tile, flooring, countertop, and lighting specs for ${activeProject.title}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            val grouped = finishes.groupBy { it.room.ifBlank { "General" } }
            grouped.forEach { (room, specs) ->
                item {
                    Text(
                        text = room.uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(specs, key = { it.id }) { spec ->
                    FinishSpecCard(
                        spec = spec,
                        onDelete = { viewModel.deleteFinishSpec(spec.id) }
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddFinishDialog(
            onDismiss = { showAddDialog = false },
            onSave = { cat, room, brand, name, code, hex, sheen, notes ->
                viewModel.addFinishSpec(cat, room, brand, name, code, hex, sheen, notes)
                showAddDialog = false
            }
        )
    }

    if (showSendDialog) {
        var recipientType by remember { mutableStateOf("Buyer") }
        var recipientEmail by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSendDialog = false },
            title = { Text("Send Paint & Finishes Sheet") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Export all ${finishes.size} saved colors, codes, sheens, and finish schedules cleanly for move-in or closing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Buyer", "Renter", "Property Manager").forEach { role ->
                            FilterChip(
                                selected = recipientType == role,
                                onClick = { recipientType = role },
                                label = { Text(role) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = recipientEmail,
                        onValueChange = { recipientEmail = it },
                        label = { Text("Recipient Email (optional for email app)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val body = viewModel.buildBuyerRenterFinishesReport(recipientType).orEmpty()
                        val subject = "${activeProject.title} — Paint Colors & Finishes Spec Sheet"
                        if (recipientEmail.isNotBlank()) {
                            val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:")
                                putExtra(Intent.EXTRA_EMAIL, arrayOf(recipientEmail.trim()))
                                putExtra(Intent.EXTRA_SUBJECT, subject)
                                putExtra(Intent.EXTRA_TEXT, body)
                            }
                            context.startActivity(Intent.createChooser(emailIntent, "Email Spec Sheet"))
                        } else {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, subject)
                                putExtra(Intent.EXTRA_TEXT, body)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Spec Sheet"))
                        }
                        showSendDialog = false
                    },
                    modifier = Modifier.testTag("confirm_send_finishes_button")
                ) {
                    Icon(
                        if (recipientEmail.isNotBlank()) Icons.Default.Email else Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (recipientEmail.isNotBlank()) "Email Sheet" else "Share Sheet")
                }
            },
            dismissButton = { TextButton(onClick = { showSendDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun FinishSpecCard(
    spec: FinishSpec,
    onDelete: () -> Unit
) {
    val swatchColor = parseHexColorOrDefault(spec.hexColor)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (spec.categoryEnum() == FinishCategory.PAINT || spec.categoryEnum() == FinishCategory.EXTERIOR) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(1.dp, Color.Black.copy(alpha = 0.25f), CircleShape)
                )
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = spec.categoryEnum().label.take(2).uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("${spec.brand} • ${spec.productName}", style = MaterialTheme.typography.titleSmall)
                Text(
                    buildString {
                        append(spec.categoryEnum().label)
                        if (spec.colorCode.isNotBlank()) append(" • ${spec.colorCode}")
                        if (spec.sheenOrFinish.isNotBlank()) append(" • ${spec.sheenOrFinish}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (spec.notes.isNotBlank()) {
                    Text(
                        spec.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Remove finish", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddFinishDialog(
    onDismiss: () -> Unit,
    onSave: (FinishCategory, String, String, String, String, String, String, String) -> Unit
) {
    var category by remember { mutableStateOf(FinishCategory.PAINT) }
    var catExpanded by remember { mutableStateOf(false) }
    var room by remember { mutableStateOf("Living Room") }
    var brand by remember { mutableStateOf("Sherwin-Williams") }
    var productName by remember { mutableStateOf("") }
    var colorCode by remember { mutableStateOf("") }
    var hexColor by remember { mutableStateOf("#EDEAE0") }
    var sheen by remember { mutableStateOf("Eggshell") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save Paint Color or Finish") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = catExpanded,
                    onExpandedChange = { catExpanded = it }
                ) {
                    OutlinedTextField(
                        value = category.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Finish Category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        FinishCategory.entries.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.label) },
                                onClick = { category = cat; catExpanded = false }
                            )
                        }
                    }
                }
                OutlinedTextField(value = room, onValueChange = { room = it }, label = { Text("Room / Area *") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text("Brand / Manufacturer *") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = productName, onValueChange = { productName = it }, label = { Text("Color / Product Name *") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = colorCode, onValueChange = { colorCode = it }, label = { Text("Code / SKU") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = sheen, onValueChange = { sheen = it }, label = { Text("Sheen / Finish") }, modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(parseHexColorOrDefault(hexColor))
                            .border(1.dp, Color.Black.copy(alpha = 0.2f), CircleShape)
                    )
                    OutlinedTextField(
                        value = hexColor,
                        onValueChange = { hexColor = it },
                        label = { Text("Swatch Hex (#RRGGBB)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ContractorAndFinishPresets.popularFlipPaints.take(5).forEach { p ->
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(parseHexColorOrDefault(p.hex))
                                .border(1.dp, Color.Black.copy(alpha = 0.25f), CircleShape)
                                .clickable {
                                    brand = p.brand
                                    productName = p.name
                                    colorCode = p.code
                                    hexColor = p.hex
                                    sheen = p.defaultSheen
                                }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Touch-up / Care Notes for Buyer or Renter") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = room.isNotBlank() && brand.isNotBlank() && productName.isNotBlank(),
                onClick = { onSave(category, room, brand, productName, colorCode, hexColor, sheen, notes) },
                modifier = Modifier.testTag("confirm_save_finish_button")
            ) { Text("Save Finish") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

fun parseHexColorOrDefault(hex: String): Color {
    return try {
        val clean = hex.trim().removePrefix("#")
        if (clean.length == 6 || clean.length == 8) {
            Color(android.graphics.Color.parseColor("#$clean"))
        } else {
            Color(0xFFEDEAE0)
        }
    } catch (_: Exception) {
        Color(0xFFEDEAE0)
    }
}
