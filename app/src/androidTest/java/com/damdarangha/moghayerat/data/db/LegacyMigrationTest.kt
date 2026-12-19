package com.damdarangha.moghayerat.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class LegacyMigrationTest {
    @Test fun v8ToV11PreservesRowsAndCreatesMainWarehouse() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration_" + UUID.randomUUID() + ".db"
        try {
            context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
                db.execSQL("CREATE TABLE workflows (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, displayOrder INTEGER NOT NULL, isActive INTEGER NOT NULL, createdAt INTEGER NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX index_workflows_name ON workflows(name)")
                db.execSQL("CREATE TABLE products (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, workflowId INTEGER NOT NULL, name TEXT NOT NULL, `group` TEXT NOT NULL, packagingType TEXT NOT NULL, boxCapacity INTEGER NOT NULL, displayOrder INTEGER NOT NULL, isActive INTEGER NOT NULL, createdAt INTEGER NOT NULL, FOREIGN KEY(workflowId) REFERENCES workflows(id) ON UPDATE NO ACTION ON DELETE RESTRICT)")
                db.execSQL("CREATE UNIQUE INDEX index_products_workflowId_name ON products(workflowId,name)")
                db.execSQL("CREATE INDEX index_products_workflowId ON products(workflowId)")
                db.execSQL("""CREATE TABLE daily_stats (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, productId INTEGER NOT NULL, isoDate TEXT NOT NULL, jalaliDate TEXT NOT NULL,
                    openingStockTotal INTEGER NOT NULL, morningLoadingTotal INTEGER NOT NULL, actualMorningStockTotal INTEGER, receiptTotal INTEGER NOT NULL,
                    returnsTotal INTEGER NOT NULL, giftsTotal INTEGER NOT NULL, wasteTotal INTEGER NOT NULL, laboratoryTotal INTEGER NOT NULL, midDayLoadingTotal INTEGER NOT NULL,
                    dayReceiptTotal INTEGER NOT NULL DEFAULT 0, dayReturnsTotal INTEGER NOT NULL DEFAULT 0, dayGiftsTotal INTEGER NOT NULL DEFAULT 0, dayWasteTotal INTEGER NOT NULL DEFAULT 0,
                    dayLaboratoryTotal INTEGER NOT NULL DEFAULT 0, dayMidDayLoadingTotal INTEGER NOT NULL DEFAULT 0, nightLoadingTotal INTEGER NOT NULL, currentStockTotal INTEGER,
                    expectedMorningStockTotal INTEGER NOT NULL, morningVariance INTEGER, expectedClosingStockTotal INTEGER NOT NULL, closingVariance INTEGER NOT NULL,
                    startVariance INTEGER, endCumulativeVariance INTEGER, nightShiftVariance INTEGER, isFinalized INTEGER NOT NULL, notes TEXT NOT NULL, createdAt INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL, FOREIGN KEY(productId) REFERENCES products(id) ON UPDATE NO ACTION ON DELETE RESTRICT)""")
                db.execSQL("CREATE UNIQUE INDEX index_daily_stats_productId_isoDate ON daily_stats(productId,isoDate)")
                db.execSQL("CREATE TABLE stat_history (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, statId INTEGER NOT NULL, productId INTEGER NOT NULL, isoDate TEXT NOT NULL, changeType TEXT NOT NULL, previousValue TEXT, newValue TEXT, changedAt INTEGER NOT NULL, note TEXT NOT NULL)")
                db.execSQL("INSERT INTO workflows VALUES (7,'نمونه',0,1,1)")
                db.execSQL("INSERT INTO products VALUES (9,7,'خرما','DATE','ROUND_BOX',1,0,1,1)")
                db.execSQL("""INSERT INTO daily_stats (id,productId,isoDate,jalaliDate,openingStockTotal,morningLoadingTotal,actualMorningStockTotal,receiptTotal,returnsTotal,giftsTotal,wasteTotal,laboratoryTotal,midDayLoadingTotal,dayReceiptTotal,nightLoadingTotal,currentStockTotal,expectedMorningStockTotal,morningVariance,expectedClosingStockTotal,closingVariance,startVariance,endCumulativeVariance,nightShiftVariance,isFinalized,notes,createdAt,updatedAt)
                    VALUES (11,9,'2026-12-19','1405/09/28',100,10,90,10,0,0,0,0,0,5,5,95,95,5,95,0,-5,0,5,1,'legacy note',1,2)""")
                db.execSQL("INSERT INTO stat_history VALUES (13,11,9,'2026-12-19','CREATE',NULL,'{}',1,'legacy history')")
                db.version = 8
            }
            val room = Room.databaseBuilder(context, AppDatabase::class.java, name)
                .addMigrations(AppDatabase.MIGRATION_8_9, AppDatabase.MIGRATION_9_10, AppDatabase.MIGRATION_10_11).build()
            try {
                assertEquals(1L, room.workflowDao().getById(7)!!.warehouseId)
                assertEquals("انبار اصلی", room.warehouseDao().getById(1)!!.name)
                assertEquals("خرما", room.productDao().getById(9)!!.name)
                val stat = room.dailyStatDao().getById(11)!!
                assertEquals(95, stat.currentStockTotal)
                assertEquals(5, stat.dayReceiptTotal)
                assertEquals("legacy note", stat.notes)
                assertTrue(stat.startFinalized && stat.endFinalized)
                assertEquals(13L, room.statHistoryDao().getAll().single().id)
            } finally { room.close() }
        } finally { context.deleteDatabase(name) }
        Unit
    }
}
