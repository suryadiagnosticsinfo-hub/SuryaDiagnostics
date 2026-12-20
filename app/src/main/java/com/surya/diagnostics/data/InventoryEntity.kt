package com.surya.diagnostics.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "inventory")
data class InventoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val itemName: String,
    val category: String, // e.g., "CHEM-7", "ERBA H360", "CONSUMABLES"
    val stockCount: Int,
    val unit: String, // e.g., "Kits", "ml", "pcs", "Boxes"
    val lastUpdated: Long = System.currentTimeMillis()
)
