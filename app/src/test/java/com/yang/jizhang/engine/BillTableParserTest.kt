package com.yang.jizhang.engine

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

class BillTableParserTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val header = listOf("交易时间", "金额(元)", "收/支", "交易对方", "商品说明", "分类", "交易单号", "交易状态")
    private val date = "2026-11-29 12:34:56"

    private fun row(amount: String = "12.30", flow: String = "", time: String = date, status: String = "交易成功") =
        listOf(time, amount, flow, "南城小店", "商品说明", "我的分类", "ORDER-1", status)

    private fun parse(vararg rows: List<String>, dateSystem: SheetReader.ExcelDateSystem? = null) =
        requireNotNull(BillTableParser.parse(SheetReader.Table(listOf(header) + rows.toList(), dateSystem), zone))

    private fun epoch(value: String): Long = LocalDateTime.parse(value).atZone(zone).toInstant().toEpochMilli()

    @Test fun parsesAllTransactionFieldsAndTrimsExportPadding() {
        val bill = parse(row().map { " $it\t" }).bills.single()
        assertEquals(epoch("2026-11-29T12:34:56"), bill.time)
        assertEquals(1230L, bill.cents)
        assertFalse(bill.income)
        assertEquals("南城小店", bill.party)
        assertEquals("商品说明", bill.description)
        assertEquals("我的分类", bill.category)
        assertEquals("ORDER-1", bill.transactionId)
        assertNull(bill.legacyExcelTime)
    }

    @Test fun unsignedGenericAmountsRetainExistingPositiveExpenseNegativeIncomeConvention() {
        // 没有收支列时沿用已有导入约定；显式收支列见下一用例。
        val bills = parse(row("+12.30"), row("-4.56"), row("−7.89")).bills
        assertEquals(listOf(1230L, 456L, 789L), bills.map { it.cents })
        assertEquals(listOf(false, true, true), bills.map { it.income })
    }

    @Test fun explicitFlowOverridesAmountSignForAllSupportedAliases() {
        for (flow in listOf("income", "credit", "in", "cr", "c", "收入", "贷方", "转入")) {
            assertTrue(flow, parse(row("+12", flow)).bills.single().income)
        }
        for (flow in listOf("expense", "debit", "out", "dr", "d", "支出", "借方")) {
            assertFalse(flow, parse(row("-12", flow)).bills.single().income)
        }
    }

    @Test fun debitAndCreditColumnsDetermineAmountAndDirection() {
        val table = SheetReader.Table(listOf(
            listOf("日期", "借方发生额", "贷方发生额", "余额"),
            listOf("2026-11-29", "12.30", "0", "9000"),
            listOf("2026-11-29", "0.00", "45.60", "9045.60"),
            listOf("2026-11-29", "-2.50", "", "9000"),
        ))
        val bills = requireNotNull(BillTableParser.parse(table, zone)).bills
        assertEquals(listOf(1230L, 4560L, 250L), bills.map { it.cents })
        assertEquals(listOf(false, true, false), bills.map { it.income })
    }

    @Test fun simultaneousNonZeroDebitAndCreditAreSkipped() {
        val parsed = requireNotNull(BillTableParser.parse(SheetReader.Table(listOf(
            listOf("日期", "debit", "credit"), listOf("2026-11-29", "10", "20"),
        )), zone))
        assertTrue(parsed.bills.isEmpty())
        assertEquals(1, parsed.skipped)
    }

    @Test fun debitCreditColumnsTakePrecedenceOverGenericAmountAndFlow() {
        val parsed = requireNotNull(BillTableParser.parse(SheetReader.Table(listOf(
            listOf("日期", "借方金额", "贷方金额", "金额", "方向"),
            listOf("2026-11-29", "10", "", "999", "收入"),
            listOf("2026-11-29", "", "20", "999", "支出"),
        )), zone))
        assertEquals(listOf(1000L, 2000L), parsed.bills.map { it.cents })
        assertEquals(listOf(false, true), parsed.bills.map { it.income })
    }

    @Test fun currencyGroupingScientificNotationAndHalfUpRoundingAreSupported() {
        val amounts = listOf("￥1,234.565元", "¥ 12.30", "1.25E+2", "0.005", "0.004", "-0.005")
        val parsed = parse(*amounts.map { row(it) }.toTypedArray())
        assertEquals(listOf(123457L, 1230L, 12500L, 1L, 1L), parsed.bills.map { it.cents })
        assertEquals(listOf(false, false, false, false, true), parsed.bills.map { it.income })
        assertEquals(1, parsed.skipped)
    }

    @Test fun invalidZeroOverflowAndLongMinAmountsAreSkipped() {
        val invalid = listOf("", "0", "0.00", "NaN", "Infinity", "十二元", "12元备注", "1,23.45",
            "92233720368547758.08", "-92233720368547758.08", "1E999")
        val parsed = parse(*invalid.map { row(it) }.toTypedArray())
        assertTrue(parsed.bills.isEmpty())
        assertEquals(invalid.size, parsed.skipped)
    }

    @Test fun cancelledRefundedFailedAndPendingRowsAreNotImported() {
        val statuses = listOf("退款成功", "还款", "支付失败", "交易关闭", "已取消", "不计收支", "待支付",
            "REFUNDED", "failed", "cancelled", "canceled", "pending")
        val parsed = parse(*statuses.map { row(status = it) }.toTypedArray())
        assertTrue(parsed.bills.isEmpty())
        assertEquals(statuses.size, parsed.skipped)
    }

    @Test fun explicitlyNeutralFlowsAreSkipped() {
        val flows = listOf("/", "不计收支", "不计入收支", "neutral")
        val parsed = parse(*flows.map { row(flow = it) }.toTypedArray())
        assertEquals(flows.size, parsed.skipped)
        assertTrue(parsed.bills.isEmpty())
    }

    @Test fun supportsChineseSlashDotIsoAndCompactDateFormats() {
        val times = listOf("2026-11-29 12:34:56", "2026/11/29 12:34:56", "2026.11.29 12:34:56",
            "2026年11月29日 12:34:56", "2026-11-29T12:34:56")
        for (time in times) assertEquals(time, epoch("2026-11-29T12:34:56"), parse(row(time = time)).bills.single().time)
        for (time in listOf("2026-11-29", "2026年11月29日", "20261129")) {
            assertEquals(time, epoch("2026-11-29T00:00:00"), parse(row(time = time)).bills.single().time)
        }
        assertEquals(epoch("2026-11-29T12:34:00"), parse(row(time = "2026-11-29 12:34")).bills.single().time)
    }

    @Test fun isoOffsetsRepresentAbsoluteTimeRatherThanLocalTime() {
        val time = parse(row(time = "2026-11-29T12:34:56+02:00")).bills.single().time
        assertEquals(Instant.parse("2026-11-29T10:34:56Z").toEpochMilli(), time)
    }

    @Test fun impossibleDatesAndTimesAreSkippedWithStrictCalendarValidation() {
        val invalid = listOf("2026-02-29", "2026-02-30", "2026-13-01", "2026-11-29 24:00:00", "not-a-date", "0")
        val parsed = parse(*invalid.map { row(time = it) }.toTypedArray())
        assertTrue(parsed.bills.isEmpty())
        assertEquals(invalid.size, parsed.skipped)
    }

    @Test fun windowsExcelDatesHandleLeapYearBugAndFractionalDays() {
        val parsed = parse(row(time = "1"), row(time = "59"), row(time = "60"), row(time = "61"),
            row(time = "45292.5"), dateSystem = SheetReader.ExcelDateSystem.WINDOWS)
        assertEquals(listOf(epoch("1900-01-01T00:00:00"), epoch("1900-02-28T00:00:00"),
            epoch("1900-03-01T00:00:00"), epoch("2024-01-01T12:00:00")), parsed.bills.map { it.time })
        assertEquals(1, parsed.skipped)
    }

    @Test fun macExcelUses1904EpochAndHasNoFakeLeapDay() {
        val parsed = parse(row(time = "1"), row(time = "60.5"), dateSystem = SheetReader.ExcelDateSystem.MAC)
        assertEquals(listOf(epoch("1904-01-02T00:00:00"), epoch("1904-03-01T12:00:00")), parsed.bills.map { it.time })
    }

    @Test fun textExcelSerialFallbackIsLimitedToPlausibleModernDates() {
        val parsed = parse(row(time = "45292.5"), row(time = "39999"), row(time = "60001"))
        assertEquals(epoch("2024-01-01T12:00:00"), parsed.bills.single().time)
        assertEquals(2, parsed.skipped)
    }

    @Test fun legacyExcelTimestampRemainsAvailableForImportDeduplication() {
        val bill = parse(row(time = "45292.5"), dateSystem = SheetReader.ExcelDateSystem.WINDOWS).bills.single()
        assertEquals(Instant.parse("2024-01-01T12:00:00Z").toEpochMilli(), bill.legacyExcelTime)
        assertNotEquals(bill.time, bill.legacyExcelTime)
    }

    @Test fun headersCanFollowMetadataAndRepeatWithDifferentColumnOrder() {
        val table = SheetReader.Table(listOf(
            listOf("账单导出"), header, row(),
            listOf("金额", "日期", "商户", "方向"), listOf("45", "2026-11-29", "北城小店", "收入"),
        ))
        val parsed = requireNotNull(BillTableParser.parse(table, zone))
        assertEquals(listOf(1230L, 4500L), parsed.bills.map { it.cents })
        assertTrue(parsed.bills.last().income)
        assertEquals("北城小店", parsed.bills.last().party)
        assertEquals(0, parsed.skipped)
    }

    @Test fun recognizesEnglishHeaderAliasesAndNormalization() {
        val table = SheetReader.Table(listOf(
            listOf("Transaction_Date", "Debit-Amount", "Credit_Amount", "Merchant", "Description", "Category", "Transaction_ID"),
            listOf("2026-11-29", "10", "", "店铺", "说明", "原分类", "T1"),
        ))
        val bill = requireNotNull(BillTableParser.parse(table, zone)).bills.single()
        assertEquals(1000L, bill.cents)
        assertFalse(bill.income)
        assertEquals("原分类", bill.category)
        assertEquals("T1", bill.transactionId)
    }

    @Test fun absentHeaderReturnsNullAndBalanceAloneIsNotAnAmountColumn() {
        assertNull(BillTableParser.parse(SheetReader.Table(emptyList()), zone))
        assertFalse(BillTableParser.isHeader(listOf("日期", "账户余额")))
        assertFalse(BillTableParser.isHeader(listOf("金额", "商户")))
        assertTrue(BillTableParser.isHeader(listOf("入账日期", "借方金额")))
    }

    @Test fun blankRowsAreIgnoredWhileMalformedRowsCountAsSkipped() {
        val parsed = parse(emptyList(), listOf(" ", ""), row(time = "bad-date"), row(amount = "bad-amount"), row())
        assertEquals(1, parsed.bills.size)
        assertEquals(2, parsed.skipped)
    }

    @Test fun optionalMissingColumnsDoNotDiscardValidTransaction() {
        val table = SheetReader.Table(listOf(listOf("日期", "金额"), listOf("2026-11-29", "12")))
        val bill = requireNotNull(BillTableParser.parse(table, zone)).bills.single()
        assertEquals("", bill.party)
        assertEquals("", bill.description)
        assertEquals("", bill.category)
        assertEquals("", bill.transactionId)
    }

    @Test fun explicitCategoryColumnAliasesAllPreserveImportedCategory() {
        for (categoryHeader in listOf("分类", "category", "交易分类")) {
            val table = SheetReader.Table(listOf(listOf("日期", "金额", categoryHeader),
                listOf("2026-11-29", "12", "我的分类")))
            val bill = requireNotNull(BillTableParser.parse(table, zone)).bills.single()
            assertEquals(categoryHeader, "我的分类", BillImportPolicy.categoryFor(bill))
        }
    }
}
