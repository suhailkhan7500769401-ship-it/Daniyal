package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AppLanguage
import com.example.data.BusinessProfile
import com.example.data.Customer
import com.example.data.Formatters
import com.example.data.Invoice
import com.example.data.InvoiceLineItem
import com.example.data.OrderStatus
import com.example.data.PaymentStatus
import com.example.data.Product
import com.example.data.ShareAndExportHelper
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NavyGlassCard
import com.example.ui.components.StatusChip
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.LossCrimson
import com.example.ui.theme.ProfitEmerald
import com.example.ui.theme.WarningAmber

@Composable
fun BillingScreen(
    profileState: UiState<BusinessProfile?>,
    productsState: UiState<List<Product>>,
    customersState: UiState<List<Customer>>,
    invoicesState: UiState<List<Invoice>>,
    language: AppLanguage,
    strings: AppStrings,
    onCreateInvoice: (
        customer: Customer?,
        customerName: String,
        customerPhone: String,
        customerGstin: String,
        items: List<InvoiceLineItem>,
        discountAmount: Double,
        gstRatePercent: Double,
        paidAmount: Double,
        orderStatus: OrderStatus,
        notes: String
    ) -> Unit,
    onUpdateInvoiceStatus: (Invoice, OrderStatus, Double, String) -> Unit,
    onLoadSampleData: () -> Unit,
) {
    val context = LocalContext.current
    val profile = (profileState as? UiState.Success)?.data
    val products = (productsState as? UiState.Success)?.data.orEmpty()
    val customers = (customersState as? UiState.Success)?.data.orEmpty()
    val invoices = (invoicesState as? UiState.Success)?.data.orEmpty()

    var statusFilter by remember { mutableStateOf("ALL") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingStatusInvoice by remember { mutableStateOf<Invoice?>(null) }

    val filteredInvoices = remember(invoices, statusFilter) {
        if (statusFilter == "ALL") invoices else invoices.filter { it.orderStatus == statusFilter }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("create_invoice_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = strings.createInvoice)
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = strings.invoiceHistory,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = statusFilter == "ALL",
                        onClick = { statusFilter = "ALL" },
                        label = { Text(strings.allCategories) }
                    )
                }
                items(OrderStatus.entries) { status ->
                    FilterChip(
                        selected = statusFilter == status.name,
                        onClick = { statusFilter = status.name },
                        label = { Text(status.name) }
                    )
                }
            }

            when (invoicesState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> NavyGlassCard {
                    Text(invoicesState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
                }
                is UiState.Success -> {
                    if (filteredInvoices.isEmpty()) {
                        EmptyStateCard(
                            title = strings.createInvoice,
                            description = strings.gstDisclaimer,
                            primaryLabel = strings.createInvoice,
                            onPrimaryClick = { showCreateDialog = true },
                            secondaryLabel = if (invoices.isEmpty()) strings.loadSampleData else null,
                            onSecondaryClick = if (invoices.isEmpty()) onLoadSampleData else null
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 84.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filteredInvoices, key = { it.id }) { inv ->
                                InvoiceCard(
                                    invoice = inv,
                                    strings = strings,
                                    onShareWhatsApp = {
                                        val msg = ShareAndExportHelper.buildInvoiceShareText(
                                            inv, profile?.businessName ?: "DukaanGrow Store", language == AppLanguage.HI
                                        )
                                        ShareAndExportHelper.shareTextViaWhatsAppOrChooser(context, msg, inv.customerPhone)
                                    },
                                    onDownloadPdf = {
                                        val pdf = ShareAndExportHelper.generateInvoicePdf(context, inv, profile)
                                        ShareAndExportHelper.sharePdfFile(context, pdf, "Invoice ${inv.invoiceNumber}")
                                    },
                                    onPrint = {
                                        val pdf = ShareAndExportHelper.generateInvoicePdf(context, inv, profile)
                                        ShareAndExportHelper.printPdfFile(context, pdf, "Invoice_${inv.invoiceNumber}")
                                    },
                                    onManageStatus = { editingStatusInvoice = inv }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateInvoiceDialog(
            products = products,
            customers = customers,
            strings = strings,
            onDismiss = { showCreateDialog = false },
            onCreate = { cust, name, phone, gstin, items, discount, gst, paid, status, notes ->
                onCreateInvoice(cust, name, phone, gstin, items, discount, gst, paid, status, notes)
                showCreateDialog = false
            }
        )
    }

    editingStatusInvoice?.let { inv ->
        UpdateOrderStatusDialog(
            invoice = inv,
            strings = strings,
            onDismiss = { editingStatusInvoice = null },
            onSave = { newStatus, newPaid, newNotes ->
                onUpdateInvoiceStatus(inv, newStatus, newPaid, newNotes)
                editingStatusInvoice = null
            }
        )
    }
}

@Composable
private fun InvoiceCard(
    invoice: Invoice,
    strings: AppStrings,
    onShareWhatsApp: () -> Unit,
    onDownloadPdf: () -> Unit,
    onPrint: () -> Unit,
    onManageStatus: () -> Unit,
) {
    val statusColor = when (OrderStatus.safeParse(invoice.orderStatus)) {
        OrderStatus.COMPLETED -> ProfitEmerald
        OrderStatus.CANCELLED -> LossCrimson
        else -> WarningAmber
    }
    val payColor = when (PaymentStatus.safeParse(invoice.paymentStatus)) {
        PaymentStatus.PAID -> ProfitEmerald
        PaymentStatus.PARTIAL -> WarningAmber
        PaymentStatus.UNPAID -> LossCrimson
    }

    NavyGlassCard {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = invoice.invoiceNumber,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        if (invoice.sampleData) StatusChip("SAMPLE", WarningAmber)
                    }
                    Text(
                        text = invoice.customerName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = Formatters.formatDateTime(invoice.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = Formatters.formatInr(invoice.totalAmount),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusChip(invoice.paymentStatus, payColor)
                        StatusChip(invoice.orderStatus, statusColor)
                    }
                }
            }

            Text(
                text = invoice.items.joinToString(", ") { "${it.productName} x${it.quantity}" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (invoice.gstRatePercent > 0.0 || invoice.discountAmount > 0.0) {
                Text(
                    text = "Sub: ${Formatters.formatInr(invoice.subtotal)} • Disc: ${Formatters.formatInr(invoice.discountAmount)} • GST ${invoice.gstRatePercent.toInt()}%: ${Formatters.formatInr(invoice.gstAmount)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onShareWhatsApp,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.shareWhatsApp, style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onDownloadPdf,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.downloadPdf, style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onPrint,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.printInvoice, style = MaterialTheme.typography.labelMedium)
                }
                if (!invoice.isLocked()) {
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onManageStatus) {
                        Text("Update")
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateInvoiceDialog(
    products: List<Product>,
    customers: List<Customer>,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onCreate: (
        customer: Customer?,
        customerName: String,
        customerPhone: String,
        customerGstin: String,
        items: List<InvoiceLineItem>,
        discountAmount: Double,
        gstRatePercent: Double,
        paidAmount: Double,
        orderStatus: OrderStatus,
        notes: String
    ) -> Unit
) {
    var selectedCustomer by remember { mutableStateOf<Customer?>(null) }
    var showCustomerMenu by remember { mutableStateOf(false) }
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var customerGstin by remember { mutableStateOf("") }

    var showProductMenu by remember { mutableStateOf(false) }
    val lineItems = remember { mutableStateListOf<InvoiceLineItem>() }
    var customItemName by remember { mutableStateOf("") }
    var customItemPrice by remember { mutableStateOf("") }

    var discountText by remember { mutableStateOf("0") }
    var gstPercent by remember { mutableDoubleStateOf(5.0) }
    var orderStatus by remember { mutableStateOf(OrderStatus.COMPLETED) }
    var notes by remember { mutableStateOf("") }

    val subtotal = lineItems.sumOf { it.quantity * it.unitPrice }
    val discount = (discountText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, subtotal)
    val taxable = (subtotal - discount).coerceAtLeast(0.0)
    val gstAmount = (taxable * gstPercent) / 100.0
    val grandTotal = taxable + gstAmount

    var paidText by remember(grandTotal) { mutableStateOf(String.format("%.2f", grandTotal)) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.createInvoice) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box {
                    OutlinedButton(
                        onClick = { showCustomerMenu = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(selectedCustomer?.name ?: strings.walkInCustomer)
                    }
                    DropdownMenu(
                        expanded = showCustomerMenu,
                        onDismissRequest = { showCustomerMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(strings.walkInCustomer) },
                            onClick = {
                                selectedCustomer = null
                                showCustomerMenu = false
                            }
                        )
                        customers.forEach { cust ->
                            DropdownMenuItem(
                                text = { Text("${cust.name} (${cust.phone})") },
                                onClick = {
                                    selectedCustomer = cust
                                    customerName = cust.name
                                    customerPhone = cust.phone
                                    customerGstin = cust.gstin
                                    showCustomerMenu = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text(strings.customerName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("invoice_customer_name")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customerPhone,
                        onValueChange = { customerPhone = it },
                        label = { Text(strings.phone) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = customerGstin,
                        onValueChange = { customerGstin = it },
                        label = { Text(strings.gstin) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(strings.addItems, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)

                if (products.isNotEmpty()) {
                    Box {
                        OutlinedButton(
                            onClick = { showProductMenu = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Select from Inventory")
                        }
                        DropdownMenu(
                            expanded = showProductMenu,
                            onDismissRequest = { showProductMenu = false }
                        ) {
                            products.forEach { prod ->
                                DropdownMenuItem(
                                    text = { Text("${prod.name} — ${Formatters.formatInr(prod.sellingPrice)} (${prod.stockQuantity} ${prod.unit})") },
                                    onClick = {
                                        val idx = lineItems.indexOfFirst { it.productId == prod.id }
                                        if (idx >= 0) {
                                            val cur = lineItems[idx]
                                            val nextQ = cur.quantity + 1L
                                            lineItems[idx] = cur.copy(quantity = nextQ, lineTotal = nextQ * cur.unitPrice)
                                        } else {
                                            lineItems.add(
                                                InvoiceLineItem(
                                                    productId = prod.id,
                                                    productName = prod.name,
                                                    quantity = 1L,
                                                    unitPrice = prod.sellingPrice,
                                                    lineTotal = prod.sellingPrice
                                                )
                                            )
                                        }
                                        showProductMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Quick manual item add (so invoicing works even before adding products)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customItemName,
                        onValueChange = { customItemName = it },
                        label = { Text("Item") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = customItemPrice,
                        onValueChange = { customItemPrice = it },
                        label = { Text("₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                    IconButton(
                        onClick = {
                            val p = customItemPrice.toDoubleOrNull()
                            if (customItemName.isNotBlank() && p != null && p >= 0.0) {
                                lineItems.add(
                                    InvoiceLineItem(
                                        productId = "",
                                        productName = customItemName.trim(),
                                        quantity = 1L,
                                        unitPrice = p,
                                        lineTotal = p
                                    )
                                )
                                customItemName = ""
                                customItemPrice = ""
                            }
                        }
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add custom item")
                    }
                }

                lineItems.forEachIndexed { index, item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.productName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("${Formatters.formatInr(item.unitPrice)} x ${item.quantity} = ${Formatters.formatInr(item.lineTotal)}", style = MaterialTheme.typography.labelSmall)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = {
                                if (item.quantity <= 1L) lineItems.removeAt(index)
                                else {
                                    val q = item.quantity - 1L
                                    lineItems[index] = item.copy(quantity = q, lineTotal = q * item.unitPrice)
                                }
                            }) { Icon(Icons.Filled.Remove, contentDescription = "Decrease") }
                            IconButton(onClick = {
                                val q = item.quantity + 1L
                                lineItems[index] = item.copy(quantity = q, lineTotal = q * item.unitPrice)
                            }) { Icon(Icons.Filled.Add, contentDescription = "Increase") }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = discountText,
                        onValueChange = { discountText = it },
                        label = { Text(strings.discountInr) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = paidText,
                        onValueChange = { paidText = it },
                        label = { Text(strings.paidAmount) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(strings.gstRate, style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(0.0, 5.0, 12.0, 18.0, 28.0)) { rate ->
                        FilterChip(
                            selected = gstPercent == rate,
                            onClick = { gstPercent = rate },
                            label = { Text("${rate.toInt()}%") }
                        )
                    }
                }

                Text(strings.orderStatus, style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(OrderStatus.COMPLETED, OrderStatus.PROCESSING, OrderStatus.PENDING)) { st ->
                        FilterChip(
                            selected = orderStatus == st,
                            onClick = { orderStatus = st },
                            label = { Text(st.name) }
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(strings.notes) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                NavyGlassCard {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${strings.subtotal}: ${Formatters.formatInr(subtotal)}", style = MaterialTheme.typography.bodySmall)
                        Text("${strings.gstAmount} (${gstPercent.toInt()}%): ${Formatters.formatInr(gstAmount)}", style = MaterialTheme.typography.bodySmall)
                        Text(
                            "${strings.grandTotal}: ${Formatters.formatInr(grandTotal)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text(
                    text = strings.gstDisclaimer,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (errorMsg != null) {
                    Text(errorMsg ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val paid = paidText.toDoubleOrNull() ?: 0.0
                    when {
                        customerName.isBlank() -> errorMsg = "Enter customer name"
                        lineItems.isEmpty() -> errorMsg = "Add at least one item"
                        else -> onCreate(
                            selectedCustomer, customerName, customerPhone, customerGstin,
                            lineItems.toList(), discount, gstPercent, paid, orderStatus, notes
                        )
                    }
                },
                modifier = Modifier.testTag("submit_invoice_button")
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
private fun UpdateOrderStatusDialog(
    invoice: Invoice,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSave: (OrderStatus, Double, String) -> Unit
) {
    var selectedStatus by remember { mutableStateOf(OrderStatus.safeParse(invoice.orderStatus)) }
    var paidText by remember { mutableStateOf(invoice.paidAmount.toString()) }
    var notes by remember { mutableStateOf(invoice.notes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${invoice.invoiceNumber} • ${strings.orderStatus}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(OrderStatus.entries) { st ->
                        FilterChip(
                            selected = selectedStatus == st,
                            onClick = { selectedStatus = st },
                            label = { Text(st.name) }
                        )
                    }
                }
                OutlinedTextField(
                    value = paidText,
                    onValueChange = { paidText = it },
                    label = { Text("${strings.paidAmount} (Max ${Formatters.formatInr(invoice.totalAmount)})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(strings.notes) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val paid = (paidText.toDoubleOrNull() ?: invoice.paidAmount).coerceIn(0.0, invoice.totalAmount)
                onSave(selectedStatus, paid, notes)
            }) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
