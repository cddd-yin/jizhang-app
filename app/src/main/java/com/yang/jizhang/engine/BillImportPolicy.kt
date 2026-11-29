package com.yang.jizhang.engine

import com.yang.jizhang.CategoryRules

internal object BillImportPolicy {
    /** 明确分类优先；只有分类缺失时才查询商户记忆并重新推断。 */
    fun categoryFor(bill: BillTableParser.Row, learned: () -> String? = { null }): String =
        bill.category.ifBlank {
            CategoryRules.classify(
                merchant = bill.party,
                details = bill.description,
                isIncome = bill.income,
                learned = learned(),
            )
        }
}
