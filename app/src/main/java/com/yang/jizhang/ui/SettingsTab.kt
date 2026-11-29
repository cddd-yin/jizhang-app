package com.yang.jizhang.ui

import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yang.jizhang.engine.BillImporter
import com.yang.jizhang.engine.keepalive.ListenerHealth
import com.yang.jizhang.engine.payment.ScreenPaymentMonitor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 设置页：自动记账状态、权限引导、数据导入导出与应用信息。
 */
@Composable
internal fun SettingsTab(
    contentPad: PaddingValues,
    listenerState: ListenerHealth.DisplayState,
    pendingCount: Int,
    onOpenReview: () -> Unit,
    onExport: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenRecurring: () -> Unit,
    themePreset: JzPreset,
    themeMode: JzMode,
    themeStyle: JzStyle,
    voyagerEnglish: Boolean,
    onVoyagerLanguageChange: (Boolean) -> Unit,
    themeFont: JzFontChoice,
    onFontChange: (JzFontChoice) -> Unit,
    displaySettings: DisplaySettings,
    onDisplayChange: (DisplaySettings) -> Unit,
    customSeed: Int?,
    onThemeChange: (JzPreset, JzMode) -> Unit,
    onStyleChange: (JzStyle) -> Unit,
    onCustomSeed: (Int) -> Unit,
) {
    val context = LocalContext.current
    val language = LocalVoyagerLanguage.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    var showCategoryManage by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }

    var listenerEnabled by remember { mutableStateOf(ListenerHealth.isEnabledInSettings(context)) }
    var screenPermission by remember { mutableStateOf(ScreenPaymentMonitor.hasPermission(context)) }
    var screenEnabled by remember { mutableStateOf(ScreenPaymentMonitor.isEnabled(context)) }
    val screenConnected by ScreenPaymentMonitor.connected.collectAsStateWithLifecycle()
    var postNotificationsGranted by remember { mutableStateOf(isPostNotificationsGranted(context)) }
    var batteryIgnored by remember { mutableStateOf(isBatteryOptimizationIgnored(context)) }

    // 从系统设置返回时刷新权限状态
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                listenerEnabled = ListenerHealth.isEnabledInSettings(context)
                screenPermission = ScreenPaymentMonitor.hasPermission(context)
                screenEnabled = ScreenPaymentMonitor.isEnabled(context)
                postNotificationsGranted = isPostNotificationsGranted(context)
                batteryIgnored = isBatteryOptimizationIgnored(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var importing by remember { mutableStateOf(false) }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !importing) scope.launch {
            importing = true
            val result = try {
                BillImporter.import(context, uri)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                BillImporter.Result.Invalid(language("写入账本失败，请重试", "Couldn't save to the ledger. Try again."))
            } finally {
                importing = false
            }
            val message = when (result) {
                is BillImporter.Result.Invalid -> result.message
                is BillImporter.Result.Imported ->
                    language("新增 ${result.added} 条，重复 ${result.duplicates} 条，跳过 ${result.skipped} 条", "Imported ${result.added}, duplicates ${result.duplicates}, skipped ${result.skipped}")
            }
            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
            if (result is BillImporter.Result.Imported && result.added > 0) {
                com.yang.jizhang.util.BudgetAlertHelper.checkAsync(context)
                com.yang.jizhang.widget.WidgetSync.refreshAsync(context)
            }
        }
    }

    // 完整备份恢复（v3.8.0）
    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val result = runCatching { com.yang.jizhang.util.BackupHelper.restoreFull(context, uri) }.getOrNull()
            when {
                result == null -> android.widget.Toast.makeText(
                    context, language("恢复失败：请选择本 App 导出的完整备份 JSON", "Couldn't restore. Select a full JSON backup from this app."), android.widget.Toast.LENGTH_LONG
                ).show()
                result.first + result.second + result.third == 0 -> android.widget.Toast.makeText(
                    context, language("恢复完成：数据均已存在，无新增", "All backup data is already in this ledger."), android.widget.Toast.LENGTH_LONG
                ).show()
                else -> {
                    android.widget.Toast.makeText(
                        context,
                        language("恢复完成：账单 ${result.first} 条 · 预算 ${result.second} 个 · 周期规则 ${result.third} 条", "Restored ${result.first} transactions, ${result.second} budgets and ${result.third} recurring rules"),
                        android.widget.Toast.LENGTH_LONG,
                    ).show()
                    com.yang.jizhang.util.BudgetAlertHelper.checkAsync(context)
                    com.yang.jizhang.widget.WidgetSync.refreshAsync(context)
                }
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = contentPad.calculateBottomPadding() + 28.dp),
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
            val title = language("设置", "Settings")
            if (themeStyle == JzStyle.VOYAGER) VoyagerPageHeading(title) else PageTitle(title)
        }

        SettingsPermissionsSection(
            context = context,
            language = language,
            listenerState = listenerState,
            screenPermission = screenPermission,
            screenEnabled = screenEnabled,
            screenConnected = screenConnected,
            listenerEnabled = listenerEnabled,
            postNotificationsGranted = postNotificationsGranted,
            batteryIgnored = batteryIgnored,
            onScreenEnabledChange = { screenEnabled = it },
        )

        SettingsAppearanceSection(
            language = language,
            themePreset = themePreset,
            themeMode = themeMode,
            themeStyle = themeStyle,
            voyagerEnglish = voyagerEnglish,
            onVoyagerLanguageChange = onVoyagerLanguageChange,
            themeFont = themeFont,
            onFontChange = onFontChange,
            customSeed = customSeed,
            onThemeChange = onThemeChange,
            onStyleChange = onStyleChange,
            onShowColorPicker = { showColorPicker = true },
        )

        SettingsPerformanceSection(
            language = language,
            displaySettings = displaySettings,
            onDisplayChange = onDisplayChange,
        )

        SettingsDataSection(
            context = context,
            language = language,
            scope = scope,
            importing = importing,
            importPicker = importPicker,
            restorePicker = restorePicker,
            pendingCount = pendingCount,
            onOpenReview = onOpenReview,
            onExport = onExport,
            onOpenArchive = onOpenArchive,
            onOpenRecurring = onOpenRecurring,
            onManageCategories = { showCategoryManage = true },
        )

        SettingsAboutSection(context = context, language = language)

        Spacer(Modifier.height(40.dp))
    }

    if (showCategoryManage) {
        CategoryManageDialog(onClose = { showCategoryManage = false })
    }
    if (showColorPicker) {
        ColorPickerDialog(
            currentSeed = customSeed,
            onPick = { argb ->
                onCustomSeed(argb)
                onThemeChange(JzPreset.CUSTOM, themeMode)
                showColorPicker = false
            },
            onDismiss = { showColorPicker = false },
        )
    }
}
