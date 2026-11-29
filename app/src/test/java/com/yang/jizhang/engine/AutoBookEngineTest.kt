package com.yang.jizhang.engine

import com.yang.jizhang.data.Source
import com.yang.jizhang.engine.payment.ScreenPaymentPolicy
import org.junit.Assert.*
import org.junit.Test

/** 覆盖 AutoBookEngine 实际调用的纯决策核心，不创建 Context、Room 或通知服务。 */
class AutoBookEngineTest {
    private fun plan(bill: BillParser.Bill) = requireNotNull(AutoBookPolicy.reviewPlan(bill, EVENT_TIME, "notification-1"))

    @Test fun unambiguousPaymentIsEligibleForDirectBooking() {
        val bill = requireNotNull(BillParser.parse("com.tencent.mm", "", "已支付12元"))
        assertNull(AutoBookPolicy.reviewPlan(bill, EVENT_TIME, "key"))
    }

    @Test fun missingUnitPaymentEntersReviewWithItsReason() {
        val bill = requireNotNull(BillParser.parse("com.tencent.mm", "", "支付金额：12"))
        val review = plan(bill)
        assertFalse(review.silent)
        assertEquals("金额缺少明确单位", review.pending.reason)
        assertEquals(1200L, review.pending.amountCents)
    }

    @Test fun conflictingAmountsEnterReviewInsteadOfBeingBooked() {
        val bill = requireNotNull(BillParser.parse("com.tencent.mm", "", "支付成功12元，已支付15元"))
        assertEquals("通知含多个不同金额", plan(bill).pending.reason)
    }

    @Test fun reviewCopiesTransactionFactsAndSuggestedCategory() {
        val bill = testBill(income = true, review = true).copy(suggestedCategory = "我的收入")
        val pending = plan(bill).pending
        assertEquals(bill.amountCents, pending.amountCents)
        assertEquals(bill.isIncome, pending.isIncome)
        assertEquals(bill.merchant, pending.merchant)
        assertEquals(bill.channel, pending.source)
        assertEquals(EVENT_TIME, pending.transactionTime)
        assertEquals("我的收入", pending.suggestedCategory)
        assertNull(pending.handledAt)
    }

    @Test fun fullClassificationDetailsArePreferredToTruncatedSnippet() {
        val bill = testBill(review = true).copy(classificationDetails = "支付成功\n商品名称：专业教材", rawSnippet = "摘要")
        assertEquals(bill.classificationDetails, plan(bill).pending.rawSnippet)
    }

    @Test fun reviewFallsBackToSnippetAndOmitsEmptyEvidence() {
        assertEquals("通知摘要", plan(testBill(review = true)).pending.rawSnippet)
        assertNull(plan(testBill(review = true).copy(rawSnippet = null)).pending.rawSnippet)
        assertNull(plan(testBill(review = true).copy(classificationDetails = " ", rawSnippet = "\t")).pending.rawSnippet)
    }

    @Test fun replayedHighConfidencePaymentEntersSilentReview() {
        val review = requireNotNull(AutoBookPolicy.reviewPlan(testBill(), EVENT_TIME, "key", delayedReplay = true))
        assertTrue(review.silent)
        assertNull(review.pending.rawSnippet)
        assertEquals(NotificationReplayPolicy.DELAYED_REVIEW_REASON, review.pending.reason)
    }

    @Test fun screenPaymentCollisionEntersSilentReview() {
        for (bill in listOf(testBill(), testBill(review = true).copy(reviewReason = "金额缺少明确单位"))) {
            val review = requireNotNull(AutoBookPolicy.reviewPlan(bill, EVENT_TIME, "key", screenAlsoSawPayment = true))
            assertTrue(review.silent)
            assertNull(review.pending.rawSnippet)
            assertEquals(ScreenPaymentPolicy.POSSIBLE_DUPLICATE_REASON, review.pending.reason)
        }
    }

    @Test fun previouslyRecordedWalletPaymentEntersSilentReview() {
        val review = requireNotNull(AutoBookPolicy.reviewPlan(testBill(), EVENT_TIME, "key", walletAlreadyRecorded = true))
        assertTrue(review.silent)
        assertNull(review.pending.rawSnippet)
        assertNull(review.pending.reason)
    }

    @Test fun delayedReplayReasonWinsWhenAllReviewCausesCoexist() {
        val bill = testBill(review = true).copy(reviewReason = "金额缺少明确单位")
        val review = requireNotNull(AutoBookPolicy.reviewPlan(bill, EVENT_TIME, "key", true, true, true))
        assertEquals(NotificationReplayPolicy.DELAYED_REVIEW_REASON, review.pending.reason)
        assertTrue(review.silent)
    }

