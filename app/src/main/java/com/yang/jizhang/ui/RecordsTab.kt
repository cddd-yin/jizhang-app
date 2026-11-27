package com.yang.jizhang.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yang.jizhang.data.TxEntity
import com.yang.jizhang.util.CategoryStore
import java.text.SimpleDateFormat
import java.util.Calendar

/**
 * 明细页：月份切换 + 搜索（备注/分类/来源）+ 分类筛选 + 按日分组账单。
 * 日分组头带当日支/收小计并吸顶，组内为彩色圆徽交易行。
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun RecordsTab(
    txs: List<TxEntity>,
    contentPad: PaddingValues,
    year: Int,
    month: Int,
    onMonthChange: (Int, Int) -> Unit,
    onItemClick: (TxEntity) -> Unit,
    onArchive: (TxEntity) -> Unit,
) {
    val context = LocalContext.current
    val language = LocalVoyagerLanguage.current
    val voyager = LocalJzStyle.current == JzStyle.VOYAGER
    val showOverview = voyager && WindowInsets.ime.getBottom(LocalDensity.current) == 0
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var categoryFilter by rememberSaveable { mutableStateOf("") }
    val allCategories = remember(txs) { CategoryStore.all(context) }
    val filtered = remember(txs, searchQuery, categoryFilter, language) {
        val q = searchQuery.trim()
        txs.filter { tx ->
            val matchQuery = q.isEmpty() ||
                tx.note.contains(q, ignoreCase = true) ||
                tx.category.contains(q, ignoreCase = true) ||
                (language == VoyagerLanguage.ENGLISH && language.category(tx.category).contains(q, ignoreCase = true)) ||
                tx.source.contains(q, ignoreCase = true)
            val matchCategory = categoryFilter.isEmpty() || tx.category == categoryFilter
            matchQuery && matchCategory
        }
    }
    val expenseTotal = filtered.sumOf { if (it.isIncome) 0L else it.amountCents }
    val incomeTotal = filtered.sumOf { if (it.isIncome) it.amountCents else 0L }

    Column(
        // 键盘弹出时列表收缩到可见区（v3.5.0）
        Modifier.fillMaxSize().statusBarsPadding().imePadding(),
    ) {
        // 顶部：大标题 + 远旅小提琴实绘陈列 + 月份切换 + 搜索
        Column(Modifier.padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(10.dp))
            val title = language("账单", "Transactions")
            if (voyager) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PageTitle(title, Modifier.weight(1f).semantics { heading() })
                    androidx.compose.foundation.Image(
                        painter = androidx.compose.ui.res.painterResource(com.yang.jizhang.R.drawable.r99_voyager_violin),
                        contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                        modifier = Modifier.height(34.dp),
                    )
                }
            } else PageTitle(title)
            Spacer(Modifier.height(10.dp))
            val previousMonth = { if (month == 1) onMonthChange(year - 1, 12) else onMonthChange(year, month - 1) }
            val nextMonth = { if (month == 12) onMonthChange(year + 1, 1) else onMonthChange(year, month + 1) }
            if (showOverview) {
                VoyagerMonthOverview(
                    period = language.month(year, month),
                    expense = expenseTotal,
                    income = incomeTotal,
                    count = filtered.size,
                    onPrevious = previousMonth,
                    onNext = nextMonth,
                )
            } else if (!voyager) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MonthSwitcher(language.month(year, month), previousMonth, nextMonth)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "支 ${fmtCents(expenseTotal)} · 收 ${fmtCents(incomeTotal)}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            SearchField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            // 分类筛选（支持自定义分类）：横向筛选条，与搜索叠加过滤
            LazyRow(horizontalArrangement = Arrangement.spacedBy(if (voyager) 14.dp else 6.dp)) {
                item {
                    FilterChip(language("全部", "All"), categoryFilter.isEmpty()) { categoryFilter = "" }
                }
                items(allCategories.size) { i ->
                    val cat = allCategories[i]
                    FilterChip(language.category(cat), categoryFilter == cat) {
                        categoryFilter = if (categoryFilter == cat) "" else cat
                    }
                }
            }
            if (voyager) {
                HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outline)
            }
            Spacer(Modifier.height(2.dp))
        }

        // 分组列表
        val groups = remember(filtered, language) { groupByDay(filtered, language) }
        val timeFmt = remember(language) { SimpleDateFormat("HH:mm", language.locale) }
        val powerSaving = LocalPowerSaving.current
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = if (voyager) 20.dp else 16.dp,
                end = if (voyager) 20.dp else 16.dp,
                top = 4.dp,
                bottom = contentPad.calculateBottomPadding() + 96.dp,
            ),
        ) {
            if (filtered.isEmpty()) {
                item(key = "empty") {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = cardShape(),
                        border = cardBorder(),
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    ) {
                        if (searchQuery.isBlank() && categoryFilter.isBlank()) {
                            EmptyState(
                                language("本月暂无记录", "No transactions this month"),
                                language("点右下角 + 记一笔，支付后也会自动记录",
                                    "Tap + to add a transaction, or let payment notifications add it automatically"),
                            )
                        } else {
                            EmptyState(
                                language("没有匹配的记录", "No matching transactions"),
                                language("试试清空搜索或分类筛选", "Try clearing the search or category filter"),
                            )
                        }
                    }
                }
            }
            groups.forEach { g ->
                // 日期头吸顶（v3.13.0）：滚动时贴在列表顶，长列表随时知道在哪天
                stickyHeader(key = "head_${g.key}") {
                    if (voyager) {
                        VoyagerDayHeading(g)
                    } else {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.background)
                                .padding(start = 6.dp, end = 6.dp, top = 12.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                g.label,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            if (g.expense > 0) {
                                Text("支 ${fmtCents(g.expense)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (g.income > 0) {
                                Spacer(Modifier.width(10.dp))
                                Text("收 ${fmtCents(g.income)}", fontSize = 12.sp, color = incomeColor())
                            }
                        }
                    }
                }
                item(key = "card_${g.key}") {
                    if (voyager) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .then(if (powerSaving) Modifier else Modifier.animateItem()),
                        ) {
                            g.items.forEachIndexed { i, tx ->
                                val tStr = timeFmt.format(tx.time)
                                val meta = if (tx.source == "手动") tStr else "$tStr · ${language.sourceLabel(tx.source)}"
                                Reverse99PaperSlipRow(
                                    index = i,
                                    tx = tx,
                                    metaLabel = meta,
                                    onClick = { onItemClick(tx) },
                                    onArchive = { onArchive(tx) },
                                )
                            }
                        }
                    } else {
                        val shape = cardShape()
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = shape,
                            border = cardBorder(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .shadow(cardElevation(), shape)
                                .then(if (powerSaving) Modifier else Modifier.animateItem()),
                        ) {
                            Column {
                                g.items.forEachIndexed { i, tx ->
                                    TxRow(
                                        tx = tx,
                                        showDivider = i < g.items.lastIndex,
                                        onClick = { onItemClick(tx) },
                                        onArchive = { onArchive(tx) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 极简无框月度概览：直接浮在暖炭底上，遵循 1999 官方减法留白 */
