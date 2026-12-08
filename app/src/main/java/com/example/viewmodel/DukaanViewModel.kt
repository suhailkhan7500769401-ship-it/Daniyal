package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiAssistantRepository
import com.example.data.AiGeneration
import com.example.data.AiTaskType
import com.example.data.AiUiState
import com.example.data.AppLanguage
import com.example.data.BusinessProfile
import com.example.data.Customer
import com.example.data.DukaanRepository
import com.example.data.Expense
import com.example.data.Formatters
import com.example.data.Invoice
import com.example.data.InvoiceLineItem
import com.example.data.OrderStatus
import com.example.data.Product
import com.example.data.StockMovement
import com.example.data.UiState
import com.example.data.UserPreferencesRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class DailyChartPoint(
    val dayLabel: String,
    val revenue: Double,
    val expense: Double,
)

data class DashboardMetrics(
    val todaysSales: Double = 0.0,
    val monthlySales: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val monthlyExpenses: Double = 0.0,
    val todaysExpenses: Double = 0.0,
    val estimatedProfit: Double = 0.0,
    val pendingOrdersCount: Int = 0,
    val lowStockCount: Int = 0,
    val totalProductsCount: Int = 0,
    val hasSampleData: Boolean = false,
    val hasRealData: Boolean = false,
    val weeklyChart: List<DailyChartPoint> = emptyList(),
)