    @Test fun walletCollisionPreservesParserReasonUnlessReplayOrScreenOverridesIt() {
        val bill = testBill(review = true).copy(reviewReason = "通知含多个不同金额")
        val review = requireNotNull(AutoBookPolicy.reviewPlan(bill, EVENT_TIME, "key", walletAlreadyRecorded = true))
        assertEquals(bill.reviewReason, review.pending.reason)
    }

    @Test fun vivoWalletStillRequiresReviewAtConfidenceAboveAutomaticThreshold() {
        val bill = requireNotNull(BillParser.parse(BillParser.VIVO_WALLET_PACKAGE, "自动记账单", "支出：12元"))
        assertTrue(bill.confidence >= 0.7f)
        val review = plan(bill)
        assertEquals(Source.VIVO_WALLET, review.pending.source)
        assertFalse(review.silent)
        assertNull(review.pending.rawSnippet)
    }

    @Test fun repeatedDeliveryOfSameEventHasStableReviewIdentity() {
        val bill = testBill(review = true)
        val first = plan(bill).pending.eventKey
        // 固定抽取前的 UTF-8/SHA-256 身份，避免升级后重复投递生成新的待确认事件。
        assertEquals("13b8a96ca114e5618ce8a5248362f1375dac19944914aeccb74bb7708228cc50", first)
        assertEquals(first, plan(bill).pending.eventKey)
        assertTrue(first.matches(Regex("[0-9a-f]{64}")))
    }

    @Test fun notificationKeyEventTimeAndFingerprintEachSeparateReviewEvents() {
        val bill = testBill(review = true)
        val keys = listOf(
            plan(bill).pending.eventKey,
            requireNotNull(AutoBookPolicy.reviewPlan(bill, EVENT_TIME, "notification-2")).pending.eventKey,
            requireNotNull(AutoBookPolicy.reviewPlan(bill, EVENT_TIME + 1, "notification-1")).pending.eventKey,
            plan(testBill(cents = 1881L, review = true)).pending.eventKey,
        )
        assertEquals(4, keys.toSet().size)
    }

    @Test fun reviewCauseDoesNotChangeIdentityOfSameNotification() {
        val bill = testBill(review = true)
        val normal = plan(bill).pending.eventKey
        val replay = requireNotNull(AutoBookPolicy.reviewPlan(bill, EVENT_TIME, "notification-1", delayedReplay = true))
        assertEquals(normal, replay.pending.eventKey)
    }

    @Test fun twoExplicitDifferentScreenReferencesAreSeparatePayments() {
        val first = ScreenPaymentPolicy.REFERENCE_PREFIX + "微信|ORDER-1"
        val second = ScreenPaymentPolicy.CONFIRMED_PREFIX + ScreenPaymentPolicy.REFERENCE_PREFIX + "微信|ORDER-2"
        assertFalse(ScreenPaymentPolicy.requiresDuplicateReview(first, second))
    }

    @Test fun sameScreenReferenceRequiresDuplicateReview() {
        val event = ScreenPaymentPolicy.REFERENCE_PREFIX + "微信|ORDER-1"
        assertTrue(ScreenPaymentPolicy.requiresDuplicateReview(event, ScreenPaymentPolicy.CONFIRMED_PREFIX + event))
    }

    @Test fun uncertainScreenIdentityStillRequiresReviewAgainstNotifications() {
        val screen = ScreenPaymentPolicy.EVENT_PREFIX + "random-window-id"
        assertTrue(ScreenPaymentPolicy.requiresDuplicateReview(screen, "AUTO|微信|123"))
        assertTrue(ScreenPaymentPolicy.requiresDuplicateReview("notification-hash", ScreenPaymentPolicy.CONFIRMED_PREFIX + screen))
        assertFalse(ScreenPaymentPolicy.requiresDuplicateReview("notification-hash", "AUTO|微信|123"))
    }

    @Test fun screenMarkersMustBeAtStartOfEventOrConfirmedKey() {
        assertTrue(ScreenPaymentPolicy.isScreenEvent("SCREENPAY|event"))
        assertFalse(ScreenPaymentPolicy.isScreenEvent("prefix|SCREENPAY|event"))
        assertTrue(ScreenPaymentPolicy.isConfirmedScreen("REVIEW_CONFIRMED|SCREENPAY|event"))
        assertFalse(ScreenPaymentPolicy.isConfirmedScreen("REVIEW_CONFIRMED|notification-hash"))
    }
}
