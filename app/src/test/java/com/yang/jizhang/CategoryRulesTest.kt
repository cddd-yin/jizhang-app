package com.yang.jizhang

import com.yang.jizhang.engine.BillImportPolicy
import com.yang.jizhang.engine.BillTableParser
import org.junit.Assert.*
import org.junit.Test

class CategoryRulesTest {
    @Test fun multiServicePlatformsUsePurchasedGoodsAcrossBusinessLines() {
        val items = mapOf(
            "布洛芬" to "医疗健康", "咖啡机" to "购物消费", "酒店预订" to "居住住房",
            "打车订单" to "交通出行", "电影票" to "娱乐休闲", "午餐套餐" to "餐饮美食",
            "话费充值" to "生活缴费", "专业教材" to "学习教育",
        )
        for (platform in listOf("美团", "京东", "大众点评", "饿了么", "淘宝闪购", "抖音", "快手", "高德", "携程", "飞猪")) {
            for ((item, category) in items) {
                assertEquals("$platform / $item", category,
                    CategoryRules.classify(platform, "商品名称：$item", isIncome = false))
            }
        }
    }

    @Test fun bareMultiServiceAndPaymentPlatformsStayUncertain() {
        for (platform in listOf("美团", "京东", "大众点评", "饿了么", "淘宝闪购", "高德", "携程", "飞猪",
            "抖音", "快手", "微信", "微信支付", "支付宝", "QQ钱包", "云闪付", "银行卡", "vivo 钱包")) {
            assertEquals(platform, "其他", CategoryRules.classify(platform, null, isIncome = false))
        }
    }

    @Test fun shoppingOnlyPlatformsRetainShoppingFallback() {
        for (platform in listOf("淘宝", "天猫", "拼多多", "得物", "闲鱼", "唯品会", "转转", "亚马逊")) {
            assertEquals(platform, "购物消费", CategoryRules.classify(platform, null, isIncome = false))
        }
    }

    @Test fun platformCompanyNamesAndOfficialSuffixesDoNotSupplyBusinessEvidence() {
        for (merchant in listOf("美团官方", "京东平台", "京东订单支付", "美团（官方）",
            "北京三快在线科技有限公司", "北京三快科技有限公司", "上海汉涛信息咨询有限公司")) {
            assertTrue(merchant, CategoryRules.isPlatformMerchant(merchant))
            assertEquals(merchant, "其他", CategoryRules.classify(merchant, null, learned = "餐饮美食"))
        }
    }

    @Test fun specificStoresAreNotDiscardedAsPlatformAggregators() {
        assertFalse(CategoryRules.isPlatformMerchant("美团买药"))
        assertFalse(CategoryRules.isPlatformMerchant("京东健康"))
        assertFalse(CategoryRules.isPlatformMerchant("京东南城便利店"))
        assertEquals("医疗健康", CategoryRules.classify("京东健康", null))
    }

    @Test fun itemEvidenceOverridesMerchantAndWeakDeliveryLabel() {
        assertEquals("购物消费", CategoryRules.classify("星巴克", "商品名称：咖啡机"))
        assertEquals("医疗健康", CategoryRules.classify("美团外卖", "商品名称：布洛芬"))
        assertEquals("娱乐休闲", CategoryRules.classify("美团闪购", "商品名称：电影票"))
        assertEquals("餐饮美食", CategoryRules.classify("医院", "商品名称：医院食堂午餐套餐"))
    }

    @Test fun productDescriptionCanDisambiguateWithoutExplicitFieldLabels() {
        assertEquals("购物消费", CategoryRules.classify("美团", "本次购买咖啡滤纸"))
        assertEquals("交通出行", CategoryRules.classify("京东", "本次订单为火车票"))
        assertEquals("居住住房", CategoryRules.classify("携程", "酒店住宿订单"))
    }

    @Test fun allPurchaseFieldAliasesProvideStrongEvidence() {
        for (field in listOf("商品名称", "商品说明", "商品描述", "商品信息", "商品", "订单名称", "订单内容",
            "订单项目", "服务名称", "消费项目", "缴费项目")) {
            assertEquals(field, "医疗健康", CategoryRules.classify("京东", "$field：布洛芬"))
        }
    }

    @Test fun standaloneLabelsAndSameLineFieldsAreRecognized() {
        assertEquals("学习教育", CategoryRules.classify("京东", "商品名称\n专业教材\n付款方式\n地铁"))
        assertEquals("学习教育", CategoryRules.classify("京东", "商品名称：专业教材 付款方式：地铁"))
        assertEquals("学习教育", CategoryRules.classify("京东", "商品名称：\n专业教材"))
    }

    @Test fun irrelevantPaymentAccountIdsAndDiscountsCannotHijackClassification() {
        for (field in listOf("支付方式", "付款方式", "扣款方式", "收款方式", "支付渠道", "付款账户",
            "收款账户", "扣款账户", "支付账户", "付款银行卡", "付款机构", "银行卡尾号", "交易单号",
            "订单号", "商户订单号", "商家订单号", "用户编号", "订单编号", "交易时间", "付款时间",
            "优惠信息", "优惠金额", "优惠", "营销活动", "付款金额", "实付金额", "交易金额", "账户余额")) {
            assertEquals(field, "其他", CategoryRules.classify("美团", "$field：12306 电影票 布洛芬"))
        }
    }

