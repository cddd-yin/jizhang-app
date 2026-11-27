package com.yang.jizhang.engine.payment

import java.util.UUID

internal object ScreenPaymentPolicy {
    const val EVENT_PREFIX = "SCREENPAY|"
    const val REFERENCE_PREFIX = "${EVENT_PREFIX}REF|"
    const val CONFIRMED_PREFIX = "REVIEW_CONFIRMED|"
    const val REVIEW_WINDOW_MS = 120_000L
    const val POSSIBLE_DUPLICATE_REASON = "可能与支付页识别重复"

    fun isScreenEvent(eventKey: String): Boolean = eventKey.startsWith(EVENT_PREFIX)

    fun isConfirmedScreen(dedupeKey: String): Boolean = dedupeKey.startsWith(CONFIRMED_PREFIX + EVENT_PREFIX)

    fun requiresDuplicateReview(eventKey: String, savedKey: String): Boolean {
        if (!isScreenEvent(eventKey) && !isConfirmedScreen(savedKey)) return false
        // Two explicit, different transaction references identify two distinct payments.
        return !eventKey.startsWith(REFERENCE_PREFIX) ||
            !savedKey.startsWith(CONFIRMED_PREFIX + REFERENCE_PREFIX) ||
            savedKey == CONFIRMED_PREFIX + eventKey
    }
}

internal data class VisiblePaymentCapture(
    val eventKey: String,
    val payment: DetectedPayment,
    val fillsCategory: Boolean = false,
)

/** Keeps one review identity while a receipt is being rendered. */
internal class VisiblePaymentGate {
    private var lastWindow: Int? = null
    private var lastCapture: VisiblePaymentCapture? = null
    private var lastSeenAt = 0L

    fun accept(windowId: Int, payment: DetectedPayment?, now: Long): VisiblePaymentCapture? {
        val previous = lastCapture
        val sameWindow = lastWindow == windowId
        lastWindow = windowId
        if (payment == null) {
            if (!sameWindow || now - lastSeenAt >= 1_500L) lastCapture = null
            return null
        }
        lastSeenAt = now

        if (sameWindow && previous != null &&
            previous.payment.source == payment.source && previous.payment.cents == payment.cents
        ) {
            val oldReference = previous.payment.referenceDigest
            val newReference = payment.referenceDigest
            if (oldReference == null || newReference == null || oldReference == newReference) {
                val oldCategory = previous.payment.suggestedCategory
                val fillsCategory = oldCategory == null && payment.suggestedCategory != null
                val updated = VisiblePaymentCapture(
                    previous.eventKey,
                    payment.copy(
                        referenceDigest = newReference ?: oldReference,
                        suggestedCategory = oldCategory ?: payment.suggestedCategory,
                    ),
                    fillsCategory,
                )
                lastCapture = updated
                return updated.takeIf { fillsCategory }
            }
        }
        val key = payment.referenceDigest?.let { ScreenPaymentPolicy.REFERENCE_PREFIX + it }
            ?: "${ScreenPaymentPolicy.EVENT_PREFIX}VISIT|${UUID.randomUUID()}"
        return VisiblePaymentCapture(key, payment).also { lastCapture = it }
    }
}
