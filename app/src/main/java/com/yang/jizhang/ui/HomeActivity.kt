package com.yang.jizhang.ui

import android.content.Context
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yang.jizhang.data.TxEntity
import com.yang.jizhang.engine.keepalive.ListenerHealth
import java.util.Calendar

internal fun LazyListScope.homeStatusEntries(
    context: Context,
    language: VoyagerLanguage,
    screenTracking: Boolean,
    listenerState: ListenerHealth.DisplayState,
    pendingCount: Int,
    onOpenReview: () -> Unit,
) {
    if (!screenTracking && listenerState != ListenerHealth.DisplayState.CONNECTED) {
        item(key = "banner") {
            StatusBanner(
                state = listenerState,
                onClick = {
                    if (listenerState == ListenerHealth.DisplayState.NEED_PERMISSION) {
                        openListenerSettings(context)
                    } else {
                        forceReconnect(context)
                    }
                },
                modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 10.dp),
            )
        }
    }

    if (pendingCount > 0) {
        item(key = "pending_bills") {
            Surface(
                onClick = onOpenReview,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 10.dp),
            ) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(language("$pendingCount 条待确认账单", "Pending review: $pendingCount"), fontWeight = FontWeight.SemiBold)
                        Text(language("核对金额和收支后入账", "Check amount and type before saving."), style = MaterialTheme.typography.bodySmall)
                    }
                    Text(language("查看 ›", "Review ›"), fontSize = 13.sp)
                }
            }
        }
    }
}

internal fun LazyListScope.homeRecentEntries(
    recent: List<TxEntity>,
    voyager: Boolean,
    language: VoyagerLanguage,
    onGoRecords: () -> Unit,
    onEdit: (TxEntity) -> Unit,
    onArchive: (TxEntity) -> Unit,
) {
    // ── 近期流水（Voyager：100% 还原 1999 官方任务清单「左暗底大序号 01/02 + 右暖米白纸条」） ──
    item(key = "recent_label") {
        if (voyager) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 16.dp, top = 18.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    language("近期流水", "Recent entries"),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = 0.6.sp,
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                Text(
                    language("全部账单 ›", "All ›"),
                    fontSize = 12.sp,
                    color = voyagerSignalColor(),
                    modifier = Modifier
                        .clickable(role = Role.Button, onClick = onGoRecords)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                )
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    language("最近交易", "Recent activity"),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    language("全部 ›", "See all ›"),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable(onClick = onGoRecords).padding(4.dp),
                )
            }
        }
    }
    if (recent.isEmpty()) {
        item(key = "recent_empty") {
            val shape = cardShape()
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = shape,
                border = cardBorder(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    .shadow(cardElevation(), shape),
            ) {
                EmptyState(
                    language("还没有记录", "No transactions yet"),
                    if (voyager) language("点上方橙色 + 记一笔，支付后也会自动记录", "Tap + above to add a transaction, or let payments record automatically.")
                    else language("点右下角 + 记一笔，支付后也会自动记录", "Tap + to add a transaction. Payments may also be recorded automatically."),
                )
            }
        }
    } else if (voyager) {
        item(key = "recent_card") {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
                recent.forEachIndexed { i, tx ->
                    val day = remember(tx.id, language) { formatDay(tx.time, language) }
                    Reverse99PaperSlipRow(
                        index = i,
                        tx = tx,
                        metaLabel = day,
                        onClick = { onEdit(tx) },
                        onArchive = { onArchive(tx) },
                    )
                }
            }
        }
    } else {
        item(key = "recent_card") {
            val shape = cardShape()
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = shape,
                border = cardBorder(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    .shadow(cardElevation(), shape),
            ) {
                Column {
                    recent.forEachIndexed { i, tx ->
                        val day = remember(tx.id, language) { formatDay(tx.time, language) }
                        TxRow(
                            tx = tx,
                            showDivider = i < recent.lastIndex,
                            onClick = { onEdit(tx) },
                            subLabel = day,
                            onArchive = { onArchive(tx) },
                        )
                    }
                }
            }
        }
    }
}

private fun formatDay(millis: Long, language: VoyagerLanguage): String {
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    val now = Calendar.getInstance()
    if (language == VoyagerLanguage.ENGLISH) {
        val today = cal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
            cal.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
        return java.text.SimpleDateFormat(if (today) "'Today' HH:mm" else "MMM d HH:mm", language.locale).format(millis)
    }
    return when {
        cal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
            cal.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR) -> "今天 " +
            "%02d:%02d".format(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
        else -> "%d月%d日".format(cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH)) +
            " %02d:%02d".format(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
    }
}
