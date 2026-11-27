package com.yang.jizhang.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Backspace
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yang.jizhang.CategoryRules
import com.yang.jizhang.data.TxEntity

/**
 * 记一笔 / 编辑账单（全屏，Expenso 计算器键盘同款交互）：
 * 支出/收入分段 → 选分类 → 填备注 → 键盘敲金额 → 右上角 ✓ 保存。
 * draft：分享/划词入口预填草稿（仅添加模式生效）。
 */
@Composable
fun TxEditor(
    tx: TxEntity?,
    onClose: () -> Unit,
    onSave: (amountCents: Long, isIncome: Boolean, category: String, note: String, categorySelected: Boolean) -> Unit,
    onArchive: () -> Unit,
    draft: ShareDraftItem? = null,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val language = LocalVoyagerLanguage.current
    var isIncome by remember { mutableStateOf(tx?.isIncome ?: (draft?.isIncome ?: false)) }
    var category by remember {
        mutableStateOf(
            tx?.category
                ?: draft?.category
                ?: if (tx?.isIncome == true) "收入进账" else "餐饮美食"
        )
    }
    var categorySelected by remember { mutableStateOf(tx == null) }
    // 分类列表动态：内置 + 自定义（v3.12.0），记账页内可直接新增
    var categories by remember { mutableStateOf(com.yang.jizhang.util.CategoryStore.all(context)) }
    var showAddCategory by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf(tx?.note ?: draft?.note ?: "") }
    var amountText by remember {
        mutableStateOf(
            tx?.let { t ->
                (t.amountCents / 100).toString() + "." + (t.amountCents % 100).toString().padStart(2, '0')
            } ?: draft?.let { d ->
                (d.amountCents / 100).toString() + "." + (d.amountCents % 100).toString().padStart(2, '0')
            }
            ?: ""
        )
    }

    val cents = parseCents(amountText)
    val valid = cents > 0
    val voyager = LocalJzStyle.current == JzStyle.VOYAGER
    val signal = voyagerSignalColor()

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            // 底部：导航栏与键盘取并集避让（Android 15 强制 edge-to-edge 下不重叠、不留双份空隙）
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
    ) {
        Column(Modifier.fillMaxSize()) {
            // 顶栏：关闭 | 标题 | 归档(编辑时) | 保存
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Outlined.Close, contentDescription = language("关闭", "Close"), tint = MaterialTheme.colorScheme.onSurface)
                }
                if (tx != null) Spacer(Modifier.width(40.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        if (tx == null) language("记一笔", "Add transaction") else language("编辑账单", "Edit transaction"),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    if (tx != null) {
                        val timeText = remember(tx.time, language) {
                            java.text.SimpleDateFormat(
                                language("M月d日 HH:mm", "MMM d, HH:mm"),
                                language.locale,
                            ).format(java.util.Date(tx.time))
                        }
                        Text(
                            "$timeText · ${language.sourceLabel(tx.source)}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (tx != null) {
                    IconButton(onClick = onArchive) {
                        Icon(
                            Icons.Outlined.Archive,
                            contentDescription = language("归档", "Archive"),
                            tint = expenseColor(),
                        )
                    }
                }
                val saveBg = if (voyager) signal else MaterialTheme.colorScheme.primary
                val saveFg = if (voyager) androidx.compose.ui.graphics.Color(0xFFFAF5EC) else MaterialTheme.colorScheme.onPrimary
                Box(
                    Modifier
                        .padding(end = 8.dp)
                        .size(40.dp)
                        .clip(if (voyager) Reverse99CutShape else CircleShape)
                        .background(if (valid) saveBg else saveBg.copy(alpha = 0.35f))
                        .clickable(enabled = valid) {
                            onSave(cents, isIncome, category, note.trim(), categorySelected)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Check, contentDescription = language("保存", "Save"), tint = saveFg)
                }
            }

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
            ) {
                Spacer(Modifier.height(6.dp))

                // ── 支出 / 收入分段 ──
                Surface(
                    color = if (voyager) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
                    shape = if (voyager) Reverse99CutShape else MaterialTheme.shapes.large,
                    border = if (voyager) BorderStroke(0.65.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(if (voyager) 0.dp else 5.dp)) {
                        SegOption(
                            language("支出", "Expense"), Icons.Outlined.ArrowDownward, !isIncome,
                            Modifier.weight(1f),
                        ) {
                            isIncome = false
                            if (category == "收入进账") category = "餐饮美食"
                        }
                        SegOption(
                            language("收入", "Income"), Icons.Outlined.ArrowUpward, isIncome,
                            Modifier.weight(1f),
                        ) {
                            isIncome = true
                            if (category == "餐饮美食") category = "收入进账"
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // ── 分类选择 ──
                Text(
                    language("分类", "Category"),
                    fontSize = 12.sp,
                    letterSpacing = if (voyager) 0.6.sp else 0.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                // 内置 + 自定义分类 + 末尾「添加」格（v3.12.0）
                (categories + listOf("__add__")).chunked(4).forEach { rowCats ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        rowCats.forEach { cat ->
                            if (cat == "__add__") {
                                CategoryPick(
                                    category = "添加",
                                    emoji = "➕",
                                    selected = false,
                                    modifier = Modifier.weight(1f),
                                ) { showAddCategory = true }
                            } else {
                                CategoryPick(
                                    category = cat,
                                    selected = cat == category,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    category = cat
                                    categorySelected = true
                                }
                            }
                        }
                        // 补齐最后一行空位
                        repeat(4 - rowCats.size) { Spacer(Modifier.weight(1f)) }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // ── 备注 ──
                Surface(
                    color = if (voyager) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
                    shape = if (voyager) Reverse99CutShape else MaterialTheme.shapes.medium,
                    border = if (voyager) BorderStroke(0.65.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    androidx.compose.foundation.text.BasicTextField(
                        value = note,
                        onValueChange = { if (it.length <= 30) note = it },
                        singleLine = true,
                        textStyle = androidx.compose.material3.LocalTextStyle.current.copy(
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                        decorationBox = { inner ->
                            Box {
                                if (note.isEmpty()) {
                                    Text(
                                        language("备注（可选）", "Note (optional)"),
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                inner()
                            }
                        },
                    )
                }

                Spacer(Modifier.height(14.dp))
            }

            // ── 金额显示 + 键盘 ──
            if (voyager) {
                val paperAmountColor = when {
                    amountText.isEmpty() -> R99MutedInk.copy(alpha = 0.6f)
                    isIncome -> androidx.compose.ui.graphics.Color(0xFF286950)
                    else -> R99Ink
                }
                Column(Modifier.fillMaxWidth()) {
                    // 1999 实体棉纸纹理金额读数区 + 利齿子儿
                    Reverse99PaperSurface(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            androidx.compose.foundation.Image(
                                painter = androidx.compose.ui.res.painterResource(com.yang.jizhang.R.drawable.r99_coin_sharpodonty),
                                contentDescription = null,
                                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "¥",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Medium,
                                color = paperAmountColor,
                            )
                            Spacer(Modifier.width(6.dp))
                            Box(
                                Modifier.weight(1f).horizontalScroll(rememberScrollState(), reverseScrolling = true),
                            ) {
                                Text(
                                    amountText.ifEmpty { "0.00" },
                                    style = MaterialTheme.typography.displayLarge,
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.Normal,
                                    letterSpacing = (-0.5).sp,
                                    color = paperAmountColor,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            if (amountText.isNotEmpty()) {
                                Text(
                                    language("清空", "Clear"),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = signal,
                                    modifier = Modifier
                                        .clickable { amountText = "" }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                    // 下方极简暗炭数字键盘
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Keypad(
                            onDigit = { d -> amountText = appendDigit(amountText, d) },
                            onDot = { if (!amountText.contains('.')) amountText = amountText.ifEmpty { "0" } + "." },
                            onBackspace = { amountText = amountText.dropLast(1) },
                        )
                    }
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.large.copy(
                        bottomEnd = androidx.compose.foundation.shape.ZeroCornerSize,
                        bottomStart = androidx.compose.foundation.shape.ZeroCornerSize,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                            val amountColor = when {
                                amountText.isEmpty() -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                isIncome -> incomeColor()
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "¥",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = amountColor,
                                )
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    Modifier.weight(1f).horizontalScroll(rememberScrollState(), reverseScrolling = true),
                                ) {
                                    Text(
                                        amountText.ifEmpty { "0.00" },
                                        style = MaterialTheme.typography.displayLarge,
                                        fontSize = 38.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = (-0.5).sp,
                                        color = amountColor,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                                if (amountText.isNotEmpty()) {
                                    Text(
                                        language("清空", "Clear"),
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { amountText = "" }
                                            .padding(6.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Keypad(
                                onDigit = { d -> amountText = appendDigit(amountText, d) },
                                onDot = { if (!amountText.contains('.')) amountText = amountText.ifEmpty { "0" } + "." },
                                onBackspace = { amountText = amountText.dropLast(1) },
                            )
                        }
                    }
                }
            }
        }

        if (showAddCategory) {
            AddCategoryDialog(
                onDismiss = { showAddCategory = false },
                onAdded = { name ->
                    categories = com.yang.jizhang.util.CategoryStore.all(context)
                    category = name
                    categorySelected = true
                    showAddCategory = false
                },
            )
        }
    }
}

@Composable
private fun SegOption(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val voyager = LocalJzStyle.current == JzStyle.VOYAGER
    val activeBg = if (voyager) voyagerSignalColor() else MaterialTheme.colorScheme.primary
    val activeFg = if (voyager) androidx.compose.ui.graphics.Color(0xFFFFF8EE) else MaterialTheme.colorScheme.onPrimary
    Row(
        modifier
            .clip(if (voyager) Reverse99CutShape else RoundedCornerShape(50))
            .background(if (selected) activeBg else androidx.compose.ui.graphics.Color.Transparent)
            .clickable {
                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (selected) activeFg else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) activeFg else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CategoryPick(
    category: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    emoji: String? = null,
    onClick: () -> Unit,
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val language = LocalVoyagerLanguage.current
    val label = if (emoji != null) language("添加", "Add") else language.category(category)
    Column(
        modifier.clickable {
            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
            onClick()
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val voyager = LocalJzStyle.current == JzStyle.VOYAGER
        val signal = voyagerSignalColor()
        val pickShape = if (voyager) Reverse99CutShape else CircleShape
        val tileBg = if (voyager) {
            if (selected) signal.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surface
        } else {
            if (selected) categoryHue(category) else categoryHue(category).copy(alpha = 0.16f)
        }
        Box(
            Modifier
                .size(50.dp)
                .clip(pickShape)
                .background(tileBg)
                .then(
                    if (voyager) Modifier.border(
                        if (selected) 1.5.dp else 0.65.dp,
                        if (selected) signal else MaterialTheme.colorScheme.outlineVariant,
                        pickShape,
                    ) else Modifier
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (voyager && selected && emoji == null) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .size(4.5.dp)
                        .background(signal),
                )
            }
            if (emoji != null) {
                androidx.compose.material3.Icon(
                    Icons.Rounded.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            } else if (voyager) {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(r99CategoryDrawable(category)),
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                    modifier = Modifier.size(34.dp),
                )
            } else {
                androidx.compose.material3.Icon(
                    categoryIcon(category),
                    contentDescription = null,
                    tint = if (selected) readableOn(categoryHue(category)) else categoryHue(category),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) {
                if (voyager) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.primary
            } else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (language == VoyagerLanguage.ENGLISH) 2 else 1,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 键盘：3×4 数字区 + 退格（按压带触感反馈） */
@Composable
private fun Keypad(
    onDigit: (Char) -> Unit,
    onDot: () -> Unit,
    onBackspace: () -> Unit,
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val language = LocalVoyagerLanguage.current
    val english = language == VoyagerLanguage.ENGLISH
    val keyHeight = if (english) 48.dp else 52.dp
    val rowSpacing = if (english) 8.dp else 8.dp
    val keys = listOf(
        listOf('1', '2', '3'),
        listOf('4', '5', '6'),
        listOf('7', '8', '9'),
        listOf('.', '0', '⌫'),
    )
    val voyager = LocalJzStyle.current == JzStyle.VOYAGER
    val keyShape = if (voyager) Reverse99CutShape else MaterialTheme.shapes.medium
    Column(verticalArrangement = Arrangement.spacedBy(rowSpacing)) {
        keys.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { k ->
                    Box(
                        Modifier
                            .weight(1f)
                            .height(keyHeight)
                            .clip(keyShape)
                            .background(if (voyager) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant)
                            .then(
                                if (voyager) Modifier.border(0.6.dp, MaterialTheme.colorScheme.outline, keyShape)
                                else Modifier
                            )
                            .clickable {
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                when (k) {
                                    '.' -> onDot()
                                    '⌫' -> onBackspace()
                                    else -> onDigit(k)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (k == '⌫') {
                            Icon(
                                Icons.Outlined.Backspace,
                                contentDescription = language("退格", "Backspace"),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp),
                            )
                        } else {
                            Text(
                                k.toString(),
                                style = MaterialTheme.typography.displaySmall,
                                fontSize = 22.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun appendDigit(current: String, d: Char): String {
    if (current == "0") return d.toString()
    val dot = current.indexOf('.')
    if (dot >= 0) {
        if (current.length - dot - 1 >= 2) return current // 最多两位小数
    } else if (current.length >= 8) {
        return current // 整数位上限 8 位
    }
    return current + d
}

private fun parseCents(s: String): Long {
    if (s.isEmpty()) return 0
    val parts = s.split(".")
    val yuan = parts[0].toLongOrNull() ?: 0L
    val fen = when {
        parts.size == 1 -> 0L
        parts[1].isEmpty() -> 0L
        parts[1].length == 1 -> (parts[1].toLongOrNull() ?: 0L) * 10
        else -> parts[1].take(2).toLongOrNull() ?: 0L
    }
    return yuan * 100 + fen
}

/** 新增自定义分类对话框（v3.12.0），成功后选中新分类 */
@Composable
private fun AddCategoryDialog(
    onDismiss: () -> Unit,
    onAdded: (String) -> Unit,
) {
    val language = LocalVoyagerLanguage.current
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(language("添加分类", "Add category"), fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            Column {
                Text(
                    language("如：养宠 / 汽车 / 母婴（1-6 个字，最多 20 个）",
                        "For example, Pets or Car. Use 1–6 characters, up to 20 categories."),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                androidx.compose.material3.OutlinedTextField(
                    value = text,
                    onValueChange = {
                        if (it.length <= 6) text = it
                        error = null
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    isError = error != null,
                    supportingText = error?.let { { Text(language.categoryError(it), fontSize = 12.sp) } },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(
                enabled = text.isNotBlank(),
                onClick = {
                    val err = com.yang.jizhang.util.CategoryStore.add(context, text)
                    if (err == null) {
                        onAdded(text.trim())
                    } else {
                        error = err
                    }
                },
            ) { Text(language("添加", "Add"), fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text(language("取消", "Cancel")) }
        },
    )
}
