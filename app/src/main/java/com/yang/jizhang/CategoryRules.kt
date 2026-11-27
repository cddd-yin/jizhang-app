package com.yang.jizhang

import java.text.Normalizer
import java.util.Calendar
import java.util.Locale

/** 根据交易描述关键词猜测分类 */
object CategoryRules {

    private val RULES = listOf(
        // ═══ 餐饮 ═══
        listOf(
            "麦当劳", "肯德基", "KFC", "星巴克", "瑞幸", "喜茶", "奈雪",
            "外卖", "餐饮", "餐厅", "饭店", "食堂",
            "奶茶", "咖啡", "蛋糕", "面包", "烧烤", "火锅", "小吃",
            "早餐", "简餐", "食府", "烘焙", "茶饮",
            "必胜客", "汉堡王", "海底捞", "西贝", "呷哺", "真功夫",
            "蜜雪冰城", "茶百道", "古茗", "沪上阿姨", "霸王茶姬", "面馆"
        ) to "餐饮美食",
        // ═══ 交通 ═══
        listOf(
            "滴滴", "高德", "打车", "出租车", "地铁", "公交", "一卡通",
            "加油", "加油站", "中石油", "中石化", "壳牌", "停车",
            "高速", "ETC", "过路费", "火车", "12306", "机票", "高铁", "铁路",
            "哈啰", "青桔", "美团单车",
            "曹操出行", "T3出行", "花小猪", "首汽", "神州", "共享单车",
            "航空", "出行"
        ) to "交通出行",
        // ═══ 购物 ═══
        listOf(
            "淘宝", "天猫", "京东", "拼多多", "苏宁", "国美",
            "唯品会", "得物", "闲鱼", "转转", "亚马逊",
            "良品铺子",
            "商城", "超市", "便利店", "711", "全家", "罗森",
            "优衣库", "ZARA", "H&M", "耐克", "阿迪", "李宁", "安踏",
            "抖音商城", "抖音超市", "快手小店", "小红书商城",
            "华为商城", "小米商城", "Apple Store", "数码", "电器", "蓝牙耳机",
            "叮咚买菜", "盒马", "每日优鲜", "永辉", "大润发", "沃尔玛",
            "山姆", "Costco", "开市客", "物美", "华润万家", "联华", "购物",
            "商场", "美宜佳", "名创优品", "胖东来", "朴朴超市"
        ) to "购物消费",
        // ═══ 生活缴费 ═══
        listOf(
            "物业", "物业费", "水电", "电费", "水费", "燃气", "天然气",
            "宽带", "话费", "中国移动", "中国联通", "中国电信", "网费", "流量包",
            "缴费", "校园网", "宿舍电费"
        ) to "生活缴费",
        // ═══ 居住 ═══
        listOf(
            "房租", "租金", "房贷",
            "装修", "家具", "家电", "建材", "五金",
            "家政", "保洁", "房屋维修", "管道", "开锁",
            "酒店", "住宿", "民宿", "宾馆", "公寓"
        ) to "居住住房",
        // ═══ 娱乐 ═══
        listOf(
            "王者荣耀", "和平精英", "原神", "网易游戏", "腾讯游戏",
            "Steam", "游戏", "点券", "钻石", "皮肤",
            "电影", "影院", "猫眼", "淘票票",
            "爱奇艺", "优酷", "腾讯视频", "B站", "哔哩哔哩", "哔哩",
            "网易云", "QQ音乐", "Spotify",
            "KTV", "酒吧", "迪厅", "游乐", "景区", "门票",
            "直播", "打赏", "视频会员", "音乐会员", "演出"
        ) to "娱乐休闲",
        // ═══ 医疗 ═══
        listOf(
            "医院", "诊所", "药店", "药房", "大药房", "老百姓",
            "挂号", "门诊", "住院", "体检", "疫苗",
            "口腔", "牙科", "眼科", "皮肤科", "检验费",
            "美团买药", "京东健康", "阿里健康", "叮当快药", "购药", "处方药"
        ) to "医疗健康",
        // ═══ 教育 ═══
        listOf(
            "学校", "培训", "教育", "课程", "学费", "辅导",
            "书店", "图书", "当当", "文具",
            "考试", "教材", "网课", "教辅", "报名费",
            "得到课程", "知乎盐选", "极客时间", "慕课", "书本", "打印"
        ) to "学习教育",
        // ═══ 收入进账 ═══
        listOf(
            "工资", "薪资", "薪水", "奖金", "分红", "理财", "利息", "收益",
            "报销", "返现", "奖励", "退税", "稿费", "劳务费", "利息入账"
        ) to "收入进账",
    )

