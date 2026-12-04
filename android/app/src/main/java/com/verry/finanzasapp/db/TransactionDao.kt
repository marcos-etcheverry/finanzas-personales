package com.verry.finanzasapp.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface TransactionDao {
    @Query("SELECT * FROM local_transactions ORDER BY date DESC")
    suspend fun getLocalTransactions(): List<LocalTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveTransactions(transactions: List<LocalTransactionEntity>)

    @Update
    suspend fun updateTransaction(transaction: LocalTransactionEntity)

    @Query("DELETE FROM local_transactions WHERE uid = :uid")
    suspend fun deleteTransactionByUid(uid: String)

    @Query("DELETE FROM local_transactions")
    suspend fun clearTransactions()

    @Query("SELECT * FROM local_transactions WHERE accountUid = :accountUid AND date LIKE :yearMonth || '%' ORDER BY date DESC")
    suspend fun getTransactionsByAccountAndMonth(accountUid: String, yearMonth: String): List<LocalTransactionEntity>

    @Query("SELECT * FROM local_transactions WHERE accountUid = :accountUid ORDER BY date DESC")
    suspend fun getTransactionsByAccount(accountUid: String): List<LocalTransactionEntity>
}