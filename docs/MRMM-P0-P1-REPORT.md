# MRMM Forge 1.20.1 P0/P1 移植验收

## 双分支功能差异

比较 Forge 正式分支基线 `1bad52f` 及 NeoForge 正式分支 `a24f67e`。NeoForge 任务的现有实现另对照已有的云测快照 `dd0e2d0`，快照仍在独立验证分支。Forge 保持模组版本 0.7.2。

| 项目 | NeoForge 1.21.1 现有树，使用 NeoForge 21.1.248+ 与 MR 13.2.7+ | Forge 1.20.1 基线 | Forge 移植结果 |
|---|---|---|---|
| 环境 | Java 21、NeoForge 21.1.248、本体 13.2.7、NeoGradle 7.0.165 | Java 17、Forge 47.4.10、本体 12.1.1、ForgeGradle 6.0.54 | 已有。采用现有 ForgeGradle 重映射、Forge 元数据及 MR12 接口 |
| 存储与网络 | Data Components、注册感知编解码、NeoForge 载荷 | ItemStack NBT、CompoundTag、Forge SimpleChannel 协议 2 | 已有。保持 NBT 和原网络消息，过滤器用 Forge 菜单、原版容器消息与 DataSlot |
| P0-01 结算 | 已有结算、退避、暂停与对账。任务快照补了重载回归与持久阻断 | 已有独立结算、流体返还 NBT、日志与命令。部分未决路径会随退避过期 | 适配。复用现有账本，未决传输阻断，区分退款余额与风险量，覆盖连续两次 NBT 重载 |
| P0-02 可选依赖 | 已有条件联动。任务快照增加依赖矩阵、菜单隔离 | 已有 Mekanism、气动工艺、Ars、Curios、Jade 和 JEI。部分空菜单仍注册 | 适配。联动菜单随模组加载，保留旧档中的化学升级与拓展物品 ID，补依赖闭包检查 |
| P0-03 能力生命周期 | 使用 1.21.1 能力接口，不能直接复用 | 通过 Forge LazyOptional 获取流体、化学品、空气和供电容器 | 新增 Forge 处理。在本次操作内校验能力、区块、维度和持有者，重新调度时重新取能力 |
| P1-01 样本过滤 | 组件样本 ANY、ALL 和手动规则。任务快照新增 STRICT | 现有本体智能过滤器和各模块自带资源过滤，缺 MRMM 样本过滤器 | 新增 NBT 样本过滤器，ANY、ALL、STRICT 与独立耐久。1.21.1 组件编码及组件规则编辑器不适用 |
| P1-02 配置 | 默认流量、路由及休眠逻辑。任务快照已有服务端配置 | 使用本体配置和旧常量，MRMM 无独立服务端策略 | 适配同名配置及默认值，保持本体原有调度。Forge 原生能耗、侧别和权限分别核对 |
| P1-03 性能 | 两边都有自适应升级。任务快照有采样及统计工具 | 无该基准工具，已有 ECO 和同步相位处理 | 适配 Forge ServerTickEvent、Java 17 采样器及原始 CSV 汇总。无实测数据 |
| P1-04 结构 | 正式分支主要逻辑在 integration。任务快照按职责拆包 | integration 和 logic，另有 MR12 菜单、配方及网络适配 | 分批迁移 Forge 类及测试，保留 MR12 需要的共用入口和资源格式 |
| Mekanism | 10.7.19.85，统一化学品接口 | 10.4.16，气体、灌注、颜料和浆液各有能力 | 适配原有四种接口；每次传输维持原先按槽轮询、单种化学品和单一目标结果 |
| 其他联动 | PneumaticCraft 8.2.24、Ars 5.10.3、Curios 9.5.1、Jade 15.11.0、JEI 19.27.0.340 | PneumaticCraft 6.0.23、Ars 4.12.7、Curios 5.14.1、Jade 11.13.4、JEI 15.75.0.244 | 保留 Forge 依赖，引入的 GeckoLib 和 Mezz Config 仅作为 CI 矩阵中的第三方必需前置 |

