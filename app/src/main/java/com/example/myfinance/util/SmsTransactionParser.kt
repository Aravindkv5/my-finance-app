package com.example.myfinance.util

import com.example.myfinance.data.Expense

object SmsTransactionParser {

    // Messages matching these patterns are never completed financial transactions
    private val ignoredMessageRegex = Regex(
        """(?i)\b(otp|one[\s-]?time[\s-]?password|verification\s+code|do\s+not\s+share|is\s+declined|was\s+declined|has\s+failed|txns?\s+failed|transaction\s+failed|payment\s+failed|unsuccessful|pre[\s-]?approved|apply\s+now|loan\s+offer|up\s+to\s+(?:rs\.?|inr|₹|\$))\b"""
    )

    // Strong expense/outflow patterns (including bank transfer messages that also mention "credited to <recipient>")
    private val debitAndCreditedToRecipientRegex = Regex(
        """(?i)\b(debited|sent|paid|transferred|trf|withdrawn|deducted)\b.*\b(credited\s+to\s+(?!your\b|a/c\b|ac\b|account\b|acct\b)|recipient\s+(?:has\s+)?(?:received|credited)|receiver\s+(?:has\s+)?(?:received|credited))"""
    )

    // Generic expense vs income keyword matchers
    private val expenseKeywordRegex = Regex(
        """(?i)\b(debited|debit|spent|paid|sent|withdrawn|transferred|trf\s+to|purchase\s+of|purchased|deducted|charged|dr\.?)\b"""
    )

    private val incomeKeywordRegex = Regex(
        """(?i)\b(credited|salary|received|refund|refunded|cashback|deposited|cr\.?)\b"""
    )

    // Explicit user-account credit patterns (only matches when money enters the user's own account)
    private val userAccountCreditRegex = Regex(
        """(?i)\b(credited\s+to\s+(?:your|a/c|ac|account|acct|xx|x\*|\*)|has\s+been\s+credited|is\s+credited|was\s+credited|received\s+(?:in\s+your|rs\.?|inr|₹|\$)|you\s+(?:have\s+)?received|refund\s+of|refund\s+credited|cashback\s+of|cashback\s+credited|salary\s+of|salary\s+credited|deposited\s+(?:in|into|to)\s+your)\b"""
    )

    private val currencyAmountRegex = Regex(
        """(?:Rs\.?|INR|\$|₹)\s*(\d+(?:,\d+)*(?:\.\d{1,2})?)|\b(\d+(?:,\d+)*(?:\.\d{1,2})?)\s*(?:INR|Rs\.?)\b""",
        RegexOption.IGNORE_CASE
    )

    // Matches phrases like "debited by 250.0" or "paid 500 to" when currency symbol is omitted
    private val contextualAmountRegex = Regex(
        """(?i)\b(?:debited|credited|sent|paid|spent|received|withdrawn|transferred)\s+(?:by|for|of)?\s*(\d+(?:,\d+)*(?:\.\d{1,2})?)\b"""
    )

    private val fallbackDecimalAmountRegex = Regex("""\b(\d+(?:,\d+)*\.\d{1,2})\b""")

    private val accountRegex = Regex(
        """(?i)(?:a/c|acct?|account|card)\s*(?:no\.?|number|ending|with)?\s*[:\s]*([xX*]*\d{3,6})\b"""
    )

    private val merchantRegex = Regex(
        """(?i)\b(?:trf\s+to|transferred\s+to|paid\s+to|sent\s+.*?\bto|credited\s+to|at|to|towards|from|by|info:?)\s+(?:vpa\s+)?([A-Za-z0-9@._&'\-\s]+?)(?=\s+(?:on|using|via|ref\.?|refno|upi|avl|avbl|bal|balance|date|if\s+not|not\s+u|for\s+more|call|through)\b|[.,;()\[\]]|$)"""
    )

