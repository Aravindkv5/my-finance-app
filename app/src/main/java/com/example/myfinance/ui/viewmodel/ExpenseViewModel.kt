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
import com.example.myfinance.util.ExpenseImporter
import com.example.myfinance.util.SmsInboxScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

enum class Timeframe {
    THIS_MONTH,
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
    val recentExpenses: List<Expense> = emptyList()
)

class ExpenseViewModel(
    private val repository: ExpenseRepository,
    context: Context? = null
) : ViewModel() {

    private val prefs = context?.applicationContext?.getSharedPreferences("app_settings", Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(loadThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _isScanningSms = MutableStateFlow(false)
    val isScanningSms: StateFlow<Boolean> = _isScanningSms.asStateFlow()

    private val _smsScanScannedCount = MutableStateFlow(0)
    val smsScanScannedCount: StateFlow<Int> = _smsScanScannedCount.asStateFlow()

    private val _smsScanTotalCount = MutableStateFlow(0)
    val smsScanTotalCount: StateFlow<Int> = _smsScanTotalCount.asStateFlow()

    init {
        viewModelScope.launch {
            repository.seedSampleDataIfEmpty()
            // Remove only legacy hardcoded demo transactions if present from earlier versions
            repository.removeLegacySampleExpenses()
            // Clean up any previously imported loan SMS messages
            repository.removeLoanSmsExpenses()
            // Re-parse existing SMS rows with latest parser (fixes old INCOME misclassifications)
            repository.reparseExistingSmsTransactions()
            // Clean up any duplicate SMS-imported transactions (keeping the richest record)
            repository.removeDuplicateSmsExpenses()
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

    private val tagTypeAndQuerySelection = combine(
        _selectedTagFilter,
        _selectedTypeFilter,
        _searchQuery
    ) { tagFilter, typeFilter, query -> Triple(tagFilter, typeFilter, query) }

    val filteredExpenses: StateFlow<List<Expense>> = combine(
        allExpenses,
        timeframeSelection,
        _selectedCategoryFilter,
        _selectedPaymentModeFilter,
        tagTypeAndQuerySelection
    ) { expenses, (timeframe, customYearMonth), categoryFilter, paymentModeFilter, (tagFilter, typeFilter, query) ->
        val timeframeFiltered = filterByTimeframe(expenses, timeframe, customYearMonth)
        val categoryFiltered = when (categoryFilter) {
            null -> timeframeFiltered
            UNCATEGORIZED_CATEGORY_ID -> timeframeFiltered.filter { it.categoryId == null }
            else -> timeframeFiltered.filter { it.categoryId == categoryFilter }
        }
        val paymentModeFiltered = if (paymentModeFilter == null) {
            categoryFiltered
        } else {
            categoryFiltered.filter { it.paymentMode.equals(paymentModeFilter, ignoreCase = true) }
        }
        val tagFiltered = if (tagFilter.isNullOrBlank()) {
            paymentModeFiltered
        } else {
            paymentModeFiltered.filter { it.tag?.trim().equals(tagFilter.trim(), ignoreCase = true) }
        }
        val typeFiltered = if (typeFilter.isNullOrBlank()) {
            tagFiltered
        } else {
            tagFiltered.filter { it.transactionType.equals(typeFilter, ignoreCase = true) }
        }
        if (query.isBlank()) {
            typeFiltered
        } else {
            typeFiltered.filter { expense ->
                (expense.merchantName?.contains(query, ignoreCase = true) == true) ||
                    expense.account.contains(query, ignoreCase = true) ||
                    expense.paymentMode.contains(query, ignoreCase = true) ||
                    expense.transactionType.contains(query, ignoreCase = true) ||
                    (expense.tag?.contains(query, ignoreCase = true) == true) ||
                    (expense.smsRawContent?.contains(query, ignoreCase = true) == true)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val dashboardUiState: StateFlow<DashboardUiState> = combine(
        allExpenses,
        allCategories,
        timeframeSelection
    ) { expenses, categories, (timeframe, customYearMonth) ->
        val timeframeExpenses = filterByTimeframe(expenses, timeframe, customYearMonth)

        val allIncomeList = timeframeExpenses.filter { it.transactionType == Expense.TYPE_INCOME }
        val allInvestmentList = timeframeExpenses.filter { it.transactionType == Expense.TYPE_INVESTMENT }
        val allExpenseList = timeframeExpenses.filter {
            it.transactionType != Expense.TYPE_INCOME && it.transactionType != Expense.TYPE_INVESTMENT
        }
        val categoryMap = categories.associateBy { it.id }

        // Separate manually marked CANCELLED / REFUNDED expenses so they are preserved for audit
        // (and never re-imported by SMS scan) without counting toward monthly totals.
        val (manualExcludedExpenses, completedExpenses) = allExpenseList.partition {
            it.status == Expense.STATUS_CANCELLED || it.status == Expense.STATUS_REFUNDED
        }

        // Separate refund/reversal SMS from true income
        val refundRegex = Regex("""(?i)\b(refund|refunded|reversal|reversed|cancelled|canceled|chargeback|credited\s+back)\b""")
        val (refundList, incomeList) = allIncomeList.partition { item ->
            if (item.status == Expense.STATUS_CANCELLED || item.status == Expense.STATUS_REFUNDED) {
                false
            } else {
                val catName = item.categoryId?.let { categoryMap[it]?.name }
                catName.equals("Refund", ignoreCase = true) ||
                    refundRegex.containsMatchIn(item.merchantName.orEmpty()) ||
                    refundRegex.containsMatchIn(item.smsRawContent.orEmpty())
            }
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
        val grossExpenses = completedExpenses.sumOf { it.amount }
        val totalRefunds = remainingRefunds.sumOf { it.amount }
        val totalExpenses = (grossExpenses - totalRefunds).coerceAtLeast(0.0)
        val totalIncome = activeIncomeList.sumOf { it.amount }
        val totalInvestments = activeInvestments.sumOf { it.amount }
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

        DashboardUiState(
            totalSpent = totalSpent,
            totalIncome = totalIncome,
            totalExpenses = totalExpenses,
            totalInvestments = totalInvestments,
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
            recentExpenses = timeframeExpenses.take(5)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState()
    )

    // 5-period spend summaries for EVERY category (This Month / 3M / 6M / 1Y / All Time)
    val categoryPeriodSummaries: StateFlow<List<EntityPeriodSummary>> = combine(
        allExpenses,
        allCategories
    ) { expenses, categories ->
        // Include ALL completed transactions (EXPENSE, INVESTMENT, AND INCOME/REFUND/CASHBACK)
        // so categories like Refund, Salary, Income, and Cashback accurately show their totals.
        val relevant = expenses.filter { it.status == Expense.STATUS_COMPLETED }
        val periodsConfig = listOf(
            Timeframe.THIS_MONTH to "This Month",
            Timeframe.LAST_3_MONTHS to "3 Months",
            Timeframe.LAST_6_MONTHS to "6 Months",
            Timeframe.LAST_1_YEAR to "1 Year",
            Timeframe.ALL to "All Time"
        )
        val filteredByPeriod = periodsConfig.map { (tf, label) ->
            Triple(tf, label, filterByTimeframe(relevant, tf, currentYearMonth()))
        }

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
            val matches = items.filter { it.categoryId == null }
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
                    key = "cat_$UNCATEGORIZED_CATEGORY_ID",
                    name = "Uncategorized",
                    colorInt = 0xFF9E9E9E.toInt(),
                    isTag = false,
                    categoryId = UNCATEGORIZED_CATEGORY_ID,
                    periods = uncatStats
                )
            )
        }

        summaries.sortedWith(
            compareByDescending<EntityPeriodSummary> { it.thisMonthAmount }
                .thenByDescending { it.allTimeAmount }
                .thenBy { it.name.lowercase() }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // 5-period spend summaries for EVERY tag (This Month / 3M / 6M / 1Y / All Time)
    val tagPeriodSummaries: StateFlow<List<EntityPeriodSummary>> = combine(
        allExpenses,
        allTags
    ) { expenses, tags ->
        // Include ALL completed transactions so tags applied to any transaction type are counted.
        val relevant = expenses.filter { it.status == Expense.STATUS_COMPLETED }
        val periodsConfig = listOf(
            Timeframe.THIS_MONTH to "This Month",
            Timeframe.LAST_3_MONTHS to "3 Months",
            Timeframe.LAST_6_MONTHS to "6 Months",
            Timeframe.LAST_1_YEAR to "1 Year",
            Timeframe.ALL to "All Time"
        )
        val filteredByPeriod = periodsConfig.map { (tf, label) ->
            Triple(tf, label, filterByTimeframe(relevant, tf, currentYearMonth()))
        }

        val tagPalette = listOf(
            0xFF5C6BC0.toInt(), 0xFF26A69A.toInt(), 0xFFEC407A.toInt(),
            0xFFFFA726.toInt(), 0xFF42A5F5.toInt(), 0xFFAB47BC.toInt()
        )

        tags.mapIndexed { index, tag ->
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
                colorInt = tagPalette[index % tagPalette.size],
                isTag = true,
                tagName = tag,
                periods = stats
            )
        }.sortedWith(
            compareByDescending<EntityPeriodSummary> { it.thisMonthAmount }
                .thenByDescending { it.allTimeAmount }
                .thenBy { it.name.lowercase() }
        )
    }.stateIn(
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

    fun updateExpenseStatus(expense: Expense, status: String) {
        viewModelScope.launch {
            repository.updateExpense(expense.copy(status = status))
        }
    }

    fun updateExpenseType(expense: Expense, transactionType: String) {
        viewModelScope.launch {
            repository.updateExpense(expense.copy(transactionType = transactionType))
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

    fun addManualExpense(
        amount: Double,
        merchant: String,
        account: String,
        categoryId: Int?,
        paymentMode: String = "CARD",
        transactionType: String = "EXPENSE",
        tag: String? = null
    ) {
        val cleanedTag = tag?.trim()?.takeIf { it.isNotBlank() }
        viewModelScope.launch {
            val expense = Expense(
                amount = amount,
                date = System.currentTimeMillis(),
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
                                transactionType = record.transactionType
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
    }

    fun exportCsvToUri(context: Context, uri: Uri, expensesToExport: List<Expense>? = null) {
        val targetExpenses = expensesToExport ?: allExpenses.value
        com.example.myfinance.util.ExpenseExporter.exportToUri(context, uri, targetExpenses, allCategories.value)
    }

    private fun currentYearMonth(): Pair<Int, Int> {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
    }

    private fun filterByTimeframe(
        expenses: List<Expense>,
        timeframe: Timeframe,
        customYearMonth: Pair<Int, Int>
    ): List<Expense> {
        return when (timeframe) {
            Timeframe.ALL -> expenses
            Timeframe.THIS_MONTH -> {
                val startOfMonth = Calendar.getInstance().apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                expenses.filter { it.date >= startOfMonth }
            }
            Timeframe.LAST_3_MONTHS -> {
                val startOfThreeMonths = Calendar.getInstance().apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.MONTH, -2)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                expenses.filter { it.date >= startOfThreeMonths }
            }
            Timeframe.LAST_6_MONTHS -> {
                val startOfSixMonths = Calendar.getInstance().apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.MONTH, -5)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                expenses.filter { it.date >= startOfSixMonths }
            }
            Timeframe.LAST_1_YEAR -> {
                val startOfYear = Calendar.getInstance().apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.MONTH, -11)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                expenses.filter { it.date >= startOfYear }
            }
            Timeframe.CUSTOM_MONTH -> {
                val (year, month) = customYearMonth
                val start = Calendar.getInstance().apply {
                    clear()
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month)
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val end = Calendar.getInstance().apply {
                    clear()
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month)
                    set(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                expenses.filter { it.date in start until end }
            }
        }
    }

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
