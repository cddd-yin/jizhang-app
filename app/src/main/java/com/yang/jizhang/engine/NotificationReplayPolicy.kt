package com.yang.jizhang.engine

internal object NotificationReplayPolicy {
    const val DELAYED_REVIEW_REASON = "重连补收，请核对是否已入账"

    // Cover the 25-minute watchdog interval plus allowance for delayed system delivery.
    private const val REPLAY_WINDOW_MS = 45 * 60_000L
    private const val AUTO_BOOK_WINDOW_MS = 5 * 60_000L

    fun cutoff(replaySince: Long, connectedAt: Long): Long? {
        if (replaySince !in 1L..connectedAt) return null
        return maxOf(replaySince, connectedAt - REPLAY_WINDOW_MS)
    }

    fun needsReview(postTime: Long, connectedAt: Long): Boolean =
        postTime < connectedAt - AUTO_BOOK_WINDOW_MS
}
