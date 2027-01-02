package com.example.myfinance

import com.example.myfinance.data.Category
import com.example.myfinance.data.Expense
import com.example.myfinance.util.ExpenseExporter
import org.junit.Assert.assertEquals
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ExpenseExporterTest {

    @Test
    fun testEscapeCsv() {
        assertEquals("SimpleText", ExpenseExporter.escapeCsv("SimpleText"))
        assertEquals("\"Text, with comma\"", ExpenseExporter.escapeCsv("Text, with comma"))
        assertEquals("\"Text with \"\"quotes\"\"\"", ExpenseExporter.escapeCsv("Text with \"quotes\""))
        assertEquals("\"Text with\nnewline\"", ExpenseExporter.escapeCsv("Text with\nnewline"))
    }

    @Test
    fun testGenerateCsvContent() {
        val categories = listOf(
            Category(id = 1, name = "Food & Dining", color = 0xFFEF5350.toInt()),
            Category(id = 2, name = "Transport", color = 0xFF42A5F5.toInt())
        )

        val timestamp = 1700000000000L
        val expenses = listOf(
            Expense(
                id = 10,
                amount = 12.50,
                date = timestamp,
                account = "V-1234",
                merchantName = "Starbucks Coffee, Inc.",
                categoryId = 1,
                smsRawContent = "Paid ₹12.50 at Starbucks, Inc.",
                paymentMode = "CARD",
                transactionType = "EXPENSE",
                tag = "Work",
                status = "COMPLETED",
                notes = "Client coffee"
            ),
            Expense(
                id = 11,
                amount = 45.00,
                date = timestamp + 3600000L,
                account = "MC-5678",
                merchantName = "Uber",
                categoryId = 2,
                smsRawContent = null,
                paymentMode = "UPI",
                transactionType = "EXPENSE",
                status = "CANCELLED"
            )
        )

        val csv = ExpenseExporter.generateCsv(expenses, categories)
        val lines = csv.trim().split("\n")

        assertEquals(3, lines.size)
        assertEquals(
            "ID,Date,Merchant,Amount,Category,Account,Payment Mode,Transaction Type,Raw SMS,Tag,Status,Notes",
            lines[0]
        )

        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val expectedDate1 = dateFormat.format(Date(timestamp))
        val expectedDate2 = dateFormat.format(Date(timestamp + 3600000L))

        assertEquals(
            "10,$expectedDate1,\"Starbucks Coffee, Inc.\",12.50,Food & Dining,V-1234,CARD,EXPENSE,\"Paid ₹12.50 at Starbucks, Inc.\",Work,COMPLETED,Client coffee",
            lines[1]
        )
        assertEquals(
            "11,$expectedDate2,Uber,45.00,Transport,MC-5678,UPI,EXPENSE,,,CANCELLED,",
            lines[2]
        )
    }
}
