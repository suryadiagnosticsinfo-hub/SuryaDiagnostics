package com.surya.diagnostics.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface InventoryDao {
    @Query("SELECT * FROM inventory ORDER BY category, itemName ASC")
    fun observeAllInventory(): Flow<List<InventoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: InventoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<InventoryEntity>)

    @Update
    suspend fun update(item: InventoryEntity)

    @Query("UPDATE inventory SET stockCount = :newCount, lastUpdated = :timestamp WHERE id = :id")
    suspend fun updateStock(id: Long, newCount: Int, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM inventory WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM inventory")
    suspend fun deleteAll()
}
