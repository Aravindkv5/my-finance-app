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

    suspend fun seedSampleExpensesIfEmpty() {
        // If expenses table is empty, insert sample transactions for demonstration
        val currentTime = System.currentTimeMillis()
        val dayMs = 24 * 60 * 60 * 1000L

        val sampleExpenses = listOf(
            Expense(
                amount = 50000.00,
                date = currentTime - (1 * dayMs / 6),
                account = "HDFC-01",
                merchantName = "Acme Corp Salary",
                categoryId = 7,
                paymentMode = "CARD",
                transactionType = "INCOME",
                smsRawContent = "Rs 50000.00 credited to your account HDFC-01 on 01-Jan-25 for Salary."
            ),
            Expense(
                amount = 4.75,
                date = currentTime - (1 * dayMs / 4),
                account = "V-1234",
                merchantName = "Starbucks",
                categoryId = 1,
                paymentMode = "UPI",
                transactionType = "EXPENSE",
                smsRawContent = "Your V-1234 account was debited \$4.75 at Starbucks on 10/24."
            ),
            Expense(
                amount = 18.50,
                date = currentTime - (1 * dayMs),
                account = "V-1234",
                merchantName = "Uber",
                categoryId = 2,
                paymentMode = "CARD",
                transactionType = "EXPENSE",
                smsRawContent = "Paid \$18.50 to Uber via V-1234."
            ),
            Expense(
                amount = 89.99,
                date = currentTime - (2 * dayMs),
                account = "MC-5678",
                merchantName = "Amazon",
                categoryId = 3,
                paymentMode = "CARD",
                transactionType = "EXPENSE",
                smsRawContent = "You spent \$89.99 at Amazon using MC-5678."
            ),
            Expense(
                amount = 120.00,
                date = currentTime - (3 * dayMs),
                account = "CHASE-99",
                merchantName = "Electric Utility",
                categoryId = 4,
                paymentMode = "CARD",
                transactionType = "EXPENSE",
                smsRawContent = "Bill payment: \$120.00 debited for Electric Utility."
            ),
            Expense(
                amount = 32.40,
                date = currentTime - (4 * dayMs),
                account = "V-1234",
                merchantName = "McDonald's",
                categoryId = 1,
                paymentMode = "CASH",
                transactionType = "EXPENSE",
                smsRawContent = "Paid \$32.40 at McDonald's using V-1234."
            ),
            Expense(
                amount = 45.00,
                date = currentTime - (5 * dayMs),
                account = "V-1234",
                merchantName = "AMC Theatres",
                categoryId = 5,
                paymentMode = "CARD",
                transactionType = "EXPENSE",
                smsRawContent = "\$45.00 spent at AMC Theatres."
            )
        )

        expenseDao.insertExpenses(sampleExpenses)
    }
}
