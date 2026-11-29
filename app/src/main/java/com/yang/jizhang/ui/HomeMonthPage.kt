package com.yang.jizhang.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yang.jizhang.R

@Composable
internal fun VoyagerHomeHeader(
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