    private val noiseMerchants = setOf(
        "your",
        "your account",
        "your a/c",
        "your ac",
        "a/c",
        "ac",
        "account",
        "acct",
        "upi",
        "bank",
        "date",
        "rs",
        "inr",
        "merchant"
    )

    fun parse(messageBody: String, sender: String?, timestamp: Long): Expense? {
        if (messageBody.isBlank()) return null

        // Ignore OTPs, failed/declined notices, and promo spam
        if (ignoredMessageRegex.containsMatchIn(messageBody)) {
            return null
        }

        val expenseMatch = expenseKeywordRegex.find(messageBody)
        val incomeMatch = incomeKeywordRegex.find(messageBody)

        if (expenseMatch == null && incomeMatch == null) {
            return null
        }

        val transactionType = classifyTransactionType(
            messageBody = messageBody,
            expenseMatch = expenseMatch,
            incomeMatch = incomeMatch
        )

        val amount = extractAmount(messageBody) ?: return null
        if (amount <= 0.0) return null

        val account = extractAccount(messageBody) ?: sender?.takeIf { it.isNotBlank() } ?: "Unknown Account"
        val merchant = extractMerchant(messageBody, transactionType)
        val paymentMode = detectPaymentMode(messageBody)

        return Expense(
            amount = amount,
            date = timestamp,
            account = account,
            merchantName = merchant,
            categoryId = null,
            smsRawContent = messageBody.trim(),
            paymentMode = paymentMode,
            transactionType = transactionType
        )
    }

    internal fun classifyTransactionType(
        messageBody: String,
        expenseMatch: MatchResult?,
        incomeMatch: MatchResult?
    ): String {
        val hasExpense = expenseMatch != null
        val hasIncome = incomeMatch != null

        return when {
            hasExpense && !hasIncome -> "EXPENSE"
            hasIncome && !hasExpense -> "INCOME"
            hasExpense && hasIncome -> {
                // Case 1: "debited from A/c ... and credited to <recipient>" or "sent ... receiver received"
                if (debitAndCreditedToRecipientRegex.containsMatchIn(messageBody)) {
                    return "EXPENSE"
                }

                val hasSentOrPaid = Regex("""(?i)\b(sent|paid|spent|withdrawn|purchased|purchase\s+of|debited\s+from|debited\s+by|debited\s+for|transferred\s+to|trf\s+to)\b""")
                    .containsMatchIn(messageBody)
                val hasUserCredit = userAccountCreditRegex.containsMatchIn(messageBody)

                // If both appear, whichever action appears first usually describes the user's own account
                if (hasSentOrPaid && !hasUserCredit) {
                    "EXPENSE"
                } else if (hasUserCredit && !hasSentOrPaid) {
                    "INCOME"
                } else if (expenseMatch.range.first < incomeMatch.range.first) {
                    "EXPENSE"
                } else {
                    "INCOME"
                }
            }
            else -> "EXPENSE"
        }
    }

    private fun extractAmount(messageBody: String): Double? {
        // Priority 1: Explicit currency symbol (Rs, INR, $, ₹)
        val currencyMatch = currencyAmountRegex.find(messageBody)
        if (currencyMatch != null) {
            val value = currencyMatch.groupValues.drop(1).firstOrNull { it.isNotBlank() }?.replace(",", "")
            value?.toDoubleOrNull()?.let { return it }
        }

        // Priority 2: Amount directly following a transaction verb (e.g. "debited by 250.0")
        val contextualMatch = contextualAmountRegex.find(messageBody)
        if (contextualMatch != null) {
            val value = contextualMatch.groupValues[1].replace(",", "")
            value.toDoubleOrNull()?.let { return it }
        }

        // Priority 3: Standalone decimal number (e.g. 350.50)
        val fallbackMatch = fallbackDecimalAmountRegex.find(messageBody)
        return fallbackMatch?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()
    }

