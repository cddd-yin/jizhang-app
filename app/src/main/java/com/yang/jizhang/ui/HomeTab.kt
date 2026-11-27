package com.yang.jizhang.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yang.jizhang.R
import com.yang.jizhang.data.BudgetDao
import com.yang.jizhang.data.BudgetEntity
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

internal val VoyagerGold = Color(0xFFE5C38A)
internal val VoyagerIvory = Color(0xFFF6F0FC)

@Composable
private fun VoyagerHomeHeader(
    yearNow: Int,
    monthNow: Int,
    period: String,
    income: Long,
    expense: Long,
    dailyExpenses: List<Long>,
    today: Int,
    onAdd: () -> Unit,
    onOpen: () -> Unit,
) {
    val language = LocalVoyagerLanguage.current
    val scheme = MaterialTheme.colorScheme
    val dark = LocalJzDark.current
    val signal = voyagerSignalColor()
    val balance = income - expense

    Column(Modifier.fillMaxWidth()) {
        // ── 1. 纯正 1999 构成主义静物档案头景（无人物立绘：星轨细线 + 孤立小提琴静物 + 星芒 + 官方烧赭橙脉冲签名） ──
        Box(
            Modifier
                .fillMaxWidth()
                .height(210.dp)
                .background(if (dark) Color(0xFF131211) else Color(0xFF1A1918)),
        ) {
            // 极淡胶片暗房肌理底纹
            Image(
                painter = painterResource(R.drawable.r99_tex_dark_canvas),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.90f,
                modifier = Modifier.fillMaxSize(),
            )
            // 构成主义细线星轨与坐标刻度（纯几何克制排印，不画廉价粗框）
            Canvas(Modifier.fillMaxSize()) {
                val cx = size.width * 0.78f
                val cy = size.height * 0.50f
                val r1 = size.height * 0.44f
                val r2 = size.height * 0.64f
                val brass = R99Brass.copy(alpha = 0.20f)
                val faint = R99Brass.copy(alpha = 0.10f)
                drawCircle(brass, radius = r1, center = Offset(cx, cy), style = Stroke(0.7.dp.toPx()))
                drawCircle(faint, radius = r2, center = Offset(cx, cy), style = Stroke(0.6.dp.toPx()))
                // 水平与垂直档案基准细线
                drawLine(faint, Offset(cx - r2 * 1.15f, cy), Offset(size.width, cy), strokeWidth = 0.6.dp.toPx())
                drawLine(faint, Offset(cx, 0f), Offset(cx, size.height), strokeWidth = 0.6.dp.toPx())
                // 轨道上的细小烧赭橙星点
                drawCircle(R99Terracotta.copy(alpha = 0.85f), radius = 2.6.dp.toPx(), center = Offset(cx - r1 * 0.72f, cy - r1 * 0.69f))
                drawCircle(R99Brass.copy(alpha = 0.70f), radius = 1.8.dp.toPx(), center = Offset(cx + r1 * 0.55f, cy + r1 * 0.83f))
            }
            // 超低对比古典衬线年代/主题背景字（复刻 1999 实机 STORY 暗底大字）
            Text(
                text = "1999",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 86.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 6.sp,
                ),
                color = R99Paper.copy(alpha = 0.055f),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 8.dp, bottom = 0.dp),
            )
            // 右侧静物陈列：远旅官方油画小提琴与琴弓（纯物件档案构图，无人物）
            Image(
                painter = painterResource(R.drawable.r99_voyager_violin),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                alpha = 0.94f,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .statusBarsPadding()
                    .padding(end = 14.dp, top = 8.dp)
                    .width(154.dp),
            )
            // 右上角点缀：官方暖金星芒饰件
            Image(
                painter = painterResource(R.drawable.r99_voyager_stars),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                alpha = 0.85f,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(end = 20.dp, top = 10.dp)
                    .size(44.dp),
            )
            // 底部自然融进画布
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(28.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            1f to if (dark) scheme.background else Color(0xFF1A1918),
                        ),
                    ),
            )

            // 左侧档案排印：星灵感几何徽章 + 纪年标题 + 官方烧赭橙脉冲波形图腾
            Column(
                Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .fillMaxWidth(0.58f)
                    .padding(start = 18.dp, top = 14.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.r99_afflatus_star),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.height(22.dp),
                    )
                    Column {
                        Text(
                            text = "STAR · %04d·%02d".format(yearNow, monthNow),
                            fontSize = 10.sp,
                            letterSpacing = 1.6.sp,
                            color = R99Brass.copy(alpha = 0.90f),
                        )
                        Text(
                            text = "VOYAGER LEDGER",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 10.sp,
                                letterSpacing = 2.0.sp,
                            ),
                            color = R99Paper.copy(alpha = 0.72f),
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = period,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 24.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.Normal,
                    ),
                    color = Color(0xFFF6F1E6),
                    maxLines = 1,
                )
                Spacer(Modifier.height(2.dp))
                Image(
                    painter = painterResource(R.drawable.r99_voyager_signature),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    alpha = 0.90f,
                    modifier = Modifier.height(38.dp),
                )
            }
        }

        // ── 2. 核心焦点：实体纹理羊皮纸结余凭证（配官方利齿子儿/纯雨滴/微尘）+ 实心烧赭橙 [+] 记账块 ──
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(top = if (dark) 0.dp else 14.dp)
                .height(IntrinsicSize.Min),
        ) {
            Reverse99PaperSurface(
                Modifier.weight(1f),
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 15.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.r99_coin_sharpodonty),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = language("本月结余", "Monthly balance"),
                            fontSize = 11.sp,
                            letterSpacing = 0.8.sp,
                            color = R99MutedInk,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    AnimatedAmountText(
                        cents = balance,
                        fontSize = 35.sp,
                        letterSpacing = (-0.8).sp,
                        fontFamily = MaterialTheme.typography.displayLarge.fontFamily,
                        color = if (balance < 0) Color(0xFFA6342E) else R99Ink,
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.fillMaxWidth().height(0.6.dp).background(R99Ink.copy(alpha = 0.16f)))
                    Spacer(Modifier.height(9.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Image(
                                painter = painterResource(R.drawable.r99_coin_clear_drop),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(16.dp),
                            )
                            Column {
                                Text(language("收入", "Income"), fontSize = 10.sp, color = R99MutedInk)
                                Text(
                                    fmtCents(income),
                                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 14.sp),
                                    color = Color(0xFF286950),
                                )
                            }
                        }
                        Row(
                            Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Image(
                                painter = painterResource(R.drawable.r99_coin_dust),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(16.dp),
                            )
                            Column {
                                Text(language("支出", "Expenses"), fontSize = 10.sp, color = R99MutedInk)
                                Text(
                                    fmtCents(expense),
                                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 14.sp),
                                    color = R99Ink,
                                )
                            }
                        }
                    }
                }
            }

            // 右联：无缝紧贴的 1999 招牌实心烧赭橙 [+] 记账方块
            Box(
                Modifier
                    .width(64.dp)
                    .fillMaxHeight()
                    .background(signal)
                    .clickable(role = Role.Button, onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 6.dp, end = 6.dp)
                        .size(4.dp)
                        .background(Color(0xFFFAF5EC).copy(alpha = 0.72f)),
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = language("记一笔", "Add entry"),
                        tint = Color(0xFFFAF5EC),
                        modifier = Modifier.size(26.dp),
                    )
                    Text(
                        text = language("记账", "ADD"),
                        fontSize = 10.sp,
                        letterSpacing = 1.0.sp,
                        color = Color(0xFFFAF5EC).copy(alpha = 0.92f),
                    )
                }
            }
        }

        // ── 3. 五线谱短乐句 + 无盒极简每日支出脉搏线 ──
        VoyagerMusicStaff(
            modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 12.dp),
            fullPhrase = true,
            inkOverride = if (dark) R99Brass else R99MutedInk,
        )
        VoyagerExpenseRegister(
            expenses = dailyExpenses,
            today = today,
            onOpen = onOpen,
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 8.dp),
        )
    }
}

