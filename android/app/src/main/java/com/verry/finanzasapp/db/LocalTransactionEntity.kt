package com.verry.finanzasapp.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "local_transactions")
data class LocalTransactionEntity(
    @PrimaryKey val uid: String,
    val type: String, // "INCOME" o "EXPENSE"
    val accountUid: String?,
    val categoryUid: String?,
    val tag: String?,
    val amount: Double,
    val date: String?,
    val comment: String?,
    val accountTitle: String?,
    val categoryTitle: String?
)