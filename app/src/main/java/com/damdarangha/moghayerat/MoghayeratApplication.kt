package com.damdarangha.moghayerat

import android.app.Application
import androidx.room.Room
import com.damdarangha.moghayerat.data.db.AppDatabase
import com.damdarangha.moghayerat.data.datastore.SettingsDataStore
import com.damdarangha.moghayerat.data.backup.BackupManager
import com.damdarangha.moghayerat.data.repository.DailyStatRepository
import com.damdarangha.moghayerat.data.repository.ProductRepository
import com.damdarangha.moghayerat.data.repository.WorkflowRepository
import com.google.gson.Gson

/**
 * کلاس Application برنامه.
 */
class MoghayeratApplication : Application() {

    lateinit var database: AppDatabase
    lateinit var workflowRepository: WorkflowRepository
    lateinit var productRepository: ProductRepository
    lateinit var dailyStatRepository: DailyStatRepository
    lateinit var settingsDataStore: SettingsDataStore
    lateinit var backupManager: BackupManager

    override fun onCreate() {
        super.onCreate()
        instance = this

        database = Room.databaseBuilder(
            this,
            AppDatabase::class.java,
            AppDatabase.DATABASE_NAME
        )
            .addMigrations(AppDatabase.MIGRATION_6_7, AppDatabase.MIGRATION_7_8, AppDatabase.MIGRATION_8_9, AppDatabase.MIGRATION_9_10, AppDatabase.MIGRATION_10_11)
            // Never silently delete a user database.
            .addCallback(object : androidx.room.RoomDatabase.Callback() {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    super.onCreate(db)
                    db.execSQL("INSERT OR IGNORE INTO warehouses (id, name, createdAt) VALUES (1, 'انبار اصلی', 0)")
                }
            })
            .build()

        val gson = Gson()
        workflowRepository = WorkflowRepository(database.workflowDao())
        productRepository = ProductRepository(database.productDao())
        dailyStatRepository = DailyStatRepository(
            database.dailyStatDao(),
            database.statHistoryDao(),
            gson,
            database
        )
        settingsDataStore = SettingsDataStore(this)
        backupManager = BackupManager(this, database, gson)
    }

    companion object {
        lateinit var instance: MoghayeratApplication
            private set
    }
}
