package com.damdarangha.moghayerat.data.db.dao
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.damdarangha.moghayerat.data.db.entity.WarehouseEntity
import kotlinx.coroutines.flow.Flow
@Dao
interface WarehouseDao {
    @Query("SELECT * FROM warehouses ORDER BY id")
    fun observeAll(): Flow<List<WarehouseEntity>>
    @Query("SELECT * FROM warehouses ORDER BY id")
    suspend fun getAll(): List<WarehouseEntity>
    @Query("SELECT * FROM warehouses WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): WarehouseEntity?
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(warehouse: WarehouseEntity): Long
    @Query("UPDATE warehouses SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)
    @Query("DELETE FROM warehouses")
    suspend fun deleteAll()
}
