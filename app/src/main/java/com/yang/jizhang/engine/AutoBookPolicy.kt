package com.yang.jizhang.engine

import com.yang.jizhang.data.PendingBill
import com.yang.jizhang.engine.payment.ScreenPaymentPolicy
import java.security.MessageDigest

/** 不访问 Android 或数据库的通知入队决策；持久化和提醒仍由 AutoBookEngine 负责。 */
internal object AutoBookPolicy {
    data class ReviewPlan(val pending: PendingBill, val silent: Boolean)

    fun reviewPlan(
        bill: BillParser.Bill,
        postTime: Long,
        notificationKey: String,
        delayedReplay: Boolean = false,
        screenAlsoSawPayment: Boolean = false,
        walletAlreadyRecorded: Boolean = false,
    ): ReviewPlan? {
        val silent = delayedReplay || screenAlsoSawPayment || walletAlreadyRecorded
        if (!bill.needsReview && !silent) return null
        val eventKey = MessageDigest.getInstance("SHA-256")
            .digest("$notificationKey|$postTime|${bill.fingerprint}".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val reason = when {
            delayedReplay -> NotificationReplayPolicy.DELAYED_REVIEW_REASON
            screenAlsoSawPayment -> ScreenPaymentPolicy.POSSIBLE_DUPLICATE_REASON
            else -> bill.reviewReason
        }
        val snippet = if (silent) null
        else bill.classificationDetails.ifBlank { bill.rawSnippet.orEmpty() }.ifBlank { null }
        return ReviewPlan(
            pending = PendingBill(
                eventKey = eventKey,
                amountCents = bill.amountCents,
                isIncome = bill.isIncome,
                merchant = bill.merchant,
                source = bill.channel,
                transactionTime = postTime,
                reason = reason,
                rawSnippet = snippet,
                suggestedCategory = bill.suggestedCategory,
            ),
            silent = silent,
        )
    }
}
