package com.example.myfinance.data

import com.example.myfinance.util.SmsTransactionParser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class ExpenseRepository(
    private val expenseDao: ExpenseDao,
    private val categoryDao: CategoryDao
) {
    val allExpenses: Flow<List<Expense>> = expenseDao.getAllExpenses()
    val allCategories: Flow<List<Category>> = categoryDao.getAllCategories()

    fun getExpensesByCategory(categoryId: Int): Flow<List<Expense>> {
        return expenseDao.getExpensesByCategory(categoryId)
    }

    suspend fun getExpenseById(id: Int): Expense? {
        return expenseDao.getExpenseById(id)
    }

    suspend fun insertExpense(expense: Expense): Long {
        return expenseDao.insertExpense(expense)
    }

    suspend fun updateExpense(expense: Expense) {
        expenseDao.updateExpense(expense)
    }

    suspend fun deleteExpense(expense: Expense) {
        expenseDao.deleteExpense(expense)
    }

    suspend fun insertCategory(category: Category): Long {
        return categoryDao.insertCategory(category)
    }

    suspend fun insertExpenses(expenses: List<Expense>) {
        expenseDao.insertExpenses(expenses)
    }

    suspend fun existsBySms(smsRawContent: String, date: Long): Boolean {
        return expenseDao.existsBySms(smsRawContent, date)
    }

    suspend fun updateCategoryForMerchant(merchantName: String, categoryId: Int?): Int {
        return expenseDao.updateCategoryForMerchant(merchantName, categoryId)
    }

    suspend fun updateTagForMerchant(merchantName: String, tag: String?): Int {
        return expenseDao.updateTagForMerchant(merchantName, tag)
    }

    suspend fun countOtherByMerchant(merchantName: String, excludeId: Int): Int {
        return expenseDao.countOtherByMerchant(merchantName, excludeId)
    }

    suspend fun renameTagEverywhere(oldTag: String, newTag: String?): Int {
        return expenseDao.renameTagEverywhere(oldTag, newTag)
    }

    suspend fun updateMerchantNameForAll(oldMerchant: String, newMerchant: String): Int {
        return expenseDao.updateMerchantNameForAll(oldMerchant, newMerchant)
    }

    suspend fun updateTypeForMerchant(merchantName: String, transactionType: String): Int {
        return expenseDao.updateTypeForMerchant(merchantName, transactionType)
    }

    /**
     * Automatically inherits the user's preferred transactionType, categoryId, and tag from
     * their most recent completed transaction for the same merchant (e.g., Zarivault ->
     * INVESTMENT / Investment / DigiGold). Genuine Refund/Salary/Cashback credits are skipped
     * so they are never accidentally turned back into expenses.
     */
    suspend fun applyLearnedMerchantDefaults(parsed: Expense, autoCategoryId: Int?): Expense {
        val merchant = parsed.merchantName?.trim() ?: return parsed.copy(categoryId = autoCategoryId)
        if (merchant.isBlank() || SmsTransactionParser.isGenericMerchant(merchant)) {
            return parsed.copy(categoryId = autoCategoryId)
        }
        val autoCatName = SmsTransactionParser.autoCategorizeName(
            merchant = merchant,
            smsContent = parsed.smsRawContent,
            transactionType = parsed.transactionType
        )
        val isSpecialIncomeCredit = parsed.transactionType == Expense.TYPE_INCOME &&
            autoCatName in setOf("Refund", "Salary", "Cashback")
        if (isSpecialIncomeCredit) {
            return parsed.copy(categoryId = autoCategoryId)
        }

        val previous = expenseDao.getLatestRuleExampleForMerchant(merchant)
            ?: return parsed.copy(categoryId = autoCategoryId)

        return parsed.copy(
            transactionType = previous.transactionType,
            categoryId = previous.categoryId ?: autoCategoryId,
            tag = previous.tag
        )
    }

    suspend fun updateCategory(category: Category) {
        categoryDao.updateCategory(category)
    }

    suspend fun deleteCategory(category: Category) {
        categoryDao.deleteCategory(category)
    }

    suspend fun getCategoryByName(name: String): Category? {
        return categoryDao.getCategoryByName(name)
    }

    suspend fun seedSampleDataIfEmpty() {
        // Seed default categories if none exist
        val defaultCategories = listOf(
            Category(id = 1, name = "Food", color = 0xFFEF5350.toInt()),
            Category(id = 2, name = "Transport", color = 0xFF42A5F5.toInt()),
            Category(id = 3, name = "Shopping", color = 0xFFAB47BC.toInt()),
            Category(id = 4, name = "Bills & Utilities", color = 0xFFFFA726.toInt()),
            Category(id = 5, name = "Entertainment", color = 0xFF26A69A.toInt()),
            Category(id = 6, name = "General", color = 0xFF78909C.toInt()),
            Category(id = 7, name = "Salary", color = 0xFF4CAF50.toInt()),
            Category(id = 8, name = "Income", color = 0xFF66BB6A.toInt()),
            Category(id = 9, name = "Refund", color = 0xFF26C6DA.toInt()),
            Category(id = 10, name = "Cashback", color = 0xFF81C784.toInt()),
            Category(id = 11, name = "Investment", color = 0xFF5C6BC0.toInt()),
            Category(id = 12, name = "ATM Withdrawal", color = 0xFF546E7A.toInt())
        )

        for (cat in defaultCategories) {
            val existingById = categoryDao.getCategoryById(cat.id)
            val existingByName = categoryDao.getCategoryByName(cat.name)
            if (existingById == null && existingByName == null) {
                categoryDao.insertCategory(cat)
            }
        }
    }

    /**
     * Removes only the exact hardcoded sample/demo transactions inserted by older versions
     * of the app, leaving all real SMS and manually added transactions untouched.
     */
    suspend fun removeLegacySampleExpenses(): Int {
        return expenseDao.deleteByRawContents(LEGACY_SAMPLE_SMS_CONTENTS)
    }

    /**
     * Removes any previously imported SMS transactions mentioning loans,
     * leaving manually added transactions untouched.
     */
    suspend fun removeLoanSmsExpenses(): Int {
        val loanExpenses = expenseDao.getAllExpenses().first().filter { expense ->
            val raw = expense.smsRawContent
            !raw.isNullOrBlank() &&
                !raw.startsWith("Manually added:") &&
                (SmsTransactionParser.isLoanMessage(raw) || SmsTransactionParser.isLoanMessage(expense.merchantName))
        }
        for (expense in loanExpenses) {
            expenseDao.deleteExpense(expense)
        }
        return loanExpenses.size
    }

    /**
     * Re-parses existing SMS-sourced transactions with the latest parser so rows
     * imported by older app versions are corrected automatically without wiping user data:
     *  - Deletes non-transactional rows (ads, loans, OTPs, failed, limits, bill dues,
     *    pre-debit reminders, EMI intimations, credit-card bill repayments).
     *  - Updates amount, transactionType, account, merchantName, paymentMode, and smsSender.
     *  - Refreshes categoryId when the transaction type or merchant changed (or was uncategorized).
     */
    suspend fun reparseExistingSmsTransactions(): Int {
        val existing = expenseDao.getAllExpenses().first()
        val categoryCache = mutableMapOf<String, Int>()
        var updatedCount = 0

        for (expense in existing) {
            val raw = expense.smsRawContent ?: continue
            if (raw.isBlank() || raw.startsWith("Manually added:")) continue

            val senderHint = expense.smsSender ?: expense.account
            val reparsed = SmsTransactionParser.parse(raw, senderHint, expense.date)
            if (reparsed == null) {
                expenseDao.deleteExpense(expense)
                updatedCount++
                continue
            }

            // Preserve user-customized INVESTMENT or TRANSFER classifications so re-parsing
            // on app restart never reverts them back to EXPENSE.
            val userOverrodeType =
                (expense.transactionType == Expense.TYPE_INVESTMENT ||
                    expense.transactionType == Expense.TYPE_TRANSFER) &&
                    reparsed.transactionType == Expense.TYPE_EXPENSE
            val effectiveType = if (userOverrodeType) expense.transactionType else reparsed.transactionType

            val shouldRefreshCategory =
                expense.categoryId == null ||
                    expense.transactionType != effectiveType ||
                    !expense.merchantName.equals(reparsed.merchantName, ignoreCase = true)

            val refreshedCategoryId = if (expense.categoryId != null && userOverrodeType) {
                expense.categoryId
            } else if (shouldRefreshCategory) {
                val categoryName = SmsTransactionParser.autoCategorizeName(
                    merchant = reparsed.merchantName ?: "",
                    smsContent = raw,
                    transactionType = effectiveType
                )
                if (categoryName != null) {
                    val key = categoryName.lowercase()
                    categoryCache[key] ?: run {
                        val existingCat = categoryDao.getCategoryByName(categoryName)
                        val id = existingCat?.id ?: categoryDao.insertCategory(
                            Category(
                                name = categoryName,
                                color = SmsTransactionParser.defaultCategoryColor(categoryName)
                            )
                        ).toInt()
                        categoryCache[key] = id
                        id
                    }
                } else if (expense.transactionType != effectiveType) {
                    null
                } else {
                    expense.categoryId
                }
            } else {
                expense.categoryId
            }

            val updated = expense.copy(
                amount = reparsed.amount,
                transactionType = effectiveType,
                account = reparsed.account,
                merchantName = reparsed.merchantName,
                paymentMode = reparsed.paymentMode,
                categoryId = refreshedCategoryId,
                smsSender = expense.smsSender ?: reparsed.smsSender
            )

            if (updated != expense) {
                expenseDao.updateExpense(updated)
                updatedCount++
            }
        }

        return updatedCount
    }

    /**
     * Removes duplicate SMS-imported transactions while keeping the richest record
     * (real merchant name & masked account preferred over generic fallbacks).
     *
     * Two SMS entries are considered duplicates if ANY of these hold:
     *  - They share the same amount, transactionType, and bank/UPI reference number.
     *  - They have identical normalized SMS content within 10 minutes.
     *  - They have the exact same amount (to the paisa) and transactionType within 10 minutes
     *    (e.g., bank SMS + card-app SMS like Federal Bank + OneCard for the same swipe).
     */
    suspend fun removeDuplicateSmsExpenses(): Int {
        val smsExpenses = expenseDao.getAllExpenses().first()
            .filter { exp ->
                val raw = exp.smsRawContent
                !raw.isNullOrBlank() && !raw.startsWith("Manually added:")
            }
            // Prefer keeping the richest record first, then earliest id
            .sortedWith(
                compareByDescending<Expense> { !SmsTransactionParser.isGenericMerchant(it.merchantName) }
                    .thenByDescending { it.account.any { ch -> ch.isDigit() } }
                    .thenBy { it.id }
            )

        val seenRefKeys = mutableSetOf<String>()
        val keptByNormalizedText = mutableMapOf<String, MutableList<Long>>()
        val keptByAmountType = mutableMapOf<String, MutableList<Long>>()
        val duplicates = mutableListOf<Expense>()

        for (expense in smsExpenses) {
            val raw = expense.smsRawContent ?: continue
            val normalizedText = raw.trim().replace(Regex("""\s+"""), " ").lowercase()
            val refNumber = SmsTransactionParser.extractReferenceNumber(raw)
            val amountTypeKey = "${expense.transactionType}|${"%.2f".format(expense.amount)}"

            val isRefDuplicate = if (refNumber != null) {
                !seenRefKeys.add("$amountTypeKey|$refNumber")
            } else {
                false
            }

            val textTimestamps = keptByNormalizedText.getOrPut(normalizedText) { mutableListOf() }
            val isTextDuplicate = textTimestamps.any { kotlin.math.abs(it - expense.date) < 600_000L }

            val amountTimestamps = keptByAmountType.getOrPut(amountTypeKey) { mutableListOf() }
            val isAmountWindowDuplicate = amountTimestamps.any { kotlin.math.abs(it - expense.date) < 600_000L }

            if (isRefDuplicate || isTextDuplicate || isAmountWindowDuplicate) {
                duplicates.add(expense)
            } else {
                textTimestamps.add(expense.date)
                amountTimestamps.add(expense.date)
            }
        }

        for (dup in duplicates) {
            expenseDao.deleteExpense(dup)
        }
        return duplicates.size
    }

    companion object {
        val LEGACY_SAMPLE_SMS_CONTENTS = listOf(
            "Rs 50000.00 credited to your account HDFC-01 on 01-Jan-25 for Salary.",
            "Your V-1234 account was debited \$4.75 at Starbucks on 10/24.",
            "Paid \$18.50 to Uber via V-1234.",
            "You spent \$89.99 at Amazon using MC-5678.",
            "Bill payment: \$120.00 debited for Electric Utility.",
            "Paid \$32.40 at McDonald's using V-1234.",
            "\$45.00 spent at AMC Theatres."
        )
    }
}
