package com.verry.finanzasapp.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface CreditCardDao {
    @Query("SELECT * FROM local_card_projections")
    suspend fun getLocalProjections(): List<LocalCreditCardProjectionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveProjections(projections: List<LocalCreditCardProjectionEntity>)

    @Query("DELETE FROM local_card_projections")
    suspend fun clearProjections()

    @Query("DELETE FROM local_card_projections WHERE id = :id")
    suspend fun deleteProjectionById(id: String)

    @Query("DELETE FROM local_card_projections WHERE cardUid = :cardUid")
    suspend fun deleteProjectionsByCard(cardUid: String)

    @Query("SELECT * FROM local_card_details WHERE cardUid = :cardUid AND month = :month")
    suspend fun getLocalDetails(cardUid: String, month: String): List<LocalCreditCardDetailEntity>

    @Query("SELECT * FROM local_card_details WHERE cardUid = :cardUid")
    suspend fun getAllDetailsByCard(cardUid: String): List<LocalCreditCardDetailEntity>

    @Query("SELECT * FROM local_card_details WHERE id LIKE :idPrefix || '%'")
    suspend fun getDetailsByIdPrefix(idPrefix: String): List<LocalCreditCardDetailEntity>

    @Query("DELETE FROM local_card_details WHERE id LIKE :idPrefix || '%'")
    suspend fun deleteDetailsByIdPrefix(idPrefix: String)

    @Query("DELETE FROM local_card_details WHERE cardUid = :cardUid")
    suspend fun deleteDetailsByCard(cardUid: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveDetails(details: List<LocalCreditCardDetailEntity>)

    @Query("DELETE FROM local_card_details")
    suspend fun clearDetails()

    @Query("UPDATE local_card_details SET status = 'paid' WHERE cardUid = :cardUid AND month = :month AND status = 'pending'")
    suspend fun markInstallmentsAsPaid(cardUid: String, month: String): Int
}