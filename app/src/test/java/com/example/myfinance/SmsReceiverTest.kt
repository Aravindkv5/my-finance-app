package com.example.myfinance

import com.example.myfinance.receiver.SmsReceiver
import com.example.myfinance.util.SmsTransactionParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
    fun testParseSentMoneyToPersonAsExpense() {
        val message = "Sent Rs.500.00 From HDFC Bank A/C *1234 To John Doe On 20/12/26. Ref 123456789."
        val expense = smsReceiver.parseSmsToExpense(message, "AD-HDFCBK", 1700000000000L)

        assertNotNull(expense)
        assertEquals(500.00, expense?.amount ?: 0.0, 0.01)
        assertEquals("EXPENSE", expense?.transactionType)
        assertEquals("John Doe", expense?.merchantName)
        assertEquals("*1234", expense?.account)
    }

    @Test
    fun testParseDebitedAndCreditedToRecipientAsExpense() {
        val message = "Rs 1000.00 debited from A/c XX1234 and credited to VPA john@okaxis (UPI Ref 123456)."
        val expense = smsReceiver.parseSmsToExpense(message, "VM-SBIUPI", 1700000000000L)

        assertNotNull(expense)
        assertEquals(1000.00, expense?.amount ?: 0.0, 0.01)
        assertEquals("EXPENSE", expense?.transactionType)
        assertEquals("UPI", expense?.paymentMode)
        assertEquals("XX1234", expense?.account)
    }

    @Test
    fun testParseSentWithReceiverReceivedAsExpense() {
        val message = "You have sent Rs.300 to Priya. Amount credited to recipient."
        val expense = smsReceiver.parseSmsToExpense(message, "VM-GPAY", 1700000000000L)

        assertNotNull(expense)
        assertEquals(300.00, expense?.amount ?: 0.0, 0.01)
        assertEquals("EXPENSE", expense?.transactionType)
        assertEquals("Priya", expense?.merchantName)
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

    @Test
    fun testParseSbiUpiDebitWithoutCurrencySymbol() {
        val message = "Dear UPI user A/C X1234 debited by 250.0 on date 20Dec26 trf to RAHUL SHARMA Refno 635412345678."
        val expense = smsReceiver.parseSmsToExpense(message, "AX-SBIUPI", 1700000000000L)

        assertNotNull(expense)
        assertEquals(250.0, expense?.amount ?: 0.0, 0.01)
        assertEquals("EXPENSE", expense?.transactionType)
        assertEquals("RAHUL SHARMA", expense?.merchantName)
        assertEquals("UPI", expense?.paymentMode)
        assertEquals("X1234", expense?.account)
    }

    @Test
    fun testIgnoreOtpFailedAndPromoMessages() {
        assertNull(
            smsReceiver.parseSmsToExpense(
                "123456 is your OTP for transaction of Rs.500.00 at Amazon. Do not share.",
                "AD-HDFCBK",
                1700000000000L
            )
        )
        assertNull(
            smsReceiver.parseSmsToExpense(
                "Your UPI transaction of Rs.500.00 to John has failed. Amount if debited will be refunded.",
                "VM-SBIUPI",
                1700000000000L
            )
        )
        assertNull(
            smsReceiver.parseSmsToExpense(
                "Get cashback up to Rs.500 on your next order! Apply now.",
                "AD-PROMO",
                1700000000000L
            )
        )
        assertNull(
            smsReceiver.parseSmsToExpense(
                "Avl Bal in A/c XX1234 is Rs.12,345.67.",
                "AD-HDFCBK",
                1700000000000L
            )
        )
    }

    @Test
    fun testAutoCategorization() {
        assertEquals("Food", SmsTransactionParser.autoCategorizeName("Swiggy", null, "EXPENSE"))
        assertEquals("Transport", SmsTransactionParser.autoCategorizeName("Uber", null, "EXPENSE"))
        assertEquals("Shopping", SmsTransactionParser.autoCategorizeName("Amazon", null, "EXPENSE"))
        assertEquals("Bills & Utilities", SmsTransactionParser.autoCategorizeName("BESCOM", "Electricity bill payment", "EXPENSE"))
        assertEquals("Salary", SmsTransactionParser.autoCategorizeName("Salary Credit", "Salary credited", "INCOME"))
        assertEquals("Refund", SmsTransactionParser.autoCategorizeName("Refund", "Refund of Rs 200", "INCOME"))
    }
}