## 修改及兼容性

- **P0-01**。使用 `TransferSettlement`、`TransferJournal` 和 `TransferPause`。从路由器移出模块后，主手单件执行 `/mrmm status`，记录含资源、阶段、确认的抽取、送达、退回量以及相关位置。流体的已确认退款余量为单一 `fluid_to_return`；识别旧 `held_fluid` 和两种 Amount 键。化学品退款未完成和未知写入仅记录证据。未知量不计作可领取余额，也不会因退避过期自动重试。命令和权限见 [传输对账](IMPLEMENTATION-STATUS.md#传输对账)。
- **P0-02**。化学、空气、魔源模块及菜单随对应依赖加载。JEI 插件仅在客户端提供联动，Curios 仅在安装后开放饰品槽。化学升级、拓展可保留在以前创建的 Forge 存档中，缺 Mekanism 时配方和创造标签不显示。配方 ID、原料及现有准备步骤保留。
- **P0-03**。仅在一次调度内持有 Forge 能力引用，检查当前维度实例、区块加载、方块实体身份和 LazyOptional 是否有效，避免重新加载区块后继续使用旧引用。玩家供电额外核对在线玩家身份、维度、槽位及物品，并沿用 Curios 容器能力。模拟结果在能力失效后作废；写入期间失效沿结算路径标为未知。缓存只保留绑定坐标、样本及调度状态等已有数据。
- **P1-01**。新物品与菜单使用 `mr_more_modules:nbt_filter`。既有 Forge 物品和规则不迁移。先判断物品类型，独立耐久启用时再看当前损伤值；相同损伤不算 ANY 条件。ALL / ANY 分别匹配所有或任一叶字段，列表和数组整体比较，允许目标包含额外字段。STRICT 比较完整标签，独立排除根 `Damage`，数量与 ForgeCaps 均不参加。样本无可比字段时 ANY、ALL 只检查物品类型与已启用耐久，空样本不给白名单匹配结果。样本由服务器从当前物品栏读取，大小最多 16 KiB，拒绝嵌套智能过滤器数据。已有本体手动规则照原方式运行。
- **P1-02**。Forge ServerConfig 负责最终调度，保留存档里的绑定、物品、配方与对账记录。客户端用同步配置显示停用、目标上限和跨维限制。配置修改用 [示例](mr_more_modules-server.toml)；检测时应留存原配置并保存重启，联机重连后检查客户端提示。
- **P1-04**。保持 `mr_more_modules`、原有物品及菜单名、Forge 网络消息 ID、Mixin 目标、`Target` / `MultiTarget` 和原模块 NBT。Forge 与 NeoForge 的配方目录、数据格式和网络协议各自独立，测试候选 JAR 在双方都替换同一个 Forge 文件。

| 同物品类型且忽略耐久，A 为名称，B 为附魔，C 为描述 | ANY | ALL | STRICT |
|---|---|---|---|
| A+B → A+B | 通过 | 通过 | 通过 |
| A+B → A | 通过 | 拒绝 | 拒绝 |
| A+B → A+B+C | 通过 | 通过 | 拒绝 |
| A+B → C | 拒绝 | 拒绝 | 拒绝 |
| 普通 → B | 通过 | 通过 | 拒绝 |
| 同 NBT、不同物品 | 拒绝 | 拒绝 | 拒绝 |

## Forge 服务端配置

服务端生成 `mr_more_modules-server.toml`。独立世界或专服放在相应世界的 `serverconfig/` 内，整合包可通过 `defaultconfigs/` 给新建世界预设。已有世界的文件优先，缺键由 Forge 用下面的默认值补齐。数值在调度时读取，复验时保存并重载世界。

| 键 | 默认 / 范围 | 用途 |
|---|---|---|
| `rates.fluidMB`、`chemical`、`airML`、`source` | −1 / −1 至 2,147,483,647 | 分别为 mB、Mekanism 化学品量、mL、魔源单位。每模块每次运行，分配目标共享预算。−1 沿用原限额，0 停止新传输 |
| `rates.powerFE` | −1 / 同上 | FE，每路由器每游戏刻共享。仅玩家供电路径的传输量 |
| `crossDimension` | true | 关闭时拒绝 MRMM 新的跨维传输，同维调度照常 |
| `crossDimensionEnergyMultiplier` | 1.0 / 0 至 1000 | 仅跨维 Fluid / Chemical / Air Mk3 的原有路由运行费，在效率升级之后应用，向上取整并限制为 int 范围。0 免该项运行费；不改变玩家供电量，也不为魔源新增 FE |
| `distributionTargets`、`lightTargets` | 8、16 / 1–8、1–16 | 仅调度允许范围内的目标，保留其余绑定与提示 |
| `modules.<id>` | true | 从服务器运行路径停用对应模块。配方、物品和对账数据保留；重新启用可继续 |
| `adaptiveMaxTicks` | 80 / 1–1200 刻 | 限制自适应额外休眠，仍尊重基础周期、ECO 以及同步相位。路由器缓存、红石或供电变化可唤醒；远端来料可能要等下次调度 |

## 拆包批次

旧前缀为 `io.github.xieshzai233.routerlogistics.integration`。所有新包同属 `io.github.xieshzai233.routerlogistics`。各批同时维护测试、显式引用及资源，Forge 网络、MR12 共用菜单及配方仍在 `integration`。

| 批次 | 目标包与职责 | 云测证据 |
|---|---|---|
| 1 | filter 的物品栏索引，upgrade 的计时和自适应，copier 的配置复制，diagnostics 的 Jade、记录及光束 | [第一批](https://github.com/xiezai-777/Modular-Routers-More-Modules/actions/runs/51340948919) |
| 2 | module.fluid 的流体与世界桶交互、module.player 的喂食及供电、module.world 的投掷与光源 | [初次编译失败](https://github.com/xiezai-777/Modular-Routers-More-Modules/actions/runs/51341586761)。旧策略回归改为测试生产 NBT 解码，保持包级访问 |
| 3 | transfer 的持久记录、同步设置和共享游标，compat.mekanism、compat.pneumaticcraft、compat.ars、compat.curios 的各自适配 | [初次编译失败](https://github.com/xiezai-777/Modular-Routers-More-Modules/actions/runs/51357693503)。共用化学槽游标移入 transfer，旧键不变 |

## 云端验收

本轮使用现有 `neoforge-ci.yml` 手动派发 Forge CI 引用。名称沿用原工作流。Gradle 8.9 在 runner 上执行 `gradle --no-daemon --stacktrace build`，Forge 的 Java 编译和单测由 JDK 17 toolchain 执行。该任务包括 JUnit、Python 工具测试、重映射、依赖矩阵和 JAR 条目核对。本轮未在本机运行构建或测试。基线保留原 Forge JAR，新的候选包仅从 Actions 下载。

| 编号 | 前置与操作 | 预期 | 结果 / 证据 |
|---|---|---|---|
| 基线 | 原 Forge 代码、Java 17、编译和测试 | 作为原行为对照 | [基线 Actions](https://github.com/xiezai-777/Modular-Routers-More-Modules/actions/runs/51337157149) |
| P0-01 | 模拟源/目标空满、写入前后故障、错资源、非法回报。以调用方处理 250/80/30 并执行两次 NBT 重载 | 余 140，扣 80，未知写入只记录，继续调度不重复抽取 | [退避重放回归失败](https://github.com/xiezai-777/Modular-Routers-More-Modules/actions/runs/51337732332)，[修复后复测通过](https://github.com/xiezai-777/Modular-Routers-More-Modules/actions/runs/51338259719)，最终 Forge 构建与测试由本轮 Actions 报告 |
| P0-02 | 读取固定版本 JAR 的实际必需依赖和侧别，按组合隔离，检查公共入口方法字节码签名 | 无意外缺项，缺本体负例有明确清单 | [加入 JEI 后发现缺 Mezz Config](https://github.com/xiezai-777/Modular-Routers-More-Modules/actions/runs/51358616472)，按 JEI 元数据加入测试前置，最终 34 项矩阵解析成功 |
| P0-03 | Forge LazyOptional 写前与写中失效、所有者移除/替换、维度实例丢失后刷新模拟 | 原引用无法继续写入，写入中失效按未知处理 | `CapabilityLeaseTest`，真实区块、维度和设备补验见下节 |
| P1-01 | NBT 真值表、耐久、无字段、默认值与异常枚举、编解码 | 新模式可显式选择，旧行为保持 | `NbtSampleMatchTest`，游戏界面交互待实测 |
| P1-02 | 直接加载示例 TOML，检查默认和非法值、限值、费率取整、跨维开关及预算 | 旧配置补默认，保持旧吞吐，零限制正确 | `ServerPolicyTest`，旧档升级与实际跨维缺电待实测 |
| P1-03 | Python 汇总器的缺列、缺轮、P95、零基数、GC 和唤醒检查；编译独立采样器 | 工具可用，合成数据仅用于单测 | 无真实负载与唤醒数据，云端只验证工具 |
| P1-04 | 三批迁移后一起构建，检查每个 Java 类、Mixin 和资源是否在重映射 JAR 内 | 原资源键可继续解析 | `verifyDistribution`，实际旧档装载仍待验收 |

### 最终 CI 产物与结果

- 任务分支：`ci/mrmm-p0-p1-forge-1201`，提交 `5a0781131c82e938d89dedf2f3a410076173ba32`。
- [Actions 构建、175 项 Forge/JUnit 测试和检查](https://github.com/xiezai-777/Modular-Routers-More-Modules/actions/runs/51362500104) 全部成功，JUnit 175 项通过，0 失败、0 跳过。Gradle `build` 还执行 Python 工具测试、依赖清单、JAR 类资源核对、重映射和独立采样器构建。
- 分发文件 [modular-routers-more-modules-0.7.2-forge.jar](../build/libs/modular-routers-more-modules-0.7.2-forge.jar)，SHA-256 `1a01a2736b5d99e51535bfd567e601f545aaa51ec33c26b678d650354194a685`。验证 JAR 包含 Forge `[47.4.10,)`、Minecraft `[1.20.1]`、MR `[12.1.1,)` 元数据与 Java 17 Mixin 配置。候选保持版本号 0.7.2。
- 依赖矩阵 34 份客户端／服务端条目均成功解析，含 JEI 必需的 Mezz Config 和 Ars 必需的 Curios / GeckoLib，缺失本体为有意负例。`startup=unverified`，因此不代表各模组完成启动、进世界或联机。
- JAR 仅从上述 CI 下载并校验，工作树没有运行 Gradle 或游戏测试。该产物尚未上传正式 Release，也未在 Forge 正式分支提交。

<!-- FINAL_CI_EVIDENCE -->

## 依赖组合与实机补验

`python3 tools/matrix.py <依赖JAR目录> <候选JAR> <新的输出目录>`。只使用 Forge 1.20.1 的 JAR，同一个模组 ID 放一份。工具为每组生成独立 client / server 目录，写 `instance.json` 和 `matrix.json`，列出版本、文件、SHA-256、侧别及自动补入的前置。可重复添加 `--group` 来选组。可选的 `--server-args .../libraries/net/minecraftforge/forge/1.20.1-47.4.10/unix_args.txt` 只走启动器发现阶段，单独检查 `discovery.log`。完整服务端启动需要预先配置好并获准运行的隔离实例。

| 组合 | 尚需执行的游戏操作 | 状态 |
|---|---|---|
| minimal | 小地图中放置路由器，打开 NBT 过滤器，运行流体传输，核对缺联动配方和手册 | 未测 |
| only-mekanism、only-pneumaticcraft、only-ars_nouveau、only-curios、only-jade | 分别测试四族化学品、限压与保压、魔源、饰品供电、Jade 槽位；Ars 还需 Curios 和 GeckoLib | 未测 |
| only-jei、full | JEI 需要 Mezz Config。单装 JEI 检查降级，全装检查与 Mekanism 的样本拖放、混合物流及复制 | 未测 |
| minus-* | 每次去一个，比较新世界与旧档副本；保留 Ars 却去掉 Curios 的组不受支持，依赖解析会标记自动补入 | 未测／Curios 例外不适用 |
| jade-client、jade-server | 核对联机握手及信息显示的降级边界 | 未测 |
| missing-router | 查看 Forge 启动器报告 Modular Routers 最低版本提示 | 清单负例，启动未测 |
| 版本边界 | 固定版本最低组合和整合包实际选定版本，分别运行最小组和全装组 | 未测 |

每组运行客户端启动、单人入世界、独立专服启动、登录、断开重连、保存与重启，双端各保存 `<组>/<侧>/logs/latest.log`。第三方依赖清单不证明 Forge 完成了模组加载或世界启动。

实机 P0-01 A–G 使用一份隔离旧档和一份新档，关闭额外生产及消耗。记录每个端点的资源、维度、位置、游戏刻、源与目标前后数量、缓存、退款、待处理余量、额度和故障阶段。已知结果按抽取＝送达＋退回＋确认未归还对账。未知量单列。流体与四族化学品走完整流程，空气另计压力和空气量，魔源记录两只容器，供电把传输 FE 与运行费分开。保存退出并重启两次，对比 `/mrmm status` 和库存。确认源、目标、路由器实际卸载后按不同顺序恢复，再做机器替换、跨维撤绑定与重新绑定，再测多目标部分不可用。暂停或旧档升级时验证拆装、移动、复制和重置都没有转移余额。强制中断仅用另一份一次性副本并单列最后保存点。当前这些项目、游戏内过滤器切换／重开／复制和实际配置生效均未测。

## P1-03 性能复测步骤

Actions 结果中的 `test-results/benchmark/mrmm-development-sampler.jar` 仅放隔离基准专服。两版用相同硬件、Java 17 参数、模组清单、玩家位置、区块、供能、流速及世界快照。每次新开 JVM；轮换版本及组合顺序。每版跑空场，以及 100、500、1000 台 × idle/full × off/on，每组独立三轮。预热 60 秒，采样 180 秒。满载保持连续供给并按目标实际收到的单位累计到 dummy 记分板 `#received mrmm_units`，避免回绕。

例 `-Dmrmm.scenario=baseline,100,full,on,1 -Xlog:gc=info:file=gc.log:uptimemillis,level,tags`。候选版用 candidate。保存各实例 `probe.csv` 与 `gc.log`。MSPT 取 Forge 的 ServerTickEvent START 至 END，TPS 和吞吐按墙钟计算，堆峰值取逐刻用量最大值，GC 取与采样窗口重合的暂停。另测每组空闲 3600 刻后给料，至少 20 次，按 `version,routers,adaptive,trial,supply_tick,first_delivery_tick` 保存真实唤醒数据。

依次用 `python3 tools/join_ticks.py ticks.csv raw/*/` 和 `python3 tools/benchmark.py ticks.csv wake.csv 新目录` 输出轮次、三轮中位数、对照及唤醒 CSV。P95 取排序后第 ceil(0.95n) 个；基数接近零时只报绝对差。P95 > 50 ms 标尖峰，平均 MSPT 增长或吞吐下降超过 5% 时复测。当前没有成套测量世界或真实原始数据，基线与候选的全部负载、空场、唤醒和最慢场景均未测。代码构建通过后仍须补齐 P0 实机验收再决定发布。
