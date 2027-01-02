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

        override suspend fun updateCategoryForMerchant(merchantName: String, categoryId: Int?): Int {
            var count = 0
            val target = merchantName.trim().lowercase()
            expensesFlow.value = expensesFlow.value.map { exp ->
                if (exp.merchantName?.trim()?.lowercase() == target) {
                    count++
                    exp.copy(categoryId = categoryId)
                } else {
                    exp
                }
            }
            return count
        }

        override suspend fun updateTagForMerchant(merchantName: String, tag: String?): Int {
            var count = 0
            val target = merchantName.trim().lowercase()
            expensesFlow.value = expensesFlow.value.map { exp ->
                if (exp.merchantName?.trim()?.lowercase() == target) {
                    count++
                    exp.copy(tag = tag)
                } else {
                    exp
                }
            }
            return count
        }

        override suspend fun countOtherByMerchant(merchantName: String, excludeId: Int): Int {
            val target = merchantName.trim().lowercase()
            return expensesFlow.value.count {
                it.id != excludeId && it.merchantName?.trim()?.lowercase() == target
            }
        }

        override suspend fun renameTagEverywhere(oldTag: String, newTag: String?): Int {
            var count = 0
            val target = oldTag.trim().lowercase()
            expensesFlow.value = expensesFlow.value.map { exp ->
                if (exp.tag?.trim()?.lowercase() == target) {
                    count++
                    exp.copy(tag = newTag)
                } else {
                    exp
                }
            }
            return count
        }

        override suspend fun updateMerchantNameForAll(oldMerchant: String, newMerchant: String): Int {
            var count = 0
            val target = oldMerchant.trim().lowercase()
            expensesFlow.value = expensesFlow.value.map { exp ->
                if (exp.merchantName?.trim()?.lowercase() == target) {
                    count++
                    exp.copy(merchantName = newMerchant)
                } else {
                    exp
                }
            }
            return count
        }

        override suspend fun updateTypeForMerchant(merchantName: String, transactionType: String): Int {
            var count = 0
            val target = merchantName.trim().lowercase()
            expensesFlow.value = expensesFlow.value.map { exp ->
                if (exp.merchantName?.trim()?.lowercase() == target) {
                    count++
                    exp.copy(transactionType = transactionType)
                } else {
                    exp
                }
            }
            return count
        }

        override suspend fun getLatestRuleExampleForMerchant(merchantName: String): Expense? {
            val target = merchantName.trim().lowercase()
            return expensesFlow.value
                .filter {
                    it.merchantName?.trim()?.lowercase() == target &&
                        it.status == Expense.STATUS_COMPLETED &&
                        (it.categoryId != null || it.tag != null || it.transactionType != Expense.TYPE_EXPENSE)
                }
                .maxByOrNull { it.date }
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

        val viewModel = ExpenseViewModel(repository, ioDispatcher = testDispatcher, computeDispatcher = testDispatcher)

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

        val viewModel = ExpenseViewModel(repository, ioDispatcher = testDispatcher, computeDispatcher = testDispatcher)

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

        val viewModel = ExpenseViewModel(repository, ioDispatcher = testDispatcher, computeDispatcher = testDispatcher)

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

        val viewModel = ExpenseViewModel(repository, ioDispatcher = testDispatcher, computeDispatcher = testDispatcher)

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

        val viewModel = ExpenseViewModel(repository, ioDispatcher = testDispatcher, computeDispatcher = testDispatcher)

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

        val viewModel = ExpenseViewModel(repository, ioDispatcher = testDispatcher, computeDispatcher = testDispatcher)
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

        val viewModel = ExpenseViewModel(repository, ioDispatcher = testDispatcher, computeDispatcher = testDispatcher)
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

        val viewModel = ExpenseViewModel(repository, ioDispatcher = testDispatcher, computeDispatcher = testDispatcher)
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

        val viewModel = ExpenseViewModel(repository, ioDispatcher = testDispatcher, computeDispatcher = testDispatcher)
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

        val viewModel = ExpenseViewModel(repository, ioDispatcher = testDispatcher, computeDispatcher = testDispatcher)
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

    @Test
    fun testUncategorizedCategoryFilterMatchesNullCategoryId() = runTest {
        val fakeExpenseDao = FakeExpenseDao()
        val fakeCategoryDao = FakeCategoryDao()
        val repository = ExpenseRepository(fakeExpenseDao, fakeCategoryDao)

        val now = System.currentTimeMillis()
        val categorized = Expense(1, 200.0, now, "XX1234", "Swiggy", categoryId = 1)
        val uncategorized1 = Expense(2, 300.0, now, "XX1234", "Local Store", categoryId = null)
        val uncategorized2 = Expense(3, 450.0, now, "XX1234", "Corner Shop", categoryId = null)
        fakeExpenseDao.expensesFlow.value = listOf(categorized, uncategorized1, uncategorized2)

        val viewModel = ExpenseViewModel(repository, ioDispatcher = testDispatcher, computeDispatcher = testDispatcher)
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.filteredExpenses.collect {}
        }
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.selectCategoryFilter(ExpenseViewModel.UNCATEGORIZED_CATEGORY_ID)
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(
            listOf("Local Store", "Corner Shop"),
            viewModel.filteredExpenses.value.map { it.merchantName }
        )

        collectJob.cancel()
    }

    @Test
    fun testInvestmentTypeAndFivePeriodCategoryTagSummaries() = runTest {
        val fakeExpenseDao = FakeExpenseDao()
        val fakeCategoryDao = FakeCategoryDao()
        val repository = ExpenseRepository(fakeExpenseDao, fakeCategoryDao)

        repository.seedSampleDataIfEmpty()
        assertEquals(true, fakeCategoryDao.categoriesFlow.value.any { it.name == "Investment" })

        fun monthsAgo(m: Int): Long = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.DAY_OF_MONTH, 15)
            set(java.util.Calendar.HOUR_OF_DAY, 12)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
            add(java.util.Calendar.MONTH, -m)
        }.timeInMillis

        val food = Category(1, "Food", 0xFFEF5350.toInt())
        val invest = Category(11, "Investment", 0xFF5C6BC0.toInt())
        fakeCategoryDao.categoriesFlow.value = listOf(food, invest)

        fakeExpenseDao.expensesFlow.value = listOf(
            Expense(1, 50000.0, monthsAgo(0), "XX717", "Salary", transactionType = Expense.TYPE_INCOME),
            Expense(2, 1000.0, monthsAgo(0), "XX717", "Swiggy", categoryId = 1, transactionType = Expense.TYPE_EXPENSE, tag = "Personal"),
            Expense(3, 2000.0, monthsAgo(4), "XX717", "Zomato", categoryId = 1, transactionType = Expense.TYPE_EXPENSE, tag = "Personal"),
            Expense(4, 3000.0, monthsAgo(8), "XX717", "Cafe", categoryId = 1, transactionType = Expense.TYPE_EXPENSE, tag = "Personal"),
            Expense(5, 4000.0, monthsAgo(15), "XX717", "Diner", categoryId = 1, transactionType = Expense.TYPE_EXPENSE, tag = "Personal"),
            Expense(6, 10000.0, monthsAgo(0), "XX717", "Nifty 50 SIP", categoryId = 11, transactionType = Expense.TYPE_INVESTMENT, tag = "Wealth")
        )

        val viewModel = ExpenseViewModel(repository, ioDispatcher = testDispatcher, computeDispatcher = testDispatcher)
        val j1 = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.dashboardUiState.collect {} }
        val j2 = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.categoryPeriodSummaries.collect {} }
        val j3 = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.tagPeriodSummaries.collect {} }
        val j4 = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.filteredExpenses.collect {} }
        testDispatcher.scheduler.advanceUntilIdle()

        // Investment must be tracked separately from Expense & Income
        val dash = viewModel.dashboardUiState.value
        assertEquals(50000.0, dash.totalIncome, 0.01)
        assertEquals(1000.0, dash.totalExpenses, 0.01)
        assertEquals(10000.0, dash.totalInvestments, 0.01)
        assertEquals(39000.0, dash.netBalance, 0.01)

        // Food 5-period breakdown: 1000 (This Month) | 1000 (3M) | 3000 (6M) | 6000 (1Y) | 10000 (All)
        val foodSummary = viewModel.categoryPeriodSummaries.value.first { it.name == "Food" }
        assertEquals(listOf(1000.0, 1000.0, 3000.0, 6000.0, 10000.0), foodSummary.periods.map { it.totalAmount })

        // Personal tag 5-period breakdown matches
        val personalSummary = viewModel.tagPeriodSummaries.value.first { it.name == "Personal" }
        assertEquals(listOf(1000.0, 1000.0, 3000.0, 6000.0, 10000.0), personalSummary.periods.map { it.totalAmount })

        // Filter by INVESTMENT type
        viewModel.selectTypeFilter(Expense.TYPE_INVESTMENT)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf("Nifty 50 SIP"), viewModel.filteredExpenses.value.map { it.merchantName })

        j1.cancel(); j2.cancel(); j3.cancel(); j4.cancel()
    }

    @Test
    fun testInsightsIncludesRefundAndIncomeAndBulkMerchantCategoryTagAndCreateCategory() = runTest {
        val fakeExpenseDao = FakeExpenseDao()
        val fakeCategoryDao = FakeCategoryDao()
        val repository = ExpenseRepository(fakeExpenseDao, fakeCategoryDao)

        repository.seedSampleDataIfEmpty()
        val refundCat = fakeCategoryDao.categoriesFlow.value.first { it.name == "Refund" }
        val salaryCat = fakeCategoryDao.categoriesFlow.value.first { it.name == "Salary" }
        val billsCat = fakeCategoryDao.categoriesFlow.value.first { it.name == "Bills & Utilities" }

        val now = System.currentTimeMillis()
        val z1 = Expense(1, 51.0, now, "XX717", "Zarivault", categoryId = null, transactionType = Expense.TYPE_EXPENSE)
        val z2 = Expense(2, 51.0, now - 86_400_000L, "XX717", "zarivault", categoryId = null, transactionType = Expense.TYPE_EXPENSE)
        val other = Expense(3, 200.0, now, "XX717", "Cafe", categoryId = null, transactionType = Expense.TYPE_EXPENSE)
        val refundItem = Expense(4, 1500.0, now, "XX717", "Refund", categoryId = refundCat.id, transactionType = Expense.TYPE_INCOME)
        val salaryItem = Expense(5, 60000.0, now, "XX717", "Acme Salary", categoryId = salaryCat.id, transactionType = Expense.TYPE_INCOME)
        fakeExpenseDao.expensesFlow.value = listOf(z1, z2, other, refundItem, salaryItem)

        val viewModel = ExpenseViewModel(repository, ioDispatcher = testDispatcher, computeDispatcher = testDispatcher)
        val j1 = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.categoryPeriodSummaries.collect {} }
        val j2 = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.allExpenses.collect {} }
        val j3 = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.allCategories.collect {} }
        testDispatcher.scheduler.advanceUntilIdle()

        // Refund and Salary must show real totals in Insights (not 0.0!)
        val refundSummary = viewModel.categoryPeriodSummaries.value.first { it.name == "Refund" }
        assertEquals(1500.0, refundSummary.thisMonthAmount, 0.01)
        assertEquals(1, refundSummary.allTimeCount)
        val salarySummary = viewModel.categoryPeriodSummaries.value.first { it.name == "Salary" }
        assertEquals(60000.0, salarySummary.thisMonthAmount, 0.01)

        // Bulk move Zarivault to Bills & Utilities — must update BOTH z1 & z2, NOT Cafe
        viewModel.updateExpenseCategory(z1, billsCat.id)
        testDispatcher.scheduler.advanceUntilIdle()
        val afterCat = fakeExpenseDao.expensesFlow.value
        assertEquals(billsCat.id, afterCat.first { it.id == 1 }.categoryId)
        assertEquals(billsCat.id, afterCat.first { it.id == 2 }.categoryId)
        assertEquals(null, afterCat.first { it.id == 3 }.categoryId)

        // Bulk tag Zarivault as "Subscription" — must update BOTH z1 & z2, NOT Cafe
        viewModel.updateExpenseTag(z1, "Subscription")
        testDispatcher.scheduler.advanceUntilIdle()
        val afterTag = fakeExpenseDao.expensesFlow.value
        assertEquals("Subscription", afterTag.first { it.id == 1 }.tag)
        assertEquals("Subscription", afterTag.first { it.id == 2 }.tag)
        assertEquals(null, afterTag.first { it.id == 3 }.tag)

        // Create a custom category (duplicate case-insensitive should not create second row)
        var createdId = -1
        viewModel.addCategory("Health", 0xFF26A69A.toInt()) { id -> createdId = id }
        testDispatcher.scheduler.advanceUntilIdle()
        val countAfterFirst = fakeCategoryDao.categoriesFlow.value.count { it.name.equals("Health", ignoreCase = true) }
        assertEquals(1, countAfterFirst)
        assertEquals(true, createdId > 0)

        viewModel.addCategory("health", 0xFF26A69A.toInt())
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, fakeCategoryDao.categoriesFlow.value.count { it.name.equals("Health", ignoreCase = true) })

        j1.cancel(); j2.cancel(); j3.cancel()
    }

    @Test
    fun testNotesSearchSingleVsBulkUpdateAndTodayTimeline() = runTest {
        val fakeExpenseDao = FakeExpenseDao()
        val fakeCategoryDao = FakeCategoryDao()
        val repository = ExpenseRepository(fakeExpenseDao, fakeCategoryDao)

        val now = System.currentTimeMillis()
        val yesterday = now - 2 * 86_400_000L

        val todayItem = Expense(1, 250.0, now, "XX717", "Cafe", transactionType = Expense.TYPE_EXPENSE)
        val todayItem2 = Expense(2, 100.0, now, "XX717", "Cafe", transactionType = Expense.TYPE_EXPENSE)
        val oldItem = Expense(3, 900.0, yesterday, "XX717", "Old Store", transactionType = Expense.TYPE_EXPENSE)
        fakeExpenseDao.expensesFlow.value = listOf(todayItem, todayItem2, oldItem)

        val viewModel = ExpenseViewModel(repository, ioDispatcher = testDispatcher, computeDispatcher = testDispatcher)
        val j1 = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.dashboardUiState.collect {} }
        val j2 = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.allExpenses.collect {} }
        val j3 = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.filteredExpenses.collect {} }
        testDispatcher.scheduler.advanceUntilIdle()

        // Today timeline contains ONLY today's 2 transactions and totals 350.0
        val dash = viewModel.dashboardUiState.value
        assertEquals(2, dash.todayExpenses.size)
        assertEquals(350.0, dash.todayTotalSpent, 0.01)

        // countOtherTransactionsForMerchant accurately detects 1 other "Cafe" row
        assertEquals(1, viewModel.countOtherTransactionsForMerchant(todayItem))

        // Selective single-row tag update leaves the second "Cafe" row untouched
        viewModel.updateExpenseTag(todayItem, "Client", applyToMatchingMerchant = false)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals("Client", fakeExpenseDao.expensesFlow.value.first { it.id == 1 }.tag)
        assertEquals(null, fakeExpenseDao.expensesFlow.value.first { it.id == 2 }.tag)

        // Notes update + search matching notes
        viewModel.updateExpenseNotes(todayItem, "Lunch with Alex")
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals("Lunch with Alex", fakeExpenseDao.expensesFlow.value.first { it.id == 1 }.notes)

        viewModel.updateSearchQuery("Alex")
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf(1), viewModel.filteredExpenses.value.map { it.id })

        j1.cancel(); j2.cancel(); j3.cancel()
    }

    @Test
    fun testV3FeaturesSortRenameTagMerchantCategoryAndSettings() = runTest {
        val fakeExpenseDao = FakeExpenseDao()
        val fakeCategoryDao = FakeCategoryDao()
        val repository = ExpenseRepository(fakeExpenseDao, fakeCategoryDao)

        val now = System.currentTimeMillis()
        val veetables = Category(20, "Veetables", 0xFF66BB6A.toInt())
        fakeCategoryDao.categoriesFlow.value = listOf(veetables)

        val e1 = Expense(1, 200.0, now - 1000L, "XX717", "Local Vegg", categoryId = 20, tag = "Grocerys")
        val e2 = Expense(2, 800.0, now, "XX717", "local vegg", categoryId = 20, tag = "grocerys")
        val e3 = Expense(3, 50.0, now - 2000L, "XX717", "Tea", categoryId = null, tag = "Daily")
        fakeExpenseDao.expensesFlow.value = listOf(e1, e2, e3)

        val viewModel = ExpenseViewModel(repository, ioDispatcher = testDispatcher, computeDispatcher = testDispatcher)
        val j1 = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.filteredExpenses.collect {} }
        val j2 = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.allExpenses.collect {} }
        val j3 = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.allCategories.collect {} }
        testDispatcher.scheduler.advanceUntilIdle()

        // Sort order toggle
        viewModel.setSortOrder(com.example.myfinance.util.SortOrder.HIGHEST)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf(2, 1, 3), viewModel.filteredExpenses.value.map { it.id })

        viewModel.setSortOrder(com.example.myfinance.util.SortOrder.LOWEST)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf(3, 1, 2), viewModel.filteredExpenses.value.map { it.id })

        // Rename category (fix typo)
        viewModel.updateCategory(veetables.copy(name = "Vegetables"))
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals("Vegetables", fakeCategoryDao.categoriesFlow.value.first { it.id == 20 }.name)

        // Rename/merge tag everywhere
        viewModel.renameOrMergeTag("Grocerys", "Groceries")
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals("Groceries", fakeExpenseDao.expensesFlow.value.first { it.id == 1 }.tag)
        assertEquals("Groceries", fakeExpenseDao.expensesFlow.value.first { it.id == 2 }.tag)
        assertEquals("Daily", fakeExpenseDao.expensesFlow.value.first { it.id == 3 }.tag)

        // Bulk rename merchant name
        viewModel.updateExpenseMerchant(e1, "Fresh Veggie Mart", applyToMatchingMerchant = true)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals("Fresh Veggie Mart", fakeExpenseDao.expensesFlow.value.first { it.id == 1 }.merchantName)
        assertEquals("Fresh Veggie Mart", fakeExpenseDao.expensesFlow.value.first { it.id == 2 }.merchantName)

        // Single-row merchant rename leaves other row untouched
        viewModel.updateExpenseMerchant(
            fakeExpenseDao.expensesFlow.value.first { it.id == 1 },
            "Corner Stall",
            applyToMatchingMerchant = false
        )
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals("Corner Stall", fakeExpenseDao.expensesFlow.value.first { it.id == 1 }.merchantName)
        assertEquals("Fresh Veggie Mart", fakeExpenseDao.expensesFlow.value.first { it.id == 2 }.merchantName)

        // Budget & App Lock settings state
        viewModel.setMonthlyBudget(45000.0)
        assertEquals(45000.0, viewModel.monthlyBudget.value, 0.01)
        viewModel.setAppLockEnabled(false)
        assertEquals(false, viewModel.isAppLockEnabled.value)

        // Delete category clears filter if selected
        viewModel.selectCategoryFilter(20)
        viewModel.deleteCategory(veetables)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(null, viewModel.selectedCategoryFilter.value)
        assertEquals(true, fakeCategoryDao.categoriesFlow.value.none { it.id == 20 })

        j1.cancel(); j2.cancel(); j3.cancel()
    }

    @Test
    fun testLearnedMerchantDefaultsInheritTypeCategoryTagAndSurviveReparse() = runTest {
        val fakeExpenseDao = FakeExpenseDao()
        val fakeCategoryDao = FakeCategoryDao()
        val repository = ExpenseRepository(fakeExpenseDao, fakeCategoryDao)

        val investCat = Category(11, "Investment", 0xFF5C6BC0.toInt())
        fakeCategoryDao.categoriesFlow.value = listOf(investCat)

        val yesterday = System.currentTimeMillis() - 86_400_000L
        val existingZarivault = Expense(
            id = 1,
            amount = 51.0,
            date = yesterday,
            account = "XX717",
            merchantName = "Zarivault",
            categoryId = 11,
            paymentMode = "UPI",
            transactionType = Expense.TYPE_INVESTMENT,
            tag = "DigiGold",
            smsRawContent = "ICICI Bank Acct XX717 debited for Rs 51.00 on 01-Jan-27; Zarivault credited. UPI:111111111111."
        )
        fakeExpenseDao.expensesFlow.value = listOf(existingZarivault)

        // 1. Reparse on next app launch MUST preserve user-chosen INVESTMENT, categoryId=11, and tag="DigiGold"
        repository.reparseExistingSmsTransactions()
        val afterReparse = fakeExpenseDao.expensesFlow.value.first { it.id == 1 }
        assertEquals(Expense.TYPE_INVESTMENT, afterReparse.transactionType)
        assertEquals(11, afterReparse.categoryId)
        assertEquals("DigiGold", afterReparse.tag)

        // 2. A brand-new incoming SMS for "Zarivault" MUST automatically inherit INVESTMENT, categoryId=11, and "DigiGold"
        val incomingRaw = Expense(
            amount = 51.0,
            date = System.currentTimeMillis(),
            account = "XX717",
            merchantName = "zarivault",
            paymentMode = "UPI",
            transactionType = Expense.TYPE_EXPENSE,
            smsRawContent = "ICICI Bank Acct XX717 debited for Rs 51.00 on 02-Jan-27; zarivault credited. UPI:222222222222."
        )
        val enriched = repository.applyLearnedMerchantDefaults(incomingRaw, autoCategoryId = null)
        assertEquals(Expense.TYPE_INVESTMENT, enriched.transactionType)
        assertEquals(11, enriched.categoryId)
        assertEquals("DigiGold", enriched.tag)

        // 3. A genuine Refund credit SMS MUST NOT be turned into INVESTMENT by a merchant rule
        val refundSms = Expense(
            amount = 51.0,
            date = System.currentTimeMillis() + 1000L,
            account = "XX717",
            merchantName = "Zarivault",
            paymentMode = "UPI",
            transactionType = Expense.TYPE_INCOME,
            smsRawContent = "Refund of Rs 51.00 credited back from Zarivault."
        )
        val enrichedRefund = repository.applyLearnedMerchantDefaults(refundSms, autoCategoryId = 9)
        assertEquals(Expense.TYPE_INCOME, enrichedRefund.transactionType)
        assertEquals(9, enrichedRefund.categoryId)
        assertEquals(null, enrichedRefund.tag)

        // 4. Bulk type update updates all matching rows
        val secondRow = enriched.copy(id = 2, transactionType = Expense.TYPE_EXPENSE)
        fakeExpenseDao.expensesFlow.value = listOf(existingZarivault, secondRow)
        val viewModel = ExpenseViewModel(repository, ioDispatcher = testDispatcher, computeDispatcher = testDispatcher)
        viewModel.updateExpenseType(existingZarivault, Expense.TYPE_TRANSFER, applyToMatchingMerchant = true)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(Expense.TYPE_TRANSFER, fakeExpenseDao.expensesFlow.value.first { it.id == 1 }.transactionType)
        assertEquals(Expense.TYPE_TRANSFER, fakeExpenseDao.expensesFlow.value.first { it.id == 2 }.transactionType)
    }
}