/** 极简无盒每日支出细柱线（0 边框、纯靠比例与单点烧赭橙聚焦） */
@Composable
private fun VoyagerExpenseRegister(
    expenses: List<Long>,
    today: Int,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = LocalVoyagerLanguage.current
    val scheme = MaterialTheme.colorScheme
    val signal = voyagerSignalColor()
    val peak = expenses.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    val spentDays = expenses.count { it > 0L }

    Column(
        modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                language("每日支出 · ${today}日（本月已记 $spentDays 天）", "Daily spending · Day $today"),
                fontSize = 11.sp,
                color = scheme.onSurfaceVariant,
            )
            Text(
                language("本月明细 ›", "This month ›"),
                fontSize = 11.sp,
                color = signal,
            )
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(22.dp)
                .semantics {
                    contentDescription = language("本月已有 ${spentDays} 天记有支出", "Days with expenses this month: $spentDays")
                },
        ) {
            if (expenses.isEmpty()) return@Canvas
            val cellWidth = size.width / expenses.size
            val baseY = size.height - 1.dp.toPx()
            drawLine(
                color = scheme.outline,
                start = Offset(0f, baseY),
                end = Offset(size.width, baseY),
                strokeWidth = 0.6.dp.toPx(),
            )
            val quiet = scheme.onSurfaceVariant.copy(alpha = 0.22f)
            val maxBarH = (baseY - 1.dp.toPx()).coerceAtLeast(4.dp.toPx())
            expenses.forEachIndexed { index, amount ->
                val active = index + 1 == today
                val fraction = (amount.toDouble() / peak).coerceIn(0.0, 1.0).toFloat()
                val h = if (amount == 0L) 2.dp.toPx() else 4.dp.toPx() + (maxBarH - 4.dp.toPx()) * fraction
                val w = (cellWidth * 0.48f).coerceAtLeast(1.8.dp.toPx())
                val x = cellWidth * index + (cellWidth - w) / 2f
                drawRect(
                    color = when {
                        active -> signal
                        amount > 0L -> scheme.onSurface.copy(alpha = 0.55f)
                        else -> quiet
                    },
                    topLeft = Offset(x, baseY - h),
                    size = androidx.compose.ui.geometry.Size(w, h),
                )
            }
        }
    }
}

