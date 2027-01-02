package com.example.myfinance.ui.transactions

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.myfinance.data.Category
import com.example.myfinance.data.Expense
import com.example.myfinance.ui.components.CategoryPickerSheet
import com.example.myfinance.ui.components.CreateCategoryDialog
import com.example.myfinance.util.SmsTransactionParser
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionDetailPane(
    expense: Expense?,
    categories: List<Category>,
    onCategoryChanged: (Expense, Int?, Boolean) -> Unit,
    onDeleteExpense: (Expense) -> Unit,
    modifier: Modifier = Modifier,
    availableTags: List<String> = emptyList(),
    onTagChanged: (Expense, String?, Boolean) -> Unit = { _, _, _ -> },
    onStatusChanged: (Expense, String) -> Unit = { _, _ -> },
    onTypeChanged: (Expense, String, Boolean) -> Unit = { _, _, _ -> },
    onNotesChanged: (Expense, String?) -> Unit = { _, _ -> },
    onMerchantRenamed: (Expense, String, Boolean) -> Unit = { _, _, _ -> },
    onIgnoreAsNonTransaction: ((Expense) -> Unit)? = null,
    otherMatchingMerchantCount: Int = 0,
    onAddCategory: (name: String, color: Int, onCreated: (Int) -> Unit) -> Unit = { _, _, _ -> },
    onBack: (() -> Unit)? = null
) {
    if (expense == null) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Select a transaction to view details",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val currencyFormat = remember { NumberFormat.getCurrencyInstance(Locale.forLanguageTag("en-IN")) }
    val dateFormat = remember { SimpleDateFormat("MMMM dd, yyyy • h:mm:ss a", Locale.US) }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showIgnoreDialog by remember { mutableStateOf(false) }
    var showTagDialog by remember { mutableStateOf(false) }
    var showNotesDialog by remember { mutableStateOf(false) }
    var showRenameMerchantDialog by remember { mutableStateOf(false) }
    var showCategorySheet by remember { mutableStateOf(false) }
    var showCreateCategoryDialog by remember { mutableStateOf(false) }
    var pendingCategoryChoice by remember { mutableStateOf<Pair<Boolean, Int?>?>(null) } // Marker + categoryId
    var pendingTagChoice by remember { mutableStateOf<Pair<Boolean, String?>?>(null) } // Marker + tag
    var pendingTypeChoice by remember { mutableStateOf<String?>(null) }
    var pendingMerchantChoice by remember { mutableStateOf<String?>(null) }
    val hasSimilarTransactions = otherMatchingMerchantCount > 0 &&
        !SmsTransactionParser.isGenericMerchant(expense.merchantName)

    val currentCategory = categories.find { it.id == expense.categoryId }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Top navigation / action bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back"
                    )
                }
            } else {
                Text(
                    text = "Transaction Detail",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            IconButton(
                onClick = { showDeleteDialog = true },
                colors = IconButtonDefaults.iconButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "Delete Transaction"
                )
            }
        }

        // Header Card (Amount & Merchant)
        val isIncome = expense.transactionType == Expense.TYPE_INCOME
        val isInvestment = expense.transactionType == Expense.TYPE_INVESTMENT
        val isTransfer = expense.transactionType == Expense.TYPE_TRANSFER
        val heroIconBg = when {
            isIncome -> Color(0xFFE8F5E9)
            isInvestment -> Color(0xFFE8EAF6)
            isTransfer -> Color(0xFFECEFF1)
            else -> MaterialTheme.colorScheme.primaryContainer
        }
        val heroIconTint = when {
            isIncome -> Color(0xFF2E7D32)
            isInvestment -> Color(0xFF3949AB)
            isTransfer -> Color(0xFF546E7A)
            else -> MaterialTheme.colorScheme.onPrimaryContainer
        }
        val heroIcon = when {
            isIncome -> Icons.AutoMirrored.Rounded.TrendingUp
            isInvestment -> Icons.Rounded.Savings
            isTransfer -> Icons.Rounded.SwapHoriz
            else -> Icons.AutoMirrored.Rounded.ReceiptLong
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = heroIconBg,
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = heroIcon,
                            contentDescription = null,
                            tint = heroIconTint,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = expense.merchantName ?: "Unknown Merchant",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    IconButton(
                        onClick = { showRenameMerchantDialog = true },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Rename merchant",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                val isExcluded = expense.status == Expense.STATUS_CANCELLED || expense.status == Expense.STATUS_REFUNDED
                Text(
                    text = when {
                        isIncome -> "+ ${currencyFormat.format(expense.amount)}"
                        isInvestment -> currencyFormat.format(expense.amount)
                        isTransfer -> "↔ ${currencyFormat.format(expense.amount)}"
                        else -> "- ${currencyFormat.format(expense.amount)}"
                    },
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.ExtraBold,
                    textDecoration = if (isExcluded) TextDecoration.LineThrough else TextDecoration.None,
                    color = when {
                        isExcluded -> MaterialTheme.colorScheme.onSurfaceVariant
                        isIncome -> Color(0xFF2E7D32)
                        isInvestment -> Color(0xFF5C6BC0)
                        isTransfer -> Color(0xFF546E7A)
                        else -> MaterialTheme.colorScheme.error
                    },
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PaymentModeBadge(paymentMode = expense.paymentMode)

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = when {
                            isIncome -> Color(0xFFE8F5E9)
                            isInvestment -> Color(0xFFE8EAF6)
                            isTransfer -> Color(0xFFECEFF1)
                            else -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                        }
                    ) {
                        Text(
                            text = expense.transactionType.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                isIncome -> Color(0xFF2E7D32)
                                isInvestment -> Color(0xFF3949AB)
                                isTransfer -> Color(0xFF37474F)
                                else -> MaterialTheme.colorScheme.onErrorContainer
                            },
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    if (isExcluded) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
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
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = dateFormat.format(Date(expense.date)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Transaction Type Card (Expense / Income / Investment)
        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Transaction Type",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val types = listOf(
                        Expense.TYPE_EXPENSE to "Expense",
                        Expense.TYPE_INCOME to "Income",
                        Expense.TYPE_INVESTMENT to "Invest",
                        Expense.TYPE_TRANSFER to "Transfer"
                    )
                    types.forEachIndexed { index, (typeKey, label) ->
                        SegmentedButton(
                            selected = expense.transactionType.equals(typeKey, ignoreCase = true),
                            onClick = {
                                if (!expense.transactionType.equals(typeKey, ignoreCase = true)) {
                                    if (hasSimilarTransactions) {
                                        pendingTypeChoice = typeKey
                                    } else {
                                        onTypeChanged(expense, typeKey, false)
                                    }
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = types.size),
                            label = { Text(label, maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                if (hasSimilarTransactions) {
                    Text(
                        text = "Future SMS from \"${expense.merchantName}\" will automatically remember your latest Type, Category, and Tag.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isTransfer) {
                    Text(
                        text = "ATM withdrawals & self-transfers are excluded from expense totals so spending isn't double-counted when you add cash expenses manually.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Category Picker Card (opens searchable FlowRow bottom sheet)
        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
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
                            text = "Category",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    TextButton(onClick = { showCategorySheet = true }) {
                        val catColor = currentCategory?.color?.let { Color(it) } ?: Color.Gray
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(catColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = currentCategory?.name ?: "Uncategorized",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Tag Card
        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Label,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Tag",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                TextButton(onClick = { showTagDialog = true }) {
                    val currentTag = expense.tag?.takeIf { it.isNotBlank() }
                    if (currentTag != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                text = currentTag,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Tag", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Notes / Comments Card
        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Notes,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Notes",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    TextButton(onClick = { showNotesDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (expense.notes.isNullOrBlank()) "Add Note" else "Edit",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (!expense.notes.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = expense.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    Text(
                        text = "Add a comment or reminder for this transaction.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Transaction Status Card (Completed / Cancelled / Refunded)
        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Transaction Status",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Mark as Cancelled or Refunded to exclude it from totals while keeping the record (so SMS scan won't re-add it).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        Triple(Expense.STATUS_COMPLETED, "Active", Icons.Rounded.CheckCircle),
                        Triple(Expense.STATUS_CANCELLED, "Cancelled", Icons.Rounded.Block),
                        Triple(Expense.STATUS_REFUNDED, "Refunded", Icons.Rounded.Replay)
                    ).forEach { (statusKey, label, icon) ->
                        val selected = expense.status == statusKey
                        FilterChip(
                            selected = selected,
                            onClick = { onStatusChanged(expense, statusKey) },
                            label = { Text(label, maxLines = 1, softWrap = false) },
                            leadingIcon = {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
            }
        }

        // Metadata Info Card
        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Payment Mode",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = expense.paymentMode.uppercase(),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Account / Sender",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = expense.account,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Transaction ID",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "#${expense.id}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Raw SMS Message Card
        if (!expense.smsRawContent.isNullOrBlank()) {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Sms,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Parsed SMS Message",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        IconButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(expense.smsRawContent))
                                Toast.makeText(context, "SMS text copied to clipboard", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy SMS text",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = expense.smsRawContent,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            modifier = Modifier.padding(12.dp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (onIgnoreAsNonTransaction != null &&
            !expense.smsRawContent.isNullOrBlank() &&
            !expense.smsRawContent.startsWith("Manually added:")
        ) {
            TextButton(
                onClick = { showIgnoreDialog = true },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Block,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Not a Transaction (Mute SMS)",
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }

    if (showIgnoreDialog && onIgnoreAsNonTransaction != null) {
        AlertDialog(
            onDismissRequest = { showIgnoreDialog = false },
            title = { Text("Mute Junk SMS?", fontWeight = FontWeight.Bold) },
            text = {
                Text("This will delete this entry and mute this exact SMS so future inbox scans will never re-import it. You can reset ignored messages in Settings.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showIgnoreDialog = false
                        onIgnoreAsNonTransaction(expense)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete & Mute")
                }
            },
            dismissButton = {
                TextButton(onClick = { showIgnoreDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Transaction") },
            text = { Text("Are you sure you want to delete this expense of ${currencyFormat.format(expense.amount)} at ${expense.merchantName}?") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteExpense(expense)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showTagDialog) {
        TagEditDialog(
            currentTag = expense.tag,
            availableTags = availableTags,
            onDismiss = { showTagDialog = false },
            onSave = { newTag ->
                showTagDialog = false
                if (hasSimilarTransactions) {
                    pendingTagChoice = true to newTag
                } else {
                    onTagChanged(expense, newTag, false)
                }
            }
        )
    }

    if (showNotesDialog) {
        NotesEditDialog(
            currentNotes = expense.notes,
            onDismiss = { showNotesDialog = false },
            onSave = { newNotes ->
                showNotesDialog = false
                onNotesChanged(expense, newNotes)
            }
        )
    }

    if (showRenameMerchantDialog) {
        RenameMerchantDialog(
            currentName = expense.merchantName.orEmpty(),
            onDismiss = { showRenameMerchantDialog = false },
            onSave = { newName ->
                showRenameMerchantDialog = false
                if (hasSimilarTransactions) {
                    pendingMerchantChoice = newName
                } else {
                    onMerchantRenamed(expense, newName, false)
                }
            }
        )
    }

    if (showCategorySheet) {
        CategoryPickerSheet(
            categories = categories,
            selectedCategoryId = expense.categoryId,
            subtitle = if (hasSimilarTransactions) {
                "${otherMatchingMerchantCount + 1} \"${expense.merchantName}\" transactions found"
            } else null,
            onCategorySelected = { catId ->
                if (hasSimilarTransactions) {
                    pendingCategoryChoice = true to catId
                } else {
                    onCategoryChanged(expense, catId, false)
                }
            },
            onNewCategoryClick = {
                showCategorySheet = false
                showCreateCategoryDialog = true
            },
            onDismiss = { showCategorySheet = false }
        )
    }

    if (showCreateCategoryDialog) {
        CreateCategoryDialog(
            onDismiss = { showCreateCategoryDialog = false },
            onCreate = { name, color ->
                showCreateCategoryDialog = false
                onAddCategory(name, color) { newId ->
                    if (hasSimilarTransactions) {
                        pendingCategoryChoice = true to newId
                    } else {
                        onCategoryChanged(expense, newId, false)
                    }
                }
            }
        )
    }

    // Confirmation prompt: Apply Category change to all similar transactions or just this one?
    pendingCategoryChoice?.let { (_, catId) ->
        val totalMatches = otherMatchingMerchantCount + 1
        AlertDialog(
            onDismissRequest = { pendingCategoryChoice = null },
            title = { Text("Apply to Similar Transactions?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Do you want to update the category for all $totalMatches \"${expense.merchantName}\" transactions, or just this one?")
            },
            confirmButton = {
                Button(onClick = {
                    pendingCategoryChoice = null
                    onCategoryChanged(expense, catId, true)
                }) {
                    Text("All ($totalMatches)")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingCategoryChoice = null
                    onCategoryChanged(expense, catId, false)
                }) {
                    Text("Just This One")
                }
            }
        )
    }

    // Confirmation prompt: Apply Tag change to all similar transactions or just this one?
    pendingTagChoice?.let { (_, newTag) ->
        val totalMatches = otherMatchingMerchantCount + 1
        val actionText = if (newTag.isNullOrBlank()) "remove the tag from" else "add the tag \"$newTag\" to"
        AlertDialog(
            onDismissRequest = { pendingTagChoice = null },
            title = { Text("Apply to Similar Transactions?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Do you want to $actionText all $totalMatches \"${expense.merchantName}\" transactions, or just this one?")
            },
            confirmButton = {
                Button(onClick = {
                    pendingTagChoice = null
                    onTagChanged(expense, newTag, true)
                }) {
                    Text("All ($totalMatches)")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingTagChoice = null
                    onTagChanged(expense, newTag, false)
                }) {
                    Text("Just This One")
                }
            }
        )
    }
    // Confirmation prompt: Apply Transaction Type change to all similar transactions or just this one?
    pendingTypeChoice?.let { newType ->
        val totalMatches = otherMatchingMerchantCount + 1
        AlertDialog(
            onDismissRequest = { pendingTypeChoice = null },
            title = { Text("Apply to Similar Transactions?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Do you want to change the type to $newType for all $totalMatches \"${expense.merchantName}\" transactions, or just this one?\n\nFuture SMS from \"${expense.merchantName}\" will also use this type automatically.")
            },
            confirmButton = {
                Button(onClick = {
                    pendingTypeChoice = null
                    onTypeChanged(expense, newType, true)
                }) {
                    Text("All ($totalMatches)")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingTypeChoice = null
                    onTypeChanged(expense, newType, false)
                }) {
                    Text("Just This One")
                }
            }
        )
    }

    // Confirmation prompt: Apply Merchant Rename to all similar transactions or just this one?
    pendingMerchantChoice?.let { newName ->
        val totalMatches = otherMatchingMerchantCount + 1
        AlertDialog(
            onDismissRequest = { pendingMerchantChoice = null },
            title = { Text("Rename Similar Transactions?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Do you want to rename all $totalMatches \"${expense.merchantName}\" transactions to \"$newName\", or just this one?")
            },
            confirmButton = {
                Button(onClick = {
                    pendingMerchantChoice = null
                    onMerchantRenamed(expense, newName, true)
                }) {
                    Text("All ($totalMatches)")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingMerchantChoice = null
                    onMerchantRenamed(expense, newName, false)
                }) {
                    Text("Just This One")
                }
            }
        )
    }
}

@Composable
private fun RenameMerchantDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var merchantText by remember(currentName) { mutableStateOf(currentName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Merchant Name", fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = merchantText,
                onValueChange = { merchantText = it },
                label = { Text("Merchant / Payee name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(merchantText.trim()) },
                enabled = merchantText.trim().isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun NotesEditDialog(
    currentNotes: String?,
    onDismiss: () -> Unit,
    onSave: (String?) -> Unit
) {
    var notesText by remember(currentNotes) { mutableStateOf(currentNotes.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Transaction Notes", fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = notesText,
                onValueChange = { notesText = it },
                label = { Text("Add comments or details") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { onSave(notesText.trim().takeIf { it.isNotBlank() }) }) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (!currentNotes.isNullOrBlank()) {
                    TextButton(onClick = { onSave(null) }) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}

@Composable
private fun TagEditDialog(
    currentTag: String?,
    availableTags: List<String>,
    onDismiss: () -> Unit,
    onSave: (String?) -> Unit
) {
    var tagText by remember(currentTag) { mutableStateOf(currentTag.orEmpty()) }
    val suggestions = remember(availableTags) {
        val defaults = listOf("Personal", "Work", "Travel", "Family", "Split", "Reimbursable")
        (availableTags + defaults).distinctBy { it.lowercase() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Transaction Tag", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = tagText,
                    onValueChange = { tagText = it },
                    label = { Text("Tag name (e.g. Work, Trip, Split)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Quick Select",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(suggestions) { suggestion ->
                        FilterChip(
                            selected = tagText.trim().equals(suggestion, ignoreCase = true),
                            onClick = { tagText = suggestion },
                            label = { Text(suggestion) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(tagText.trim().takeIf { it.isNotBlank() }) }) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (!currentTag.isNullOrBlank()) {
                    TextButton(onClick = { onSave(null) }) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}
