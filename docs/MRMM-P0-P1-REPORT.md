# MRMM 1.21.1 开发验收记录

基线为 NeoForge1.21.1 的 a24f67edd3ca3844fdd01bca30b2e280ec80fee9。目标仍为 0.7.2。未完成 P0 双端验收，暂缓发布。

## integration 迁移映射

旧前缀为 `io.github.xieshzai233.routerlogistics.integration`，下表相对 `io.github.xieshzai233.routerlogistics`。原有 logic 纯逻辑包、mixin 目标及注册 ID 不变。每次移动同时核查测试、显式导入、字符串引用、署名文件和资源。

|批次|新包|旧类|
|---|---|---|
|1|filter|ComponentFilter、ComponentFilterMenu、ComponentFilterEdit、ComponentRule、ComponentSampleMatch、InventorySlotOrder|
|1|upgrade|TimingEdit、TimingSettings、AdaptiveStatus、LogisticsUpgrades、LogisticsAugments|
|1|copier|RouterCopier、CopierOrder|
|1|diagnostics|RouterActivity、RouterDiagnostics、TransferPulse、JadeIntegration|
|2|module.fluid|FluidModule3、LogisticsModule、FluidRemainder、FluidTransfer、WorldFluidTransfer|
|2|module.world|ManagedLight、LightBudget、PositionModules|
|2|module.player|Feeding、PlayerPowerModule、PlayerPowerLogic、PlayerPowerSettings、PlayerPowerEdit|
|3|transfer|TransferModule、TransferCommands、TransferJournal、TransferPause、SettingsStore、ModuleDataPolicy、StockRouting、TankRouting|
|3|compat.mekanism|MekanismIntegration、ChemicalModule、ChemicalBudget、ChemicalTransfer、ChemicalTargets、ChemicalTankSlot、ChemicalFilterSamples、ChemicalFilterEdit|
|3|compat.pneumaticcraft、compat.ars、compat.curios|AirModule、PneumaticIntegration / SourceModule、ArsNouveauIntegration / PlayerPowerCurios|

共享的菜单、选项、无 Mekanism 类型的 ChemicalModuleOptions 契约和配方注册保留在 integration。Jade 通过注解发现，和诊断快照共用包级接口。JEI 入口仍在 client。

## 可执行的验证入口

全程仅使用隔离测试实例。JDK 21、Gradle 8.9、Python 3.11+。仓库无 Wrapper。Actions 执行 `gradle --no-daemon --stacktrace build`。常规开发机可用 `gradle tasks --all`、`gradle -PcheckTools -Pmatrix test build`。手机上不运行这些命令。独立工具测试为 `python3 -B -m unittest discover -s tools`。不在 Git 存储测试依赖、日志或世界。

### 依赖矩阵

`python3 tools/matrix.py /path/to/deps /path/to/mrmm.jar /new/output`。依赖目录只放对应版本的第三方模组，每个 ID 一份。按 TOML 读取必需依赖和侧别，每组单独写入 client、server 的 mods 和 instance.json，汇总见 matrix.json。清单列出文件、版本、SHA-256、声明范围、被强制带入的模组和缺失项。只解析依赖闭包，版本范围仍由加载器判定。可多次指定 `--group minimal --group full`。加 `--server-args /path/to/libraries/net/neoforged/neoforge/21.1.248/unix_args.txt` 会仅在新目录启动专服的 --initSettings 探测，不代为同意 EULA。discovery.log 只证明发现阶段。缺少必需依赖需读实际错误，不能以非零退出直接认定负例通过。

每组客户端日志为 `<组>/client/logs/latest.log`，专服日志为 `<组>/server/logs/latest.log`。完整验收要求单人进入、独立专服启动、登录、断开重连、保存并重启。先测新世界，再用一次性旧档副本记录缺失 ID 警告。对照 Java 21、Minecraft 1.21.1、NeoForge 最低 21.1.248 和目标环境 21.1.268、本体 13.2.7。任务中五种可选模组之外，JEI 仍为可选，需补单装及配合 Mekanism 的拖放验证。

