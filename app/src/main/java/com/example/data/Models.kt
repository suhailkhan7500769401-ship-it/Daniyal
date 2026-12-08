package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Keep
@IgnoreExtraProperties
data class BusinessProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessName: String = "My Dukaan",
    val ownerName: String = "Business Owner",
    val email: String = "",
    val phone: String = "",
    val gstin: String = "",
    val businessAddress: String = "",
    val language: String = "en",
    val darkMode: Boolean = true,
    val planTier: String = "FREE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val sku: String = "",
    val category: String = "",
    val purchasePrice: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val stockQuantity: Long = 0L,
    val lowStockThreshold: Long = 5L,
    val unit: String = "pcs",
    val aiDescription: String = "",
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun hasLowStock(): Boolean = stockQuantity <= lowStockThreshold
}

@Keep
@IgnoreExtraProperties
data class StockMovement(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val productName: String = "",
    val deltaQuantity: Long = 0L,
    val previousStock: Long = 0L,
    val newStock: Long = 0L,
    val reason: String = "ADJUSTMENT",
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val gstin: String = "",
    val address: String = "",
    val notes: String = "",
    val totalSpent: Double = 0.0,
    val pendingDue: Double = 0.0,
    val orderCount: Long = 0L,
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class InvoiceLineItem(
    val productId: String = "",
    val productName: String = "",
    val quantity: Long = 1L,
    val unitPrice: Double = 0.0,
    val lineTotal: Double = 0.0,
) {
    fun toMap(): Map<String, Any> = mapOf(
        "productId" to productId,
        "productName" to productName,
        "quantity" to quantity,
        "unitPrice" to unitPrice,
        "lineTotal" to lineTotal,
    )
}

@Keep
@IgnoreExtraProperties
data class Invoice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val invoiceNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val customerGstin: String = "",
    val items: List<InvoiceLineItem> = emptyList(),
    val subtotal: Double = 0.0,
    val discountAmount: Double = 0.0,
    val gstRatePercent: Double = 0.0,
    val gstAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val paymentStatus: String = "PAID",
    val orderStatus: String = "COMPLETED",
    val notes: String = "",
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun balanceDue(): Double = (totalAmount - paidAmount).coerceAtLeast(0.0)
    fun isLocked(): Boolean =
        orderStatus == OrderStatus.CANCELLED.name ||
            (orderStatus == OrderStatus.COMPLETED.name && paymentStatus == PaymentStatus.PAID.name)
}

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "Other",
    val amount: Double = 0.0,
    val notes: String = "",
    val expenseDateMillis: Long = System.currentTimeMillis(),
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AiGeneration(
    @DocumentId val id: String = "",
    val userId: String = "",
    val taskType: String = "DESCRIPTION",
    val promptSummary: String = "",
    val language: String = "en",
    val outputText: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

enum class AppLanguage(val code: String, val label: String) {
    EN("en", "English"),
    HI("hi", "हिंदी");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: EN
    }
}

enum class PaymentStatus {
    PAID, PARTIAL, UNPAID;

    companion object {
        fun safeParse(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: UNPAID
    }
}

enum class OrderStatus {
    PENDING, PROCESSING, COMPLETED, CANCELLED;

    companion object {
        fun safeParse(raw: String?): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class AiTaskType {
    DESCRIPTION, TITLES, CAPTION, PROMO, INSIGHTS
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String) : AiUiState
    data class Success(val text: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

object Formatters {
    private val inrLocale = Locale("en", "IN")

    fun formatInr(amount: Double): String {
        val nf = NumberFormat.getCurrencyInstance(inrLocale)
        nf.maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
        return nf.format(amount)
    }

    fun formatDateTime(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "Just now"
        return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(date)
    }

    fun formatDate(millis: Long): String {
        return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(millis))
    }

    fun formatShortDay(millis: Long): String {
        return SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(millis))
    }
}
