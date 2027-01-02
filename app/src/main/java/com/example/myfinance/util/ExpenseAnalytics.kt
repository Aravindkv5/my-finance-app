package com.example.myfinance.util

import com.example.myfinance.data.Category
import com.example.myfinance.data.Expense
import com.example.myfinance.ui.viewmodel.CategoryBreakdown
import com.example.myfinance.ui.viewmodel.EntityPeriodSummary
import com.example.myfinance.ui.viewmodel.ExpenseViewModel
import com.example.myfinance.ui.viewmodel.PaymentModeBreakdown
import com.example.myfinance.ui.viewmodel.PeriodStat
import com.example.myfinance.ui.viewmodel.Timeframe
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class SortOrder(val label: String) {
    NEWEST("Newest"),
    HIGHEST("Highest"),
    LOWEST("Lowest")
}

data class MonthlyTrendPoint(
    val label: String,
    val year: Int,
    val month: Int,
    val expenseTotal: Double,
    val investmentTotal: Double,
    val incomeTotal: Double
)

data class RecurringBill(
    val merchantName: String,
    val averageAmount: Double,
    val occurrenceCount: Int,
    val lastDateMillis: Long,
    val nextExpectedMillis: Long,
    val paymentMode: String,
    val categoryId: Int?
)

data class MerchantGroup(
    val merchantName: String,
    val count: Int,
    val totalAmount: Double,
    val sampleExpense: Expense,
    val expenses: List<Expense> = emptyList()
)

data class MonthlySummary(
    val year: Int,
    val month: Int,
    val label: String,
    val totalExpenses: Double,
    val grossExpenses: Double,
    val totalRefunds: Double,
    val totalIncome: Double,
    val totalInvestments: Double,
    val totalTransfers: Double,
    val netSavings: Double,
    val transactionCount: Int,
    val expenseCount: Int,
    val averageDailySpend: Double,
    val highestExpense: Expense?,
    val momDeltaPercent: Int?,
    val topCategories: List<CategoryBreakdown>,
    val paymentModeBreakdowns: List<PaymentModeBreakdown>
)

object ExpenseAnalytics {

    private val REFUND_REGEX = Regex(
        """(?i)\b(refund|refunded|reversal|reversed|cancelled|canceled|chargeback|credited\s+back)\b"""
    )

    private val TAG_PALETTE = listOf(
        0xFF5C6BC0.toInt(),
        0xFF26A69A.toInt(),
        0xFFEC407A.toInt(),
        0xFFFFA726.toInt(),
        0xFF42A5F5.toInt(),
        0xFFAB47BC.toInt()
    )

    private val PERIODS_CONFIG = listOf(
        Timeframe.THIS_MONTH to "This Month",
        Timeframe.LAST_3_MONTHS to "3 Months",
        Timeframe.LAST_6_MONTHS to "6 Months",
        Timeframe.LAST_1_YEAR to "1 Year",
        Timeframe.ALL to "All Time"
    )

    fun currentYearMonth(nowMillis: Long = System.currentTimeMillis()): Pair<Int, Int> {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
    }

    fun filterByTimeframe(
        expenses: List<Expense>,
        timeframe: Timeframe,
        customYearMonth: Pair<Int, Int>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<Expense> {
        return when (timeframe) {
            Timeframe.ALL -> expenses
            Timeframe.THIS_MONTH -> {
                val startOfMonth = startOfMonthMillis(nowMillis, monthOffset = 0)
                expenses.filter { it.date >= startOfMonth }
            }
            Timeframe.LAST_MONTH -> {
                val startOfPrev = startOfMonthMillis(nowMillis, monthOffset = -1)
                val startOfCurr = startOfMonthMillis(nowMillis, monthOffset = 0)
                expenses.filter { it.date in startOfPrev until startOfCurr }
            }
            Timeframe.LAST_3_MONTHS -> {
                val startOfThreeMonths = startOfMonthMillis(nowMillis, monthOffset = -2)
                expenses.filter { it.date >= startOfThreeMonths }
            }
            Timeframe.LAST_6_MONTHS -> {
                val startOfSixMonths = startOfMonthMillis(nowMillis, monthOffset = -5)
                expenses.filter { it.date >= startOfSixMonths }
            }
            Timeframe.LAST_1_YEAR -> {
                val startOfYear = startOfMonthMillis(nowMillis, monthOffset = -11)
                expenses.filter { it.date >= startOfYear }
            }
            Timeframe.CUSTOM_MONTH -> {
                val (year, month) = customYearMonth
                val start = monthStartMillis(year, month)
                val end = Calendar.getInstance().apply {
                    clear()
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month)
                    set(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.MONTH, 1)
                }.timeInMillis
                expenses.filter { it.date in start until end }
            }
        }
    }

