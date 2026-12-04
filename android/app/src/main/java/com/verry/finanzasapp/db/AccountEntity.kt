package com.verry.finanzasapp.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val uid: String,
    val title: String?,
    val name: String? = null,
    val type: String?,
    val currency: String? = null,
    val currencyCode: String?,
    val balance: Double,
    val closing_day: Int? = null,
    val due_day: Int? = null,
    val icon: String? = null,
    val color: String? = null,
    val position: Int = 0
)