    private const val OTHER = "其他"
    private const val INCOME = "收入进账"
    private const val TRANSFER = "红包转账"
    private val shoppingPlatforms = listOf("淘宝", "天猫", "拼多多", "得物", "闲鱼", "唯品会", "转转", "亚马逊")
    private val multiServicePlatforms = listOf("美团", "大众点评", "饿了么", "淘宝闪购", "京东", "抖音", "快手", "高德", "携程", "飞猪")
    private val paymentPlatforms = listOf("微信", "微信支付", "支付宝", "qq", "qq钱包", "云闪付", "银行卡", "vivo钱包", "vivo 钱包")
    private val platforms = shoppingPlatforms + multiServicePlatforms + paymentPlatforms
    private val platformSuffixes = setOf("", "平台", "支付", "收款", "官方", "订单", "订单支付", "官方旗舰店", "官方店")
    private val platformCompanies = setOf("北京三快在线科技有限公司", "北京三快科技有限公司", "上海汉涛信息咨询有限公司")
    private val platformTag = Regex("""\((?:官方|平台|商户|收款)\)$""")
    private val spaces = Regex("""[\t ]+""")
    private val purchaseFields = listOf(
        "商品名称", "商品说明", "商品描述", "商品信息", "商品", "订单名称", "订单内容",
        "订单项目", "服务名称", "消费项目", "缴费项目",
    )
    private val contextFields = listOf("交易说明", "交易类型", "交易对方", "商户名称", "商户", "订单说明", "备注", "收款方")
    private val ignoredFields = listOf(
        "支付方式", "付款方式", "扣款方式", "收款方式", "支付渠道", "付款账户", "收款账户",
        "扣款账户", "支付账户", "付款银行卡", "付款机构", "银行卡尾号", "交易单号", "订单号",
        "商户订单号", "商家订单号", "用户编号", "订单编号", "交易时间", "付款时间", "优惠信息",
        "优惠金额", "优惠", "营销活动", "付款金额", "实付金额", "交易金额", "账户余额",
    )
    private val receiptLabels = purchaseFields + contextFields + ignoredFields
    private val receiptField = Regex(
        receiptLabels.sortedByDescending(String::length)
            .joinToString("|", prefix = "(", postfix = """)\s*:\s*"""),
    )
    private val receiptSeparator = Regex("""[\r\n;|。]""")

    private val purchaseRules = listOf(
        listOf(
            "买药", "在线问诊", "处方药", "非处方药", "布洛芬", "感冒灵", "药品订单",
            "挂号费", "门诊费", "牙齿矫正", "医用口罩", "医用敷料",
        ) to "医疗健康",
        listOf(
            "买菜", "小象超市", "歪马送酒", "生鲜配送", "商超配送", "日用百货", "咖啡机", "咖啡滤纸",
            "手机壳", "游戏手柄", "机械键盘", "电饭煲", "洗衣液", "纸巾", "抽纸", "充电宝", "充电器",
            "洗发水", "火锅底料", "方便面", "游戏鼠标", "咖啡胶囊", "口罩", "数据线",
        ) to "购物消费",
        listOf("酒店预订", "酒店订单", "民宿预订", "酒店住宿", "客房", "保洁上门", "房租缴纳") to "居住住房",
        listOf(
            "打车订单", "网约车", "单车骑行", "美团单车", "骑行卡", "机票订单", "火车票", "高铁票",
            "地铁乘车", "公交乘车", "停车费", "租车订单", "过路费",
        ) to "交通出行",
        listOf("电影票", "演唱会门票", "景区门票", "电影购票", "游戏充值", "游戏点券", "视频会员", "音乐会员") to "娱乐休闲",
        listOf(
            "餐品", "堂食", "到店餐饮", "餐饮团购", "校园食堂", "职工食堂", "医院食堂", "午餐套餐",
            "晚餐套餐", "火锅套餐", "奶茶券", "咖啡券",
        ) to "餐饮美食",
        listOf("手机充值", "话费充值", "燃气缴费", "校园卡充值", "校园网缴费", "水电缴费") to "生活缴费",
        listOf("课程报名", "考试报名", "专业教材", "教辅资料", "培训课程", "教育课程", "续交学费") to "学习教育",
    ).flatMap { (words, category) -> words.map { Rule(it, category) } }

