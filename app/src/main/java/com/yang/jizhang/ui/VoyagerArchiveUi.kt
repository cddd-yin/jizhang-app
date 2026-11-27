package com.yang.jizhang.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yang.jizhang.R

internal val ArchiveInk = Color(0xFF171615)
internal val Reverse99CutShape = RoundedCornerShape(1.dp)

@Composable
internal fun cardShape(): Shape =
    if (LocalJzStyle.current == JzStyle.VOYAGER) Reverse99CutShape else MaterialTheme.shapes.large

@Composable
internal fun cardBorder(prominent: Boolean = false): BorderStroke? {
    if (LocalJzStyle.current != JzStyle.VOYAGER) return null
    val base = MaterialTheme.colorScheme.outlineVariant
    val alpha = if (prominent) 0.52f else 0.28f
    return BorderStroke(0.65.dp, base.copy(alpha = alpha))
}

@Composable
internal fun cardElevation(): Dp =
    if (LocalJzStyle.current == JzStyle.VOYAGER) 0.dp else 3.dp

@Composable
internal fun VoyagerPvWordmark(modifier: Modifier = Modifier, tint: Color? = null) {
    Image(
        painter = painterResource(R.drawable.voyager_pv_wordmark),
        contentDescription = "Voyager Ledger",
        colorFilter = tint?.let { ColorFilter.tint(it) },
        modifier = modifier.aspectRatio(880f / 332f),
    )
}

/** 极克制的一笔五线谱短乐句（仅作画龙点睛的细线，不喧宾夺主） */
@Composable
internal fun VoyagerMusicStaff(
    modifier: Modifier = Modifier,
    fullPhrase: Boolean = false,
    inkOverride: Color? = null,
) {
    val ink = inkOverride ?: R99Brass
    Canvas(modifier.height(if (fullPhrase) 28.dp else 18.dp)) {
        if (size.width < 70.dp.toPx()) return@Canvas
        val decorated = fullPhrase && size.width >= 200.dp.toPx()
        val gap = if (fullPhrase) 3.4.dp.toPx() else size.height * .16f
        val staffTop = (size.height - 4f * gap) / 2f
        val phraseStart = if (decorated) 16.dp.toPx() else 0f
        val phraseEnd = size.width - if (decorated) 16.dp.toPx() else 0f
        val phraseWidth = phraseEnd - phraseStart
        val lineWidth = .6.dp.toPx()
        val staffInk = Brush.horizontalGradient(
            0f to ink.copy(alpha = .06f),
            .15f to ink.copy(alpha = .32f),
            .85f to ink.copy(alpha = .32f),
            1f to ink.copy(alpha = .06f),
        )
        repeat(5) { index ->
            val y = staffTop + index * gap
            drawLine(staffInk, Offset(0f, y), Offset(size.width, y), lineWidth)
        }
        val noteWidth = 5.0.dp.toPx()
        val noteHeight = 3.2.dp.toPx()
        fun drawNote(position: Float, staffStep: Float, stemDown: Boolean = false): Offset {
            val x = phraseStart + phraseWidth * position
            val y = staffTop + staffStep * gap
            rotate(-22f, pivot = Offset(x, y)) {
                drawOval(ink.copy(alpha = 0.82f), Offset(x - noteWidth / 2, y - noteHeight / 2), Size(noteWidth, noteHeight))
            }
            val direction = if (stemDown) 1f else -1f
            val stemX = x - direction * noteWidth * .4f
            val stemEnd = Offset(stemX, y + direction * 2.5f * gap)
            drawLine(ink.copy(alpha = 0.82f), Offset(stemX, y + direction * .4.dp.toPx()), stemEnd,
                strokeWidth = 0.85.dp.toPx(), cap = StrokeCap.Round)
            return stemEnd
        }

        fun drawBeam(start: Offset, end: Offset) {
            drawLine(ink.copy(alpha = 0.82f), start, end, strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
        }

        if (fullPhrase && size.width >= 120.dp.toPx()) {
            drawNote(.12f, 3.5f)
            drawBeam(drawNote(.24f, 2.5f), drawNote(.34f, 2f))
            drawNote(.44f, 3f)
            val barX = phraseStart + phraseWidth * .50f
            drawLine(ink.copy(alpha = .35f), Offset(barX, staffTop), Offset(barX, staffTop + 4f * gap), lineWidth)
            drawBeam(drawNote(.58f, 1.5f, stemDown = true), drawNote(.68f, .5f, stemDown = true))
            drawNote(.79f, 1.5f, stemDown = true)
            drawNote(.90f, 3f)
        } else {
            drawNote(.24f, 3.5f)
            drawBeam(drawNote(.45f, 2.75f), drawNote(.57f, 1.75f))
            drawNote(.78f, 2.25f)
        }

        if (decorated) {
            drawTrebleClef(ink.copy(alpha = 0.82f), Offset(2.dp.toPx(), 1.dp.toPx()))
        }
    }
}

private fun DrawScope.drawTrebleClef(ink: Color, origin: Offset) {
    val unit = 0.66.dp.toPx()
    withTransform({
        translate(origin.x, origin.y)
        scale(unit, unit, pivot = Offset.Zero)
    }) {
        val clef = Path().apply {
            moveTo(11.6f, 25.8f)
            cubicTo(8.5f, 24.9f, 8.5f, 21.1f, 11f, 19.3f)
            cubicTo(14.2f, 16.9f, 19.1f, 18.6f, 19.4f, 22.6f)
            cubicTo(19.9f, 27.8f, 15.3f, 31f, 10.1f, 30.1f)
            cubicTo(4.9f, 29.2f, 2.4f, 25.8f, 3.3f, 21.5f)
            cubicTo(4.1f, 17.7f, 7.8f, 14.8f, 11.9f, 10.6f)
            cubicTo(15.7f, 6.7f, 16.6f, 2.5f, 14.1f, 1f)
            cubicTo(11.5f, 2.6f, 10.1f, 6f, 10.4f, 10.8f)
            cubicTo(10.7f, 17.1f, 12.3f, 24.6f, 13.6f, 31f)
            cubicTo(14.6f, 35.9f, 15.6f, 38.7f, 11.8f, 39.8f)
            cubicTo(9.5f, 40.4f, 7.1f, 38.8f, 8.3f, 36.7f)
        }
        drawPath(clef, ink, style = Stroke(1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(ink, radius = 1.6f, center = Offset(8.3f, 36.7f))
    }
}

@Composable
internal fun VoyagerPageHeading(
    title: String,
    @Suppress("UNUSED_PARAMETER") archiveCode: String? = null,
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PageTitle(title, Modifier.semantics { heading() })
        VoyagerMusicStaff(
            Modifier.weight(1f),
            inkOverride = if (LocalJzDark.current) R99Brass else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
