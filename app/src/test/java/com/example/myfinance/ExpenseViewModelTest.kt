package com.example.myfinance

import com.example.myfinance.data.Category
import com.example.myfinance.data.CategoryDao
import com.example.myfinance.data.Expense
import com.example.myfinance.data.ExpenseDao
import com.example.myfinance.data.ExpenseRepository
import com.example.myfinance.ui.theme.ThemeMode
import com.example.myfinance.ui.viewmodel.ExpenseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ExpenseViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private class FakeExpenseDao : ExpenseDao {
        val expensesFlow = MutableStateFlow<List<Expense>>(emptyList())

        override fun getAllExpenses(): Flow<List<Expense>> = expensesFlow

        override suspend fun getExpenseById(expenseId: Int): Expense? {
            return expensesFlow.value.find { it.id == expenseId }
        }

        override fun getExpensesByCategory(categoryId: Int): Flow<List<Expense>> {
            return MutableStateFlow(expensesFlow.value.filter { it.categoryId == categoryId })
        }

        override suspend fun existsBySms(smsRawContent: String, date: Long): Boolean {
            return expensesFlow.value.any {
                it.smsRawContent == smsRawContent && kotlin.math.abs(it.date - date) < 60_000L
            }
        }

        override suspend fun deleteByRawContents(rawContents: List<String>): Int {
            val before = expensesFlow.value.size
            expensesFlow.value = expensesFlow.value.filterNot { it.smsRawContent in rawContents }
            return before - expensesFlow.value.size
        }

        override suspend fun insertExpense(expense: Expense): Long {
            val list = expensesFlow.value.toMutableList()
            val newExpense = if (expense.id == 0) expense.copy(id = list.size + 1) else expense
            list.add(newExpense)
            expensesFlow.value = list
            return newExpense.id.toLong()
        }

        override suspend fun insertExpenses(expenses: List<Expense>) {
            expensesFlow.value = expensesFlow.value + expenses
        }

        override suspend fun updateExpense(expense: Expense) {
            val list = expensesFlow.value.toMutableList()
            val index = list.indexOfFirst { it.id == expense.id }
            if (index != -1) {
                list[index] = expense
                expensesFlow.value = list
            }
        }

        override suspend fun deleteExpense(expense: Expense) {
            expensesFlow.value = expensesFlow.value.filter { it.id != expense.id }
        }
    }

    private class FakeCategoryDao : CategoryDao {
        val categoriesFlow = MutableStateFlow<List<Category>>(emptyList())

        override fun getAllCategories(): Flow<List<Category>> = categoriesFlow

        override suspend fun getCategoryById(categoryId: Int): Category? {
            return categoriesFlow.value.find { it.id == categoryId }
        }

        override suspend fun getCategoryByName(name: String): Category? {
            return categoriesFlow.value.find { it.name.equals(name, ignoreCase = true) }
        }

        override suspend fun insertCategory(category: Category): Long {
            val list = categoriesFlow.value.toMutableList()
            val newCat = if (category.id == 0) category.copy(id = list.size + 1) else category
            list.add(newCat)
            categoriesFlow.value = list
            return newCat.id.toLong()
        }

        override suspend fun updateCategory(category: Category) {
            val list = categoriesFlow.value.toMutableList()
            val index = list.indexOfFirst { it.id == category.id }
            if (index != -1) {
                list[index] = category
                categoriesFlow.value = list
            }
        }

        override suspend fun deleteCategory(category: Category) {
            categoriesFlow.value = categoriesFlow.value.filter { it.id != category.id }
        }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun testDashboardUiStateCalculation() = runTest {
        val fakeExpenseDao = FakeExpenseDao()
        val fakeCategoryDao = FakeCategoryDao()
        val repository = ExpenseRepository(fakeExpenseDao, fakeCategoryDao)

        val foodCategory = Category(1, "Food", 0xFFEF5350.toInt())
        val transportCategory = Category(2, "Transport", 0xFF42A5F5.toInt())
        fakeCategoryDao.categoriesFlow.value = listOf(foodCategory, transportCategory)

        val now = System.currentTimeMillis()
        val expense1 = Expense(1, 10.0, now, "Cash", "Starbucks", categoryId = 1, transactionType = "EXPENSE")
        val expense2 = Expense(2, 20.0, now, "Card", "Uber", categoryId = 2, transactionType = "EXPENSE")
        val expense3 = Expense(3, 15.0, now, "Cash", "McDonalds", categoryId = 1, transactionType = "EXPENSE")
        fakeExpenseDao.expensesFlow.value = listOf(expense1, expense2, expense3)

        val viewModel = ExpenseViewModel(repository)

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.dashboardUiState.collect {}
        }

        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.dashboardUiState.value
        assertEquals(45.0, state.totalSpent, 0.01)
        assertEquals(3, state.transactionCount)
        assertEquals(15.0, state.averageExpense, 0.01)
        assertNotNull(state.highestExpense)
        assertEquals(20.0, state.highestExpense?.amount ?: 0.0, 0.01)

        val breakdowns = state.categoryBreakdowns
        assertEquals(2, breakdowns.size)
        val foodBreakdown = breakdowns.find { it.category.id == 1 }
        assertNotNull(foodBreakdown)
        assertEquals(25.0, foodBreakdown?.totalAmount ?: 0.0, 0.01)
        assertEquals(2, foodBreakdown?.transactionCount)

        collectJob.cancel()
    }

    @Test
    fun testIncomeAndExpensesFinancialOverview() = runTest {
        val fakeExpenseDao = FakeExpenseDao()
        val fakeCategoryDao = FakeCategoryDao()
        val repository = ExpenseRepository(fakeExpenseDao, fakeCategoryDao)

        val now = System.currentTimeMillis()
        val salaryIncome = Expense(1, 50000.0, now, "HDFC", "Company Salary", transactionType = "INCOME")
        val groceryExpense = Expense(2, 2000.0, now, "Card", "Supermarket", transactionType = "EXPENSE")
        val billExpense = Expense(3, 1500.0, now, "UPI", "Electric Bill", transactionType = "EXPENSE")
        fakeExpenseDao.expensesFlow.value = listOf(salaryIncome, groceryExpense, billExpense)

        val viewModel = ExpenseViewModel(repository)

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.dashboardUiState.collect {}
        }
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.dashboardUiState.value
        assertEquals(50000.0, state.totalIncome, 0.01)
        assertEquals(3500.0, state.totalExpenses, 0.01)
        assertEquals(46500.0, state.netBalance, 0.01)
        assertEquals(3, state.transactionCount)

        collectJob.cancel()
    }

    @Test
    fun testPaymentModeFilterAndClearAll() = runTest {
        val fakeExpenseDao = FakeExpenseDao()
        val fakeCategoryDao = FakeCategoryDao()
        val repository = ExpenseRepository(fakeExpenseDao, fakeCategoryDao)

        val now = System.currentTimeMillis()
        val expense1 = Expense(1, 100.0, now, "HDFC", "Amazon", paymentMode = "UPI")
        val expense2 = Expense(2, 200.0, now, "ICICI", "Flipkart", paymentMode = "CARD")
        fakeExpenseDao.expensesFlow.value = listOf(expense1, expense2)

        val viewModel = ExpenseViewModel(repository)

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.filteredExpenses.collect {}
        }
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.selectPaymentModeFilter("UPI")
        testDispatcher.scheduler.advanceUntilIdle()

        var filtered = viewModel.filteredExpenses.value
        assertEquals(1, filtered.size)
        assertEquals("UPI", filtered.first().paymentMode)

        viewModel.clearAllFilters()
        testDispatcher.scheduler.advanceUntilIdle()

        filtered = viewModel.filteredExpenses.value
        assertEquals(2, filtered.size)

        collectJob.cancel()
    }

    @Test
    fun testPaymentModeBreakdownsAndTheme() = runTest {
        val fakeExpenseDao = FakeExpenseDao()
        val fakeCategoryDao = FakeCategoryDao()
        val repository = ExpenseRepository(fakeExpenseDao, fakeCategoryDao)

        val now = System.currentTimeMillis()
        val expense1 = Expense(1, 100.0, now, "HDFC", "Amazon", paymentMode = "UPI")
        val expense2 = Expense(2, 200.0, now, "ICICI", "Flipkart", paymentMode = "CARD")
        val expense3 = Expense(3, 50.0, now, "Wallet", "Tea", paymentMode = "CASH")
        fakeExpenseDao.expensesFlow.value = listOf(expense1, expense2, expense3)

        val viewModel = ExpenseViewModel(repository)

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.dashboardUiState.collect {}
        }
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.dashboardUiState.value
        assertEquals(350.0, state.totalSpent, 0.01)

        val modeBreakdowns = state.paymentModeBreakdowns
        assertEquals(3, modeBreakdowns.size)
        val cardMode = modeBreakdowns.find { it.mode == "CARD" }
        assertEquals(200.0, cardMode?.totalAmount ?: 0.0, 0.01)

        viewModel.setThemeMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, viewModel.themeMode.value)

        collectJob.cancel()
    }

    @Test
    fun testSearchQueryFilter() = runTest {
        val fakeExpenseDao = FakeExpenseDao()
        val fakeCategoryDao = FakeCategoryDao()
        val repository = ExpenseRepository(fakeExpenseDao, fakeCategoryDao)

        val now = System.currentTimeMillis()
        val expense1 = Expense(101, 10.0, now, "V-1234", "Starbucks")
        val expense2 = Expense(102, 20.0, now, "MC-5678", "Uber")
        fakeExpenseDao.expensesFlow.value = listOf(expense1, expense2)

        val viewModel = ExpenseViewModel(repository)

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.filteredExpenses.collect {}
        }

        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.updateSearchQuery("Uber")
        testDispatcher.scheduler.advanceUntilIdle()

        val filtered = viewModel.filteredExpenses.value
        assertEquals(1, filtered.size)
        assertEquals("Uber", filtered.first().merchantName)

        collectJob.cancel()
    }

    @Test
    fun testNoDummyExpensesSeededAndLegacySamplesCleanedUp() = runTest {
        val fakeExpenseDao = FakeExpenseDao()
        val fakeCategoryDao = FakeCategoryDao()
        val repository = ExpenseRepository(fakeExpenseDao, fakeCategoryDao)

        val now = System.currentTimeMillis()
        val legacyDummy = Expense(
            id = 1,
            amount = 4.75,
            date = now,
            account = "V-1234",
            merchantName = "Starbucks",
            smsRawContent = ExpenseRepository.LEGACY_SAMPLE_SMS_CONTENTS[1]
        )
        val realExpense = Expense(
            id = 2,
            amount = 150.0,
            date = now,
            account = "XX1234",
            merchantName = "Local Cafe",
            smsRawContent = "Paid Rs.150 to Local Cafe via UPI."
        )
        fakeExpenseDao.expensesFlow.value = listOf(legacyDummy, realExpense)

        val viewModel = ExpenseViewModel(repository)
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.allExpenses.collect {}
        }
        testDispatcher.scheduler.advanceUntilIdle()

        val remaining = viewModel.allExpenses.value
        assertEquals(1, remaining.size)
        assertEquals("Local Cafe", remaining.first().merchantName)

        collectJob.cancel()
    }
}
