package com.example.myfinance.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.example.myfinance.data.AppDatabase
import com.example.myfinance.data.Category
import com.example.myfinance.data.Expense
import com.example.myfinance.util.SmsTransactionParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        // Concatenate multipart SMS segments from the same sender
        val groupedBySender = messages.groupBy { it.originatingAddress ?: "Unknown Account" }
        val parsedExpenses = groupedBySender.mapNotNull { (sender, parts) ->
            val fullBody = parts.joinToString(separator = "") { it.messageBody ?: "" }
            val timestamp = parts.minOf { it.timestampMillis }
            Log.d(TAG, "Received SMS from $sender: $fullBody")
            parseSmsToExpense(fullBody, sender, timestamp)
        }

        if (parsedExpenses.isEmpty()) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                saveExpensesToDatabase(context, parsedExpenses)
            } finally {
                pendingResult.finish()
            }
        }
    }

    fun parseSmsToExpense(messageBody: String, sender: String?, timestamp: Long): Expense? {
        return SmsTransactionParser.parse(messageBody, sender, timestamp)
    }

    fun detectPaymentMode(messageBody: String): String {
        return SmsTransactionParser.detectPaymentMode(messageBody)
    }

    private suspend fun saveExpensesToDatabase(context: Context, expenses: List<Expense>) {
        try {
            val db = AppDatabase.getDatabase(context)
            val expenseDao = db.expenseDao()
            val categoryDao = db.categoryDao()

            for (expense in expenses) {
                val rawContent = expense.smsRawContent
                if (!rawContent.isNullOrBlank() && com.example.myfinance.util.IgnoredSmsStore.isIgnored(context, rawContent)) {
                    Log.d(TAG, "Skipping ignored non-transaction SMS")
                    continue
                }
                if (!rawContent.isNullOrBlank() && expenseDao.existsBySms(rawContent, expense.date)) {
                    Log.d(TAG, "Skipping duplicate SMS transaction")
                    continue
                }

                var categoryId: Int? = null
                val categoryName = SmsTransactionParser.autoCategorizeName(
                    merchant = expense.merchantName ?: "",
                    smsContent = rawContent,
                    transactionType = expense.transactionType
                )
                if (categoryName != null) {
                    val existingCategory = categoryDao.getCategoryByName(categoryName)
                    categoryId = existingCategory?.id ?: categoryDao.insertCategory(
                        Category(
                            name = categoryName,
                            color = SmsTransactionParser.defaultCategoryColor(categoryName)
                        )
                    ).toInt()
                }

                val repository = com.example.myfinance.data.ExpenseRepository(expenseDao, categoryDao)
                val enriched = repository.applyLearnedMerchantDefaults(expense, categoryId)
                expenseDao.insertExpense(enriched)
                Log.d(TAG, "Saved SMS transaction: ${enriched.transactionType} ${enriched.amount} - ${enriched.merchantName} (tag=${enriched.tag})")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error saving SMS expense(s) to database", e)
        }
    }

    companion object {
        private const val TAG = "SmsReceiver"
    }
}
