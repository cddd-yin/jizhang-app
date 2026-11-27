package com.yang.jizhang.engine

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.yang.jizhang.engine.keepalive.ListenerHealth
import com.yang.jizhang.engine.keepalive.ListenerRecovery
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * v4.0.0 引擎重写：支付通知监听服务（替代旧 PaymentListener，427 行精简为纯采集层）。
 * 职责收窄：只做采集与文本提纯（含聚合通知子项展开），业务全部交给 AutoBookEngine。
 */
class PaymentWatchService : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        val connectedAt = System.currentTimeMillis()
        val replaySince = ListenerHealth.priorReplayStart(this, connectedAt)
        val cutoff = NotificationReplayPolicy.cutoff(replaySince, connectedAt)
        AutoBookEngine.onListenerConnected(this)
        ListenerRecovery.cancel(this)
        Log.i(TAG, "connected")
        if (cutoff == null) return
        try {
            activeNotifications.orEmpty()
                .filter { it.postTime in cutoff..connectedAt }
                .sortedBy { it.postTime }
                .forEach { collect(it, recoveredAt = connectedAt) }
        } catch (_: RuntimeException) {
            Log.w(TAG, "active notification recovery unavailable")
        }
    }

    override fun onListenerDisconnected() {
        AutoBookEngine.onListenerDisconnected()
        ListenerRecovery.onDisconnected(this)
        Log.w(TAG, "disconnected")
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        if (ListenerHealth.isBinderConnected()) {
            AutoBookEngine.onListenerDisconnected()
            ListenerRecovery.onDisconnected(this)
        }
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        collect(sbn)
    }

    private fun collect(sbn: StatusBarNotification?, recoveredAt: Long? = null) {
        val n = sbn?.notification ?: return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return
        val extras = n.extras

        // 文本提纯：标题 + 正文 + 大文本（聚合通知的子项在大文本里）
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty().ifBlank {
            extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.joinToString("\n").orEmpty()
        }
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val body = when {
            bigText.isBlank() || bigText in text -> text
            text.isBlank() || text in bigText -> bigText
            else -> "$text\n$bigText"
        }
        val replayed = recoveredAt != null
        if (pkg == BillParser.VIVO_WALLET_PACKAGE) {
            WalletNotificationDiagnostics.record(applicationContext, sbn.postTime, "$title\n$body", replayed)
        }
        if (title.isBlank() && body.isBlank()) return

        val app = applicationContext
        val postTime = sbn.postTime
        val key = sbn.key
        val delayedReplay = recoveredAt != null && NotificationReplayPolicy.needsReview(postTime, recoveredAt)
        ingestScope.launch {
            try {
                val result = AutoBookEngine.ingest(
                    app, pkg, title, body, postTime, key,
                    delayedReplay = delayedReplay,
                )
                if (result != AutoBookEngine.NotificationResult.FILTERED) {
                    Log.i(TAG, "payment result=$result replayed=$replayed delayed=$delayedReplay")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Log.w(TAG, "ingest failed")
            }
        }
    }

    companion object {
        private const val TAG = "PaymentWatch"
        // A listener rebind can replace the service while an accepted notification is being saved.
        private val ingestScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
