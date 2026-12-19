package com.damdarangha.moghayerat.ui.screen.analytics

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.damdarangha.moghayerat.R
import com.damdarangha.moghayerat.util.JalaliDateConverter
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Native XLSX (OOXML inline strings, numeric cells), no formula execution or new dependencies. */
object PeriodExporter {
    private val headers = listOf("تاریخ شمسی", "تاریخ میلادی", "انبار / گردش کار", "محصول", "واحد", "مانده آغاز",
        "رسید", "برگشت", "بارگیری صبح", "بارگیری میان روز", "بارگیری شب", "هدایا", "ضایعات", "آزمایشگاه",
        "مورد انتظار", "شمارش پایان", "مغایرت اول", "مغایرت پایان", "مغایرت شب", "قفل اول", "قفل آخر")
    private fun values(r: PeriodRow): List<Any?> = with(r.stat) {
        listOf(jalaliDate, isoDate, r.scopeName, r.productName, r.unit, openingStockTotal,
            receiptTotal, returnsTotal, morningLoadingTotal, midDayLoadingTotal, nightLoadingTotal,
            giftsTotal, wasteTotal, laboratoryTotal, expectedClosingStockTotal, currentStockTotal,
            startVariance, endCumulativeVariance, nightShiftVariance, if (startFinalized) "نهایی" else "باز",
            if (endFinalized) "نهایی" else "باز")
    }
    private fun file(context: Context, ext: String): File {
        val dir = File(context.cacheDir, "shared").apply { check(isDirectory || mkdirs()) }
        return File(dir, "period_${UUID.randomUUID()}.$ext")
    }
    private fun xml(text: String): String = text.filter { it == '\n' || it == '\r' || it == '\t' || it >= ' ' }
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;")
    private fun col(n: Int): String {
        var i = n + 1
        val b = StringBuilder()
        while (i > 0) { i--; b.append(('A'.code + i % 26).toChar()); i /= 26 }
        return b.reverse().toString()
    }
    private fun sheet(rows: List<List<Any?>>, widths: List<Int>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetViews><sheetView workbookViewId="0" rightToLeft="1"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews><cols>""")
        widths.forEachIndexed { index, w -> append("""<col min="${index + 1}" max="${index + 1}" width="$w" customWidth="1"/>""") }
        append("</cols><sheetData>")
        rows.forEachIndexed { ri, row ->
            append("""<row r="${ri + 1}">""")
            row.forEachIndexed { ci, value ->
                val ref = col(ci) + (ri + 1)
                val style = if (ri == 0) 1 else if (ri % 2 == 0) 2 else 0
                when (value) {
                    null -> append("""<c r="$ref" s="$style"/>""")
                    is Number -> append("""<c r="$ref" s="$style"><v>$value</v></c>""")
                    else -> append("""<c r="$ref" s="$style" t="inlineStr"><is><t xml:space="preserve">${xml(value.toString())}</t></is></c>""")
                }
            }
            append("</row>")
        }
        append("</sheetData>")
        if (rows.size > 1) append("""<autoFilter ref="A1:${col(widths.size - 1)}${rows.size}"/>""")
        append("</worksheet>")
    }
    fun exportXlsx(context: Context, report: PeriodReport): File {
        val target = file(context, "xlsx")
        val s = report.summary
        val summaryRows = listOf<List<Any?>>(
            listOf("شاخص", "مقدار"), listOf("انبار / گردش کار", report.scopeName),
            listOf("شروع", report.range.start.toString()), listOf("پایان", report.range.end.toString()),
            listOf("رکورد", s.rows), listOf("شمارش پایان ثبت‌شده", s.complete), listOf("شمارش پایان خالی", s.missing),
            listOf("مطابق", s.matched), listOf("کسری", s.deficit), listOf("اضافه", s.surplus),
            listOf("درصد تطابق (از شمارش‌های ثبت‌شده)", if (s.complete == 0) null else s.accuracy * 100))
        try {
            ZipOutputStream(target.outputStream().buffered()).use { z ->
                fun entry(name: String, data: String) {
                    z.putNextEntry(ZipEntry(name)); z.write(data.toByteArray(Charsets.UTF_8)); z.closeEntry()
                }
                entry("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/><Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/></Types>""")
                entry("_rels/.rels", """<?xml version="1.0" encoding="UTF-8"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
                entry("xl/workbook.xml", """<?xml version="1.0" encoding="UTF-8"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="خلاصه" sheetId="1" r:id="rId1"/><sheet name="جزئیات" sheetId="2" r:id="rId2"/></sheets></workbook>""")
                entry("xl/_rels/workbook.xml.rels", """<?xml version="1.0" encoding="UTF-8"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/><Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>""")
                entry("xl/styles.xml", """<?xml version="1.0" encoding="UTF-8"?><styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><color rgb="FFFFFFFF"/><sz val="11"/><name val="Calibri"/></font></fonts><fills count="4"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FF163D67"/><bgColor indexed="64"/></patternFill></fill><fill><patternFill patternType="solid"><fgColor rgb="FFF0F5FA"/><bgColor indexed="64"/></patternFill></fill></fills><borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="3"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/><xf numFmtId="0" fontId="0" fillId="3" borderId="0" xfId="0" applyFill="1"/></cellXfs><cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles></styleSheet>""")
                entry("xl/worksheets/sheet1.xml", sheet(summaryRows, listOf(42, 30)))
                entry("xl/worksheets/sheet2.xml", sheet(listOf(headers) + report.rows.map(::values), headers.mapIndexed { i, _ -> if (i == 2 || i == 3) 34 else 18 }))
            }
            return target
        } catch (e: Exception) { target.delete(); throw e }
    }

    /** Paginated RTL PDF with explicit count units and missing values. */
    fun exportPdf(context: Context, report: PeriodReport): File {
        val target = file(context, "pdf")
        val doc = PdfDocument()
        val font = ResourcesCompat.getFont(context, R.font.vazirmatn_regular) ?: Typeface.DEFAULT
        val ink = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = font; textSize = 10f; color = Color.rgb(25, 40, 60) }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rows = report.rows.chunked(19).ifEmpty { listOf(emptyList<PeriodRow>()) }
        try {
            rows.forEachIndexed { index, pageRows ->
                val page = doc.startPage(PdfDocument.PageInfo.Builder(842, 595, index + 1).create())
                val canvas = page.canvas
                fun text(value: String, x: Float, y: Float, width: Int, size: Float = 10f, color: Int = Color.rgb(25,40,60)) {
                    ink.textSize = size; ink.color = color
                    val layout = StaticLayout.Builder.obtain(value, 0, value.length, ink, width)
                        .setTextDirection(TextDirectionHeuristics.RTL).setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setMaxLines(1).setEllipsize(android.text.TextUtils.TruncateAt.END).setIncludePad(false).build()
                    canvas.save(); canvas.translate(x, y); layout.draw(canvas); canvas.restore()
                }
                paint.color = Color.rgb(22,61,103); canvas.drawRect(20f,20f,822f,88f,paint)
                text("گزارش دوره‌ای مغایرت‌گیر", 34f, 27f, 774, 20f, Color.WHITE)
                text(report.scopeName + " | " + JalaliDateConverter.gregorianToJalaliString(report.range.start.toString()) + " تا " + JalaliDateConverter.gregorianToJalaliString(report.range.end.toString()),34f,57f,774,12f,Color.WHITE)
                val s = report.summary
                text("شمارش ثبت‌شده: ${s.complete}    مطابق: ${s.matched}    کسری: ${s.deficit}    اضافه: ${s.surplus}    بدون شمارش: ${s.missing}", 24f, 96f, 794, 12f)
                val widths = listOf(80, 155, 150, 60, 85, 85, 65, 65, 55)
                val titles = listOf("تاریخ", "انبار / گردش کار", "محصول", "واحد", "مورد انتظار", "شمارش", "اول", "پایان", "شب")
                fun line(items: List<String>, top: Float, header: Boolean, alt: Boolean) {
                    paint.color = if (header) Color.rgb(22,61,103) else if (alt) Color.rgb(235,242,248) else Color.WHITE
                    canvas.drawRect(20f, top, 822f, top + 21, paint)
                    var right = 822f
                    items.forEachIndexed { i, v ->
                        val w = widths[i]; right -= w
                        text(v, right + 3, top + 4, w - 6, 9.5f, if (header) Color.WHITE else Color.rgb(25,40,60))
                    }
                }
                line(titles, 119f, true, false)
                pageRows.forEachIndexed { i, r ->
                    val a = r.stat
                    line(listOf(a.jalaliDate, r.scopeName, r.productName, r.unit, a.expectedClosingStockTotal.toString(),
                        a.currentStockTotal?.toString() ?: "—", a.startVariance?.toString() ?: "—",
                        a.endCumulativeVariance?.toString() ?: "—", a.nightShiftVariance?.toString() ?: "—"), 140f + i * 21, false, i % 2 == 0)
                }
                text("مغایرت: منفی = کسری، مثبت = اضافه؛ خط تیره = ثبت نشده | صفحه ${index + 1} از ${rows.size}", 24f, 553f, 794, 10f)
                doc.finishPage(page)
            }
            target.outputStream().use { doc.writeTo(it) }
            return target
        } catch (e: Exception) { target.delete(); throw e } finally { doc.close() }
    }
}
