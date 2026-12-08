package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Formatters
import com.example.data.Product
import com.example.data.StockMovement
import com.example.data.UiState
import com.example.ui.components.DukaanSearchField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NavyGlassCard
import com.example.ui.components.StatusChip
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.LossCrimson
import com.example.ui.theme.ProfitEmerald
import com.example.ui.theme.WarningAmber

@Composable
fun InventoryScreen(
    productsState: UiState<List<Product>>,
    movementsState: UiState<List<StockMovement>>,
    strings: AppStrings,
    onSaveProduct: (
        existing: Product?,
        name: String,
        sku: String,
        category: String,
        purchasePrice: Double,
        sellingPrice: Double,
        stockQuantity: Long,
        lowStockThreshold: Long,
        unit: String,
        aiDescription: String
    ) -> Unit,
    onAdjustStock: (Product, Long, String) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onLoadSampleData: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var lowStockOnly by remember { mutableStateOf(false) }

    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showProductDialog by remember { mutableStateOf(false) }

    val products = (productsState as? UiState.Success)?.data.orEmpty()
    val movements = (movementsState as? UiState.Success)?.data.orEmpty()
    val categories = remember(products) {
        listOf("ALL") + products.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
    }

    val filteredProducts = remember(products, searchQuery, selectedCategory, lowStockOnly) {
        products.filter { prod ->
            val matchesQuery = searchQuery.isBlank() ||
                prod.name.contains(searchQuery, ignoreCase = true) ||
                prod.sku.contains(searchQuery, ignoreCase = true) ||
                prod.category.contains(searchQuery, ignoreCase = true)
            val matchesCat = selectedCategory == "ALL" || prod.category == selectedCategory
            val matchesLow = !lowStockOnly || prod.hasLowStock()
            matchesQuery && matchesCat && matchesLow
        }
    }

    Scaffold(
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(
                    onClick = {
                        editingProduct = null
                        showProductDialog = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_product_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = strings.addProduct)
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text(strings.totalProducts) },
                    icon = { Icon(Icons.Filled.Inventory2, contentDescription = null) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(strings.stockHistory) },
                    icon = { Icon(Icons.Filled.History, contentDescription = null) }
                )
            }

            if (selectedTab == 0) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DukaanSearchField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = strings.searchProducts,
                        modifier = Modifier.testTag("product_search_field")
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = lowStockOnly,
                                onClick = { lowStockOnly = !lowStockOnly },
                                label = { Text(strings.lowStockOnly) }
                            )
                        }
                        items(categories) { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(if (cat == "ALL") strings.allCategories else cat) }
                            )
                        }
                    }

                    when (productsState) {
                        is UiState.Loading -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                        is UiState.Error -> {
                            NavyGlassCard {
                                Text(
                                    text = productsState.message,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                        is UiState.Success -> {
                            if (filteredProducts.isEmpty()) {
                                EmptyStateCard(
                                    title = strings.addProduct,
                                    description = strings.emptyDashboardDesc,
                                    primaryLabel = strings.addProduct,
                                    onPrimaryClick = {
                                        editingProduct = null
                                        showProductDialog = true
                                    },
                                    secondaryLabel = if (products.isEmpty()) strings.loadSampleData else null,
                                    onSecondaryClick = if (products.isEmpty()) onLoadSampleData else null
                                )
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(bottom = 84.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(filteredProducts, key = { it.id }) { prod ->
                                        ProductCard(
                                            product = prod,
                                            onIncrement = { onAdjustStock(prod, 1L, "RESTOCK") },
                                            onDecrement = { onAdjustStock(prod, -1L, "ADJUSTMENT") },
                                            onEdit = {
                                                editingProduct = prod
                                                showProductDialog = true
                                            },
                                            onDelete = { onDeleteProduct(prod.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                when (movementsState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    is UiState.Error -> NavyGlassCard(modifier = Modifier.padding(16.dp)) {
                        Text(movementsState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
                    }
                    is UiState.Success -> {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (movements.isEmpty()) {
                                item {
                                    NavyGlassCard {
                                        Text(
                                            text = "Stock adjustments & invoice deductions will appear here automatically.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                }
                            } else {
                                items(movements, key = { it.id }) { mov ->
                                    NavyGlassCard {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = mov.productName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${mov.reason} • ${mov.previousStock} -> ${mov.newStock}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = Formatters.formatDateTime(mov.createdAt),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            val deltaText = if (mov.deltaQuantity >= 0) "+${mov.deltaQuantity}" else "${mov.deltaQuantity}"
                                            StatusChip(
                                                label = deltaText,
                                                color = if (mov.deltaQuantity >= 0) ProfitEmerald else LossCrimson
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showProductDialog) {
        ProductEditorDialog(
            initial = editingProduct,
            strings = strings,
            onDismiss = { showProductDialog = false },
            onSave = { name, sku, cat, buy, sell, stock, threshold, unit, desc ->
                onSaveProduct(editingProduct, name, sku, cat, buy, sell, stock, threshold, unit, desc)
                showProductDialog = false
            }
        )
    }
}

@Composable
private fun ProductCard(
    product: Product,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    NavyGlassCard(accentBorder = product.hasLowStock()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = product.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (product.sampleData) {
                            StatusChip("SAMPLE", WarningAmber)
                        }
                    }
                    Text(
                        text = "${product.sku} • ${product.category}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusChip(
                    label = if (product.hasLowStock()) "LOW: ${product.stockQuantity} ${product.unit}" else "${product.stockQuantity} ${product.unit}",
                    color = if (product.hasLowStock()) LossCrimson else ProfitEmerald
                )
            }

            if (product.aiDescription.isNotBlank()) {
                Text(
                    text = product.aiDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Sell: ${Formatters.formatInr(product.sellingPrice)}  |  Cost: ${Formatters.formatInr(product.purchasePrice)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onDecrement,
                        enabled = product.stockQuantity > 0,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "Decrease stock")
                    }
                    IconButton(
                        onClick = onIncrement,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Increase stock")
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit product")
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete product", tint = LossCrimson)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductEditorDialog(
    initial: Product?,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        sku: String,
        category: String,
        purchasePrice: Double,
        sellingPrice: Double,
        stockQuantity: Long,
        lowStockThreshold: Long,
        unit: String,
        aiDescription: String
    ) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var sku by remember { mutableStateOf(initial?.sku ?: "SKU-${(100..999).random()}") }
    var category by remember { mutableStateOf(initial?.category ?: "General") }
    var purchasePrice by remember { mutableStateOf(initial?.purchasePrice?.toString() ?: "") }
    var sellingPrice by remember { mutableStateOf(initial?.sellingPrice?.toString() ?: "") }
    var stockQty by remember { mutableStateOf(initial?.stockQuantity?.toString() ?: "10") }
    var threshold by remember { mutableStateOf(initial?.lowStockThreshold?.toString() ?: "5") }
    var unit by remember { mutableStateOf(initial?.unit ?: "pcs") }
    var description by remember { mutableStateOf(initial?.aiDescription ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) strings.addProduct else strings.editProduct) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.productName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("product_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sku,
                        onValueChange = { sku = it },
                        label = { Text(strings.sku) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text(strings.category) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = purchasePrice,
                        onValueChange = { purchasePrice = it },
                        label = { Text(strings.purchasePrice) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sellingPrice,
                        onValueChange = { sellingPrice = it },
                        label = { Text(strings.sellingPrice) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("product_selling_price_input")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stockQty,
                        onValueChange = { stockQty = it },
                        label = { Text(strings.stockQuantity) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = threshold,
                        onValueChange = { threshold = it },
                        label = { Text(strings.lowStockThreshold) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text(strings.unit) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(strings.notes) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                if (validationError != null) {
                    Text(
                        text = validationError ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val buy = purchasePrice.toDoubleOrNull()
                    val sell = sellingPrice.toDoubleOrNull()
                    val stock = stockQty.toLongOrNull()
                    val min = threshold.toLongOrNull()
                    when {
                        name.isBlank() -> validationError = "Enter product name"
                        sku.isBlank() -> validationError = "Enter SKU code"
                        category.isBlank() -> validationError = "Enter category"
                        buy == null || buy < 0.0 -> validationError = "Valid purchase price required"
                        sell == null || sell < 0.0 -> validationError = "Valid selling price required"
                        stock == null || stock < 0L -> validationError = "Valid stock quantity required"
                        min == null || min < 0L -> validationError = "Valid alert threshold required"
                        else -> onSave(name, sku, category, buy, sell, stock, min, unit, description)
                    }
                },
                modifier = Modifier.testTag("save_product_button")
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}