    private val weakRules = listOf(
        listOf("京东商城", "美团闪购") to "购物消费",
        listOf("美团外卖", "饿了么外卖", "外卖订单", "外卖") to "餐饮美食",
    ).flatMap { (words, category) -> words.map { Rule(it, category) } }

    private val specificRules = RULES.flatMap { (words, category) ->
        words.map { normalizeText(it) }.filterNot { it in platforms || it == "外卖" }
            .map { Rule(it, category) }
    }
    private val expenseRules = specificRules.filter { it.category != INCOME }
    private val incomeRules = specificRules.filter { it.category == INCOME }
    private val transferPhrases = listOf(
        "微信转账", "支付宝转账", "转账给", "收到转账", "个人转账", "朋友转账", "转账收款",
        "向你转账", "发出红包", "发送红包", "收到红包", "微信红包", "群红包", "个人收款", "收款码",
    )

    private data class Rule(val word: String, val category: String) {
        private val asciiWord = if (word.all { it in 'a'..'z' || it in '0'..'9' || it in " &-" }) {
            Regex("(?<![a-z0-9])" + Regex.escape(word) + "(?![a-z0-9])")
        } else null

        fun matches(text: String) = asciiWord?.containsMatchIn(text) ?: (word in text)
    }

    /** 平台汇总商户无法代表单笔消费，不参与记忆（含之前已学习的记录）。 */
    fun isPlatformMerchant(merchant: String): Boolean {
        val cleaned = platformTag.replace(normalizeText(merchant), "").trim()
        return cleaned in platformCompanies || platforms.any { platform ->
            cleaned.startsWith(platform) && cleaned.removePrefix(platform).trim() in platformSuffixes
        }
    }

    fun guess(vararg texts: String?, isIncome: Boolean? = null, learned: String? = null): String =
        classify(
            merchant = null,
            details = texts.filterNotNull().joinToString("\n"),
            isIncome = isIncome,
            learned = learned,
        )

    fun classify(
        merchant: String?,
        details: String?,
        channel: String? = null,
        isIncome: Boolean? = null,
        learned: String? = null,
    ): String {
        val party = normalizeText(merchant.orEmpty())
        val (items, context) = readOrderEvidence(normalizeText(details.orEmpty()))
        val combined = "$party ${items.joinToString(" ")} $context"
        val platformMerchant = isPlatformMerchant(party)
        val remembered = learned?.takeUnless { platformMerchant }
        val transfer = denotesTransfer(party, combined)
        if (isIncome == true) {
            return remembered ?: if (transfer && incomeRules.none { it.matches(combined) }) TRANSFER else INCOME
        }

        val itemMatches = items.flatMap { leaders(purchaseRules, it) }.toSet()
            .ifEmpty { items.flatMap { leaders(expenseRules, it) }.toSet() }
        if (itemMatches.isNotEmpty()) return itemMatches.singleOrNull() ?: remembered ?: OTHER

        val purchaseMatches = leaders(purchaseRules, combined)
        if (purchaseMatches.isNotEmpty()) return purchaseMatches.singleOrNull() ?: remembered ?: OTHER
        if (remembered != null) return remembered

        val merchantMatches = if (platformMerchant) emptySet() else leaders(expenseRules, party)
        if (merchantMatches.size == 1) return merchantMatches.single()
        val contextMatches = leaders(expenseRules, context)
        if (contextMatches.isNotEmpty()) return contextMatches.singleOrNull() ?: OTHER
        if (merchantMatches.isNotEmpty()) return OTHER
        if (isIncome == null && incomeRules.any { it.matches(combined) }) return INCOME
        if (transfer) return TRANSFER
        return leaders(weakRules, combined).singleOrNull() ?: if (
            "淘宝闪购" !in combined && shoppingPlatforms.any { it in "$combined ${channel.orEmpty()}" }
        ) "购物消费" else OTHER
    }

