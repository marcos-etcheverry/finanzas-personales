package com.verry.finanzasapp.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM local_categories ORDER BY position ASC, title ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM local_categories ORDER BY position ASC, title ASC")
    suspend fun getLocalCategories(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveCategories(categories: List<CategoryEntity>)

    @Query("DELETE FROM local_categories")
    suspend fun clearCategories()
}