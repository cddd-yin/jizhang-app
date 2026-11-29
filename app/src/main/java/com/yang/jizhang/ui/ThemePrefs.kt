package com.yang.jizhang.ui

import android.content.Context

/** 主题偏好持久化（SharedPreferences 轻量存取） */
object ThemePrefs {
    private const val KEY_PRESET = "theme_preset"
    private const val KEY_MODE = "theme_mode"
    private const val KEY_STYLE = "theme_style"
    private const val KEY_SEED = "theme_custom_seed"
    private const val KEY_FONT = "theme_font"
    private const val KEY_VOYAGER_ENGLISH = "voyager_english"

    fun voyagerEnglish(context: Context): Boolean =
        context.getSharedPreferences("jizhang_prefs", Context.MODE_PRIVATE)
            .getBoolean(KEY_VOYAGER_ENGLISH, false)

    fun saveVoyagerEnglish(context: Context, enabled: Boolean) {
        context.getSharedPreferences("jizhang_prefs", Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_VOYAGER_ENGLISH, enabled).apply()
    }

    fun preset(context: Context): JzPreset =
        runCatching {
            JzPreset.valueOf(
                context.getSharedPreferences("jizhang_prefs", Context.MODE_PRIVATE)
                    .getString(KEY_PRESET, null) ?: JzPreset.STYLE.name
            )
        }.getOrDefault(JzPreset.STYLE)

    fun mode(context: Context): JzMode =
        runCatching {
            JzMode.valueOf(
                context.getSharedPreferences("jizhang_prefs", Context.MODE_PRIVATE)
                    .getString(KEY_MODE, null) ?: JzMode.SYSTEM.name
            )
        }.getOrDefault(JzMode.SYSTEM)

    fun style(context: Context): JzStyle =
        runCatching {
            JzStyle.valueOf(
                context.getSharedPreferences("jizhang_prefs", Context.MODE_PRIVATE)
                    .getString(KEY_STYLE, null) ?: JzStyle.VOYAGER.name
            )
        }.getOrDefault(JzStyle.VOYAGER)

    /** 自定义种子色（ARGB），未设置返回 null */
    fun customSeed(context: Context): Int? =
        context.getSharedPreferences("jizhang_prefs", Context.MODE_PRIVATE)
            .takeIf { it.contains(KEY_SEED) }?.getInt(KEY_SEED, 0)

    fun save(context: Context, preset: JzPreset, mode: JzMode) {
        context.getSharedPreferences("jizhang_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PRESET, preset.name)
            .putString(KEY_MODE, mode.name)
            .apply()
    }

    fun saveStyle(context: Context, style: JzStyle) {
        context.getSharedPreferences("jizhang_prefs", Context.MODE_PRIVATE)
            .edit().putString(KEY_STYLE, style.name).apply()
    }

    fun font(context: Context): JzFontChoice {
        val saved = context.getSharedPreferences("jizhang_prefs", Context.MODE_PRIVATE).getString(KEY_FONT, null)
        return JzFontChoice.entries.firstOrNull { it.name == saved } ?: JzFontChoice.DEFAULT
    }

    fun saveFont(context: Context, font: JzFontChoice) {
        context.getSharedPreferences("jizhang_prefs", Context.MODE_PRIVATE)
            .edit().putString(KEY_FONT, font.name).apply()
    }

    fun saveCustomSeed(context: Context, argb: Int) {
        context.getSharedPreferences("jizhang_prefs", Context.MODE_PRIVATE)
            .edit().putInt(KEY_SEED, argb).apply()
    }
}
