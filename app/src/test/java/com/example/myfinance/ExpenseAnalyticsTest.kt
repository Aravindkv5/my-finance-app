package com.example.myfinance

import com.example.myfinance.data.Category
import com.example.myfinance.data.Expense
import com.example.myfinance.util.ExpenseAnalytics
import com.example.myfinance.util.SortOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ExpenseAnalyticsTest {

    private fun dateAt(monthZeroBased: Int, day: Int = 15, year: Int = 2026): Long {
        return Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 12)
        }.timeInMillis
    }

    @Test
    fun testSortExpensesNewestHighestLowest() {
        val e1 = Expense(id = 1, amount = 500.0, date = 1000L, account = "HDFC", merchantName = "A")
        val e2 = Expense(id = 2, amount = 100.0, date = 3000L, account = "HDFC", merchantName = "B")
        val e3 = Expense(id = 3, amount = 900.0, date = 2000L, account = "HDFC", merchantName = "C")
        val list = listOf(e1, e2, e3)

        assertEquals(listOf(2, 3, 1), ExpenseAnalytics.sortExpenses(list, SortOrder.NEWEST).map { it.id })
        assertEquals(listOf(3, 1, 2), ExpenseAnalytics.sortExpenses(list, SortOrder.HIGHEST).map { it.id })
        assertEquals(listOf(2, 1, 3), ExpenseAnalytics.sortExpenses(list, SortOrder.LOWEST).map { it.id })
    }

    @Test
    fun testComputeMonthlyTrendAndMoMDelta() {
        val now = dateAt(Calendar.MAY, 20)
        val categories = listOf(Category(id = 1, name = "Food"), Category(id = 11, name = "Investment"))
        val expenses = listOf(
            // May 2026: 1500 expense, 5000 investment
            Expense(id = 1, amount = 1500.0, date = dateAt(Calendar.MAY, 5), account = "HDFC", merchantName = "Swiggy", categoryId = 1),
            Expense(id = 2, amount = 5000.0, date = dateAt(Calendar.MAY, 10), account = "HDFC", merchantName = "Zerodha", categoryId = 11, transactionType = Expense.TYPE_INVESTMENT),
            // April 2026: 1000 net (1200 expense - 200 refund)
            Expense(id = 3, amount = 1200.0, date = dateAt(Calendar.APRIL, 8), account = "HDFC", merchantName = "Amazon", categoryId = 1),
            Expense(id = 4, amount = 200.0, date = dateAt(Calendar.APRIL, 12), account = "HDFC", merchantName = "Amazon refund", categoryId = null, transactionType = Expense.TYPE_INCOME, smsRawContent = "Refund credited Rs 200")
        )

        val trend = ExpenseAnalytics.computeMonthlyTrend(expenses, categories, months = 6, nowMillis = now)
        assertEquals(6, trend.size)
        assertEquals("May", trend.last().label)
        assertEquals(1500.0, trend.last().expenseTotal, 0.01)
        assertEquals(5000.0, trend.last().investmentTotal, 0.01)
        assertEquals("Apr", trend[4].label)
        assertEquals(1000.0, trend[4].expenseTotal, 0.01)

        val delta = ExpenseAnalytics.computeMonthOverMonthDeltaPercent(expenses, categories, nowMillis = now)
        assertEquals(50, delta)
    }

    @Test
    fun testComputeMoMDeltaNullWhenPreviousMonthZero() {
        val now = dateAt(Calendar.MAY, 20)
        val expenses = listOf(
            Expense(id = 1, amount = 500.0, date = dateAt(Calendar.MAY, 5), account = "HDFC", merchantName = "Swiggy")
        )
        assertNull(ExpenseAnalytics.computeMonthOverMonthDeltaPercent(expenses, emptyList(), nowMillis = now))
    }

    @Test
    fun testComputeRecurringBillsDetectsSubscriptionsAndIgnoresOneOffs() {
        val now = dateAt(Calendar.MAY, 20)
        val expenses = listOf(
            // Netflix recurring across 3 months
            Expense(id = 1, amount = 649.0, date = dateAt(Calendar.MARCH, 5), account = "Axis", merchantName = "Netflix", paymentMode = "CARD"),
            Expense(id = 2, amount = 649.0, date = dateAt(Calendar.APRIL, 5), account = "Axis", merchantName = "Netflix", paymentMode = "CARD"),
            Expense(id = 3, amount = 649.0, date = dateAt(Calendar.MAY, 5), account = "Axis", merchantName = "Netflix", paymentMode = "CARD"),
            // Wildly varying merchant (should NOT be flagged)
            Expense(id = 4, amount = 150.0, date = dateAt(Calendar.APRIL, 10), account = "HDFC", merchantName = "Flipkart"),
            Expense(id = 5, amount = 4500.0, date = dateAt(Calendar.MAY, 10), account = "HDFC", merchantName = "Flipkart"),
            // Same month twice (should NOT be flagged)
            Expense(id = 6, amount = 250.0, date = dateAt(Calendar.MAY, 1), account = "HDFC", merchantName = "Swiggy"),
            Expense(id = 7, amount = 250.0, date = dateAt(Calendar.MAY, 12), account = "HDFC", merchantName = "Swiggy"),
            // Cancelled expense should NOT count
            Expense(id = 8, amount = 499.0, date = dateAt(Calendar.APRIL, 2), account = "HDFC", merchantName = "Spotify", status = Expense.STATUS_CANCELLED),
            Expense(id = 9, amount = 499.0, date = dateAt(Calendar.MAY, 2), account = "HDFC", merchantName = "Spotify")
        )

        val bills = ExpenseAnalytics.computeRecurringBills(expenses, nowMillis = now)
        assertEquals(1, bills.size)
        assertEquals("Netflix", bills[0].merchantName)
        assertEquals(649.0, bills[0].averageAmount, 0.01)
        assertEquals(3, bills[0].occurrenceCount)
    }

    @Test
    fun testComputeUncategorizedGroupsIncludingOrphanedCategoryIds() {
        val validIds = setOf(1, 2)
        val expenses = listOf(
            Expense(id = 1, amount = 300.0, date = 1000L, account = "HDFC", merchantName = "Zarivault", categoryId = null),
            Expense(id = 2, amount = 700.0, date = 2000L, account = "HDFC", merchantName = "zarivault", categoryId = 999),
            Expense(id = 3, amount = 150.0, date = 1500L, account = "HDFC", merchantName = "FreshMart", categoryId = null),
            Expense(id = 4, amount = 2000.0, date = 2500L, account = "HDFC", merchantName = "Uber", categoryId = 1)
        )

        val groups = ExpenseAnalytics.computeUncategorizedGroups(expenses, validIds)
        assertEquals(2, groups.size)
        assertTrue(groups[0].merchantName.equals("zarivault", ignoreCase = true))
        assertEquals(2, groups[0].count)
        assertEquals(1000.0, groups[0].totalAmount, 0.01)
        assertEquals(listOf(2, 1), groups[0].expenses.map { it.id })
        assertEquals("FreshMart", groups[1].merchantName)
        assertEquals(1, groups[1].count)
        assertEquals(listOf(3), groups[1].expenses.map { it.id })
    }

    @Test
    fun testLastMonthTimeframeAndMonthlySummaryExcludeTransfers() {
        val now = dateAt(Calendar.JANUARY, 2, 2027)
        val food = Category(1, "Food", 0xFFEF5350.toInt())
        val invest = Category(11, "Investment", 0xFF5C6BC0.toInt())
        val atm = Category(12, "ATM Withdrawal", 0xFF546E7A.toInt())
        val categories = listOf(food, invest, atm)

        val expenses = listOf(
            // Nov 2026: 1000 expense
            Expense(1, 1000.0, dateAt(Calendar.NOVEMBER, 15, 2026), "HDFC", "Store", categoryId = 1),
            // Dec 2026: 2500 expense, 500 refund, 5000 ATM withdrawal (TRANSFER), 3000 SIP, 50000 salary
            Expense(2, 2500.0, dateAt(Calendar.DECEMBER, 10, 2026), "HDFC", "Swiggy", categoryId = 1, paymentMode = "UPI"),
            Expense(3, 500.0, dateAt(Calendar.DECEMBER, 12, 2026), "HDFC", "Refund", categoryId = 9, transactionType = Expense.TYPE_INCOME, smsRawContent = "Refund credited Rs 500"),
            Expense(4, 5000.0, dateAt(Calendar.DECEMBER, 14, 2026), "HDFC", "ATM Cash Withdrawal", categoryId = 12, paymentMode = "CASH", transactionType = Expense.TYPE_TRANSFER),
            Expense(5, 3000.0, dateAt(Calendar.DECEMBER, 15, 2026), "HDFC", "Zerodha", categoryId = 11, transactionType = Expense.TYPE_INVESTMENT),
            Expense(6, 50000.0, dateAt(Calendar.DECEMBER, 1, 2026), "HDFC", "Salary", transactionType = Expense.TYPE_INCOME),
            // Jan 2027: 400 expense (should NOT appear in LAST_MONTH)
            Expense(7, 400.0, dateAt(Calendar.JANUARY, 1, 2027), "HDFC", "Tea", categoryId = 1)
        )

        val lastMonthRows = ExpenseAnalytics.filterByTimeframe(
            expenses,
            com.example.myfinance.ui.viewmodel.Timeframe.LAST_MONTH,
            2026 to Calendar.DECEMBER,
            nowMillis = now
        )
        assertEquals(listOf(2, 3, 4, 5, 6), lastMonthRows.map { it.id })

        val summary = ExpenseAnalytics.computeMonthlySummary(expenses, categories, 2026, Calendar.DECEMBER, nowMillis = now)
        assertEquals("December 2026", summary.label)
        assertEquals(2000.0, summary.totalExpenses, 0.01) // 2500 - 500 refund; 5000 ATM transfer excluded
        assertEquals(500.0, summary.totalRefunds, 0.01)
        assertEquals(5000.0, summary.totalTransfers, 0.01)
        assertEquals(3000.0, summary.totalInvestments, 0.01)
        assertEquals(50000.0, summary.totalIncome, 0.01)
        assertEquals(45000.0, summary.netSavings, 0.01) // 50000 - 2000 - 3000
        assertEquals(100, summary.momDeltaPercent) // 2000 vs 1000
    }

    @Test
    fun testAtmCashWithdrawalSmsClassifiedAsTransfer() {
        val sms1 = "Rs 5000.00 withdrawn from ATM at Chennai using Debit Card ending 4321. Avl Bal Rs 24000."
        val parsed1 = com.example.myfinance.util.SmsTransactionParser.parse(sms1, "AD-HDFCBK", 1700000000000L)
        assertEquals(Expense.TYPE_TRANSFER, parsed1?.transactionType)
        assertEquals("CASH", parsed1?.paymentMode)
        assertEquals(
            "ATM Withdrawal",
            com.example.myfinance.util.SmsTransactionParser.autoCategorizeName(
                parsed1?.merchantName.orEmpty(),
                sms1,
                parsed1?.transactionType.orEmpty()
            )
        )

        val sms2 = "Your A/c XX717 debited by Rs.2000.00 on 28-Dec-26 - ATM Cash WDL."
        val parsed2 = com.example.myfinance.util.SmsTransactionParser.parse(sms2, "AX-ICICIT", 1700000000000L)
        assertEquals(Expense.TYPE_TRANSFER, parsed2?.transactionType)
        assertEquals("CASH", parsed2?.paymentMode)
    }

    @Test
    fun testDetectPotentialSelfTransfersAndCashWalletAndMerchantRules() {
        val base = dateAt(Calendar.JANUARY, 2, 2027)
        val categories = listOf(
            Category(7, "Salary", 0xFF4CAF50.toInt()),
            Category(9, "Refund", 0xFF26C6DA.toInt()),
            Category(11, "Investment", 0xFF5C6BC0.toInt())
        )
        val expenses = listOf(
            // True self-transfer pair within 2 minutes
            Expense(1, 27339.75, base, "XX717", "Unknown Merchant", transactionType = Expense.TYPE_EXPENSE),
            Expense(2, 27339.75, base + 120_000L, "XX888", "Income Source", transactionType = Expense.TYPE_INCOME),
            // Refund pair should NOT be flagged as self-transfer
            Expense(3, 999.0, base, "XX717", "Amazon", transactionType = Expense.TYPE_EXPENSE),
            Expense(4, 999.0, base + 60_000L, "XX717", "Amazon Refund", categoryId = 9, transactionType = Expense.TYPE_INCOME, smsRawContent = "Refund credited Rs 999"),
            // Salary pair > 30 min apart should NOT be flagged
            Expense(5, 50000.0, base, "XX717", "Employer", categoryId = 7, transactionType = Expense.TYPE_INCOME),
            Expense(6, 50000.0, base + 2L * 3600_000L, "XX717", "Big Spend", transactionType = Expense.TYPE_EXPENSE),
            // Cash wallet: Rs 5000 ATM withdrawn, Rs 1200 manual cash spent -> Rs 3800 on hand
            Expense(7, 5000.0, base, "XX717", "ATM Cash Withdrawal", paymentMode = "CASH", transactionType = Expense.TYPE_TRANSFER),
            Expense(8, 1200.0, base, "Cash", "Local Market", paymentMode = "CASH", transactionType = Expense.TYPE_EXPENSE),
            // Learned merchant rule (Zarivault)
            Expense(9, 51.0, base, "XX717", "Zarivault", categoryId = 11, transactionType = Expense.TYPE_INVESTMENT, tag = "DigiGold"),
            Expense(10, 51.0, base - 86_400_000L, "XX717", "zarivault", categoryId = 11, transactionType = Expense.TYPE_INVESTMENT, tag = "DigiGold")
        )

        val pairs = ExpenseAnalytics.detectPotentialSelfTransfers(expenses, categories)
        assertEquals(1, pairs.size)
        assertEquals(1, pairs[0].debit.id)
        assertEquals(2, pairs[0].credit.id)

        val wallet = ExpenseAnalytics.computeCashWalletSummary(expenses)
        assertEquals(5000.0, wallet.totalWithdrawn, 0.01)
        assertEquals(1200.0, wallet.totalCashSpent, 0.01)
        assertEquals(3800.0, wallet.estimatedOnHand, 0.01)

        val rules = ExpenseAnalytics.computeLearnedMerchantRules(expenses)
        val zari = rules.firstOrNull { it.merchantName.equals("Zarivault", ignoreCase = true) }
        assertEquals(Expense.TYPE_INVESTMENT, zari?.transactionType)
        assertEquals(11, zari?.categoryId)
        assertEquals("DigiGold", zari?.tag)
        assertEquals(2, zari?.matchCount)
    }
}
