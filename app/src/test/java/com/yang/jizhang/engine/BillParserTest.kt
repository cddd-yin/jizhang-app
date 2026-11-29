package com.yang.jizhang.engine

import com.yang.jizhang.data.Source
import org.junit.Assert.*
import org.junit.Test

class BillParserTest {
    private val wechat = "com.tencent.mm"
    private val alipay = "com.eg.android.AlipayGphone"

    private fun parse(text: String, pkg: String = wechat, title: String = ""): BillParser.Bill =
        requireNotNull(BillParser.parse(pkg, title, text)) { "$pkg / $title / $text" }

    @Test fun parsesExpensesFromEverySupportedChannel() {
        val channels = listOf(
            wechat to "微信", alipay to "支付宝", "com.tencent.mobileqq" to "QQ钱包",
            "com.unionpay" to "云闪付", "com.taobao.taobao" to "淘宝",
            "com.jingdong.app.mall" to "京东", "com.jd.jrapp" to "京东",
            "com.xunmeng.pinduoduo" to "拼多多", "com.shizhuang.duapp" to "得物",
        )
        for ((pkg, channel) in channels) {
            val bill = parse("支付成功12.30元，商户名称：南城小店", pkg)
            assertEquals(pkg, 1230L, bill.amountCents)
            assertFalse(pkg, bill.isIncome)
            assertEquals(pkg, channel, bill.channel)
            assertEquals(pkg, "南城小店", bill.merchant)
            assertFalse(pkg, bill.needsReview)
            assertNull(pkg, bill.reviewReason)
        }
    }

    @Test fun refundsRemainIncomeEvenWhenPaymentWordsArePresent() {
        val packages = listOf(wechat, alipay, "com.tencent.mobileqq", "com.unionpay",
            "com.taobao.taobao", "com.jingdong.app.mall", "com.jd.jrapp",
            "com.xunmeng.pinduoduo", "com.shizhuang.duapp")
        for (pkg in packages) {
            val bill = parse("支付交易退款成功8.88元，商户名称：南城小店", pkg)
            assertTrue(pkg, bill.isIncome)
            assertEquals(pkg, 888L, bill.amountCents)
            assertFalse(pkg, bill.needsReview)
        }
    }

    @Test fun paymentCodeReceiptsAreExpensesRatherThanPayeeIncome() {
        for (pkg in listOf(wechat, alipay)) {
            val bill = parse("付款码支付成功18.80元\n收款方：南城小店\n付款方式：银行卡", pkg)
            assertFalse(pkg, bill.isIncome)
            assertEquals(pkg, 1880L, bill.amountCents)
        }
    }

    @Test fun recipientLabelsDoNotTurnOutgoingPaymentIntoIncome() {
        for (label in listOf("收款方", "收款人", "收款账户", "收款银行", "收款二维码", "收款码")) {
            assertFalse(label, parse("已支付6.50元，$label：南城小店").isIncome)
        }
    }

    @Test fun incomingPersonalPaymentExtractsPayer() {
        val bill = parse("小明向你付款20.01元")
        assertTrue(bill.isIncome)
        assertEquals(2001L, bill.amountCents)
        assertEquals("小明", bill.merchant)
    }

    @Test fun transferToSomeoneWinsConflictingDirectionSignals() {
        val bill = parse("转账给小明，已支付20元，转账收款")
        assertFalse(bill.isIncome)
        assertEquals(2000L, bill.amountCents)
    }

    @Test fun bankNotificationsRequireAccountAndLedgerSignals() {
        val expense = parse("尾号1234账户支出人民币100.25元，商户名称：南城小店", "com.bank.mobile")
        val income = parse("尾号1234账户收入5000元", "com.android.mms")
        assertEquals("银行卡", expense.channel)
        assertEquals(10025L, expense.amountCents)
        assertFalse(expense.isIncome)
        assertEquals("南城小店", expense.merchant)
        assertTrue(income.isIncome)
        assertEquals(500000L, income.amountCents)
    }

    @Test fun unrelatedAppsCannotClaimOrdinaryPaymentText() {
        assertNull(BillParser.parse("com.example.chat", "", "支付成功12元"))
        assertNull(BillParser.parse("com.bank.mobile", "", "账户消费12元"))
        assertNull(BillParser.parse("com.bank.mobile", "", "尾号1234余额12元"))
    }

