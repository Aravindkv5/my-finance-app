package com.example.myfinance.data

import kotlinx.coroutines.flow.Flow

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
            Category(id = 8, name = "Income", color = 0xFF66BB6A.toInt())
        )

        for (cat in defaultCategories) {
            val existing = categoryDao.getCategoryById(cat.id)
            if (existing == null) {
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
