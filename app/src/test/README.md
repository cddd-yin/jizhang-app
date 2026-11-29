# 核心记账引擎 JVM 测试

测试入口：`app/src/test/java/com/yang/jizhang/`。共 7 个测试类、147 个 JUnit `@Test` 方法；方法内的表驱动样本不单独计数。

| 测试类 | 方法数 | 核心场景 |
| --- | ---: | --- |
| `engine/BillParserTest` | 29 | 微信、支付宝、付款码、QQ、云闪付、电商、银行、vivo 钱包；噪声、收支方向、商户、金额优先级及待确认 |
| `CategoryRulesTest` | 22 | 十种多业务平台 × 八类商品；平台歧义、正文与商品证据、记忆、转账、导入原分类保留 |
| `engine/DuplicateGuardTest` | 16 | 手写只读 DAO fake；商户证据矩阵；15s/60s/150s/10min 边界；通知时间与处理延迟 |
| `engine/AutoBookEngineTest` | 19 | 生产编排实际调用的纯待确认决策；原因优先级、静默入队、事件身份、屏幕支付引用判重 |
| `engine/NotificationReplayPolicyTest` | 6 | 45 分钟补收上限、5 分钟自动入账阈值及非法时间 |
| `engine/SheetReaderTest` | 32 | 真实字节流的支付宝/微信 CSV，三种分隔符 × 五种编码，正负金额与借贷列，真实内存 ZIP/XLSX，损坏文件及归档限制 |
| `engine/BillTableParserTest` | 23 | 表头、状态、金额精度及溢出、借贷方向、严格日期、时区、Excel 两种日期系统、旧导入时间兼容 |

`EngineTestFixtures.kt` 提供只读 `TxDao` fake 和 OOXML ZIP 构造器。所有账单样本在内存中生成，无外部文件、网络、设备或真实数据库依赖。日期解析固定使用 `Asia/Shanghai`，去重测试显式传入事件时间与处理时间。

测试依赖为 JUnit 4.13.2、与生产版本一致的 coroutines-test 1.9.0，以及为 Excel 提供真实 XML Pull 实现的 xpp3 1.1.4c。未开启 Android stub 默认返回值，意外访问 Android Framework 仍应让测试失败。

归档资源限制目前验证了条目数超限和非法 Excel 列号；24 MiB 单文件、48 MiB 累计解压与 100 万单元格的资源阈值尚未构造压力样本。

为避开 Android 编排，`AutoBookPolicy` 抽出了原有待确认决策，`BillImportPolicy` 抽出了原有分类保留策略。测试覆盖这些生产调用的核心函数；Room 事务、ContentResolver、通知发出、预算和小组件副作用仍需设备或集成验收。

本次另有两处局部修正：空商户回填为渠道名时，不再绕过双方无商户的 15 秒去重窗口；支付宝 CSV 的“交易分类”列现在可以保留原分类。相应回归断言已加入。

注意：没有显式收支或借贷列时，通用导入沿用已有“正数支出、负数收入”约定。明确收支列优先于金额符号，借贷金额列优先于通用金额与方向列。淘宝等购物平台保留购物兜底；仅有美团、京东等多业务平台或支付平台名称时归“其他”。

本次仅完成源码静态审查与 diff 检查，未调用 JDK/Gradle，未测量覆盖率百分比。由 Antigravity 在本机仓库目录执行：

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

JUnit 应报告 147 个测试方法；如依赖尚未缓存，首次运行需要解析上述 Maven 依赖。HTML 报告位于 `app/build/reports/tests/testDebugUnitTest/index.html`，XML 位于 `app/build/test-results/testDebugUnitTest/`。构建通过后仍需区分 JVM 核心验收与设备侧通知/数据库验收。
