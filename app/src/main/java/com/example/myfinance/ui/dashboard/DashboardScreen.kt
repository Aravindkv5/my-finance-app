package com.example.myfinance.ui.dashboard

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingUp

import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myfinance.data.Category
import com.example.myfinance.data.Expense
import com.example.myfinance.ui.components.ExportIconButton
import com.example.myfinance.ui.components.MonthYearPickerDialog
import com.example.myfinance.ui.components.SmsScanningBanner
import com.example.myfinance.ui.theme.MyFinanceTheme
import com.example.myfinance.ui.transactions.PaymentModeBadge
import com.example.myfinance.ui.viewmodel.CategoryBreakdown
import com.example.myfinance.ui.viewmodel.DashboardUiState
import com.example.myfinance.ui.viewmodel.PaymentModeBreakdown
import com.example.myfinance.ui.viewmodel.Timeframe
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    state: DashboardUiState,
    selectedTimeframe: Timeframe,
    onTimeframeSelected: (Timeframe) -> Unit,
    onNavigateToTransactions: () -> Unit,
    onExpenseClick: (Expense) -> Unit,
    onAddExpenseClick: () -> Unit,
    modifier: Modifier = Modifier,
    onCategoryClick: (Int) -> Unit = {},
    onPaymentModeClick: (String) -> Unit = {},
    onRefundsClick: () -> Unit = {},
    onShareCsvClick: () -> Unit = {},
    onSaveCsvClick: () -> Unit = {},
    onImportCsvClick: () -> Unit = {},
    onScanSmsClick: () -> Unit = {},
    isScanningSms: Boolean = false,
    smsScanScannedCount: Int = 0,
    smsScanTotalCount: Int = 0,
    selectedCustomMonthYear: Pair<Int, Int> = rememberCurrentYearMonth(),
    onCustomMonthSelected: (year: Int, month: Int) -> Unit = { _, _ -> },
    onOpenThemeDialog: () -> Unit = {},
    monthlyBudget: Double = 0.0,
    onOpenSettings: () -> Unit = {},
    onOpenMonthlySummary: () -> Unit = {},
    potentialSelfTransferCount: Int = 0,
    onReviewSelfTransfers: () -> Unit = {},
    cashWalletSummary: com.example.myfinance.util.CashWalletSummary? = null,
    onCashWalletClick: () -> Unit = {},
) {
    val currencyFormat = remember { NumberFormat.getCurrencyInstance(Locale.forLanguageTag("en-IN")) }
    var showMonthYearPicker by remember { mutableStateOf(false) }

    val customMonthLabel = remember(selectedCustomMonthYear) {
        val monthFormat = SimpleDateFormat("MMM yyyy", Locale.US)
        val cal = java.util.Calendar.getInstance().apply {
            clear()
            set(java.util.Calendar.YEAR, selectedCustomMonthYear.first)
            set(java.util.Calendar.MONTH, selectedCustomMonthYear.second)
            set(java.util.Calendar.DAY_OF_MONTH, 1)
        }
        monthFormat.format(cal.time)
    }

    val heroSubtitle = when (selectedTimeframe) {
        Timeframe.THIS_MONTH -> "THIS MONTH"
        Timeframe.LAST_MONTH -> "LAST MONTH"
        Timeframe.LAST_3_MONTHS -> "3 MONTHS"
        Timeframe.LAST_6_MONTHS -> "6 MONTHS"
        Timeframe.LAST_1_YEAR -> "1 YEAR"
        Timeframe.CUSTOM_MONTH -> customMonthLabel.uppercase(Locale.US)
        Timeframe.ALL -> "ALL TIME"
    }

    val animatedTotalExpenses by animateFloatAsState(
        targetValue = state.totalExpenses.toFloat(),
        animationSpec = tween(durationMillis = 1000),
        label = "TotalExpensesAnimation"
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Dashboard",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1
                    )
                    Text(
                        text = "Your spending at a glance",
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
        }

        // Live SMS Scanning Indicator
        item {
            SmsScanningBanner(
                isScanning = isScanningSms,
                scannedCount = smsScanScannedCount,
                totalCount = smsScanTotalCount
            )
        }

        // Timeframe Selector Chips
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(Timeframe.entries) { timeframe ->
                    val label = when (timeframe) {
                        Timeframe.THIS_MONTH -> "This Month"
                        Timeframe.LAST_MONTH -> "Last Month"
                        Timeframe.LAST_3_MONTHS -> "3M"
                        Timeframe.LAST_6_MONTHS -> "6M"
                        Timeframe.LAST_1_YEAR -> "1Y"
                        Timeframe.ALL -> "All"
                        Timeframe.CUSTOM_MONTH -> if (selectedTimeframe == Timeframe.CUSTOM_MONTH) customMonthLabel else "Pick"
                    }
                    FilterChip(
                        selected = selectedTimeframe == timeframe,
                        onClick = {
                            if (timeframe == Timeframe.CUSTOM_MONTH) {
                                showMonthYearPicker = true
                            } else {
                                onTimeframeSelected(timeframe)
                            }
                        },
                        label = { Text(label) },
                        leadingIcon = if (selectedTimeframe == timeframe || timeframe == Timeframe.CUSTOM_MONTH) {
                            { Icon(Icons.Rounded.DateRange, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null
                    )
                }
            }
        }

        // Summary Card: Modern Gradient Total Expenses Hero Card
        item {
            val heroBrush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF7F1D1D),
                    Color(0xFF991B1B),
                    Color(0xFF450A0A)
                )
            )
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(animationSpec = tween(350, easing = FastOutSlowInEasing)),
                shape = RoundedCornerShape(28.dp),
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = 8.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = Color.Transparent
                )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(heroBrush)
                ) {
                Column(
                    modifier = Modifier.padding(24.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "TOTAL EXPENSES • $heroSubtitle",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.85f),
                            letterSpacing = 0.8.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp)
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenMonthlySummary() }
                        ) {
                            Text(
                                text = "Summary →",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = currencyFormat.format(animatedTotalExpenses.toDouble()),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )

                    // Month-over-Month spending delta pill + refund/excluded/transfer pills
                    val showMoMPill = (selectedTimeframe == Timeframe.THIS_MONTH ||
                        selectedTimeframe == Timeframe.LAST_MONTH ||
                        selectedTimeframe == Timeframe.CUSTOM_MONTH) &&
                        state.monthOverMonthDeltaPercent != null
                    if (showMoMPill || state.totalRefunds > 0.0 || state.excludedCount > 0 || state.totalTransfers > 0.0) {
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (showMoMPill) {
                                val delta = state.monthOverMonthDeltaPercent
                                val isDown = delta <= 0
                                val pillBg = if (isDown) Color(0xFF1B5E20).copy(alpha = 0.55f) else Color.White.copy(alpha = 0.22f)
                                val arrow = if (isDown) "▼" else "▲"
                                val absDelta = kotlin.math.abs(delta)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = pillBg
                                ) {
                                    Text(
                                        text = "$arrow $absDelta% vs prev mo",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (state.totalTransfers > 0.0) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.White.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "ATM / Transfers excluded: ${currencyFormat.format(state.totalTransfers)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (state.totalRefunds > 0.0) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.White.copy(alpha = 0.16f),
                                    modifier = Modifier.clickable { onRefundsClick() }
                                ) {
                                    Text(
                                        text = "Refunds deducted: -${currencyFormat.format(state.totalRefunds)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (state.excludedCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.White.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "${state.excludedCount} cancelled/refunded excluded",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Monthly Budget Progress Bar (tappable to edit budget in Settings)
                    if (selectedTimeframe == Timeframe.THIS_MONTH && monthlyBudget > 0.0) {
                        val rawRatio = (state.totalExpenses / monthlyBudget).toFloat()
                        val animatedRatio by animateFloatAsState(
                            targetValue = rawRatio.coerceIn(0f, 1f),
                            animationSpec = tween(600, easing = FastOutSlowInEasing),
                            label = "BudgetProgress"
                        )
                        val percent = (rawRatio * 100f).toInt()
                        val barColor = when {
                            rawRatio >= 1f -> Color(0xFFFF8A80)
                            rawRatio >= 0.8f -> Color(0xFFFFD54F)
                            else -> Color(0xFF69F0AE)
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenSettings() }
                                .padding(vertical = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Monthly Budget",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.8f),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${currencyFormat.format(state.totalExpenses)} / ${currencyFormat.format(monthlyBudget)} ($percent%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = barColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            LinearProgressIndicator(
                                progress = { animatedRatio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = barColor,
                                trackColor = Color.White.copy(alpha = 0.2f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Transactions",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                            Text(
                                text = state.transactionCount.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }

                        Column {
                            Text(
                                text = "Avg. Expense",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                            Text(
                                text = currencyFormat.format(state.averageExpense),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }

                        if (state.highestExpense != null) {
                            Column {
                                Text(
                                    text = "Max Expense",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                                Text(
                                    text = currencyFormat.format(state.highestExpense.amount),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
                }
            }
        }

        // Possible Self-Transfers Detection Banner
        if (potentialSelfTransferCount > 0) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .clickable { onReviewSelfTransfers() },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "$potentialSelfTransferCount possible self-transfer${if (potentialSelfTransferCount == 1) "" else "s"}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Matching debit & credit within 30 min • Tap to review",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Review transfers",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Today's Timeline Card
        item {
            TodayTimelineCard(
                todayExpenses = state.todayExpenses,
                todayTotalSpent = state.todayTotalSpent,
                currencyFormat = currencyFormat,
                onExpenseClick = onExpenseClick,
                modifier = Modifier.animateItem()
            )
        }

        // Cash Wallet Tracker Card (ATM Withdrawn − Cash Spent)
        if (cashWalletSummary != null && (cashWalletSummary.totalWithdrawn > 0.0 || cashWalletSummary.totalCashSpent > 0.0)) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .clickable { onCashWalletClick() },
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF546E7A).copy(alpha = 0.16f),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.AccountBalanceWallet,
                                        contentDescription = null,
                                        tint = Color(0xFF546E7A),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "Cash Wallet",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Est. on hand: ${currencyFormat.format(cashWalletSummary.estimatedOnHand)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (cashWalletSummary.estimatedOnHand >= 0.0) {
                                        Color(0xFF2E7D32)
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    }
                                )
                                Text(
                                    text = "ATM ${currencyFormat.format(cashWalletSummary.totalWithdrawn)} − Spent ${currencyFormat.format(cashWalletSummary.totalCashSpent)} • Tap to view",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        TextButton(onClick = onAddExpenseClick) {
                            Text("+ Add Cash")
                        }
                    }
                }
            }
        }

        // Top Spending Category Insight Card
        if (state.topCategoryBreakdown != null) {
            item {
                val top = state.topCategoryBreakdown
                val catColor = top.category.color?.let { Color(it) } ?: MaterialTheme.colorScheme.primary

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .clickable {
                            onCategoryClick(top.category.id)
                            onNavigateToTransactions()
                        },
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.elevatedCardElevation(defaultElevation = 4.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = catColor.copy(alpha = 0.12f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = catColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "TOP SPENDING CATEGORY",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = catColor,
                                    letterSpacing = 1.sp
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = "${top.category.name}: ${currencyFormat.format(top.totalAmount)}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = "Accounts for ${(top.percentage * 100).toInt()}% of overall spending across ${top.transactionCount} transactions.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Filter transactions",
                            tint = catColor
                        )
                    }
                }
            }
        }

        // Payment Mode Breakdown Card (Interactive Filtering)
        item {
            Card(
                modifier = Modifier.fillMaxWidth().animateItem(),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = 4.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PieChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Payment Mode",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Tap to filter",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    if (state.paymentModeBreakdowns.isEmpty()) {
                        Text(
                            text = "No mode distribution available.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        state.paymentModeBreakdowns.forEach { modeBreakdown ->
                            PaymentModeBreakdownRow(
                                breakdown = modeBreakdown,
                                currencyFormat = currencyFormat,
                                onClick = {
                                    onPaymentModeClick(modeBreakdown.mode)
                                    onNavigateToTransactions()
                                }
                            )
                        }
                    }
                }
            }
        }

        // Category Breakdown Card (Interactive Filtering)
        item {
            Card(
                modifier = Modifier.fillMaxWidth().animateItem(),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = 4.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Category,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Category Breakdown",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Tap to filter",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (state.categoryBreakdowns.isEmpty()) {
                        Text(
                            text = "No expenses recorded for this timeframe.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        AnimatedDonutChart(
                            breakdowns = state.categoryBreakdowns,
                            modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 16.dp)
                        )
                        state.categoryBreakdowns.forEach { breakdown ->
                            CategoryBreakdownRow(
                                breakdown = breakdown,
                                currencyFormat = currencyFormat,
                                onClick = {
                                    onCategoryClick(breakdown.category.id)
                                    onNavigateToTransactions()
                                }
                            )
                        }
                    }
                }
            }
        }

        // Recent SMS Transactions Section Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Transactions",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                TextButton(onClick = onNavigateToTransactions) {
                    Text(text = "View All")
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Recent Transactions List Items
        if (state.recentExpenses.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().animateItem(),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No recent transactions found.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(state.recentExpenses, key = { it.id }) { expense ->
                ExpenseItemCard(
                    expense = expense,
                    onClick = { onExpenseClick(expense) },
                    currencyFormat = currencyFormat,
                    modifier = Modifier.animateItem()
                )
            }
        }
    }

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
}

@Composable
private fun TodayTimelineCard(
    todayExpenses: List<Expense>,
    todayTotalSpent: Double,
    currencyFormat: NumberFormat,
    onExpenseClick: (Expense) -> Unit,
    modifier: Modifier = Modifier
) {
    val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.US) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = tween(350, easing = FastOutSlowInEasing)),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Today's Timeline",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (todayExpenses.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "${todayExpenses.size} • ${currencyFormat.format(todayTotalSpent)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (todayExpenses.isEmpty()) {
                Text(
                    text = "No transactions recorded today yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    todayExpenses.forEachIndexed { index, expense ->
                        val isLast = index == todayExpenses.lastIndex
                        val isIncome = expense.transactionType == Expense.TYPE_INCOME
                        val isInvestment = expense.transactionType == Expense.TYPE_INVESTMENT
                        val isExcluded = expense.status == Expense.STATUS_CANCELLED || expense.status == Expense.STATUS_REFUNDED
                        val dotColor = when {
                            isExcluded -> MaterialTheme.colorScheme.outline
                            isIncome -> Color(0xFF2E7D32)
                            isInvestment -> Color(0xFF5C6BC0)
                            else -> MaterialTheme.colorScheme.error
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onExpenseClick(expense) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            // Time column
                            Text(
                                text = timeFormat.format(Date(expense.date)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .width(62.dp)
                                    .padding(top = 2.dp)
                            )

                            // Timeline node + vertical connector
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(20.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 4.dp)
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                if (!isLast) {
                                    Box(
                                        modifier = Modifier
                                            .width(2.dp)
                                            .height(34.dp)
                                            .background(MaterialTheme.colorScheme.outlineVariant)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            // Content
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = expense.merchantName ?: "Unknown Merchant",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = expense.paymentMode,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            val amountLabel = when {
                                isIncome -> "+${currencyFormat.format(expense.amount)}"
                                isInvestment -> currencyFormat.format(expense.amount)
                                else -> "-${currencyFormat.format(expense.amount)}"
                            }
                            Text(
                                text = amountLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = dotColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberCurrentYearMonth(): Pair<Int, Int> {
    return remember {
        val cal = java.util.Calendar.getInstance()
        cal.get(java.util.Calendar.YEAR) to cal.get(java.util.Calendar.MONTH)
    }
}

@Composable
fun PaymentModeBreakdownRow(
    breakdown: PaymentModeBreakdown,
    currencyFormat: NumberFormat,
    onClick: () -> Unit = {}
) {
    val (label, icon, color) = when (breakdown.mode.uppercase()) {
        "UPI" -> Triple("UPI", Icons.Rounded.QrCodeScanner, Color(0xFF7C4DFF))
        "CASH" -> Triple("Cash", Icons.Rounded.Payments, Color(0xFF2E7D32))
        else -> Triple("Card", Icons.Rounded.CreditCard, Color(0xFF0288D1))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "(${breakdown.transactionCount} txns)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = currencyFormat.format(breakdown.totalAmount),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }
        }

        var progress by remember { mutableStateOf(0f) }
        val animatedProgress by animateFloatAsState(
            targetValue = progress,
            animationSpec = tween(durationMillis = 1000),
            label = "ProgressAnimation"
        )
        LaunchedEffect(breakdown.percentage) {
            progress = breakdown.percentage
        }

        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = color,
            trackColor = color.copy(alpha = 0.2f)
        )
    }
}

@Composable
fun CategoryBreakdownRow(
    breakdown: CategoryBreakdown,
    currencyFormat: NumberFormat,
    onClick: () -> Unit = {}
) {
    val categoryColor = breakdown.category.color?.let { Color(it) }
        ?: MaterialTheme.colorScheme.primary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(categoryColor)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = breakdown.category.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${(breakdown.percentage * 100).toInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = currencyFormat.format(breakdown.totalAmount),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }
        }

    }
}

@Composable
fun AnimatedDonutChart(
    breakdowns: List<CategoryBreakdown>,
    modifier: Modifier = Modifier,
    strokeWidthDp: androidx.compose.ui.unit.Dp = 32.dp
) {
    val sweepAngle = remember { androidx.compose.animation.core.Animatable(0f) }

    LaunchedEffect(breakdowns) {
        sweepAngle.animateTo(
            targetValue = 360f,
            animationSpec = tween(durationMillis = 1500, easing = FastOutSlowInEasing)
        )
    }

    val density = androidx.compose.ui.platform.LocalDensity.current

    androidx.compose.foundation.Canvas(modifier = modifier.size(200.dp)) {
        val strokeWidth = with(density) { strokeWidthDp.toPx() }
        val inset = strokeWidth / 2f
        val arcSize = size.width - strokeWidth
        var startAngle = -90f
        val totalPercentage = breakdowns.sumOf { it.percentage.toDouble() }.toFloat()
        // Handle case where totalPercentage is 0 or less, to avoid division by zero
        val scale = if (totalPercentage > 0) sweepAngle.value / totalPercentage else 0f

        breakdowns.forEach { breakdown ->
            val angle = breakdown.percentage * scale
            val color = breakdown.category.color?.let { Color(it) } ?: Color.Gray

            if (angle > 0f) {
                drawArc(
                    color = color,
                    startAngle = startAngle,
                    sweepAngle = angle,
                    useCenter = false,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokeWidth, cap = androidx.compose.ui.graphics.StrokeCap.Butt),
                    size = androidx.compose.ui.geometry.Size(arcSize, arcSize),
                    topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
                )
                startAngle += angle
            }
        }
    }
}

@Composable
fun ExpenseItemCard(
    expense: Expense,
    onClick: () -> Unit,
    currencyFormat: NumberFormat,
    modifier: Modifier = Modifier
) {
    val dateFormat = remember { SimpleDateFormat("MMM dd, yyyy • h:mm a", Locale.US) }
    val isIncome = expense.transactionType == Expense.TYPE_INCOME
    val isInvestment = expense.transactionType == Expense.TYPE_INVESTMENT
    val isExcluded = expense.status == Expense.STATUS_CANCELLED || expense.status == Expense.STATUS_REFUNDED

    val iconBg = when {
        isIncome -> Color(0xFFE8F5E9)
        isInvestment -> Color(0xFFE8EAF6)
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val iconTint = when {
        isIncome -> Color(0xFF2E7D32)
        isInvestment -> Color(0xFF3949AB)
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    val iconVector = when {
        isIncome -> Icons.AutoMirrored.Rounded.TrendingUp
        isInvestment -> Icons.Rounded.Savings
        else -> Icons.AutoMirrored.Rounded.ReceiptLong
    }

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
                    color = iconBg,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = iconVector,
                            contentDescription = null,
                            tint = iconTint,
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
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PaymentModeBadge(paymentMode = expense.paymentMode)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${expense.account} • ${dateFormat.format(Date(expense.date))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            val amountText = when {
                isIncome -> "+ ${currencyFormat.format(expense.amount)}"
                isInvestment -> currencyFormat.format(expense.amount)
                else -> "- ${currencyFormat.format(expense.amount)}"
            }
            Text(
                text = amountText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textDecoration = if (isExcluded) androidx.compose.ui.text.style.TextDecoration.LineThrough else androidx.compose.ui.text.style.TextDecoration.None,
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

@Preview(showBackground = true)
@Composable
fun DashboardScreenPreview() {
    MyFinanceTheme {
        DashboardScreen(
            state = DashboardUiState(
                totalSpent = 310.84,
                totalIncome = 50000.0,
                totalExpenses = 310.84,
                netBalance = 49689.16,
                transactionCount = 6,
                averageExpense = 51.80,
                highestExpense = Expense(1, 120.0, System.currentTimeMillis(), "CHASE", "Electric Utility"),
                categoryBreakdowns = listOf(
                    CategoryBreakdown(Category(1, "Food", 0xFFEF5350.toInt()), 37.15, 0.12f, 2),
                    CategoryBreakdown(Category(2, "Bills & Utilities", 0xFFFFA726.toInt()), 120.0, 0.38f, 1),
                    CategoryBreakdown(Category(3, "Shopping", 0xFFAB47BC.toInt()), 89.99, 0.29f, 1)
                ),
                paymentModeBreakdowns = listOf(
                    PaymentModeBreakdown("UPI", 150.0, 0.48f, 3),
                    PaymentModeBreakdown("CARD", 120.0, 0.38f, 2),
                    PaymentModeBreakdown("CASH", 40.84, 0.14f, 1)
                ),
                topCategoryBreakdown = CategoryBreakdown(Category(2, "Bills & Utilities", 0xFFFFA726.toInt()), 120.0, 0.38f, 1),
                recentExpenses = listOf(
                    Expense(1, 4.75, System.currentTimeMillis(), "V-1234", "Starbucks", paymentMode = "UPI"),
                    Expense(2, 18.50, System.currentTimeMillis() - 86400000, "Cash", "Uber", paymentMode = "CASH")
                )
            ),
            selectedTimeframe = Timeframe.ALL,
            onTimeframeSelected = {},
            onNavigateToTransactions = {},
            onCategoryClick = {},
            onPaymentModeClick = {},
            onExpenseClick = {},
            onAddExpenseClick = {}
        )
    }
}