    fun sortExpenses(expenses: List<Expense>, sortOrder: SortOrder): List<Expense> {
        return when (sortOrder) {
            SortOrder.NEWEST -> expenses.sortedByDescending { it.date }
            SortOrder.HIGHEST -> expenses.sortedWith(
                compareByDescending<Expense> { it.amount }.thenByDescending { it.date }
            )
            SortOrder.LOWEST -> expenses.sortedWith(
                compareBy<Expense> { it.amount }.thenByDescending { it.date }
            )
        }
    }

    fun isRefundTransaction(expense: Expense, categoryMap: Map<Int, Category>): Boolean {
        if (expense.status == Expense.STATUS_CANCELLED || expense.status == Expense.STATUS_REFUNDED) {
            return false
        }
        val catName = expense.categoryId?.let { categoryMap[it]?.name }
        return catName.equals("Refund", ignoreCase = true) ||
            REFUND_REGEX.containsMatchIn(expense.merchantName.orEmpty()) ||
            REFUND_REGEX.containsMatchIn(expense.smsRawContent.orEmpty())
    }

    /**
     * Computes net expense total for a slice of transactions (gross completed expenses minus
     * unmatched refund SMS so manually cancelled/refunded expenses are never double-deducted).
     */
    fun computeNetExpenseTotal(
        slice: List<Expense>,
        categoryMap: Map<Int, Category>
    ): Double {
        val allIncomeList = slice.filter { it.transactionType == Expense.TYPE_INCOME }
        val allExpenseList = slice.filter { it.transactionType == Expense.TYPE_EXPENSE }
        val (manualExcludedExpenses, completedExpenses) = allExpenseList.partition {
            it.status == Expense.STATUS_CANCELLED || it.status == Expense.STATUS_REFUNDED
        }
        val refundList = allIncomeList.filter { isRefundTransaction(it, categoryMap) }

        val pairedManualIds = mutableSetOf<Int>()
        val remainingRefunds = mutableListOf<Expense>()
        for (refund in refundList) {
            val manualMatch = manualExcludedExpenses.firstOrNull { exp ->
                exp.id !in pairedManualIds && abs(exp.amount - refund.amount) < 0.01
            }
            if (manualMatch != null) {
                pairedManualIds.add(manualMatch.id)
            } else {
                remainingRefunds.add(refund)
            }
        }
        val grossExpenses = completedExpenses.sumOf { it.amount }
        val totalRefunds = remainingRefunds.sumOf { it.amount }
        return (grossExpenses - totalRefunds).coerceAtLeast(0.0)
    }

