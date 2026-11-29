package com.yang.jizhang.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

@Composable
fun JizhangTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    preset: JzPreset = JzPreset.STYLE,
    style: JzStyle = JzStyle.VOYAGER,
    customSeed: Int? = null,
    powerSaving: Boolean = false,
    font: JzFontChoice = JzFontChoice.DEFAULT,
    voyagerEnglish: Boolean = false,
    content: @Composable () -> Unit,
) {
    val scheme = when {
        preset == JzPreset.MATERIAL_YOU && android.os.Build.VERSION.SDK_INT >= 31 -> {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val dynamic = if (darkTheme) androidx.compose.material3.dynamicDarkColorScheme(ctx)
                else androidx.compose.material3.dynamicLightColorScheme(ctx)
            styleColors(style, darkTheme, dynamic.primary)
        }
        else -> {
            val accent = when {
                preset == JzPreset.STYLE -> style.defaultAccent(darkTheme)
                preset == JzPreset.CUSTOM && customSeed != null -> {
                    val (dark, light) = deriveAccentsFromSeed(customSeed)
                    if (darkTheme) dark else light
                }
                else -> {
                    val resolved = if (preset == JzPreset.MATERIAL_YOU) JzPreset.DEEP_SEA else preset
                    if (darkTheme) resolved.accentDark else resolved.accentLight
                }
            }
            styleColors(style, darkTheme, accent)
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalJzDark provides darkTheme,
        LocalJzStyle provides style,
        LocalVoyagerLanguage provides if (style == JzStyle.VOYAGER && voyagerEnglish) {
            VoyagerLanguage.ENGLISH
        } else {
            VoyagerLanguage.CHINESE
        },
        LocalPowerSaving provides powerSaving,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = androidx.compose.runtime.remember(style, font) { style.typography(font) },
            shapes = style.shapes,
            content = content,
        )
    }
}

// ── 金额格式化 ──

/** 金额（分）→ 12,345.67（带千分位，保留两位小数） */
fun fmtMoney(cents: Long): String {
    val abs = Math.abs(cents)
    val fen = (abs % 100).toString().padStart(2, '0')
    return "%,d.$fen".format(abs / 100)
}

/** 金额（分）→ ¥12,345.67 */
fun fmtCents(cents: Long): String = "¥" + fmtMoney(cents)

/** 金额（分）→ 带符号展示：+12,345.67 / -12,345.67 */
fun fmtSigned(cents: Long, isIncome: Boolean): String =
    (if (isIncome) "+" else "-") + fmtMoney(cents)
