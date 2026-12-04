package com.verry.finanzasapp.data

import android.content.Context
import android.util.Log
import com.verry.finanzasapp.db.AppDatabase
import com.verry.finanzasapp.db.LocalCreditCardDetailEntity
import com.verry.finanzasapp.db.LocalCreditCardProjectionEntity
import com.verry.finanzasapp.network.AccountDto
import com.verry.finanzasapp.network.CategoryDto
import com.verry.finanzasapp.network.NetworkModule
import com.verry.finanzasapp.network.PayCreditCardRequest
import com.verry.finanzasapp.network.TransactionDto
import com.verry.finanzasapp.network.TransactionRequest
import com.verry.finanzasapp.network.TransferRequest

data class LocalSnapshot(
    val accounts: List<AccountDto>,
    val categories: List<CategoryDto>,
    val transactions: List<TransactionDto>,
    val pendingCount: Int
)

data class SyncOutcome(
    val success: Boolean,
    val message: String,
    val snapshot: LocalSnapshot,
    val pushed: Int = 0,
    val failed: Int = 0
)

class SyncRepository(
    private val db: AppDatabase,
    private val context: Context
) {
    private val accountDao = db.accountDao()
    private val categoryDao = db.categoryDao()
    private val transactionDao = db.transactionDao()
    private val pendingDao = db.pendingTransactionDao()
    private val creditCardDao = db.creditCardDao()

    suspend fun loadLocal(): LocalSnapshot {
        val accounts = accountDao.getLocalAccounts().map { it.toDto() }
        val categories = categoryDao.getLocalCategories().map { it.toDto() }
        val transactions = transactionDao.getLocalTransactions().map { it.toDto() }
        val pendingCount = pendingDao.getPendingCount()
        return LocalSnapshot(accounts, categories, transactions, pendingCount)
    }

    suspend fun syncNow(): SyncOutcome {
        val before = loadLocal()
        val api = NetworkModule.provideApiService(context)

        try {
            api.getHealth()
        } catch (e: Exception) {
            Log.d(TAG, "PC no alcanzable: ${e.message}")
            return SyncOutcome(
                success = false,
                message = "Sin conexión con la PC",
                snapshot = before
            )
        }

        var pushed = 0
        var failed = 0
        val pendingList = pendingDao.getPendingTransactions()
        for (pending in pendingList) {
            try {
                val type = pending.type.uppercase()
                val stableClientUid = pending.clientUid ?: "pend_${pending.id}"
                when (type) {
                    "PAY_CREDIT_CARD" -> {
                        val cardUid = pending.targetAccountUid ?: pending.accountUid
                        val monthStr = pending.comment ?: ""
                        if (cardUid.isNotBlank() && monthStr.isNotBlank()) {
                            val res = api.payCreditCard(
                                PayCreditCardRequest(
                                    clientUid = stableClientUid,
                                    month = monthStr,
                                    card_uid = cardUid,
                                    fromAccountUid = pending.accountUid,
                                    amount = pending.amount,
                                    comment = "Pago de resumen $monthStr",
                                    date = pending.date
                                )
                            )
                            if (!res.isSuccessful) {
                                throw Exception("Error al pagar tarjeta: ${res.code()}")
                            }
                        }
                    }
                    "TRANSFER" -> {
                        val target = pending.targetAccountUid
                        if (target.isNullOrBlank()) {
                            throw IllegalStateException("Transferencia sin cuenta destino")
                        }
                        api.createTransfer(
                            TransferRequest(
                                clientUid = stableClientUid,
                                fromAccountUid = pending.accountUid,
                                toAccountUid = target,
                                fromAmount = pending.amount,
                                toAmount = pending.targetAmount ?: pending.amount,
                                comment = pending.comment,
                                date = pending.date
                            )
                        )
                    }
                    else -> {
                        api.createTransaction(
                            TransactionRequest(
                                clientUid = stableClientUid,
                                type = pending.type,
                                account_uid = pending.accountUid,
                                category_uid = pending.categoryUid,
                                tag = pending.tag,
                                amount = pending.amount,
                                comment = pending.comment,
                                date = pending.date ?: today(),
                                installments = pending.installments
                            )
                        )
                    }
                }
                pendingDao.deleteTransaction(pending.id)
                pushed++
            } catch (e: Exception) {
                failed++
                Log.e(TAG, "Fallo al subir pendiente ${pending.id}: ${e.message}")
            }
        }

        val remoteAccounts = api.getAccounts()
        accountDao.clearAccounts()
        accountDao.saveAccounts(remoteAccounts.map { it.toEntity() })

        val remoteCategories = api.getCategories()
        categoryDao.clearCategories()
        categoryDao.saveCategories(remoteCategories.map { it.toEntity() })

        val remainingPending = pendingDao.getPendingTransactions()
        val keepLocalUids = remainingPending.isNotEmpty()
        val unsyncedLocal = if (keepLocalUids) {
            transactionDao.getLocalTransactions().filter { it.uid.startsWith("local_") }
        } else {
            emptyList()
        }

        val remoteTransactions = api.getTransactions(limit = 5000)
        val remoteTransfers = try {
            api.getTransfers()
        } catch (e: Exception) {
            Log.d(TAG, "No se pudieron bajar transferencias: ${e.message}")
            emptyList()
        }

        transactionDao.clearTransactions()
        transactionDao.saveTransactions(remoteTransactions.map { it.toEntity() })
        if (remoteTransfers.isNotEmpty()) {
            transactionDao.saveTransactions(remoteTransfers.flatMap { it.toLocalPair() })
        }
        if (unsyncedLocal.isNotEmpty()) {
            transactionDao.saveTransactions(unsyncedLocal)
        }

        val cardsWithPendingChanges = remainingPending
            .flatMap { listOfNotNull(it.accountUid, it.targetAccountUid) }
            .filter { it.isNotBlank() }
            .toSet()

        try {
            val projections = api.getCreditCardProjections()
            val remoteCardUids = projections.map { it.resolvedCardId }.filter { it.isNotBlank() }.toSet()
            val existingLocalProjections = creditCardDao.getLocalProjections()
            val allKnownCardUids = (remoteCardUids + existingLocalProjections.mapNotNull { it.cardUid }).distinct()

            allKnownCardUids.forEach { cUid ->
                if (!cardsWithPendingChanges.contains(cUid)) {
                    creditCardDao.deleteProjectionsByCard(cUid)
                    creditCardDao.deleteDetailsByCard(cUid)
                }
            }

            val filteredProjections = projections.filter { p ->
                val cUid = p.resolvedCardId
                cUid.isNotBlank() && !cardsWithPendingChanges.contains(cUid)
            }

            if (filteredProjections.isNotEmpty()) {
                creditCardDao.saveProjections(
                    filteredProjections.map { p ->
                        LocalCreditCardProjectionEntity(
                            id = "${p.resolvedCardId}_${p.month}",
                            cardUid = p.resolvedCardId,
                            cardTitle = p.cardTitle,
                            month = p.month,
                            totalExpense = p.total_expense,
                            totalIncome = p.total_income,
                            netTotal = p.net_total
                        )
                    }
                )
            }

            filteredProjections.groupBy { it.resolvedCardId }.forEach { (cardUid, rows) ->
                if (cardUid.isBlank()) return@forEach
                rows.mapNotNull { it.month }.distinct().take(12).forEach { month ->
                    try {
                        val details = api.getCreditCardDetails(cardUid, month, "pending")
                        if (details.isNotEmpty()) {
                            creditCardDao.saveDetails(
                                details.map { d ->
                                    LocalCreditCardDetailEntity(
                                        id = "${cardUid}_${month}_${d.id}",
                                        cardUid = cardUid,
                                        month = month,
                                        installmentNumber = d.installment_number,
                                        totalInstallments = d.total_installments,
                                        amount = d.amount,
                                        dueDate = d.due_date,
                                        status = d.status,
                                        purchaseDate = d.purchase_date,
                                        description = d.description,
                                        tagTitle = d.tag_title,
                                        subcategoryTitle = d.subcategory_title,
                                        parentCategoryTitle = d.parent_category_title,
                                        itemType = d.item_type
                                    )
                                }
                            )
                        }
                    } catch (e: Exception) {
                        Log.d(TAG, "Detalle $cardUid $month: ${e.message}")
                    }
                }
            }
        } catch (e: Exception) {
            Log.d(TAG, "Proyecciones de tarjetas no actualizadas: ${e.message}")
        }

        val snapshot = loadLocal()
        val message = when {
            failed > 0 -> "Sincronizado con $failed pendiente(s) sin subir"
            pushed > 0 -> "Sincronizado · $pushed movimiento(s) subidos"
            else -> "Sincronizado con la PC"
        }
        return SyncOutcome(
            success = failed == 0,
            message = message,
            snapshot = snapshot,
            pushed = pushed,
            failed = failed
        )
    }

    private fun today(): String = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
        .format(java.util.Date())

    companion object {
        private const val TAG = "FINANZAS_SYNC"
    }
}