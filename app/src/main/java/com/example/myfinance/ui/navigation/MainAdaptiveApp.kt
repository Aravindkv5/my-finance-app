package com.example.myfinance.ui.navigation

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffold
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.example.myfinance.data.Category
import com.example.myfinance.data.Expense
import com.example.myfinance.data.ExpenseRepository
import com.example.myfinance.ui.components.ThemeSelectionDialog
import com.example.myfinance.ui.dashboard.DashboardScreen
import com.example.myfinance.ui.insights.InsightsScreen
import com.example.myfinance.ui.transactions.AddExpenseDialog
import com.example.myfinance.ui.transactions.TransactionDetailPane
import com.example.myfinance.ui.transactions.TransactionListScreen
import com.example.myfinance.ui.viewmodel.ExpenseViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun MainAdaptiveApp(
    repository: ExpenseRepository,
    modifier: Modifier = Modifier,
    viewModel: ExpenseViewModel = viewModel(factory = ExpenseViewModel.Factory(repository, LocalContext.current))
) {
    val context = LocalContext.current

    val dashboardState by viewModel.dashboardUiState.collectAsStateWithLifecycle()
    val filteredExpenses by viewModel.filteredExpenses.collectAsStateWithLifecycle()
    val allExpenses by viewModel.allExpenses.collectAsStateWithLifecycle()
    val categories by viewModel.allCategories.collectAsStateWithLifecycle()
    val selectedTimeframe by viewModel.selectedTimeframe.collectAsStateWithLifecycle()
    val selectedCustomMonthYear by viewModel.selectedCustomMonthYear.collectAsStateWithLifecycle()
    val selectedCategoryId by viewModel.selectedCategoryFilter.collectAsStateWithLifecycle()
    val selectedPaymentModeFilter by viewModel.selectedPaymentModeFilter.collectAsStateWithLifecycle()
    val selectedTagFilter by viewModel.selectedTagFilter.collectAsStateWithLifecycle()
    val selectedTypeFilter by viewModel.selectedTypeFilter.collectAsStateWithLifecycle()
    val allTags by viewModel.allTags.collectAsStateWithLifecycle()
    val categoryPeriodSummaries by viewModel.categoryPeriodSummaries.collectAsStateWithLifecycle()
    val tagPeriodSummaries by viewModel.tagPeriodSummaries.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedExpenseId by viewModel.selectedExpenseId.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val isScanningSms by viewModel.isScanningSms.collectAsStateWithLifecycle()
    val smsScanScannedCount by viewModel.smsScanScannedCount.collectAsStateWithLifecycle()
    val smsScanTotalCount by viewModel.smsScanTotalCount.collectAsStateWithLifecycle()

    var showAddExpenseDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        uri?.let {
            viewModel.exportCsvToUri(context, it)
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            viewModel.importCsvFromUri(context, it)
        }
    }

    val backStack = rememberNavBackStack(NavRoute.Dashboard)
    val currentRoute = backStack.lastOrNull() ?: NavRoute.Dashboard

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            item(
                selected = currentRoute == NavRoute.Dashboard,
                onClick = {
                    if (currentRoute != NavRoute.Dashboard) {
                        backStack.clear()
                        backStack.add(NavRoute.Dashboard)
                    }
                },
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Dashboard,
                        contentDescription = "Dashboard"
                    )
                },
                label = { Text("Dashboard") }
            )
            item(
                selected = currentRoute == NavRoute.Transactions || currentRoute is NavRoute.TransactionDetail,
                onClick = {
                    if (currentRoute != NavRoute.Transactions) {
                        viewModel.selectExpense(null)
                        backStack.clear()
                        backStack.add(NavRoute.Transactions)
                    }
                },
                icon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                        contentDescription = "Transactions"
                    )
                },
                label = { Text("Transactions") }
            )
            item(
                selected = currentRoute == NavRoute.Insights,
                onClick = {
                    if (currentRoute != NavRoute.Insights) {
                        viewModel.selectExpense(null)
                        backStack.clear()
                        backStack.add(NavRoute.Insights)
                    }
                },
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Insights,
                        contentDescription = "Insights"
                    )
                },
                label = { Text("Insights") }
            )
        },
        modifier = modifier
    ) {
        NavDisplay(
            backStack = backStack,
            transitionSpec = {
                slideInHorizontally { it } + fadeIn() togetherWith slideOutHorizontally { -it } + fadeOut()
            },
            popTransitionSpec = {
                slideInHorizontally { -it } + fadeIn() togetherWith slideOutHorizontally { it } + fadeOut()
            },
            onBack = {
                if (backStack.size > 1) {
                    backStack.removeAt(backStack.size - 1)
                }
            },
            entryProvider = { key ->
                NavEntry(key) {
                    when (key) {
                        is NavRoute.Dashboard -> {
                            DashboardScreen(
                                state = dashboardState,
                                selectedTimeframe = selectedTimeframe,
                                onTimeframeSelected = { viewModel.selectTimeframe(it) },
                                onNavigateToTransactions = {
                                    viewModel.selectExpense(null)
                                    backStack.add(NavRoute.Transactions)
                                },
                                onCategoryClick = { catId ->
                                    viewModel.selectCategoryFilter(catId)
                                },
                                onPaymentModeClick = { mode ->
                                    viewModel.selectPaymentModeFilter(mode)
                                },
                                onRefundsClick = {
                                    viewModel.clearAllFilters()
                                    val refundCatId = dashboardState.refundCategoryId
                                    if (refundCatId != null) {
                                        viewModel.selectCategoryFilter(refundCatId)
                                    } else {
                                        viewModel.updateSearchQuery("refund")
                                    }
                                    viewModel.selectExpense(null)
                                    backStack.add(NavRoute.Transactions)
                                },
                                onExpenseClick = { expense ->
                                    viewModel.selectExpense(expense.id)
                                    backStack.add(NavRoute.TransactionDetail(expense.id))
                                },
                                onAddExpenseClick = { showAddExpenseDialog = true },
                                onShareCsvClick = { viewModel.shareCsv(context) },
                                onSaveCsvClick = { createDocumentLauncher.launch("expenses_export.csv") },
                                onImportCsvClick = { openDocumentLauncher.launch("*/*") },
                                onScanSmsClick = { viewModel.scanPastSms(context, showNoNewToast = true, forceFullScan = true) },
                                isScanningSms = isScanningSms,
                                smsScanScannedCount = smsScanScannedCount,
                                smsScanTotalCount = smsScanTotalCount,
                                selectedCustomMonthYear = selectedCustomMonthYear,
                                onCustomMonthSelected = { year, month ->
                                    viewModel.selectCustomMonth(year, month)
                                },
                                onOpenThemeDialog = { showThemeDialog = true }
                            )
                        }
                        is NavRoute.Transactions -> {
                            AdaptiveTransactionsScreen(
                                expenses = filteredExpenses,
                                categories = categories,
                                allExpenses = allExpenses,
                                selectedCategoryId = selectedCategoryId,
                                selectedPaymentMode = selectedPaymentModeFilter,
                                selectedTag = selectedTagFilter,
                                selectedType = selectedTypeFilter,
                                availableTags = allTags,
                                searchQuery = searchQuery,
                                selectedExpenseId = selectedExpenseId,
                                onSearchQueryChanged = { viewModel.updateSearchQuery(it) },
                                onCategorySelected = { viewModel.selectCategoryFilter(it) },
                                onPaymentModeSelected = { viewModel.selectPaymentModeFilter(it) },
                                onTagSelected = { viewModel.selectTagFilter(it) },
                                onTypeSelected = { viewModel.selectTypeFilter(it) },
                                onClearAllFilters = { viewModel.clearAllFilters() },
                                onExpenseClick = { expense ->
                                    viewModel.selectExpense(expense.id)
                                },
                                onCategoryChanged = { expense, catId ->
                                    viewModel.updateExpenseCategory(expense, catId)
                                },
                                onTagChanged = { expense, tag ->
                                    viewModel.updateExpenseTag(expense, tag)
                                },
                                onStatusChanged = { expense, status ->
                                    viewModel.updateExpenseStatus(expense, status)
                                },
                                onTypeChanged = { expense, type ->
                                    viewModel.updateExpenseType(expense, type)
                                },
                                onAddCategory = { name, color, onCreated ->
                                    viewModel.addCategory(name, color, onCreated)
                                },
                                onDeleteExpense = { expense ->
                                    viewModel.deleteExpense(expense)
                                },
                                onAddExpenseClick = { showAddExpenseDialog = true },
                                onShareCsvClick = { viewModel.shareCsv(context, filteredExpenses) },
                                onSaveCsvClick = { createDocumentLauncher.launch("expenses_export.csv") },
                                onImportCsvClick = { openDocumentLauncher.launch("*/*") },
                                onScanSmsClick = { viewModel.scanPastSms(context, showNoNewToast = true, forceFullScan = true) },
                                isScanningSms = isScanningSms,
                                smsScanScannedCount = smsScanScannedCount,
                                smsScanTotalCount = smsScanTotalCount,
                                onOpenThemeDialog = { showThemeDialog = true }
                            )
                        }
                        is NavRoute.Insights -> {
                            InsightsScreen(
                                categorySummaries = categoryPeriodSummaries,
                                tagSummaries = tagPeriodSummaries,
                                onViewTransactionsForCategory = { categoryId ->
                                    viewModel.clearAllFilters()
                                    viewModel.selectTimeframe(com.example.myfinance.ui.viewmodel.Timeframe.ALL)
                                    viewModel.selectCategoryFilter(categoryId)
                                    viewModel.selectExpense(null)
                                    backStack.add(NavRoute.Transactions)
                                },
                                onViewTransactionsForTag = { tagName ->
                                    viewModel.clearAllFilters()
                                    viewModel.selectTimeframe(com.example.myfinance.ui.viewmodel.Timeframe.ALL)
                                    viewModel.selectTagFilter(tagName)
                                    viewModel.selectExpense(null)
                                    backStack.add(NavRoute.Transactions)
                                },
                                onAddCategory = { name, color ->
                                    viewModel.addCategory(name, color)
                                },
                                onShareCsvClick = { viewModel.shareCsv(context) },
                                onSaveCsvClick = { createDocumentLauncher.launch("expenses_export.csv") },
                                onImportCsvClick = { openDocumentLauncher.launch("*/*") },
                                onScanSmsClick = { viewModel.scanPastSms(context, showNoNewToast = true, forceFullScan = true) },
                                isScanningSms = isScanningSms,
                                onOpenThemeDialog = { showThemeDialog = true }
                            )
                        }
                        is NavRoute.TransactionDetail -> {
                            val expense = allExpenses.find { it.id == key.expenseId }
                            TransactionDetailPane(
                                expense = expense,
                                categories = categories,
                                onCategoryChanged = { exp, catId ->
                                    viewModel.updateExpenseCategory(exp, catId)
                                },
                                availableTags = allTags,
                                onTagChanged = { exp, tag ->
                                    viewModel.updateExpenseTag(exp, tag)
                                },
                                onStatusChanged = { exp, status ->
                                    viewModel.updateExpenseStatus(exp, status)
                                },
                                onTypeChanged = { exp, type ->
                                    viewModel.updateExpenseType(exp, type)
                                },
                                onAddCategory = { name, color, onCreated ->
                                    viewModel.addCategory(name, color, onCreated)
                                },
                                onDeleteExpense = { exp ->
                                    viewModel.deleteExpense(exp)
                                    viewModel.selectExpense(null)
                                    if (backStack.size > 1) {
                                        backStack.removeAt(backStack.size - 1)
                                    }
                                },
                                onBack = {
                                    viewModel.selectExpense(null)
                                    if (backStack.size > 1) {
                                        backStack.removeAt(backStack.size - 1)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        )
    }

    if (showAddExpenseDialog) {
        AddExpenseDialog(
            categories = categories,
            onDismiss = { showAddExpenseDialog = false },
            onConfirm = { amount, merchant, account, catId, paymentMode, transactionType, tag ->
                viewModel.addManualExpense(amount, merchant, account, catId, paymentMode, transactionType, tag)
                showAddExpenseDialog = false
            }
        )
    }

    if (showThemeDialog) {
        ThemeSelectionDialog(
            currentThemeMode = themeMode,
            onThemeSelected = { mode ->
                viewModel.setThemeMode(mode)
            },
            onDismiss = { showThemeDialog = false }
        )
    }
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun AdaptiveTransactionsScreen(
    expenses: List<Expense>,
    categories: List<Category>,
    allExpenses: List<Expense>,
    selectedCategoryId: Int?,
    selectedPaymentMode: String?,
    searchQuery: String,
    selectedExpenseId: Int?,
    onSearchQueryChanged: (String) -> Unit,
    onCategorySelected: (Int?) -> Unit,
    onPaymentModeSelected: (String?) -> Unit,
    onClearAllFilters: () -> Unit,
    onExpenseClick: (Expense) -> Unit,
    onCategoryChanged: (Expense, Int?) -> Unit,
    onDeleteExpense: (Expense) -> Unit,
    onAddExpenseClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedTag: String? = null,
    selectedType: String? = null,
    availableTags: List<String> = emptyList(),
    onTagSelected: (String?) -> Unit = {},
    onTypeSelected: (String?) -> Unit = {},
    onTagChanged: (Expense, String?) -> Unit = { _, _ -> },
    onStatusChanged: (Expense, String) -> Unit = { _, _ -> },
    onTypeChanged: (Expense, String) -> Unit = { _, _ -> },
    onAddCategory: (name: String, color: Int, onCreated: (Int) -> Unit) -> Unit = { _, _, _ -> },
    onShareCsvClick: () -> Unit = {},
    onSaveCsvClick: () -> Unit = {},
    onImportCsvClick: () -> Unit = {},
    onScanSmsClick: () -> Unit = {},
    isScanningSms: Boolean = false,
    smsScanScannedCount: Int = 0,
    smsScanTotalCount: Int = 0,
    onOpenThemeDialog: () -> Unit = {}
) {
    val navigator = rememberListDetailPaneScaffoldNavigator<Int>()
    val coroutineScope = rememberCoroutineScope()

    // Intercept system back while viewing a transaction detail so it returns to the
    // filtered Transactions list (e.g., Refund category) instead of popping back to Dashboard.
    BackHandler(enabled = navigator.canNavigateBack()) {
        coroutineScope.launch {
            navigator.navigateBack()
        }
    }

    ListDetailPaneScaffold(
        directive = navigator.scaffoldDirective,
        value = navigator.scaffoldValue,
        listPane = {
            AnimatedPane {
                TransactionListScreen(
                    expenses = expenses,
                    categories = categories,
                    selectedCategoryId = selectedCategoryId,
                    selectedPaymentMode = selectedPaymentMode,
                    selectedTag = selectedTag,
                    selectedType = selectedType,
                    availableTags = availableTags,
                    searchQuery = searchQuery,
                    onSearchQueryChanged = onSearchQueryChanged,
                    onCategorySelected = onCategorySelected,
                    onPaymentModeSelected = onPaymentModeSelected,
                    onTagSelected = onTagSelected,
                    onTypeSelected = onTypeSelected,
                    onClearAllFilters = onClearAllFilters,
                    onExpenseClick = { expense ->
                        onExpenseClick(expense)
                        coroutineScope.launch {
                            navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, expense.id)
                        }
                    },
                    onAddExpenseClick = onAddExpenseClick,
                    onShareCsvClick = onShareCsvClick,
                    onSaveCsvClick = onSaveCsvClick,
                    onImportCsvClick = onImportCsvClick,
                    onScanSmsClick = onScanSmsClick,
                    isScanningSms = isScanningSms,
                    smsScanScannedCount = smsScanScannedCount,
                    smsScanTotalCount = smsScanTotalCount,
                    onOpenThemeDialog = onOpenThemeDialog
                )
            }
        },
        detailPane = {
            AnimatedPane {
                val expenseId = navigator.currentDestination?.contentKey ?: selectedExpenseId
                val expense = allExpenses.find { it.id == expenseId }
                TransactionDetailPane(
                    expense = expense,
                    categories = categories,
                    onCategoryChanged = onCategoryChanged,
                    availableTags = availableTags,
                    onTagChanged = onTagChanged,
                    onStatusChanged = onStatusChanged,
                    onTypeChanged = onTypeChanged,
                    onAddCategory = onAddCategory,
                    onDeleteExpense = { exp ->
                        onDeleteExpense(exp)
                        if (navigator.canNavigateBack()) {
                            coroutineScope.launch {
                                navigator.navigateBack()
                            }
                        }
                    },
                    onBack = if (navigator.canNavigateBack()) {
                        {
                            coroutineScope.launch {
                                navigator.navigateBack()
                            }
                        }
                    } else null
                )
            }
        },
        modifier = modifier.fillMaxSize()
    )
}
