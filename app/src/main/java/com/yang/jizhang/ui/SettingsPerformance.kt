package com.yang.jizhang.ui

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun SettingsPerformanceSection(
    language: VoyagerLanguage,
    displaySettings: DisplaySettings,
    onDisplayChange: (DisplaySettings) -> Unit,
) {
    SettingsHeader(language("性能与省电", "Performance and battery"))
    SettingsCard {
        Row(
            Modifier.fillMaxWidth()
                .toggleable(
                    value = displaySettings.powerSaving,
                    role = Role.Switch,
                    onValueChange = { onDisplayChange(displaySettings.copy(powerSaving = it)) },
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(language("省电模式", "Battery saver"), fontWeight = FontWeight.SemiBold)
                Text(
                    language("优先请求 60 Hz 或更低，关闭磨砂和主要动画。后台自动记账照常运行。", "Use 60 Hz or less and reduce blur and motion. Automatic tracking continues."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = displaySettings.powerSaving, onCheckedChange = null)
        }
        CardDivider()
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(language("界面刷新率", "Refresh rate"), fontWeight = FontWeight.SemiBold)
            Text(
                if (displaySettings.powerSaving) language("省电模式已启用，关闭后恢复所选档位。", "Turn off battery saver to use your selected rate.")
                else language("实际刷新率由设备和系统决定。", "The device and Android determine the actual refresh rate."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RefreshRate.entries.chunked(3).forEach { rates ->
                    Row(Modifier.fillMaxWidth()) {
                        rates.forEach { rate ->
                            ModeCell(
                                label = language.appearance(rate.label),
                                selected = displaySettings.refreshRate == rate,
                                modifier = Modifier.weight(1f),
                            ) { onDisplayChange(displaySettings.copy(refreshRate = rate)) }
                        }
                        repeat(3 - rates.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ModeCell(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    Box(
        modifier
            .padding(horizontal = 3.dp)
            .clip(MaterialTheme.shapes.small)
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .selectable(selected = selected, role = Role.RadioButton) {
                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 权限条目（带已开启状态） */
@Composable
internal fun GuideItem(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    onClick: () -> Unit,
) {
    val language = LocalVoyagerLanguage.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(description, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (granted) {
            Text(language("已开启", "On"), fontSize = 12.sp, color = incomeColor(), fontWeight = FontWeight.Medium)
        } else {
            Text(language("去开启 ›", "Enable ›"), fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
        }
    }
}

internal fun isBatteryOptimizationIgnored(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}

internal fun openAutoStartSettings(context: Context) {
    // 各厂商自启动管理页候选（v3.4.0 扩展覆盖：vivo/华为/荣耀/OPPO/一加/魅族/三星/小米）
    // 依次尝试，任一命中即打开；全不命中退回应用详情页
    val candidates = listOf(
        // vivo / iQOO
        ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
        // 华为 / EMUI
        ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
        ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity"),
        // 荣耀 / MagicOS
        ComponentName("com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
        // OPPO / ColorOS
        ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
        ComponentName("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
        // 一加 / OxygenOS
        ComponentName("com.oneplus.security", "com.oneplus.security.chainstart.ChainStartListActivity"),
        // 魅族 / Flyme
        ComponentName("com.meizu.safe", "com.meizu.safe.permission.SmartBGActivity"),
        // 三星 / One UI
        ComponentName("com.samsung.android.sm", "com.samsung.android.sm.ui.battery.BatteryActivity"),
        // 小米 / 红米 / MIUI
        ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
    )
    for (cn in candidates) {
        try {
            context.startActivity(
                Intent().apply {
                    component = cn
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            return
        } catch (_: Exception) {
            // 该机型无此组件，尝试下一家
        }
    }
    openAppDetails(context)
}

internal fun openBatteryOptimization(context: Context) {
    try {
        context.startActivity(
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    } catch (e: Exception) {
        openAppDetails(context)
    }
}

internal fun openAppDetails(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
    if (!tryOpenSettings(context, intent)) tryOpenSettings(context, Intent(Settings.ACTION_SETTINGS))
}

internal fun tryOpenSettings(context: Context, intent: Intent): Boolean =
    try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