    internal fun normalizeText(text: String): String =
        spaces.replace(Normalizer.normalize(text, Normalizer.Form.NFKC), " ").trim().lowercase(Locale.ROOT)

    /** 付款渠道、单号和优惠信息不参与分类。 */
    private fun readOrderEvidence(details: String): Pair<List<String>, String> {
        val items = mutableListOf<String>()
        val context = mutableListOf<String>()
        fun addField(label: String?, value: String) {
            if (value.isBlank() || label in ignoredFields) return
            if (label in purchaseFields) items += value else context += value
        }
        var standaloneLabel: String? = null
        for (raw in details.split(receiptSeparator)) {
            val section = raw.trim()
            if (section.isEmpty()) continue
            val labelOnly = section.removeSuffix(":").trim()
            if (labelOnly in receiptLabels) {
                standaloneLabel = labelOnly
                continue
            }
            val fields = receiptField.findAll(section).toList()
            addField(standaloneLabel, section.substring(0, fields.firstOrNull()?.range?.first ?: section.length))
            standaloneLabel = null
            fields.forEachIndexed { index, field ->
                val end = fields.getOrNull(index + 1)?.range?.first ?: section.length
                val value = section.substring(field.range.last + 1, end)
                val label = field.groupValues[1]
                if (value.isBlank() && index == fields.lastIndex) {
                    standaloneLabel = label
                } else {
                    addField(label, value)
                }
            }
        }
        return items to context.joinToString(" ")
    }

    private fun denotesTransfer(party: String, text: String): Boolean =
        party in setOf("转账", "红包") ||
            text.trim() in setOf("转账", "红包") ||
            transferPhrases.any(text::contains)

    /** 同等级证据按最长具体词组比较，平票请调用者保留不确定性。 */
    private fun leaders(rules: List<Rule>, text: String): Set<String> {
        if (text.isBlank()) return emptySet()
        var longest = 0
        val categories = mutableSetOf<String>()
        for (rule in rules) {
            if (rule.word.length < longest || !rule.matches(text)) continue
            if (rule.word.length > longest) {
                categories.clear()
                longest = rule.word.length
            }
            categories += rule.category
        }
        return categories
    }

    /** 各分类对应的图标（emoji，简洁直观；自定义分类走 🏷️） */
    fun icon(category: String): String = when (category) {
        "餐饮美食" -> "🍜"
        "交通出行" -> "🚌"
        "购物消费" -> "🛒"
        "生活缴费" -> "💡"
        "居住住房" -> "🏠"
        "娱乐休闲" -> "🎮"
        "医疗健康" -> "💊"
        "收入进账" -> "💰"
        "红包转账" -> "🧧"
        "学习教育" -> "📚"
        "其他" -> "📦"
        else -> "🏷️"
    }

    val ALL_CATEGORIES = listOf(
        "餐饮美食", "交通出行", "购物消费", "生活缴费", "居住住房",
        "娱乐休闲", "医疗健康", "学习教育", "红包转账", "收入进账", "其他",
    )

    /** 月份区间工具：返回 [startMillis, endMillis) */
    fun monthRange(year: Int, month1based: Int): LongArray {
        val cal = Calendar.getInstance().apply {
            set(year, month1based - 1, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val start = cal.timeInMillis
        cal.add(Calendar.MONTH, 1)
        return longArrayOf(start, cal.timeInMillis)
    }
}
