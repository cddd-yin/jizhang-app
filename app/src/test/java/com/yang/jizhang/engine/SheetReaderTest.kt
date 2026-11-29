package com.yang.jizhang.engine

import org.junit.Assert.*
import org.junit.Test
import java.nio.charset.Charset
import java.time.LocalDateTime
import java.time.ZoneId

class SheetReaderTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val genericRows = listOf(
        listOf("日期", "金额", "方向", "商户", "备注", "分类"),
        listOf("2026-11-29 12:34:56", "12.30", "支出", "南城小店", "咖啡机", "家用电器"),
    )

    private fun read(bytes: ByteArray, name: String? = "bill.csv") = SheetReader.read(bytes.inputStream(), name)
    private fun parsed(bytes: ByteArray, name: String? = "bill.csv") =
        requireNotNull(BillTableParser.parse(read(bytes, name).single(), zone))
    private fun xlsx(sheet: String, shared: String? = null, mac: Boolean = false) =
        SheetFixtures.zip(SheetFixtures.workbookEntries(listOf(sheet), shared, mac))

    @Test fun importsRealisticGbkAlipayCsvWithMetadataAndStatusFiltering() {
        val text = "支付宝交易记录明细\r\n导出时间：2026-11-29\r\n--------------------交易记录明细列表--------------------\r\n" +
            SheetFixtures.delimited(listOf(
                listOf("交易时间", "交易分类", "交易对方", "对方账号", "商品说明", "收/支", "金额(元)", "收/付款方式", "交易状态", "交易订单号", "商家订单号", "备注"),
                listOf("2026-11-29 12:34:56", "日用百货", "京东", "a***", "咖啡机", "支出", "123.45", "余额", "交易成功", "A001", "M001", ""),
                listOf("2026-11-29 13:00:00", "", "小明", "b***", "转账", "收入", "20", "余额", "交易成功", "A002", "M002", ""),
                listOf("2026-11-29 14:00:00", "", "店铺", "c***", "退款", "收入", "12", "余额", "退款成功", "A003", "M003", ""),
            ))
        val result = parsed(text.toByteArray(Charset.forName("GBK")), "支付宝账单.CSV")
        assertEquals(listOf(12345L, 2000L), result.bills.map { it.cents })
        assertEquals(listOf(false, true), result.bills.map { it.income })
        assertEquals("京东", result.bills.first().party)
        assertEquals("咖啡机", result.bills.first().description)
        assertEquals("日用百货", result.bills.first().category)
        assertEquals("日用百货", BillImportPolicy.categoryFor(result.bills.first()) { error("原分类不应被覆盖") })
        assertEquals(listOf("A001", "A002"), result.bills.map { it.transactionId })
        assertEquals(1, result.skipped)
    }

    @Test fun importsRealisticUtf8BomWechatCsv() {
        val text = "\uFEFF微信支付账单明细\r\n微信昵称：[测试]\r\n" + SheetFixtures.delimited(listOf(
            listOf("交易时间", "交易类型", "交易对方", "商品", "收/支", "金额(元)", "支付方式", "当前状态", "交易单号", "商户单号", "备注"),
            listOf("2026-11-29 12:34:56", "商户消费", "南城小店", "咖啡", "支出", "¥12.30", "零钱", "支付成功", "W001\t", "M001", ""),
            listOf("2026-11-29 13:00:00", "转账", "小明", "转账", "收入", "¥20.00", "零钱", "已收钱", "W002", "M002", ""),
            listOf("2026-11-29 14:00:00", "零钱充值", "零钱", "充值", "/", "¥100.00", "银行卡", "充值成功", "W003", "M003", ""),
        ))
        val result = parsed(text.toByteArray())
        assertEquals(listOf(1230L, 2000L), result.bills.map { it.cents })
        assertEquals(listOf(false, true), result.bills.map { it.income })
        assertEquals("W001", result.bills.first().transactionId)
        assertEquals(1, result.skipped)
    }

    @Test fun delimiterAndEncodingMatrixUsesActualEncodedByteStreams() {
        for ((delimiter, name) in listOf(',' to "bill.csv", '\t' to "bill.TSV", ';' to "bill.txt")) {
            val text = SheetFixtures.delimited(genericRows, delimiter)
            val encodings = listOf(
                "UTF-8" to text.toByteArray(Charsets.UTF_8),
                "UTF-8 BOM" to ("\uFEFF" + text).toByteArray(Charsets.UTF_8),
                "UTF-16 LE BOM" to (byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + text.toByteArray(Charsets.UTF_16LE)),
                "UTF-16 BE BOM" to (byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + text.toByteArray(Charsets.UTF_16BE)),
                "GBK" to text.toByteArray(Charset.forName("GBK")),
            )
            for ((encoding, bytes) in encodings) {
                val result = parsed(bytes, name)
                assertEquals("$name/$encoding", 1230L, result.bills.single().cents)
                assertEquals("$name/$encoding", "南城小店", result.bills.single().party)
                assertEquals("$name/$encoding", "家用电器", result.bills.single().category)
                assertEquals("$name/$encoding", 0, result.skipped)
            }
        }
    }

    @Test fun signedGenericAmountsSurviveTextByteStreamImport() {
        val rows = listOf(listOf("日期", "金额"), listOf("2026-11-29", "+12.30"), listOf("2026-11-29", "-4.56"))
        val bills = parsed(SheetFixtures.delimited(rows).toByteArray()).bills
        assertEquals(listOf(1230L, 456L), bills.map { it.cents })
        assertEquals(listOf(false, true), bills.map { it.income })
    }

    @Test fun debitAndCreditColumnsSurviveBothCsvAndXlsxByteStreams() {
        val rows = listOf(listOf("日期", "借方发生额", "贷方发生额", "余额"),
            listOf("2026-11-29", "12.30", "0", "9000"),
            listOf("2026-11-29", "0", "45.60", "9045.60"))
        for ((name, bytes) in listOf("bill.csv" to SheetFixtures.delimited(rows).toByteArray(),
            "bill.xlsx" to xlsx(SheetFixtures.sheet(rows)))) {
            val bills = parsed(bytes, name).bills
            assertEquals(name, listOf(1230L, 4560L), bills.map { it.cents })
            assertEquals(name, listOf(false, true), bills.map { it.income })
        }
    }

    @Test fun headerDeterminesDelimiterInsteadOfMetadataOrFilename() {
        val text = "导出信息,含逗号,也含;分号\r\n" + SheetFixtures.delimited(genericRows, '\t')
        assertEquals(1230L, parsed(text.toByteArray(), "bill.csv").bills.single().cents)
        assertEquals(1230L, parsed(text.toByteArray(), null).bills.single().cents)
    }

    @Test fun quotedSeparatorsEscapedQuotesAndMultilineFieldsSurviveRoundTrip() {
        val note = "咖啡, \"大杯\"\r\n打包;带走"
        for (delimiter in listOf(',', '\t', ';')) {
            val rows = genericRows.mapIndexed { index, row -> if (index == 1) row.toMutableList().apply { this[4] = note } else row }
            val result = parsed(SheetFixtures.delimited(rows, delimiter).toByteArray())
            assertEquals(note, result.bills.single().description)
        }
    }

    @Test fun lineEndingsAndFinalEmptyFieldsArePreserved() {
        val rows = listOf(listOf("日期", "金额", "商户", "备注"), listOf("2026-11-29", "12", "南城", ""))
        for (ending in listOf("\r\n", "\n", "\r")) {
            val text = SheetFixtures.delimited(rows).replace("\r\n", ending)
            val table = read(text.toByteArray()).single()
            assertEquals(listOf("2026-11-29", "12", "南城", ""), table.rows.last())
        }
    }

    @Test fun missingHeaderReturnsEmptyTableAndEmptyRowsAreDiscarded() {
        assertTrue(read("说明,不是表头\n1,2".toByteArray()).single().rows.isEmpty())
        assertTrue(read(byteArrayOf()).single().rows.isEmpty())
        val text = SheetFixtures.delimited(genericRows) + "\r\n,,,\r\n\r\n"
        assertEquals(2, read(text.toByteArray()).single().rows.size)
    }

    @Test fun unclosedCsvQuoteIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            read("日期,金额,备注\n2026-11-29,12,\"未闭合".toByteArray())
        }
    }

    @Test fun unrecognizedBinaryTextEncodingIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { read(byteArrayOf(0, 1, 2, 0)) }
    }

    @Test fun oldExcelAndPdfAreRejectedBySignatureOrExtension() {
        for ((bytes, name) in listOf(
            byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte()) to "bill.bin",
            "anything".toByteArray() to "bill.xls",
            "%PDF-1.7".toByteArray() to "bill.bin", "anything".toByteArray() to "bill.pdf",
        )) {
            assertThrows("$name", SheetReader.Unsupported::class.java) { read(bytes, name) }
        }
    }

    @Test fun workbookOrZipExtensionWithNonZipContentIsRejected() {
        for (extension in listOf("xlsx", "xlsm", "zip")) {
            assertThrows(extension, IllegalArgumentException::class.java) { read("broken".toByteArray(), "bill.$extension") }
        }
    }

    @Test fun readsActualXlsxPackageAndFeedsItToBillParser() {
        val sheet = SheetFixtures.sheet(genericRows)
        val bytes = xlsx(sheet)
        val table = read(bytes, "账单.xlsx").single()
        assertEquals(SheetReader.ExcelDateSystem.WINDOWS, table.excelDateSystem)
        assertEquals(genericRows, table.rows)
        val bill = requireNotNull(BillTableParser.parse(table, zone)).bills.single()
        assertEquals(1230L, bill.cents)
        assertEquals("家用电器", BillImportPolicy.categoryFor(bill))
    }

    @Test fun zipSignatureTakesPrecedenceOverMissingOrMisleadingExtension() {
        val bytes = xlsx(SheetFixtures.sheet(genericRows))
        for (name in listOf(null, "download", "bill.csv", "bill.xlsm")) {
            assertEquals(1230L, parsed(bytes, name).bills.single().cents)
        }
    }

    @Test fun numericExcelDateAndAmountAreReadFromCellValues() {
        val header = "<row><c r=\"A1\" t=\"inlineStr\"><is><t>日期</t></is></c><c r=\"B1\" t=\"inlineStr\"><is><t>金额</t></is></c></row>"
        val data = "<row><c r=\"A2\"><v>45292.5</v></c><c r=\"B2\"><v>-12.345</v></c></row>"
        val bill = parsed(xlsx(SheetFixtures.worksheet(header + data)), "bill.xlsx").bills.single()
        assertEquals(LocalDateTime.parse("2024-01-01T12:00:00").atZone(zone).toInstant().toEpochMilli(), bill.time)
        assertEquals(1235L, bill.cents)
        assertTrue(bill.income)
    }

    @Test fun readsSharedRichStringsAndSkipsPhoneticAnnotations() {
        val shared = """<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><si><t>日期</t></si><si><t>金额</t></si><si><r><t>南城</t></r><rPh sb="0" eb="2"><t>nancheng</t></rPh><r><t>小店</t></r></si></sst>"""
        val sheet = SheetFixtures.worksheet("""<row><c r="A1" t="s"><v>0</v></c><c r="B1" t="s"><v>1</v></c></row><row><c r="A2" t="inlineStr"><is><t>2026-11-29</t></is></c><c r="B2"><v>12</v></c><c r="C2" t="s"><v>2</v></c></row>""")
        val table = read(xlsx(sheet, shared), "bill.xlsx").single()
        assertEquals(listOf("日期", "金额"), table.rows.first())
        assertEquals("南城小店", table.rows.last()[2])
    }

    @Test fun inlineRichTextAndXmlEntitiesAreDecoded() {
        val sheet = SheetFixtures.worksheet("""<row><c r="A1" t="inlineStr"><is><r><t>咖啡&amp;</t></r><r><t>茶&lt;大杯&gt;</t></r></is></c></row>""")
        assertEquals("咖啡&茶<大杯>", read(xlsx(sheet), "bill.xlsx").single().rows.single().single())
    }

    @Test fun sparseAndMultiLetterCellReferencesKeepColumnAlignment() {
        val sheet = SheetFixtures.worksheet("""<row><c r="A1" t="inlineStr"><is><t>日期</t></is></c><c r="C1" t="inlineStr"><is><t>金额</t></is></c><c r="AA1" t="inlineStr"><is><t>备注</t></is></c></row>""")
        val row = read(xlsx(sheet), "bill.xlsx").single().rows.single()
        assertEquals(27, row.size)
        assertEquals("", row[1])
        assertEquals("金额", row[2])
        assertEquals("备注", row[26])
    }

    @Test fun cachedFormulaResultsAreReadWithoutEvaluatingFormulas() {
        val sheet = SheetFixtures.worksheet("""<row><c r="A1"><f>SUM(1,2)</f><v>3</v></c><c r="B1" t="b"><v>1</v></c></row>""")
        assertEquals(listOf("3", "1"), read(xlsx(sheet), "bill.xlsx").single().rows.single())
    }

    @Test fun invalidSharedStringIndexBecomesEmptyCell() {
        val sheet = SheetFixtures.worksheet("""<row><c r="A1" t="s"><v>99</v></c><c r="B1" t="s"><v>not-an-index</v></c></row>""")
        assertEquals(listOf("", ""), read(xlsx(sheet), "bill.xlsx").single().rows.single())
    }

    @Test fun workbook1904FlagControlsDateSystemAndSerialInterpretation() {
        val rows = listOf(listOf("日期", "金额"), listOf("1.5", "12"))
        val table = read(xlsx(SheetFixtures.sheet(rows), mac = true), "bill.xlsx").single()
        assertEquals(SheetReader.ExcelDateSystem.MAC, table.excelDateSystem)
        assertEquals(LocalDateTime.parse("1904-01-02T12:00:00").atZone(zone).toInstant().toEpochMilli(),
            requireNotNull(BillTableParser.parse(table, zone)).bills.single().time)
    }

    @Test fun workbookRelationshipsDetermineSheetOrderAndIgnoreUnlistedSheets() {
        val entries = SheetFixtures.workbookEntries(listOf(SheetFixtures.sheet(listOf(listOf("first"))), SheetFixtures.sheet(listOf(listOf("second")))))
        val workbook = entries.getValue("xl/workbook.xml").toString(Charsets.UTF_8)
            .replace("r:id=\"rId1\"", "r:id=\"temp\"").replace("r:id=\"rId2\"", "r:id=\"rId1\"").replace("r:id=\"temp\"", "r:id=\"rId2\"")
        entries["xl/workbook.xml"] = workbook.toByteArray()
        entries["xl/worksheets/orphan.xml"] = SheetFixtures.sheet(listOf(listOf("orphan"))).toByteArray()
        val tables = read(SheetFixtures.zip(entries), "bill.xlsx")
        assertEquals(listOf("second", "first"), tables.map { it.rows.single().single() })
    }

    @Test fun relativeAndAbsoluteWorksheetTargetsAreResolved() {
        for (target in listOf("./worksheets/../worksheets/sheet1.xml", "/xl/worksheets/sheet1.xml")) {
            val entries = SheetFixtures.workbookEntries(listOf(SheetFixtures.sheet(genericRows)))
            entries["xl/_rels/workbook.xml.rels"] = entries.getValue("xl/_rels/workbook.xml.rels").toString(Charsets.UTF_8)
                .replace("Target=\"worksheets/sheet1.xml\"", "Target=\"$target\"").toByteArray()
            assertEquals(target, genericRows, read(SheetFixtures.zip(entries), "bill.xlsx").single().rows)
        }
    }

    @Test fun externalWorksheetRelationshipsAreNotFollowed() {
        val entries = SheetFixtures.workbookEntries(listOf(SheetFixtures.sheet(genericRows)))
        entries["xl/_rels/workbook.xml.rels"] = entries.getValue("xl/_rels/workbook.xml.rels").toString(Charsets.UTF_8)
            .replace("Target=\"worksheets/sheet1.xml\"", "Target=\"https://example.invalid/sheet.xml\" TargetMode=\"External\"").toByteArray()
        assertTrue(read(SheetFixtures.zip(entries), "bill.xlsx").isEmpty())
    }

    @Test fun workbookWithoutRelationshipIndexFallsBackToLocalWorksheets() {
        val entries = SheetFixtures.workbookEntries(listOf(SheetFixtures.sheet(genericRows)))
        entries.remove("xl/_rels/workbook.xml.rels")
        entries["xl/workbook.xml"] = "<workbook/>".toByteArray()
        assertEquals(genericRows, read(SheetFixtures.zip(entries), "bill.xlsx").single().rows)
    }

    @Test fun billZipCanContainTextAndNestedXlsxWhileIgnoringHiddenFiles() {
        val text = SheetFixtures.delimited(genericRows).toByteArray()
        val bytes = SheetFixtures.zip(linkedMapOf(
            "支付宝.csv" to text, "账单/微信.tsv" to SheetFixtures.delimited(genericRows, '\t').toByteArray(),
            "工作簿.xlsx" to xlsx(SheetFixtures.sheet(genericRows)),
            "__MACOSX/坏账单.csv" to byteArrayOf(0), ".hidden.csv" to byteArrayOf(0),
            "目录/.secret/bill.csv" to byteArrayOf(0), "说明.png" to byteArrayOf(0),
        ))
        val tables = read(bytes, "账单.zip")
        assertEquals(3, tables.size)
        assertTrue(tables.all { BillTableParser.parse(it, zone)?.bills?.single()?.cents == 1230L })
    }

    @Test fun zipWithoutSupportedBillFilesIsRejected() {
        val bytes = SheetFixtures.zip(mapOf("说明.md" to "说明".toByteArray()))
        assertThrows(SheetReader.Unsupported::class.java) { read(bytes, "bill.zip") }
        assertThrows(SheetReader.Unsupported::class.java) { read(SheetFixtures.zip(emptyMap()), "empty.zip") }
    }

    @Test fun nestedWorkbookMustActuallyContainAWorkbook() {
        val nested = SheetFixtures.zip(mapOf("bill.csv" to SheetFixtures.delimited(genericRows).toByteArray()))
        val outer = SheetFixtures.zip(mapOf("broken.xlsx" to nested))
        assertThrows(IllegalArgumentException::class.java) { read(outer, "bill.zip") }
    }

    @Test fun excessiveZipEntryCountIsRejected() {
        val files = (0..512).associate { "file$it.txt" to byteArrayOf() }
        assertThrows(IllegalArgumentException::class.java) { read(SheetFixtures.zip(files), "many.zip") }
    }

    @Test fun invalidExcelColumnIndexIsRejected() {
        val sheet = SheetFixtures.worksheet("""<row><c r="XFE1"><v>1</v></c></row>""")
        assertThrows(IllegalArgumentException::class.java) { read(xlsx(sheet), "bill.xlsx") }
    }

    @Test fun incompleteWorksheetXmlFailsInsteadOfImportingPartialRows() {
        assertThrows(Exception::class.java) { read(xlsx("<worksheet><sheetData><row>"), "broken.xlsx") }
    }
}
