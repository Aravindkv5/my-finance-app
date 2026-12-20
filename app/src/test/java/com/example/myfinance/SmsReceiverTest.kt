package com.example.myfinance

import com.example.myfinance.receiver.SmsReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class SmsReceiverTest {

    private val smsReceiver = SmsReceiver()

    @Test
    fun testDetectPaymentMode() {
        assertEquals("UPI", smsReceiver.detectPaymentMode("Paid Rs. 500 via UPI to Merchant"))
        assertEquals("UPI", smsReceiver.detectPaymentMode("Spent ₹200 using GPay"))
        assertEquals("UPI", smsReceiver.detectPaymentMode("Transferred to VPA xyz@okicici"))
        assertEquals("CASH", smsReceiver.detectPaymentMode("Cash payment of ₹300"))
        assertEquals("CASH", smsReceiver.detectPaymentMode("ATM withdrawal of Rs 1000"))
        assertEquals("CARD", smsReceiver.detectPaymentMode("Debited Rs. 450 using HDFC Credit Card"))
    }

    @Test
    fun testParseSmsToExpenseWithRupees() {
        val message = "Your account V-1234 was debited ₹350.50 at Starbucks on 10/24."
        val timestamp = 1700000000000L
        val expense = smsReceiver.parseSmsToExpense(message, "V-1234", timestamp)

        assertNotNull(expense)
        assertEquals(350.50, expense?.amount ?: 0.0, 0.01)
        assertEquals("Starbucks", expense?.merchantName)
        assertEquals("V-1234", expense?.account)
        assertEquals("CARD", expense?.paymentMode)
        assertEquals("EXPENSE", expense?.transactionType)
    }

    @Test
    fun testParseCreditSmsToIncome() {
        val message = "Rs 50000.00 credited to account HDFC-01 on 01-Jan-25 for Salary."
        val timestamp = 1700000000000L
        val expense = smsReceiver.parseSmsToExpense(message, "HDFC-01", timestamp)

        assertNotNull(expense)
        assertEquals(50000.00, expense?.amount ?: 0.0, 0.01)
        assertEquals("HDFC-01", expense?.account)
        assertEquals("INCOME", expense?.transactionType)
    }

    @Test
    fun testParseRefundSmsToIncome() {
        val message = "Refund of ₹250.00 received in your account V-1234."
        val timestamp = 1700000000000L
        val expense = smsReceiver.parseSmsToExpense(message, "V-1234", timestamp)

        assertNotNull(expense)
        assertEquals(250.00, expense?.amount ?: 0.0, 0.01)
        assertEquals("INCOME", expense?.transactionType)
    }
}
