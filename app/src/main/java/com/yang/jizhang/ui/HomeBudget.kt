package com.yang.jizhang.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yang.jizhang.R
import com.yang.jizhang.data.BudgetEntity
import com.yang.jizhang.data.TxEntity
import com.yang.jizhang.util.Periods

/**
 * 1999 极简无盒月度预算细横条（复刻角色界面左下「信任度 32%」进度条，彻底告别丑大盒子）。
 */
@Composable
internal fun VoyagerQuotaStrip(
    budgets: List<BudgetEntity>,
    budgetTxs: List<TxEntity>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = LocalVoyagerLanguage.current
    val scheme = MaterialTheme.colorScheme
    val signal = voyagerSignalColor()

    class Progress(val budget: BudgetEntity, val spent: Long)
    val progresses = remember(budgets, budgetTxs) {
        budgets.map { b ->
            val win = Periods.currentWindow(b.period)
            val spent = budgetTxs
                .filter { !it.isIncome && it.time in win[0] until win[1] }
                .filter { b.category.isEmpty() || it.category == b.category }
                .sumOf { it.amountCents }
            Progress(b, spent)
        }
    }
    val total = progresses.firstOrNull { it.budget.category.isEmpty() }
    val cats = progresses.filter { it.budget.category.isNotEmpty() }

    Column(
        modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        HorizontalDivider(thickness = 0.6.dp, color = scheme.outline)
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.r99_coin_clear_drop),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(17.dp),
            )
            Text(
                language("月度预算", "Budget"),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.6.sp,
                ),
                color = scheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            Text(
                language("管理 ›", "Manage ›"),
                fontSize = 12.sp,
                color = signal,
            )
        }
        Spacer(Modifier.height(10.dp))
        if (progresses.isEmpty()) {
            Text(
                language("尚未设定预算，点此配置月度或分类额度", "Tap to configure a monthly or category budget."),
                fontSize = 12.sp,
                color = scheme.onSurfaceVariant,
            )
        } else {
            if (total != null) {
                val over = total.spent > total.budget.amountCents
                val remaining = total.budget.amountCents - total.spent
                val frac = if (total.budget.amountCents > 0L) (total.spent.toFloat() / total.budget.amountCents).coerceIn(0f, 1f) else 0f
                val pct = (frac * 100f).toInt()
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    Text(
                        if (over) language("已超支 ${fmtCents(-remaining)}", "Over ${fmtCents(-remaining)}")
                        else language("剩余 ${fmtCents(remaining)}", "${fmtCents(remaining)} left"),
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 18.sp),
                        color = if (over) expenseColor() else scheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "$pct%",
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 14.sp),
                        color = if (over) expenseColor() else signal,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(3.dp).background(scheme.surfaceVariant)) {
                    Box(
                        Modifier
                            .fillMaxWidth(frac)
                            .height(3.dp)
                            .background(if (over) expenseColor() else signal),
                    )
                }
                Spacer(Modifier.height(6.dp))
                val advice = remember(total.budget, total.spent) {
                    com.yang.jizhang.util.BudgetAdvisor.advise(total.budget, total.spent)
                }
                Text(
                    language.budgetAdvice(advice),
                    fontSize = 11.sp,
                    color = scheme.onSurfaceVariant,
                )
            }
            if (cats.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                cats.forEach { p ->
                    val over = p.spent > p.budget.amountCents
                    val frac = if (p.budget.amountCents > 0L) (p.spent.toFloat() / p.budget.amountCents).coerceIn(0f, 1f) else 0f
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            language.category(p.budget.category),
                            fontSize = 12.sp,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.width(62.dp),
                        )
                        Box(Modifier.weight(1f).height(2.5.dp).background(scheme.surfaceVariant)) {
                            Box(
                                Modifier
                                    .fillMaxWidth(frac)
                                    .height(2.5.dp)
                                    .background(if (over) expenseColor() else R99Sage),
                            )
                        }
                        Text(
                            "${fmtCents(p.spent)} / ${fmtCents(p.budget.amountCents)}",
                            style = MaterialTheme.typography.displaySmall.copy(fontSize = 11.sp),
                            color = if (over) expenseColor() else scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** 预算卡（v3.1）：总预算半圆仪表 + 分类/周期预算进度条，无预算引导设置 */
@Composable
internal fun BudgetCard(
    budgets: List<BudgetEntity>,
    budgetTxs: List<TxEntity>,
    monthLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = LocalVoyagerLanguage.current
    val voyager = LocalJzStyle.current == JzStyle.VOYAGER
    val shape = cardShape()
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = shape,
        border = cardBorder(),
        modifier = modifier.fillMaxWidth().shadow(cardElevation(), shape),
    ) {
        Column(
            Modifier.clickable(onClick = onClick).padding(vertical = 16.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    language("预算", "Budgets"),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(monthLabel, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            class Progress(val budget: BudgetEntity, val spent: Long)
            val progresses = remember(budgets, budgetTxs) {
                budgets.map { b ->
                    val win = Periods.currentWindow(b.period)
                    val spent = budgetTxs
                        .filter { !it.isIncome && it.time in win[0] until win[1] }
                        .filter { b.category.isEmpty() || it.category == b.category }
                        .sumOf { it.amountCents }
                    Progress(b, spent)
                }
            }
            val total = progresses.firstOrNull { it.budget.category.isEmpty() }
            val cats = progresses.filter { it.budget.category.isNotEmpty() }

            if (progresses.isEmpty()) {
                if (voyager) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                language("设置预算", "Set a budget"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                language("去设置 ›", "Set up ›"),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = voyagerSignalColor(),
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            language("总预算或分类预算，每月 / 每周自动重置", "Set an overall or category budget that resets weekly or monthly"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Spacer(Modifier.height(6.dp))
                    Text(language("设置预算", "Set a budget"), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        language("总预算或分类预算，每月 / 每周自动重置", "Set an overall or category budget that resets weekly or monthly"),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 18.dp),
                    )
                    Spacer(Modifier.height(6.dp))
                }
            } else {
                // 总预算仪表（任意周期）
                if (total != null) {
                    val over = total.spent > total.budget.amountCents
                    val remaining = total.budget.amountCents - total.spent
                    Box(
                        Modifier.fillMaxWidth().padding(horizontal = 34.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BudgetGauge(
                            usedFraction = total.spent.toFloat() / total.budget.amountCents,
                            progressColor = if (over) expenseColor() else if (voyager) voyagerSignalColor() else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth().height(96.dp),
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                language("总预算 · ", "Overall budget · ") + language.periodLabel(total.budget.period) + (if (over) language(" · 已超支", " · Over budget") else ""),
                                fontSize = 12.sp,
                                color = if (over) expenseColor() else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                fmtCents(if (over) -remaining else remaining),
                                style = MaterialTheme.typography.displaySmall,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (over) expenseColor() else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            language("已支 ${fmtCents(total.spent)}", "Spent ${fmtCents(total.spent)}"),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            language("预算 ${fmtCents(total.budget.amountCents)}", "Budget ${fmtCents(total.budget.amountCents)}"),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    // v5.1.0 内置算法建议行：日均可用 / 期末外推 / 超支预警
                    val advice = remember(total.budget, total.spent) {
                        com.yang.jizhang.util.BudgetAdvisor.advise(total.budget, total.spent)
                    }
                    Text(
                        language.budgetAdvice(advice),
                        fontSize = 12.sp,
                        color = when (advice.pace) {
                            com.yang.jizhang.util.BudgetAdvisor.Pace.OVER,
                            com.yang.jizhang.util.BudgetAdvisor.Pace.FAST,
                            -> expenseColor()
                            else -> MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                    )
                }
                // 分类/周期预算条
                if (cats.isNotEmpty()) {
                    Spacer(Modifier.height(if (total != null) 10.dp else 4.dp))
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        cats.forEach { p ->
                            val over = p.spent > p.budget.amountCents
                            val frac = if (p.budget.amountCents > 0) {
                                (p.spent.toFloat() / p.budget.amountCents).coerceIn(0f, 1f)
                            } else 0f
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CategoryCircle(p.budget.category, size = 26.dp)
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            language.category(p.budget.category),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            language("${Periods.label(p.budget.period)} · 已用 ${fmtCents(p.spent)} / ${fmtCents(p.budget.amountCents)}", "${language.periodLabel(p.budget.period)} · ${fmtCents(p.spent)} of ${fmtCents(p.budget.amountCents)}"),
                                            fontSize = 11.sp,
                                            color = if (over) expenseColor() else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Box(
                                        Modifier.fillMaxWidth().height(4.dp)
                                            .clip(if (voyager) Reverse99CutShape else RoundedCornerShape(2.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                    ) {
                                        Box(
                                            Modifier.fillMaxWidth(frac).height(4.dp)
                                                .clip(if (voyager) Reverse99CutShape else RoundedCornerShape(2.dp))
                                                .background(if (over) expenseColor() else MaterialTheme.colorScheme.primary),
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            language("管理预算 ›", "Manage budgets ›"),
                            fontSize = 12.sp,
                            color = if (voyager) voyagerSignalColor() else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.align(Alignment.End).padding(top = 6.dp),
                        )
                    }
                }
            }
        }
    }
}
