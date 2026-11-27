package com.yang.jizhang.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yang.jizhang.R
import com.yang.jizhang.data.TxEntity
import kotlin.math.roundToInt

/**
 * 分类 → 《重返未来：1999》官方彩绘道具图标（告别冰冷的系统线框图标）。
 */
@DrawableRes
internal fun r99CategoryDrawable(category: String): Int = when (category) {
    "餐饮美食" -> R.drawable.r99_cat_food
    "交通出行" -> R.drawable.r99_cat_transport
    "购物消费" -> R.drawable.r99_cat_shopping
    "生活缴费" -> R.drawable.r99_cat_utilities
    "居住住房" -> R.drawable.r99_cat_housing
    "娱乐休闲" -> R.drawable.r99_cat_entertainment
    "医疗健康" -> R.drawable.r99_cat_health
    "学习教育" -> R.drawable.r99_cat_education
    "红包转账" -> R.drawable.r99_cat_transfer
    "收入进账" -> R.drawable.r99_coin_sharpodonty
    "其他" -> R.drawable.r99_voyager_udimo
    else -> R.drawable.r99_cat_letter
}

/**
 * 1999 质感画布底纹：深色为胶片暗房颗粒，浅色为做旧棉纸纤维，彻底告别平涂纯色背景。
 */
@Composable
internal fun Reverse99CanvasBackground(modifier: Modifier = Modifier) {
    if (LocalJzStyle.current != JzStyle.VOYAGER) return
    val dark = LocalJzDark.current
    Image(
        painter = painterResource(if (dark) R.drawable.r99_tex_dark_canvas else R.drawable.r99_tex_paper_grain),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        alpha = if (dark) 0.82f else 0.55f,
        modifier = modifier.fillMaxSize(),
    )
}

/**
 * 1999 实体羊皮纸片表面：暖米白底色叠加棉纸纤维纹理，触感真实克制。
 */
@Composable
internal fun Reverse99PaperSurface(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val paper = r99PaperSurface()
    Box(
        modifier
            .background(paper)
            .clipToBounds(),
    ) {
        Image(
            painter = painterResource(R.drawable.r99_tex_paper_grain),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.42f,
            modifier = Modifier.matchParentSize(),
        )
        content()
    }
}

/**
 * 100% 对照《重返未来：1999》官方实机任务清单（step_53_shot_1.png）打造的「暗底序号 + 实体羊皮纸条 + 彩绘道具徽标」流水行：
 * - 左侧无框暗底：低对比大号古典衬线序号（01, 02, 03...）+ 微小圆点；
 * - 右侧纹理羊皮纸条：真实 1999 彩绘分类道具图标 + 炭黑衬线标题 + 右对齐清晰金额 + 底部 1.5dp 鼠尾草绿/烧赭橙细线。
 */
@Composable
internal fun Reverse99PaperSlipRow(
    index: Int,
    tx: TxEntity,
    metaLabel: String,
    onClick: () -> Unit,
    onArchive: (() -> Unit)? = null,
) = key(tx.id) {
    val language = LocalVoyagerLanguage.current
    val dark = LocalJzDark.current
    val ink = R99Ink
    val mutedInk = R99MutedInk
    val signal = voyagerSignalColor()

    val actionWidth = 74.dp
    val density = LocalDensity.current
    val limit = with(density) { actionWidth.toPx() }
    val fling = with(density) { 500.dp.toPx() }
    var revealed by remember { mutableFloatStateOf(0f) }

    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 左侧直接浮在质感画布上的大号低对比序号（完全无框）
        Column(
            modifier = Modifier.width(38.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "%02d".format(index + 1),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = (-0.5).sp,
                ),
                color = if (dark) Color(0xFF5D574F) else Color(0xFF948C7E),
                maxLines = 1,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                val dotCount = ((index % 3) + 1)
                repeat(dotCount) {
                    Box(
                        Modifier
                            .size(2.8.dp)
                            .background(if (dark) Color(0xFF6B655D) else Color(0xFFA2998A)),
                    )
                }
            }
        }

        // 右侧带棉纸肌理的暖米白纸条（左滑露出烧赭橙归档块）
        Box(
            Modifier
                .weight(1f)
                .height(64.dp)
                .clipToBounds(),
        ) {
            if (onArchive != null && revealed > 0f) {
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .matchParentSize()
                        .background(signal),
                )
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .width(actionWidth)
                        .fillMaxHeight()
                        .clickable(role = Role.Button) {
                            revealed = 0f
                            onArchive()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        language("归档", "Archive"),
                        color = Color(0xFFFAF5EC),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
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

            Reverse99PaperSurface(
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .offset { IntOffset(-revealed.roundToInt(), 0) }
                    .then(drag)
                    .clickable { if (revealed > 0f) revealed = 0f else onClick() },
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .padding(start = 10.dp, end = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 官方 1999 彩绘分类道具图标
                    Image(
                        painter = painterResource(r99CategoryDrawable(tx.category)),
                        contentDescription = language.category(tx.category),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(34.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = tx.note.ifBlank { language.category(tx.category) },
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(4.dp)
                                    .background(if (tx.isIncome) R99Sage else signal),
                            )
                            Text(
                                text = "${language.category(tx.category)} · $metaLabel",
                                fontSize = 11.sp,
                                color = mutedInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = fmtSigned(tx.amountCents, tx.isIncome),
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = if (tx.isIncome) Color(0xFF286950) else ink,
                        )
                        Spacer(Modifier.height(3.dp))
                        Box(
                            Modifier
                                .width(40.dp)
                                .height(1.5.dp)
                                .background(if (tx.isIncome) R99Sage else signal.copy(alpha = 0.72f)),
                        )
                    }
                }
            }
        }
    }
}