|组合|额外操作|完整双端状态|
|---|---|---|
|minimal|基础流体、空白名单、无联动物品、菜单、配方和手册|受阻|
|only-mekanism|10.7.19 化学品模拟、拒收、余量|受阻|
|only-ars_nouveau|5.10.3 魔源罐，必须带 Curios 和 GeckoLib|受阻|
|only-pneumaticcraft|8.2.24 限压及反向保压|受阻|
|only-curios|9.5.1 饰品供电|受阻|
|only-jade|15.11.0 查看许可范围内的槽位|受阻|
|full|混合调度、复制、重连|受阻|
|minus-mekanism、minus-ars_nouveau、minus-pneumaticcraft、minus-jade|分别验证移除后的启动和依赖降级|受阻|
|minus-curios|Ars 要求 Curios，工具强制补入并标 forced。保留 Ars 且去掉 Curios 不属于支持组合|不适用|
|jade-client、jade-server|仅单侧时不能假设提供完整服务端数据，检查握手与降级|受阻|
|missing-router|故意移除本体，检查提示 13.2.7 或更高版本|未测|

### 性能与唤醒

采样器在 `tools/probe`，用 `gradle tickSamplerJar` 生成 `build/probe/mrmm-development-sampler.jar`。只用于隔离基准服务器，不进入发布 JAR。每轮从相同世界快照开新 JVM，固定硬件、堆、GC、模组、区块、速率、电源和玩家位置。每次只更换 MRMM，轮换执行顺序。每版本 0 台空场关、100/500/1000 台 × idle/full × off/on，独立重复 3 次。目标端按实际接收增量累计到记分板 `#received mrmm_units`（dummy）。在测试装置端设置计量，避免将请求量或路由器报告当作已送达。使用同一资源和单位，清空目标前计数，计数不可回绕，满载不允许断料。未接好计量时不能采满载。

示例 JVM 参数为 `-Dmrmm.scenario=baseline,100,full,on,1 -Xlog:gc=info:file=gc.log:uptimemillis,level,tags`。候选版使用 candidate。60 秒预热后记录 180 秒，结束写出 probe.csv，保留同目录 gc.log。MSPT 采自 ServerTickEvent.Pre 到 Post 的单调时钟差，TPS 和每秒速率按实际墙钟计算，堆峰值取每刻用量最大值，GC 取统一日志中暂停与采样窗口重叠的毫秒。此测量不含 Pre 前或 Post 后的其他工作，两个版本须用相同的采样器。

分别记录各规模开关状态下空闲 3600 刻后给料到首次实际送达的游戏刻。每组至少 20 次，记录表头 `version,routers,adaptive,trial,supply_tick,first_delivery_tick`，每行一次，不省略慢样本。使用 `python3 tools/join_ticks.py ticks.csv raw/*/` 合并独立目录，再用 `python3 tools/benchmark.py ticks.csv wake.csv output`。输入每刻一行，字段为 `version,routers,load,adaptive,run,tick,mspt,wall_ms,delivered,heap_mib,gc_ms`。输出 runs.csv、medians.csv、comparison.csv 和 wake.csv。P95 按排序后第 ceil(0.95n) 项，先计算每轮后取三轮中位数。节省率和吞吐损失均为（对照−当前）/对照，绝对差为当前−对照。基数小于 1e-6 不算百分比。P95 高于 50 ms 标记尖峰，平均 MSPT 增长或吞吐下降超过 5% 标记复测。只在复测定位热点后改性能。

无可用的成套基准世界、客户端、计量装置或真实原始样本。所有规模、空场和突发投料均未测，无法判断收益拐点、最慢场景和实测唤醒延迟。合成样本只在工具单测中生成。

## 验收记录

