package com.yang.jizhang.ui

import android.content.Context
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun SettingsDataSection(
    context: Context,
    language: VoyagerLanguage,
    scope: CoroutineScope,
    importing: Boolean,
    importPicker: ActivityResultLauncher<Array<String>>,
    restorePicker: ActivityResultLauncher<Array<String>>,
    pendingCount: Int,
    onOpenReview: () -> Unit,
    onExport: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenRecurring: () -> Unit,
    onManageCategories: () -> Unit,
) {
    // ── 周期记账 ──
    SettingsHeader(language("周期记账", "Recurring transactions"))
    SettingsCard {
        ActionItem(Icons.Outlined.Autorenew, language("周期规则", "Recurring rules"), language("房租、工资、订阅等固定收支按周/月自动入账", "Automatically record rent, salary and subscriptions weekly or monthly")) {
            onOpenRecurring()
        }
    }

    // ── 数据管理 ──
    SettingsHeader(language("数据管理", "Data management"))
    SettingsCard {
        ActionItem(
            Icons.Outlined.Notifications,
            language("待确认账单", "Review transactions"),
            if (pendingCount > 0) language("$pendingCount 条待处理", "Pending: $pendingCount") else language("暂无待确认账单", "Nothing to review"),
            onOpenReview,
        )
        CardDivider()
        ActionItem(
            Icons.Outlined.Upload,
            if (importing) language("正在导入账单…", "Importing transactions…") else language("导入账单", "Import transactions"),
            language("支持 CSV、TSV、TXT、Excel (.xlsx / .xlsm) 和 ZIP", "CSV, TSV, TXT, Excel (.xlsx / .xlsm) and ZIP"),
        ) {
            if (!importing) importPicker.launch(arrayOf("*/*"))
        }
        CardDivider()
        ActionItem(Icons.Outlined.Archive, language("归档账单", "Archived transactions"), language("查看、恢复或彻底删除已归档账单", "View, restore or permanently delete archived transactions"), onOpenArchive)
        CardDivider()
        ActionItem(Icons.Outlined.Download, language("导出账单 CSV", "Export CSV"), language("导出本月或全部账单，可分享、可再导入", "Share or reimport transactions from this month or all time")) {
            onExport()
        }
        CardDivider()
        ActionItem(Icons.Outlined.SaveAlt, language("完整备份（换机必用）", "Full backup"), language("账单 + 预算 + 周期规则 一个 JSON 全打包", "Save transactions, budgets and recurring rules in one JSON file")) {
            scope.launch {
                val uri = com.yang.jizhang.util.BackupHelper.exportFull(context)
                if (uri != null) {
                    com.yang.jizhang.engine.BillExporter.share(context, uri, "application/json")
                    android.widget.Toast.makeText(context, language("完整备份已导出到 下载/Jizhang", "Full backup saved to Downloads/Jizhang"), android.widget.Toast.LENGTH_LONG).show()
                } else {
                    android.widget.Toast.makeText(context, language("没有可备份的数据", "Nothing to back up"), android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
        CardDivider()
        ActionItem(Icons.Outlined.Restore, language("恢复备份", "Restore backup"), language("选择完整备份 JSON，幂等合并不产生重复", "Merge a full JSON backup without duplicates")) {
            restorePicker.launch(arrayOf("application/json", "text/json", "text/plain", "*/*"))
        }
        CardDivider()
        val learnerSize = remember { mutableIntStateOf(com.yang.jizhang.util.CategoryLearner.size(context)) }
        ActionItem(
            Icons.Outlined.Psychology,
            language("重置智能分类", "Reset smart categories"),
            language("已学习 ${learnerSize.intValue} 条商户→分类映射，越用越准；重置后回到关键词规则", "Learned ${learnerSize.intValue} merchant rules. Reset to the built-in rules."),
        ) {
            com.yang.jizhang.util.CategoryLearner.clear(context)
            learnerSize.intValue = 0
            android.widget.Toast.makeText(context, language("智能分类已重置", "Smart categories reset"), android.widget.Toast.LENGTH_SHORT).show()
        }
        CardDivider()
        ActionItem(
            Icons.Outlined.Category,
            language("管理分类", "Manage categories"),
            language("内置 11 类 + 自定义 ${com.yang.jizhang.util.CategoryStore.custom(context).size} 类，可增删", "11 built-in and ${com.yang.jizhang.util.CategoryStore.custom(context).size} custom categories"),
        ) {
            onManageCategories()
        }
    }
}

@Composable
internal fun SettingsAboutSection(
    context: Context,
    language: VoyagerLanguage,
) {
    // ── 关于 ──
    SettingsHeader(language("关于", "About"))
    SettingsCard {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            // 版本号动态取自 PackageManager（v3.8.0 修复：此前硬编码 v3.0.0 一直显示过时）
            val versionName = remember {
                runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
                    .getOrDefault("")
            }
            Text("Voyager v$versionName", fontSize = 15.sp, modifier = Modifier.weight(1f))
        }
        CardDivider()
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.DeleteSweep,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(language("数据仅存本机", "On-device storage"), fontSize = 15.sp)
                Text(
                    language("无网络权限，不上传任何数据；导出 CSV 可自行备份", "Your data stays on this device. Export a CSV to make a backup."),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun SettingsHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 8.dp),
    )
}

@Composable
internal fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = cardShape(),
        border = cardBorder(),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column { content() }
    }
}

@Composable
internal fun CardDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 48.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outline,
    )
}


/** 普通操作条目 */
@Composable
internal fun ActionItem(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
) {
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
        Text("›", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
    }
}
