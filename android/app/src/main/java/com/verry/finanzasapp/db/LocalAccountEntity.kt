package com.verry.finanzasapp.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.google.gson.annotations.SerializedName

@Entity(tableName = "local_accounts")
data class LocalAccountEntity(
    @PrimaryKey
    val uid: String,
    val title: String?,
    val name: String?,
    val type: String?,
    val currency: String?,
    val currencyCode: String?,
    val balance: Double,
    val closing_day: Int?, // Día de cierre para tarjetas de crédito
    val due_day: Int?,     // Día de vencimiento para tarjetas de crédito
    val iconUrl: String?
)