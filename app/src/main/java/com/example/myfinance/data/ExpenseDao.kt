package com.example.myfinance.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY date DESC")
    fun getAllExpenses(): Flow<List<Expense>>

    @Query("SELECT * FROM expenses WHERE id = :expenseId")
    suspend fun getExpenseById(expenseId: Int): Expense?

    @Query("SELECT * FROM expenses WHERE categoryId = :categoryId ORDER BY date DESC")
    fun getExpensesByCategory(categoryId: Int): Flow<List<Expense>>

    @Query("SELECT EXISTS(SELECT 1 FROM expenses WHERE TRIM(smsRawContent) = TRIM(:smsRawContent) AND ABS(date - :date) < 600000)")
    suspend fun existsBySms(smsRawContent: String, date: Long): Boolean

    @Query("DELETE FROM expenses WHERE smsRawContent IN (:rawContents)")
    suspend fun deleteByRawContents(rawContents: List<String>): Int

    @Query("UPDATE expenses SET categoryId = :categoryId WHERE LOWER(TRIM(merchantName)) = LOWER(TRIM(:merchantName))")
    suspend fun updateCategoryForMerchant(merchantName: String, categoryId: Int?): Int

    @Query("UPDATE expenses SET tag = :tag WHERE LOWER(TRIM(merchantName)) = LOWER(TRIM(:merchantName))")
    suspend fun updateTagForMerchant(merchantName: String, tag: String?): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: Expense): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpenses(expenses: List<Expense>)

    @Update
    suspend fun updateExpense(expense: Expense)

    @Delete
    suspend fun deleteExpense(expense: Expense)
}