    private fun extractAccount(messageBody: String): String? {
        val match = accountRegex.find(messageBody) ?: return null
        val raw = match.groupValues[1].trim()
        return if (raw.isNotBlank()) raw.uppercase() else null
    }

    private fun extractMerchant(messageBody: String, transactionType: String): String {
        val candidates = merchantRegex.findAll(messageBody)
            .map { it.groupValues[1].trim().trimEnd('-', ':', '.', ',') }
            .filter { candidate ->
                candidate.isNotBlank() &&
                    candidate.length >= 2 &&
                    !candidate.all { it.isDigit() || it == '.' || it == ',' } &&
                    !noiseMerchants.contains(candidate.lowercase()) &&
                    !candidate.lowercase().startsWith("your ") &&
                    !candidate.lowercase().startsWith("a/c ") &&
                    !candidate.lowercase().startsWith("ac ") &&
                    !candidate.lowercase().startsWith("account ")
            }

        val bestCandidate = candidates.firstOrNull()
        if (!bestCandidate.isNullOrBlank()) {
            return bestCandidate
        }

        return if (transactionType == "INCOME") {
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

    fun detectPaymentMode(messageBody: String): String {
        val lower = messageBody.lowercase()
        return when {
            lower.contains("upi") || lower.contains("vpa") || lower.contains("gpay") ||
                lower.contains("google pay") || lower.contains("phonepe") ||
                lower.contains("paytm") || lower.contains("bhim") ||
                lower.contains("@ok") || lower.contains("@ybl") ||
                lower.contains("@ibl") || lower.contains("@paytm") -> "UPI"
            lower.contains("cash") || lower.contains("atm withdrawal") || lower.contains("withdrawn from atm") -> "CASH"
            lower.contains("card") || lower.contains("debit") || lower.contains("credit") ||
                lower.contains("visa") || lower.contains("mastercard") || lower.contains("pos") ||
                lower.contains("rupay") -> "CARD"
            else -> "CARD"
        }
    }

    fun autoCategorizeName(merchant: String, smsContent: String?, transactionType: String): String? {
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
            listOf("uber", "lyft", "taxi", "ola", "rapido", "metro", "irctc", "petrol", "fuel", "shell", "hpcl", "bpcl")
                .any { lowerMerchant.contains(it) || lowerContent.contains(it) } -> "Transport"
            listOf("starbucks", "restaurant", "mcdonald", "swiggy", "zomato", "dominos", "kfc", "burger", "cafe", "coffee", "chai", "blinkit", "zepto", "instamart")
                .any { lowerMerchant.contains(it) } -> "Food"
            listOf("amazon", "walmart", "target", "flipkart", "myntra", "ajio", "meesho", "nykaa", "reliance")
                .any { lowerMerchant.contains(it) } -> "Shopping"
            listOf("electric", "electricity", "water bill", "gas bill", "broadband", "airtel", "jio", "vi ", "recharge", "bill payment", "utility", "bescom", "tata power")
                .any { lowerMerchant.contains(it) || lowerContent.contains(it) } -> "Bills & Utilities"
            listOf("netflix", "spotify", "hotstar", "prime video", "bookmyshow", "pvr", "inox", "amc", "cinema", "movie")
                .any { lowerMerchant.contains(it) || lowerContent.contains(it) } -> "Entertainment"
            else -> null
        }
    }

    fun defaultCategoryColor(categoryName: String): Int {
        return when (categoryName) {
            "Food" -> 0xFFEF5350.toInt()
            "Transport" -> 0xFF42A5F5.toInt()
            "Shopping" -> 0xFFAB47BC.toInt()
            "Bills & Utilities" -> 0xFFFFA726.toInt()
            "Entertainment" -> 0xFF26A69A.toInt()
            "Salary" -> 0xFF4CAF50.toInt()
            "Income", "Refund", "Cashback" -> 0xFF66BB6A.toInt()
            else -> 0xFF78909C.toInt()
        }
    }
}
