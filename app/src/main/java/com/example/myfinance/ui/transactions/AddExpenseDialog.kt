package com.example.myfinance.ui.transactions

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myfinance.data.Category
import com.example.myfinance.data.Expense
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddExpenseDialog(
    categories: List<Category>,
    onDismiss: () -> Unit,
    onConfirm: (
        amount: Double,
        merchant: String,
        account: String,
        categoryId: Int?,
        paymentMode: String,
        transactionType: String,
        tag: String?,
        dateMillis: Long
    ) -> Unit
) {
    val context = LocalContext.current
    var transactionType by remember { mutableStateOf(Expense.TYPE_EXPENSE) }
    var amountText by remember { mutableStateOf("") }
    var merchantText by remember { mutableStateOf("") }
    var accountText by remember { mutableStateOf("Cash") }
    var tagText by remember { mutableStateOf("") }
    var selectedPaymentMode by remember { mutableStateOf("CASH") }
    var selectedCategoryId by remember { mutableStateOf<Int?>(categories.firstOrNull()?.id) }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }
    var selectedDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }
    val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.US) }
    val selectedCategory = categories.find { it.id == selectedCategoryId }

    fun openDatePicker() {
        val cal = Calendar.getInstance().apply { timeInMillis = selectedDateMillis }
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val updated = Calendar.getInstance().apply {
                    timeInMillis = selectedDateMillis
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month)
                    set(Calendar.DAY_OF_MONTH, dayOfMonth)
                }
                selectedDateMillis = updated.timeInMillis
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    fun openTimePicker() {
        val cal = Calendar.getInstance().apply { timeInMillis = selectedDateMillis }
        TimePickerDialog(
            context,
            { _, hourOfDay, minute ->
                val updated = Calendar.getInstance().apply {
                    timeInMillis = selectedDateMillis
                    set(Calendar.HOUR_OF_DAY, hourOfDay)
                    set(Calendar.MINUTE, minute)
                    set(Calendar.SECOND, 0)
                }
                selectedDateMillis = updated.timeInMillis
            },
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE),
            false
        ).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = when (transactionType) {
                    Expense.TYPE_INCOME -> "Add New Income"
                    Expense.TYPE_INVESTMENT -> "Add New Investment"
                    Expense.TYPE_TRANSFER -> "Add Cash / Transfer"
                    else -> "Add New Expense"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Transaction Type Toggle (Expense / Income / Investment / Transfer)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilterChip(
                        selected = transactionType == Expense.TYPE_EXPENSE,
                        onClick = { transactionType = Expense.TYPE_EXPENSE },
                        label = { Text("Expense", fontWeight = FontWeight.Bold, maxLines = 1) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.TrendingDown,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    )

                    FilterChip(
                        selected = transactionType == Expense.TYPE_INCOME,
                        onClick = {
                            transactionType = Expense.TYPE_INCOME
                            val salaryCat = categories.find { it.name.equals("Salary", ignoreCase = true) || it.name.equals("Income", ignoreCase = true) }
                            if (salaryCat != null) selectedCategoryId = salaryCat.id
                        },
                        label = { Text("Income", fontWeight = FontWeight.Bold, maxLines = 1) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFFE8F5E9),
                            selectedLabelColor = Color(0xFF2E7D32),
                            selectedLeadingIconColor = Color(0xFF2E7D32)
                        )
                    )

                    FilterChip(
                        selected = transactionType == Expense.TYPE_INVESTMENT,
                        onClick = {
                            transactionType = Expense.TYPE_INVESTMENT
                            val invCat = categories.find { it.name.equals("Investment", ignoreCase = true) }
                            if (invCat != null) selectedCategoryId = invCat.id
                        },
                        label = { Text("Investment", fontWeight = FontWeight.Bold, maxLines = 1) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Savings,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFFE8EAF6),
                            selectedLabelColor = Color(0xFF3949AB),
                            selectedLeadingIconColor = Color(0xFF3949AB)
                        )
                    )

                    FilterChip(
                        selected = transactionType == Expense.TYPE_TRANSFER,
                        onClick = {
                            transactionType = Expense.TYPE_TRANSFER
                            val atmCat = categories.find { it.name.equals("ATM Withdrawal", ignoreCase = true) }
                            if (atmCat != null) selectedCategoryId = atmCat.id
                        },
                        label = { Text("ATM / Transfer", fontWeight = FontWeight.Bold, maxLines = 1) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFFECEFF1),
                            selectedLabelColor = Color(0xFF37474F),
                            selectedLeadingIconColor = Color(0xFF37474F)
                        )
                    )
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = merchantText,
                    onValueChange = { merchantText = it },
                    label = {
                        Text(
                            when (transactionType) {
                                Expense.TYPE_INCOME -> "Source / Description (e.g. Salary, Bonus)"
                                Expense.TYPE_INVESTMENT -> "Fund / Asset (e.g. Nifty 50 SIP, FD)"
                                Expense.TYPE_TRANSFER -> "Description (e.g. ATM Withdrawal)"
                                else -> "Merchant / Description"
                            }
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Date & Time Picker Row
                Column {
                    Text(
                        text = "Date & Time",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.padding(top = 4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = { openDatePicker() },
                            modifier = Modifier.weight(1.15f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarToday,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = dateFormat.format(Date(selectedDateMillis)),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { openTimePicker() },
                            modifier = Modifier.weight(0.95f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = timeFormat.format(Date(selectedDateMillis)),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Payment Mode Selector
                Column {
                    Text(
                        text = "Payment Mode",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.padding(top = 4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf(
                            Triple("UPI", "UPI", Icons.Rounded.QrCodeScanner),
                            Triple("CARD", "Card", Icons.Rounded.CreditCard),
                            Triple("CASH", "Cash", Icons.Rounded.Payments)
                        ).forEach { (modeKey, label, icon) ->
                            FilterChip(
                                selected = selectedPaymentMode == modeKey,
                                onClick = {
                                    selectedPaymentMode = modeKey
                                    if (modeKey == "CASH" && accountText.isBlank()) {
                                        accountText = "Cash"
                                    }
                                },
                                label = { Text(label) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = accountText,
                    onValueChange = { accountText = it },
                    label = { Text("Account / Wallet (e.g. Cash, HDFC, Paytm)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = tagText,
                    onValueChange = { tagText = it },
                    label = { Text("Tag (optional, e.g. Work, Travel, Split)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Category selector dropdown
                Column {
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.padding(top = 4.dp))
                    Box {
                        OutlinedButton(
                            onClick = { categoryDropdownExpanded = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val color = selectedCategory?.color?.let { Color(it) } ?: Color.Gray
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(selectedCategory?.name ?: "Uncategorized")
                                }
                                Text("▼", style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        DropdownMenu(
                            expanded = categoryDropdownExpanded,
                            onDismissRequest = { categoryDropdownExpanded = false }
                        ) {
                            categories.forEach { category ->
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            val color = category.color?.let { Color(it) } ?: Color.Gray
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(color)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(category.name)
                                        }
                                    },
                                    onClick = {
                                        selectedCategoryId = category.id
                                        categoryDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull()
                    if (amount != null && merchantText.isNotBlank()) {
                        onConfirm(
                            amount,
                            merchantText.trim(),
                            accountText.trim(),
                            selectedCategoryId,
                            selectedPaymentMode,
                            transactionType,
                            tagText.trim().takeIf { it.isNotBlank() },
                            selectedDateMillis
                        )
                    }
                },
                enabled = amountText.toDoubleOrNull() != null && merchantText.isNotBlank(),
                colors = when (transactionType) {
                    Expense.TYPE_INCOME -> ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF2E7D32),
                        contentColor = Color.White
                    )
                    Expense.TYPE_INVESTMENT -> ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF3949AB),
                        contentColor = Color.White
                    )
                    Expense.TYPE_TRANSFER -> ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF546E7A),
                        contentColor = Color.White
                    )
                    else -> ButtonDefaults.buttonColors()
                }
            ) {
                Text(
                    when (transactionType) {
                        Expense.TYPE_INCOME -> "Add Income"
                        Expense.TYPE_INVESTMENT -> "Add Investment"
                        Expense.TYPE_TRANSFER -> "Add Transfer"
                        else -> "Add Expense"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
