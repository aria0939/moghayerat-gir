package com.damdarangha.moghayerat.data.db

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.damdarangha.moghayerat.data.db.entity.*
import com.damdarangha.moghayerat.data.repository.DailyStatRepository
import com.damdarangha.moghayerat.domain.model.*
import com.google.gson.Gson
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StageIsolationTest {
    @Test fun independentLocksAndZeroCounts() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java).build()
        try {
            val w = db.warehouseDao().insert(WarehouseEntity(name = "test warehouse"))
            val f = db.workflowDao().insert(WorkflowEntity(name = "test", displayOrder = 0, isActive = true, createdAt = 1, warehouseId = w))
            val id = db.productDao().insert(ProductEntity(workflowId = f, name = "test", group = "DATE", packagingType = "ROUND_BOX", boxCapacity = 1, displayOrder = 0, isActive = true, createdAt = 1))
            val product = db.productDao().getById(id)!!.toDomain()
            val repo = DailyStatRepository(db.dailyStatDao(), db.statHistoryDao(), Gson(), db)
            fun b(n: Int) = BoxAndUnits(boxes = n)
            val day = DailyStatInput(id,"2026-12-19",b(100),b(10),b(98),b(10),b(0),b(0),b(0),b(0),b(0),b(0),null)
            val rowId = repo.saveStartStage(day, product, true)
            val first = db.dailyStatDao().getById(rowId)!!
            assertTrue(first.startFinalized); assertFalse(first.endFinalized); assertFalse(first.isFinalized)
            val night = day.copy(receipt = b(3), nightLoading = b(5), currentStock = b(97))
            repo.saveEndStage(night, product, true)
            val last = db.dailyStatDao().getById(rowId)!!
            assertTrue(last.startFinalized && last.endFinalized && last.isFinalized)
            assertEquals(10, last.dayReceiptTotal); assertEquals(13, last.receiptTotal)
            assertEquals(-2, last.startVariance); assertEquals(-1, last.endCumulativeVariance); assertEquals(1, last.nightShiftVariance)
            repo.unfinalizeStat(rowId, "END")
            assertTrue(db.dailyStatDao().getById(rowId)!!.startFinalized)
            repo.saveEndStage(night.copy(currentStock = b(0)), product, false)
            assertEquals(0, db.dailyStatDao().getById(rowId)!!.currentStockTotal)
            repo.deleteStat(rowId)
            assertNull(db.dailyStatDao().getById(rowId))
            assertTrue(db.statHistoryDao().getAll().any { it.changeType == "DELETE" })
        } finally { db.close() }
        Unit
    }
}
