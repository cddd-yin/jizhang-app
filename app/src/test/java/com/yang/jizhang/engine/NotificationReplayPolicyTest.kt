package com.yang.jizhang.engine

import org.junit.Assert.*
import org.junit.Test

class NotificationReplayPolicyTest {
    @Test fun missingOrFutureReplayStartIsRejected() {
        for (since in listOf(-1L, 0L, EVENT_TIME + 1)) assertNull(NotificationReplayPolicy.cutoff(since, EVENT_TIME))
    }

    @Test fun recentReplayStartIsPreserved() {
        assertEquals(EVENT_TIME - 60_000, NotificationReplayPolicy.cutoff(EVENT_TIME - 60_000, EVENT_TIME))
        assertEquals(EVENT_TIME, NotificationReplayPolicy.cutoff(EVENT_TIME, EVENT_TIME))
    }

    @Test fun replayHistoryIsLimitedTo45Minutes() {
        assertEquals(EVENT_TIME - 45 * 60_000, NotificationReplayPolicy.cutoff(1L, EVENT_TIME))
        assertEquals(EVENT_TIME - 45 * 60_000, NotificationReplayPolicy.cutoff(EVENT_TIME - 45 * 60_000, EVENT_TIME))
    }

    @Test fun exactlyFiveMinuteOldEventCanStillBeBookedAutomatically() {
        assertFalse(NotificationReplayPolicy.needsReview(EVENT_TIME - 300_000, EVENT_TIME))
    }

    @Test fun olderEventNeedsReviewAtOneMillisecondBoundary() {
        assertTrue(NotificationReplayPolicy.needsReview(EVENT_TIME - 300_001, EVENT_TIME))
    }

    @Test fun freshAndFutureEventsDoNotNeedDelayedReplayReview() {
        assertFalse(NotificationReplayPolicy.needsReview(EVENT_TIME, EVENT_TIME))
        assertFalse(NotificationReplayPolicy.needsReview(EVENT_TIME + 1, EVENT_TIME))
    }
}
