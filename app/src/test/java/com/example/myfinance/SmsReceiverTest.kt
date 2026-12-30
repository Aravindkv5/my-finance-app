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
    fun testParseIciciUpiDebitedAndMerchantCreditedAsExpense() {
        val message = "ICICI Bank Acct XX717 debited for Rs 210.00 on 20-Dec-26; TEA SHOP credited. UPI:635412345678. To dispute call 1800."
        val expense = smsReceiver.parseSmsToExpense(message, "AX-ICICIT-S", 1700000000000L)

        assertNotNull(expense)
        assertEquals(210.00, expense?.amount ?: 0.0, 0.01)
        assertEquals("EXPENSE", expense?.transactionType)
        assertEquals("Tea Shop", expense?.merchantName)
        assertEquals("XX717", expense?.account)
        assertEquals("UPI", expense?.paymentMode)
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
        assertEquals("Rahul Sharma", expense?.merchantName)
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
        assertNull(
            smsReceiver.parseSmsToExpense(
                "Congratulations! Your personal loan of Rs.5,00,000 has been credited to your account.",
                "AD-HDFCBK",
                1700000000000L
            )
        )
        assertNull(
            smsReceiver.parseSmsToExpense(
                "Rs.15,000.00 debited for Loan EMI payment from A/c XX1234.",
                "AD-HDFCBK",
                1700000000000L
            )
        )
        // Exact Axis Bank promotional cashback ad reported from device
        assertNull(
            smsReceiver.parseSmsToExpense(
                "Dear Aravind, Earn 1%* cashback on educational fee payments of INR 25,000 or more, with your Airtel Axis Bank Credit Card. Know more https://Axbk.in/AXISMR/A7O5s4NxbJC . *T&C apply",
                "JX-AXISMR-P",
                1700000000000L
            )
        )
        // Any TRAI -P promotional sender must be ignored
        assertNull(
            smsReceiver.parseSmsToExpense(
                "Rs.500.00 credited to wallet if you order today!",
                "VK-OFFERS-P",
                1700000000000L
            )
        )
        // "cashback" must NOT be misclassified as CASH payment mode
        assertEquals(
            "CARD",
            smsReceiver.detectPaymentMode("Cashback of Rs.50.00 credited to your credit card.")
        )
        // Upcoming / pre-debit autopay reminders ("will be debited") must be ignored
        assertNull(
            smsReceiver.parseSmsToExpense(
                "ICICI Bank SAVINGS Account XX717 will be debited for Rs 51.00 on 22-Dec-26 towards Autopay for ZARIVAULT, Subscription for ONE97COM, Unique Mandate Number 4cebeab4a4510400e0638a1cbc0a6c17@ptsbi",
                "AX-ICICIT-S",
                1700000000000L
            )
        )
        // EMI posting intimations ("Last EMI for your ... purchase ... has been posted") must be ignored
        assertNull(
            smsReceiver.parseSmsToExpense(
                "Last EMI for your 6011 DMART THIRUVALLUR purchase of 2747.28 with your https://1crd.in/OneCrd/EMIDashBorad One Credit Card has been posted. View details: Federal Bank",
                "JK-FEDONE-S",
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

    @Test
    fun testMerchantExtractionIgnoresBankFromAndBoilerplate() {
        // Must NOT grab "HDFC Bank" from "from HDFC Bank"
        val hdfcUpi = smsReceiver.parseSmsToExpense(
            "Rs.450.00 debited from HDFC Bank A/c XX1234 to Zomato on 20-Dec-26. Not you? Call 1800 to block card.",
            "AD-HDFCBK",
            1700000000000L
        )
        assertEquals("Zomato", hdfcUpi?.merchantName)
        assertEquals("EXPENSE", hdfcUpi?.transactionType)

        // Must NOT grab "block card" or "dispute" as merchant
        val noMerchant = smsReceiver.parseSmsToExpense(
            "Rs.1,200.00 debited from your account XX5678 on 20-Dec-26. To block card call 1800.",
            "VM-BANK",
            1700000000000L
        )
        assertEquals("Unknown Merchant", noMerchant?.merchantName)

        // Income must strip "UPI/" channel prefix
        val income = smsReceiver.parseSmsToExpense(
            "Your A/c XX1234 is credited with Rs.2000.00 on 20-Dec-26 by UPI/John Doe.",
            "AD-HDFCBK",
            1700000000000L
        )
        assertEquals("INCOME", income?.transactionType)
        assertEquals("John Doe", income?.merchantName)

        // "Info:" merchant format
        val infoSms = smsReceiver.parseSmsToExpense(
            "INR 320.00 debited from A/c XX9999. Info: SWIGGY. Avl Bal Rs.5000.",
            "AX-AXISBK",
            1700000000000L
        )
        assertEquals("EXPENSE", infoSms?.transactionType)
        assertEquals("Swiggy", infoSms?.merchantName)
    }

    @Test
    fun testUniversalStoreExtractionAcrossBanksAndFormats() {
        val ts = 1700000000000L

        // Multi-line Axis/HDFC credit card SMS with standalone merchant line
        val axisMultiLine = smsReceiver.parseSmsToExpense(
            "Spent INR 450.00\nAxis Bank Card no. XX1234\n20-12-26 14:22:10\nSWIGGY BANGALORE\nAvl Limit: INR 50000",
            "AX-AXISBK-S",
            ts
        )
        assertNotNull(axisMultiLine)
        assertEquals(450.0, axisMultiLine?.amount ?: 0.0, 0.01)
        assertEquals("EXPENSE", axisMultiLine?.transactionType)
        assertEquals("Swiggy Bangalore", axisMultiLine?.merchantName)

        // ICICI card "on <DATE> on <STORE>" format
        val iciciCard = smsReceiver.parseSmsToExpense(
            "INR 1,299.00 spent using ICICI Bank Card XX4321 on 20-Dec-26 on AMAZON.IN. Avl Limit: INR 1,50,000.00",
            "AX-ICICIB-S",
            ts
        )
        assertNotNull(iciciCard)
        assertEquals(1299.0, iciciCard?.amount ?: 0.0, 0.01)
        assertEquals("Amazon.in", iciciCard?.merchantName)

        // Payment gateway prefix stripping & leading store code stripping
        val gatewaySms = smsReceiver.parseSmsToExpense(
            "Rs.680.00 spent on card XX2865 at RAZORPAY*SWIGGY on 20-12-26.",
            "VK-FEDBNK-S",
            ts
        )
        assertEquals("Swiggy", gatewaySms?.merchantName)

        val dmartSms = smsReceiver.parseSmsToExpense(
            "Rs.2,764.18 spent on card XXXX2865 at 6011 DMART THIRUVALLUR on 20-12-26.",
            "VK-FEDBNK-S",
            ts
        )
        assertEquals("Dmart Thiruvallur", dmartSms?.merchantName)

        // Human-readable VPA prettification
        val vpaSms = smsReceiver.parseSmsToExpense(
            "Sent Rs.200.00 from Kotak Bank AC X1234 to zomato.online@okaxis on 20-12-26. UPI Ref 123456789012.",
            "JM-KOTAKB-S",
            ts
        )
        assertEquals("Zomato Online", vpaSms?.merchantName)

        // Explicit "Merchant:" label
        val merchantLabelSms = smsReceiver.parseSmsToExpense(
            "Your card ending 5678 was charged \$19.99. Merchant: NETFLIX.COM. Date: 20/12/2026",
            "CHASE",
            ts
        )
        assertEquals(19.99, merchantLabelSms?.amount ?: 0.0, 0.01)
        assertEquals("EXPENSE", merchantLabelSms?.transactionType)
        assertEquals("Netflix.com", merchantLabelSms?.merchantName)
    }

    @Test
    fun testBoundAmountNeverPicksBalanceOrLimitAndRejectsNonTransactions() {
        val ts = 1700000000000L

        // Available limit BEFORE actual spend must pick 450, NOT 2,00,000!
        val limitFirst = smsReceiver.parseSmsToExpense(
            "Avl Limit: Rs.2,00,000.00. Dear Customer, Rs.450.00 spent on card XX1234 at Starbucks on 20-Dec-26.",
            "AD-HDFCBK-S",
            ts
        )
        assertNotNull(limitFirst)
        assertEquals(450.0, limitFirst?.amount ?: 0.0, 0.01)
        assertEquals("Starbucks", limitFirst?.merchantName)

        // Available balance BEFORE debit must pick 350, NOT 1,45,000!
        val balanceFirst = smsReceiver.parseSmsToExpense(
            "Avl Bal INR 1,45,000.00. A/c XX1234 debited for INR 350.00 on 20-Dec-26 paid to Uber.",
            "VM-HDFCBK-S",
            ts
        )
        assertNotNull(balanceFirst)
        assertEquals(350.0, balanceFirst?.amount ?: 0.0, 0.01)
        assertEquals("Uber", balanceFirst?.merchantName)

        // Credit-card bill repayment acknowledgements must be ignored (avoids double-counting card swipes)
        assertNull(
            smsReceiver.parseSmsToExpense(
                "Thank you for your payment of Rs.48,500.00 towards your HDFC Bank Credit Card XX1234.",
                "AD-HDFCBK-S",
                ts
            )
        )
        assertNull(
            smsReceiver.parseSmsToExpense(
                "Payment of Rs.25,000.00 received towards your Credit Card ending 4321.",
                "AX-ICICIB-S",
                ts
            )
        )

        // Statement / Total Amount Due alerts must be ignored
        assertNull(
            smsReceiver.parseSmsToExpense(
                "Your Credit Card statement is ready. Total Amount Due: Rs.52,000.00. Min Amount Due: Rs.2,600.00. Due date 05-Jan-27.",
                "AD-HDFCBK-S",
                ts
            )
        )

        // Personal mobile number sender must be ignored
        assertNull(
            smsReceiver.parseSmsToExpense(
                "I sent Rs.500 to you just now.",
                "+919876543210",
                ts
            )
        )

        // Word-boundary categorization: "Airtel Axis Bank Credit Card" must NOT force "Bills & Utilities"
        assertEquals(
            "Shopping",
            SmsTransactionParser.autoCategorizeName(
                "Dmart Thiruvallur",
                "Rs.2764.18 spent on Airtel Axis Bank Credit Card XX1234 at DMART THIRUVALLUR",
                "EXPENSE"
            )
        )
    }
}
