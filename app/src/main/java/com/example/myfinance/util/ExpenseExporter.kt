package com.example.myfinance.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.myfinance.data.Category
import com.example.myfinance.data.Expense
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ExpenseExporter {

    fun generateCsv(expenses: List<Expense>, categories: List<Category>): String {
        val categoryMap = categories.associateBy { it.id }
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val sb = StringBuilder()

        // Header line
        sb.append("ID,Date,Merchant,Amount,Category,Account,Payment Mode,Transaction Type,Raw SMS,Tag,Status,Notes\n")

        for (expense in expenses) {
            val dateStr = dateFormat.format(Date(expense.date))
            val merchant = expense.merchantName ?: ""
            val amountStr = String.format(Locale.US, "%.2f", expense.amount)
            val categoryName = expense.categoryId?.let { categoryMap[it]?.name } ?: "Uncategorized"
            val account = expense.account
            val paymentMode = expense.paymentMode
            val transactionType = expense.transactionType
            val smsContent = expense.smsRawContent ?: ""
            val tag = expense.tag ?: ""
            val status = expense.status
            val notes = expense.notes ?: ""

            sb.append("${expense.id},")
                .append("${escapeCsv(dateStr)},")
                .append("${escapeCsv(merchant)},")
                .append("$amountStr,")
                .append("${escapeCsv(categoryName)},")
                .append("${escapeCsv(account)},")
                .append("${escapeCsv(paymentMode)},")
                .append("${escapeCsv(transactionType)},")
                .append("${escapeCsv(smsContent)},")
                .append("${escapeCsv(tag)},")
                .append("${escapeCsv(status)},")
                .append("${escapeCsv(notes)}\n")
        }

        return sb.toString()
    }

    fun exportToUri(
        context: Context,
        uri: Uri,
        expenses: List<Expense>,
        categories: List<Category>
    ): Boolean {
        return try {
            val csvContent = generateCsv(expenses, categories)
            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                outputStream.write(csvContent.toByteArray(Charsets.UTF_8))
            }
            Toast.makeText(context, "Exported expenses to file successfully!", Toast.LENGTH_LONG).show()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Failed to export CSV: ${e.message}", Toast.LENGTH_LONG).show()
            false
        }
    }

    fun shareCsvFile(
        context: Context,
        expenses: List<Expense>,
        categories: List<Category>
    ) {
        try {
            val csvContent = generateCsv(expenses, categories)
            val exportDir = File(context.cacheDir, "exports")
            if (!exportDir.exists()) {
                exportDir.mkdirs()
            }

            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val file = File(exportDir, "expenses_export_$timestamp.csv")
            file.writeText(csvContent)

            val contentUri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_SUBJECT, "MyFinance Expense History")
                putExtra(Intent.EXTRA_STREAM, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(shareIntent, "Share Expense CSV")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Error sharing CSV: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r")
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }
}
