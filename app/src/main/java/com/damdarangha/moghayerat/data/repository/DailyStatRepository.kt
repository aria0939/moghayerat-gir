package com.damdarangha.moghayerat.data.repository

import androidx.room.withTransaction
import com.damdarangha.moghayerat.data.db.AppDatabase
import com.damdarangha.moghayerat.domain.calculation.ClosingVarianceMath
import com.damdarangha.moghayerat.data.db.dao.DailyStatDao
import com.damdarangha.moghayerat.data.db.dao.StatHistoryDao
import com.damdarangha.moghayerat.data.db.entity.DailyStatEntity
import com.damdarangha.moghayerat.data.db.entity.StatHistoryEntity
import com.damdarangha.moghayerat.domain.calculation.VarianceCalculator
import com.damdarangha.moghayerat.domain.model.BoxAndUnits
import com.damdarangha.moghayerat.domain.model.DailyStatInput
import com.damdarangha.moghayerat.domain.model.Product
import com.damdarangha.moghayerat.domain.model.VarianceResult
import com.damdarangha.moghayerat.util.JalaliDateConverter
import com.google.gson.Gson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/**
 * Repository برای آمار روزانه.
 *
 * مسئولیت‌ها:
 * - ذخیره و بازیابی آمار روزانه
 * - محاسبه مغایرت با استفاده از VarianceCalculator
 * - مدیریت وضعیت پیش‌نویس و نهایی
 * - انتقال مانده پایان روز به روز بعد
 * - ردیابی تغییرات در تاریخچه
 */
