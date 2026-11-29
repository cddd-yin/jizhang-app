package com.yang.jizhang.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yang.jizhang.data.BudgetDao
import com.yang.jizhang.data.TxDao
import com.yang.jizhang.data.TxEntity
import com.yang.jizhang.engine.keepalive.ListenerHealth
import com.yang.jizhang.util.Periods
import java.time.YearMonth
import java.util.Calendar

private const val VOYAGER_RECENT_LIMIT = 5

/**
 * 账本首页：结余大卡 + 预算区（总预算仪表 + 分类/周期预算条）+ 最近交易。
 * 恒显当前自然月；跨月浏览在「明细 / 统计」进行。
 */
@Composable
fun HomeTab(
    dao: TxDao,
    budgetDao: BudgetDao,
    contentPad: PaddingValues,
    listenerState: ListenerHealth.DisplayState,
    screenTracking: Boolean,
    pendingCount: Int,
    onAdd: () -> Unit,
    onOpenReview: () -> Unit,
    onEdit: (TxEntity) -> Unit,
    onGoRecords: () -> Unit,
    onOpenIssue: (Int, Int) -> Unit,
    onOpenBudgets: () -> Unit,
    onArchive: (TxEntity) -> Unit,
) {
    val context = LocalContext.current
    val language = LocalVoyagerLanguage.current
    val voyager = LocalJzStyle.current == JzStyle.VOYAGER

    // 「本月」随日历翻转（v3.6.0 修复：跨月零点后结余/预算仍停在旧月的粘滞问题）
    var dayStamp by remember { mutableIntStateOf(currentDayStamp()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60_000)
            dayStamp = currentDayStamp()
        }
    }
    val monthStamp = dayStamp / 100
    val yearNow = monthStamp / 100
    val monthNow = monthStamp % 100
    val monthLabel = language.month(yearNow, monthNow)

    // 当前自然月全量流水（结余口径）与最近交易（列表口径）分开取
    val monthRange = remember(monthStamp) { com.yang.jizhang.CategoryRules.monthRange(yearNow, monthNow) }
    val monthTxs by dao.watchRange(monthRange[0], monthRange[1] - 1)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val recentLimit = if (voyager) VOYAGER_RECENT_LIMIT else 8
    val recentFlow = remember(dao, recentLimit) { dao.watchRecent(recentLimit) }
    val recent by recentFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    // 预算（v3.1）：启用中的预算列表 + 最早窗口起的流水（各预算按自己的当前窗口求已用）
    val budgets by budgetDao.watchEnabled().collectAsStateWithLifecycle(initialValue = emptyList())
    val earliestWinStart = remember(budgets) {
        budgets.minOfOrNull { Periods.currentWindow(it.period)[0] } ?: monthRange[0]
    }
    val budgetTxs by dao.watchSince(earliestWinStart).collectAsStateWithLifecycle(initialValue = emptyList())

    val expenseTotal = monthTxs.sumOf { if (it.isIncome) 0L else it.amountCents }
    val incomeTotal = monthTxs.sumOf { if (it.isIncome) it.amountCents else 0L }
    val dailyExpenses = remember(voyager, monthStamp, monthTxs) {
        if (!voyager) emptyList() else {
            val days = MutableList(YearMonth.of(yearNow, monthNow).lengthOfMonth()) { 0L }
            val calendar = Calendar.getInstance()
            for (tx in monthTxs) {
                if (tx.isIncome) continue
                calendar.timeInMillis = tx.time
                if (calendar.get(Calendar.YEAR) == yearNow && calendar.get(Calendar.MONTH) + 1 == monthNow) {
                    val index = calendar.get(Calendar.DAY_OF_MONTH) - 1
                    days[index] += tx.amountCents
                }
            }
            days
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = if (voyager) 0.dp else contentPad.calculateTopPadding(),
            bottom = contentPad.calculateBottomPadding() + if (voyager) 32.dp else 96.dp,
        ),
    ) {
        item(key = "header") {
            if (voyager) {
                VoyagerHomeHeader(
                    yearNow = yearNow,
                    monthNow = monthNow,
                    period = monthLabel,
                    income = incomeTotal,
                    expense = expenseTotal,
                    dailyExpenses = dailyExpenses,
                    today = dayStamp % 100,
                    onAdd = onAdd,
                    onOpen = { onOpenIssue(yearNow, monthNow) },
                )
            } else {
                Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
                    PageTitle(language("账本", "Ledger"))
                    Spacer(Modifier.height(2.dp))
                    Text(
                        language("$monthLabel · 花完钱自动记账", "$monthLabel · Automatic tracking"),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        homeStatusEntries(
            context = context,
            language = language,
            screenTracking = screenTracking,
            listenerState = listenerState,
            pendingCount = pendingCount,
            onOpenReview = onOpenReview,
        )

        // ── 本月结余大卡（v3.13.0：主题渐变强调卡，皮肤联动） ──
        if (!voyager) item(key = "balance") {
            val style = LocalJzStyle.current
            val scheme = MaterialTheme.colorScheme
            val accent = scheme.primary
            val onAccent = scheme.onPrimary
            val flat = style.usesFlatBalance
            val cardText = if (flat) scheme.onSurface else onAccent
            val shadow = if (flat) 0.dp else 8.dp
            Surface(
                shape = MaterialTheme.shapes.large,
                color = if (flat) scheme.surface else Color.Transparent,
                border = if (flat) androidx.compose.foundation.BorderStroke(1.dp, scheme.outlineVariant) else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .shadow(shadow, MaterialTheme.shapes.large),
            ) {
                val fill = if (flat) Modifier else Modifier.background(
                    androidx.compose.ui.graphics.Brush.linearGradient(
                        listOf(accent, accent.copy(alpha = 0.9f).compositeOver(scheme.background)),
                    ),
                    MaterialTheme.shapes.large,
                )
                Column(fill.padding(if (style == JzStyle.ORIGIN_OS) 22.dp else 18.dp)) {
                    Text(
                        language("本月结余", "Monthly balance"),
                        fontSize = 13.sp,
                        color = cardText.copy(alpha = 0.85f),
                    )
                    Spacer(Modifier.height(4.dp))
                    val balance = incomeTotal - expenseTotal
                    AnimatedAmountText(
                        cents = balance,
                        fontSize = if (style == JzStyle.ORIGIN_OS) 42.sp else 36.sp,
                        color = cardText,
                    )
                    Spacer(Modifier.height(14.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(cardText.copy(alpha = 0.25f)),
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FlowStat(
                            icon = { Icon(Icons.Rounded.ArrowUpward, null, tint = cardText, modifier = Modifier.size(16.dp)) },
                            iconBg = cardText.copy(alpha = 0.16f),
                            label = language("收入", "Income"),
                            amount = fmtCents(incomeTotal),
                            amountColor = cardText,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            Modifier
                                .width(0.5.dp)
                                .height(34.dp)
                                .background(cardText.copy(alpha = 0.25f)),
                        )
                        FlowStat(
                            icon = { Icon(Icons.Rounded.ArrowDownward, null, tint = cardText, modifier = Modifier.size(16.dp)) },
                            iconBg = cardText.copy(alpha = 0.16f),
                            label = language("支出", "Expenses"),
                            amount = fmtCents(expenseTotal),
                            amountColor = cardText,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // ── 预算区（总预算仪表 + 分类/周期预算条） ──
        if (!voyager) item(key = "budget") {
            BudgetCard(
                budgets = budgets,
                budgetTxs = budgetTxs,
                monthLabel = monthLabel,
                onClick = onOpenBudgets,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }

        homeRecentEntries(
            recent = recent,
            voyager = voyager,
            language = language,
            onGoRecords = onGoRecords,
            onEdit = onEdit,
            onArchive = onArchive,
        )
        // ── 预算区：Voyager 复刻 1999 角色信任度极简无盒细横条（不做花哨大圆盘盒子！） ──
        if (voyager) {
            item(key = "budget") {
                VoyagerQuotaStrip(
                    budgets = budgets,
                    budgetTxs = budgetTxs,
                    onClick = onOpenBudgets,
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 8.dp),
                )
            }
        }
    }
}

private fun currentDayStamp(): Int {
    val c = Calendar.getInstance()
    return c.get(Calendar.YEAR) * 10_000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)
}

@Composable
private fun FlowStat(
    icon: @Composable () -> Unit,
    iconBg: Color,
    label: String,
    amount: String,
    amountColor: Color,
    modifier: Modifier = Modifier,
) {
    Row(modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(30.dp).background(iconBg, CircleShape),
            contentAlignment = Alignment.Center,
        ) { icon() }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(amount, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = amountColor)
        }
    }
}