    /**
     * Returns percentage change of [targetYearMonth] (defaults to current month) net expense
     * vs the immediately preceding calendar month. Returns null when previous month is 0.
     */
    fun computeMonthOverMonthDeltaPercent(
        expenses: List<Expense>,
        categories: List<Category>,
        nowMillis: Long = System.currentTimeMillis(),
        targetYearMonth: Pair<Int, Int>? = null
    ): Int? {
        val categoryMap = categories.associateBy { it.id }
        val (currYear, currMonth) = targetYearMonth ?: currentYearMonth(nowMillis)
        val prevCal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, currYear)
            set(Calendar.MONTH, currMonth)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, -1)
        }
        val prevYear = prevCal.get(Calendar.YEAR)
        val prevMonth = prevCal.get(Calendar.MONTH)

        val currentSlice = filterByTimeframe(expenses, Timeframe.CUSTOM_MONTH, currYear to currMonth, nowMillis)
        val prevSlice = filterByTimeframe(expenses, Timeframe.CUSTOM_MONTH, prevYear to prevMonth, nowMillis)

        val prevNet = computeNetExpenseTotal(prevSlice, categoryMap)
        if (prevNet <= 0.0) return null
        val currNet = computeNetExpenseTotal(currentSlice, categoryMap)
        return (((currNet - prevNet) / prevNet) * 100.0).roundToInt()
    }

    /**
     * Computes a complete monthly financial summary for the specified calendar month.
     */
    fun computeMonthlySummary(
        expenses: List<Expense>,
        categories: List<Category>,
        year: Int,
        month: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): MonthlySummary {
        val categoryMap = categories.associateBy { it.id }
        val slice = filterByTimeframe(expenses, Timeframe.CUSTOM_MONTH, year to month, nowMillis)

        val allIncomeList = slice.filter { it.transactionType == Expense.TYPE_INCOME }
        val allInvestmentList = slice.filter { it.transactionType == Expense.TYPE_INVESTMENT }
        val allTransferList = slice.filter { it.transactionType == Expense.TYPE_TRANSFER }
        val allExpenseList = slice.filter { it.transactionType == Expense.TYPE_EXPENSE }

        val (manualExcluded, completedExpenses) = allExpenseList.partition {
            it.status == Expense.STATUS_CANCELLED || it.status == Expense.STATUS_REFUNDED
        }
        val (refundList, incomeList) = allIncomeList.partition { isRefundTransaction(it, categoryMap) }

        val pairedManualIds = mutableSetOf<Int>()
        val remainingRefunds = mutableListOf<Expense>()
        for (refund in refundList) {
            val manualMatch = manualExcluded.firstOrNull { exp ->
                exp.id !in pairedManualIds && abs(exp.amount - refund.amount) < 0.01
            }
            if (manualMatch != null) {
                pairedManualIds.add(manualMatch.id)
            } else {
                remainingRefunds.add(refund)
            }
        }

        val matchedExpenseIds = mutableSetOf<Int>()
        for (refund in remainingRefunds) {
            val match = completedExpenses.firstOrNull { exp ->
                exp.id !in matchedExpenseIds && abs(exp.amount - refund.amount) < 0.01
            }
            if (match != null) {
                matchedExpenseIds.add(match.id)
            }
        }

        val activeExpenses = completedExpenses.filter { it.id !in matchedExpenseIds }
        val grossExpenses = completedExpenses.sumOf { it.amount }
        val totalRefunds = remainingRefunds.sumOf { it.amount }
        val totalExpenses = (grossExpenses - totalRefunds).coerceAtLeast(0.0)
        val totalIncome = incomeList.filter { it.status == Expense.STATUS_COMPLETED }.sumOf { it.amount }
        val totalInvestments = allInvestmentList.filter { it.status == Expense.STATUS_COMPLETED }.sumOf { it.amount }
        val totalTransfers = allTransferList.filter { it.status == Expense.STATUS_COMPLETED }.sumOf { it.amount }
        val netSavings = totalIncome - totalExpenses - totalInvestments

        val monthCal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val label = SimpleDateFormat("MMMM yyyy", Locale.US).format(Date(monthCal.timeInMillis))

        val (currY, currM) = currentYearMonth(nowMillis)
        val daysInMonth = if (year == currY && month == currM) {
            Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        } else {
            monthCal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        }
        val avgDaily = totalExpenses / daysInMonth

        val topCategories = activeExpenses
            .groupBy { it.categoryId }
            .mapNotNull { (catId, catItems) ->
                val sum = catItems.sumOf { it.amount }
                if (sum <= 0.0) return@mapNotNull null
                val cat = catId?.let { categoryMap[it] } ?: Category(
                    id = ExpenseViewModel.UNCATEGORIZED_CATEGORY_ID,
                    name = "Uncategorized",
                    color = 0xFF9E9E9E.toInt()
                )
                CategoryBreakdown(
                    category = cat,
                    totalAmount = sum,
                    percentage = if (totalExpenses > 0.0) (sum / totalExpenses).toFloat() else 0f,
                    transactionCount = catItems.size
                )
            }
            .sortedByDescending { it.totalAmount }
            .take(5)

        val paymentModes = listOf("UPI", "CARD", "CASH").map { mode ->
            val items = activeExpenses.filter { it.paymentMode.equals(mode, ignoreCase = true) }
            val sum = items.sumOf { it.amount }
            PaymentModeBreakdown(
                mode = mode,
                totalAmount = sum,
                percentage = if (totalExpenses > 0.0) (sum / totalExpenses).toFloat() else 0f,
                transactionCount = items.size
            )
        }.sortedByDescending { it.totalAmount }

        return MonthlySummary(
            year = year,
            month = month,
            label = label,
            totalExpenses = totalExpenses,
            grossExpenses = grossExpenses,
            totalRefunds = totalRefunds,
            totalIncome = totalIncome,
            totalInvestments = totalInvestments,
            totalTransfers = totalTransfers,
            netSavings = netSavings,
            transactionCount = slice.size,
            expenseCount = activeExpenses.size,
            averageDailySpend = avgDaily,
            highestExpense = activeExpenses.maxByOrNull { it.amount },
            momDeltaPercent = computeMonthOverMonthDeltaPercent(expenses, categories, nowMillis, year to month),
            topCategories = topCategories,
            paymentModeBreakdowns = paymentModes
        )
    }

    /**
     * Returns chronological monthly totals (oldest -> newest) for the last [months] calendar months.
     */
    fun computeMonthlyTrend(
        expenses: List<Expense>,
        categories: List<Category>,
        months: Int = 6,
        nowMillis: Long = System.currentTimeMillis()
    ): List<MonthlyTrendPoint> {
        if (months <= 0) return emptyList()
        val categoryMap = categories.associateBy { it.id }
        val labelFormat = SimpleDateFormat("MMM", Locale.US)

        return (months - 1 downTo 0).map { offset ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.MONTH, -offset)
            }
            val year = cal.get(Calendar.YEAR)
            val month = cal.get(Calendar.MONTH)
            val slice = filterByTimeframe(expenses, Timeframe.CUSTOM_MONTH, year to month, nowMillis)

            val expenseNet = computeNetExpenseTotal(slice, categoryMap)
            val investmentTotal = slice
                .filter { it.status == Expense.STATUS_COMPLETED && it.transactionType == Expense.TYPE_INVESTMENT }
                .sumOf { it.amount }
            val incomeTotal = slice
                .filter {
                    it.status == Expense.STATUS_COMPLETED &&
                        it.transactionType == Expense.TYPE_INCOME &&
                        !isRefundTransaction(it, categoryMap)
                }
                .sumOf { it.amount }

            MonthlyTrendPoint(
                label = labelFormat.format(Date(cal.timeInMillis)),
                year = year,
                month = month,
                expenseTotal = expenseNet,
                investmentTotal = investmentTotal,
                incomeTotal = incomeTotal
            )
        }
    }

    /**
     * Auto-detects recurring monthly debits / subscriptions: completed non-generic EXPENSE or
     * INVESTMENT merchants occurring across >= 2 distinct calendar months with similar amounts
     * (within ±20% or ±₹50 of the merchant's average).
     */
    fun computeRecurringBills(
        expenses: List<Expense>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<RecurringBill> {
        val candidates = expenses.filter { exp ->
            val merchant = exp.merchantName?.trim()
            exp.status == Expense.STATUS_COMPLETED &&
                (exp.transactionType == Expense.TYPE_EXPENSE || exp.transactionType == Expense.TYPE_INVESTMENT) &&
                !merchant.isNullOrBlank() &&
                !SmsTransactionParser.isGenericMerchant(merchant)
        }

        val grouped = candidates.groupBy { it.merchantName!!.trim().lowercase() }
        val result = mutableListOf<RecurringBill>()

        for ((_, items) in grouped) {
            if (items.size < 2) continue

            val distinctMonths = items.map { exp ->
                val cal = Calendar.getInstance().apply { timeInMillis = exp.date }
                cal.get(Calendar.YEAR) * 12 + cal.get(Calendar.MONTH)
            }.toSet()
            if (distinctMonths.size < 2) continue

            val avg = items.map { it.amount }.average()
            val tolerance = maxOf(50.0, avg * 0.20)
            val allSimilar = items.all { abs(it.amount - avg) <= tolerance }
            if (!allSimilar) continue

            val sortedByDate = items.sortedByDescending { it.date }
            val latest = sortedByDate.first()
            val nextCal = Calendar.getInstance().apply {
                timeInMillis = latest.date
                add(Calendar.MONTH, 1)
            }
            // If that projected date is already in the past, roll forward month by month
            while (nextCal.timeInMillis < nowMillis - 3L * 24L * 60L * 60L * 1000L) {
                nextCal.add(Calendar.MONTH, 1)
            }

            result.add(
                RecurringBill(
                    merchantName = latest.merchantName!!.trim(),
                    averageAmount = avg,
                    occurrenceCount = items.size,
                    lastDateMillis = latest.date,
                    nextExpectedMillis = nextCal.timeInMillis,
                    paymentMode = latest.paymentMode,
                    categoryId = latest.categoryId
                )
            )
        }

        return result.sortedWith(
            compareBy<RecurringBill> { it.nextExpectedMillis }
                .thenByDescending { it.averageAmount }
        )
    }

    /**
     * Groups uncategorized (null or orphaned categoryId) completed expenses by normalized merchant name.
     */
    fun computeUncategorizedGroups(
        expenses: List<Expense>,
        validCategoryIds: Set<Int>
    ): List<MerchantGroup> {
        val uncategorized = expenses.filter { exp ->
            exp.status == Expense.STATUS_COMPLETED &&
                (exp.categoryId == null || exp.categoryId !in validCategoryIds) &&
                !exp.merchantName.isNullOrBlank()
        }

        return uncategorized
            .groupBy { it.merchantName!!.trim().lowercase() }
            .map { (_, items) ->
                val sample = items.maxByOrNull { it.date } ?: items.first()
                MerchantGroup(
                    merchantName = sample.merchantName!!.trim(),
                    count = items.size,
                    totalAmount = items.sumOf { it.amount },
                    sampleExpense = sample,
                    expenses = items.sortedByDescending { it.date }
                )
            }
            .sortedWith(
                compareByDescending<MerchantGroup> { it.totalAmount }
                    .thenByDescending { it.count }
            )
    }

    fun computeCategoryPeriodSummaries(
        expenses: List<Expense>,
        categories: List<Category>,
        uncategorizedCategoryId: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): List<EntityPeriodSummary> {
        val relevant = expenses.filter { it.status == Expense.STATUS_COMPLETED }
        val customYm = currentYearMonth(nowMillis)
        val filteredByPeriod = PERIODS_CONFIG.map { (tf, label) ->
            Triple(tf, label, filterByTimeframe(relevant, tf, customYm, nowMillis))
        }
        val validCategoryIds = categories.map { it.id }.toSet()

        val summaries = categories.map { category ->
            val stats = filteredByPeriod.map { (tf, label, items) ->
                val matches = items.filter { it.categoryId == category.id }
                PeriodStat(
                    label = label,
                    timeframe = tf,
                    totalAmount = matches.sumOf { it.amount },
                    transactionCount = matches.size
                )
            }
            EntityPeriodSummary(
                key = "cat_${category.id}",
                name = category.name,
                colorInt = category.color ?: 0xFF78909C.toInt(),
                isTag = false,
                categoryId = category.id,
                periods = stats
            )
        }.toMutableList()

        val uncatStats = filteredByPeriod.map { (tf, label, items) ->
            val matches = items.filter { it.categoryId == null || it.categoryId !in validCategoryIds }
            PeriodStat(
                label = label,
                timeframe = tf,
                totalAmount = matches.sumOf { it.amount },
                transactionCount = matches.size
            )
        }
        if (uncatStats.last().transactionCount > 0) {
            summaries.add(
                EntityPeriodSummary(
                    key = "cat_$uncategorizedCategoryId",
                    name = "Uncategorized",
                    colorInt = 0xFF9E9E9E.toInt(),
                    isTag = false,
                    categoryId = uncategorizedCategoryId,
                    periods = uncatStats
                )
            )
        }

        return summaries.sortedWith(
            compareByDescending<EntityPeriodSummary> { it.thisMonthAmount }
                .thenByDescending { it.allTimeAmount }
                .thenBy { it.name.lowercase() }
        )
    }

    fun computeTagPeriodSummaries(
        expenses: List<Expense>,
        tags: List<String>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<EntityPeriodSummary> {
        val relevant = expenses.filter { it.status == Expense.STATUS_COMPLETED }
        val customYm = currentYearMonth(nowMillis)
        val filteredByPeriod = PERIODS_CONFIG.map { (tf, label) ->
            Triple(tf, label, filterByTimeframe(relevant, tf, customYm, nowMillis))
        }

        return tags.mapIndexed { index, tag ->
            val stats = filteredByPeriod.map { (tf, label, items) ->
                val matches = items.filter { it.tag?.trim().equals(tag.trim(), ignoreCase = true) }
                PeriodStat(
                    label = label,
                    timeframe = tf,
                    totalAmount = matches.sumOf { it.amount },
                    transactionCount = matches.size
                )
            }
            EntityPeriodSummary(
                key = "tag_${tag.lowercase()}",
                name = tag,
                colorInt = TAG_PALETTE[index % TAG_PALETTE.size],
                isTag = true,
                tagName = tag,
                periods = stats
            )
        }.sortedWith(
            compareByDescending<EntityPeriodSummary> { it.thisMonthAmount }
                .thenByDescending { it.allTimeAmount }
                .thenBy { it.name.lowercase() }
        )
    }

    /**
     * Detects likely own-account self-transfers: pairs of completed EXPENSE and INCOME
     * transactions with the exact same amount occurring within [windowMillis] (default 30 min),
     * excluding genuine refunds, salaries, and cashbacks.
     */
    fun detectPotentialSelfTransfers(
        expenses: List<Expense>,
        categories: List<Category>,
        windowMillis: Long = 30L * 60L * 1000L
    ): List<SelfTransferPair> {
        val categoryMap = categories.associateBy { it.id }
        val completedDebits = expenses
            .filter { it.status == Expense.STATUS_COMPLETED && it.transactionType == Expense.TYPE_EXPENSE }
            .sortedByDescending { it.date }
        val completedCredits = expenses
            .filter {
                it.status == Expense.STATUS_COMPLETED &&
                    it.transactionType == Expense.TYPE_INCOME &&
                    !isRefundTransaction(it, categoryMap) &&
                    categoryMap[it.categoryId]?.name?.lowercase() !in setOf("salary", "cashback")
            }
            .sortedByDescending { it.date }

        val usedCreditIds = mutableSetOf<Int>()
        val pairs = mutableListOf<SelfTransferPair>()

        for (debit in completedDebits) {
            val match = completedCredits.firstOrNull { credit ->
                credit.id !in usedCreditIds &&
                    abs(credit.amount - debit.amount) < 0.01 &&
                    abs(credit.date - debit.date) <= windowMillis
            }
            if (match != null) {
                usedCreditIds.add(match.id)
                pairs.add(SelfTransferPair(debit = debit, credit = match))
            }
        }
        return pairs
    }

    /**
     * Summarizes the user's cash wallet balance from ATM withdrawals (CASH TRANSFER)
     * minus completed manual/tracked cash expenses.
     */
    fun computeCashWalletSummary(expenses: List<Expense>): CashWalletSummary {
        val completed = expenses.filter { it.status == Expense.STATUS_COMPLETED }
        val withdrawn = completed
            .filter {
                it.transactionType == Expense.TYPE_TRANSFER &&
                    it.paymentMode.equals("CASH", ignoreCase = true)
            }
            .sumOf { it.amount }
        val spent = completed
            .filter {
                it.transactionType == Expense.TYPE_EXPENSE &&
                    it.paymentMode.equals("CASH", ignoreCase = true)
            }
            .sumOf { it.amount }
        return CashWalletSummary(
            totalWithdrawn = withdrawn,
            totalCashSpent = spent,
            estimatedOnHand = withdrawn - spent
        )
    }

    /**
     * Lists every merchant that currently has an implicit learned auto-rule (latest completed
     * transaction with a category, tag, or non-EXPENSE type).
     */
    fun computeLearnedMerchantRules(expenses: List<Expense>): List<MerchantRuleSummary> {
        val grouped = expenses
            .filter { exp ->
                val m = exp.merchantName?.trim()
                exp.status == Expense.STATUS_COMPLETED &&
                    !m.isNullOrBlank() &&
                    !SmsTransactionParser.isGenericMerchant(m)
            }
            .groupBy { it.merchantName!!.trim().lowercase() }

        return grouped.mapNotNull { (_, items) ->
            val ruleExample = items
                .filter { it.categoryId != null || !it.tag.isNullOrBlank() || it.transactionType != Expense.TYPE_EXPENSE }
                .maxByOrNull { it.date } ?: return@mapNotNull null
            MerchantRuleSummary(
                merchantName = ruleExample.merchantName!!.trim(),
                transactionType = ruleExample.transactionType,
                categoryId = ruleExample.categoryId,
                tag = ruleExample.tag,
                matchCount = items.size,
                sampleExpense = ruleExample
            )
        }.sortedWith(
            compareByDescending<MerchantRuleSummary> { it.matchCount }
                .thenBy { it.merchantName.lowercase() }
        )
    }

    private fun startOfMonthMillis(nowMillis: Long, monthOffset: Int): Long {
        return Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            if (monthOffset != 0) add(Calendar.MONTH, monthOffset)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun monthStartMillis(year: Int, month: Int): Long {
        return Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}

data class SelfTransferPair(
    val debit: Expense,
    val credit: Expense
)

data class CashWalletSummary(
    val totalWithdrawn: Double,
    val totalCashSpent: Double,
    val estimatedOnHand: Double
)

data class MerchantRuleSummary(
    val merchantName: String,
    val transactionType: String,
    val categoryId: Int?,
    val tag: String?,
    val matchCount: Int,
    val sampleExpense: Expense
)
