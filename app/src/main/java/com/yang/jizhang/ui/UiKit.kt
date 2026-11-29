package com.yang.jizhang.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Paid
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yang.jizhang.data.Source
import com.yang.jizhang.util.BudgetAdvisor
import com.yang.jizhang.util.Periods

internal fun VoyagerLanguage.sourceLabel(source: String): String = when (source) {
    Source.MANUAL -> this(source, "Manual")
    Source.ALIPAY -> this(source, "Alipay")
    Source.WECHAT -> this(source, "WeChat")
    Source.IMPORT -> this(source, "Import")
    Source.RECUR -> this(source, "Recurring")
    Source.EXTERNAL -> this(source, "External")
    else -> source
}

internal fun VoyagerLanguage.periodLabel(period: String): String =
    this(Periods.label(period), if (period == Periods.WEEKLY) "Weekly" else "Monthly")

internal fun VoyagerLanguage.categoryError(message: String): String = when (message) {
    "名称需 1-6 个字" -> this(message, "Use 1–6 characters.")
    "该分类已存在" -> this(message, "This category already exists.")
    "最多 20 个自定义分类" -> this(message, "You can create up to 20 custom categories.")
    else -> message
}

internal fun VoyagerLanguage.budgetAdvice(advice: BudgetAdvisor.Advice): String {
    if (this != VoyagerLanguage.ENGLISH) return advice.message
    if (advice.remaining < 0) return "${fmtCents(-advice.remaining)} over budget."
    val allowance = fmtCents(advice.dailyAllowance)
    if (advice.pace == BudgetAdvisor.Pace.FAST && advice.projectedDelta > 0) {
        return "$allowance per day available · projected overage ${fmtCents(advice.projectedDelta)}"
    }
    val days = advice.remainingDays
    val remainingTime = if (days == 1) "1 day left" else "$days days left"
    return "${fmtCents(advice.remaining)} left · $allowance per day · $remainingTime"
}

/**
 * v3.0.0 共享组件库：分类圆徽 / 月份切换 / 状态横幅 / 交易行 / 图表 / 预算仪表。
 * 全部为新写的 Expenso 风格组件，不复用 v2.x 旧组件。
 */

// ── 分类圆徽 ──

/**
 * 分类 → Material 线性图标（v4.4.0：极简线条替代 emoji，官方图标语义保识别）。
 */
fun categoryIcon(category: String): androidx.compose.ui.graphics.vector.ImageVector = when (category) {
    "餐饮美食" -> Icons.Outlined.Restaurant
    "交通出行" -> Icons.Outlined.DirectionsBus
    "购物消费" -> Icons.Outlined.ShoppingBag
    "生活缴费" -> Icons.Outlined.Bolt
    "居住住房" -> Icons.Outlined.Home
    "娱乐休闲" -> Icons.Outlined.SportsEsports
    "医疗健康" -> Icons.Outlined.MedicalServices
    "学习教育" -> Icons.Outlined.MenuBook
    "红包转账" -> Icons.Outlined.CardGiftcard
    "收入进账" -> Icons.Outlined.Paid
    "其他" -> Icons.Outlined.Category
    else -> Icons.Outlined.Label
}

/** 每个分类的专属色相（彩底圆徽 / 统计条共用） */
@Composable
fun categoryHue(category: String): Color {
    val base = when (category) {
        "餐饮美食" -> Color(0xFFF5A623)
        "交通出行" -> Color(0xFF3E8EF7)
        "购物消费" -> Color(0xFFEC6AA8)
        "生活缴费" -> Color(0xFF22C4DD)
        "居住住房" -> Color(0xFF14B8A6)
        "娱乐休闲" -> Color(0xFFA05CF0)
        "医疗健康" -> Color(0xFFEF5350)
        "学习教育" -> Color(0xFF6472F3)
        "红包转账" -> Color(0xFFFB6F92)
        "收入进账" -> Color(0xFF22C55E)
        else -> Color(0xFF8E97A8)
    }
    val style = LocalJzStyle.current
    val scheme = MaterialTheme.colorScheme
    return when (style) {
        JzStyle.INK -> androidx.compose.ui.graphics.lerp(base, scheme.onSurface, 0.82f)
        JzStyle.PAPER, JzStyle.VOYAGER -> androidx.compose.ui.graphics.lerp(base, scheme.primary, 0.46f)
        JzStyle.COMPACT -> androidx.compose.ui.graphics.lerp(base, scheme.onSurface, 0.22f)
        else -> androidx.compose.ui.graphics.lerp(base, scheme.primary, 0.18f)
    }
}

/** 彩色分类徽标：Voyager 下使用真实《重返未来：1999》官方彩绘道具图标，告别冰冷线框 */
@Composable
fun CategoryCircle(category: String, size: Dp = 42.dp, modifier: Modifier = Modifier) {
    val language = LocalVoyagerLanguage.current
    val dark = LocalJzDark.current
    val voyager = LocalJzStyle.current == JzStyle.VOYAGER
    val hue = if (voyager) MaterialTheme.colorScheme.onSurfaceVariant else categoryHue(category)
    val shape = if (voyager) Reverse99CutShape else MaterialTheme.shapes.medium
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(
                if (voyager) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
                else hue.copy(alpha = if (dark) 0.20f else 0.14f),
            )
            .then(
                if (voyager) Modifier.border(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), shape)
                else Modifier
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (voyager) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(r99CategoryDrawable(category)),
                contentDescription = language.category(category),
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                modifier = Modifier.size(size * 0.78f),
            )
        } else {
            androidx.compose.material3.Icon(
                categoryIcon(category),
                contentDescription = language.category(category),
                tint = hue,
                modifier = Modifier.size(size * 0.46f),
            )
        }
    }
}

// ── 空状态 ──

@Composable
fun EmptyState(title: String, hint: String, modifier: Modifier = Modifier) {
    if (LocalJzStyle.current == JzStyle.VOYAGER) {
        Column(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    Column(modifier.fillMaxWidth().padding(vertical = 52.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("¥", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f))
        Spacer(Modifier.height(10.dp))
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(
            hint,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

// ── 区块标题 ──

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    if (LocalJzStyle.current == JzStyle.VOYAGER) {
        Row(
            modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.6.sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(Modifier.weight(1f), thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline)
        }
        return
    }
    Text(
        text,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 20.dp, top = 6.dp),
    )
}

internal val VoyagerGold = Color(0xFFE5C38A)
internal val VoyagerIvory = Color(0xFFF6F0FC)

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