class DukaanViewModel(
    private val repository: DukaanRepository,
    private val aiRepository: AiAssistantRepository,
    private val prefsRepository: UserPreferencesRepository,
    val currentUserId: String,
    private val userEmail: String,
    private val userDisplayName: String,
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _aiUiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiUiState: StateFlow<AiUiState> = _aiUiState.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val profileState: StateFlow<UiState<BusinessProfile?>> =
        repository.observeProfile(currentUserId).toUiStateFlow("observeProfile")

    val productsState: StateFlow<UiState<List<Product>>> =
        repository.observeProducts(currentUserId).toUiStateFlow("observeProducts")

    val stockMovementsState: StateFlow<UiState<List<StockMovement>>> =
        repository.observeStockMovements(currentUserId).toUiStateFlow("observeStockMovements")

    val customersState: StateFlow<UiState<List<Customer>>> =
        repository.observeCustomers(currentUserId).toUiStateFlow("observeCustomers")

    val invoicesState: StateFlow<UiState<List<Invoice>>> =
        repository.observeInvoices(currentUserId).toUiStateFlow("observeInvoices")

    val expensesState: StateFlow<UiState<List<Expense>>> =
        repository.observeExpenses(currentUserId).toUiStateFlow("observeExpenses")

    val aiHistoryState: StateFlow<UiState<List<AiGeneration>>> =
        repository.observeAiGenerations(currentUserId).toUiStateFlow("observeAiHistory")

    val includeSampleInMetrics: StateFlow<Boolean> =
        prefsRepository.includeSampleMetricsFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = false
        )

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        productsState,
        invoicesState,
        expensesState,
        includeSampleInMetrics
    ) { prodUi, invUi, expUi, includeSample ->
        val products = (prodUi as? UiState.Success)?.data.orEmpty()
        val invoices = (invUi as? UiState.Success)?.data.orEmpty()
        val expenses = (expUi as? UiState.Success)?.data.orEmpty()

        val hasSample = products.any { it.sampleData } ||
            invoices.any { it.sampleData } ||
            expenses.any { it.sampleData }
        val hasReal = products.any { !it.sampleData } ||
            invoices.any { !it.sampleData } ||
            expenses.any { !it.sampleData }

        // Never mix sample records with real financial records unless user explicitly views sample preview when real data is absent
        val activeInvoices = invoices.filter { inv ->
            inv.orderStatus != OrderStatus.CANCELLED.name &&
                (!inv.sampleData || (includeSample && !hasReal))
        }
        val activeExpenses = expenses.filter { exp ->
            !exp.sampleData || (includeSample && !hasReal)
        }
        val activeProducts = products.filter { prod ->
            !prod.sampleData || (includeSample && !hasReal)
        }

        val cal = Calendar.getInstance()
        val todayDay = cal.get(Calendar.DAY_OF_YEAR)
        val todayYear = cal.get(Calendar.YEAR)
        val todayMonth = cal.get(Calendar.MONTH)

        fun isSameDay(millis: Long): Boolean {
            val c = Calendar.getInstance().apply { timeInMillis = millis }
            return c.get(Calendar.YEAR) == todayYear && c.get(Calendar.DAY_OF_YEAR) == todayDay
        }

        fun isSameMonth(millis: Long): Boolean {
            val c = Calendar.getInstance().apply { timeInMillis = millis }
            return c.get(Calendar.YEAR) == todayYear && c.get(Calendar.MONTH) == todayMonth
        }

        val todaysSales = activeInvoices.sumOf { inv ->
            val ts = inv.createdAt?.toDate()?.time ?: System.currentTimeMillis()
            if (isSameDay(ts)) inv.totalAmount else 0.0
        }
        val monthlySales = activeInvoices.sumOf { inv ->
            val ts = inv.createdAt?.toDate()?.time ?: System.currentTimeMillis()
            if (isSameMonth(ts)) inv.totalAmount else 0.0
        }
        val todaysExpenses = activeExpenses.sumOf { exp ->
            if (isSameDay(exp.expenseDateMillis)) exp.amount else 0.0
        }
        val monthlyExpenses = activeExpenses.sumOf { exp ->
            if (isSameMonth(exp.expenseDateMillis)) exp.amount else 0.0
        }
        val totalExpenses = activeExpenses.sumOf { it.amount }
        val totalRevenue = activeInvoices.sumOf { it.totalAmount }

        val pendingOrders = activeInvoices.count {
            it.orderStatus == OrderStatus.PENDING.name || it.orderStatus == OrderStatus.PROCESSING.name
        }
        val lowStock = activeProducts.count { it.hasLowStock() }

        // Build 7-day Revenue vs Expense series
        val weeklyPoints = (6 downTo 0).map { daysAgo ->
            val dayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -daysAgo) }
            val targetYear = dayCal.get(Calendar.YEAR)
            val targetDay = dayCal.get(Calendar.DAY_OF_YEAR)
            val rev = activeInvoices.sumOf { inv ->
                val ts = inv.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                val c = Calendar.getInstance().apply { timeInMillis = ts }
                if (c.get(Calendar.YEAR) == targetYear && c.get(Calendar.DAY_OF_YEAR) == targetDay) inv.totalAmount else 0.0
            }
            val exp = activeExpenses.sumOf { e ->
                val c = Calendar.getInstance().apply { timeInMillis = e.expenseDateMillis }
                if (c.get(Calendar.YEAR) == targetYear && c.get(Calendar.DAY_OF_YEAR) == targetDay) e.amount else 0.0
            }
            DailyChartPoint(
                dayLabel = Formatters.formatShortDay(dayCal.timeInMillis),
                revenue = rev,
                expense = exp
            )
        }

        DashboardMetrics(
            todaysSales = todaysSales,
            monthlySales = monthlySales,
            totalExpenses = totalExpenses,
            monthlyExpenses = monthlyExpenses,
            todaysExpenses = todaysExpenses,
            estimatedProfit = totalRevenue - totalExpenses,
            pendingOrdersCount = pendingOrders,
            lowStockCount = lowStock,
            totalProductsCount = activeProducts.size,
            hasSampleData = hasSample,
            hasRealData = hasReal,
            weeklyChart = weeklyPoints
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = DashboardMetrics()
    )

    init {
        viewModelScope.launch {
            val lang = prefsRepository.languageFlow.first()
            val dark = prefsRepository.darkModeFlow.first()
            repository.ensureProfileExists(
                userId = currentUserId,
                ownerName = userDisplayName,
                email = userEmail,
                preferredLanguage = lang,
                darkMode = dark
            )
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(tagName: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w("DukaanVM", "Error in $tagName", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load data"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private fun runMutation(successMessage: String, block: suspend () -> Result<*>) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = block()
                res.onSuccess {
                    if (successMessage.isNotBlank()) _events.tryEmit(successMessage)
                }.onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Operation failed")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            prefsRepository.setLanguage(language)
            val profile = (profileState.value as? UiState.Success)?.data
            if (profile != null) {
                repository.updateProfile(
                    businessName = profile.businessName,
                    ownerName = profile.ownerName,
                    phone = profile.phone,
                    gstin = profile.gstin,
                    businessAddress = profile.businessAddress,
                    language = language,
                    darkMode = profile.darkMode
                )
            }
        }
    }

    fun setDarkMode(darkMode: Boolean) {
        viewModelScope.launch {
            prefsRepository.setDarkMode(darkMode)
            val profile = (profileState.value as? UiState.Success)?.data
            if (profile != null) {
                repository.updateProfile(
                    businessName = profile.businessName,
                    ownerName = profile.ownerName,
                    phone = profile.phone,
                    gstin = profile.gstin,
                    businessAddress = profile.businessAddress,
                    language = AppLanguage.fromCode(profile.language),
                    darkMode = darkMode
                )
            }
        }
    }

    fun updateBusinessProfile(
        businessName: String,
        ownerName: String,
        phone: String,
        gstin: String,
        address: String,
        language: AppLanguage,
        darkMode: Boolean
    ) {
        runMutation("Profile saved") {
            prefsRepository.setLanguage(language)
            prefsRepository.setDarkMode(darkMode)
            repository.updateProfile(businessName, ownerName, phone, gstin, address, language, darkMode)
        }
    }

    fun saveProduct(
        existing: Product?,
        name: String,
        sku: String,
        category: String,
        purchasePrice: Double,
        sellingPrice: Double,
        stockQuantity: Long,
        lowStockThreshold: Long,
        unit: String,
        aiDescription: String,
    ) {
        runMutation(if (existing == null) "Product added" else "Product updated") {
            repository.saveProduct(
                existing, name, sku, category, purchasePrice, sellingPrice,
                stockQuantity, lowStockThreshold, unit, aiDescription
            )
        }
    }

    fun adjustStock(product: Product, delta: Long, reason: String) {
        runMutation("Stock updated") {
            repository.adjustStock(product, delta, reason)
        }
    }

    fun deleteProduct(productId: String) {
        runMutation("Product deleted") {
            repository.deleteProduct(productId)
        }
    }

    fun saveCustomer(
        existing: Customer?,
        name: String,
        phone: String,
        email: String,
        gstin: String,
        address: String,
        notes: String
    ) {
        runMutation(if (existing == null) "Customer added" else "Customer updated") {
            repository.saveCustomer(existing, name, phone, email, gstin, address, notes)
        }
    }

    fun deleteCustomer(customerId: String) {
        runMutation("Customer removed") {
            repository.deleteCustomer(customerId)
        }
    }

    fun createInvoice(
        customer: Customer?,
        customerName: String,
        customerPhone: String,
        customerGstin: String,
        items: List<InvoiceLineItem>,
        discountAmount: Double,
        gstRatePercent: Double,
        paidAmount: Double,
        orderStatus: OrderStatus,
        notes: String,
        onCreated: (Invoice) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val products = (productsState.value as? UiState.Success)?.data.orEmpty()
                val existingInvoices = (invoicesState.value as? UiState.Success)?.data.orEmpty()
                val res = repository.createInvoice(
                    customer, customerName, customerPhone, customerGstin,
                    items, discountAmount, gstRatePercent, paidAmount, orderStatus, notes,
                    products, existingInvoices.size
                )
                res.onSuccess { created ->
                    _events.tryEmit("Invoice ${created.invoiceNumber} created")
                    onCreated(created)
                }.onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Failed to create invoice")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateInvoiceStatus(
        invoice: Invoice,
        newOrderStatus: OrderStatus,
        newPaidAmount: Double,
        notes: String
    ) {
        runMutation("Order ${invoice.invoiceNumber} updated") {
            repository.updateInvoiceStatus(invoice, newOrderStatus, newPaidAmount, notes)
        }
    }

    fun saveExpense(
        existing: Expense?,
        title: String,
        category: String,
        amount: Double,
        notes: String,
        expenseDateMillis: Long
    ) {
        runMutation(if (existing == null) "Expense added" else "Expense updated") {
            repository.saveExpense(existing, title, category, amount, notes, expenseDateMillis)
        }
    }

    fun deleteExpense(expenseId: String) {
        runMutation("Expense deleted") {
            repository.deleteExpense(expenseId)
        }
    }

    fun loadSampleData() {
        runMutation("Sample business data loaded") {
            prefsRepository.setIncludeSampleMetrics(true)
            repository.loadSampleBusinessData()
        }
    }

    fun clearSampleData() {
        runMutation("Sample data removed") {
            prefsRepository.setIncludeSampleMetrics(false)
            repository.clearSampleBusinessData()
        }
    }

    fun deleteAllDataAndSignOut(onDeleted: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.deleteAllUserData()
                res.onSuccess {
                    prefsRepository.setIncludeSampleMetrics(false)
                    onDeleted()
                }.onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Failed to delete cloud data")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun generateAiContent(
        taskType: AiTaskType,
        language: AppLanguage,
        subjectInput: String
    ) {
        val trimmed = subjectInput.trim()
        if (taskType != AiTaskType.INSIGHTS && trimmed.isBlank()) {
            _aiUiState.value = AiUiState.Error("Please enter a product name, offer, or topic first.")
            return
        }

        val profile = (profileState.value as? UiState.Success)?.data
        val businessName = profile?.businessName ?: "My Dukaan"
        val metrics = dashboardMetrics.value
        val products = (productsState.value as? UiState.Success)?.data.orEmpty()
        val lowStockNames = products.filter { it.hasLowStock() }.take(5).joinToString { "${it.name} (${it.stockQuantity})" }

        val contextSummary = buildString {
            appendLine("Today's Sales: ${Formatters.formatInr(metrics.todaysSales)}")
            appendLine("Monthly Sales: ${Formatters.formatInr(metrics.monthlySales)}")
            appendLine("Total Expenses: ${Formatters.formatInr(metrics.totalExpenses)}")
            appendLine("Estimated Profit: ${Formatters.formatInr(metrics.estimatedProfit)}")
            appendLine("Pending Orders: ${metrics.pendingOrdersCount}")
            appendLine("Total Products: ${metrics.totalProductsCount}, Low Stock Alerts: ${metrics.lowStockCount}")
            if (lowStockNames.isNotBlank()) appendLine("Low Stock Items: $lowStockNames")
        }

        viewModelScope.launch {
            _aiUiState.value = AiUiState.Loading
            var finalOutput = ""
            try {
                aiRepository.streamBusinessContent(
                    taskType = taskType,
                    language = language,
                    businessName = businessName,
                    subjectInput = trimmed,
                    salesContextSummary = contextSummary
                ).collect { partial ->
                    finalOutput = partial
                    _aiUiState.value = AiUiState.Streaming(partial)
                }
                if (finalOutput.isNotBlank()) {
                    _aiUiState.value = AiUiState.Success(finalOutput)
                    repository.saveAiGeneration(
                        taskType = taskType,
                        promptSummary = trimmed.ifBlank { "Store performance analysis" },
                        language = language,
                        outputText = finalOutput
                    )
                } else {
                    _aiUiState.value = AiUiState.Error("Gemini returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("DukaanVM", "AI generation timed out", e)
                _aiUiState.value = AiUiState.Error("AI request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("DukaanVM", "AI generation failed", e)
                _aiUiState.value = AiUiState.Error(e.localizedMessage ?: "AI generation failed.")
            }
        }
    }

    fun resetAiState() {
        _aiUiState.value = AiUiState.Idle
    }
}
