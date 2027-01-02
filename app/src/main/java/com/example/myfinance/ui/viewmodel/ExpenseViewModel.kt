package com.example.myfinance.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.myfinance.data.Category
import com.example.myfinance.data.Expense
import com.example.myfinance.data.ExpenseRepository
import com.example.myfinance.ui.theme.ThemeMode
import com.example.myfinance.util.CashWalletSummary
import com.example.myfinance.util.ExpenseAnalytics
import com.example.myfinance.util.ExpenseImporter
import com.example.myfinance.util.IgnoredSmsStore
import com.example.myfinance.util.MerchantGroup
import com.example.myfinance.util.MerchantRuleSummary
import com.example.myfinance.util.MonthlyTrendPoint
import com.example.myfinance.util.RecurringBill
import com.example.myfinance.util.SelfTransferPair
import com.example.myfinance.util.SmsInboxScanner
import com.example.myfinance.util.SortOrder
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

enum class Timeframe {
    THIS_MONTH,
    LAST_MONTH,
    LAST_3_MONTHS,
    LAST_6_MONTHS,
    LAST_1_YEAR,
    ALL,
    CUSTOM_MONTH
}

data class PeriodStat(
    val label: String,
    val timeframe: Timeframe,
    val totalAmount: Double,
    val transactionCount: Int
)

data class EntityPeriodSummary(
    val key: String,
    val name: String,
    val colorInt: Int,
    val isTag: Boolean,
    val categoryId: Int? = null,
    val tagName: String? = null,
    val periods: List<PeriodStat>
) {
    val thisMonthAmount: Double get() = periods.firstOrNull { it.timeframe == Timeframe.THIS_MONTH }?.totalAmount ?: 0.0
    val allTimeAmount: Double get() = periods.firstOrNull { it.timeframe == Timeframe.ALL }?.totalAmount ?: 0.0
    val allTimeCount: Int get() = periods.firstOrNull { it.timeframe == Timeframe.ALL }?.transactionCount ?: 0
}

data class CategoryBreakdown(
    val category: Category,
    val totalAmount: Double,
    val percentage: Float,
    val transactionCount: Int
)

data class PaymentModeBreakdown(
    val mode: String, // "UPI", "CARD", "CASH"
    val totalAmount: Double,
    val percentage: Float,
    val transactionCount: Int
)

data class DashboardUiState(
    val totalSpent: Double = 0.0,
    val totalIncome: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val totalInvestments: Double = 0.0,
    val totalTransfers: Double = 0.0,
    val totalRefunds: Double = 0.0,
    val grossExpenses: Double = 0.0,
    val excludedCount: Int = 0,
    val netBalance: Double = 0.0,
    val transactionCount: Int = 0,
    val averageExpense: Double = 0.0,
    val highestExpense: Expense? = null,
    val categoryBreakdowns: List<CategoryBreakdown> = emptyList(),
    val paymentModeBreakdowns: List<PaymentModeBreakdown> = emptyList(),
    val topCategoryBreakdown: CategoryBreakdown? = null,
    val refundCategoryId: Int? = null,
    val recentExpenses: List<Expense> = emptyList(),
    val todayExpenses: List<Expense> = emptyList(),
    val todayTotalSpent: Double = 0.0,
    val monthOverMonthDeltaPercent: Int? = null
)

