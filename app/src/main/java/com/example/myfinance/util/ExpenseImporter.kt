package com.example.myfinance.util

import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale

data class ImportedExpenseRecord(
    val amount: Double,
    val date: Long,
    val merchantName: String,
    val categoryName: String,
    val account: String,
    val paymentMode: String,
    val transactionType: String = "EXPENSE",
    val smsRawContent: String?,
    val tag: String? = null,
    val status: String = "COMPLETED",
    val notes: String? = null
)

object ExpenseImporter {

    fun parseCsvContent(csvContent: String): List<ImportedExpenseRecord> {
        val lines = csvContent.lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()

        val headerTokens = parseCsvLine(lines.first()).map { it.trim().lowercase() }
        val hasHeader = headerTokens.any { it.contains("amount") || it.contains("merchant") }

        val dateIdx = headerTokens.indexOfFirst { it.contains("date") }.takeIf { it >= 0 } ?: 1
        val merchantIdx = headerTokens.indexOfFirst { it.contains("merchant") }.takeIf { it >= 0 } ?: 2
        val amountIdx = headerTokens.indexOfFirst { it.contains("amount") }.takeIf { it >= 0 } ?: 3
        val categoryIdx = headerTokens.indexOfFirst { it.contains("category") }.takeIf { it >= 0 } ?: 4
        val accountIdx = headerTokens.indexOfFirst { it.contains("account") }.takeIf { it >= 0 } ?: 5
        val paymentModeIdx = headerTokens.indexOfFirst { it.contains("payment mode") || it.contains("paymentmode") || it.contains("mode") }.takeIf { it >= 0 } ?: 6
        val transactionTypeIdx = headerTokens.indexOfFirst { it.contains("transaction type") || it.contains("transactiontype") || it.contains("type") }.takeIf { it >= 0 } ?: 7
        val smsIdx = headerTokens.indexOfFirst { it.contains("sms") || it.contains("raw") }.takeIf { it >= 0 } ?: 8
        val tagIdx = if (hasHeader) headerTokens.indexOfFirst { it == "tag" || it == "tags" }.takeIf { it >= 0 } else null
        val statusIdx = if (hasHeader) headerTokens.indexOfFirst { it == "status" }.takeIf { it >= 0 } else null
        val notesIdx = if (hasHeader) headerTokens.indexOfFirst { it == "notes" || it == "note" }.takeIf { it >= 0 } else null

        val dataLines = if (hasHeader) lines.drop(1) else lines
        val records = mutableListOf<ImportedExpenseRecord>()

        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val shortDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        for (line in dataLines) {
            val tokens = parseCsvLine(line)
            if (tokens.isEmpty()) continue

            val amountStr = tokens.getOrNull(amountIdx)?.trim()?.replace("$", "")?.replace("₹", "")?.replace(",", "")
            val amount = amountStr?.toDoubleOrNull() ?: continue

            val rawDateStr = tokens.getOrNull(dateIdx)?.trim() ?: ""
            val parsedDate = try {
                rawDateStr.toLongOrNull()
                    ?: dateFormat.parse(rawDateStr)?.time
                    ?: shortDateFormat.parse(rawDateStr)?.time
                    ?: System.currentTimeMillis()
            } catch (_: Exception) {
                System.currentTimeMillis()
            }

            val merchant = tokens.getOrNull(merchantIdx)?.trim()?.takeIf { it.isNotBlank() } ?: "Imported Expense"
            val categoryName = tokens.getOrNull(categoryIdx)?.trim()?.takeIf { it.isNotBlank() } ?: "General"
            val account = tokens.getOrNull(accountIdx)?.trim()?.takeIf { it.isNotBlank() } ?: "Imported"
            val rawPaymentMode = tokens.getOrNull(paymentModeIdx)?.trim()?.uppercase() ?: "CARD"
            val paymentMode = when (rawPaymentMode) {
                "UPI" -> "UPI"
                "CASH" -> "CASH"
                else -> "CARD"
            }
            val rawType = tokens.getOrNull(transactionTypeIdx)?.trim()?.uppercase() ?: "EXPENSE"
            val transactionType = when (rawType) {
                "INCOME" -> "INCOME"
                "INVESTMENT" -> "INVESTMENT"
                "TRANSFER" -> "TRANSFER"
                else -> "EXPENSE"
            }
            val smsContent = tokens.getOrNull(smsIdx)?.trim()?.takeIf { it.isNotBlank() }
            val tag = tagIdx?.let { tokens.getOrNull(it)?.trim()?.takeIf { v -> v.isNotBlank() } }
            val rawStatus = statusIdx?.let { tokens.getOrNull(it)?.trim()?.uppercase() } ?: "COMPLETED"
            val status = when (rawStatus) {
                "CANCELLED" -> "CANCELLED"
                "REFUNDED" -> "REFUNDED"
                else -> "COMPLETED"
            }
            val notes = notesIdx?.let { tokens.getOrNull(it)?.trim()?.takeIf { v -> v.isNotBlank() } }

            records.add(
                ImportedExpenseRecord(
                    amount = amount,
                    date = parsedDate,
                    merchantName = merchant,
                    categoryName = categoryName,
                    account = account,
                    paymentMode = paymentMode,
                    transactionType = transactionType,
                    smsRawContent = smsContent,
                    tag = tag,
                    status = status,
                    notes = notes
                )
            )
        }

        return records
    }

    fun parseInputStream(inputStream: InputStream): List<ImportedExpenseRecord> {
        val content = inputStream.bufferedReader().use { it.readText() }
        return parseCsvContent(content)
    }

    fun parseCsvLine(line: String): List<String> {
        val tokens = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (c == '"') {
                if (inQuotes && (i + 1 < line.length) && (line[i + 1] == '"')) {
                    sb.append('"')
                    i++
                } else {
                    inQuotes = !inQuotes
                }
            } else if (c == ',' && !inQuotes) {
                tokens.add(sb.toString())
                sb.clear()
            } else {
                sb.append(c)
            }
            i++
        }
        tokens.add(sb.toString())
        return tokens
    }
}
