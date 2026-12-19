package com.damdarangha.moghayerat.data.db.entity
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
@Entity(tableName = "warehouses", indices = [Index(value = ["name"], unique = true)])
data class WarehouseEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String, val createdAt: Long = System.currentTimeMillis())