    @Test fun filtersMarketingSecurityCreditAndDeliveryNoise() {
        val noise = listOf("优惠券", "领红包", "抽奖", "积分", "会员日", "活动", "立减", "满减",
            "折扣", "验证码", "校验码", "动态码", "口令", "待支付", "待付款", "未支付",
            "自动取消", "超时未支付", "花呗", "白条", "借呗", "备用金", "分期", "还款提醒",
            "账单提醒", "最低还款", "快递", "取件码", "登录提醒", "版本更新", "已发货",
            "物流", "发货提醒", "降价", "秒杀", "预售", "购物车", "拼团成功", "催付",
            "直播福利", "签到", "种草", "求拼单", "好友助力", "小荷包", "亲情卡", "亲密付")
        for (word in noise) {
            assertNull(word, BillParser.parse(wechat, "支付成功", "已支付12元，$word"))
        }
    }

    @Test fun filtersDatedStatementNotices() {
        for (date in listOf("2026-11-29", "2026/11/29", "2026年11月29日")) {
            assertNull(date, BillParser.parse(alipay, "${date}账单", "支付12元"))
        }
    }

    @Test fun missingDirectionOrAmountDoesNotProduceABill() {
        for (text in listOf("", "收到一条消息", "南城小店12元", "支付成功", "收款到账")) {
            assertNull(text, BillParser.parse(wechat, "", text))
        }
    }

    @Test fun supportsCurrencySymbolsFullWidthCharactersAndThousands() {
        val samples = mapOf("已支付¥12.30" to 1230L, "已支付￥１２．３０" to 1230L,
            "已支付 12元" to 1200L, "已支付1,234.56元" to 123456L,
            "已支付0.01元" to 1L, "已支付999999.99元" to 99999999L)
        for ((text, cents) in samples) {
            val bill = parse(text)
            assertEquals(text, cents, bill.amountCents)
            assertFalse(text, bill.needsReview)
        }
    }

    @Test fun rejectsZeroNegativeOverLimitAndMalformedAmounts() {
        for (amount in listOf("0", "0.00", "-12.30", "−12.30", "1000000", "1,000,000", "12.345", "1,23.45")) {
            assertNull(amount, BillParser.parse(wechat, "", "支付金额：${amount}元"))
        }
    }

    @Test fun aggregateCountDoesNotBecomeAnAmount() {
        val bill = parse("[12条] 已支付8.50元", title = "[2条] 微信支付")
        assertEquals(850L, bill.amountCents)
        assertFalse(bill.classificationDetails.contains("条]"))
    }

    @Test fun actualPaymentWinsOverOrderPriceDiscountAndBalance() {
        val bill = parse("支付成功\n原交易金额：100元\n应付金额：90元\n优惠金额：10元\n实付金额：80元\n账户余额：900元")
        assertEquals(8000L, bill.amountCents)
        assertFalse(bill.needsReview)
    }

    @Test fun actualReceiptWinsOverOriginalPayment() {
        val bill = parse("退款到账，原支付金额：100元，实收金额：80元，账户余额：900元", alipay)
        assertTrue(bill.isIncome)
        assertEquals(8000L, bill.amountCents)
    }

    @Test fun balanceOrOriginalAmountAloneIsNotAPaymentAmount() {
        for (text in listOf("支付成功，账户余额：100元", "支付成功，原交易金额：100元", "支付成功，应付金额：100元")) {
            assertNull(text, BillParser.parse(wechat, "", text))
        }
    }

    @Test fun conflictingAmountsAtSamePriorityRequireReview() {
        val bill = parse("支付成功20元，已支付30元")
        assertEquals(2000L, bill.amountCents)
        assertTrue(bill.needsReview)
        assertEquals("通知含多个不同金额", bill.reviewReason)
        assertEquals(0.55f, bill.confidence, 0.0001f)
    }

    @Test fun repeatedIdenticalAmountsDoNotCreateAmbiguity() {
        val bill = parse("支付成功20元，已支付20元")
        assertEquals(2000L, bill.amountCents)
        assertFalse(bill.needsReview)
    }

