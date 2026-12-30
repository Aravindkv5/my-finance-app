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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FilterListOff
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myfinance.data.Category
import com.example.myfinance.data.Expense
import com.example.myfinance.ui.components.ExportIconButton
import com.example.myfinance.ui.components.SmsScanningBanner
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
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
    onOpenThemeDialog: () -> Unit = {}
) {
    val currencyFormat = remember { NumberFormat.getCurrencyInstance(Locale.forLanguageTag("en-IN")) }
    val dateFormat = remember { SimpleDateFormat("MMM dd, yyyy • h:mm a", Locale.US) }
    val categoryMap = remember(categories) { categories.associateBy { it.id } }

    val hasActiveFilters = selectedCategoryId != null ||
        selectedPaymentMode != null ||
        !selectedTag.isNullOrBlank() ||
        !selectedType.isNullOrBlank() ||
        searchQuery.isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                    text = "${expenses.size} total transactions",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    onOpenThemeDialog = onOpenThemeDialog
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

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChanged,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search merchant, account, tag, or SMS...") },
            leadingIcon = {
                Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
            },
            trailingIcon = if (searchQuery.isNotEmpty()) {
                {
                    IconButton(onClick = { onSearchQueryChanged("") }) {
                        Icon(imageVector = Icons.Rounded.Clear, contentDescription = "Clear search")
                    }
                }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            )
        )

        // Filter Chips Rows
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // Payment Mode Filter Chips Row
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                item {
                    Text(
                        text = "Mode:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                }

                item {
                    FilterChip(
                        selected = selectedPaymentMode == null,
                        onClick = { onPaymentModeSelected(null) },
                        label = { Text("All Modes") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Rounded.FilterList, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    )
                }

                listOf(
                    Triple("UPI", "UPI", Icons.Rounded.QrCodeScanner),
                    Triple("CARD", "Card", Icons.Rounded.CreditCard),
                    Triple("CASH", "Cash", Icons.Rounded.Payments)
                ).forEach { (modeKey, label, icon) ->
                    item {
                        val isSelected = selectedPaymentMode?.equals(modeKey, ignoreCase = true) == true
                        FilterChip(
                            selected = isSelected,
                            onClick = { onPaymentModeSelected(if (isSelected) null else modeKey) },
                            label = { Text(label) },
                            leadingIcon = {
                                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                }

                if (hasActiveFilters) {
                    item {
                        FilterChip(
                            selected = false,
                            onClick = onClearAllFilters,
                            label = { Text("Clear Filters", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(imageVector = Icons.Rounded.FilterListOff, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
                            )
                        )
                    }
                }
            }

            // Transaction Type Filter Chips Row
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                item {
                    Text(
                        text = "Type:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                }
                item {
                    FilterChip(
                        selected = selectedType.isNullOrBlank(),
                        onClick = { onTypeSelected(null) },
                        label = { Text("All Types") }
                    )
                }
                listOf(
                    Expense.TYPE_EXPENSE to "Expense",
                    Expense.TYPE_INCOME to "Income",
                    Expense.TYPE_INVESTMENT to "Investment"
                ).forEach { (typeKey, label) ->
                    item {
                        val isSelected = selectedType?.equals(typeKey, ignoreCase = true) == true
                        FilterChip(
                            selected = isSelected,
                            onClick = { onTypeSelected(if (isSelected) null else typeKey) },
                            label = { Text(label) }
                        )
                    }
                }
            }

            // Category Filter Chips Row
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                item {
                    Text(
                        text = "Category:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                }

                item {
                    FilterChip(
                        selected = selectedCategoryId == null,
                        onClick = { onCategorySelected(null) },
                        label = { Text("All Categories") }
                    )
                }

                item {
                    val isSelected = selectedCategoryId == com.example.myfinance.ui.viewmodel.ExpenseViewModel.UNCATEGORIZED_CATEGORY_ID
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            onCategorySelected(
                                if (isSelected) null else com.example.myfinance.ui.viewmodel.ExpenseViewModel.UNCATEGORIZED_CATEGORY_ID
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
                }

                items(categories, key = { it.id }) { category ->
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

            // Tag Filter Chips Row (shown when user has added tags or has an active tag filter)
            if (availableTags.isNotEmpty() || !selectedTag.isNullOrBlank()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    item {
                        Text(
                            text = "Tag:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }

                    item {
                        FilterChip(
                            selected = selectedTag.isNullOrBlank(),
                            onClick = { onTagSelected(null) },
                            label = { Text("All Tags") }
                        )
                    }

                    items(availableTags) { tag ->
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
                        text = "No matching transactions found",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(expenses, key = { it.id }) { expense ->
                    val category = expense.categoryId?.let { categoryMap[it] }
                    TransactionRowCard(
                        expense = expense,
                        category = category,
                        currencyFormat = currencyFormat,
                        dateFormat = dateFormat,
                        onClick = { onExpenseClick(expense) },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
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
                        else -> categoryColor.copy(alpha = 0.15f)
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when {
                                isIncome -> Icons.AutoMirrored.Rounded.TrendingUp
                                isInvestment -> Icons.Rounded.Savings
                                else -> Icons.AutoMirrored.Rounded.ReceiptLong
                            },
                            contentDescription = null,
                            tint = when {
                                isIncome -> Color(0xFF2E7D32)
                                isInvestment -> Color(0xFF3949AB)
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

                        if (isIncome || isInvestment) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = if (isIncome) Color(0xFFE8F5E9) else Color(0xFFE8EAF6)
                            ) {
                                Text(
                                    text = if (isIncome) "INCOME" else "INVESTMENT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isIncome) Color(0xFF2E7D32) else Color(0xFF3949AB),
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
                    else -> "- ${currencyFormat.format(expense.amount)}"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textDecoration = if (isExcluded) TextDecoration.LineThrough else TextDecoration.None,
                color = when {
                    isExcluded -> MaterialTheme.colorScheme.onSurfaceVariant
                    isIncome -> Color(0xFF2E7D32)
                    isInvestment -> Color(0xFF5C6BC0)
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
