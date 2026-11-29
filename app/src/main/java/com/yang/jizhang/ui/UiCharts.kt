package com.yang.jizhang.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yang.jizhang.data.TxEntity
import java.util.Calendar

// ── 消费日历热力图（v3.10.0，GitHub 贡献图风格） ──

/**
 * 某月按日支出热力（v4.3.0 改正宗 GitHub 贡献图形式）：
 * 每行一周，圆形日期按支出金额分色，今日描边。
 */
@Composable
fun ExpenseCalendar(
    year: Int,
    month1: Int,
    txs: List<TxEntity>,
    modifier: Modifier = Modifier,
) {
    val language = LocalVoyagerLanguage.current
    val accent = MaterialTheme.colorScheme.primary
    val faint = MaterialTheme.colorScheme.surfaceVariant
    val voyager = LocalJzStyle.current == JzStyle.VOYAGER
    val signal = voyagerSignalColor()
    val cellShape = if (voyager) Reverse99CutShape else CircleShape
    val daySpend = remember(txs, year, month1) {
        val cal = Calendar.getInstance()
        txs.asSequence()
            .filter { !it.isIncome }
            .groupBy { tx ->
                cal.timeInMillis = tx.time
                cal.get(Calendar.DAY_OF_MONTH)
            }
            .mapValues { (_, list) -> list.sumOf { it.amountCents } to list.size }
    }
    val weeks = remember(year, month1) { buildCalendarGrid(year, month1) }
    val maxSpend = remember(daySpend) { (daySpend.values.maxOfOrNull { it.first } ?: 0L).coerceAtLeast(1L) }
    val today = remember { Calendar.getInstance() }
    val isCurrentMonth = today.get(Calendar.YEAR) == year && today.get(Calendar.MONTH) + 1 == month1
    val todayDay = today.get(Calendar.DAY_OF_MONTH)
    var selectedDay by remember(year, month1) { mutableStateOf<Int?>(null) }

    // 五档色阶（无支出 → 主题色四档渐深）
    fun levelColor(spend: Long?): androidx.compose.ui.graphics.Color = when {
        spend == null || spend <= 0 -> faint.copy(alpha = 0.45f)
        spend <= maxSpend / 4 -> accent.copy(alpha = 0.30f)
        spend <= maxSpend / 2 -> accent.copy(alpha = 0.55f)
        spend <= maxSpend - maxSpend / 4 -> accent.copy(alpha = 0.80f)
        else -> accent
    }

    Column(modifier) {
        val days = if (language == VoyagerLanguage.ENGLISH) listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            else listOf("一", "二", "三", "四", "五", "六", "日")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            days.forEach {
                Text(it, fontSize = 11.sp, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(4.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            weeks.forEach { week ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    week.forEach { day ->
                        val spend = daySpend[day]?.first ?: 0L
                        val color = if (day == null) Color.Transparent else levelColor(spend)
                        val onColor = if (spend > 0L) readableOn(color.compositeOver(MaterialTheme.colorScheme.surface))
                            else MaterialTheme.colorScheme.onSurface
                        val isSelected = day != null && day == selectedDay
                        val isToday = day != null && isCurrentMonth && day == todayDay
                        Box(
                            Modifier.weight(1f).aspectRatio(1f).clip(cellShape).background(color)
                                .then(
                                    when {
                                        isSelected -> Modifier.border(2.dp, if (voyager) signal else MaterialTheme.colorScheme.onSurface, cellShape)
                                        isToday -> Modifier.border(1.5.dp, if (voyager) signal else accent, cellShape)
                                        else -> Modifier
                                    }
                                )
                                .then(
                                    if (day != null) Modifier.clickable {
                                        selectedDay = if (selectedDay == day) null else day
                                    } else Modifier
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (day != null) {
                                Text(
                                    day.toString(),
                                    color = onColor,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected || isToday) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
        // 选中日支出摘要 + 支出色阶图例
        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val detailText = selectedDay?.let { d ->
                val info = daySpend[d]
                if (info != null && info.first > 0L) {
                    language("${month1}月${d}日 · 支出 ${fmtCents(info.first)}（${info.second} 笔）",
                        "$month1/$d · ${fmtCents(info.first)} (${info.second})")
                } else {
                    language("${month1}月${d}日 · 无支出", "$month1/$d · No expenses")
                }
            } ?: language("点按日期查看当日支出", "Tap a day to inspect")
            Text(
                detailText,
                fontSize = 11.sp,
                fontWeight = if (selectedDay != null) FontWeight.Medium else FontWeight.Normal,
                color = if (selectedDay != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(language("少", "Less"), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(4.dp))
            listOf(0.45f, 0.30f, 0.55f, 0.80f, 1f).forEachIndexed { i, a ->
                Box(
                    Modifier
                        .padding(horizontal = 1.5.dp)
                        .size(9.dp)
                        .clip(cellShape)
                        .background(
                            if (i == 0) faint.copy(alpha = 0.45f)
                            else accent.copy(alpha = a)
                        ),
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(language("多", "More"), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** 构建某月日历网格：返回周列表（周一为第一列），月初/月末空位为 null */
private fun buildCalendarGrid(year: Int, month1: Int): List<List<Int?>> {
    val cal = Calendar.getInstance().apply {
        set(year, month1 - 1, 1, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstIso = cal.get(Calendar.DAY_OF_WEEK).let { if (it == Calendar.SUNDAY) 7 else it - 1 }
    val cells: List<Int?> = List(firstIso - 1) { null } + (1..daysInMonth).toList()
    val padded = cells + List((7 - cells.size % 7) % 7) { null }
    return padded.chunked(7)
}

// ── 图表数据 ──


data class ChartEntry(val label: String, val value: Double, val color: Color)

/** 趋势图保留分为单位的原始金额；每列都是可访问的选择项。 */
@Composable
internal fun ExpenseTrend(
    periods: List<Pair<String, Long>>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    annual: Boolean = false,
    asLine: Boolean = false,
) {
    val language = LocalVoyagerLanguage.current
    val active = periods.getOrNull(selectedIndex) ?: return
    val scheme = MaterialTheme.colorScheme
    val archive = LocalJzStyle.current == JzStyle.VOYAGER
    val max = (periods.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1L)
    Column(modifier) {
        val period = if (annual) language("${active.first} 年", active.first) else active.first
        Text(language("${period}支出", "$period spending"), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        Text(
            fmtCents(active.second),
            fontSize = 27.sp,
            style = MaterialTheme.typography.displayMedium,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurface,
        )
        Spacer(Modifier.height(10.dp))
        val signal = voyagerSignalColor()
        if (asLine) {
            val line = scheme.primary
            val grid = scheme.outlineVariant
            val latestSelect by androidx.compose.runtime.rememberUpdatedState(onSelect)
            val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current ==
                androidx.compose.ui.unit.LayoutDirection.Rtl
            Canvas(Modifier.fillMaxWidth().height(112.dp).pointerInput(periods.size, rtl) {
                detectTapGestures { position ->
                    if (size.width > 0) {
                        val index = (position.x / size.width * periods.size).toInt().coerceIn(periods.indices)
                        latestSelect(if (rtl) periods.lastIndex - index else index)
                    }
                }
            }) {
                val inset = 9.dp.toPx()
                val step = size.width / periods.size
                val chartHeight = (size.height - 2 * inset).coerceAtLeast(0f)
                repeat(3) { row ->
                    val y = inset + chartHeight * row / 2f
                    drawLine(grid, Offset(0f, y),
                        Offset(size.width, y), 1.dp.toPx())
                }
                val points = periods.mapIndexed { index, (_, cents) ->
                    Offset(
                        step * ((if (rtl) periods.lastIndex - index else index) + 0.5f),
                        inset + chartHeight * (1f - (cents.toDouble() / max).toFloat().coerceIn(0f, 1f)),
                    )
                }
                points.zipWithNext().forEach { (left, right) ->
                    drawLine(line, left, right, 2.dp.toPx())
                }
                points.forEachIndexed { index, point ->
                    val isSel = index == selectedIndex
                    drawCircle(if (isSel && archive) signal else line, (if (isSel) 4.5.dp else 2.5.dp).toPx(), point)
                }
            }
        }
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            periods.forEachIndexed { index, (label, cents) ->
                val selected = index == selectedIndex
                val activeBg = if (archive) {
                    signal.copy(alpha = if (LocalJzDark.current) 0.16f else 0.10f)
                } else scheme.primaryContainer
                Column(
                    Modifier.weight(1f).clip(if (archive) Reverse99CutShape else MaterialTheme.shapes.small)
                        .background(if (selected) activeBg else Color.Transparent)
                        .selectable(selected = selected, role = Role.RadioButton) { onSelect(index) }
                        .padding(horizontal = 3.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        label,
                        color = if (selected) (if (archive) signal else scheme.onPrimaryContainer) else scheme.onSurfaceVariant,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                    if (!asLine) Box(Modifier.fillMaxWidth().height(92.dp), contentAlignment = Alignment.BottomCenter) {
                        val fraction = (cents.toDouble() / max).toFloat().coerceIn(0f, 1f)
                        Box(
                            Modifier.fillMaxWidth(0.56f)
                                .height(if (cents > 0L) (84 * fraction).coerceAtLeast(4f).dp else 2.dp)
                                .background(
                                    if (selected && archive) signal else scheme.primary.copy(alpha = if (selected) 1f else 0.42f),
                                    if (archive) Reverse99CutShape else CircleShape,
                                ),
                        )
                    }
                }
            }
        }
    }
}

/** 饼图（环形） */
@Composable
fun PieChart(
    data: List<ChartEntry>,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
) {
    Canvas(modifier) {
        val total = data.sumOf { it.value }
        if (total <= 0.0) return@Canvas
        val stroke = Stroke(width = size.minDimension * 0.22f, cap = StrokeCap.Butt)
        val inset = if (filled) 2f else stroke.width / 2 + 2f
        val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
        var start = -90f
        // 留 2° 缝隙让分片可辨
        val gapSweep = if (!filled && data.size > 1) 3f else 0f
        data.forEach { e ->
            val sweep = (e.value / total * 360f).toFloat()
            if (sweep > gapSweep) {
                drawArc(
                    color = e.color,
                    startAngle = start + gapSweep / 2,
                    sweepAngle = if (filled) sweep else (sweep - gapSweep).coerceAtLeast(0.5f),
                    useCenter = filled,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = if (filled) androidx.compose.ui.graphics.drawscope.Fill else stroke,
                )
            }
            start += sweep
        }
    }
}

/** 半圆预算仪表：中间显示剩余/超支（Expenso Budget Overview 同款）；进度变化带补间动画（v3.3.0） */
@Composable
fun BudgetGauge(
    usedFraction: Float,
    modifier: Modifier = Modifier,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    progressColor: Color = MaterialTheme.colorScheme.primary,
) {
    val target = usedFraction.coerceIn(0f, 1f)
    val animated = if (LocalPowerSaving.current) null else {
        val animation = remember { Animatable(0f) }
        androidx.compose.runtime.LaunchedEffect(target) {
            animation.animateTo(target, tween(900, easing = FastOutSlowInEasing))
        }
        animation
    }
    Canvas(modifier) {
        val strokeW = size.minDimension * 0.14f
        val inset = strokeW / 2 + 2f
        val arcSize = Size(size.width - inset * 2, (size.height - inset * 2))
        val cap = StrokeCap.Round
        // 轨道：左端 180° → 右端 0°
        drawArc(
            color = trackColor,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(strokeW, cap = cap),
        )
        val frac = animated?.value ?: target
        if (frac > 0.005f) {
            drawArc(
                color = progressColor,
                startAngle = 180f,
                sweepAngle = 180f * frac,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(strokeW, cap = cap),
            )
        }
    }
}
