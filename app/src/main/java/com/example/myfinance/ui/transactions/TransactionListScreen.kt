package com.example.myfinance.ui.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myfinance.data.Category
import com.example.myfinance.data.Expense
import com.example.myfinance.ui.components.ExportIconButton
import com.example.myfinance.ui.components.MonthYearPickerDialog
import com.example.myfinance.ui.components.SmsScanningBanner
import com.example.myfinance.ui.viewmodel.ExpenseViewModel
import com.example.myfinance.ui.viewmodel.Timeframe
import com.example.myfinance.util.SortOrder
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionListScreen(
    expenses: List<Expense>,
    categories: List<Category>,
    selectedCategoryId: Int?,
    searchQuery: String,
    onSearchQueryChanged: (String) -> Unit,
    onCategorySelected: (Int?) -> Unit,
    onExpenseClick: (Expense) -> Unit,
    onAddExpenseClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedTimeframe: Timeframe = Timeframe.THIS_MONTH,
    selectedCustomMonthYear: Pair<Int, Int> = remember {
        val c = Calendar.getInstance()
        c.get(Calendar.YEAR) to c.get(Calendar.MONTH)
    },
    onTimeframeSelected: (Timeframe) -> Unit = {},
    onCustomMonthSelected: (year: Int, month: Int) -> Unit = { _, _ -> },
    selectedPaymentMode: String? = null,
    selectedTag: String? = null,
    selectedType: String? = null,
    availableTags: List<String> = emptyList(),
    onPaymentModeSelected: (String?) -> Unit = {},
    onTagSelected: (String?) -> Unit = {},
    onTypeSelected: (String?) -> Unit = {},
    onClearAllFilters: () -> Unit = {},
    onShareCsvClick: () -> Unit = {},
    onSaveCsvClick: () -> Unit = {},
    onImportCsvClick: () -> Unit = {},
    onScanSmsClick: () -> Unit = {},
    isScanningSms: Boolean = false,
    smsScanScannedCount: Int = 0,
    smsScanTotalCount: Int = 0,
    onOpenThemeDialog: () -> Unit = {},
    sortOrder: SortOrder = SortOrder.NEWEST,
    onSortOrderSelected: (SortOrder) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onSwipeDelete: ((Expense) -> Unit)? = null,
    onRestoreExpense: ((Expense) -> Unit)? = null,
    onSwipeToggleStatus: ((Expense, String) -> Unit)? = null
) {
    val currencyFormat = remember { NumberFormat.getCurrencyInstance(Locale.forLanguageTag("en-IN")) }
    val dateFormat = remember { SimpleDateFormat("MMM dd, yyyy • h:mm a", Locale.US) }
    val monthFormat = remember { SimpleDateFormat("MMM yyyy", Locale.US) }
    val headerDateFormat = remember { SimpleDateFormat("EEE, dd MMM yyyy", Locale.US) }
    val categoryMap = remember(categories) { categories.associateBy { it.id } }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var showSortMenu by remember { mutableStateOf(false) }
    var showTimeframeMenu by remember { mutableStateOf(false) }
    var showMonthYearPicker by remember { mutableStateOf(false) }
    var showFiltersSheet by remember { mutableStateOf(false) }

    val customMonthLabel = remember(selectedCustomMonthYear) {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, selectedCustomMonthYear.first)
            set(Calendar.MONTH, selectedCustomMonthYear.second)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        monthFormat.format(cal.time)
    }

    val timeframeLabel = when (selectedTimeframe) {
        Timeframe.THIS_MONTH -> "This Month"
        Timeframe.LAST_MONTH -> "Last Month"
        Timeframe.LAST_3_MONTHS -> "3 Months"
        Timeframe.LAST_6_MONTHS -> "6 Months"
        Timeframe.LAST_1_YEAR -> "1 Year"
        Timeframe.ALL -> "All Time"
        Timeframe.CUSTOM_MONTH -> customMonthLabel
    }

    val activeFilterCount = listOfNotNull(
        selectedCategoryId,
        selectedPaymentMode,
        selectedTag?.takeIf { it.isNotBlank() },
        selectedType?.takeIf { it.isNotBlank() }
    ).size

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Transactions",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${expenses.size} • $timeframeLabel",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ExportIconButton(
                    onShareCsv = onShareCsvClick,
                    onSaveCsv = onSaveCsvClick,
                    onImportCsv = onImportCsvClick,
                    onScanSms = onScanSmsClick,
                    isScanningSms = isScanningSms,
                    onOpenThemeDialog = onOpenThemeDialog,
                    onOpenSettings = onOpenSettings
                )

                FloatingActionButton(
                    onClick = onAddExpenseClick,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(imageVector = Icons.Rounded.Add, contentDescription = "Add Expense")
                }
            }
        }

        // Live SMS Scanning Indicator
        SmsScanningBanner(
            isScanning = isScanningSms,
            scannedCount = smsScanScannedCount,
            totalCount = smsScanTotalCount
        )

        // Compact Pill Search Bar (single-line, 44dp height)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Search merchant, note, tag...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChanged,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChanged("") },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Clear,
                            contentDescription = "Clear search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Single Clean Controls Bar: Timeline | Filters (count) | Sort
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Timeline Dropdown Chip
            Box(modifier = Modifier.weight(1f)) {
                FilterChip(
                    selected = selectedTimeframe != Timeframe.ALL,
                    onClick = { showTimeframeMenu = true },
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(
                            text = timeframeLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.DateRange,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
                DropdownMenu(
                    expanded = showTimeframeMenu,
                    onDismissRequest = { showTimeframeMenu = false }
                ) {
                    listOf(
                        Timeframe.THIS_MONTH to "This Month",
                        Timeframe.LAST_MONTH to "Last Month",
                        Timeframe.LAST_3_MONTHS to "Last 3 Months",
                        Timeframe.LAST_6_MONTHS to "Last 6 Months",
                        Timeframe.LAST_1_YEAR to "Last 1 Year",
                        Timeframe.ALL to "All Time"
                    ).forEach { (tf, label) ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = label,
                                    fontWeight = if (selectedTimeframe == tf) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                showTimeframeMenu = false
                                onTimeframeSelected(tf)
                            }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Pick Month & Year...",
                                fontWeight = if (selectedTimeframe == Timeframe.CUSTOM_MONTH) FontWeight.Bold else FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = {
                            showTimeframeMenu = false
                            showMonthYearPicker = true
                        }
                    )
                }
            }

            // Consolidated Filters Sheet Button
            FilterChip(
                selected = activeFilterCount > 0,
                onClick = { showFiltersSheet = true },
                label = {
                    Text(
                        text = if (activeFilterCount > 0) "Filters ($activeFilterCount)" else "Filters",
                        maxLines = 1
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.FilterList,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )

            // Compact Sort Dropdown Chip
            Box {
                FilterChip(
                    selected = sortOrder != SortOrder.NEWEST,
                    onClick = { showSortMenu = true },
                    label = { Text(sortOrder.label, maxLines = 1) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = "Sort",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
                DropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { showSortMenu = false }
                ) {
                    SortOrder.entries.forEach { order ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = order.label,
                                    fontWeight = if (order == sortOrder) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                showSortMenu = false
                                onSortOrderSelected(order)
                            }
                        )
                    }
                }
            }
        }

        // Removable pills ONLY for currently active filters (zero clutter when none are active!)
        if (activeFilterCount > 0) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                selectedType?.takeIf { it.isNotBlank() }?.let { type ->
                    item("type") {
                        InputChip(
                            selected = true,
                            onClick = { onTypeSelected(null) },
                            label = { Text(type.lowercase().replaceFirstChar { it.uppercase() }) },
                            trailingIcon = {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(14.dp))
                            }
                        )
                    }
                }
                selectedPaymentMode?.let { mode ->
                    item("mode") {
                        InputChip(
                            selected = true,
                            onClick = { onPaymentModeSelected(null) },
                            label = { Text(mode) },
                            trailingIcon = {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(14.dp))
                            }
                        )
                    }
                }
                selectedCategoryId?.let { catId ->
                    val name = if (catId == ExpenseViewModel.UNCATEGORIZED_CATEGORY_ID) {
                        "Uncategorized"
                    } else {
                        categoryMap[catId]?.name ?: "Category"
                    }
                    item("cat") {
                        InputChip(
                            selected = true,
                            onClick = { onCategorySelected(null) },
                            label = { Text(name) },
                            trailingIcon = {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(14.dp))
                            }
                        )
                    }
                }
                selectedTag?.takeIf { it.isNotBlank() }?.let { tag ->
                    item("tag") {
                        InputChip(
                            selected = true,
                            onClick = { onTagSelected(null) },
                            label = { Text("#$tag") },
                            trailingIcon = {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(14.dp))
                            }
                        )
                    }
                }
                if (activeFilterCount > 1) {
                    item("clear") {
                        FilterChip(
                            selected = false,
                            onClick = onClearAllFilters,
                            label = { Text("Clear", color = MaterialTheme.colorScheme.error) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                            )
                        )
                    }
                }
            }
        }

        // Transaction List
        if (expenses.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 80.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No matching transactions in $timeframeLabel",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            val groupedByDay = remember(expenses, sortOrder) {
                if (sortOrder == SortOrder.NEWEST) {
                    val todayCal = Calendar.getInstance()
                    val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
                    expenses.groupBy { exp ->
                        val c = Calendar.getInstance().apply { timeInMillis = exp.date }
                        when {
                            c.get(Calendar.YEAR) == todayCal.get(Calendar.YEAR) &&
                                c.get(Calendar.DAY_OF_YEAR) == todayCal.get(Calendar.DAY_OF_YEAR) -> "Today"
                            c.get(Calendar.YEAR) == yesterdayCal.get(Calendar.YEAR) &&
                                c.get(Calendar.DAY_OF_YEAR) == yesterdayCal.get(Calendar.DAY_OF_YEAR) -> "Yesterday"
                            else -> headerDateFormat.format(Date(exp.date))
                        }
                    }
                } else {
                    emptyMap()
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (sortOrder == SortOrder.NEWEST) {
                    groupedByDay.forEach { (dayLabel, dayExpenses) ->
                        val dayNetSpent = dayExpenses
                            .filter {
                                it.status == Expense.STATUS_COMPLETED &&
                                    it.transactionType == Expense.TYPE_EXPENSE
                            }
                            .sumOf { it.amount }
                        item(key = "hdr_$dayLabel") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 2.dp, start = 4.dp, end = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = dayLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (dayNetSpent > 0.0) {
                                    Text(
                                        text = "- ${currencyFormat.format(dayNetSpent)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        items(dayExpenses, key = { it.id }) { expense ->
                            val category = expense.categoryId?.let { categoryMap[it] }
                            SwipeableTransactionRow(
                                expense = expense,
                                category = category,
                                currencyFormat = currencyFormat,
                                dateFormat = dateFormat,
                                onClick = { onExpenseClick(expense) },
                                onSwipeDelete = onSwipeDelete?.let { del ->
                                    {
                                        del(expense)
                                        coroutineScope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            val result = snackbarHostState.showSnackbar(
                                                message = "Deleted ${expense.merchantName ?: "transaction"}",
                                                actionLabel = if (onRestoreExpense != null) "Undo" else null,
                                                duration = SnackbarDuration.Short
                                            )
                                            if (result == SnackbarResult.ActionPerformed) {
                                                onRestoreExpense?.invoke(expense)
                                            }
                                        }
                                    }
                                },
                                onSwipeToggleStatus = onSwipeToggleStatus?.let { toggle ->
                                    {
                                        val isExcluded = expense.status != Expense.STATUS_COMPLETED
                                        val newStatus = if (isExcluded) Expense.STATUS_COMPLETED else Expense.STATUS_CANCELLED
                                        toggle(expense, newStatus)
                                        coroutineScope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            val result = snackbarHostState.showSnackbar(
                                                message = if (isExcluded) "Restored to totals" else "Marked Cancelled",
                                                actionLabel = "Undo",
                                                duration = SnackbarDuration.Short
                                            )
                                            if (result == SnackbarResult.ActionPerformed) {
                                                toggle(expense, expense.status)
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                } else {
                    items(expenses, key = { it.id }) { expense ->
                        val category = expense.categoryId?.let { categoryMap[it] }
                        SwipeableTransactionRow(
                            expense = expense,
                            category = category,
                            currencyFormat = currencyFormat,
                            dateFormat = dateFormat,
                            onClick = { onExpenseClick(expense) },
                            onSwipeDelete = onSwipeDelete?.let { del ->
                                {
                                    del(expense)
                                    coroutineScope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        val result = snackbarHostState.showSnackbar(
                                            message = "Deleted ${expense.merchantName ?: "transaction"}",
                                            actionLabel = if (onRestoreExpense != null) "Undo" else null,
                                            duration = SnackbarDuration.Short
                                        )
                                        if (result == SnackbarResult.ActionPerformed) {
                                            onRestoreExpense?.invoke(expense)
                                        }
                                    }
                                }
                            },
                            onSwipeToggleStatus = onSwipeToggleStatus?.let { toggle ->
                                {
                                    val isExcluded = expense.status != Expense.STATUS_COMPLETED
                                    val newStatus = if (isExcluded) Expense.STATUS_COMPLETED else Expense.STATUS_CANCELLED
                                    toggle(expense, newStatus)
                                    coroutineScope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        val result = snackbarHostState.showSnackbar(
                                            message = if (isExcluded) "Restored to totals" else "Marked Cancelled",
                                            actionLabel = "Undo",
                                            duration = SnackbarDuration.Short
                                        )
                                        if (result == SnackbarResult.ActionPerformed) {
                                            toggle(expense, expense.status)
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp, start = 16.dp, end = 16.dp)
        )
    }

    // Month & Year Picker Dialog
    if (showMonthYearPicker) {
        MonthYearPickerDialog(
            initialYear = selectedCustomMonthYear.first,
            initialMonth = selectedCustomMonthYear.second,
            onDismiss = { showMonthYearPicker = false },
            onConfirm = { year, month ->
                showMonthYearPicker = false
                onCustomMonthSelected(year, month)
            }
        )
    }

    // Consolidated Filter Bottom Sheet
    if (showFiltersSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFiltersSheet = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Filter Transactions",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (activeFilterCount > 0) {
                        OutlinedButton(onClick = onClearAllFilters) {
                            Text("Clear All")
                        }
                    }
                }

                // Transaction Type
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Type", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = selectedType.isNullOrBlank(),
                            onClick = { onTypeSelected(null) },
                            label = { Text("All") }
                        )
                        listOf(
                            Expense.TYPE_EXPENSE to "Expense",
                            Expense.TYPE_INCOME to "Income",
                            Expense.TYPE_INVESTMENT to "Investment",
                            Expense.TYPE_TRANSFER to "ATM / Transfer"
                        ).forEach { (key, label) ->
                            val isSelected = selectedType?.equals(key, ignoreCase = true) == true
                            FilterChip(
                                selected = isSelected,
                                onClick = { onTypeSelected(if (isSelected) null else key) },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                // Payment Mode
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Payment Mode", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = selectedPaymentMode == null,
                            onClick = { onPaymentModeSelected(null) },
                            label = { Text("All") }
                        )
                        listOf(
                            Triple("UPI", "UPI", Icons.Rounded.QrCodeScanner),
                            Triple("CARD", "Card", Icons.Rounded.CreditCard),
                            Triple("CASH", "Cash", Icons.Rounded.Payments)
                        ).forEach { (key, label, icon) ->
                            val isSelected = selectedPaymentMode?.equals(key, ignoreCase = true) == true
                            FilterChip(
                                selected = isSelected,
                                onClick = { onPaymentModeSelected(if (isSelected) null else key) },
                                label = { Text(label) },
                                leadingIcon = {
                                    Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            )
                        }
                    }
                }

                // Category
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Category", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategoryId == null,
                            onClick = { onCategorySelected(null) },
                            label = { Text("All") }
                        )
                        val uncatSelected = selectedCategoryId == ExpenseViewModel.UNCATEGORIZED_CATEGORY_ID
                        FilterChip(
                            selected = uncatSelected,
                            onClick = {
                                onCategorySelected(
                                    if (uncatSelected) null else ExpenseViewModel.UNCATEGORIZED_CATEGORY_ID
                                )
                            },
                            label = { Text("Uncategorized") },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF9E9E9E))
                                )
                            }
                        )
                        categories.forEach { category ->
                            val isSelected = selectedCategoryId == category.id
                            val catColor = category.color?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
                            FilterChip(
                                selected = isSelected,
                                onClick = { onCategorySelected(if (isSelected) null else category.id) },
                                label = { Text(category.name) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(catColor)
                                    )
                                }
                            )
                        }
                    }
                }

                // Tag
                if (availableTags.isNotEmpty() || !selectedTag.isNullOrBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Tag", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = selectedTag.isNullOrBlank(),
                                onClick = { onTagSelected(null) },
                                label = { Text("All") }
                            )
                            availableTags.forEach { tag ->
                                val isSelected = selectedTag?.equals(tag, ignoreCase = true) == true
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onTagSelected(if (isSelected) null else tag) },
                                    label = { Text(tag) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Label,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = { showFiltersSheet = false },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Done", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableTransactionRow(
    expense: Expense,
    category: Category?,
    currencyFormat: NumberFormat,
    dateFormat: SimpleDateFormat,
    onClick: () -> Unit,
    onSwipeDelete: (() -> Unit)?,
    onSwipeToggleStatus: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    if (onSwipeDelete == null && onSwipeToggleStatus == null) {
        TransactionRowCard(
            expense = expense,
            category = category,
            currencyFormat = currencyFormat,
            dateFormat = dateFormat,
            onClick = onClick,
            modifier = modifier
        )
        return
    }

    val isExcluded = expense.status != Expense.STATUS_COMPLETED
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.EndToStart -> {
                    onSwipeDelete?.invoke()
                    onSwipeDelete != null
                }
                SwipeToDismissBoxValue.StartToEnd -> {
                    onSwipeToggleStatus?.invoke()
                    false // Snap row back cleanly after toggling Cancelled/Active
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        enableDismissFromStartToEnd = onSwipeToggleStatus != null,
        enableDismissFromEndToStart = onSwipeDelete != null,
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val bgColor = when (direction) {
                SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.errorContainer
                SwipeToDismissBoxValue.StartToEnd -> if (isExcluded) Color(0xFFE8F5E9) else MaterialTheme.colorScheme.secondaryContainer
                else -> Color.Transparent
            }
            val icon = when (direction) {
                SwipeToDismissBoxValue.EndToStart -> Icons.Rounded.Delete
                SwipeToDismissBoxValue.StartToEnd -> if (isExcluded) Icons.Rounded.CheckCircle else Icons.Rounded.Block
                else -> null
            }
            val alignment = when (direction) {
                SwipeToDismissBoxValue.EndToStart -> Alignment.CenterEnd
                else -> Alignment.CenterStart
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(24.dp))
                    .background(bgColor)
                    .padding(horizontal = 20.dp),
                contentAlignment = alignment
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = when (direction) {
                            SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.onErrorContainer
                            SwipeToDismissBoxValue.StartToEnd -> if (isExcluded) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSecondaryContainer
                            else -> Color.Transparent
                        }
                    )
                }
            }
        }
    ) {
        TransactionRowCard(
            expense = expense,
            category = category,
            currencyFormat = currencyFormat,
            dateFormat = dateFormat,
            onClick = onClick
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionRowCard(
    expense: Expense,
    category: Category?,
    currencyFormat: NumberFormat,
    dateFormat: SimpleDateFormat,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val categoryColor = category?.color?.let { Color(it) } ?: Color.Gray
    val isIncome = expense.transactionType == Expense.TYPE_INCOME
    val isInvestment = expense.transactionType == Expense.TYPE_INVESTMENT
    val isTransfer = expense.transactionType == Expense.TYPE_TRANSFER

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = when {
                        isIncome -> Color(0xFFE8F5E9)
                        isInvestment -> Color(0xFFE8EAF6)
                        isTransfer -> Color(0xFFECEFF1)
                        else -> categoryColor.copy(alpha = 0.15f)
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when {
                                isIncome -> Icons.AutoMirrored.Rounded.TrendingUp
                                isInvestment -> Icons.Rounded.Savings
                                isTransfer -> Icons.Rounded.SwapHoriz
                                else -> Icons.AutoMirrored.Rounded.ReceiptLong
                            },
                            contentDescription = null,
                            tint = when {
                                isIncome -> Color(0xFF2E7D32)
                                isInvestment -> Color(0xFF3949AB)
                                isTransfer -> Color(0xFF546E7A)
                                else -> categoryColor
                            },
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = expense.merchantName ?: "Unknown Merchant",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!expense.smsRawContent.isNullOrBlank()) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.Sms,
                                contentDescription = "Parsed from SMS",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        if (!expense.notes.isNullOrBlank()) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Notes,
                                contentDescription = "Has notes",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        PaymentModeBadge(paymentMode = expense.paymentMode)

                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = categoryColor.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = category?.name ?: "Uncategorized",
                                style = MaterialTheme.typography.labelSmall,
                                color = categoryColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        if (!expense.tag.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Label,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(10.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = expense.tag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        if (expense.status == Expense.STATUS_CANCELLED || expense.status == Expense.STATUS_REFUNDED) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = expense.status.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        if (isIncome || isInvestment || isTransfer) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = when {
                                    isIncome -> Color(0xFFE8F5E9)
                                    isInvestment -> Color(0xFFE8EAF6)
                                    else -> Color(0xFFECEFF1)
                                }
                            ) {
                                Text(
                                    text = when {
                                        isIncome -> "INCOME"
                                        isInvestment -> "INVESTMENT"
                                        else -> "TRANSFER"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when {
                                        isIncome -> Color(0xFF2E7D32)
                                        isInvestment -> Color(0xFF3949AB)
                                        else -> Color(0xFF37474F)
                                    },
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "${expense.account} • ${dateFormat.format(Date(expense.date))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            val isExcluded = expense.status == Expense.STATUS_CANCELLED || expense.status == Expense.STATUS_REFUNDED
            Text(
                text = when {
                    isIncome -> "+ ${currencyFormat.format(expense.amount)}"
                    isInvestment -> currencyFormat.format(expense.amount)
                    isTransfer -> "↔ ${currencyFormat.format(expense.amount)}"
                    else -> "- ${currencyFormat.format(expense.amount)}"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textDecoration = if (isExcluded) TextDecoration.LineThrough else TextDecoration.None,
                color = when {
                    isExcluded -> MaterialTheme.colorScheme.onSurfaceVariant
                    isIncome -> Color(0xFF2E7D32)
                    isInvestment -> Color(0xFF5C6BC0)
                    isTransfer -> Color(0xFF546E7A)
                    else -> MaterialTheme.colorScheme.error
                }
            )
        }
    }
}

@Composable
fun PaymentModeBadge(
    paymentMode: String,
    modifier: Modifier = Modifier
) {
    val (label, icon, color) = when (paymentMode.uppercase()) {
        "UPI" -> Triple("UPI", Icons.Rounded.QrCodeScanner, Color(0xFF7C4DFF))
        "CASH" -> Triple("Cash", Icons.Rounded.Payments, Color(0xFF2E7D32))
        else -> Triple("Card", Icons.Rounded.CreditCard, Color(0xFF0288D1))
    }

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.12f),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