    @Test fun oneExplicitUnitCanClarifyRepeatedSameAmount() {
        val bill = parse("实付20，实付20元")
        assertFalse(bill.needsReview)
        assertEquals(0.95f, bill.confidence, 0.0001f)
    }

    @Test fun missingCurrencyUnitRequiresReview() {
        val bill = parse("支付金额：12.30")
        assertEquals(1230L, bill.amountCents)
        assertTrue(bill.needsReview)
        assertEquals("金额缺少明确单位", bill.reviewReason)
        assertEquals(0.6f, bill.confidence, 0.0001f)
    }

    @Test fun longNotificationsLowerConfidenceWithoutLosingReceiptEvidence() {
        val bill = parse("已支付12元\n商品名称：机械键盘\n" + "附注".repeat(300))
        assertEquals(0.85f, bill.confidence, 0.0001f)
        assertFalse(bill.needsReview)
        assertEquals(60, requireNotNull(bill.rawSnippet).length)
        assertEquals(512, bill.classificationDetails.length)
        assertTrue(bill.classificationDetails.contains("\n商品名称：机械键盘\n"))
    }

    @Test fun extractsMerchantFromPaymentSentenceAndStoreLabel() {
        for (text in listOf("在星巴克支付12元", "已支付12元，星巴克店铺")) {
            assertEquals(text, "星巴克", parse(text).merchant)
        }
        assertEquals("", parse("已支付12元").merchant)
    }

    @Test fun fingerprintIncludesChannelDirectionAmountAndMerchant() {
        assertEquals("微信|false|1230|南城小店", parse("已支付12.30元，商户名称：南城小店").fingerprint)
        assertNotEquals(parse("已支付12元").fingerprint, parse("退款12元").fingerprint)
        assertNotEquals(parse("已支付12元").fingerprint, parse("已支付12元", alipay).fingerprint)
    }

    @Test fun vivoWalletRequiresReviewAndProvidesClassificationWithoutRawSnippet() {
        val bill = parse("钱包已为你自动记账\n支出：18.80元\n商品名称：布洛芬", BillParser.VIVO_WALLET_PACKAGE)
        assertEquals(Source.VIVO_WALLET, bill.channel)
        assertEquals(1880L, bill.amountCents)
        assertFalse(bill.isIncome)
        assertTrue(bill.needsReview)
        assertEquals("医疗健康", bill.suggestedCategory)
        assertNull(bill.rawSnippet)
        assertEquals("", bill.classificationDetails)
        assertNull(bill.reviewReason)
    }

    @Test fun vivoWalletAllowsRepeatedIdenticalIncomeAmount() {
        val bill = parse("单笔自动记账通知\n收入：10元\n收入：10元", BillParser.VIVO_WALLET_PACKAGE)
        assertTrue(bill.isIncome)
        assertEquals(1000L, bill.amountCents)
    }

    @Test fun vivoWalletRejectsUnmarkedUnitlessConflictingAndNoisyMessages() {
        for (text in listOf("支出：10元", "自动记账单 支出：10", "自动记账单 支出：10元 支出：20元",
            "自动记账单 支出：10元 收入：10元", "自动记账单 支出：0元", "自动记账单 支出：10元 优惠券")) {
            assertNull(text, BillParser.parse(BillParser.VIVO_WALLET_PACKAGE, "", text))
        }
    }

    @Test fun prefilterRecognizesChannelsBanksAndWalletMarkers() {
        assertTrue(BillParser.mightBeBill(wechat, "普通通知", ""))
        assertFalse(BillParser.mightBeBill(wechat, "验证码", "支付12元"))
        assertTrue(BillParser.mightBeBill("com.bank.mobile", "尾号1234", "收入12元"))
        assertFalse(BillParser.mightBeBill("com.example.app", "", "支付12元"))
        assertTrue(BillParser.mightBeBill(BillParser.VIVO_WALLET_PACKAGE, "自动记账单", ""))
        assertFalse(BillParser.mightBeBill(BillParser.VIVO_WALLET_PACKAGE, "钱包", "支出12元"))
    }

    @Test fun fullParserStillFiltersNoiseAcceptedByTheCheapPrefilter() {
        assertTrue(BillParser.mightBeBill(wechat, "微信支付", "验证码123456，已支付12元"))
        assertNull(BillParser.parse(wechat, "微信支付", "验证码123456，已支付12元"))
    }
}
