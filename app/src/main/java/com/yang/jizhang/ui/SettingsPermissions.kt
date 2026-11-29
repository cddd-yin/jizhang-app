package com.yang.jizhang.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yang.jizhang.engine.WalletNotificationDiagnostics
import com.yang.jizhang.engine.keepalive.ListenerHealth
import com.yang.jizhang.engine.payment.ScreenPaymentMonitor

@Composable
internal fun SettingsPermissionsSection(
    context: Context,
    language: VoyagerLanguage,
    listenerState: ListenerHealth.DisplayState,
    screenPermission: Boolean,
    screenEnabled: Boolean,
    screenConnected: Boolean,
    listenerEnabled: Boolean,
    postNotificationsGranted: Boolean,
    batteryIgnored: Boolean,
    onScreenEnabledChange: (Boolean) -> Unit,
) {
    SettingsHeader(language("支付结果页识别", "Payment screen detection"))
    SettingsCard {
        val accessibilityGranted = screenPermission || screenConnected
        val canToggle = accessibilityGranted || screenEnabled
        GuideItem(
            icon = Icons.Outlined.AccessibilityNew,
            title = language("无障碍服务", "Accessibility service"),
            description = language(
                "打开系统无障碍，选择「Voyager · 支付结果页识别」",
                "In Android Accessibility, select Voyager payment screen detection",
            ),
            granted = accessibilityGranted,
        ) { openAccessibilitySettings(context) }
        CardDivider()
        Row(
            Modifier.fillMaxWidth().toggleable(
                value = screenEnabled,
                enabled = canToggle,
                role = Role.Switch,
                onValueChange = {
                    ScreenPaymentMonitor.setEnabled(context, it)
                    onScreenEnabledChange(it)
                },
            ).padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(language("识别支付成功页", "Detect payment success screens"), fontWeight = FontWeight.SemiBold)
                Text(
                    when {
                        screenEnabled && screenConnected -> language("运行中，识别结果进入待确认账单", "Running. Detections appear in Pending review.")
                        screenEnabled -> language("等待系统连接无障碍服务", "Waiting for Android to connect the service.")
                        else -> language("仅识别微信、支付宝当前可读的结果页，数据留在本机", "Read visible WeChat and Alipay payment results and keep detections on the device.")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = screenEnabled, onCheckedChange = null, enabled = canToggle)
        }
    }

    // ── 权限引导与通知记账状态 ──
    SettingsHeader(language("通知与后台设置", "Notifications and background settings"))
    SettingsCard {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val (dot, label) = when (listenerState) {
                ListenerHealth.DisplayState.CONNECTED -> incomeColor() to language("通知记账运行中", "Notification tracking is on")
                ListenerHealth.DisplayState.RECOVERING -> warnColor() to language("支付监听重连中", "Reconnecting to payment notifications")
                ListenerHealth.DisplayState.NEED_PERMISSION -> expenseColor() to language("通知记账未开启", "Notification tracking is off")
            }
            Box(Modifier.size(9.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.width(10.dp))
            Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(
                when (listenerState) {
                    ListenerHealth.DisplayState.CONNECTED -> language("支付后自动入账", "Record payments automatically")
                    ListenerHealth.DisplayState.RECOVERING -> language("点权限项修复", "Check permissions below")
                    ListenerHealth.DisplayState.NEED_PERMISSION -> language("开启下方权限", "Grant notification access below")
                },
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        CardDivider()
        GuideItem(
            icon = Icons.Outlined.NotificationsActive,
            title = language("读取通知（通知使用权）", "Read notifications"),
            description = language(
                "打开系统的 Voyager 通知使用权页面，允许读取支付和钱包通知",
                "Open Android notification access for Voyager to read payment and wallet notifications",
            ),
            granted = listenerEnabled,
        ) { openListenerSettings(context) }
        CardDivider()
        GuideItem(
            icon = Icons.Outlined.Notifications,
            title = language("发送提醒（应用通知）", "Send reminders"),
            description = language(
                "打开「应用信息 → 通知」，管理「已记一笔」和待确认提醒",
                "Open App info → Notifications to manage recording and review reminders",
            ),
            granted = postNotificationsGranted,
        ) { openAppNotifications(context) }
        CardDivider()
        Text(
            language(
                "通知使用权和无障碍服务分别在系统专用页面授权。「应用信息 → 权限」可能显示未请求任何权限。",
                "Android manages notification access and accessibility on dedicated pages. App info → Permissions may show no requests.",
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
        CardDivider()
        ActionItem(
            icon = Icons.Outlined.PowerSettingsNew,
            title = language("自启动", "Auto-start"),
            description = language("打开手机的自启动设置", "Open your phone’s auto-start settings"),
        ) { openAutoStartSettings(context) }
        CardDivider()
        GuideItem(
            icon = Icons.Outlined.BatteryChargingFull,
            title = language("忽略电池优化", "Battery optimization"),
            description = language("查看系统对 Voyager 的后台电池限制", "Check Android’s battery restrictions for Voyager"),
            granted = batteryIgnored,
        ) { openBatteryOptimization(context) }
        CardDivider()
        ActionItem(
            icon = Icons.Outlined.Info,
            title = language("系统应用信息", "System app info"),
            description = language("查看系统中的 Voyager 应用信息", "View Voyager in Android settings"),
        ) { openAppDetails(context) }
    }

    SettingsHeader(language("vivo 钱包通知", "vivo Wallet notifications"))
    SettingsCard {
        val walletEvents by remember(context) {
            WalletNotificationDiagnostics.observe(context.applicationContext)
        }.collectAsStateWithLifecycle(initialValue = emptyList())
        val timeFormat = remember { java.text.SimpleDateFormat("MM-dd HH:mm:ss", java.util.Locale.ROOT) }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            if (walletEvents.isEmpty()) {
                Text(language("尚未收到 vivo 钱包通知", "No vivo Wallet notifications received"))
            }
            walletEvents.forEach { event ->
                val time = timeFormat.format(java.util.Date(event.time))
                val kind = if (event.billHint) language("记账提示", "Bill notification") else language("其他通知", "Other notification")
                val amount = if (event.amount) language("有金额", "Amount detected") else language("无金额", "No amount detected")
                val direction = if (event.direction) language("有收支方向", "Direction detected") else language("无收支方向", "No direction detected")
                val recovery = if (event.recovered) language(" · 重连补收", " · Recovered") else ""
                Text("$time · $kind · $amount · $direction$recovery", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

// ── 系统权限与设置 ──

internal fun isPostNotificationsGranted(context: Context): Boolean =
    NotificationManagerCompat.from(context).areNotificationsEnabled()

internal fun openListenerSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
            Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
            ListenerHealth.componentOf(context).flattenToString(),
        )
        if (tryOpenSettings(context, detail)) return
    }
    if (!tryOpenSettings(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))) {
        openAppDetails(context)
    }
}

private fun openAppNotifications(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    if (!tryOpenSettings(context, intent)) openAppDetails(context)
}

private fun openAccessibilitySettings(context: Context) {
    if (!tryOpenSettings(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))) openAppDetails(context)
}
