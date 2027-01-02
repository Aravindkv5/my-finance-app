package com.example.myfinance.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.myfinance.data.Category
import com.example.myfinance.data.Expense
import com.example.myfinance.data.ExpenseRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object SmsInboxScanner {

    private const val TAG = "SmsInboxScanner"

    /**
     * Scans the device SMS inbox for financial transactions, deduplicates against
     * existing database entries, auto-categorizes them, and batch-inserts new records.
     *
     * @param sinceTimestamp When > 0, only messages with DATE > sinceTimestamp are queried
     *                       (incremental sync). Pass 0 to scan the full inbox.
     * @return Number of newly imported transactions, or -1 if READ_SMS permission is missing.
     */
    suspend fun scanInbox(
        context: Context,
        repository: ExpenseRepository,
        sinceTimestamp: Long = 0L,
        onLatestTimestamp: ((Long) -> Unit)? = null,
        onProgress: ((scanned: Int, total: Int) -> Unit)? = null
    ): Int = withContext(Dispatchers.IO) {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPermission) {
            Log.w(TAG, "READ_SMS permission not granted; skipping inbox scan.")
            return@withContext -1
        }

        val projection = arrayOf(
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )

        val selection = if (sinceTimestamp > 0L) "${Telephony.Sms.DATE} > ?" else null
        val selectionArgs = if (sinceTimestamp > 0L) arrayOf(sinceTimestamp.toString()) else null

        val categoryCache = mutableMapOf<String, Int>()
        val seenKeys = mutableSetOf<String>()
        val toInsert = mutableListOf<Expense>()
        var latestTimestamp = sinceTimestamp

        try {
            val cursor = context.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${Telephony.Sms.DATE} DESC"
            )

            cursor?.use { c ->
                val total = c.count
                var scanned = 0
                if (total > 0) {
                    onProgress?.invoke(0, total)
                }

                val addressIdx = c.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyIdx = c.getColumnIndex(Telephony.Sms.BODY)
                val dateIdx = c.getColumnIndex(Telephony.Sms.DATE)

                while (c.moveToNext()) {
                    scanned++
                    if (scanned == 1 || scanned % 25 == 0 || scanned == total) {
                        onProgress?.invoke(scanned, total)
                    }

                    val sender = if (addressIdx >= 0) c.getString(addressIdx) else null
                    val body = if (bodyIdx >= 0) c.getString(bodyIdx) else null
                    val timestamp = if (dateIdx >= 0) c.getLong(dateIdx) else 0L

                    if (timestamp > latestTimestamp) {
                        latestTimestamp = timestamp
                    }

                    if (body.isNullOrBlank() || timestamp <= 0L) continue

                    val parsed = SmsTransactionParser.parse(body, sender, timestamp) ?: continue
                    val rawContent = parsed.smsRawContent ?: continue

                    if (IgnoredSmsStore.isIgnored(context, rawContent)) continue

                    // In-memory dedup within the same scan batch (by text+window, UPI/bank ref, and amount+type+window)
                    val normalizedText = rawContent.trim().replace(Regex("""\s+"""), " ").lowercase()
                    val dedupKey = "${timestamp / 600_000L}|$normalizedText"
                    val amountTypeKey = "AMT|${timestamp / 600_000L}|${parsed.transactionType}|${"%.2f".format(parsed.amount)}"
                    val refNumber = SmsTransactionParser.extractReferenceNumber(rawContent)
                    val refKey = refNumber?.let { "REF|${parsed.transactionType}|${"%.2f".format(parsed.amount)}|$it" }

                    if (!seenKeys.add(dedupKey)) continue
                    if (!seenKeys.add(amountTypeKey)) continue
                    if (refKey != null && !seenKeys.add(refKey)) continue

                    // Database dedup against previously imported/received transactions
                    if (repository.existsBySms(rawContent, timestamp)) continue

                    val categoryName = SmsTransactionParser.autoCategorizeName(
                        merchant = parsed.merchantName ?: "",
                        smsContent = rawContent,
                        transactionType = parsed.transactionType
                    )

                    val categoryId = if (categoryName != null) {
                        val lowerKey = categoryName.lowercase()
                        categoryCache[lowerKey] ?: run {
                            val existing = repository.getCategoryByName(categoryName)
                            val id = existing?.id ?: repository.insertCategory(
                                Category(
                                    name = categoryName,
                                    color = SmsTransactionParser.defaultCategoryColor(categoryName)
                                )
                            ).toInt()
                            categoryCache[lowerKey] = id
                            id
                        }
                    } else {
                        null
                    }

                    val enriched = repository.applyLearnedMerchantDefaults(parsed, categoryId)
                    toInsert.add(enriched)
                }
            }

            if (toInsert.isNotEmpty()) {
                repository.insertExpenses(toInsert)
            }

            if (latestTimestamp > 0L) {
                onLatestTimestamp?.invoke(latestTimestamp)
            }

            Log.d(TAG, "SMS scan complete (since=$sinceTimestamp). Imported ${toInsert.size} new transactions.")
            toInsert.size
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException reading SMS inbox", e)
            -1
        } catch (e: Exception) {
            Log.e(TAG, "Failed to scan SMS inbox", e)
            0
        }
    }
}
