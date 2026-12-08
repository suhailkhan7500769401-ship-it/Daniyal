package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Calendar

class DukaanRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing DukaanGrow AI data.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    // --- REALTIME STREAMS ---

    fun observeProfile(userId: String): Flow<BusinessProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            userDoc(userId).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(BusinessProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeProducts(userId: String): Flow<List<Product>> =
        observeUserCollection(userId, "products", Product::class.java) {
            it.sortedByDescending { p -> p.updatedAt ?: p.createdAt }
        }

    fun observeStockMovements(userId: String): Flow<List<StockMovement>> =
        observeUserCollection(userId, "stock_movements", StockMovement::class.java) {
            it.sortedByDescending { m -> m.createdAt }
        }

    fun observeCustomers(userId: String): Flow<List<Customer>> =
        observeUserCollection(userId, "customers", Customer::class.java) {
            it.sortedByDescending { c -> c.updatedAt ?: c.createdAt }
        }

    fun observeInvoices(userId: String): Flow<List<Invoice>> =
        observeUserCollection(userId, "invoices", Invoice::class.java) {
            it.sortedByDescending { inv -> inv.createdAt }
        }

    fun observeExpenses(userId: String): Flow<List<Expense>> =
        observeUserCollection(userId, "expenses", Expense::class.java) {
            it.sortedByDescending { exp -> exp.expenseDateMillis }
        }

    fun observeAiGenerations(userId: String): Flow<List<AiGeneration>> =
        observeUserCollection(userId, "ai_generations", AiGeneration::class.java) {
            it.sortedByDescending { g -> g.createdAt }
        }

    private fun <T : Any> observeUserCollection(
        userId: String,
        subcollection: String,
        clazz: Class<T>,
        sorter: (List<T>) -> List<T>
    ): Flow<List<T>> = flow {
        val path = "users/$userId/$subcollection"
        emitAll(
            userDoc(userId).collection(subcollection)
                .snapshots()
                .map { snapshot ->
                    val list = snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    sorter(list)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    private fun logStreamError(
        error: Throwable,
        op: OperationType,
        path: String,
        userId: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    // --- PROFILE ---

    suspend fun ensureProfileExists(
        userId: String,
        ownerName: String,
        email: String,
        preferredLanguage: AppLanguage,
        darkMode: Boolean
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val ref = userDoc(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeOwner = ownerName.trim().ifBlank { "Shop Owner" }.take(80)
                val defaultBiz = if (safeOwner != "Shop Owner") "$safeOwner's Store".take(80) else "My Dukaan"
                val payload = mapOf(
                    "userId" to uid,
                    "businessName" to defaultBiz,
                    "ownerName" to safeOwner,
                    "email" to email.trim().take(120),
                    "phone" to "",
                    "gstin" to "",
                    "businessAddress" to "",
                    "language" to preferredLanguage.code,
                    "darkMode" to darkMode,
                    "planTier" to "FREE",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        businessName: String,
        ownerName: String,
        phone: String,
        gstin: String,
        businessAddress: String,
        language: AppLanguage,
        darkMode: Boolean
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val trimmedBiz = businessName.trim()
            val trimmedOwner = ownerName.trim()
            require(trimmedBiz.length in 1..80) { "Business name must be 1 to 80 characters" }
            require(trimmedOwner.length in 1..80) { "Owner name must be 1 to 80 characters" }
            val ref = userDoc(uid)
            ref.update(
                mapOf(
                    "businessName" to trimmedBiz,
                    "ownerName" to trimmedOwner,
                    "phone" to phone.trim().take(20),
                    "gstin" to gstin.trim().uppercase().take(20),
                    "businessAddress" to businessAddress.trim().take(200),
                    "language" to language.code,
                    "darkMode" to darkMode,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- PRODUCTS & INVENTORY ---

    suspend fun saveProduct(
        existingProduct: Product?,
        name: String,
        sku: String,
        category: String,
        purchasePrice: Double,
        sellingPrice: Double,
        stockQuantity: Long,
        lowStockThreshold: Long,
        unit: String,
        aiDescription: String,
    ): Result<Unit> {
        var path = "users/unknown/products"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            val cleanSku = sku.trim().uppercase()
            val cleanCat = category.trim()
            val cleanUnit = unit.trim().ifBlank { "pcs" }
            require(cleanName.length in 1..100) { "Product name must be 1-100 characters" }
            require(cleanSku.length in 1..40) { "SKU must be 1-40 characters" }
            require(cleanCat.length in 1..50) { "Category must be 1-50 characters" }
            require(purchasePrice >= 0.0 && sellingPrice >= 0.0) { "Prices cannot be negative" }
            require(stockQuantity >= 0L && lowStockThreshold >= 0L) { "Stock cannot be negative" }

            val productsCol = userDoc(uid).collection("products")
            if (existingProduct == null || existingProduct.id.isBlank()) {
                val docRef = productsCol.document()
                path = docRef.path
                val payload = mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "sku" to cleanSku,
                    "category" to cleanCat,
                    "purchasePrice" to purchasePrice,
                    "sellingPrice" to sellingPrice,
                    "stockQuantity" to stockQuantity,
                    "lowStockThreshold" to lowStockThreshold,
                    "unit" to cleanUnit.take(20),
                    "aiDescription" to aiDescription.trim().take(1000),
                    "sampleData" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
                if (stockQuantity > 0L) {
                    recordStockMovementInternal(
                        uid = uid,
                        productId = docRef.id,
                        productName = cleanName,
                        delta = stockQuantity,
                        previousStock = 0L,
                        newStock = stockQuantity,
                        reason = "INITIAL",
                        sampleData = false
                    )
                }
            } else {
                val docRef = productsCol.document(existingProduct.id)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "sku" to cleanSku,
                        "category" to cleanCat,
                        "purchasePrice" to purchasePrice,
                        "sellingPrice" to sellingPrice,
                        "stockQuantity" to stockQuantity,
                        "lowStockThreshold" to lowStockThreshold,
                        "unit" to cleanUnit.take(20),
                        "aiDescription" to aiDescription.trim().take(1000),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                val diff = stockQuantity - existingProduct.stockQuantity
                if (diff != 0L) {
                    recordStockMovementInternal(
                        uid = uid,
                        productId = existingProduct.id,
                        productName = cleanName,
                        delta = diff,
                        previousStock = existingProduct.stockQuantity,
                        newStock = stockQuantity,
                        reason = if (diff > 0) "RESTOCK" else "ADJUSTMENT",
                        sampleData = existingProduct.sampleData
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adjustStock(product: Product, delta: Long, reason: String): Result<Unit> {
        var path = "users/unknown/products"
        return try {
            val uid = requireUserId()
            require(product.id.isNotBlank()) { "Product ID missing" }
            val newStock = (product.stockQuantity + delta).coerceAtLeast(0L)
            val actualDelta = newStock - product.stockQuantity
            if (actualDelta == 0L) return Result.success(Unit)

            val docRef = userDoc(uid).collection("products").document(product.id)
            path = docRef.path
            docRef.update(
                mapOf(
                    "stockQuantity" to newStock,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            recordStockMovementInternal(
                uid = uid,
                productId = product.id,
                productName = product.name,
                delta = actualDelta,
                previousStock = product.stockQuantity,
                newStock = newStock,
                reason = reason.trim().ifBlank { "ADJUSTMENT" }.take(80),
                sampleData = product.sampleData
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        var path = "users/unknown/products/$productId"
        return try {
            val uid = requireUserId()
            require(productId.isNotBlank()) { "Product ID blank" }
            val docRef = userDoc(uid).collection("products").document(productId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun recordStockMovementInternal(
        uid: String,
        productId: String,
        productName: String,
        delta: Long,
        previousStock: Long,
        newStock: Long,
        reason: String,
        sampleData: Boolean
    ) {
        val movRef = userDoc(uid).collection("stock_movements").document()
        movRef.set(
            mapOf(
                "userId" to uid,
                "productId" to productId,
                "productName" to productName.take(100),
                "deltaQuantity" to delta,
                "previousStock" to previousStock,
                "newStock" to newStock,
                "reason" to reason.take(80),
                "sampleData" to sampleData,
                "createdAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    // --- CUSTOMERS ---

    suspend fun saveCustomer(
        existingCustomer: Customer?,
        name: String,
        phone: String,
        email: String,
        gstin: String,
        address: String,
        notes: String
    ): Result<Unit> {
        var path = "users/unknown/customers"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            require(cleanName.length in 1..80) { "Customer name must be 1-80 characters" }

            val col = userDoc(uid).collection("customers")
            if (existingCustomer == null || existingCustomer.id.isBlank()) {
                val docRef = col.document()
                path = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "phone" to phone.trim().take(20),
                        "email" to email.trim().take(120),
                        "gstin" to gstin.trim().uppercase().take(20),
                        "address" to address.trim().take(200),
                        "notes" to notes.trim().take(500),
                        "totalSpent" to 0.0,
                        "pendingDue" to 0.0,
                        "orderCount" to 0L,
                        "sampleData" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                val docRef = col.document(existingCustomer.id)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "phone" to phone.trim().take(20),
                        "email" to email.trim().take(120),
                        "gstin" to gstin.trim().uppercase().take(20),
                        "address" to address.trim().take(200),
                        "notes" to notes.trim().take(500),
                        "totalSpent" to existingCustomer.totalSpent,
                        "pendingDue" to existingCustomer.pendingDue,
                        "orderCount" to existingCustomer.orderCount,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomer(customerId: String): Result<Unit> {
        var path = "users/unknown/customers/$customerId"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("customers").document(customerId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- INVOICES & ORDERS ---

    suspend fun createInvoice(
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
        existingProducts: List<Product>,
        existingInvoiceCount: Int
    ): Result<Invoice> {
        var path = "users/unknown/invoices"
        return try {
            val uid = requireUserId()
            val cleanCustomerName = customerName.trim()
            require(cleanCustomerName.length in 1..80) { "Customer name is required" }
            require(items.isNotEmpty() && items.size <= 50) { "Add between 1 and 50 items" }
            require(gstRatePercent in 0.0..28.0) { "GST rate must be between 0% and 28%" }

            val subtotal = items.sumOf { it.quantity * it.unitPrice }
            val safeDiscount = discountAmount.coerceIn(0.0, subtotal)
            val taxableAmount = (subtotal - safeDiscount).coerceAtLeast(0.0)
            val gstAmount = (taxableAmount * gstRatePercent) / 100.0
            val totalAmount = taxableAmount + gstAmount
            val safePaid = paidAmount.coerceIn(0.0, totalAmount)

            val paymentStatus = when {
                safePaid >= totalAmount - 0.01 -> PaymentStatus.PAID
                safePaid > 0.0 -> PaymentStatus.PARTIAL
                else -> PaymentStatus.UNPAID
            }

            val year = Calendar.getInstance().get(Calendar.YEAR)
            val invoiceNumber = "DG-$year-${(existingInvoiceCount + 1).toString().padStart(4, '0')}"

            val docRef = userDoc(uid).collection("invoices").document()
            path = docRef.path
            val itemMaps = items.map {
                InvoiceLineItem(
                    productId = it.productId,
                    productName = it.productName.take(100),
                    quantity = it.quantity.coerceAtLeast(1L),
                    unitPrice = it.unitPrice.coerceAtLeast(0.0),
                    lineTotal = it.quantity.coerceAtLeast(1L) * it.unitPrice.coerceAtLeast(0.0)
                ).toMap()
            }

            val payload = mapOf(
                "userId" to uid,
                "invoiceNumber" to invoiceNumber,
                "customerId" to (customer?.id ?: ""),
                "customerName" to cleanCustomerName,
                "customerPhone" to customerPhone.trim().take(20),
                "customerGstin" to customerGstin.trim().uppercase().take(20),
                "items" to itemMaps,
                "subtotal" to subtotal,
                "discountAmount" to safeDiscount,
                "gstRatePercent" to gstRatePercent,
                "gstAmount" to gstAmount,
                "totalAmount" to totalAmount,
                "paidAmount" to safePaid,
                "paymentStatus" to paymentStatus.name,
                "orderStatus" to orderStatus.name,
                "notes" to notes.trim().take(300),
                "sampleData" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()

            // Deduct stock if order is not cancelled
            if (orderStatus != OrderStatus.CANCELLED) {
                val productsById = existingProducts.associateBy { it.id }
                for (line in items) {
                    val prod = productsById[line.productId] ?: continue
                    val newStock = (prod.stockQuantity - line.quantity).coerceAtLeast(0L)
                    val delta = newStock - prod.stockQuantity
                    if (delta != 0L) {
                        userDoc(uid).collection("products").document(prod.id).update(
                            mapOf(
                                "stockQuantity" to newStock,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                        recordStockMovementInternal(
                            uid = uid,
                            productId = prod.id,
                            productName = prod.name,
                            delta = delta,
                            previousStock = prod.stockQuantity,
                            newStock = newStock,
                            reason = "SALE ($invoiceNumber)",
                            sampleData = false
                        )
                    }
                }
            }

            // Update customer aggregate stats if linked
            if (customer != null && customer.id.isNotBlank() && orderStatus != OrderStatus.CANCELLED) {
                val dueAdded = (totalAmount - safePaid).coerceAtLeast(0.0)
                userDoc(uid).collection("customers").document(customer.id).update(
                    mapOf(
                        "totalSpent" to (customer.totalSpent + totalAmount),
                        "pendingDue" to (customer.pendingDue + dueAdded),
                        "orderCount" to (customer.orderCount + 1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            val createdInvoice = Invoice(
                id = docRef.id,
                userId = uid,
                invoiceNumber = invoiceNumber,
                customerId = customer?.id ?: "",
                customerName = cleanCustomerName,
                customerPhone = customerPhone.trim(),
                customerGstin = customerGstin.trim().uppercase(),
                items = items,
                subtotal = subtotal,
                discountAmount = safeDiscount,
                gstRatePercent = gstRatePercent,
                gstAmount = gstAmount,
                totalAmount = totalAmount,
                paidAmount = safePaid,
                paymentStatus = paymentStatus.name,
                orderStatus = orderStatus.name,
                notes = notes.trim(),
                sampleData = false
            )
            Result.success(createdInvoice)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateInvoiceStatus(
        invoice: Invoice,
        newOrderStatus: OrderStatus,
        newPaidAmount: Double,
        notes: String
    ): Result<Unit> {
        var path = "users/unknown/invoices/${invoice.id}"
        return try {
            val uid = requireUserId()
            require(invoice.id.isNotBlank()) { "Invoice ID blank" }
            check(!invoice.isLocked()) { "Completed & Paid or Cancelled invoices are locked" }

            val safePaid = newPaidAmount.coerceIn(0.0, invoice.totalAmount)
            val newPaymentStatus = when {
                safePaid >= invoice.totalAmount - 0.01 -> PaymentStatus.PAID
                safePaid > 0.0 -> PaymentStatus.PARTIAL
                else -> PaymentStatus.UNPAID
            }

            val docRef = userDoc(uid).collection("invoices").document(invoice.id)
            path = docRef.path
            docRef.update(
                mapOf(
                    "orderStatus" to newOrderStatus.name,
                    "paymentStatus" to newPaymentStatus.name,
                    "paidAmount" to safePaid,
                    "notes" to notes.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- EXPENSES ---

    suspend fun saveExpense(
        existingExpense: Expense?,
        title: String,
        category: String,
        amount: Double,
        notes: String,
        expenseDateMillis: Long
    ): Result<Unit> {
        var path = "users/unknown/expenses"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanCat = category.trim().ifBlank { "Other" }
            require(cleanTitle.length in 1..100) { "Expense title must be 1-100 characters" }
            require(amount > 0.0) { "Expense amount must be greater than zero" }

            val col = userDoc(uid).collection("expenses")
            if (existingExpense == null || existingExpense.id.isBlank()) {
                val docRef = col.document()
                path = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to cleanTitle,
                        "category" to cleanCat.take(50),
                        "amount" to amount,
                        "notes" to notes.trim().take(300),
                        "expenseDateMillis" to expenseDateMillis,
                        "sampleData" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                val docRef = col.document(existingExpense.id)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "category" to cleanCat.take(50),
                        "amount" to amount,
                        "notes" to notes.trim().take(300),
                        "expenseDateMillis" to expenseDateMillis,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(expenseId: String): Result<Unit> {
        var path = "users/unknown/expenses/$expenseId"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("expenses").document(expenseId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- AI HISTORY ---

    suspend fun saveAiGeneration(
        taskType: AiTaskType,
        promptSummary: String,
        language: AppLanguage,
        outputText: String
    ): Result<Unit> {
        var path = "users/unknown/ai_generations"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("ai_generations").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "taskType" to taskType.name,
                    "promptSummary" to promptSummary.trim().ifBlank { taskType.name }.take(200),
                    "language" to language.code,
                    "outputText" to outputText.trim().take(4000),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- OPTIONAL SAMPLE DATA (CLEARLY SEPARATED & REMOVABLE) ---

    suspend fun loadSampleBusinessData(): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val root = userDoc(uid)
            val batch = db.batch()

            val p1 = root.collection("products").document("sample_prod_1")
            val p2 = root.collection("products").document("sample_prod_2")
            val p3 = root.collection("products").document("sample_prod_3")
            val p4 = root.collection("products").document("sample_prod_4")

            batch.set(
                p1, mapOf(
                    "userId" to uid, "name" to "Royal Basmati Rice 5kg", "sku" to "SMP-RICE-5K",
                    "category" to "Groceries", "purchasePrice" to 420.0, "sellingPrice" to 560.0,
                    "stockQuantity" to 32L, "lowStockThreshold" to 10L, "unit" to "bag",
                    "aiDescription" to "Aged extra-long grain Himalayan Basmati rice for daily and festive meals.",
                    "sampleData" to true, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                p2, mapOf(
                    "userId" to uid, "name" to "Pure Mustard Oil 1L", "sku" to "SMP-OIL-1L",
                    "category" to "Edible Oils", "purchasePrice" to 135.0, "sellingPrice" to 180.0,
                    "stockQuantity" to 4L, "lowStockThreshold" to 8L, "unit" to "bottle",
                    "aiDescription" to "Cold-pressed kachi ghani mustard oil with rich natural aroma.",
                    "sampleData" to true, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                p3, mapOf(
                    "userId" to uid, "name" to "Kashmiri Saffron Tea 250g", "sku" to "SMP-TEA-250",
                    "category" to "Beverages", "purchasePrice" to 190.0, "sellingPrice" to 285.0,
                    "stockQuantity" to 18L, "lowStockThreshold" to 6L, "unit" to "box",
                    "aiDescription" to "Aromatic Assam leaf tea infused with Kashmiri kesar and cardamom.",
                    "sampleData" to true, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                p4, mapOf(
                    "userId" to uid, "name" to "Cotton Festive Kurta Set", "sku" to "SMP-KUR-01",
                    "category" to "Apparel", "purchasePrice" to 680.0, "sellingPrice" to 1199.0,
                    "stockQuantity" to 3L, "lowStockThreshold" to 5L, "unit" to "set",
                    "aiDescription" to "Breathable handloom cotton kurta with tailored collar for festive wear.",
                    "sampleData" to true, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val c1 = root.collection("customers").document("sample_cust_1")
            val c2 = root.collection("customers").document("sample_cust_2")
            batch.set(
                c1, mapOf(
                    "userId" to uid, "name" to "Anand General Store (Sample)", "phone" to "+919876543210",
                    "email" to "anand.store@example.com", "gstin" to "27ABCDE1234F1Z5",
                    "address" to "MG Road, Pune", "notes" to "Weekly wholesale buyer",
                    "totalSpent" to 4820.0, "pendingDue" to 820.0, "orderCount" to 2L,
                    "sampleData" to true, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                c2, mapOf(
                    "userId" to uid, "name" to "Priya Verma (Sample)", "phone" to "+919811223344",
                    "email" to "priya.v@example.com", "gstin" to "",
                    "address" to "Sector 18, Noida", "notes" to "Prefers UPI payment",
                    "totalSpent" to 1560.0, "pendingDue" to 0.0, "orderCount" to 1L,
                    "sampleData" to true, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val inv1 = root.collection("invoices").document("sample_inv_1")
            val inv2 = root.collection("invoices").document("sample_inv_2")
            batch.set(
                inv1, mapOf(
                    "userId" to uid, "invoiceNumber" to "SMP-2026-001", "customerId" to "sample_cust_1",
                    "customerName" to "Anand General Store (Sample)", "customerPhone" to "+919876543210",
                    "customerGstin" to "27ABCDE1234F1Z5",
                    "items" to listOf(
                        mapOf("productId" to "sample_prod_1", "productName" to "Royal Basmati Rice 5kg", "quantity" to 6L, "unitPrice" to 560.0, "lineTotal" to 3360.0),
                        mapOf("productId" to "sample_prod_3", "productName" to "Kashmiri Saffron Tea 250g", "quantity" to 4L, "unitPrice" to 285.0, "lineTotal" to 1140.0)
                    ),
                    "subtotal" to 4500.0, "discountAmount" to 100.0, "gstRatePercent" to 5.0,
                    "gstAmount" to 220.0, "totalAmount" to 4620.0, "paidAmount" to 3800.0,
                    "paymentStatus" to "PARTIAL", "orderStatus" to "PROCESSING",
                    "notes" to "Sample wholesale order", "sampleData" to true,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                inv2, mapOf(
                    "userId" to uid, "invoiceNumber" to "SMP-2026-002", "customerId" to "sample_cust_2",
                    "customerName" to "Priya Verma (Sample)", "customerPhone" to "+919811223344",
                    "customerGstin" to "",
                    "items" to listOf(
                        mapOf("productId" to "sample_prod_4", "productName" to "Cotton Festive Kurta Set", "quantity" to 1L, "unitPrice" to 1199.0, "lineTotal" to 1199.0)
                    ),
                    "subtotal" to 1199.0, "discountAmount" to 0.0, "gstRatePercent" to 12.0,
                    "gstAmount" to 143.88, "totalAmount" to 1342.88, "paidAmount" to 1342.88,
                    "paymentStatus" to "PAID", "orderStatus" to "COMPLETED",
                    "notes" to "Sample retail invoice", "sampleData" to true,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val now = System.currentTimeMillis()
            val exp1 = root.collection("expenses").document("sample_exp_1")
            val exp2 = root.collection("expenses").document("sample_exp_2")
            batch.set(
                exp1, mapOf(
                    "userId" to uid, "title" to "Shop Electricity & AC (Sample)", "category" to "Electricity",
                    "amount" to 1850.0, "notes" to "Monthly bill", "expenseDateMillis" to now - 86_400_000L,
                    "sampleData" to true, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                exp2, mapOf(
                    "userId" to uid, "title" to "Local Delivery Auto (Sample)", "category" to "Transport",
                    "amount" to 450.0, "notes" to "Wholesale dispatch", "expenseDateMillis" to now,
                    "sampleData" to true, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun clearSampleBusinessData(): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val root = userDoc(uid)
            val subcollections = listOf("products", "stock_movements", "customers", "invoices", "expenses")
            val batch = db.batch()
            for (col in subcollections) {
                val snaps = root.collection(col).whereEqualTo("sampleData", true).get().await()
                for (doc in snaps.documents) {
                    batch.delete(doc.reference)
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserData(): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val root = userDoc(uid)
            val subcollections = listOf(
                "products", "stock_movements", "customers", "invoices", "expenses", "ai_generations"
            )
            for (col in subcollections) {
                val snaps = root.collection(col).get().await()
                if (!snaps.isEmpty) {
                    val batch = db.batch()
                    snaps.documents.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            root.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
