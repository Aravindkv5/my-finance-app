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
                it.smsRawContent?.trim() == smsRawContent.trim() && kotlin.math.abs(it.date - date) < 600_000L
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

    @Test
    fun testDefaultThisMonthLast3MonthsAndCustomMonthFilter() = runTest {
        val fakeExpenseDao = FakeExpenseDao()
        val fakeCategoryDao = FakeCategoryDao()
        val repository = ExpenseRepository(fakeExpenseDao, fakeCategoryDao)

        fun dateOf(monthsAgo: Int): Long = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.DAY_OF_MONTH, 15)
            set(java.util.Calendar.HOUR_OF_DAY, 12)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
            add(java.util.Calendar.MONTH, -monthsAgo)
        }.timeInMillis

        val thisMonthExp = Expense(1, 100.0, dateOf(0), "HDFC", "This Month")
        val twoMonthsAgoExp = Expense(2, 200.0, dateOf(2), "HDFC", "Two Months Ago")
        val fourMonthsAgoExp = Expense(3, 300.0, dateOf(4), "HDFC", "Four Months Ago")
        fakeExpenseDao.expensesFlow.value = listOf(thisMonthExp, twoMonthsAgoExp, fourMonthsAgoExp)

        val viewModel = ExpenseViewModel(repository)
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.filteredExpenses.collect {}
        }
        testDispatcher.scheduler.advanceUntilIdle()

        // Default is THIS_MONTH
        assertEquals(com.example.myfinance.ui.viewmodel.Timeframe.THIS_MONTH, viewModel.selectedTimeframe.value)
        assertEquals(listOf("This Month"), viewModel.filteredExpenses.value.map { it.merchantName })

        // LAST_3_MONTHS includes current month + previous 2 months
        viewModel.selectTimeframe(com.example.myfinance.ui.viewmodel.Timeframe.LAST_3_MONTHS)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf("This Month", "Two Months Ago"), viewModel.filteredExpenses.value.map { it.merchantName })

        // CUSTOM_MONTH filters strictly to the chosen month & year
        val targetCal = java.util.Calendar.getInstance().apply {
            timeInMillis = dateOf(4)
        }
        viewModel.selectCustomMonth(
            targetCal.get(java.util.Calendar.YEAR),
            targetCal.get(java.util.Calendar.MONTH)
        )
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf("Four Months Ago"), viewModel.filteredExpenses.value.map { it.merchantName })

        collectJob.cancel()
    }

    @Test
    fun testRemoveDuplicateSmsExpensesByTextAndReference() = runTest {
        val fakeExpenseDao = FakeExpenseDao()
        val fakeCategoryDao = FakeCategoryDao()
        val repository = ExpenseRepository(fakeExpenseDao, fakeCategoryDao)

        val now = System.currentTimeMillis()
        val original = Expense(
            id = 1,
            amount = 521.0,
            date = now,
            account = "XX717",
            merchantName = "Zomato",
            smsRawContent = "ICICI Bank Acct XX717 debited for Rs 521.00 on 20-Dec-26; Zomato credited. UPI:635412345678."
        )
        // Duplicate with same text & slightly different timestamp (within 10 min)
        val textDup = original.copy(id = 2, date = now + 120_000L)
        // Duplicate with slightly different wording but same UPI ref number
        val refDup = Expense(
            id = 3,
            amount = 521.0,
            date = now + 300_000L,
            account = "XX717",
            merchantName = "Zomato",
            smsRawContent = "Sent Rs 521.00 to Zomato via UPI:635412345678."
        )
        // Different transaction
        val distinct = Expense(
            id = 4,
            amount = 150.0,
            date = now,
            account = "XX717",
            merchantName = "Cafe",
            smsRawContent = "Paid Rs 150.00 to Cafe. UPI:999999999999."
        )

        fakeExpenseDao.expensesFlow.value = listOf(original, textDup, refDup, distinct)

        val removed = repository.removeDuplicateSmsExpenses()
        assertEquals(2, removed)
        assertEquals(listOf(1, 4), fakeExpenseDao.expensesFlow.value.map { it.id })
    }

    @Test
    fun testDedupDualBankCardSmsKeepsRicherRecordAndReparseFixesOldIncome() = runTest {
        val fakeExpenseDao = FakeExpenseDao()
        val fakeCategoryDao = FakeCategoryDao()
        val repository = ExpenseRepository(fakeExpenseDao, fakeCategoryDao)

        val now = System.currentTimeMillis()
        // Simulate FedBank + OneCard sending two different SMS for the exact same Rs 2764.18 swipe
        val richCardSms = Expense(
            id = 10,
            amount = 2764.18,
            date = now,
            account = "XXXX2865",
            merchantName = "6011 Dmart Thiruvallur",
            paymentMode = "CARD",
            transactionType = "EXPENSE",
            smsRawContent = "Rs 2764.18 spent on card XXXX2865 at 6011 Dmart Thiruvallur."
        )
        val poorDuplicateSms = Expense(
            id = 11,
            amount = 2764.18,
            date = now + 60_000L,
            account = "VA-FEDONE-S",
            merchantName = "Unknown Merchant",
            paymentMode = "CARD",
            transactionType = "EXPENSE",
            smsRawContent = "Transaction alert: Rs.2764.18 debited on your Federal card."
        )
        // Simulate old parser saving an ICICI debit SMS as INCOME
        val oldMisclassified = Expense(
            id = 12,
            amount = 210.0,
            date = now - 3_600_000L,
            account = "AX-ICICIT-S",
            merchantName = "Income Source",
            paymentMode = "UPI",
            transactionType = "INCOME",
            smsRawContent = "ICICI Bank Acct XX717 debited for Rs 210.00 on 20-Dec-26; TEA SHOP credited. UPI:635412345678."
        )

        fakeExpenseDao.expensesFlow.value = listOf(poorDuplicateSms, richCardSms, oldMisclassified)

        val reparsed = repository.reparseExistingSmsTransactions()
        val removed = repository.removeDuplicateSmsExpenses()

        assertEquals(3, reparsed)
        assertEquals(1, removed)

        val remaining = fakeExpenseDao.expensesFlow.value
        assertEquals(2, remaining.size)

        val dmart = remaining.find { it.amount == 2764.18 }
        assertEquals("Dmart Thiruvallur", dmart?.merchantName)
        assertEquals("XXXX2865", dmart?.account)

        val icici = remaining.find { it.amount == 210.0 }
        assertEquals("EXPENSE", icici?.transactionType)
        assertEquals("Tea Shop", icici?.merchantName)
        assertEquals("XX717", icici?.account)
    }

    @Test
    fun testTaggingFilteringAndPaymentModeExcludesIncome() = runTest {
        val fakeExpenseDao = FakeExpenseDao()
        val fakeCategoryDao = FakeCategoryDao()
        val repository = ExpenseRepository(fakeExpenseDao, fakeCategoryDao)

        val now = System.currentTimeMillis()
        val workExpense = Expense(1, 500.0, now, "XX1234", "Uber", paymentMode = "CARD", transactionType = "EXPENSE", tag = "Work")
        val tripExpense = Expense(2, 1200.0, now, "XX1234", "IndiGo", paymentMode = "CARD", transactionType = "EXPENSE", tag = "Travel")
        val salaryIncome = Expense(3, 50000.0, now, "XX1234", "Salary", paymentMode = "CARD", transactionType = "INCOME")
        fakeExpenseDao.expensesFlow.value = listOf(workExpense, tripExpense, salaryIncome)

        val viewModel = ExpenseViewModel(repository)
        val job1 = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.filteredExpenses.collect {} }
        val job2 = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.allTags.collect {} }
        val job3 = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.dashboardUiState.collect {} }
        testDispatcher.scheduler.advanceUntilIdle()

        // Payment Mode Breakdown for CARD must equal only EXPENSE rows (1700), NOT include 50000 INCOME
        val cardBreakdown = viewModel.dashboardUiState.value.paymentModeBreakdowns.find { it.mode == "CARD" }
        assertEquals(1700.0, cardBreakdown?.totalAmount ?: 0.0, 0.01)
        assertEquals(2, cardBreakdown?.transactionCount)

        // Available tags list
        assertEquals(listOf("Travel", "Work"), viewModel.allTags.value)

        // Filter by tag (case-insensitive)
        viewModel.selectTagFilter("work")
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf("Uber"), viewModel.filteredExpenses.value.map { it.merchantName })

        // Clear filters resets tag filter
        viewModel.clearAllFilters()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(3, viewModel.filteredExpenses.value.size)

        // Search matches tag
        viewModel.updateSearchQuery("Travel")
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf("IndiGo"), viewModel.filteredExpenses.value.map { it.merchantName })

        // Update tag on existing expense
        viewModel.updateSearchQuery("")
        viewModel.updateExpenseTag(workExpense, "Reimbursable")
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf("Reimbursable", "Travel"), viewModel.allTags.value)

        job1.cancel()
        job2.cancel()
        job3.cancel()
    }

    @Test
    fun testRefundDeductsCancelledOrderFromExpensesCategoriesAndPaymentMode() = runTest {
        val fakeExpenseDao = FakeExpenseDao()
        val fakeCategoryDao = FakeCategoryDao()
        val repository = ExpenseRepository(fakeExpenseDao, fakeCategoryDao)

        val shopping = Category(3, "Shopping", 0xFFAB47BC.toInt())
        val refundCat = Category(9, "Refund", 0xFF66BB6A.toInt())
        fakeCategoryDao.categoriesFlow.value = listOf(shopping, refundCat)

        val now = System.currentTimeMillis()
        val cancelledFlipkart = Expense(
            id = 1,
            amount = 46110.0,
            date = now,
            account = "7597",
            merchantName = "Flipkart Payments",
            categoryId = 3,
            paymentMode = "CARD",
            transactionType = "EXPENSE",
            smsRawContent = "Spent Rs.46110 On HDFC Bank Card 7597 At FLIPKART PAYMENTS."
        )
        val flipkartRefund = Expense(
            id = 2,
            amount = 46110.0,
            date = now + 86_400_000L,
            account = "7597",
            merchantName = "Refund",
            categoryId = 9,
            paymentMode = "CARD",
            transactionType = "INCOME",
            smsRawContent = "Refund of Rs.46110.00 credited to your card 7597 for cancelled order."
        )
        val realOrder = Expense(
            id = 3,
            amount = 1304.0,
            date = now,
            account = "XXXX2865",
            merchantName = "Amazon",
            categoryId = 3,
            paymentMode = "CARD",
            transactionType = "EXPENSE",
            smsRawContent = "Spent Rs.1304.00 on card XXXX2865 at Amazon."
        )
        val salary = Expense(
            id = 4,
            amount = 80000.0,
            date = now,
            account = "XX717",
            merchantName = "Salary Credit",
            paymentMode = "CARD",
            transactionType = "INCOME",
            smsRawContent = "Rs.80000.00 credited to your account XX717 for Salary."
        )

        fakeExpenseDao.expensesFlow.value = listOf(cancelledFlipkart, flipkartRefund, realOrder, salary)

        val viewModel = ExpenseViewModel(repository)
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.dashboardUiState.collect {}
        }
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.dashboardUiState.value
        assertEquals(47414.0, state.grossExpenses, 0.01)
        assertEquals(46110.0, state.totalRefunds, 0.01)
        assertEquals(1304.0, state.totalExpenses, 0.01)
        assertEquals(80000.0, state.totalIncome, 0.01)
        assertEquals(78696.0, state.netBalance, 0.01)
        assertEquals(1304.0, state.highestExpense?.amount ?: 0.0, 0.01)

        val shoppingBreakdown = state.categoryBreakdowns.find { it.category.name == "Shopping" }
        assertEquals(1304.0, shoppingBreakdown?.totalAmount ?: 0.0, 0.01)
        assertEquals(1, shoppingBreakdown?.transactionCount)

        val cardBreakdown = state.paymentModeBreakdowns.find { it.mode == "CARD" }
        assertEquals(1304.0, cardBreakdown?.totalAmount ?: 0.0, 0.01)
        assertEquals(1, cardBreakdown?.transactionCount)

        collectJob.cancel()
    }

    @Test
    fun testManualCancelledAndRefundedStatusPreventsDoubleDeductionAndSeedsRefundCategory() = runTest {
        val fakeExpenseDao = FakeExpenseDao()
        val fakeCategoryDao = FakeCategoryDao()
        val repository = ExpenseRepository(fakeExpenseDao, fakeCategoryDao)

        // Default categories must include Refund & Cashback
        repository.seedSampleDataIfEmpty()
        val categoryNames = fakeCategoryDao.categoriesFlow.value.map { it.name }
        assertEquals(true, categoryNames.contains("Refund"))
        assertEquals(true, categoryNames.contains("Cashback"))

        val now = System.currentTimeMillis()
        val manuallyRefunded = Expense(
            id = 1,
            amount = 46110.0,
            date = now,
            account = "7597",
            merchantName = "Flipkart Payments",
            categoryId = 3,
            paymentMode = "CARD",
            transactionType = "EXPENSE",
            status = Expense.STATUS_REFUNDED
        )
        val manuallyCancelled = Expense(
            id = 2,
            amount = 2000.0,
            date = now,
            account = "XX717",
            merchantName = "Swiggy",
            categoryId = 1,
            paymentMode = "UPI",
            transactionType = "EXPENSE",
            status = Expense.STATUS_CANCELLED
        )
        // Refund SMS later arrives for the manually marked Rs 46110 Flipkart order — must NOT double-deduct from Amazon!
        val lateRefundSms = Expense(
            id = 3,
            amount = 46110.0,
            date = now + 86_400_000L,
            account = "7597",
            merchantName = "Refund",
            categoryId = 9,
            paymentMode = "CARD",
            transactionType = "INCOME",
            smsRawContent = "Refund of Rs.46110.00 credited to your card 7597."
        )
        val realOrder = Expense(
            id = 4,
            amount = 1500.0,
            date = now,
            account = "XXXX2865",
            merchantName = "Amazon",
            categoryId = 3,
            paymentMode = "CARD",
            transactionType = "EXPENSE"
        )
        fakeExpenseDao.expensesFlow.value = listOf(manuallyRefunded, manuallyCancelled, lateRefundSms, realOrder)

        val viewModel = ExpenseViewModel(repository)
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.dashboardUiState.collect {}
        }
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.dashboardUiState.value
        assertEquals(2, state.excludedCount)
        assertEquals(1500.0, state.totalExpenses, 0.01)
        assertEquals(0.0, state.totalRefunds, 0.01) // paired against manual REFUNDED row, no double-deduction
        assertEquals(1500.0, state.highestExpense?.amount ?: 0.0, 0.01)

        // Toggle realOrder to CANCELLED via ViewModel
        viewModel.updateExpenseStatus(realOrder, Expense.STATUS_CANCELLED)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(3, viewModel.dashboardUiState.value.excludedCount)
        assertEquals(0.0, viewModel.dashboardUiState.value.totalExpenses, 0.01)

        collectJob.cancel()
    }
}
