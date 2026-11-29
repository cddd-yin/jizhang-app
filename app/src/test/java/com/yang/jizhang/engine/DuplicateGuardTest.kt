package com.yang.jizhang.engine

import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class DuplicateGuardTest {
    @Test fun emptyCandidateSetHasNoDuplicate() = runTest {
        assertNull(DuplicateGuard.findDuplicate(RecordingTxDao(), testBill(), EVENT_TIME, EVENT_TIME))
    }

    @Test fun differentAmountOrDirectionNeverMerges() = runTest {
        for (tx in listOf(testTransaction(cents = 1881L), testTransaction(income = true))) {
            assertNull(DuplicateGuard.findDuplicate(RecordingTxDao(listOf(tx)), testBill(), EVENT_TIME, EVENT_TIME))
        }
    }

    @Test fun unrelatedKnownMerchantsNeverMergeEvenAtSameTime() = runTest {
        for (channel in listOf("微信", "支付宝")) {
            val tx = testTransaction(merchant = "北城小店", channel = channel)
            assertNull(channel, DuplicateGuard.findDuplicate(RecordingTxDao(listOf(tx)), testBill(), EVENT_TIME, EVENT_TIME))
        }
    }

    @Test fun merchantContainmentIsStrongEvidenceForTenMinutesInEitherDirection() = runTest {
        for (channel in listOf("微信", "银行卡")) {
            for ((incoming, stored) in listOf("南城" to "南城小店", "南城小店" to "南城")) {
                for (delta in listOf(-600_000L, -150_000L, 0L, 150_000L, 600_000L)) {
                    val tx = testTransaction(merchant = stored, channel = channel, time = EVENT_TIME + delta)
                    assertEquals("$incoming/$stored/$channel/$delta", tx,
                        DuplicateGuard.findDuplicate(RecordingTxDao(listOf(tx)), testBill(merchant = incoming), EVENT_TIME, EVENT_TIME + 600_000))
                }
            }
        }
    }

    @Test fun strongEvidenceExpiresOneMillisecondOutsideTenMinutes() = runTest {
        for (delta in listOf(-600_001L, 600_001L)) {
            val tx = testTransaction(time = EVENT_TIME + delta)
            assertNull(DuplicateGuard.findDuplicate(RecordingTxDao(listOf(tx)), testBill(), EVENT_TIME, EVENT_TIME + 600_001))
        }
    }

    @Test fun crossChannelWithOneMissingMerchantUses150SecondWindow() = runTest {
        for ((incoming, stored) in listOf("" to "南城小店", "南城小店" to "", "南城小店" to "支付宝")) {
            for (delta in listOf(-150_001L, -150_000L, 150_000L, 150_001L)) {
                val tx = testTransaction(merchant = stored, channel = "支付宝", time = EVENT_TIME + delta)
                val actual = DuplicateGuard.findDuplicate(RecordingTxDao(listOf(tx)), testBill(merchant = incoming), EVENT_TIME, EVENT_TIME + 600_000)
                assertEquals("$incoming/$stored/$delta", if (kotlin.math.abs(delta) <= 150_000) tx else null, actual)
            }
        }
    }

    @Test fun crossChannelWithBothMissingMerchantsUses150SecondWindow() = runTest {
        val tx = testTransaction(merchant = "支付宝", channel = "支付宝", time = EVENT_TIME - 150_000)
        assertEquals(tx, DuplicateGuard.findDuplicate(RecordingTxDao(listOf(tx)), testBill(merchant = ""), EVENT_TIME, EVENT_TIME))
        assertNull(DuplicateGuard.findDuplicate(RecordingTxDao(listOf(tx.copy(time = EVENT_TIME - 150_001))), testBill(merchant = ""), EVENT_TIME, EVENT_TIME))
    }

    @Test fun sameChannelWithBothMissingMerchantsOnlyMergesWithin15Seconds() = runTest {
        for (stored in listOf("", "微信", "   ")) {
            for (delta in listOf(-15_001L, -15_000L, 0L, 15_000L, 15_001L)) {
                val tx = testTransaction(merchant = stored, time = EVENT_TIME + delta)
                val actual = DuplicateGuard.findDuplicate(RecordingTxDao(listOf(tx)), testBill(merchant = ""), EVENT_TIME, EVENT_TIME)
                assertEquals("$stored/$delta", if (kotlin.math.abs(delta) <= 15_000) tx else null, actual)
            }
        }
    }

    @Test fun sameAmountSubwayTripsWithChannelPlaceholderDoNotMergeAt60Seconds() = runTest {
        // 历史回归：保存时用渠道名填充空商户，不能成为 150s 同指纹强证据。
        for (delta in listOf(-60_000L, 60_000L, 150_000L)) {
            val tx = testTransaction(merchant = "微信", time = EVENT_TIME + delta)
            assertNull("delta=$delta", DuplicateGuard.findDuplicate(RecordingTxDao(listOf(tx)), testBill(merchant = ""), EVENT_TIME, EVENT_TIME + 600_000))
        }
    }

    @Test fun sameChannelWithOneMissingMerchantUses60SecondWindow() = runTest {
        for ((incoming, stored) in listOf("" to "南城小店", "南城小店" to "", "南城小店" to "微信")) {
            for (delta in listOf(-60_001L, -60_000L, 60_000L, 60_001L)) {
                val tx = testTransaction(merchant = stored, time = EVENT_TIME + delta)
                val actual = DuplicateGuard.findDuplicate(RecordingTxDao(listOf(tx)), testBill(merchant = incoming), EVENT_TIME, EVENT_TIME + 600_000)
                assertEquals("$incoming/$stored/$delta", if (kotlin.math.abs(delta) <= 60_000) tx else null, actual)
            }
        }
    }

    @Test fun sameChannelEqualAmountKnownMerchantNearNeighborIsDuplicate() = runTest {
        val tx = testTransaction(time = EVENT_TIME - 149_999)
        assertEquals(tx, DuplicateGuard.findDuplicate(RecordingTxDao(listOf(tx)), testBill(), EVENT_TIME, EVENT_TIME))
    }

    @Test fun sameFingerprintTrimsMerchantWhitespace() = runTest {
        val tx = testTransaction(merchant = "南城小店  ", time = EVENT_TIME - 150_000)
        val bill = testBill(merchant = "  南城小店")
        assertEquals(tx, DuplicateGuard.findDuplicate(RecordingTxDao(listOf(tx)), bill, EVENT_TIME, EVENT_TIME))
        assertNull(DuplicateGuard.findDuplicate(RecordingTxDao(listOf(tx.copy(time = EVENT_TIME - 150_001))), bill, EVENT_TIME, EVENT_TIME))
    }

    @Test fun delayedProcessingStillUsesNotificationEventTime() = runTest {
        val tx = testTransaction(time = EVENT_TIME - 5_000)
        assertEquals(tx, DuplicateGuard.findDuplicate(RecordingTxDao(listOf(tx)), testBill(), EVENT_TIME, EVENT_TIME + 3_600_000))
    }

    @Test fun delayedProcessingDoesNotPullInUnrelatedWallClockNeighbors() = runTest {
        val now = EVENT_TIME + 3_600_000
        val dao = RecordingTxDao(listOf(testTransaction(time = now - 5_000)))
        assertNull(DuplicateGuard.findDuplicate(dao, testBill(), EVENT_TIME, now))
        assertEquals(listOf((EVENT_TIME - 600_000) to (EVENT_TIME + 600_000)), dao.queries)
    }

    @Test fun queryEndIsCappedAtOneMinuteAfterProcessingTime() = runTest {
        val dao = RecordingTxDao()
        DuplicateGuard.findDuplicate(dao, testBill(), EVENT_TIME, EVENT_TIME)
        assertEquals(listOf((EVENT_TIME - 600_000) to (EVENT_TIME + 60_000)), dao.queries)
    }

    @Test fun candidateScanSkipsMismatchesAndFindsLaterDuplicate() = runTest {
        val match = testTransaction(id = 3L)
        val dao = RecordingTxDao(listOf(testTransaction(cents = 1L), testTransaction(merchant = "北城", id = 2L), match))
        assertEquals(match, DuplicateGuard.findDuplicate(dao, testBill(), EVENT_TIME, EVENT_TIME))
    }
}
