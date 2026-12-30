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
    CUSTOM_MONTH,
    THIS_WEEK,
    ALL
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

    fun scanPastSms(context: Context, showNoNewToast: Boolean = true) {
        if (!_isScanningSms.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            _smsScanScannedCount.value = 0
            _smsScanTotalCount.value = 0
            try {
                val appContext = context.applicationContext
                val importedCount = SmsInboxScanner.scanInbox(
                    context = appContext,
                    repository = repository,
                    onProgress = { scanned, total ->
                        _smsScanScannedCount.value = scanned
                        _smsScanTotalCount.value = total
                    }
                )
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

    private val tagAndQuerySelection = combine(
        _selectedTagFilter,
        _searchQuery
    ) { tagFilter, query -> tagFilter to query }

    val filteredExpenses: StateFlow<List<Expense>> = combine(
        allExpenses,
        timeframeSelection,
        _selectedCategoryFilter,
        _selectedPaymentModeFilter,
        tagAndQuerySelection
    ) { expenses, (timeframe, customYearMonth), categoryFilter, paymentModeFilter, (tagFilter, query) ->
        val timeframeFiltered = filterByTimeframe(expenses, timeframe, customYearMonth)
        val categoryFiltered = if (categoryFilter == null) {
            timeframeFiltered
        } else {
            timeframeFiltered.filter { it.categoryId == categoryFilter }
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
        if (query.isBlank()) {
            tagFiltered
        } else {
            tagFiltered.filter { expense ->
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

        val allIncomeList = timeframeExpenses.filter { it.transactionType == "INCOME" }
        val allExpenseList = timeframeExpenses.filter { it.transactionType != "INCOME" }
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
        val grossExpenses = completedExpenses.sumOf { it.amount }
        val totalRefunds = remainingRefunds.sumOf { it.amount }
        val totalExpenses = (grossExpenses - totalRefunds).coerceAtLeast(0.0)
        val totalIncome = activeIncomeList.sumOf { it.amount }
        val netBalance = totalIncome - totalExpenses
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
            val category = catId?.let { categoryMap[it] } ?: Category(id = -1, name = "Uncategorized", color = 0xFF9E9E9E.toInt())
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
            recentExpenses = timeframeExpenses.take(5)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState()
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

    fun clearAllFilters() {
        _selectedCategoryFilter.value = null
        _selectedPaymentModeFilter.value = null
        _selectedTagFilter.value = null
        _searchQuery.value = ""
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectExpense(expenseId: Int?) {
        _selectedExpenseId.value = expenseId
    }

    fun updateExpenseCategory(expense: Expense, categoryId: Int?) {
        viewModelScope.launch {
            repository.updateExpense(expense.copy(categoryId = categoryId))
        }
    }

    fun updateExpenseTag(expense: Expense, tag: String?) {
        val cleaned = tag?.trim()?.takeIf { it.isNotBlank() }
        viewModelScope.launch {
            repository.updateExpense(expense.copy(tag = cleaned))
        }
    }

    fun updateExpenseStatus(expense: Expense, status: String) {
        viewModelScope.launch {
            repository.updateExpense(expense.copy(status = status))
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
            Timeframe.THIS_WEEK -> {
                val startOfWeek = Calendar.getInstance().apply {
                    set(Calendar.DAY_OF_WEEK, firstDayOfWeek)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                expenses.filter { it.date >= startOfWeek }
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