class DailyStatRepository(
    private val dailyStatDao: DailyStatDao,
    private val statHistoryDao: StatHistoryDao,
    private val gson: Gson,
    private val database: AppDatabase
) {

    suspend fun getStat(productId: Long, isoDate: String): DailyStatEntity? =
        dailyStatDao.getStat(productId, isoDate)

    fun observeStat(productId: Long, isoDate: String): Flow<DailyStatEntity?> =
        dailyStatDao.observeStat(productId, isoDate)

    fun observeStatsForDate(isoDate: String): Flow<List<DailyStatEntity>> =
        dailyStatDao.observeStatsForDate(isoDate)

    suspend fun getStatsForDate(isoDate: String): List<DailyStatEntity> =
        dailyStatDao.getStatsForDate(isoDate)

    fun observeStatsForDateRange(startDate: String, endDate: String): Flow<List<DailyStatEntity>> =
        dailyStatDao.observeStatsForDateRange(startDate, endDate)

    fun observeProductHistory(productId: Long): Flow<List<DailyStatEntity>> =
        dailyStatDao.observeProductHistory(productId)

    fun observeZeroVarianceStats(isoDate: String): Flow<List<DailyStatEntity>> =
        dailyStatDao.observeZeroVarianceStats(isoDate)

    fun observeDeficitStats(isoDate: String): Flow<List<DailyStatEntity>> =
        dailyStatDao.observeDeficitStats(isoDate)

    fun observeSurplusStats(isoDate: String): Flow<List<DailyStatEntity>> =
        dailyStatDao.observeSurplusStats(isoDate)

    suspend fun countStatsForDate(isoDate: String): Int =
        dailyStatDao.countStatsForDate(isoDate)

    suspend fun countVarianceStatsForDate(isoDate: String): Int =
        dailyStatDao.countVarianceStatsForDate(isoDate)

    /**
     * دریافت «تاریخ فعال» — تاریخی که باید آمارها روی آن کار شوند.
     *
     * منطق:
     * ۱. اگر آمار غیر نهایی‌شده‌ای وجود دارد، تاریخ آخرین غیر نهایی‌شده برگردانده می‌شود.
     *    این برای وقتی است که شیفت از نیمه‌شب عبور کرده ولی هنوز «آخر کار» ثبت نشده.
     * ۲. در غیر این صورت، امروز برگردانده می‌شود.
     */
    suspend fun getActiveDate(): String {
        val unfinalized = dailyStatDao.getLatestUnfinalizedDate()
        return eligibleActiveDate(unfinalized)
    }

    /**
     * دریافت آخرین تاریخ آمار برای محصول خاص.
     */
    suspend fun getLatestStatDateForProduct(productId: Long): String? =
        dailyStatDao.getLatestStatDateForProduct(productId)

    /**
     * دریافت آخرین آمار غیر نهایی‌شده برای محصول خاص.
     */
    suspend fun getLatestUnfinalizedStatForProduct(productId: Long): DailyStatEntity? =
        dailyStatDao.getLatestUnfinalizedStatForProduct(productId)

    /**
     * دریافت «تاریخ فعال» برای محصول خاص.
     * اگر محصول آمار غیر نهایی‌شده دارد، تاریخ آن برگردانده می‌شود.
     * در غیر این صورت، امروز.
     */
    suspend fun getActiveDateForProduct(productId: Long): String {
        val unfinalized = dailyStatDao.getLatestUnfinalizedStatForProduct(productId)
        return eligibleActiveDate(unfinalized?.isoDate)
    }

    /**
     * دریافت آخرین آمار قبل از تاریخ مشخص (برای انتقال مانده).
     */
    private fun eligibleActiveDate(candidate: String?): String {
        val today = LocalDate.parse(JalaliDateConverter.todayIso())
        val date = candidate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        return if (date != null && date >= today.minusDays(1) && date <= today) date.toString() else today.toString()
    }

    suspend fun getLatestStatBeforeDate(productId: Long, referenceDate: String): DailyStatEntity? =
        dailyStatDao.getLatestStatBeforeDate(productId, referenceDate)

    /**
     * ذخیره آمار روزانه.
     * اگر آمار از قبل وجود داشته باشد، آن را به‌روزرسانی می‌کند.
     * تاریخچه تغییرات نیز ذخیره می‌شود.
     *
     * این متد یک ذخیره کامل است و همه فیلدها را بازنویسی می‌کند.
     * برای ذخیره مرحله‌ای (فقط اول کار یا فقط آخر کار) از [saveStartStage] یا [saveEndStage] استفاده کنید.
     */
    suspend fun saveStat(
        input: DailyStatInput,
        product: Product,
        isFinalized: Boolean = false
    ): Long = database.withTransaction {
        val result = VarianceCalculator.calculate(input, product)
        val jalaliDate = JalaliDateConverter.gregorianToJalaliString(input.isoDate)
        val now = System.currentTimeMillis()

        val existing = dailyStatDao.getStat(input.productId, input.isoDate)
        check(existing?.startFinalized != true && existing?.endFinalized != true) { "ابتدا قفل آمار را باز کنید" }
        val entity = DailyStatEntity(
            id = existing?.id ?: 0L,
            productId = input.productId,
            isoDate = input.isoDate,
            jalaliDate = jalaliDate,
            openingStockTotal = result.openingStockTotal,
            morningLoadingTotal = result.morningLoadingTotal,
            actualMorningStockTotal = result.actualMorningStockTotal,
            receiptTotal = result.receiptTotal,
            returnsTotal = result.returnsTotal,
            giftsTotal = result.giftsTotal,
            wasteTotal = result.wasteTotal,
            laboratoryTotal = result.laboratoryTotal,
            midDayLoadingTotal = result.midDayLoadingTotal,
            // در حالت FULL، مقادیر day* از existing حفظ می‌شوند (یا ۰ اگر رکورد جدید)
            dayReceiptTotal = existing?.dayReceiptTotal ?: 0,
            dayReturnsTotal = existing?.dayReturnsTotal ?: 0,
            dayGiftsTotal = existing?.dayGiftsTotal ?: 0,
            dayWasteTotal = existing?.dayWasteTotal ?: 0,
            dayLaboratoryTotal = existing?.dayLaboratoryTotal ?: 0,
            dayMidDayLoadingTotal = existing?.dayMidDayLoadingTotal ?: 0,
            nightLoadingTotal = result.nightLoadingTotal,
            currentStockTotal = result.currentStockTotal,
            expectedMorningStockTotal = result.expectedMorningStockTotal,
            morningVariance = result.morningVariance,
            expectedClosingStockTotal = result.expectedClosingStockTotal,
            closingVariance = result.closingVariance,
            startVariance = result.startVariance,
            endCumulativeVariance = result.endCumulativeVariance,
            nightShiftVariance = result.nightShiftVariance,
            isFinalized = isFinalized,
            startFinalized = isFinalized,
            endFinalized = isFinalized,
            notes = input.notes,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )

        val id = if (existing != null) {
            dailyStatDao.update(entity)
            // ثبت در تاریخچه
            statHistoryDao.insert(
                StatHistoryEntity(
                    statId = existing.id,
                    productId = input.productId,
                    isoDate = input.isoDate,
                    changeType = "UPDATE",
                    previousValue = gson.toJson(existing),
                    newValue = gson.toJson(entity),
                    note = "به‌روزرسانی آمار"
                )
            )
            existing.id
        } else {
            val newId = dailyStatDao.insert(entity)
            statHistoryDao.insert(
                StatHistoryEntity(
                    statId = newId,
                    productId = input.productId,
                    isoDate = input.isoDate,
                    changeType = "CREATE",
                    previousValue = null,
                    newValue = gson.toJson(entity.copy(id = newId)),
                    note = "ایجاد آمار جدید"
                )
            )
            newId
        }

        id
    }

    /**
     * ذخیره مرحله اول کار (START).
     *
     * فقط فیلدهای مربوط به اول کار را به‌روزرسانی می‌کند و فیلدهای آخر کار را دست نمی‌زند.
     * فیلدهای اول کار:
     * - openingStock (مانده شب گذشته)
     * - morningLoading (بارگیری صبح)
     * - actualMorningStock (شمارش واقعی اول کار)
     * - startVariance (مغایرت اول کار)
     *
     * اگر آمار قبلی برای آخر کار ثبت شده باشد، آن داده‌ها حفظ می‌شوند و
     * nightShiftVariance بر اساس startVariance جدید و endCumulativeVariance قدیمی محاسبه می‌شود.
     *
     * @param input ورودی آمار - فقط فیلدهای اول کار استفاده می‌شوند
     * @param product محصول موردنظر
     * @param isFinalized آیا این مرحله نهایی شود
     * @return شناسه آمار ذخیره‌شده
     */
    suspend fun saveStartStage(
        input: DailyStatInput,
        product: Product,
        isFinalized: Boolean = false
    ): Long = database.withTransaction {
        val now = System.currentTimeMillis()
        val existing = dailyStatDao.getStat(input.productId, input.isoDate)
        check(existing?.startFinalized != true) { "اول کار نهایی شده است" }
        if (isFinalized) require(input.actualMorningStock != null) { "شمارش اول کار را ثبت کنید" }
        val jalaliDate = JalaliDateConverter.gregorianToJalaliString(input.isoDate)

        // محاسبه کامل برای استخراج مقادیر اول کار و عملیات روزانه روز
        val fullResult = VarianceCalculator.calculate(input.copy(nightLoading = BoxAndUnits.ZERO, currentStock = null), product)

        // حفظ داده‌های آخر کار از رکورد موجود (در صورت وجود)
        val currentStockTotal: Int? = existing?.currentStockTotal
        val nightLoadingTotal: Int = existing?.nightLoadingTotal ?: 0

        // عملیات روزانه روز — این مقادیر از input می‌آیند (در START وارد شده‌اند)
        val dayReceiptTotal: Int = fullResult.receiptTotal
        val dayReturnsTotal: Int = fullResult.returnsTotal
        val dayGiftsTotal: Int = fullResult.giftsTotal
        val dayWasteTotal: Int = fullResult.wasteTotal
        val dayLaboratoryTotal: Int = fullResult.laboratoryTotal
        val dayMidDayLoadingTotal: Int = fullResult.midDayLoadingTotal

        // محاسبه مقادیر شب از رکورد موجود
        // شب = کل - روز (اگر رکورد موجود باشد)
        val nightReceipt: Int = (existing?.receiptTotal ?: 0) - (existing?.dayReceiptTotal ?: 0)
        val nightReturns: Int = (existing?.returnsTotal ?: 0) - (existing?.dayReturnsTotal ?: 0)
        val nightGifts: Int = (existing?.giftsTotal ?: 0) - (existing?.dayGiftsTotal ?: 0)
        val nightWaste: Int = (existing?.wasteTotal ?: 0) - (existing?.dayWasteTotal ?: 0)
        val nightLaboratory: Int = (existing?.laboratoryTotal ?: 0) - (existing?.dayLaboratoryTotal ?: 0)
        val nightMidDay: Int = (existing?.midDayLoadingTotal ?: 0) - (existing?.dayMidDayLoadingTotal ?: 0)

        // کل = روز + شب
        val totalReceipt = ClosingVarianceMath.checked(dayReceiptTotal.toLong() + nightReceipt)
        val totalReturns = ClosingVarianceMath.checked(dayReturnsTotal.toLong() + nightReturns)
        val totalGifts = ClosingVarianceMath.checked(dayGiftsTotal.toLong() + nightGifts)
        val totalWaste = ClosingVarianceMath.checked(dayWasteTotal.toLong() + nightWaste)
        val totalLaboratory = ClosingVarianceMath.checked(dayLaboratoryTotal.toLong() + nightLaboratory)
        val totalMidDay = ClosingVarianceMath.checked(dayMidDayLoadingTotal.toLong() + nightMidDay)

        // محاسبه expectedClosingStock با کل (روز + شب)
        val expectedClosingStockTotal = ClosingVarianceMath.expected(
            fullResult.openingStockTotal, totalReceipt, totalReturns, fullResult.morningLoadingTotal,
            totalMidDay, nightLoadingTotal, totalGifts, totalWaste, totalLaboratory)
        val closing = ClosingVarianceMath.variances(expectedClosingStockTotal, currentStockTotal, fullResult.startVariance)
        val closingVariance = closing.legacy
        val endCumulativeVariance = closing.cumulative
        val nightShiftVariance = closing.shift

        val entity = DailyStatEntity(
            id = existing?.id ?: 0L,
            productId = input.productId,
            isoDate = input.isoDate,
            jalaliDate = jalaliDate,
            openingStockTotal = fullResult.openingStockTotal,
            morningLoadingTotal = fullResult.morningLoadingTotal,
            actualMorningStockTotal = fullResult.actualMorningStockTotal,
            // کل = روز + شب
            receiptTotal = totalReceipt,
            returnsTotal = totalReturns,
            giftsTotal = totalGifts,
            wasteTotal = totalWaste,
            laboratoryTotal = totalLaboratory,
            midDayLoadingTotal = totalMidDay,
            // فقط روز (از input)
            dayReceiptTotal = dayReceiptTotal,
            dayReturnsTotal = dayReturnsTotal,
            dayGiftsTotal = dayGiftsTotal,
            dayWasteTotal = dayWasteTotal,
            dayLaboratoryTotal = dayLaboratoryTotal,
            dayMidDayLoadingTotal = dayMidDayLoadingTotal,
            nightLoadingTotal = nightLoadingTotal,
            currentStockTotal = currentStockTotal,
            expectedMorningStockTotal = fullResult.expectedMorningStockTotal,
            morningVariance = fullResult.morningVariance,
            expectedClosingStockTotal = expectedClosingStockTotal,
            closingVariance = closingVariance,
            startVariance = fullResult.startVariance,
            endCumulativeVariance = endCumulativeVariance,
            nightShiftVariance = nightShiftVariance,
            isFinalized = isFinalized && existing?.endFinalized == true,
            startFinalized = isFinalized,
            endFinalized = existing?.endFinalized ?: false,
            notes = input.notes.ifEmpty { existing?.notes ?: "" },
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )

        persistEntity(entity, existing, "SAVE_START_STAGE")
    }

    /**
     * ذخیره مرحله آخر کار (END).
     *
     * فقط فیلدهای مربوط به آخر کار را به‌روزرسانی می‌کند و فیلدهای اول کار را دست نمی‌زند.
     * فیلدهای آخر کار:
     * - receipt, returns, gifts, waste, laboratory, midDayLoading (عملیات روزانه)
     * - nightLoading (بارگیری شب)
     * - currentStock (مانده واقعی آخر کار)
     * - endCumulativeVariance (مغایرت تجمعی آخر کار)
     * - nightShiftVariance (مغایرت شیفت شب)
     *
     * اگر آمار قبلی برای اول کار ثبت شده باشد، آن داده‌ها حفظ می‌شوند.
     *
     * @param input ورودی آمار - فقط فیلدهای آخر کار استفاده می‌شوند
     * @param product محصول موردنظر
     * @param isFinalized آیا این مرحله نهایی شود
     * @return شناسه آمار ذخیره‌شده
     */
    suspend fun saveEndStage(
        input: DailyStatInput,
        product: Product,
        isFinalized: Boolean = false
    ): Long = database.withTransaction {
        val now = System.currentTimeMillis()
        val existing = dailyStatDao.getStat(input.productId, input.isoDate)
        check(existing?.endFinalized != true) { "آخر کار نهایی شده است" }
        if (isFinalized) require(input.currentStock != null) { "شمارش آخر کار را ثبت کنید" }
        val jalaliDate = JalaliDateConverter.gregorianToJalaliString(input.isoDate)

        // محاسبه کامل برای استخراج مقادیر شب (از input)
        val fullResult = VarianceCalculator.calculate(input, product)

        // حفظ داده‌های اول کار از رکورد موجود
        val openingStockTotal: Int = existing?.openingStockTotal ?: fullResult.openingStockTotal
        val morningLoadingTotal: Int = existing?.morningLoadingTotal ?: fullResult.morningLoadingTotal
        val actualMorningStockTotal: Int? = existing?.actualMorningStockTotal
        val startVariance: Int? = existing?.startVariance
        val expectedMorningStockTotal: Int = existing?.expectedMorningStockTotal
            ?: ClosingVarianceMath.checked(openingStockTotal.toLong() - morningLoadingTotal)
        val morningVariance: Int? = existing?.morningVariance

        // حفظ مقادیر روز از رکورد موجود
        val dayReceiptTotal: Int = existing?.dayReceiptTotal ?: 0
        val dayReturnsTotal: Int = existing?.dayReturnsTotal ?: 0
        val dayGiftsTotal: Int = existing?.dayGiftsTotal ?: 0
        val dayWasteTotal: Int = existing?.dayWasteTotal ?: 0
        val dayLaboratoryTotal: Int = existing?.dayLaboratoryTotal ?: 0
        val dayMidDayLoadingTotal: Int = existing?.dayMidDayLoadingTotal ?: 0

        // مقادیر شب از input (این مقادیر در فرم آخر کار وارد شده‌اند)
        val nightReceipt: Int = fullResult.receiptTotal
        val nightReturns: Int = fullResult.returnsTotal
        val nightGifts: Int = fullResult.giftsTotal
        val nightWaste: Int = fullResult.wasteTotal
        val nightLaboratory: Int = fullResult.laboratoryTotal
        val nightMidDay: Int = fullResult.midDayLoadingTotal

        // کل = روز + شب
        val totalReceipt = ClosingVarianceMath.checked(dayReceiptTotal.toLong() + nightReceipt)
        val totalReturns = ClosingVarianceMath.checked(dayReturnsTotal.toLong() + nightReturns)
        val totalGifts = ClosingVarianceMath.checked(dayGiftsTotal.toLong() + nightGifts)
        val totalWaste = ClosingVarianceMath.checked(dayWasteTotal.toLong() + nightWaste)
        val totalLaboratory = ClosingVarianceMath.checked(dayLaboratoryTotal.toLong() + nightLaboratory)
        val totalMidDay = ClosingVarianceMath.checked(dayMidDayLoadingTotal.toLong() + nightMidDay)

        // محاسبه expectedClosingStock با کل (روز + شب)
        val expectedClosingStockTotal = ClosingVarianceMath.expected(
            openingStockTotal, totalReceipt, totalReturns, morningLoadingTotal,
            totalMidDay, fullResult.nightLoadingTotal, totalGifts, totalWaste, totalLaboratory)
        val currentStockTotal = fullResult.currentStockTotal
        val closing = ClosingVarianceMath.variances(expectedClosingStockTotal, currentStockTotal, startVariance)
        val closingVariance = closing.legacy
        val endCumulativeVariance = closing.cumulative
        val nightShiftVariance = closing.shift

        val entity = DailyStatEntity(
            id = existing?.id ?: 0L,
            productId = input.productId,
            isoDate = input.isoDate,
            jalaliDate = jalaliDate,
            openingStockTotal = openingStockTotal,
            morningLoadingTotal = morningLoadingTotal,
            actualMorningStockTotal = actualMorningStockTotal,
            // کل = روز + شب
            receiptTotal = totalReceipt,
            returnsTotal = totalReturns,
            giftsTotal = totalGifts,
            wasteTotal = totalWaste,
            laboratoryTotal = totalLaboratory,
            midDayLoadingTotal = totalMidDay,
            // فقط روز (حفظ از رکورد موجود)
            dayReceiptTotal = dayReceiptTotal,
            dayReturnsTotal = dayReturnsTotal,
            dayGiftsTotal = dayGiftsTotal,
            dayWasteTotal = dayWasteTotal,
            dayLaboratoryTotal = dayLaboratoryTotal,
            dayMidDayLoadingTotal = dayMidDayLoadingTotal,
            nightLoadingTotal = fullResult.nightLoadingTotal,
            currentStockTotal = currentStockTotal,
            expectedMorningStockTotal = expectedMorningStockTotal,
            morningVariance = morningVariance,
            expectedClosingStockTotal = expectedClosingStockTotal,
            closingVariance = closingVariance,
            startVariance = startVariance,
            endCumulativeVariance = endCumulativeVariance,
            nightShiftVariance = nightShiftVariance,
            isFinalized = isFinalized && existing?.startFinalized == true,
            startFinalized = existing?.startFinalized ?: false,
            endFinalized = isFinalized,
            notes = input.notes.ifEmpty { existing?.notes ?: "" },
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )

        persistEntity(entity, existing, "SAVE_END_STAGE")
    }

    /**
     * متد کمکی برای ذخیره موجودیت و ثبت در تاریخچه.
     */
    suspend fun saveFullStages(day: DailyStatInput, night: DailyStatInput, product: Product, isFinalized: Boolean): Long = database.withTransaction {
        require(day.productId == night.productId && day.isoDate == night.isoDate)
        saveStartStage(day, product, isFinalized)
        saveEndStage(night, product, isFinalized)
    }

    private suspend fun persistEntity(
        entity: DailyStatEntity,
        existing: DailyStatEntity?,
        changeType: String
    ): Long {
        return if (existing != null) {
            if (entity.copy(updatedAt = existing.updatedAt) == existing) return existing.id
            dailyStatDao.update(entity)
            statHistoryDao.insert(
                StatHistoryEntity(
                    statId = existing.id,
                    productId = entity.productId,
                    isoDate = entity.isoDate,
                    changeType = changeType,
                    previousValue = gson.toJson(existing),
                    newValue = gson.toJson(entity),
                    note = when (changeType) {
                        "SAVE_START_STAGE" -> "ذخیره مرحله اول کار"
                        "SAVE_END_STAGE" -> "ذخیره مرحله آخر کار"
                        else -> "به‌روزرسانی آمار"
                    }
                )
            )
            existing.id
        } else {
            val newId = dailyStatDao.insert(entity)
            statHistoryDao.insert(
                StatHistoryEntity(
                    statId = newId,
                    productId = entity.productId,
                    isoDate = entity.isoDate,
                    changeType = "CREATE",
                    previousValue = null,
                    newValue = gson.toJson(entity.copy(id = newId)),
                    note = when (changeType) {
                        "SAVE_START_STAGE" -> "ایجاد با مرحله اول کار"
                        "SAVE_END_STAGE" -> "ایجاد با مرحله آخر کار"
                        else -> "ایجاد آمار جدید"
                    }
                )
            )
            newId
        }
    }

    /**
     * نهایی کردن آمار.
     */
    suspend fun finalizeStat(id: Long) = database.withTransaction {
        val old = dailyStatDao.getById(id) ?: return@withTransaction
        require(old.actualMorningStockTotal != null && old.currentStockTotal != null) { "هر دو شمارش را ثبت کنید" }
        persistEntity(old.copy(startFinalized = true, endFinalized = true, isFinalized = true, updatedAt = System.currentTimeMillis()), old, "FINALIZE")
        Unit
    }

    /**
     * لغو نهایی‌سازی آمار.
     */
    suspend fun unfinalizeStat(id: Long, stage: String = "FULL") = database.withTransaction {
        val old = dailyStatDao.getById(id) ?: return@withTransaction
        val start = old.startFinalized && stage == "END"
        val end = old.endFinalized && stage == "START"
        persistEntity(old.copy(startFinalized = start, endFinalized = end, isFinalized = start && end, updatedAt = System.currentTimeMillis()), old, "UNFINALIZE_" + stage)
        Unit
    }

    /**
     * حذف آمار.
     */
    suspend fun deleteStat(id: Long) = database.withTransaction {
        val old = dailyStatDao.getById(id) ?: return@withTransaction
        statHistoryDao.insert(StatHistoryEntity(statId = id, productId = old.productId, isoDate = old.isoDate,
            changeType = "DELETE", previousValue = gson.toJson(old), newValue = null, note = "حذف آمار"))
        dailyStatDao.delete(id)
    }

    /**
     * دریافت مانده پایان روز قبل برای استفاده به‌عنوان مانده شب گذشته روز جاری.
     * اگر آمار روز قبل وجود نداشت یا شمارش آخر کار ثبت نشده بود، null برمی‌گرداند.
     */
    suspend fun getCarryOverStock(productId: Long, currentIsoDate: String): BoxAndUnits? {
        val previousStat = dailyStatDao.getPreviousDayStat(productId, currentIsoDate) ?: return null
        // اگر آخر کار ثبت نشده باشد، مانده قابل اتکایی هم نداریم
        val previousTotal = previousStat.currentStockTotal ?: return null
        return BoxAndUnits(boxes = previousTotal, units = 0)
    }

    /**
     * دریافت مانده پایان روز قبل به‌صورت تعداد کل واحد.
     */
    suspend fun getPreviousClosingStockTotal(productId: Long, currentIsoDate: String): Int? {
        return dailyStatDao.getPreviousDayStat(productId, currentIsoDate)?.currentStockTotal
    }
}