|编号|提交或环境|操作|预期|实际|状态|证据与跟进|
|---|---|---|---|---|---|---|
|基线|a24f67e|Gradle 8.9 tasks --all，test build|列出任务并编译|首次插件解析退出 1，离线重试缺缓存退出 1。在线本地构建在 neoFormDecompile 被中止，未生成基线包。已停止手机构建|受阻|基线沿用 0.7.2 原版 JAR，SHA-256 为 3e576271b9e1ef75948462040f3c0cab8d2c7ecf3ec92725d107bed3c5b246ba|
|基线|a24f67e|GitHub Actions build|原版可编译|退出 0|通过|[远端原版](https://github.com/xiezai-777/Modular-Routers-More-Modules/actions/runs/51319968918)|
|P0-01 A–D|Java 21 隔离容器|空源、拒收、非法返回、写入前后抛错、换槽|已知守恒，未知暂停|原版新增回归 164 项中失败 1 项，修复后 166 项通过，初始 161 项均保留|通过|InterruptedTransferTest、TransferRegressionTest、TransferSettlementTest|
|P0-01 B、E|995a22c|抽 250，送 80，退 30，二次二进制 NBT 重载|余 140，额度 80|流体余额只留一份，化学品记录保留已确认差额，未知结果无可领余额，重复调度只执行一次抽取|通过|[云测](https://github.com/xiezai-777/Modular-Routers-More-Modules/actions/runs/51322465359)，模拟库存与实际结算入口|
|P0-01 E–G|实机|保存重启、/mrmm status、异序加载、搬迁、复制、旧档强制中止|记录不丢失不复制|缺隔离旧档与可运行的双端环境|受阻|按下方流程由实机测试人员补验|
|P0-02|995a22c|检查清单、JVM 描述符、配方与手册|依赖隔离|15 组共 30 份清单，强制 Curios 已标记，缺本体为人为负例。基线仅最小和全装的 21.1.268 专服发现阶段到达 EULA 提示|通过|OptionalLinkageTest、ResourceCoverageTest、matrix.json，仅限已列步骤|
|P0-02|双端|完整启动、握手、重连、实际操作|各支持组合运行|无已授权 EULA 的测试实例或可用客户端，未将清单计为启动|受阻|按上表逐行补测|
|P1-01|ccf2061|真值表、数据编解码与旧模式|保持 ANY、ALL，新模式严格|自动化通过，嵌套容器、切换、复制器及菜单重连待实测|通过|ComponentSampleMatchTest、ComponentRuleTest，仅限自动化|
|P1-02|a50cedf → ccf2061|配置样例、缺键补齐、上下限、取整与预算|服务端限制可加载|首轮测试替身不能实现密封接口，改用 FML 实现后 172 项通过|通过|[首次失败](https://github.com/xiezai-777/Modular-Routers-More-Modules/actions/runs/51321220030)、[复测](https://github.com/xiezai-777/Modular-Routers-More-Modules/actions/runs/51321727834)|
|P1-02|实机|同维与跨维缺电、重连、超限后的重新启用|不提前扣取，目标保留|尚无游戏记录|未测|实机测试人员，合并前|
|P1-03|工具及环境|基线和候选对照|真实指标|仅提供采集与汇总工具，未得实测值|受阻|基准维护人，下一轮隔离专服测试|
|P1-04|ccf2061|三批静态引用检查、合并后云编译、单测、JAR 核查|类型和资源可解析|整体通过。未逐批运行游戏，未迁移 Forge|通过|verifyDistribution、OptionalLinkageTest，仅限构建与静态检查|
|P1-04|旧档|定位、菜单、暂停、复制器|兼容旧档|需要只读来源的可丢弃副本|受阻|实机测试人员，合并前|

### 实机对账补验

用单一水或氧气，禁用额外生产和消耗。在测试副本分别构造 A 空源、满目标与部分收取，B 250/80/30，C 在抽取、投递、退款前后抛错，D 换槽、错资源、超额返回。逐笔记录游戏刻、资源 ID、方向、两端维度和坐标、各端库存前后值、缓存、实际退款、确认余额、风险量、额度和阶段。已知差额等于抽取减送达、退款和确认未归还量。多端点逐个汇总，已在缓存中的数量不重复计入。空气使用 mL 并记限压和保压，魔源记两只罐，玩家供电分别记传输 FE 与操作费。

E 保存退出，重启两次，主手单件运行 `/mrmm status` 对照 UUID、余额和调用次数。F 移除强加载来源并确认区块实际卸载，按不同次序恢复三端，检查多目标降级。G 暂停时拆放、移出、复制，确认记录跟随原模块且目标无额外余额。对旧档副本重复 B、E。只在另一个可丢弃副本中强制中止，单列最后保存刻和恢复差异。无法确认的差额继续暂停，按 [对账操作](IMPLEMENTATION-STATUS.md) 处理。

版本、注册键、Mixin 名称和网络载荷 ID 未更改。所有游戏操作都需在隔离环境进行。代码复核、测试工具和云端构建由开发代理执行。实机未验证项进入下一轮测试，不设发布结论。
