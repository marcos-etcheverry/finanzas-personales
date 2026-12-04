package com.verry.finanzasapp.data

import com.verry.finanzasapp.db.AccountEntity
import com.verry.finanzasapp.db.CategoryEntity
import com.verry.finanzasapp.db.LocalTransactionEntity
import com.verry.finanzasapp.network.AccountDto
import com.verry.finanzasapp.network.CategoryDto
import com.verry.finanzasapp.network.TransactionDto
import com.verry.finanzasapp.network.TransferDto

fun AccountEntity.toDto(): AccountDto = AccountDto(
    id = uid,
    uid = uid,
    name = name ?: title,
    title = title ?: name,
    type = type ?: "cash",
    currency = currency ?: currencyCode,
    currencyCode = currencyCode ?: currency ?: "ARS",
    balance = balance,
    closing_day = closing_day,
    due_day = due_day,
    color = color,
    icon = icon,
    position = position
)

fun AccountDto.toEntity(): AccountEntity {
    val resolvedIcon = listOfNotNull(icon, iconUrl, imagePath).firstOrNull { it.isNotBlank() }
    return AccountEntity(
        uid = uid,
        title = title ?: name ?: "Cuenta",
        name = name ?: title,
        type = type ?: "cash",
        currency = currency ?: currencyCode,
        currencyCode = currencyCode ?: currency ?: "ARS",
        balance = balance,
        closing_day = closing_day,
        due_day = due_day,
        icon = resolvedIcon,
        color = color,
        position = position ?: 0
    )
}

fun CategoryEntity.toDto(): CategoryDto = CategoryDto(
    uid = uid,
    title = title ?: "Sin categoría",
    parent_uid = parentUid,
    type = type ?: "expense",
    icon = icon,
    position = position
)

fun CategoryDto.toEntity(): CategoryEntity {
    return CategoryEntity(
        uid = this.uid,
        title = this.title ?: "Sin título",
        parentUid = this.parent_uid,
        type = this.type,
        icon = if (!this.icon.isNullOrBlank()) this.icon else this.iconUrl,
        position = this.position ?: 0
    )
}

fun LocalTransactionEntity.toDto(): TransactionDto = TransactionDto(
    uid = uid,
    type = type,
    accountUid = accountUid,
    categoryUid = categoryUid,
    tag = tag,
    amount = amount,
    date = date,
    comment = comment,
    accountTitle = accountTitle,
    categoryTitle = categoryTitle
)

fun TransactionDto.toEntity(): LocalTransactionEntity = LocalTransactionEntity(
    uid = uid,
    type = type,
    accountUid = accountUid,
    categoryUid = categoryUid,
    tag = tag,
    amount = amount ?: 0.0,
    date = date,
    comment = comment,
    accountTitle = accountTitle,
    categoryTitle = categoryTitle
)

fun TransferDto.toLocalPair(): List<LocalTransactionEntity> {
    val outUid = "${uid}_out"
    val inUid = "${uid}_in"
    return listOf(
        LocalTransactionEntity(
            uid = outUid,
            type = "TRANSFER",
            accountUid = fromAccountUid,
            categoryUid = null,
            tag = null,
            amount = fromAmount ?: 0.0,
            date = date,
            comment = comment ?: "Transferencia a ${toAccountTitle ?: toAccountUid}",
            accountTitle = fromAccountTitle,
            categoryTitle = "Transferencia"
        ),
        LocalTransactionEntity(
            uid = inUid,
            type = "TRANSFER",
            accountUid = toAccountUid,
            categoryUid = null,
            tag = null,
            amount = toAmount ?: fromAmount ?: 0.0,
            date = date,
            comment = comment ?: "Transferencia desde ${fromAccountTitle ?: fromAccountUid}",
            accountTitle = toAccountTitle,
            categoryTitle = "Transferencia"
        )
    )
}