    @Test fun conflictingPurchaseFieldsStayUncertain() {
        assertEquals("其他", CategoryRules.classify("美团", "商品名称：咖啡机\n商品说明：布洛芬"))
        assertEquals("自定义", CategoryRules.classify("南城小店", "商品名称：咖啡机\n商品说明：布洛芬", learned = "自定义"))
    }

    @Test fun ambiguousContextKeywordsDoNotChooseAnArbitraryCategory() {
        assertEquals("其他", CategoryRules.classify(null, "备注：奶茶 电影"))
    }

    @Test fun specificProductEvidenceOverridesRememberedCategory() {
        assertEquals("购物消费", CategoryRules.classify("南城小店", "商品名称：机械键盘", learned = "餐饮美食"))
    }

    @Test fun storeMemoryIsKeptWhenNoStrongerProductEvidenceExists() {
        assertEquals("我的分类", CategoryRules.classify("南城小店", "普通消费", learned = "我的分类"))
        assertEquals("其他", CategoryRules.classify("美团", "普通消费", learned = "餐饮美食"))
    }

    @Test fun specificBusinessWordsBeatWeakPlatformDefaults() {
        val cases = mapOf("美团外卖" to "餐饮美食", "京东商城" to "购物消费", "美团单车" to "交通出行",
            "京东健康" to "医疗健康", "美团买药" to "医疗健康", "美团闪购" to "购物消费")
        for ((text, category) in cases) assertEquals(text, category, CategoryRules.guess(text))
    }

    @Test fun fullWidthCaseAndWhitespaceNormalizationPreservesMeaning() {
        assertEquals("娱乐休闲", CategoryRules.classify("  ＳＴＥＡＭ  ", ""))
        assertEquals("餐饮美食", CategoryRules.classify("ｋｆｃ", ""))
        assertEquals("学习教育", CategoryRules.classify("京东", "商品名称：　专业教材　"))
        assertEquals("a b", CategoryRules.normalizeText(" Ａ\t  Ｂ "))
    }

    @Test fun asciiKeywordsUseWordBoundaries() {
        assertEquals("其他", CategoryRules.guess("steamship"))
        assertEquals("其他", CategoryRules.guess("7110"))
        assertEquals("购物消费", CategoryRules.guess("711"))
        assertEquals("娱乐休闲", CategoryRules.guess("Steam 游戏充值"))
    }

    @Test fun incomeDoesNotGetMisclassifiedByPurchasedGoods() {
        assertEquals("收入进账", CategoryRules.classify("京东", "退款 商品名称：咖啡机", isIncome = true))
        assertEquals("收入进账", CategoryRules.guess("工资到账"))
        assertEquals("其他", CategoryRules.guess("工资", isIncome = false))
    }

    @Test fun personalTransfersAndSalaryIncomeAreDistinguished() {
        assertEquals("红包转账", CategoryRules.guess("收到转账", isIncome = true))
        assertEquals("红包转账", CategoryRules.guess("转账给小明", isIncome = false))
        assertEquals("红包转账", CategoryRules.classify("红包", null, isIncome = true))
        assertEquals("收入进账", CategoryRules.guess("收到转账 工资", isIncome = true))
        assertEquals("自定义收入", CategoryRules.classify("小明", "收到转账", isIncome = true, learned = "自定义收入"))
    }

    @Test fun absentEvidenceStaysOtherAndNullableInputsAreAccepted() {
        assertEquals("其他", CategoryRules.guess(null, "", "   "))
        assertEquals("其他", CategoryRules.classify(null, null, channel = "微信", isIncome = false))
        assertEquals("其他", CategoryRules.classify("南城小店", null))
    }

    @Test fun importedExplicitCategoriesArePreservedEvenAgainstRulesAndMemory() {
        for (category in listOf("医疗健康", "我的自定义分类", "其他")) {
            val bill = imported(category = category, description = "商品名称：咖啡机")
            assertEquals(category, BillImportPolicy.categoryFor(bill) { error("明确分类不应查询记忆") })
        }
    }

    @Test fun importedBlankCategoriesUseGoodsAndQueryMemoryLazily() {
        var hints = 0
        val bill = imported(category = " \t", description = "商品名称：布洛芬")
        assertEquals("医疗健康", BillImportPolicy.categoryFor(bill) { hints++; "购物消费" })
        assertEquals(1, hints)
        assertEquals("收入进账", BillImportPolicy.categoryFor(imported(income = true)))
        assertEquals("我的分类", BillImportPolicy.categoryFor(imported(party = "南城小店")) { "我的分类" })
    }

    private fun imported(
        category: String = "", description: String = "", party: String = "京东", income: Boolean = false,
    ) = BillTableParser.Row(0L, 1200L, income, party, description, category, "", null)
}