class ExpenseViewModel(
    private val repository: ExpenseRepository,
    context: Context? = null,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    computeDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    private val prefs = context?.applicationContext?.getSharedPreferences("app_settings", Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(loadThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _monthlyBudget = MutableStateFlow(prefs?.getFloat(KEY_MONTHLY_BUDGET, 0f)?.toDouble() ?: 0.0)
    val monthlyBudget: StateFlow<Double> = _monthlyBudget.asStateFlow()

    private val _categoryBudgets = MutableStateFlow(loadCategoryBudgets())
    val categoryBudgets: StateFlow<Map<Int, Double>> = _categoryBudgets.asStateFlow()

    private val _isAppLockEnabled = MutableStateFlow(prefs?.getBoolean(KEY_APP_LOCK_ENABLED, true) ?: true)
    val isAppLockEnabled: StateFlow<Boolean> = _isAppLockEnabled.asStateFlow()

    private val _sortOrder = MutableStateFlow(SortOrder.NEWEST)
    val sortOrder: StateFlow<SortOrder> = _sortOrder.asStateFlow()

    private val _lastBackupTimestamp = MutableStateFlow(prefs?.getLong(KEY_LAST_BACKUP_TS, 0L) ?: 0L)
    val lastBackupTimestamp: StateFlow<Long> = _lastBackupTimestamp.asStateFlow()

    private val _ignoredSmsCount = MutableStateFlow(context?.let { IgnoredSmsStore.getCount(it) } ?: 0)
    val ignoredSmsCount: StateFlow<Int> = _ignoredSmsCount.asStateFlow()

    private val _isScanningSms = MutableStateFlow(false)
    val isScanningSms: StateFlow<Boolean> = _isScanningSms.asStateFlow()

    private val _smsScanScannedCount = MutableStateFlow(0)
    val smsScanScannedCount: StateFlow<Int> = _smsScanScannedCount.asStateFlow()

    private val _smsScanTotalCount = MutableStateFlow(0)
    val smsScanTotalCount: StateFlow<Int> = _smsScanTotalCount.asStateFlow()

    init {
        viewModelScope.launch(ioDispatcher) {
            repository.seedSampleDataIfEmpty()
            val lastMaintenanceVersion = prefs?.getInt(KEY_LAST_MAINTENANCE_VERSION, 0) ?: 0
            // Run heavy full-DB cleanup/reparse on IO ONLY when upgrading (or in unit tests where prefs == null)
            if (prefs == null || lastMaintenanceVersion < MAINTENANCE_RULES_VERSION) {
                repository.removeLegacySampleExpenses()
                repository.removeLoanSmsExpenses()
                repository.reparseExistingSmsTransactions()
                repository.removeDuplicateSmsExpenses()
                prefs?.edit()?.putInt(KEY_LAST_MAINTENANCE_VERSION, MAINTENANCE_RULES_VERSION)?.apply()
            }
        }
    }

    fun scanPastSms(
        context: Context,
        showNoNewToast: Boolean = true,
        forceFullScan: Boolean = false
    ) {
        if (!_isScanningSms.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            _smsScanScannedCount.value = 0
            _smsScanTotalCount.value = 0
            try {
                val appContext = context.applicationContext
                val savedLastScan = prefs?.getLong(KEY_LAST_SMS_SCAN_TS, 0L) ?: 0L
                val sinceTs = if (!forceFullScan && savedLastScan > 0L) {
                    // 60-second safety overlap so SMS arriving during the prior scan are never missed
                    (savedLastScan - 60_000L).coerceAtLeast(0L)
                } else {
                    0L
                }
                var latestSeenTs = savedLastScan
                val importedCount = SmsInboxScanner.scanInbox(
                    context = appContext,
                    repository = repository,
                    sinceTimestamp = sinceTs,
                    onLatestTimestamp = { ts ->
                        if (ts > latestSeenTs) latestSeenTs = ts
                    },
                    onProgress = { scanned, total ->
                        _smsScanScannedCount.value = scanned
                        _smsScanTotalCount.value = total
                    }
                )
                if (importedCount >= 0) {
                    val nextTimestamp = maxOf(latestSeenTs, System.currentTimeMillis())
                    prefs?.edit()?.putLong(KEY_LAST_SMS_SCAN_TS, nextTimestamp)?.apply()
                }
                when {
                    importedCount > 0 -> {
                        Toast.makeText(
                            appContext,
                            "Imported $importedCount transaction${if (importedCount == 1) "" else "s"} from SMS",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    importedCount == 0 && showNoNewToast -> {
                        Toast.makeText(
                            appContext,
                            "No new transactions found in SMS inbox",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    importedCount < 0 && showNoNewToast -> {
                        Toast.makeText(
                            appContext,
                            "Grant SMS permission to scan past messages",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            } finally {
                _isScanningSms.value = false
                _smsScanScannedCount.value = 0
                _smsScanTotalCount.value = 0
            }
        }
    }

    companion object {
        private const val KEY_LAST_SMS_SCAN_TS = "last_sms_scan_timestamp"
        private const val KEY_LAST_MAINTENANCE_VERSION = "last_maintenance_rules_version"
        private const val MAINTENANCE_RULES_VERSION = 18
        private const val KEY_MONTHLY_BUDGET = "monthly_budget"
        private const val KEY_CATEGORY_BUDGETS = "category_budgets"
        private const val KEY_APP_LOCK_ENABLED = "app_lock_enabled"
        private const val KEY_LAST_BACKUP_TS = "last_csv_backup_timestamp"
        const val UNCATEGORIZED_CATEGORY_ID = -1
    }

    private fun loadThemeMode(): ThemeMode {
        val saved = prefs?.getString("theme_mode", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        return try {
            ThemeMode.valueOf(saved)
        } catch (_: Exception) {
            ThemeMode.SYSTEM
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        prefs?.edit()?.putString("theme_mode", mode.name)?.apply()
    }

    fun setMonthlyBudget(amount: Double) {
        val sanitized = amount.coerceAtLeast(0.0)
        _monthlyBudget.value = sanitized
        prefs?.edit()?.putFloat(KEY_MONTHLY_BUDGET, sanitized.toFloat())?.apply()
    }

    fun setCategoryBudget(categoryId: Int, amount: Double) {
        val updated = _categoryBudgets.value.toMutableMap()
        if (amount <= 0.0) {
            updated.remove(categoryId)
        } else {
            updated[categoryId] = amount
        }
        _categoryBudgets.value = updated
        saveCategoryBudgets(updated)
    }

    private fun loadCategoryBudgets(): Map<Int, Double> {
        val raw = prefs?.getString(KEY_CATEGORY_BUDGETS, null) ?: return emptyMap()
        if (raw.isBlank()) return emptyMap()
        return raw.split(";").mapNotNull { entry ->
            val parts = entry.split("=")
            if (parts.size != 2) return@mapNotNull null
            val id = parts[0].toIntOrNull() ?: return@mapNotNull null
            val value = parts[1].toDoubleOrNull()?.takeIf { it > 0.0 } ?: return@mapNotNull null
            id to value
        }.toMap()
    }

    private fun saveCategoryBudgets(map: Map<Int, Double>) {
        val encoded = map.entries.joinToString(";") { "${it.key}=${it.value}" }
        prefs?.edit()?.putString(KEY_CATEGORY_BUDGETS, encoded)?.apply()
    }

    fun setAppLockEnabled(enabled: Boolean) {
        _isAppLockEnabled.value = enabled
        prefs?.edit()?.putBoolean(KEY_APP_LOCK_ENABLED, enabled)?.apply()
    }

    fun setSortOrder(order: SortOrder) {
        _sortOrder.value = order
    }

    val allExpenses: StateFlow<List<Expense>> = repository.allExpenses
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val allCategories: StateFlow<List<Category>> = repository.allCategories
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _selectedTimeframe = MutableStateFlow(Timeframe.THIS_MONTH)
    val selectedTimeframe: StateFlow<Timeframe> = _selectedTimeframe.asStateFlow()

    private val _selectedCustomMonthYear = MutableStateFlow(currentYearMonth())
    val selectedCustomMonthYear: StateFlow<Pair<Int, Int>> = _selectedCustomMonthYear.asStateFlow()

    private val _selectedCategoryFilter = MutableStateFlow<Int?>(null)
    val selectedCategoryFilter: StateFlow<Int?> = _selectedCategoryFilter.asStateFlow()

    private val _selectedPaymentModeFilter = MutableStateFlow<String?>(null)
    val selectedPaymentModeFilter: StateFlow<String?> = _selectedPaymentModeFilter.asStateFlow()

    private val _selectedTagFilter = MutableStateFlow<String?>(null)
    val selectedTagFilter: StateFlow<String?> = _selectedTagFilter.asStateFlow()

    private val _selectedTypeFilter = MutableStateFlow<String?>(null)
    val selectedTypeFilter: StateFlow<String?> = _selectedTypeFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedExpenseId = MutableStateFlow<Int?>(null)
    val selectedExpenseId: StateFlow<Int?> = _selectedExpenseId.asStateFlow()

    // Distinct non-blank tags across all transactions (case-insensitive deduplication, sorted)
    val allTags: StateFlow<List<String>> = allExpenses
        .map { expenses ->
            val unique = linkedMapOf<String, String>()
            for (expense in expenses) {
                val raw = expense.tag?.trim()
                if (!raw.isNullOrBlank()) {
                    unique.putIfAbsent(raw.lowercase(), raw)
                }
            }
            unique.values.sortedBy { it.lowercase() }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val timeframeSelection = combine(
        _selectedTimeframe,
        _selectedCustomMonthYear
    ) { timeframe, customYearMonth -> timeframe to customYearMonth }

    private val tagTypeQueryAndSort = combine(
        _selectedTagFilter,
        _selectedTypeFilter,
        _searchQuery,
        _sortOrder
    ) { tagFilter, typeFilter, query, sort ->
        FilterExtras(tagFilter, typeFilter, query, sort)
    }

    private data class FilterExtras(
        val tagFilter: String?,
        val typeFilter: String?,
        val query: String,
        val sortOrder: SortOrder
    )

    val filteredExpenses: StateFlow<List<Expense>> = combine(
        combine(allExpenses, allCategories) { expenses, categories ->
            expenses to categories.map { it.id }.toSet()
        },
        timeframeSelection,
        _selectedCategoryFilter,
        _selectedPaymentModeFilter,
        tagTypeQueryAndSort
    ) { (expenses, validCategoryIds), (timeframe, customYearMonth), categoryFilter, paymentModeFilter, extras ->
        val timeframeFiltered = ExpenseAnalytics.filterByTimeframe(expenses, timeframe, customYearMonth)
        val categoryFiltered = when (categoryFilter) {
            null -> timeframeFiltered
            UNCATEGORIZED_CATEGORY_ID -> timeframeFiltered.filter {
                it.categoryId == null || it.categoryId !in validCategoryIds
            }
            else -> timeframeFiltered.filter { it.categoryId == categoryFilter }
        }
        val paymentModeFiltered = if (paymentModeFilter == null) {
            categoryFiltered
        } else {
            categoryFiltered.filter { it.paymentMode.equals(paymentModeFilter, ignoreCase = true) }
        }
        val tagFiltered = if (extras.tagFilter.isNullOrBlank()) {
            paymentModeFiltered
        } else {
            paymentModeFiltered.filter { it.tag?.trim().equals(extras.tagFilter.trim(), ignoreCase = true) }
        }
        val typeFiltered = if (extras.typeFilter.isNullOrBlank()) {
            tagFiltered
        } else {
            tagFiltered.filter { it.transactionType.equals(extras.typeFilter, ignoreCase = true) }
        }
        val queryFiltered = if (extras.query.isBlank()) {
            typeFiltered
        } else {
            val q = extras.query
            typeFiltered.filter { expense ->
                (expense.merchantName?.contains(q, ignoreCase = true) == true) ||
                    expense.account.contains(q, ignoreCase = true) ||
                    expense.paymentMode.contains(q, ignoreCase = true) ||
                    expense.transactionType.contains(q, ignoreCase = true) ||
                    (expense.tag?.contains(q, ignoreCase = true) == true) ||
                    (expense.notes?.contains(q, ignoreCase = true) == true) ||
                    (expense.smsRawContent?.contains(q, ignoreCase = true) == true)
            }
        }
        ExpenseAnalytics.sortExpenses(queryFiltered, extras.sortOrder)
    }.flowOn(computeDispatcher).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val dashboardUiState: StateFlow<DashboardUiState> = combine(
        allExpenses,
        allCategories,
        timeframeSelection
    ) { expenses, categories, (timeframe, customYearMonth) ->
        val timeframeExpenses = ExpenseAnalytics.filterByTimeframe(expenses, timeframe, customYearMonth)

        val allIncomeList = timeframeExpenses.filter { it.transactionType == Expense.TYPE_INCOME }
        val allInvestmentList = timeframeExpenses.filter { it.transactionType == Expense.TYPE_INVESTMENT }
        val allTransferList = timeframeExpenses.filter { it.transactionType == Expense.TYPE_TRANSFER }
        val allExpenseList = timeframeExpenses.filter { it.transactionType == Expense.TYPE_EXPENSE }
        val categoryMap = categories.associateBy { it.id }

        // Separate manually marked CANCELLED / REFUNDED expenses so they are preserved for audit
        // (and never re-imported by SMS scan) without counting toward monthly totals.
        val (manualExcludedExpenses, completedExpenses) = allExpenseList.partition {
            it.status == Expense.STATUS_CANCELLED || it.status == Expense.STATUS_REFUNDED
        }

        // Separate refund/reversal SMS from true income
        val (refundList, incomeList) = allIncomeList.partition { item ->
            ExpenseAnalytics.isRefundTransaction(item, categoryMap)
        }

        // Step 1: Pair refund SMS against already manually marked CANCELLED/REFUNDED expenses first
        // so we NEVER double-deduct a refund SMS that the user already handled manually.
        val pairedManualIds = mutableSetOf<Int>()
        val remainingRefunds = mutableListOf<Expense>()
        for (refund in refundList) {
            val manualMatch = manualExcludedExpenses.firstOrNull { exp ->
                exp.id !in pairedManualIds && kotlin.math.abs(exp.amount - refund.amount) < 0.01
            }
            if (manualMatch != null) {
                pairedManualIds.add(manualMatch.id)
            } else {
                remainingRefunds.add(refund)
            }
        }

        // Step 2: Match remaining refund SMS against active COMPLETED expenses by exact amount
        val matchedExpenseIds = mutableSetOf<Int>()
        for (refund in remainingRefunds) {
            val match = completedExpenses.firstOrNull { exp ->
                exp.id !in matchedExpenseIds && kotlin.math.abs(exp.amount - refund.amount) < 0.01
            }
            if (match != null) {
                matchedExpenseIds.add(match.id)
            }
        }

        val activeExpenses = completedExpenses.filter { it.id !in matchedExpenseIds }
        val activeIncomeList = incomeList.filter { it.status == Expense.STATUS_COMPLETED }
        val activeInvestments = allInvestmentList.filter { it.status == Expense.STATUS_COMPLETED }
        val activeTransfers = allTransferList.filter { it.status == Expense.STATUS_COMPLETED }
        val grossExpenses = completedExpenses.sumOf { it.amount }
        val totalRefunds = remainingRefunds.sumOf { it.amount }
        val totalExpenses = (grossExpenses - totalRefunds).coerceAtLeast(0.0)
        val totalIncome = activeIncomeList.sumOf { it.amount }
        val totalInvestments = activeInvestments.sumOf { it.amount }
        val totalTransfers = activeTransfers.sumOf { it.amount }
        val netBalance = totalIncome - totalExpenses - totalInvestments
        val totalSpent = totalExpenses

        val count = timeframeExpenses.size
        val activeExpenseCount = activeExpenses.size
        val avg = if (activeExpenseCount > 0) totalExpenses / activeExpenseCount else 0.0
        val highest = activeExpenses.maxByOrNull { it.amount }

        val expensesByCategory = activeExpenses.groupBy { it.categoryId }

        val categoryBreakdowns = expensesByCategory.mapNotNull { (catId, catExpenses) ->
            val catTotal = catExpenses.sumOf { it.amount }
            if (catTotal <= 0.0) return@mapNotNull null
            val catPercentage = if (totalExpenses > 0) (catTotal / totalExpenses).toFloat() else 0f
            val category = catId?.let { categoryMap[it] } ?: Category(id = UNCATEGORIZED_CATEGORY_ID, name = "Uncategorized", color = 0xFF9E9E9E.toInt())
            CategoryBreakdown(
                category = category,
                totalAmount = catTotal,
                percentage = catPercentage,
                transactionCount = catExpenses.size
            )
        }.sortedByDescending { it.totalAmount }

        val topCategory = categoryBreakdowns.firstOrNull()

        val modeList = listOf("UPI", "CARD", "CASH")
        val paymentModeBreakdowns = modeList.map { mode ->
            val modeActiveExpenses = activeExpenses.filter { it.paymentMode.equals(mode, ignoreCase = true) }
            val modeExpenseSum = modeActiveExpenses.sumOf { it.amount }
            val modePercentage = if (totalExpenses > 0) (modeExpenseSum / totalExpenses).toFloat() else 0f
            PaymentModeBreakdown(
                mode = mode,
                totalAmount = modeExpenseSum,
                percentage = modePercentage,
                transactionCount = modeActiveExpenses.size
            )
        }.sortedByDescending { it.totalAmount }

        val startOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val todayList = expenses.filter { it.date >= startOfToday }.sortedByDescending { it.date }
        val todaySpent = todayList
            .filter { it.status == Expense.STATUS_COMPLETED && it.transactionType == Expense.TYPE_EXPENSE }
            .sumOf { it.amount }

        val targetYmForMoM = when (timeframe) {
            Timeframe.THIS_MONTH -> ExpenseAnalytics.currentYearMonth()
            Timeframe.LAST_MONTH -> {
                val (y, m) = ExpenseAnalytics.currentYearMonth()
                val prev = Calendar.getInstance().apply {
                    clear()
                    set(Calendar.YEAR, y)
                    set(Calendar.MONTH, m)
                    set(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.MONTH, -1)
                }
                prev.get(Calendar.YEAR) to prev.get(Calendar.MONTH)
            }
            Timeframe.CUSTOM_MONTH -> customYearMonth
            else -> null
        }

        DashboardUiState(
            totalSpent = totalSpent,
            totalIncome = totalIncome,
            totalExpenses = totalExpenses,
            totalInvestments = totalInvestments,
            totalTransfers = totalTransfers,
            totalRefunds = totalRefunds,
            grossExpenses = grossExpenses,
            excludedCount = manualExcludedExpenses.size,
            netBalance = netBalance,
            transactionCount = count,
            averageExpense = avg,
            highestExpense = highest,
            categoryBreakdowns = categoryBreakdowns,
            paymentModeBreakdowns = paymentModeBreakdowns,
            topCategoryBreakdown = topCategory,
            refundCategoryId = categories.firstOrNull { it.name.equals("Refund", ignoreCase = true) }?.id,
            recentExpenses = timeframeExpenses.take(5),
            todayExpenses = todayList,
            todayTotalSpent = todaySpent,
            monthOverMonthDeltaPercent = targetYmForMoM?.let {
                ExpenseAnalytics.computeMonthOverMonthDeltaPercent(expenses, categories, targetYearMonth = it)
            }
        )
    }.flowOn(computeDispatcher).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState()
    )

    // 6-month trend comparing Expense vs Investment vs Income
    val monthlyTrends: StateFlow<List<MonthlyTrendPoint>> = combine(
        allExpenses,
        allCategories
    ) { expenses, categories ->
        ExpenseAnalytics.computeMonthlyTrend(expenses, categories, months = 6)
    }.flowOn(computeDispatcher).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Auto-detected recurring monthly debits and subscriptions
    val recurringBills: StateFlow<List<RecurringBill>> = allExpenses
        .map { expenses -> ExpenseAnalytics.computeRecurringBills(expenses) }
        .flowOn(computeDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Uncategorized expenses grouped by merchant for bulk organization
    val uncategorizedGroups: StateFlow<List<MerchantGroup>> = combine(
        allExpenses,
        allCategories
    ) { expenses, categories ->
        ExpenseAnalytics.computeUncategorizedGroups(expenses, categories.map { it.id }.toSet())
    }.flowOn(computeDispatcher).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // 5-period spend summaries for EVERY category (This Month / 3M / 6M / 1Y / All Time)
    val categoryPeriodSummaries: StateFlow<List<EntityPeriodSummary>> = combine(
        allExpenses,
        allCategories
    ) { expenses, categories ->
        ExpenseAnalytics.computeCategoryPeriodSummaries(expenses, categories, UNCATEGORIZED_CATEGORY_ID)
    }.flowOn(computeDispatcher).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // 5-period spend summaries for EVERY tag (This Month / 3M / 6M / 1Y / All Time)
    val tagPeriodSummaries: StateFlow<List<EntityPeriodSummary>> = combine(
        allExpenses,
        allTags
    ) { expenses, tags ->
        ExpenseAnalytics.computeTagPeriodSummaries(expenses, tags)
    }.flowOn(computeDispatcher).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Potential same-amount debit + credit self-transfers (within 30 min)
    val potentialSelfTransfers: StateFlow<List<SelfTransferPair>> = combine(
        allExpenses,
        allCategories
    ) { expenses, categories ->
        ExpenseAnalytics.detectPotentialSelfTransfers(expenses, categories)
    }.flowOn(computeDispatcher).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Cash wallet estimate (ATM CASH TRANSFER withdrawals minus manual/tracked CASH expenses)
    val cashWalletSummary: StateFlow<CashWalletSummary> = allExpenses
        .map { expenses -> ExpenseAnalytics.computeCashWalletSummary(expenses) }
        .flowOn(computeDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = CashWalletSummary(0.0, 0.0, 0.0)
        )

    // Implicit learned auto-rules per merchant (visible & manageable in Settings)
    val merchantRules: StateFlow<List<MerchantRuleSummary>> = allExpenses
        .map { expenses -> ExpenseAnalytics.computeLearnedMerchantRules(expenses) }
        .flowOn(computeDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun selectTimeframe(timeframe: Timeframe) {
        _selectedTimeframe.value = timeframe
    }

    fun selectCustomMonth(year: Int, month: Int) {
        _selectedCustomMonthYear.value = year to month
        _selectedTimeframe.value = Timeframe.CUSTOM_MONTH
    }

    fun selectCategoryFilter(categoryId: Int?) {
        _selectedCategoryFilter.value = categoryId
    }

    fun selectPaymentModeFilter(mode: String?) {
        _selectedPaymentModeFilter.value = mode
    }

    fun selectTagFilter(tag: String?) {
        _selectedTagFilter.value = tag?.trim()?.takeIf { it.isNotBlank() }
    }

    fun selectTypeFilter(type: String?) {
        _selectedTypeFilter.value = type?.trim()?.takeIf { it.isNotBlank() }
    }

    fun clearAllFilters() {
        _selectedCategoryFilter.value = null
        _selectedPaymentModeFilter.value = null
        _selectedTagFilter.value = null
        _selectedTypeFilter.value = null
        _searchQuery.value = ""
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectExpense(expenseId: Int?) {
        _selectedExpenseId.value = expenseId
    }

    fun updateExpenseCategory(
        expense: Expense,
        categoryId: Int?,
        applyToMatchingMerchant: Boolean = true
    ) {
        viewModelScope.launch {
            val merchant = expense.merchantName?.trim()
            if (applyToMatchingMerchant &&
                !merchant.isNullOrBlank() &&
                !com.example.myfinance.util.SmsTransactionParser.isGenericMerchant(merchant)
            ) {
                repository.updateCategoryForMerchant(merchant, categoryId)
            } else {
                repository.updateExpense(expense.copy(categoryId = categoryId))
            }
        }
    }

    fun updateExpenseTag(
        expense: Expense,
        tag: String?,
        applyToMatchingMerchant: Boolean = true
    ) {
        val cleaned = tag?.trim()?.takeIf { it.isNotBlank() }
        viewModelScope.launch {
            val merchant = expense.merchantName?.trim()
            if (applyToMatchingMerchant &&
                !merchant.isNullOrBlank() &&
                !com.example.myfinance.util.SmsTransactionParser.isGenericMerchant(merchant)
            ) {
                repository.updateTagForMerchant(merchant, cleaned)
            } else {
                repository.updateExpense(expense.copy(tag = cleaned))
            }
        }
    }

    fun addCategory(
        name: String,
        color: Int,
        onCreated: ((Int) -> Unit)? = null
    ) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            val existing = repository.getCategoryByName(trimmed)
            val id = existing?.id ?: repository.insertCategory(
                Category(name = trimmed, color = color)
            ).toInt()
            onCreated?.invoke(id)
        }
    }

    fun updateCategory(category: Category) {
        val trimmed = category.name.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            repository.updateCategory(category.copy(name = trimmed))
        }
    }

    fun deleteCategory(category: Category) {
        viewModelScope.launch {
            repository.deleteCategory(category)
            if (_selectedCategoryFilter.value == category.id) {
                _selectedCategoryFilter.value = null
            }
        }
    }

    fun renameOrMergeTag(oldTag: String, newTag: String?) {
        val oldCleaned = oldTag.trim()
        if (oldCleaned.isBlank()) return
        val newCleaned = newTag?.trim()?.takeIf { it.isNotBlank() }
        viewModelScope.launch {
            repository.renameTagEverywhere(oldCleaned, newCleaned)
            if (_selectedTagFilter.value?.equals(oldCleaned, ignoreCase = true) == true) {
                _selectedTagFilter.value = newCleaned
            }
        }
    }

    fun updateExpenseMerchant(
        expense: Expense,
        newMerchantName: String,
        applyToMatchingMerchant: Boolean = true
    ) {
        val cleaned = newMerchantName.trim()
        if (cleaned.isBlank()) return
        viewModelScope.launch {
            val oldMerchant = expense.merchantName?.trim()
            if (applyToMatchingMerchant &&
                !oldMerchant.isNullOrBlank() &&
                !com.example.myfinance.util.SmsTransactionParser.isGenericMerchant(oldMerchant)
            ) {
                repository.updateMerchantNameForAll(oldMerchant, cleaned)
            } else {
                repository.updateExpense(expense.copy(merchantName = cleaned))
            }
        }
    }

    fun updateExpenseStatus(expense: Expense, status: String) {
        viewModelScope.launch {
            repository.updateExpense(expense.copy(status = status))
        }
    }

    fun updateExpenseType(
        expense: Expense,
        transactionType: String,
        applyToMatchingMerchant: Boolean = true
    ) {
        viewModelScope.launch {
            val merchant = expense.merchantName?.trim()
            if (applyToMatchingMerchant &&
                !merchant.isNullOrBlank() &&
                !com.example.myfinance.util.SmsTransactionParser.isGenericMerchant(merchant)
            ) {
                repository.updateTypeForMerchant(merchant, transactionType)
            } else {
                repository.updateExpense(expense.copy(transactionType = transactionType))
            }
        }
    }

    fun updateExpenseNotes(expense: Expense, notes: String?) {
        val cleaned = notes?.trim()?.takeIf { it.isNotBlank() }
        viewModelScope.launch {
            repository.updateExpense(expense.copy(notes = cleaned))
        }
    }

    fun countOtherTransactionsForMerchant(expense: Expense): Int {
        val merchant = expense.merchantName?.trim() ?: return 0
        if (merchant.isBlank() || com.example.myfinance.util.SmsTransactionParser.isGenericMerchant(merchant)) {
            return 0
        }
        return allExpenses.value.count { other ->
            other.id != expense.id &&
                other.merchantName?.trim()?.equals(merchant, ignoreCase = true) == true
        }
    }

    fun deleteExpense(expense: Expense) {
        viewModelScope.launch {
            repository.deleteExpense(expense)
            if (_selectedExpenseId.value == expense.id) {
                _selectedExpenseId.value = null
            }
        }
    }

    fun restoreExpense(expense: Expense) {
        viewModelScope.launch {
            repository.insertExpense(expense)
        }
    }

    fun markPairAsTransfer(debit: Expense, credit: Expense) {
        viewModelScope.launch {
            repository.updateExpense(debit.copy(transactionType = Expense.TYPE_TRANSFER))
            repository.updateExpense(credit.copy(transactionType = Expense.TYPE_TRANSFER))
        }
    }

    fun markAllPairsAsTransfer(pairs: List<SelfTransferPair>) {
        viewModelScope.launch {
            for (pair in pairs) {
                repository.updateExpense(pair.debit.copy(transactionType = Expense.TYPE_TRANSFER))
                repository.updateExpense(pair.credit.copy(transactionType = Expense.TYPE_TRANSFER))
            }
        }
    }

    fun ignoreAsNonTransaction(context: Context, expense: Expense) {
        val raw = expense.smsRawContent
        if (!raw.isNullOrBlank() && !raw.startsWith("Manually added:")) {
            IgnoredSmsStore.ignoreSms(context, raw)
            _ignoredSmsCount.value = IgnoredSmsStore.getCount(context)
        }
        deleteExpense(expense)
    }

    fun clearIgnoredSmsRules(context: Context) {
        IgnoredSmsStore.clearAll(context)
        _ignoredSmsCount.value = 0
    }

    fun addManualExpense(
        amount: Double,
        merchant: String,
        account: String,
        categoryId: Int?,
        paymentMode: String = "CARD",
        transactionType: String = "EXPENSE",
        tag: String? = null,
        dateMillis: Long = System.currentTimeMillis()
    ) {
        val cleanedTag = tag?.trim()?.takeIf { it.isNotBlank() }
        viewModelScope.launch {
            val expense = Expense(
                amount = amount,
                date = dateMillis,
                account = account,
                merchantName = merchant,
                categoryId = categoryId,
                smsRawContent = "Manually added: $merchant - ₹$amount ($transactionType)",
                paymentMode = paymentMode,
                transactionType = transactionType,
                tag = cleanedTag
            )
            repository.insertExpense(expense)
        }
    }

    fun importCsvFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val importedCount = withContext(Dispatchers.IO) {
                    val inputStream = context.contentResolver.openInputStream(uri) ?: return@withContext 0
                    val records = ExpenseImporter.parseInputStream(inputStream)
                    if (records.isEmpty()) return@withContext 0

                    val existingCategories = allCategories.value.associateBy { it.name.lowercase() }.toMutableMap()
                    val newExpenses = mutableListOf<Expense>()

                    for (record in records) {
                        var cat = existingCategories[record.categoryName.lowercase()]
                        if (cat == null) {
                            val newCatId = repository.insertCategory(
                                Category(name = record.categoryName)
                            ).toInt()
                            cat = Category(id = newCatId, name = record.categoryName)
                            existingCategories[record.categoryName.lowercase()] = cat
                        }

                        newExpenses.add(
                            Expense(
                                amount = record.amount,
                                date = record.date,
                                account = record.account,
                                merchantName = record.merchantName,
                                categoryId = cat.id,
                                smsRawContent = record.smsRawContent,
                                paymentMode = record.paymentMode,
                                transactionType = record.transactionType,
                                tag = record.tag,
                                status = record.status,
                                notes = record.notes
                            )
                        )
                    }

                    if (newExpenses.isNotEmpty()) {
                        repository.insertExpenses(newExpenses)
                    }

                    records.size
                }

                if (importedCount > 0) {
                    Toast.makeText(context, "Successfully imported $importedCount expenses!", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(context, "No valid expenses found in CSV", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(context, "Failed to import CSV: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun shareCsv(context: Context, expensesToExport: List<Expense>? = null) {
        val targetExpenses = expensesToExport ?: allExpenses.value
        com.example.myfinance.util.ExpenseExporter.shareCsvFile(context, targetExpenses, allCategories.value)
        recordBackupTimestamp()
    }

    fun exportCsvToUri(context: Context, uri: Uri, expensesToExport: List<Expense>? = null) {
        val targetExpenses = expensesToExport ?: allExpenses.value
        val ok = com.example.myfinance.util.ExpenseExporter.exportToUri(context, uri, targetExpenses, allCategories.value)
        if (ok) recordBackupTimestamp()
    }

    private fun recordBackupTimestamp() {
        val now = System.currentTimeMillis()
        _lastBackupTimestamp.value = now
        prefs?.edit()?.putLong(KEY_LAST_BACKUP_TS, now)?.apply()
    }

    private fun currentYearMonth(): Pair<Int, Int> = ExpenseAnalytics.currentYearMonth()

    class Factory(
        private val repository: ExpenseRepository,
        private val context: Context? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(ExpenseViewModel::class.java)) {
                return ExpenseViewModel(repository, context) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
