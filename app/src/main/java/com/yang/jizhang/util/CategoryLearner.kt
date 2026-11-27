package com.yang.jizhang.util

import android.content.Context
import com.yang.jizhang.CategoryRules
import org.json.JSONObject
import java.util.LinkedHashMap

/**
 * 记住用户明确选择的分类。新记录按收支区分，旧版记忆继续兼容。
 * 商户优先精确匹配，仅在带明确分店标记且分类一致时跨分店复用。
 */
object CategoryLearner {
    private const val PREFS = "jizhang_prefs"
    private const val KEY = "category_hints"
    private const val MAX_ENTRIES = 200
    private const val MIN_MERCHANT_LEN = 2
    private const val INCOME_PREFIX = "income|"
    private const val EXPENSE_PREFIX = "expense|"
    private val genericNotes = setOf("手动", "外部", "外部记账", "导入", "周期", "备注", "其他", "扫码付款", "收款码", "转账", "红包")
    private val numericReference = Regex("""\d{3,}""")
    private val branchSuffix = Regex("""(?:\s*\([^()\r\n]{1,22}(?:店|分校)\)|[ ·-][^()\r\n]{1,22}(?:店|分校))$""")

    private fun load(ctx: Context): LinkedHashMap<String, String> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            ?: return LinkedHashMap()
        return try {
            val obj = JSONObject(raw)
            LinkedHashMap<String, String>().apply {
                obj.keys().forEach { k -> put(k, obj.optString(k)) }
            }
        } catch (_: Exception) {
            LinkedHashMap()
        }
    }

    private fun save(ctx: Context, map: LinkedHashMap<String, String>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, obj.toString()).apply()
    }

    @Synchronized
    fun learn(context: Context, merchant: String?, category: String, isIncome: Boolean) {
        val key = merchantKey(merchant) ?: return
        val ctx = context.applicationContext
        if (category !in CategoryStore.all(ctx)) return
        val map = load(ctx)
        val scopedKey = (if (isIncome) INCOME_PREFIX else EXPENSE_PREFIX) + key
        map.remove(scopedKey)
        map[scopedKey] = category
        while (map.size > MAX_ENTRIES) {
            map.remove(map.keys.first())
        }
        save(ctx, map)
    }

    fun hint(context: Context, merchant: String?, isIncome: Boolean): String? {
        val key = merchantKey(merchant) ?: return null
        val app = context.applicationContext
        val stored = load(app)
        if (stored.isEmpty()) return null
        return resolveHint(key, isIncome, stored, CategoryStore.all(app).toSet())
    }

    internal fun resolveHint(
        merchant: String,
        isIncome: Boolean,
        stored: Map<String, String>,
        available: Set<String>,
    ): String? {
        val key = merchantKey(merchant) ?: return null
        val direction = if (isIncome) INCOME_PREFIX else EXPENSE_PREFIX
        stored[direction + key]?.takeIf { it in available }?.let { return it }
        stored[key]?.takeIf { it in available && legacyApplies(it, isIncome) }?.let { return it }
        val legacy = mutableMapOf<String, String>()
        val scoped = mutableMapOf<String, String>()
        for ((storedKey, category) in stored) {
            if (category !in available) continue
            when {
                storedKey.startsWith(direction) -> merchantKey(storedKey.removePrefix(direction))?.let { scoped[it] = category }
                storedKey.startsWith(INCOME_PREFIX) || storedKey.startsWith(EXPENSE_PREFIX) -> continue
                legacyApplies(category, isIncome) -> merchantKey(storedKey)?.let { legacy[it] = category }
            }
        }
        val candidates = legacy + scoped
        candidates[key]?.let { return it }
        val family = branchSuffix.replace(key, "").trim()
        return candidates.entries.filter { branchSuffix.replace(it.key, "").trim() == family }
            .map { it.value }.distinct().singleOrNull()
    }

    private fun legacyApplies(category: String, isIncome: Boolean): Boolean = when (category) {
        "收入进账" -> isIncome
        "红包转账" -> true
        else -> !isIncome || !CategoryStore.isBuiltin(category)
    }

    private fun merchantKey(merchant: String?): String? {
        val key = merchant?.let(CategoryRules::normalizeText) ?: return null
        return key.takeIf {
            it.length >= MIN_MERCHANT_LEN && it !in genericNotes && !CategoryRules.isPlatformMerchant(it) &&
                '¥' !in it && ':' !in it && '\n' !in it && !numericReference.containsMatchIn(it)
        }
    }

    fun size(context: Context): Int = load(context.applicationContext).size

    @Synchronized
    fun clear(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY).apply()
    }
}