@Composable
private fun VoyagerMonthOverview(
    period: String,
    expense: Long,
    income: Long,
    count: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val language = LocalVoyagerLanguage.current
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MonthSwitcher(period, onPrevious, onNext)
            Spacer(Modifier.weight(1f))
            Text(
                language("共 $count 笔", "$count items"),
                fontSize = 11.sp,
                letterSpacing = 0.6.sp,
                color = scheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            VoyagerMonthAmount(language("支出", "Expenses"), expense, Modifier.weight(1f))
            VoyagerMonthAmount(language("收入", "Income"), income, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(thickness = 0.6.dp, color = scheme.outline)
    }
}

@Composable
private fun VoyagerMonthAmount(label: String, amount: Long, modifier: Modifier) {
    Column(modifier) {
        Text(label, fontSize = 11.sp, letterSpacing = 0.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(2.dp))
        Text(
            fmtCents(amount),
            style = MaterialTheme.typography.displaySmall,
            fontSize = 20.sp,
            fontFamily = MaterialTheme.typography.displayMedium.fontFamily,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun VoyagerDayHeading(group: DayGroup) {
    val scheme = MaterialTheme.colorScheme
    val language = LocalVoyagerLanguage.current
    Column(
        Modifier.fillMaxWidth().background(scheme.background)
            .padding(top = 14.dp, bottom = 6.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                group.label,
                fontSize = 14.sp,
                fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
                color = scheme.onBackground,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (group.expense > 0) {
                    Text(
                        language("支 ${fmtCents(group.expense)}", "Out ${fmtCents(group.expense)}"),
                        fontSize = 11.sp,
                        textAlign = TextAlign.End,
                        color = scheme.onSurfaceVariant,
                    )
                }
                if (group.income > 0) {
                    Text(
                        language("收 ${fmtCents(group.income)}", "In ${fmtCents(group.income)}"),
                        fontSize = 11.sp,
                        textAlign = TextAlign.End,
                        color = incomeColor(),
                    )
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        HorizontalDivider(thickness = 0.5.dp, color = scheme.outline)
    }
}

private data class DayGroup(val key: Int, val label: String, val items: List<TxEntity>, val expense: Long, val income: Long)

private fun groupByDay(txs: List<TxEntity>, language: VoyagerLanguage): List<DayGroup> {
    val dayFormat = SimpleDateFormat(language("M月d日 EEEE", "EEE, MMM d"), language.locale)
    return txs
        .groupBy { dayKey(it.time) }
        .map { (key, list) ->
            DayGroup(
                key = key,
                label = dayFormat.format(list.first().time),
                items = list,
                expense = list.sumOf { if (it.isIncome) 0L else it.amountCents },
                income = list.sumOf { if (it.isIncome) it.amountCents else 0L },
            )
        }
        .sortedByDescending { it.items.first().time }
}

private fun dayKey(millis: Long): Int {
    val c = Calendar.getInstance().apply { timeInMillis = millis }
    return c.get(Calendar.YEAR) * 10000 + c.get(Calendar.MONTH) * 100 + c.get(Calendar.DAY_OF_MONTH)
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val voyager = LocalJzStyle.current == JzStyle.VOYAGER
    if (voyager) {
        val signal = voyagerSignalColor()
        Column(
            modifier = Modifier
                .clickable {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    onClick()
                }
                .padding(top = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                label,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier
                    .width(if (selected) 20.dp else 0.dp)
                    .height(2.dp)
                    .background(signal),
            )
        }
    } else {
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                .clickable {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    onClick()
                }
                .padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = LocalVoyagerLanguage.current
    val voyager = LocalJzStyle.current == JzStyle.VOYAGER
    Surface(
        color = if (voyager) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
        shape = if (voyager) Reverse99CutShape else MaterialTheme.shapes.medium,
        border = if (voyager) BorderStroke(0.65.dp, MaterialTheme.colorScheme.outlineVariant) else null,
        modifier = modifier,
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            androidx.compose.foundation.text.BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty()) {
                            Text(
                                language("搜索备注 / 分类 / 来源", "Search notes, category, or source"),
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        inner()
                    }
                },
            )
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }, modifier = Modifier.size(28.dp)) {
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = language("清空", "Clear search"),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
