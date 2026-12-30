package com.example.myfinance.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
sealed interface NavRoute : NavKey {

    @Serializable
    data object Dashboard : NavRoute

    @Serializable
    data object Transactions : NavRoute

    @Serializable
    data object Insights : NavRoute

    @Serializable
    data class TransactionDetail(val expenseId: Int) : NavRoute
}
