package com.example.myfinance.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "expenses",
    foreignKeys = [
        ForeignKey(
            entity = Category::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("categoryId")]
)
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val amount: Double,
    val date: Long,
    val account: String,
    val merchantName: String? = null,
    val categoryId: Int? = null,
    val smsRawContent: String? = null,
    @ColumnInfo(name = "paymentMode", defaultValue = "'CARD'") val paymentMode: String = "CARD",
    @ColumnInfo(name = "transactionType", defaultValue = "'EXPENSE'") val transactionType: String = "EXPENSE",
    @ColumnInfo(name = "smsSender") val smsSender: String? = null,
    @ColumnInfo(name = "tag") val tag: String? = null,
    @ColumnInfo(name = "status", defaultValue = "'COMPLETED'") val status: String = STATUS_COMPLETED,
    @ColumnInfo(name = "notes") val notes: String? = null
) {
    companion object {
        const val TYPE_EXPENSE = "EXPENSE"
        const val TYPE_INCOME = "INCOME"
        const val TYPE_INVESTMENT = "INVESTMENT"
        const val TYPE_TRANSFER = "TRANSFER"

        const val STATUS_COMPLETED = "COMPLETED"
        const val STATUS_CANCELLED = "CANCELLED"
        const val STATUS_REFUNDED = "REFUNDED"
    }
}
