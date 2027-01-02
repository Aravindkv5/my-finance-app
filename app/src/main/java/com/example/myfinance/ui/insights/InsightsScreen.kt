package com.example.myfinance.ui.insights

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material3.IconButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myfinance.data.Category
import com.example.myfinance.data.Expense
import com.example.myfinance.ui.components.CategoryFormDialog
import com.example.myfinance.ui.components.CategoryPickerSheet
import com.example.myfinance.ui.components.CreateCategoryDialog
import com.example.myfinance.ui.components.ExportIconButton
import com.example.myfinance.ui.viewmodel.EntityPeriodSummary
import com.example.myfinance.ui.viewmodel.ExpenseViewModel
import com.example.myfinance.ui.viewmodel.Timeframe
import com.example.myfinance.util.MerchantGroup
import com.example.myfinance.util.MonthlyTrendPoint
import com.example.myfinance.util.RecurringBill
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsScreen(
    categorySummaries: List<EntityPeriodSummary>,
    tagSummaries: List<EntityPeriodSummary>,
    onViewTransactionsForCategory: (categoryId: Int, timeframe: Timeframe) -> Unit,
    onViewTransactionsForTag: (tagName: String, timeframe: Timeframe) -> Unit,
    modifier: Modifier = Modifier,
    categories: List<Category> = emptyList(),
    monthlyTrends: List<MonthlyTrendPoint> = emptyList(),
    recurringBills: List<RecurringBill> = emptyList(),
    uncategorizedGroups: List<MerchantGroup> = emptyList(),
    onAddCategory: (name: String, color: Int, onCreated: ((Int) -> Unit)?) -> Unit = { _, _, _ -> },
    onUpdateCategory: (Category) -> Unit = {},
    onDeleteCategory: (Category) -> Unit = {},
    onRenameOrMergeTag: (oldTag: String, newTag: String?) -> Unit = { _, _ -> },
    onBulkAssignUncategorizedCategory: (sampleExpense: Expense, categoryId: Int?) -> Unit = { _, _ -> },
    onExpenseClick: (Expense) -> Unit = {},
    categoryBudgets: Map<Int, Double> = emptyMap(),
    onSetCategoryBudget: (categoryId: Int, amount: Double) -> Unit = { _, _ -> },
    onShareCsvClick: () -> Unit = {},
    onSaveCsvClick: () -> Unit = {},
    onImportCsvClick: () -> Unit = {},
    onScanSmsClick: () -> Unit = {},
    isScanningSms: Boolean = false,
    onOpenThemeDialog: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    val currencyFormat = remember { NumberFormat.getCurrencyInstance(Locale.forLanguageTag("en-IN")) }
    val compactFormat = remember {
        NumberFormat.getCurrencyInstance(Locale.forLanguageTag("en-IN")).apply {
            maximumFractionDigits = 0
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Categories, 1 = Tags
    var selectedSummary by remember { mutableStateOf<EntityPeriodSummary?>(null) }
    var showCreateCategoryDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<Category?>(null) }
    var editingTagName by remember { mutableStateOf<String?>(null) }
    var deletingTagName by remember { mutableStateOf<String?>(null) }
    var showBulkOrganizeSheet by remember { mutableStateOf(false) }
    var selectedMerchantKey by remember { mutableStateOf<String?>(null) }
    var groupToCategorize by remember { mutableStateOf<MerchantGroup?>(null) }
    var showCreateCategoryForBulk by remember { mutableStateOf(false) }

    val selectedMerchantGroup = remember(selectedMerchantKey, uncategorizedGroups) {
        selectedMerchantKey?.let { key ->
            uncategorizedGroups.firstOrNull { it.merchantName.equals(key, ignoreCase = true) }
        }
    }

    val itemsToShow = if (selectedTab == 0) categorySummaries else tagSummaries

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Insights",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = "Trends, subscriptions & category manager",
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
                    FilledTonalIconButton(
                        onClick = { showCreateCategoryDialog = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "New Category"
                        )
                    }
                }
            }
        }

        // 6-Month Spending Trend Chart
        if (monthlyTrends.isNotEmpty()) {
            item {
                MonthlyTrendChartCard(
                    trends = monthlyTrends,
                    compactFormat = compactFormat
                )
            }
        }

        // Bulk Organize Banner for Uncategorized Merchants
        if (uncategorizedGroups.isNotEmpty()) {
            item {
                val totalUncatCount = uncategorizedGroups.sumOf { it.count }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showBulkOrganizeSheet = true },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.FolderSpecial,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "Organize Uncategorized",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${uncategorizedGroups.size} merchant${if (uncategorizedGroups.size == 1) "" else "s"} • $totalUncatCount txn${if (totalUncatCount == 1) "" else "s"} waiting",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Open bulk organizer"
                        )
                    }
                }
            }
        }

        // Segmented Toggle: Categories | Tags
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Category,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    label = { Text("Categories (${categorySummaries.size})") }
                )
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Label,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    label = { Text("Tags (${tagSummaries.size})") }
                )
            }
        }

        // List of Categories or Tags
        if (itemsToShow.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = if (selectedTab == 0) Icons.Rounded.Category else Icons.AutoMirrored.Rounded.Label,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (selectedTab == 0) "No categories yet" else "No tags added yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (selectedTab == 1) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Open any transaction to add a tag",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }
        } else {
            items(itemsToShow, key = { it.key }) { summary ->
                val budget = if (!summary.isTag && summary.categoryId != null) {
                    categoryBudgets[summary.categoryId] ?: 0.0
                } else 0.0
                EntitySummaryRowCard(
                    summary = summary,
                    currencyFormat = currencyFormat,
                    budgetLimit = budget,
                    onClick = { selectedSummary = summary }
                )
            }
        }

        // Auto-Detected Recurring Bills & Subscriptions (bottom of Insights)
        if (recurringBills.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                RecurringBillsCard(
                    bills = recurringBills,
                    currencyFormat = currencyFormat
                )
            }
        }
    }

    // Period Breakdown & Management Bottom Sheet
    selectedSummary?.let { summary ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val canManage = if (summary.isTag) {
            !summary.tagName.isNullOrBlank()
        } else {
            summary.categoryId != null && summary.categoryId != ExpenseViewModel.UNCATEGORIZED_CATEGORY_ID
        }
        ModalBottomSheet(
            onDismissRequest = { selectedSummary = null },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            val catBudget = if (!summary.isTag && summary.categoryId != null) {
                categoryBudgets[summary.categoryId] ?: 0.0
            } else 0.0
            EntityPeriodDetailSheetContent(
                summary = summary,
                currencyFormat = currencyFormat,
                budgetLimit = catBudget,
                onSaveBudget = if (!summary.isTag && summary.categoryId != null && summary.categoryId != ExpenseViewModel.UNCATEGORIZED_CATEGORY_ID) {
                    { amount -> onSetCategoryBudget(summary.categoryId, amount) }
                } else null,
                onViewTransactions = { timeframe ->
                    selectedSummary = null
                    if (summary.isTag && summary.tagName != null) {
                        onViewTransactionsForTag(summary.tagName, timeframe)
                    } else if (!summary.isTag && summary.categoryId != null) {
                        onViewTransactionsForCategory(summary.categoryId, timeframe)
                    }
                },
                onEdit = if (canManage) {
                    {
                        selectedSummary = null
                        if (summary.isTag && summary.tagName != null) {
                            editingTagName = summary.tagName
                        } else if (summary.categoryId != null) {
                            editingCategory = categories.find { it.id == summary.categoryId }
                        }
                    }
                } else null,
                onDelete = if (canManage) {
                    {
                        selectedSummary = null
                        if (summary.isTag && summary.tagName != null) {
                            deletingTagName = summary.tagName
                        } else if (summary.categoryId != null) {
                            editingCategory = categories.find { it.id == summary.categoryId }
                        }
                    }
                } else null
            )
        }
    }

    // Bulk Organize Uncategorized Bottom Sheet (List -> Merchant Transactions Preview -> Assign/Add Category)
    if (showBulkOrganizeSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val txnDateFormat = remember { SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.US) }
        ModalBottomSheet(
            onDismissRequest = {
                showBulkOrganizeSheet = false
                selectedMerchantKey = null
            },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            val activeGroup = selectedMerchantGroup
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (activeGroup == null) {
                    Text(
                        text = "Organize Uncategorized",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tap a merchant to inspect its transactions and assign or create a category.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (uncategorizedGroups.isEmpty()) {
                        Text(
                            text = "All caught up! No uncategorized transactions left.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(vertical = 20.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(400.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(uncategorizedGroups, key = { it.merchantName.lowercase() }) { group ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedMerchantKey = group.merchantName },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = group.merchantName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${group.count} transaction${if (group.count == 1) "" else "s"}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = currencyFormat.format(group.totalAmount),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.ChevronRight,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Merchant Transactions Preview + Assign / Add Category Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(onClick = { selectedMerchantKey = null }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to merchants"
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeGroup.merchantName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${activeGroup.count} transaction${if (activeGroup.count == 1) "" else "s"} • ${currencyFormat.format(activeGroup.totalAmount)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { groupToCategorize = activeGroup },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Category,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Assign Category",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                groupToCategorize = activeGroup
                                showCreateCategoryForBulk = true
                            },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("New", maxLines = 1)
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(activeGroup.expenses, key = { it.id }) { exp ->
                            val isIncome = exp.transactionType == Expense.TYPE_INCOME
                            val isInvestment = exp.transactionType == Expense.TYPE_INVESTMENT
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showBulkOrganizeSheet = false
                                        selectedMerchantKey = null
                                        onExpenseClick(exp)
                                    },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = txnDateFormat.format(Date(exp.date)),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = when {
                                                isIncome -> "+ ${currencyFormat.format(exp.amount)}"
                                                isInvestment -> currencyFormat.format(exp.amount)
                                                else -> "- ${currencyFormat.format(exp.amount)}"
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = when {
                                                isIncome -> Color(0xFF2E7D32)
                                                isInvestment -> Color(0xFF5C6BC0)
                                                else -> MaterialTheme.colorScheme.error
                                            }
                                        )
                                    }
                                    Text(
                                        text = "${exp.paymentMode} • ${exp.account}${if (exp.transactionType != Expense.TYPE_EXPENSE) " • ${exp.transactionType}" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!exp.smsRawContent.isNullOrBlank()) {
                                        Text(
                                            text = exp.smsRawContent,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Category Picker for Bulk Organizer
    groupToCategorize?.let { group ->
        CategoryPickerSheet(
            categories = categories,
            selectedCategoryId = null,
            subtitle = "Applies to all ${group.count} \"${group.merchantName}\" transactions",
            onCategorySelected = { catId ->
                onBulkAssignUncategorizedCategory(group.sampleExpense, catId)
                groupToCategorize = null
                selectedMerchantKey = null
            },
            onNewCategoryClick = {
                showCreateCategoryForBulk = true
            },
            onDismiss = { groupToCategorize = null }
        )
    }

    if (showCreateCategoryForBulk) {
        val targetGroup = groupToCategorize
        CreateCategoryDialog(
            onDismiss = { showCreateCategoryForBulk = false },
            onCreate = { name, color ->
                showCreateCategoryForBulk = false
                onAddCategory(name, color) { createdId ->
                    if (targetGroup != null) {
                        onBulkAssignUncategorizedCategory(targetGroup.sampleExpense, createdId)
                        groupToCategorize = null
                        selectedMerchantKey = null
                    }
                }
            }
        )
    }

    if (showCreateCategoryDialog) {
        CreateCategoryDialog(
            onDismiss = { showCreateCategoryDialog = false },
            onCreate = { name, color ->
                showCreateCategoryDialog = false
                onAddCategory(name, color, null)
            }
        )
    }

    editingCategory?.let { category ->
        CategoryFormDialog(
            title = "Edit Category",
            confirmLabel = "Save",
            initialName = category.name,
            initialColor = category.color ?: 0xFF78909C.toInt(),
            onDismiss = { editingCategory = null },
            onSave = { name, color ->
                editingCategory = null
                onUpdateCategory(category.copy(name = name, color = color))
            },
            onDelete = {
                editingCategory = null
                onDeleteCategory(category)
            }
        )
    }

    editingTagName?.let { oldTag ->
        var newTagText by remember(oldTag) { mutableStateOf(oldTag) }
        AlertDialog(
            onDismissRequest = { editingTagName = null },
            title = { Text("Rename or Merge Tag", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newTagText,
                        onValueChange = { newTagText = it },
                        label = { Text("Tag name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Tip: Entering an existing tag name will merge all \"$oldTag\" transactions into it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        editingTagName = null
                        onRenameOrMergeTag(oldTag, newTagText.trim())
                    },
                    enabled = newTagText.trim().isNotBlank()
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingTagName = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    deletingTagName?.let { tagToDelete ->
        AlertDialog(
            onDismissRequest = { deletingTagName = null },
            title = { Text("Remove Tag?") },
            text = {
                Text("This will remove the tag \"$tagToDelete\" from all matching transactions without deleting any transactions.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        deletingTagName = null
                        onRenameOrMergeTag(tagToDelete, null)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingTagName = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun MonthlyTrendChartCard(
    trends: List<MonthlyTrendPoint>,
    compactFormat: NumberFormat
) {
    val haptic = LocalHapticFeedback.current
    // Default to latest month; null means showing the 6-month combined summary
    var selectedIndex by remember(trends.size) {
        mutableStateOf<Int?>(trends.lastIndex.takeIf { it >= 0 })
    }

    val maxVal = trends.maxOfOrNull { maxOf(it.expenseTotal, it.investmentTotal) }?.takeIf { it > 0 } ?: 1.0
    val expenseTop = Color(0xFFFF6B6B)
    val expenseBottom = Color(0xFFD32F2F)
    val investmentTop = Color(0xFF7986CB)
    val investmentBottom = Color(0xFF3949AB)
    val incomeColor = Color(0xFF4CAF50)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val highlightBg = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)

    val selectedPoint = selectedIndex?.let { trends.getOrNull(it) }
    val displayTitle = selectedPoint?.let {
        "${it.label} ${it.year}"
    } ?: "Last ${trends.size} Months"
    val displayExpense = selectedPoint?.expenseTotal ?: trends.sumOf { it.expenseTotal }
    val displayInvested = selectedPoint?.investmentTotal ?: trends.sumOf { it.investmentTotal }
    val displayIncome = selectedPoint?.incomeTotal ?: trends.sumOf { it.incomeTotal }
    val displayNet = displayIncome - displayExpense - displayInvested

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "6-Month Trend",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tap a bar to inspect month",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selectedIndex == null) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedIndex = if (selectedIndex == null) trends.lastIndex else null
                        }
                ) {
                    Text(
                        text = if (selectedIndex == null) "6M Total" else "Show 6M",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selectedIndex == null) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Dynamic Detail Summary Strip
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                AnimatedContent(
                    targetState = Triple(displayTitle, displayExpense, displayInvested) to (displayIncome to displayNet),
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                    },
                    label = "TrendDetailStrip"
                ) { (left, right) ->
                    val (title, expVal, invVal) = left
                    val (incVal, netVal) = right
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            if (incVal > 0.0) {
                                Text(
                                    text = "Net ${if (netVal >= 0) "+" else ""}${compactFormat.format(netVal)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (netVal >= 0) incomeColor else expenseTop
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TrendStatPill(label = "Spent", value = compactFormat.format(expVal), dotColor = expenseTop)
                            TrendStatPill(label = "Invested", value = compactFormat.format(invVal), dotColor = investmentTop)
                            if (incVal > 0.0) {
                                TrendStatPill(label = "Income", value = compactFormat.format(incVal), dotColor = incomeColor)
                            }
                        }
                    }
                }
            }

            // Interactive Chart with dashed gridlines + Y-axis labels
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                // Y-axis compact scale labels
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(top = 18.dp, bottom = 24.dp, end = 6.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = formatAxisAmount(maxVal),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                    )
                    Text(
                        text = formatAxisAmount(maxVal * 0.5),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                    )
                    Text(
                        text = "₹0",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    // Horizontal dashed gridlines behind bars
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 22.dp, bottom = 28.dp)
                    ) {
                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, 0f),
                            end = Offset(size.width, 0f),
                            strokeWidth = 1.5f,
                            pathEffect = dashEffect
                        )
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, size.height / 2f),
                            end = Offset(size.width, size.height / 2f),
                            strokeWidth = 1.5f,
                            pathEffect = dashEffect
                        )
                        drawLine(
                            color = gridColor.copy(alpha = 0.9f),
                            start = Offset(0f, size.height),
                            end = Offset(size.width, size.height),
                            strokeWidth = 2f
                        )
                    }

                    // Bars Row
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        trends.forEachIndexed { index, point ->
                            val isSelected = selectedIndex == index
                            val isDimmed = selectedIndex != null && !isSelected
                            val colAlpha by animateFloatAsState(
                                targetValue = if (isDimmed) 0.48f else 1f,
                                animationSpec = tween(220),
                                label = "colAlpha_$index"
                            )
                            val colBg by animateColorAsState(
                                targetValue = if (isSelected) highlightBg else Color.Transparent,
                                animationSpec = tween(220),
                                label = "colBg_$index"
                            )
                            val expFraction by animateFloatAsState(
                                targetValue = (point.expenseTotal / maxVal).toFloat().coerceIn(0f, 1f),
                                animationSpec = tween(520, easing = FastOutSlowInEasing),
                                label = "exp_${point.label}"
                            )
                            val invFraction by animateFloatAsState(
                                targetValue = (point.investmentTotal / maxVal).toFloat().coerceIn(0f, 1f),
                                animationSpec = tween(520, easing = FastOutSlowInEasing),
                                label = "inv_${point.label}"
                            )

                            val peakLabel = formatAxisAmount(maxOf(point.expenseTotal, point.investmentTotal))

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colBg)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedIndex = if (selectedIndex == index) null else index
                                    }
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                // Peak value badge above selected month
                                Box(
                                    modifier = Modifier.height(18.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected && maxOf(point.expenseTotal, point.investmentTotal) > 0) {
                                        Text(
                                            text = peakLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .alpha(colAlpha),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        verticalAlignment = Alignment.Bottom,
                                        modifier = Modifier.fillMaxHeight()
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(if (isSelected) 13.dp else 11.dp)
                                                .fillMaxHeight(
                                                    expFraction.coerceAtLeast(if (point.expenseTotal > 0) 0.04f else 0f)
                                                )
                                                .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                                .background(
                                                    Brush.verticalGradient(listOf(expenseTop, expenseBottom))
                                                )
                                        )
                                        Box(
                                            modifier = Modifier
                                                .width(if (isSelected) 13.dp else 11.dp)
                                                .fillMaxHeight(
                                                    invFraction.coerceAtLeast(if (point.investmentTotal > 0) 0.04f else 0f)
                                                )
                                                .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                                .background(
                                                    Brush.verticalGradient(listOf(investmentTop, investmentBottom))
                                                )
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = point.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrendStatPill(label: String, value: String, dotColor: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

private fun formatAxisAmount(value: Double): String {
    return when {
        value >= 100_000.0 -> {
            val lakhs = value / 100_000.0
            if (lakhs >= 10.0) "₹${lakhs.toInt()}L" else String.format(Locale.US, "₹%.1fL", lakhs)
        }
        value >= 1_000.0 -> {
            val k = value / 1_000.0
            if (k >= 10.0) "₹${k.toInt()}k" else String.format(Locale.US, "₹%.1fk", k)
        }
        value > 0.0 -> "₹${value.toInt()}"
        else -> "₹0"
    }
}

@Composable
private fun RecurringBillsCard(
    bills: List<RecurringBill>,
    currencyFormat: NumberFormat
) {
    var expanded by remember { mutableStateOf(false) }
    val dateFormat = remember { SimpleDateFormat("dd MMM", Locale.US) }
    val totalMonthly = bills.sumOf { it.averageAmount }
    val visibleBills = if (expanded) bills else bills.take(3)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { if (bills.size > 3) expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Autorenew,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Recurring & Subscriptions",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${bills.size} detected • ~${currencyFormat.format(totalMonthly)}/mo",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (bills.size > 3) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Show less" else "Show all"
                    )
                }
            }

            Text(
                text = "Auto-detected from similar amounts charged across 2+ months",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )

            visibleBills.forEachIndexed { idx, bill ->
                if (idx > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = bill.merchantName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${bill.occurrenceCount}× • ${bill.paymentMode} • Next ~${dateFormat.format(Date(bill.nextExpectedMillis))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = currencyFormat.format(bill.averageAmount),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun EntitySummaryRowCard(
    summary: EntityPeriodSummary,
    currencyFormat: NumberFormat,
    budgetLimit: Double = 0.0,
    onClick: () -> Unit
) {
    val accent = Color(summary.colorInt)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = 0.18f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (summary.isTag) Icons.AutoMirrored.Rounded.Label else Icons.Rounded.Category,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            text = summary.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${summary.allTimeCount} txn${if (summary.allTimeCount == 1) "" else "s"} • All time ${currencyFormat.format(summary.allTimeAmount)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = currencyFormat.format(summary.thisMonthAmount),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (summary.thisMonthAmount > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (budgetLimit > 0.0) "of ${currencyFormat.format(budgetLimit)}" else "This month",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "View details",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (budgetLimit > 0.0) {
                val ratio = (summary.thisMonthAmount / budgetLimit).toFloat()
                val barColor = when {
                    ratio >= 1f -> MaterialTheme.colorScheme.error
                    ratio >= 0.8f -> Color(0xFFF59E0B)
                    else -> Color(0xFF22C55E)
                }
                LinearProgressIndicator(
                    progress = { ratio.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = barColor,
                    trackColor = barColor.copy(alpha = 0.16f)
                )
            }
        }
    }
}

@Composable
fun EntityPeriodDetailSheetContent(
    summary: EntityPeriodSummary,
    currencyFormat: NumberFormat,
    onViewTransactions: (Timeframe) -> Unit,
    modifier: Modifier = Modifier,
    budgetLimit: Double = 0.0,
    onSaveBudget: ((Double) -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val accent = Color(summary.colorInt)
    val maxAmount = summary.periods.maxOfOrNull { it.totalAmount }?.takeIf { it > 0 } ?: 1.0
    var showBudgetDialog by remember { mutableStateOf(false) }

    if (showBudgetDialog && onSaveBudget != null) {
        var budgetText by remember(budgetLimit) {
            mutableStateOf(if (budgetLimit > 0.0) budgetLimit.toLong().toString() else "")
        }
        AlertDialog(
            onDismissRequest = { showBudgetDialog = false },
            title = { Text("${summary.name} Monthly Budget", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = budgetText,
                    onValueChange = { input -> budgetText = input.filter { it.isDigit() || it == '.' } },
                    label = { Text("Budget limit (₹)") },
                    placeholder = { Text("Leave blank to remove") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    showBudgetDialog = false
                    onSaveBudget(budgetText.trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0)
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBudgetDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Sheet Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = 0.2f),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (summary.isTag) Icons.AutoMirrored.Rounded.Label else Icons.Rounded.Category,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (summary.isTag) "Tag Spending Breakdown" else "Category Spending Breakdown",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Manage Actions (Edit / Delete)
        if (onEdit != null || onDelete != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (onEdit != null) {
                    OutlinedButton(
                        onClick = onEdit,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (summary.isTag) "Rename / Merge" else "Edit")
                    }
                }
                if (onDelete != null) {
                    OutlinedButton(
                        onClick = onDelete,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (summary.isTag) "Remove" else "Delete")
                    }
                }
            }
        }

        // Per-Category Monthly Budget Card
        if (onSaveBudget != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showBudgetDialog = true },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Monthly Budget",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (budgetLimit > 0.0) {
                                "${currencyFormat.format(summary.thisMonthAmount)} / ${currencyFormat.format(budgetLimit)}"
                            } else {
                                "Set limit"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (budgetLimit > 0.0) {
                        val ratio = (summary.thisMonthAmount / budgetLimit).toFloat()
                        val barColor = when {
                            ratio >= 1f -> MaterialTheme.colorScheme.error
                            ratio >= 0.8f -> Color(0xFFF59E0B)
                            else -> Color(0xFF22C55E)
                        }
                        LinearProgressIndicator(
                            progress = { ratio.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = barColor,
                            trackColor = barColor.copy(alpha = 0.16f)
                        )
                    }
                }
            }
        }

        // All 5 Periods Breakdown Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                summary.periods.forEach { stat ->
                    val targetFraction = (stat.totalAmount / maxAmount).toFloat().coerceIn(0f, 1f)
                    val animatedFraction by animateFloatAsState(
                        targetValue = targetFraction,
                        animationSpec = tween(durationMillis = 450),
                        label = "PeriodBar_${stat.timeframe.name}"
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onViewTransactions(stat.timeframe) }
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = stat.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (stat.timeframe == Timeframe.THIS_MONTH || stat.timeframe == Timeframe.ALL) {
                                        FontWeight.Bold
                                    } else {
                                        FontWeight.Medium
                                    }
                                )
                                Text(
                                    text = "(${stat.transactionCount})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = currencyFormat.format(stat.totalAmount),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (stat.totalAmount > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "Open ${stat.label} transactions",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { animatedFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = accent,
                            trackColor = accent.copy(alpha = 0.14f)
                        )
                    }
                }
            }
        }

        // Action Button: Jump straight to all-time filtered Transactions list
        Button(
            onClick = { onViewTransactions(Timeframe.ALL) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("View All Time Transactions", fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
