package com.damdarangha.moghayerat.data.backup

import android.content.Context
import android.net.Uri
import com.damdarangha.moghayerat.data.datastore.SettingsBackup
import com.damdarangha.moghayerat.data.datastore.SettingsDataStore
import com.damdarangha.moghayerat.data.db.entity.WarehouseEntity
import androidx.room.withTransaction
import com.damdarangha.moghayerat.data.db.AppDatabase
import com.damdarangha.moghayerat.data.db.entity.DailyStatEntity
import com.damdarangha.moghayerat.data.db.entity.ProductEntity
import com.damdarangha.moghayerat.data.db.entity.StatHistoryEntity
import com.damdarangha.moghayerat.data.db.entity.WorkflowEntity
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.util.UUID

/** Version 3 includes all Room tables and separately stored preferences. */
class BackupManager(private val context: Context, private val database: AppDatabase, private val gson: Gson) {
    private val backupDir: File by lazy { File(context.filesDir, "backups").apply { check(isDirectory || mkdirs()) } }
    private val maxBytes = 128L * 1024 * 1024
    private val settings = SettingsDataStore(context)
    private suspend fun snapshot() = BackupData(3, System.currentTimeMillis(),
        database.productDao().getAllProducts(), database.dailyStatDao().getAll(),
        database.workflowDao().getAll(), database.statHistoryDao().getAll(),
        database.warehouseDao().getAll(), settings.snapshot())

    private fun writeSnapshot(data: BackupData, prefix: String): File {
        val target = File(backupDir, "${prefix}_${data.createdAt}_${UUID.randomUUID()}.json")
        val temp = File.createTempFile("snapshot_", ".tmp", backupDir)
        try {
            FileOutputStream(temp).use { stream ->
                val writer = stream.writer(Charsets.UTF_8)
                gson.toJson(data, writer)
                writer.flush()
                stream.fd.sync()
            }
            check(temp.length() <= maxBytes) { "حجم پشتیبان بیش از حد مجاز است" }
            check(temp.renameTo(target)) { "ذخیره فایل پشتیبان ناموفق بود" }
            return target
        } finally { temp.delete() }
    }

    suspend fun createBackup(): File = withContext(Dispatchers.IO) {
        val data = database.withTransaction { snapshot() }
        writeSnapshot(data, "backup")
    }

    fun listBackups(): List<File> = backupDir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
        ?.sortedByDescending { it.lastModified() } ?: emptyList()

