package com.yang.jizhang.ui

import android.os.Build
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun SettingsAppearanceSection(
    language: VoyagerLanguage,
    themePreset: JzPreset,
    themeMode: JzMode,
    themeStyle: JzStyle,
    voyagerEnglish: Boolean,
    onVoyagerLanguageChange: (Boolean) -> Unit,
    themeFont: JzFontChoice,
    onFontChange: (JzFontChoice) -> Unit,
    customSeed: Int?,
    onThemeChange: (JzPreset, JzMode) -> Unit,
    onStyleChange: (JzStyle) -> Unit,
    onShowColorPicker: () -> Unit,
) {
    // ── 外观（v3.7.0）──
    SettingsHeader(language("外观", "Appearance"))
    SettingsCard {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            if (themeStyle == JzStyle.VOYAGER) {
                Text(language("Voyager 界面语言", "Voyager language"), fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(7.dp))
                Row(Modifier.fillMaxWidth().selectableGroup()) {
                    ModeCell("简体中文", !voyagerEnglish, Modifier.weight(1f)) { onVoyagerLanguageChange(false) }
                    ModeCell("English", voyagerEnglish, Modifier.weight(1f)) { onVoyagerLanguageChange(true) }
                }
                Spacer(Modifier.height(16.dp))
            }
            Text(language("深浅模式", "Color mode"), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().selectableGroup()) {
                JzMode.entries.forEach { m ->
                    ModeCell(
                        label = language.appearance(m.label),
                        selected = themeMode == m,
                        modifier = Modifier.weight(1f),
                    ) { onThemeChange(themePreset, m) }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(language("字体", "Typeface"), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(7.dp))
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (pair in JzFontChoice.entries.chunked(2)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (font in pair) {
                            val selected = themeFont == font
                            Surface(
                                modifier = Modifier.weight(1f).selectable(selected, role = Role.RadioButton) { onFontChange(font) },
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(Modifier.padding(horizontal = 8.dp, vertical = 7.dp)) {
                                    Text(language.appearance(font.label), fontFamily = font.family ?: themeStyle.typography().titleSmall.fontFamily,
                                        fontSize = 13.sp)
                                    if (font == JzFontChoice.ARCHIVE && themeStyle == JzStyle.VOYAGER) {
                                        VoyagerPvWordmark(Modifier.fillMaxWidth().background(ArchiveInk).padding(horizontal = 3.dp))
                                    } else {
                                        Text(language("本月结余", "Monthly balance"), fontFamily = font.family ?: themeStyle.typography().bodyMedium.fontFamily,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(language("界面风格", "Theme"), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier.selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                JzStyle.entries.chunked(2).forEach { styles ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (style in styles) {
                            StyleCard(style, themeStyle == style, Modifier.weight(1f)) {
                                onStyleChange(style)
                            }
                        }
                        if (styles.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                language.appearance(themeStyle.desc),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
            Spacer(Modifier.height(16.dp))
            Text(language("强调色", "Accent color"), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            Column(Modifier.selectableGroup()) {
                JzPreset.entries.chunked(3).forEach { rowPresets ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                        rowPresets.forEach { p ->
                            PresetCard(
                                preset = p,
                                selected = themePreset == p,
                                modifier = Modifier.weight(1f),
                                seedColor = customSeed?.let { Color(it) },
                            ) {
                                if (p == JzPreset.CUSTOM) onShowColorPicker()
                                else onThemeChange(p, themeMode)
                            }
                        }
                        repeat(3 - rowPresets.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun StyleCard(style: JzStyle, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val language = LocalVoyagerLanguage.current
    val theme = MaterialTheme.colorScheme
    val dark = LocalJzDark.current
    val preview = styleColors(style, dark, style.defaultAccent(dark))
    val frame = MaterialTheme.shapes.medium
    Column(
        modifier
            .clip(frame)
            .background(theme.surface)
            .border(BorderStroke(if (selected) 2.dp else 1.dp,
                if (selected) theme.primary else theme.outlineVariant), frame)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(8.dp),
    ) {
        StyleThumbnail(style, preview)
        Spacer(Modifier.height(7.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                language.appearance(style.label),
                style = remember(style) { style.typography().titleSmall },
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.weight(1f),
            )
            if (selected) Icon(Icons.Outlined.Check, null, tint = theme.primary, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun StyleThumbnail(style: JzStyle, scheme: androidx.compose.material3.ColorScheme) {
    if (style == JzStyle.VOYAGER) {
        Column(Modifier.fillMaxWidth().clip(style.shapes.medium).background(scheme.background).padding(4.dp)) {
            Box(
                Modifier.fillMaxWidth().height(38.dp).clip(style.shapes.medium).clipToBounds().background(Color(0xFF423267)),
                contentAlignment = Alignment.CenterStart,
            ) {
                VoyagerStarMotif(Modifier.matchParentSize())
                Column(Modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.fillMaxWidth(0.31f).height(3.dp).background(VoyagerGold))
                    Box(Modifier.fillMaxWidth(0.45f).height(5.dp).background(VoyagerIvory))
                }
            }
            Box(Modifier.fillMaxWidth().height(8.dp).background(scheme.surfaceVariant))
            Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 3.dp).height(7.dp)
                .clip(CircleShape).background(scheme.surface))
        }
        return
    }
    val flat = style.usesFlatBalance
    val nav = RoundedCornerShape((style.navRadius / 2).dp)
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
            .background(scheme.background).padding(7.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.fillMaxWidth(if (style.titleSize > 26) 0.42f else 0.3f)
            .height((style.titleSize / 5).dp).background(scheme.onBackground, CircleShape))
        val fill = if (flat) scheme.surface else scheme.primary
        val detail = if (flat) scheme.primary else scheme.onPrimary
        Box(
            Modifier.fillMaxWidth().height(25.dp).clip(style.shapes.medium).background(fill)
                .then(if (flat) Modifier.border(1.dp, scheme.outline, style.shapes.medium) else Modifier)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(Modifier.fillMaxWidth(0.4f).height(3.dp).background(detail.copy(alpha = 0.8f), CircleShape))
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = if (style.navInset > 0) 7.dp else 0.dp)
                .clip(nav).background(scheme.surface).border(1.dp, scheme.outline, nav).padding(4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(if (style.indicator == TabIndicator.PILL) 14.dp else 7.dp, 4.dp)
                .background(scheme.primary, CircleShape))
            repeat(3) {
                Box(Modifier.size(5.dp, 4.dp).background(scheme.onSurfaceVariant.copy(alpha = 0.6f), CircleShape))
            }
        }
    }
}

/** 主题预设色卡：渐变圆点 + 名称，选中描边；动态取色为四色环点（Material You） */
@Composable
private fun PresetCard(
    preset: JzPreset,
    selected: Boolean,
    modifier: Modifier = Modifier,
    seedColor: Color? = null,
    onClick: () -> Unit,
) {
    val language = LocalVoyagerLanguage.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(
        modifier
            .padding(horizontal = 3.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                else androidx.compose.ui.graphics.Color.Transparent
            )
            .border(
                width = if (selected) 1.5.dp else 0.5.dp,
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(12.dp),
            )
            .selectable(selected = selected, role = Role.RadioButton) {
                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                if (preset == JzPreset.MATERIAL_YOU && android.os.Build.VERSION.SDK_INT < 31) {
                    android.widget.Toast.makeText(
                        context, language("动态取色需要 Android 12+，将使用深海配色", "Dynamic colors require Android 12 or later. Deep Sea will be used."), android.widget.Toast.LENGTH_SHORT,
                    ).show()
                }
                onClick()
            }
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(
                    when {
                        preset == JzPreset.STYLE -> androidx.compose.ui.graphics.Brush.linearGradient(
                            listOf(LocalJzStyle.current.defaultAccent(false), LocalJzStyle.current.defaultAccent(true)),
                        )
                        preset == JzPreset.MATERIAL_YOU ->
                            androidx.compose.ui.graphics.Brush.sweepGradient(
                                listOf(
                                    Color(0xFF6750A4), Color(0xFF00897B),
                                    Color(0xFFEF6C00), Color(0xFFC2185B), Color(0xFF6750A4),
                                )
                            )
                        preset == JzPreset.CUSTOM && seedColor != null ->
                            androidx.compose.ui.graphics.Brush.linearGradient(
                                listOf(seedColor, deriveAccentsFromSeed(seedColor.toArgb()).first)
                            )
                        else ->
                            androidx.compose.ui.graphics.Brush.linearGradient(
                                listOf(preset.accentLight, preset.accentDark)
                            )
                    }
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    Icons.Outlined.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(19.dp)
                        .background(MaterialTheme.colorScheme.surface, CircleShape).padding(2.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            language.appearance(preset.label),
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (preset == JzPreset.MATERIAL_YOU) {
            Text(language("跟系统", "System"), fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
