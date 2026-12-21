package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ShoppingCart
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.FlipProject
import com.example.data.model.MaterialItem
import com.example.data.model.MaterialStatus
import com.example.data.model.Retailer
import com.example.domain.FinancialCalculator
import com.example.domain.RetailerCatalog
import com.example.ui.FlipViewModel
import com.example.ui.UiState
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.WarningGold

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MaterialsScreen(
    activeProject: FlipProject?,
    materialsState: UiState<List<MaterialItem>>,
    viewModel: FlipViewModel
) {
    if (activeProject == null) {
        BoxEmptyHint("Create or join a flip project in Overview to manage materials and retailer quotes.")
        return
    }

    val context = LocalContext.current
    val materials = (materialsState as? UiState.Success)?.data.orEmpty()
    var statusFilter by remember { mutableStateOf<MaterialStatus?>(null) }
    var showCatalogDialog by remember { mutableStateOf(false) }
    var showCustomDialog by remember { mutableStateOf(false) }
    var editingQuotesItem by remember { mutableStateOf<MaterialItem?>(null) }

    val filtered = if (statusFilter == null) materials else materials.filter {
        MaterialStatus.fromRaw(it.status) == statusFilter
    }
    val totalPlanned = materials.sumOf { it.totalLineCost() }
    val neededCount = materials.count { MaterialStatus.fromRaw(it.status) == MaterialStatus.NEEDED }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Materials & 4-Store Price Matrix", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Compare Amazon, eBay, Home Depot, and Lowe's quotes automatically. Tap any store pill to open live listings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MetricColumn("Total Items", "${materials.size}")
                        MetricColumn("To Purchase", "$neededCount needed")
                        MetricColumn("Est. Total", FinancialCalculator.formatCurrency(totalPlanned))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { showCatalogDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_material_catalog_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Starter Catalog")
                        }
                        OutlinedButton(
                            onClick = { showCustomDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("add_custom_material_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Custom Item")
                        }
                    }
                }
            }
        }

        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { statusFilter = null },
                    label = { Text("All (${materials.size})") }
                )
                MaterialStatus.entries.forEach { st ->
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = if (statusFilter == st) null else st },
                        label = { Text(st.label) }
                    )
                }
            }
        }

        if (materialsState is UiState.Error) {
            item { ErrorBanner(materialsState.message) }
        }

        items(filtered, key = { it.id }) { item ->
            MaterialLineCard(
                item = item,
                onCycleStatus = {
                    val next = when (MaterialStatus.fromRaw(item.status)) {
                        MaterialStatus.NEEDED -> MaterialStatus.ORDERED
                        MaterialStatus.ORDERED -> MaterialStatus.DELIVERED
                        MaterialStatus.DELIVERED -> MaterialStatus.INSTALLED
                        MaterialStatus.INSTALLED -> MaterialStatus.NEEDED
                    }
                    viewModel.updateMaterialStatus(item, next)
                },
                onEditQuotes = { editingQuotesItem = item },
                onOpenRetailer = { retailer ->
                    val url = RetailerCatalog.buildRetailerSearchUrl(retailer, item.name)
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            )
        }

        if (filtered.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Text(
                        text = "No materials yet. Add items from the Starter Catalog, enter custom items, or auto-generate quantities from the Floor Plan Scanner.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }
    }

    if (showCatalogDialog) {
        AlertDialog(
            onDismissRequest = { showCatalogDialog = false },
            title = { Text("Flip Materials Catalog") },
            text = {
                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(RetailerCatalog.starterCatalog) { tmpl ->
                        val lowest = minOf(tmpl.amazonEst, tmpl.ebayEst, tmpl.homeDepotEst, tmpl.lowesEst)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.addMaterialFromTemplate(tmpl)
                                    showCatalogDialog = false
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tmpl.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${tmpl.defaultQty.toInt()} ${tmpl.unit} • ${tmpl.category}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "$${String.format("%.2f", lowest)}/${tmpl.unit}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ProfitGreen
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCatalogDialog = false }) { Text("Close") } }
        )
    }

    if (showCustomDialog) {
        CustomMaterialDialog(
            onDismiss = { showCustomDialog = false },
            onSave = { name, cat, qty, unit, amz, ebay, hd, lowes, retailer, notes ->
                viewModel.addCustomMaterial(name, cat, qty, unit, amz, ebay, hd, lowes, retailer, notes)
                showCustomDialog = false
            }
        )
    }

    if (editingQuotesItem != null) {
        val target = editingQuotesItem!!
        EditMaterialQuotesDialog(
            item = target,
            onDismiss = { editingQuotesItem = null },
            onSave = { amz, ebay, hd, lowes, retailer, actual ->
                viewModel.updateMaterialRetailerQuotes(target, amz, ebay, hd, lowes, retailer, actual)
                editingQuotesItem = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MaterialLineCard(
    item: MaterialItem,
    onCycleStatus: () -> Unit,
    onEditQuotes: () -> Unit,
    onOpenRetailer: (Retailer) -> Unit
) {
    val st = MaterialStatus.fromRaw(item.status)
    val best = item.bestQuote()
    val statusColor = when (st) {
        MaterialStatus.NEEDED -> WarningGold
        MaterialStatus.ORDERED -> MaterialTheme.colorScheme.primary
        MaterialStatus.DELIVERED -> MaterialTheme.colorScheme.secondary
        MaterialStatus.INSTALLED -> ProfitGreen
    }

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
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${item.quantity.toInt()} ${item.unit} • ${item.category} • Total ${FinancialCalculator.formatCurrency(item.totalLineCost())}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = statusColor.copy(alpha = 0.14f),
                        shape = MaterialTheme.shapes.extraSmall,
                        modifier = Modifier.clickable(onClick = onCycleStatus)
                    ) {
                        Text(
                            text = st.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                    IconButton(onClick = onEditQuotes, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit quotes", modifier = Modifier.size(18.dp))
                    }
                }
            }

            // 4-Retailer Price Strip
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RetailerPricePill(Retailer.AMAZON, item.amazonPrice, best?.first == Retailer.AMAZON) {
                    onOpenRetailer(Retailer.AMAZON)
                }
                RetailerPricePill(Retailer.EBAY, item.ebayPrice, best?.first == Retailer.EBAY) {
                    onOpenRetailer(Retailer.EBAY)
                }
                RetailerPricePill(Retailer.HOME_DEPOT, item.homeDepotPrice, best?.first == Retailer.HOME_DEPOT) {
                    onOpenRetailer(Retailer.HOME_DEPOT)
                }
                RetailerPricePill(Retailer.LOWES, item.lowesPrice, best?.first == Retailer.LOWES) {
                    onOpenRetailer(Retailer.LOWES)
                }
            }

            if (best != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.ShoppingCart, contentDescription = null, tint = ProfitGreen, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Best quote: ${best.first.label} @ $${String.format("%.2f", best.second)}/${item.unit}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ProfitGreen
                    )
                }
            }
        }
    }
}