/**
 * 1999 极简无盒月度预算细横条（复刻角色界面左下「信任度 32%」进度条，彻底告别丑大盒子）。
 */
@Composable
private fun VoyagerQuotaStrip(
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

@Composable
internal fun VoyagerStarMotif(modifier: Modifier) {
    Canvas(modifier) {
        val center = Offset(size.width * 0.86f, size.height * 0.25f)
        val radius = minOf(size.width * 0.29f, size.height * 0.49f).coerceAtLeast(1f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFF7462BD).copy(alpha = 0.36f), Color.Transparent),
                center, radius,
            ),
            radius = radius,
            center = center,
        )

        val orbit = Path().apply {
            moveTo(center.x - radius * 1.24f, center.y + radius * 0.57f)
            cubicTo(
                center.x - radius * 1.12f, center.y - radius * 0.09f,
                center.x + radius * 0.36f, center.y + radius * 0.61f,
                center.x + radius * 0.83f, center.y - radius * 0.53f,
            )
        }
        drawPath(orbit, Color(0xFFAA94E7).copy(alpha = 0.46f), style = Stroke(0.8.dp.toPx()))

        val tip = radius * 0.34f
        val star = Path().apply {
            repeat(16) { index ->
                val angle = (-90 + index * 22.5) * Math.PI / 180
                val length = when {
                    index % 4 == 0 -> tip
                    index % 2 == 0 -> tip * 0.62f
                    else -> tip * 0.23f
                }
                val x = center.x + kotlin.math.cos(angle).toFloat() * length
                val y = center.y + kotlin.math.sin(angle).toFloat() * length
                if (index == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(star, VoyagerGold)
        drawCircle(VoyagerIvory, tip * 0.15f, center)
    }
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

/** 预算卡（v3.1）：总预算半圆仪表 + 分类/周期预算进度条，无预算引导设置 */
@Composable
private fun BudgetCard(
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
