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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import com.example.data.Customer
import com.example.data.Formatters
import com.example.data.Invoice
import com.example.data.ShareAndExportHelper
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
fun CustomersScreen(
    customersState: UiState<List<Customer>>,
    invoicesState: UiState<List<Invoice>>,
    strings: AppStrings,
    onSaveCustomer: (
        existing: Customer?,
        name: String,
        phone: String,
        email: String,
        gstin: String,
        address: String,
        notes: String
    ) -> Unit,
    onDeleteCustomer: (String) -> Unit,
    onLoadSampleData: () -> Unit,
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var editingCustomer by remember { mutableStateOf<Customer?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var historyCustomer by remember { mutableStateOf<Customer?>(null) }

    val customers = (customersState as? UiState.Success)?.data.orEmpty()
    val invoices = (invoicesState as? UiState.Success)?.data.orEmpty()

    val filtered = remember(customers, searchQuery) {
        if (searchQuery.isBlank()) customers
        else customers.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.phone.contains(searchQuery, ignoreCase = true) ||
                it.email.contains(searchQuery, ignoreCase = true)
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingCustomer = null
                    showDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_customer_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = strings.addCustomer)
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
            DukaanSearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = strings.searchCustomers
            )

            when (customersState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> NavyGlassCard {
                    Text(customersState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
                }
                is UiState.Success -> {
                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            title = strings.addCustomer,
                            description = strings.emptyDashboardDesc,
                            primaryLabel = strings.addCustomer,
                            onPrimaryClick = {
                                editingCustomer = null
                                showDialog = true
                            },
                            secondaryLabel = if (customers.isEmpty()) strings.loadSampleData else null,
                            onSecondaryClick = if (customers.isEmpty()) onLoadSampleData else null
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 84.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.id }) { cust ->
                                NavyGlassCard(
                                    modifier = Modifier.clickable { historyCustomer = cust }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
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
                                                        text = cust.name,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    if (cust.sampleData) StatusChip("SAMPLE", WarningAmber)
                                                }
                                                if (cust.phone.isNotBlank()) {
                                                    Text(
                                                        text = cust.phone,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            if (cust.pendingDue > 0.0) {
                                                StatusChip(
                                                    label = "${strings.pendingPayment}: ${Formatters.formatInr(cust.pendingDue)}",
                                                    color = LossCrimson
                                                )
                                            } else {
                                                StatusChip(
                                                    label = "${cust.orderCount} Orders",
                                                    color = ProfitEmerald
                                                )
                                            }
                                        }

                                        if (cust.notes.isNotBlank()) {
                                            Text(
                                                text = cust.notes,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${strings.totalSpent}: ${Formatters.formatInr(cust.totalSpent)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Row {
                                                if (cust.phone.isNotBlank()) {
                                                    IconButton(
                                                        onClick = {
                                                            val reminder = "Namaste ${cust.name}, thank you for shopping with us! Total billed: ${Formatters.formatInr(cust.totalSpent)}."
                                                            ShareAndExportHelper.shareTextViaWhatsAppOrChooser(context, reminder, cust.phone)
                                                        },
                                                        modifier = Modifier.minimumInteractiveComponentSize()
                                                    ) {
                                                        Icon(Icons.Filled.Share, contentDescription = "Share on WhatsApp")
                                                    }
                                                }
                                                IconButton(
                                                    onClick = {
                                                        editingCustomer = cust
                                                        showDialog = true
                                                    },
                                                    modifier = Modifier.minimumInteractiveComponentSize()
                                                ) {
                                                    Icon(Icons.Filled.Edit, contentDescription = strings.editCustomer)
                                                }
                                                IconButton(
                                                    onClick = { onDeleteCustomer(cust.id) },
                                                    modifier = Modifier.minimumInteractiveComponentSize()
                                                ) {
                                                    Icon(Icons.Filled.DeleteOutline, contentDescription = strings.delete, tint = LossCrimson)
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
        }
    }

    if (showDialog) {
        CustomerEditorDialog(
            initial = editingCustomer,
            strings = strings,
            onDismiss = { showDialog = false },
            onSave = { name, phone, email, gstin, address, notes ->
                onSaveCustomer(editingCustomer, name, phone, email, gstin, address, notes)
                showDialog = false
            }
        )
    }

    historyCustomer?.let { cust ->
        val custInvoices = invoices.filter {
            it.customerId == cust.id || it.customerName.equals(cust.name, ignoreCase = true)
        }
        AlertDialog(
            onDismissRequest = { historyCustomer = null },
            title = { Text(cust.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${strings.totalSpent}: ${Formatters.formatInr(cust.totalSpent)}")
                    Text("${strings.pendingPayment}: ${Formatters.formatInr(cust.pendingDue)}", color = if (cust.pendingDue > 0) LossCrimson else ProfitEmerald)
                    Spacer(Modifier.height(4.dp))
                    if (custInvoices.isEmpty()) {
                        Text("No invoices linked to this customer yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        custInvoices.take(8).forEach { inv ->
                            Text(
                                "• ${inv.invoiceNumber} — ${Formatters.formatInr(inv.totalAmount)} (${inv.orderStatus})",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { historyCustomer = null }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun CustomerEditorDialog(
    initial: Customer?,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var gstin by remember { mutableStateOf(initial?.gstin ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) strings.addCustomer else strings.editCustomer) },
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
                    label = { Text(strings.customerName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("customer_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(strings.phone) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(strings.email) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = gstin,
                    onValueChange = { gstin = it },
                    label = { Text(strings.gstin) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(strings.address) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(strings.notes) },
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(errorMsg ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) errorMsg = "Enter customer name"
                    else onSave(name, phone, email, gstin, address, notes)
                },
                modifier = Modifier.testTag("save_customer_button")
            ) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