    private fun requireFields(o: JsonObject, strings: String, longs: String, ints: String, bools: String) {
        fun keys(s: String) = s.split(' ').filter { it.isNotEmpty() }
        for (k in keys(strings)) require(o.get(k)?.let { it.isJsonPrimitive && it.asJsonPrimitive.isString } == true) { "فیلد نامعتبر: $k" }
        for (k in keys(longs)) require(o.get(k)?.let { it.isJsonPrimitive && it.asJsonPrimitive.isNumber && it.asString.toLongOrNull() != null } == true) { "فیلد نامعتبر: $k" }
        for (k in keys(ints)) require(o.get(k)?.let { it.isJsonPrimitive && it.asJsonPrimitive.isNumber && it.asString.toIntOrNull() != null } == true) { "فیلد نامعتبر: $k" }
        for (k in keys(bools)) require(o.get(k)?.let { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean } == true) { "فیلد نامعتبر: $k" }
    }
    private fun readBackup(file: File): BackupData {
        require(file.isFile && file.length() in 1..maxBytes) { "فایل پشتیبان نامعتبر یا بیش از حد بزرگ است" }
        val root = file.reader(Charsets.UTF_8).use { JsonParser.parseReader(it).asJsonObject }
        requireFields(root, "", "createdAt", "version", "")
        val version = root.get("version").asInt
        require(version in 1..3) { "نسخه پشتیبان پشتیبانی نمی‌شود" }
        fun rows(key: String) = root.getAsJsonArray(key) ?: throw IllegalArgumentException("بخش $key موجود نیست")
        for (row in rows("products")) requireFields(row.asJsonObject, "name group packagingType", "id workflowId createdAt", "boxCapacity displayOrder", "isActive")
        for (row in rows("dailyStats")) {
            val o = row.asJsonObject
            requireFields(o, "isoDate jalaliDate notes", "id productId createdAt updatedAt",
                "openingStockTotal morningLoadingTotal receiptTotal returnsTotal giftsTotal wasteTotal laboratoryTotal midDayLoadingTotal nightLoadingTotal expectedMorningStockTotal expectedClosingStockTotal closingVariance" +
                    if (version >= 2) " dayReceiptTotal dayReturnsTotal dayGiftsTotal dayWasteTotal dayLaboratoryTotal dayMidDayLoadingTotal" else "", "isFinalized")
            for (key in listOf("actualMorningStockTotal", "currentStockTotal", "morningVariance", "startVariance", "endCumulativeVariance", "nightShiftVariance")) {
                val value = o.get(key) ?: continue
                if (!value.isJsonNull) requireFields(o, "", "", key, "")
            }
            LocalDate.parse(o.get("isoDate").asString)
            if (!o.has("startFinalized") && !o.has("endFinalized")) {
                val legacy = o.get("isFinalized").asBoolean
                val end = legacy && o.get("currentStockTotal")?.isJsonNull == false
                o.addProperty("startFinalized", legacy)
                o.addProperty("endFinalized", end)
                o.addProperty("isFinalized", legacy && end)
            } else {
                requireFields(o, "", "", "", "startFinalized endFinalized")
                require(o.get("isFinalized").asBoolean == (o.get("startFinalized").asBoolean && o.get("endFinalized").asBoolean))
            }
        }
        if (version >= 2) {
            for (row in rows("workflows")) {
                val o = row.asJsonObject
                requireFields(o, "name", "id createdAt", "displayOrder", "isActive")
                if (version < 3) o.addProperty("warehouseId", 1L)
                else requireFields(o, "", "warehouseId", "", "")
            }
            for (row in rows("history")) {
                val o = row.asJsonObject
                requireFields(o, "isoDate changeType note", "id statId productId changedAt", "", "")
                for (key in listOf("previousValue", "newValue")) {
                    val value = o.get(key) ?: continue
                    if (!value.isJsonNull) requireFields(o, key, "", "", "")
                }
            }
        } else {
            root.add("workflows", com.google.gson.JsonArray())
            root.add("history", com.google.gson.JsonArray())
        }
        if (version == 3) {
            for (row in rows("warehouses")) requireFields(row.asJsonObject, "name", "id createdAt", "", "")
            val prefs = root.getAsJsonObject("settings") ?: throw IllegalArgumentException("تنظیمات موجود نیست")
            requireFields(prefs, "theme", "", "", "autoSave carryOverConfirmed")
            com.damdarangha.moghayerat.data.datastore.ThemeMode.valueOf(prefs.get("theme").asString)
            prefs.get("lastStatDate")?.takeUnless { it.isJsonNull }?.let {
                requireFields(prefs, "lastStatDate", "", "", ""); LocalDate.parse(it.asString)
            }
        } else {
            root.add("warehouses", gson.toJsonTree(listOf(WarehouseEntity(1L, "انبار اصلی", 0L))))
        }
        val data = gson.fromJson(root, BackupData::class.java)
        require(data.warehouses.any { it.id == 1L })
        require(data.warehouses.all { it.id > 0 && it.name.isNotBlank() })
        require(data.warehouses.map { it.id }.toSet().size == data.warehouses.size)
        require(data.warehouses.map { it.name }.toSet().size == data.warehouses.size)
        val warehouseIds = data.warehouses.map { it.id }.toSet()
        require(data.workflows.all { it.warehouseId in warehouseIds })
        fun unique(ids: List<Long>) = ids.all { it > 0 } && ids.toSet().size == ids.size
        require(unique(data.products.map { it.id }) && unique(data.dailyStats.map { it.id }) &&
            unique(data.workflows.map { it.id }) && unique(data.history.map { it.id })) { "شناسه تکراری یا نامعتبر" }
        require(data.products.map { it.workflowId to it.name }.toSet().size == data.products.size)
        require(data.dailyStats.map { it.productId to it.isoDate }.toSet().size == data.dailyStats.size)
        require(data.workflows.map { it.warehouseId to it.name }.toSet().size == data.workflows.size)
        data.products.forEach { require(it.boxCapacity > 0); it.toDomain() }
        val productIds = data.products.map { it.id }.toSet()
        require(data.dailyStats.all { it.productId in productIds }) { "محصول مرجع آمار موجود نیست" }
        if (version >= 2) {
            val workflowIds = data.workflows.map { it.id }.toSet()
            require(data.products.all { it.workflowId in workflowIds }) { "گردش کار مرجع موجود نیست" }
        }
        return data
    }

