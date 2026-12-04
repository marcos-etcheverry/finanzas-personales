package com.verry.finanzasapp.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pending_transactions")
data class PendingTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val clientUid: String? = null,
    val type: String, // "EXPENSE", "INCOME", "TRANSFER"
    val accountUid: String,
    val targetAccountUid: String? = null,
    val categoryUid: String? = null,
    val tag: String? = null,
    val amount: Double,
    val targetAmount: Double? = null,
    val comment: String? = null,
    val date: String? = null,
    val installments: Int = 1
)