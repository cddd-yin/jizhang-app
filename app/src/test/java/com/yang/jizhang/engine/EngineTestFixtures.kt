package com.yang.jizhang.engine

import com.yang.jizhang.data.TxDao
import com.yang.jizhang.data.TxEntity
import kotlinx.coroutines.flow.Flow
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal const val EVENT_TIME = 1_800_000_000_000L

internal fun testBill(
    merchant: String = "南城小店", channel: String = "微信", cents: Long = 1880L,
    income: Boolean = false, review: Boolean = false,
) = BillParser.Bill(cents, income, merchant, channel, 0.95f, review, null,
    "$channel|$income|$cents|$merchant", "通知摘要")

internal fun testTransaction(
    merchant: String = "南城小店", channel: String = "微信", time: Long = EVENT_TIME,
    cents: Long = 1880L, income: Boolean = false, id: Long = 1L,
) = TxEntity(id, cents, income, "其他", merchant, channel, time, "test-$id")

/** 只实现被测去重器需要的读取；意外读写立即失败，避免 fake 掩盖依赖变化。 */
internal class RecordingTxDao(private val records: List<TxEntity> = emptyList()) : TxDao {
    val queries = mutableListOf<Pair<Long, Long>>()
    override suspend fun getByTimeRangeOnce(start: Long, end: Long): List<TxEntity> {
        queries += start to end
        return records.filter { it.time in start..end }
    }
    override suspend fun insertIgnore(tx: TxEntity): Long = error("Unexpected insert")
    override suspend fun update(tx: TxEntity): Unit = error("Unexpected update")
    override suspend fun archive(id: Long, stamp: Long): Int = error("Unexpected archive")
    override suspend fun restoreArchived(id: Long, stamp: Long): Int = error("Unexpected restore")
    override suspend fun deleteArchived(id: Long, stamp: Long): Int = error("Unexpected delete")
    override fun watchArchived(): Flow<List<TxEntity>> = error("Unexpected flow")
    override fun watchRange(start: Long, end: Long): Flow<List<TxEntity>> = error("Unexpected flow")
    override suspend fun findByDedupeKey(key: String): TxEntity? = error("Unexpected key lookup")
    override fun watchSince(start: Long): Flow<List<TxEntity>> = error("Unexpected flow")
    override fun watchRecent(limit: Int): Flow<List<TxEntity>> = error("Unexpected flow")
    override suspend fun getAllOnce(): List<TxEntity> = error("Unexpected full scan")
    override suspend fun latest(): TxEntity? = error("Unexpected latest")
    override suspend fun count(): Int = error("Unexpected count")
}

internal object SheetFixtures {
    fun delimited(rows: List<List<String>>, delimiter: Char = ','): String = rows.joinToString("\r\n") { row ->
        row.joinToString(delimiter.toString()) { value ->
            if (value.any { it == delimiter || it in "\"\r\n" }) "\"${value.replace("\"", "\"\"")}\"" else value
        }
    }

    fun zip(files: Map<String, ByteArray>): ByteArray = ByteArrayOutputStream().use { output ->
        ZipOutputStream(output).use { zip ->
            files.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        output.toByteArray()
    }

    fun xml(value: String): String = value.replace("&", "&amp;").replace("<", "&lt;")
        .replace(">", "&gt;").replace("\"", "&quot;")

    fun column(index: Int): String {
        var number = index + 1
        var result = ""
        while (number > 0) {
            number--
            result = ('A'.code + number % 26).toChar() + result
            number /= 26
        }
        return result
    }

    fun sheet(rows: List<List<String>>): String = worksheet(rows.mapIndexed { index, cells ->
        "<row r=\"${index + 1}\">" + cells.mapIndexed { col, value ->
            "<c r=\"${column(col)}${index + 1}\" t=\"inlineStr\"><is><t xml:space=\"preserve\">${xml(value)}</t></is></c>"
        }.joinToString("") + "</row>"
    }.joinToString(""))

    fun worksheet(rows: String): String =
        """<?xml version="1.0" encoding="UTF-8"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>$rows</sheetData></worksheet>"""

    fun workbookEntries(
        sheets: List<String>, sharedStrings: String? = null, date1904: Boolean = false,
    ): LinkedHashMap<String, ByteArray> {
        val main = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
        val rel = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
        val contentTypes = """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""" +
            sheets.indices.joinToString("") { """<Override PartName="/xl/worksheets/sheet${it + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""" } +
            (if (sharedStrings == null) "" else """<Override PartName="/xl/sharedStrings.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sharedStrings+xml"/>""") + "</Types>"
        val workbook = """<workbook xmlns="$main" xmlns:r="$rel"><workbookPr date1904="${if (date1904) 1 else 0}"/><sheets>""" +
            sheets.indices.joinToString("") { """<sheet name="账单${it + 1}" sheetId="${it + 1}" r:id="rId${it + 1}"/>""" } + "</sheets></workbook>"
        val relationships = """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            sheets.indices.joinToString("") { """<Relationship Id="rId${it + 1}" Type="$rel/worksheet" Target="worksheets/sheet${it + 1}.xml"/>""" } +
            (if (sharedStrings == null) "" else """<Relationship Id="strings" Type="$rel/sharedStrings" Target="sharedStrings.xml"/>""") + "</Relationships>"
        return linkedMapOf(
            "[Content_Types].xml" to contentTypes.toByteArray(),
            "_rels/.rels" to """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="root" Type="$rel/officeDocument" Target="xl/workbook.xml"/></Relationships>""".toByteArray(),
            "xl/workbook.xml" to workbook.toByteArray(),
            "xl/_rels/workbook.xml.rels" to relationships.toByteArray(),
        ).apply {
            sheets.forEachIndexed { index, sheet -> put("xl/worksheets/sheet${index + 1}.xml", sheet.toByteArray()) }
            if (sharedStrings != null) put("xl/sharedStrings.xml", sharedStrings.toByteArray())
        }
    }
}
