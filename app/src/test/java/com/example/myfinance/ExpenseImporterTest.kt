package com.example.myfinance

import com.example.myfinance.data.Category
import com.example.myfinance.data.Expense
import com.example.myfinance.util.ExpenseExporter
import com.example.myfinance.util.ExpenseImporter
import org.junit.Assert.assertEquals
import org.junit.Test

class ExpenseImporterTest {

    @Test
    fun testParseCsvContentWithHeader() {
        val csv = """
            ID,Date,Merchant,Amount,Category,Account,Payment Mode,Transaction Type,Raw SMS
            1,2023-11-15 10:00:00,"Starbucks, Inc.",150.50,Food,HDFC,UPI,EXPENSE,"Paid ₹150.50 via UPI"
            2,2023-11-15 11:30:00,Company Salary,50000.00,Salary,HDFC,CARD,INCOME,
        """.trimIndent()

        val records = ExpenseImporter.parseCsvContent(csv)
        assertEquals(2, records.size)

        val rec1 = records[0]
        assertEquals(150.50, rec1.amount, 0.01)
        assertEquals("Starbucks, Inc.", rec1.merchantName)
        assertEquals("Food", rec1.categoryName)
        assertEquals("HDFC", rec1.account)
        assertEquals("UPI", rec1.paymentMode)
        assertEquals("EXPENSE", rec1.transactionType)
        assertEquals("Paid ₹150.50 via UPI", rec1.smsRawContent)

        val rec2 = records[1]
        assertEquals(50000.00, rec2.amount, 0.01)
        assertEquals("Company Salary", rec2.merchantName)
        assertEquals("Salary", rec2.categoryName)
        assertEquals("HDFC", rec2.account)
        assertEquals("CARD", rec2.paymentMode)
        assertEquals("INCOME", rec2.transactionType)
    }

    @Test
    fun testRoundTripExportImport() {
        val categories = listOf(
            Category(id = 1, name = "Food & Dining", color = 0xFFEF5350.toInt()),
            Category(id = 2, name = "Salary", color = 0xFF4CAF50.toInt())
        )
        val timestamp = 1700000000000L
        val originalExpenses = listOf(
            Expense(
                id = 1,
                amount = 520.00,
                date = timestamp,
                account = "Paytm",
                merchantName = "Zomato",
                categoryId = 1,
                smsRawContent = "Paid ₹520.00 at Zomato",
                paymentMode = "UPI",
                transactionType = "EXPENSE"
            ),
            Expense(
                id = 2,
                amount = 50000.00,
                date = timestamp + 1000L,
                account = "HDFC",
                merchantName = "Acme Corp",
                categoryId = 2,
                smsRawContent = "Rs 50000 credited",
                paymentMode = "CARD",
                transactionType = "INCOME"
            )
        )

        val csv = ExpenseExporter.generateCsv(originalExpenses, categories)
        val imported = ExpenseImporter.parseCsvContent(csv)

        assertEquals(2, imported.size)
        val rec1 = imported[0]
        assertEquals(520.00, rec1.amount, 0.01)
        assertEquals("Zomato", rec1.merchantName)
        assertEquals("EXPENSE", rec1.transactionType)

        val rec2 = imported[1]
        assertEquals(50000.00, rec2.amount, 0.01)
        assertEquals("Acme Corp", rec2.merchantName)
        assertEquals("INCOME", rec2.transactionType)
    }

    @Test
    fun testRoundTripWithTagStatusNotesAndInvestment() {
        val categories = listOf(
            Category(id = 11, name = "Investment", color = 0xFF5C6BC0.toInt())
        )
        val original = listOf(
            Expense(
                id = 7,
                amount = 15000.0,
                date = 1700000000000L,
                account = "HDFC",
                merchantName = "Zerodha SIP",
                categoryId = 11,
                smsRawContent = "Debited Rs 15000 for Zerodha",
                paymentMode = "UPI",
                transactionType = Expense.TYPE_INVESTMENT,
                tag = "LongTerm",
                status = Expense.STATUS_COMPLETED,
                notes = "Nifty 50, monthly"
            ),
            Expense(
                id = 8,
                amount = 999.0,
                date = 1700005000000L,
                account = "Axis",
                merchantName = "Amazon",
                categoryId = null,
                smsRawContent = null,
                paymentMode = "CARD",
                transactionType = Expense.TYPE_EXPENSE,
                tag = null,
                status = Expense.STATUS_REFUNDED,
                notes = "Order cancelled"
            )
        )

        val csv = ExpenseExporter.generateCsv(original, categories)
        val imported = ExpenseImporter.parseCsvContent(csv)

        assertEquals(2, imported.size)
        assertEquals("INVESTMENT", imported[0].transactionType)
        assertEquals("LongTerm", imported[0].tag)
        assertEquals("COMPLETED", imported[0].status)
        assertEquals("Nifty 50, monthly", imported[0].notes)

        assertEquals("EXPENSE", imported[1].transactionType)
        assertEquals(null, imported[1].tag)
        assertEquals("REFUNDED", imported[1].status)
        assertEquals("Order cancelled", imported[1].notes)
    }

    @Test
    fun testLegacyCsvWithoutOptionalColumnsDefaultsSafely() {
        val csv = """
            ID,Date,Merchant,Amount,Category,Account,Payment Mode,Transaction Type,Raw SMS
            1,2023-11-15 10:00:00,Swiggy,320.00,Food,ICICI,UPI,EXPENSE,"Paid 320"
        """.trimIndent()

        val imported = ExpenseImporter.parseCsvContent(csv)
        assertEquals(1, imported.size)
        assertEquals(null, imported[0].tag)
        assertEquals("COMPLETED", imported[0].status)
        assertEquals(null, imported[0].notes)
    }
}
