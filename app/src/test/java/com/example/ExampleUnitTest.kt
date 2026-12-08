package com.example

import com.example.data.AppLanguage
import com.example.data.Formatters
import com.example.data.Invoice
import com.example.data.InvoiceLineItem
import com.example.data.OrderStatus
import com.example.data.PaymentStatus
import com.example.data.Product
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun product_lowStockDetection_respectsThreshold() {
        val low = Product(name = "Mustard Oil", stockQuantity = 5L, lowStockThreshold = 5L)
        val healthy = Product(name = "Basmati Rice", stockQuantity = 12L, lowStockThreshold = 5L)
        assertTrue(low.hasLowStock())
        assertFalse(healthy.hasLowStock())
    }

    @Test
    fun invoice_balanceDue_and_terminalLocking() {
        val openPartial = Invoice(
            totalAmount = 1470.0,
            paidAmount = 1000.0,
            paymentStatus = PaymentStatus.PARTIAL.name,
            orderStatus = OrderStatus.PROCESSING.name,
            items = listOf(InvoiceLineItem(productName = "Item", quantity = 1L, unitPrice = 1400.0, lineTotal = 1400.0))
        )
        assertEquals(470.0, openPartial.balanceDue(), 0.01)
        assertFalse(openPartial.isLocked())

        val completedPaid = openPartial.copy(
            paidAmount = 1470.0,
            paymentStatus = PaymentStatus.PAID.name,
            orderStatus = OrderStatus.COMPLETED.name
        )
        assertEquals(0.0, completedPaid.balanceDue(), 0.01)
        assertTrue(completedPaid.isLocked())

        val cancelled = openPartial.copy(orderStatus = OrderStatus.CANCELLED.name)
        assertTrue(cancelled.isLocked())
    }

    @Test
    fun languageAndCurrencyFormatting_workCorrectly() {
        assertEquals(AppLanguage.HI, AppLanguage.fromCode("hi"))
        assertEquals(AppLanguage.EN, AppLanguage.fromCode("unknown"))
        val formatted = Formatters.formatInr(125000.0)
        assertTrue(formatted.contains("1,25,000") || formatted.contains("125,000"))
    }
}