@Composable
private fun RetailerPricePill(
    retailer: Retailer,
    price: Double,
    isBest: Boolean,
    onClick: () -> Unit
) {
    val bg = if (isBest) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (isBest) ProfitGreen else MaterialTheme.colorScheme.onSurface
    Surface(
        color = bg,
        shape = MaterialTheme.shapes.extraSmall,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (price > 0.0) "${retailer.shortCode} $${String.format("%.2f", price)}" else "${retailer.shortCode} Shop",
                style = MaterialTheme.typography.labelSmall,
                color = fg
            )
            Spacer(Modifier.width(3.dp))
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open ${retailer.label}", tint = fg, modifier = Modifier.size(11.dp))
        }
    }
}

@Composable
private fun CustomMaterialDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, Double, String, Double, Double, Double, Double, Retailer, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("General") }
    var qty by remember { mutableStateOf("1") }
    var unit by remember { mutableStateOf("each") }
    var amz by remember { mutableStateOf("") }
    var ebay by remember { mutableStateOf("") }
    var hd by remember { mutableStateOf("") }
    var lowes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Material Item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Item name *") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Qty") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, modifier = Modifier.weight(1.2f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amz, onValueChange = { amz = it }, label = { Text("Amazon $") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = ebay, onValueChange = { ebay = it }, label = { Text("eBay $") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = hd, onValueChange = { hd = it }, label = { Text("Home Depot $") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = lowes, onValueChange = { lowes = it }, label = { Text("Lowe's $") }, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && (qty.toDoubleOrNull() ?: 0.0) > 0.0,
                onClick = {
                    val a = amz.toDoubleOrNull() ?: 0.0
                    val e = ebay.toDoubleOrNull() ?: 0.0
                    val h = hd.toDoubleOrNull() ?: 0.0
                    val l = lowes.toDoubleOrNull() ?: 0.0
                    val best = listOfNotNull(
                        a.takeIf { it > 0 }?.let { Retailer.AMAZON to it },
                        e.takeIf { it > 0 }?.let { Retailer.EBAY to it },
                        h.takeIf { it > 0 }?.let { Retailer.HOME_DEPOT to it },
                        l.takeIf { it > 0 }?.let { Retailer.LOWES to it }
                    ).minByOrNull { it.second }?.first ?: Retailer.ESTIMATE
                    onSave(name, category, qty.toDoubleOrNull() ?: 1.0, unit, a, e, h, l, best, "")
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun EditMaterialQuotesDialog(
    item: MaterialItem,
    onDismiss: () -> Unit,
    onSave: (Double, Double, Double, Double, Retailer, Double) -> Unit
) {
    var amz by remember { mutableStateOf(if (item.amazonPrice > 0) item.amazonPrice.toString() else "") }
    var ebay by remember { mutableStateOf(if (item.ebayPrice > 0) item.ebayPrice.toString() else "") }
    var hd by remember { mutableStateOf(if (item.homeDepotPrice > 0) item.homeDepotPrice.toString() else "") }
    var lowes by remember { mutableStateOf(if (item.lowesPrice > 0) item.lowesPrice.toString() else "") }
    var actual by remember { mutableStateOf(if (item.actualUnitCost > 0) item.actualUnitCost.toString() else "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update Store Quotes") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amz, onValueChange = { amz = it }, label = { Text("Amazon $") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = ebay, onValueChange = { ebay = it }, label = { Text("eBay $") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = hd, onValueChange = { hd = it }, label = { Text("Home Depot $") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = lowes, onValueChange = { lowes = it }, label = { Text("Lowe's $") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = actual, onValueChange = { actual = it }, label = { Text("Actual Paid Unit Cost ($)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val a = amz.toDoubleOrNull() ?: 0.0
                    val e = ebay.toDoubleOrNull() ?: 0.0
                    val h = hd.toDoubleOrNull() ?: 0.0
                    val l = lowes.toDoubleOrNull() ?: 0.0
                    val act = actual.toDoubleOrNull() ?: 0.0
                    val best = listOfNotNull(
                        a.takeIf { it > 0 }?.let { Retailer.AMAZON to it },
                        e.takeIf { it > 0 }?.let { Retailer.EBAY to it },
                        h.takeIf { it > 0 }?.let { Retailer.HOME_DEPOT to it },
                        l.takeIf { it > 0 }?.let { Retailer.LOWES to it }
                    ).minByOrNull { it.second }?.first ?: Retailer.ESTIMATE
                    onSave(a, e, h, l, best, act)
                }
            ) { Text("Update") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
