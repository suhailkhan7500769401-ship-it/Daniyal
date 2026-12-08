package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppLanguage
import com.example.data.BusinessProfile
import com.example.data.Formatters
import com.example.data.Invoice
import com.example.data.OrderStatus
import com.example.data.Product
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricKpiCard
import com.example.ui.components.NavyGlassCard
import com.example.ui.components.SampleBanner
import com.example.ui.components.StatusChip
import com.example.ui.components.WeeklySalesExpenseChart
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.InfoSky
import com.example.ui.theme.LossCrimson
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ProfitEmerald
import com.example.ui.theme.WarningAmber
import com.example.viewmodel.DashboardMetrics

@Composable
fun DashboardScreen(
    profileState: UiState<BusinessProfile?>,
    productsState: UiState<List<Product>>,
    invoicesState: UiState<List<Invoice>>,
    metrics: DashboardMetrics,
    language: AppLanguage,
    strings: AppStrings,
    onNavigateToInventory: () -> Unit,
    onNavigateToBilling: () -> Unit,
    onNavigateToExpenses: () -> Unit,
    onNavigateToAi: () -> Unit,
    onLoadSampleData: () -> Unit,
    onClearSampleData: () -> Unit,
    onRetry: () -> Unit,
) {
    val profile = (profileState as? UiState.Success)?.data
    val products = (productsState as? UiState.Success)?.data.orEmpty()
    val invoices = (invoicesState as? UiState.Success)?.data.orEmpty()
    val isLoading = productsState is UiState.Loading && invoicesState is UiState.Loading

    val firstError = (productsState as? UiState.Error)?.message
        ?: (invoicesState as? UiState.Error)?.message

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Business Header Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, BurnishedGold.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_dukaan),
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(144.dp),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(ObsidianBg.copy(alpha = 0.92f), ObsidianBg.copy(alpha = 0.55f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .padding(16.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile?.businessName ?: "My Dukaan",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = profile?.ownerName ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = ChampagneGold
                            )
                        }
                        StatusChip(
                            label = profile?.planTier ?: "FREE",
                            color = BurnishedGold
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onNavigateToBilling,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BurnishedGold,
                                contentColor = ObsidianBg
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("quick_new_invoice_btn")
                        ) {
                            Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.createInvoice, style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = onNavigateToAi,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("quick_ask_ai_btn")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.navAi, color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        if (metrics.hasSampleData) {
            item {
                SampleBanner(
                    text = strings.sampleDataBanner,
                    clearLabel = strings.clearSampleData,
                    onClear = onClearSampleData
                )
            }
        }

        if (isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        } else if (firstError != null) {
            item {
                NavyGlassCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(firstError, color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = onRetry) { Text(strings.retry) }
                    }
                }
            }
        } else if (!metrics.hasRealData && !metrics.hasSampleData) {
            item {
                EmptyStateCard(
                    title = strings.emptyDashboardTitle,
                    description = strings.emptyDashboardDesc,
                    primaryLabel = strings.addProduct,
                    onPrimaryClick = onNavigateToInventory,
                    secondaryLabel = strings.loadSampleData,
                    onSecondaryClick = onLoadSampleData
                )
            }
        } else {
            // KPI Grid (2 columns per row)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricKpiCard(
                            title = strings.todaysSales,
                            value = Formatters.formatInr(metrics.todaysSales),
                            icon = Icons.Filled.CurrencyRupee,
                            accentColor = BurnishedGold,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateToBilling
                        )
                        MetricKpiCard(
                            title = strings.monthlySales,
                            value = Formatters.formatInr(metrics.monthlySales),
                            icon = Icons.AutoMirrored.Filled.TrendingUp,
                            accentColor = InfoSky,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateToBilling
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricKpiCard(
                            title = strings.totalProfit,
                            value = Formatters.formatInr(metrics.estimatedProfit),
                            icon = Icons.Filled.AddBusiness,
                            accentColor = if (metrics.estimatedProfit >= 0) ProfitEmerald else LossCrimson,
                            modifier = Modifier.weight(1f)
                        )
                        MetricKpiCard(
                            title = strings.totalExpenses,
                            value = Formatters.formatInr(metrics.totalExpenses),
                            icon = Icons.Filled.ShoppingBag,
                            accentColor = LossCrimson,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateToExpenses
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricKpiCard(
                            title = strings.pendingOrders,
                            value = metrics.pendingOrdersCount.toString(),
                            icon = Icons.Filled.PendingActions,
                            accentColor = WarningAmber,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateToBilling
                        )
                        MetricKpiCard(
                            title = strings.lowStockAlerts,
                            value = "${metrics.lowStockCount} / ${metrics.totalProductsCount}",
                            icon = if (metrics.lowStockCount > 0) Icons.Filled.WarningAmber else Icons.Filled.Inventory2,
                            accentColor = if (metrics.lowStockCount > 0) LossCrimson else ProfitEmerald,
                            subtitle = strings.totalProducts,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateToInventory
                        )
                    }
                }
            }

            // 7-day Revenue vs Expense Interactive Chart
            item {
                WeeklySalesExpenseChart(
                    points = metrics.weeklyChart,
                    title = strings.salesVsExpensesChart
                )
            }

            // Low Stock Alert Strip
            val lowStockItems = products.filter { it.hasLowStock() }.take(4)
            if (lowStockItems.isNotEmpty()) {
                item {
                    NavyGlassCard(accentBorder = true) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.lowStockAlerts,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = LossCrimson,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = strings.navInventory,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.clickable { onNavigateToInventory() }
                                )
                            }
                            lowStockItems.forEach { prod ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = prod.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatusChip(
                                        label = "${prod.stockQuantity} ${prod.unit}",
                                        color = LossCrimson
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Recent Transactions
            item {
                Text(
                    text = strings.recentTransactions,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
            }

            val recentInvoices = invoices.take(5)
            if (recentInvoices.isEmpty()) {
                item {
                    NavyGlassCard {
                        Text(
                            text = if (language == AppLanguage.HI) "अभी तक कोई बिल नहीं बना है।" else "No invoices recorded yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(recentInvoices, key = { it.id }) { inv ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateToBilling() }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = inv.invoiceNumber,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (inv.sampleData) {
                                        StatusChip("SAMPLE", WarningAmber)
                                    }
                                }
                                Text(
                                    text = inv.customerName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = Formatters.formatDateTime(inv.createdAt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = Formatters.formatInr(inv.totalAmount),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                val statusColor = when (OrderStatus.safeParse(inv.orderStatus)) {
                                    OrderStatus.COMPLETED -> ProfitEmerald
                                    OrderStatus.CANCELLED -> LossCrimson
                                    else -> WarningAmber
                                }
                                StatusChip(inv.orderStatus, statusColor)
                            }
                        }
                    }
                }
            }
        }
    }
}
