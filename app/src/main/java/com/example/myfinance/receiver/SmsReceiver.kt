package com.example.myfinance.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.example.myfinance.data.AppDatabase
import com.example.myfinance.data.Expense
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {

    private val scope = CoroutineScope(Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Telephony.Sms.Intents.SMS_RECEIVED_ACTION) {
            val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
            for (message in messages) {
                val messageBody = message.messageBody
                val sender = message.originatingAddress

                Log.d("SmsReceiver", "Received SMS from $sender: $messageBody")

                val expense = parseSmsToExpense(messageBody, sender, message.timestampMillis)

                if (expense != null) {
                    Log.d("SmsReceiver", "Parsed expense: $expense")
                    saveExpenseToDatabase(context, expense)
                }
            }
        }
    }

    fun parseSmsToExpense(messageBody: String, sender: String?, timestamp: Long): Expense? {
        val isCreditRegex = Regex("""(?i)\b(credited|salary|received|refund|cashback|deposited)\b""")
        val isExpenseRegex = Regex("""(?i)\b(debited|spent|paid|sent|withdrawn)\b""")

        val matchesCredit = isCreditRegex.containsMatchIn(messageBody)
        val matchesExpense = isExpenseRegex.containsMatchIn(messageBody)

        if (matchesCredit || matchesExpense) {
            val transactionType = if (matchesCredit && !matchesExpense) {
                "INCOME"
            } else if (matchesCredit && matchesExpense) {
                if (Regex("""(?i)\b(credited|salary|refund|cashback|deposited)\b""").containsMatchIn(messageBody)) "INCOME" else "EXPENSE"
            } else {
                "EXPENSE"
            }

            // Priority 1: Amount with explicit currency symbol (₹, Rs, INR, $)
            val currencyAmountRegex = Regex("""(?:Rs\.?|INR|\$|₹)\s*(\d+(?:,\d+)*(?:\.\d+)?)|\b(\d+(?:,\d+)*(?:\.\d+)?)\s*INR\b""", RegexOption.IGNORE_CASE)
            val currencyMatch = currencyAmountRegex.find(messageBody)

            val amountStr = if (currencyMatch != null) {
                currencyMatch.groupValues.drop(1).firstOrNull { it.isNotBlank() }?.replace(",", "")
            } else {
                // Priority 2: Standalone decimal number (e.g. 350.50)
                val fallbackAmountRegex = Regex("""\b(\d+(?:,\d+)*(\.\d+))\b""")
                fallbackAmountRegex.find(messageBody)?.groupValues?.get(1)?.replace(",", "")
            }

            val amount = amountStr?.toDoubleOrNull()
            if (amount != null) {
                val merchantRegex = Regex("""(?i)\b(?:at|to|from|by|info)\s+([A-Za-z0-9\s.&'-]+?)(?=\s+(?:on|using|via|ref|val|\.|$))""")
                val merchantMatch = merchantRegex.find(messageBody)
                var merchant = merchantMatch?.groupValues?.get(1)?.trim()

                if (merchant.isNullOrBlank() || merchant.equals("your", ignoreCase = true) || merchant.equals("your account", ignoreCase = true)) {
                    merchant = if (transactionType == "INCOME") {
                        val lower = messageBody.lowercase()
                        when {
                            lower.contains("salary") -> "Salary Credit"
                            lower.contains("refund") -> "Refund"
                            lower.contains("cashback") -> "Cashback"
                            else -> "Income Source"
                        }
                    } else {
                        "Unknown Merchant"
                    }
                }

                val account = sender ?: "Unknown Account"
                val paymentMode = detectPaymentMode(messageBody)

                return Expense(
                    amount = amount,
                    date = timestamp,
                    account = account,
                    merchantName = merchant,
                    categoryId = null,
                    smsRawContent = messageBody,
                    paymentMode = paymentMode,
                    transactionType = transactionType
                )
            }
        }
        return null
    }

    fun detectPaymentMode(messageBody: String): String {
        val lower = messageBody.lowercase()
        return when {
            lower.contains("upi") || lower.contains("vpa") || lower.contains("gpay") ||
                    lower.contains("google pay") || lower.contains("phonepe") ||
                    lower.contains("paytm") || lower.contains("bhim") -> "UPI"
            lower.contains("cash") || lower.contains("atm withdrawal") -> "CASH"
            lower.contains("card") || lower.contains("debit") || lower.contains("credit") ||
                    lower.contains("visa") || lower.contains("mastercard") || lower.contains("pos") -> "CARD"
            else -> "CARD"
        }
    }

    private fun autoCategorizeName(merchant: String, smsContent: String?, transactionType: String): String? {
        val lowerMerchant = merchant.lowercase()
        val lowerContent = (smsContent ?: "").lowercase()

        if (transactionType == "INCOME") {
            return when {
                lowerContent.contains("salary") || lowerMerchant.contains("salary") -> "Salary"
                lowerContent.contains("refund") || lowerMerchant.contains("refund") -> "Refund"
                lowerContent.contains("cashback") || lowerMerchant.contains("cashback") -> "Cashback"
                else -> "Income"
            }
        }

        return when {
            lowerMerchant.contains("uber") || lowerMerchant.contains("lyft") || lowerMerchant.contains("taxi") || lowerMerchant.contains("ola") -> "Transport"
            lowerMerchant.contains("starbucks") || lowerMerchant.contains("restaurant") || lowerMerchant.contains("mcdonalds") || lowerMerchant.contains("swiggy") || lowerMerchant.contains("zomato") -> "Food"
            lowerMerchant.contains("amazon") || lowerMerchant.contains("walmart") || lowerMerchant.contains("target") || lowerMerchant.contains("flipkart") -> "Shopping"
            else -> null
        }
    }

    private fun saveExpenseToDatabase(context: Context, expense: Expense) {
        scope.launch {
            try {
                val db = AppDatabase.getDatabase(context)

                var categoryId: Int? = null
                val categoryName = autoCategorizeName(
                    merchant = expense.merchantName ?: "",
                    smsContent = expense.smsRawContent,
                    transactionType = expense.transactionType
                )
                if (categoryName != null) {
                    val existingCategory = db.categoryDao().getCategoryByName(categoryName)
                    if (existingCategory != null) {
                        categoryId = existingCategory.id
                    } else {
                        val color = if (categoryName == "Salary" || categoryName == "Income") 0xFF4CAF50.toInt() else 0xFF78909C.toInt()
                        categoryId = db.categoryDao().insertCategory(
                            com.example.myfinance.data.Category(name = categoryName, color = color)
                        ).toInt()
                    }
                }

                val finalExpense = expense.copy(categoryId = categoryId)
                db.expenseDao().insertExpense(finalExpense)
                Log.d("SmsReceiver", "Expense saved to database successfully.")
            } catch (e: Exception) {
                Log.e("SmsReceiver", "Error saving expense to database", e)
            }
        }
    }
}
