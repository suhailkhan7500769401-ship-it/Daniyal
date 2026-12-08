package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import com.example.data.BusinessProfile
import com.example.data.Expense
import com.example.data.Formatters
import com.example.data.Invoice
import com.example.data.ShareAndExportHelper
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricKpiCard
import com.example.ui.components.NavyGlassCard
import com.example.ui.components.StatusChip
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.LossCrimson
import com.example.ui.theme.WarningAmber
import com.example.viewmodel.DashboardMetrics

private val EXPENSE_CATEGORIES = listOf("Rent", "Electricity", "Staff", "Transport", "Inventory", "Marketing", "Other")

@Composable
fun ExpensesScreen(
    profileState: UiState<BusinessProfile?>,
    expensesState: UiState<List<Expense>>,
    invoicesState: UiState<List<Invoice>>,
    metrics: DashboardMetrics,
    strings: AppStrings,
    onSaveExpense: (Expense?, String, String, Double, String, Long) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onLoadSampleData: () -> Unit,
) {
    val context = LocalContext.current
    val profile = (profileState as? UiState.Success)?.data
    val expenses = (expensesState as? UiState.Success)?.data.orEmpty()
    val invoices = (invoicesState as? UiState.Success)?.data.orEmpty()

    var selectedCategory by remember { mutableStateOf("ALL") }
    var editingExpense by remember { mutableStateOf<Expense?>(null) }
    var showDialog by remember { mutableStateOf(false) }

    val filtered = remember(expenses, selectedCategory) {
        if (selectedCategory == "ALL") expenses else expenses.filter { it.category == selectedCategory }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingExpense = null
                    showDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_expense_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = strings.addExpense)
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.navExpenses,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(
                    onClick = {
                        val csv = ShareAndExportHelper.exportBusinessReportCsv(
                            context, invoices, expenses, profile?.businessName ?: "DukaanGrow Store"
                        )
                        ShareAndExportHelper.shareCsvFile(context, csv, "DukaanGrow Business Report")
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.exportReport)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricKpiCard(
                    title = strings.dailyExpenses,
                    value = Formatters.formatInr(metrics.todaysExpenses),
                    icon = Icons.Filled.Receipt,
                    accentColor = WarningAmber,
                    modifier = Modifier.weight(1f)
                )
                MetricKpiCard(
                    title = strings.monthlyExpenses,
                    value = Formatters.formatInr(metrics.monthlyExpenses),
                    icon = Icons.Filled.Payments,
                    accentColor = LossCrimson,
                    modifier = Modifier.weight(1f)
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategory == "ALL",
                        onClick = { selectedCategory = "ALL" },
                        label = { Text(strings.allCategories) }
                    )
                }
                items(EXPENSE_CATEGORIES) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }

            when (expensesState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> NavyGlassCard {
                    Text(expensesState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
                }
                is UiState.Success -> {
                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            title = strings.addExpense,
                            description = strings.emptyDashboardDesc,
                            primaryLabel = strings.addExpense,
                            onPrimaryClick = {
                                editingExpense = null
                                showDialog = true
                            },
                            secondaryLabel = if (expenses.isEmpty()) strings.loadSampleData else null,
                            onSecondaryClick = if (expenses.isEmpty()) onLoadSampleData else null
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 84.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.id }) { exp ->
                                NavyGlassCard {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = exp.title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                if (exp.sampleData) StatusChip("SAMPLE", WarningAmber)
                                            }
                                            Text(
                                                text = "${exp.category} • ${Formatters.formatDate(exp.expenseDateMillis)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (exp.notes.isNotBlank()) {
                                                Text(
                                                    text = exp.notes,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "-${Formatters.formatInr(exp.amount)}",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = LossCrimson,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Row {
                                                IconButton(onClick = {
                                                    editingExpense = exp
                                                    showDialog = true
                                                }) { Icon(Icons.Filled.Edit, contentDescription = "Edit expense") }
                                                IconButton(onClick = { onDeleteExpense(exp.id) }) {
                                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete expense", tint = LossCrimson)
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
        ExpenseEditorDialog(
            initial = editingExpense,
            strings = strings,
            onDismiss = { showDialog = false },
            onSave = { title, cat, amt, notes ->
                onSaveExpense(editingExpense, title, cat, amt, notes, editingExpense?.expenseDateMillis ?: System.currentTimeMillis())
                showDialog = false
            }
        )
    }
}

@Composable
private fun ExpenseEditorDialog(
    initial: Expense?,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSave: (String, String, Double, String) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "Rent") }
    var amountText by remember { mutableStateOf(initial?.amount?.toString() ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.addExpense) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.expenseTitle) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_title_input")
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text(strings.expenseAmount) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_amount_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(EXPENSE_CATEGORIES) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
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
                    val amt = amountText.toDoubleOrNull()
                    when {
                        title.isBlank() -> errorMsg = "Enter expense title"
                        amt == null || amt <= 0.0 -> errorMsg = "Enter valid amount > 0"
                        else -> onSave(title, category, amt, notes)
                    }
                },
                modifier = Modifier.testTag("save_expense_button")
            ) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
