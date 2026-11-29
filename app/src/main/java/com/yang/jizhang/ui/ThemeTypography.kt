package com.yang.jizhang.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.yang.jizhang.R

// ── 字体 ──
private val Sans = FontFamily(
    Font(R.font.sans_light, FontWeight.Light),
    Font(R.font.sans_regular, FontWeight.Normal),
    Font(R.font.sans_medium, FontWeight.Medium),
    Font(R.font.sans_bold, FontWeight.SemiBold),
)

private val Lato = FontFamily(Font(R.font.lato_regular, FontWeight.Normal))

private val VoyagerSong = FontFamily(Font(R.font.voyager_song))
private val VoyagerKai = FontFamily(Font(R.font.voyager_kai))
private val VoyagerArchiveSong = FontFamily(Font(R.font.voyager_archive_song))
private val VoyagerArchiveFigures = FontFamily(Font(R.font.voyager_archive_figures))

enum class JzFontChoice(val label: String) {
    DEFAULT("默认"),
    SONG("宋体"),
    KAI("楷体"),
    ARCHIVE("Voyager · 1999");

    internal val family: FontFamily?
        get() = when (this) {
            DEFAULT -> null
            SONG -> VoyagerSong
            KAI -> VoyagerKai
            ARCHIVE -> VoyagerArchiveSong
        }
}

internal fun JzStyle.typography(font: JzFontChoice = JzFontChoice.DEFAULT): Typography {
    val body = when (font) {
        JzFontChoice.SONG, JzFontChoice.KAI -> font.family
        else -> null
    } ?: when (this) {
        JzStyle.PAPER -> FontFamily.Serif
        JzStyle.IOS, JzStyle.COMPACT, JzStyle.INK -> FontFamily.SansSerif
        else -> Sans
    }
    val heading = font.family ?: when (this) {
        JzStyle.VOYAGER, JzStyle.PAPER -> FontFamily.Serif
        JzStyle.GLASS -> Lato
        else -> body
    }
    val amounts = if (font == JzFontChoice.ARCHIVE) VoyagerArchiveFigures else font.family ?: when (this) {
        JzStyle.VOYAGER, JzStyle.PAPER -> FontFamily.Serif
        JzStyle.INK, JzStyle.COMPACT -> FontFamily.Monospace
        JzStyle.IOS -> FontFamily.SansSerif
        else -> Lato
    }
    val density = if (this == JzStyle.COMPACT) -1 else 0
    return Typography(
        displayLarge = TextStyle(
            fontFamily = amounts,
            fontSize = 44.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.8).sp,
            fontFeatureSettings = "tnum",
        ),
        displayMedium = TextStyle(
            fontFamily = amounts,
            fontSize = 30.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = (-0.4).sp,
            fontFeatureSettings = "tnum",
        ),
        displaySmall = TextStyle(
            fontFamily = amounts,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            fontFeatureSettings = "tnum",
        ),
        headlineLarge = TextStyle(fontFamily = heading, fontSize = titleSize.sp, fontWeight = titleWeight),
        headlineMedium = TextStyle(fontFamily = heading, fontSize = 28.sp, fontWeight = titleWeight),
        headlineSmall = TextStyle(fontFamily = heading, fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
        titleLarge = TextStyle(fontFamily = heading, fontWeight = FontWeight.SemiBold, fontSize = 22.sp),
        titleMedium = TextStyle(fontFamily = heading, fontWeight = FontWeight.Medium, fontSize = (16 + density).sp),
        titleSmall = TextStyle(fontFamily = heading, fontWeight = FontWeight.Medium, fontSize = 14.sp),
        bodyLarge = TextStyle(fontFamily = body, fontSize = (15 + density).sp),
        bodyMedium = TextStyle(fontFamily = body, fontSize = (14 + density).sp),
        bodySmall = TextStyle(fontFamily = body, fontSize = 12.sp),
        labelLarge = TextStyle(fontFamily = body, fontWeight = FontWeight.Medium, fontSize = 14.sp),
        labelMedium = TextStyle(fontFamily = body, fontSize = 12.sp),
        labelSmall = TextStyle(fontFamily = body, fontSize = 10.sp),
    )
}

@Composable
internal fun PageTitle(text: String, modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier) {
    androidx.compose.material3.Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = (-0.3).sp),
    )
}
