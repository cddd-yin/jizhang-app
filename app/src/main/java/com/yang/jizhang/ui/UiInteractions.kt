package com.yang.jizhang.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yang.jizhang.data.TxEntity
import com.yang.jizhang.engine.keepalive.ListenerHealth
import kotlin.math.roundToInt
import kotlin.math.roundToLong

// ── 月份切换（Expenso 顶部分段胶囊同款；Voyager 下为 1999 裁纸标尺框） ──

@Composable
fun MonthSwitcher(
    title: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val voyager = LocalJzStyle.current == JzStyle.VOYAGER
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = if (voyager) Reverse99CutShape else MaterialTheme.shapes.large,
        border = if (voyager) androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant) else null,
        modifier = modifier,
    ) {
        Row(
            Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SwitchChevron("‹", onPrev)
            Text(
                title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 10.dp),
            )
            SwitchChevron("›", onNext)
        }
    }
}

@Composable
private fun SwitchChevron(symbol: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(CircleShape)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
    }
}

// ── 状态横幅（自动记账监听状态） ──

@Composable
fun StatusBanner(
    state: ListenerHealth.DisplayState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = LocalVoyagerLanguage.current
    val needPermission = state == ListenerHealth.DisplayState.NEED_PERMISSION
    val tint = if (needPermission) expenseColor() else warnColor()
    Surface(
        color = tint.copy(alpha = 0.12f),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (needPermission) language("自动记账未开启，点此去授权", "Enable automatic tracking")
                else language("支付监听已断开，点此重新连接", "Reconnect payment notifications"),
                fontSize = 13.sp,
                color = tint,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            Text("›", fontSize = 17.sp, color = tint, fontWeight = FontWeight.SemiBold)
        }
    }
}

// ── 交易行（明细/最近列表通用） ──

/** 左滑仅露出归档操作，右滑收起。按账单 ID 隔离手势状态。 */
@Composable
fun TxRow(
    tx: TxEntity,
    showDivider: Boolean,
    onClick: () -> Unit,
    subLabel: String? = null,
    onArchive: (() -> Unit)? = null,
) = key(tx.id) {
    val language = LocalVoyagerLanguage.current
    val actionWidth = 80.dp
    val density = LocalDensity.current
    val limit = with(density) { actionWidth.toPx() }
    val fling = with(density) { 500.dp.toPx() }
    var revealed by remember { mutableFloatStateOf(0f) }
    val voyager = LocalJzStyle.current == JzStyle.VOYAGER
    val rowBg = if (voyager) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.surface
    Column {
        Box(Modifier.fillMaxWidth().clipToBounds()) {
            if (onArchive != null && revealed > 0f) {
                Box(
                    Modifier.align(Alignment.CenterEnd).matchParentSize()
                        .background(if (voyager) voyagerSignalColor() else MaterialTheme.colorScheme.primaryContainer),
                )
                Box(
                    Modifier.align(Alignment.CenterEnd).width(actionWidth).height(48.dp)
                        .clickable(role = Role.Button) {
                            revealed = 0f
                            onArchive()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        language("归档", "Archive"),
                        color = if (voyager) Color(0xFFFFF8EE) else MaterialTheme.colorScheme.onPrimaryContainer,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            val drag = if (onArchive != null) {
                Modifier.draggable(
                    state = rememberDraggableState { delta -> revealed = (revealed - delta).coerceIn(0f, limit) },
                    orientation = Orientation.Horizontal,
                    reverseDirection = androidx.compose.ui.platform.LocalLayoutDirection.current ==
                        androidx.compose.ui.unit.LayoutDirection.Rtl,
                    onDragStopped = { velocity ->
                        val threshold = limit / 2f
                        revealed = when {
                            velocity > fling -> 0f
                            velocity < -fling -> limit
                            revealed >= threshold -> limit
                            else -> 0f
                        }
                    },
                )
            } else Modifier
            Row(
                Modifier.fillMaxWidth()
                    .offset { IntOffset(-revealed.roundToInt(), 0) }
                    .then(drag)
                    .background(rowBg)
                    .clickable { if (revealed > 0f) revealed = 0f else onClick() }
                    .padding(horizontal = if (voyager) 4.dp else 14.dp, vertical = if (voyager) 11.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TxRowContent(tx, subLabel ?: "${language.category(tx.category)} · ${language.sourceLabel(tx.source)}")
            }
        }
        if (showDivider) {
            Box(
                Modifier.padding(start = if (voyager) 56.dp else 68.dp).fillMaxWidth().height(0.6.dp)
                    .background(MaterialTheme.colorScheme.outline),
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.TxRowContent(tx: TxEntity, subLabel: String) {
    val language = LocalVoyagerLanguage.current
    CategoryCircle(tx.category)
    Spacer(Modifier.width(12.dp))
    Column(Modifier.weight(1f)) {
        Text(
            tx.note.ifBlank { language.category(tx.category) },
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(subLabel, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text(
        fmtSigned(tx.amountCents, tx.isIncome),
        style = MaterialTheme.typography.displaySmall,
        fontWeight = FontWeight.SemiBold,
        color = if (tx.isIncome) incomeColor() else MaterialTheme.colorScheme.onSurface,
    )
}


// ── 滚动数字（金额变化时平滑滚动，v3.3.0） ──

@Composable
fun AnimatedAmountText(
    cents: Long,
    modifier: Modifier = Modifier,
    fontSize: androidx.compose.ui.unit.TextUnit = 34.sp,
    fontWeight: FontWeight = FontWeight.SemiBold,
    letterSpacing: androidx.compose.ui.unit.TextUnit = (-0.5).sp,
    color: Color = MaterialTheme.colorScheme.onSurface,
    fontFamily: androidx.compose.ui.text.font.FontFamily? = null,
) {
    // 分→显示值的 Long 转换器（animation-core 无内置 Long converter）
    val centsConverter = remember {
        object : androidx.compose.animation.core.TwoWayConverter<Long, androidx.compose.animation.core.AnimationVector1D> {
            override val convertToVector: (Long) -> androidx.compose.animation.core.AnimationVector1D = {
                androidx.compose.animation.core.AnimationVector1D(it.toFloat())
            }
            override val convertFromVector: (androidx.compose.animation.core.AnimationVector1D) -> Long = {
                it.value.roundToLong()
            }
        }
    }
    val shown = if (LocalPowerSaving.current) cents else {
        val animated = remember { Animatable(cents, centsConverter) }
        androidx.compose.runtime.LaunchedEffect(cents) {
            animated.animateTo(cents, tween(800, easing = FastOutSlowInEasing))
        }
        animated.value
    }
    Text(
        if (shown < 0) "−${fmtCents(shown)}" else fmtCents(shown),
        style = MaterialTheme.typography.displayLarge.copy(
            fontSize = fontSize,
            fontWeight = fontWeight,
            fontFamily = fontFamily ?: MaterialTheme.typography.displayMedium.fontFamily,
            letterSpacing = letterSpacing,
        ),
        color = color,
        modifier = modifier,
    )
}