    suspend fun restoreBackup(backupFile: File, confirm: Boolean): RestoreResult = withContext(Dispatchers.IO) {
        if (!confirm) return@withContext RestoreResult(false, "بازیابی لغو شد")
        try {
            val data = readBackup(backupFile)
            database.withTransaction {
                val before = snapshot()
                writeSnapshot(before, "pre_restore")
                if (data.version >= 2) {
                    database.statHistoryDao().deleteAll()
                    database.dailyStatDao().deleteAll()
                    database.productDao().deleteAll()
                    database.workflowDao().deleteAll()
                    database.warehouseDao().deleteAll()
                    for (warehouse in data.warehouses) database.warehouseDao().insert(warehouse)
                    for (workflow in data.workflows) check(database.workflowDao().insert(workflow) != -1L)
                    for (product in data.products) check(database.productDao().insert(product) != -1L)
                    for (stat in data.dailyStats) check(database.dailyStatDao().insert(stat) != -1L)
                    for (entry in data.history) check(database.statHistoryDao().insert(entry) != -1L)
                } else {
                    val knownWorkflows = before.workflows.map { it.id }.toSet()
                    val oldProducts = before.products.associateBy { it.id }
                    val oldStats = before.dailyStats.associateBy { it.id }
                    val statKeys = before.dailyStats.associateBy { it.productId to it.isoDate }
                    for (product in data.products) {
                        require(product.workflowId in knownWorkflows) { "گردش کار پشتیبان قدیمی موجود نیست" }
                        val existing = oldProducts[product.id]
                        if (existing == null) check(database.productDao().insert(product) != -1L) { "تداخل محصول" }
                        else require(existing == product) { "تداخل محصول؛ داده فعلی حفظ شد" }
                    }
                    for (stat in data.dailyStats) {
                        val existing = oldStats[stat.id]
                        val byKey = statKeys[stat.productId to stat.isoDate]
                        if (existing == null && byKey == null) check(database.dailyStatDao().insert(stat) != -1L)
                        else require(existing == stat && byKey == stat) { "تداخل آمار؛ داده فعلی حفظ شد" }
                    }
                }
            }
            if (data.version == 3) {
                try {
                    settings.restore(checkNotNull(data.settings))
                    RestoreResult(true, "پایگاه داده و تنظیمات بازیابی شدند.")
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) { RestoreResult(true, "پایگاه داده بازیابی شد، اما تنظیمات بازیابی نشدند. پشتیبان اضطراری محفوظ است: ${e.message}") }
            } else RestoreResult(true, if (data.version == 2) "بازیابی پایگاه داده انجام شد؛ تنظیمات دستگاه تغییر نکرد." else "ورود افزایشی پشتیبان قدیمی انجام شد؛ اطلاعات فعلی حذف نشد.")
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { RestoreResult(false, "بازیابی ناموفق؛ اطلاعات قبلی حفظ شد: ${e.message}") }
    }
    suspend fun importBackup(uri: Uri): File = withContext(Dispatchers.IO) {
        val temp = File.createTempFile("import_", ".tmp", backupDir)
        try {
            val input = context.contentResolver.openInputStream(uri) ?: throw IllegalArgumentException("فایل قابل خواندن نیست")
            input.use { source ->
                FileOutputStream(temp).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var size = 0L
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        size += count
                        require(size <= maxBytes) { "حجم پشتیبان بیش از حد مجاز است" }
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                }
            }
            readBackup(temp) // Validate before making it available for explicit restore.
            val target = File(backupDir, "import_${UUID.randomUUID()}.json")
            check(temp.renameTo(target))
            target
        } finally { temp.delete() }
    }
    fun deleteBackup(file: File): Boolean = file.canonicalFile.parentFile == backupDir.canonicalFile && file.delete()
}
data class BackupData(val version: Int, val createdAt: Long, val products: List<ProductEntity>,
    val dailyStats: List<DailyStatEntity>, val workflows: List<WorkflowEntity> = emptyList(),
    val history: List<StatHistoryEntity> = emptyList(),
    val warehouses: List<WarehouseEntity> = emptyList(), val settings: SettingsBackup? = null)
data class RestoreResult(val success: Boolean, val message: String)
