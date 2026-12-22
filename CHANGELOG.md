# Changelog / 更新日志

## [MRMM-Ver0.7.2-Forge](https://github.com/xiezai-777/Modular-Routers-More-Modules/releases/tag/v0.7.2-forge)

**MRMM 0.7.2 首个 Forge 版**，客户端和服务端均需安装。需要 Forge 47.4.10+ 和 Modular Routers 12.1.1+。本次单独发布，原 [NeoForge 1.21.1 版](https://github.com/xiezai-777/Modular-Routers-More-Modules/releases/tag/v0.7.2) 保持不变。

### 中文

- 移植流体分配模块和跨维度流体模块 Mk3，支持容器、世界流体、过滤、限流和余量退回。
- 移植精确投掷模块与光源模块，支持潜行右击绑定、坐标编辑和目标预览。投掷偏移精度为 1/16 格。每个光源模块最多维护 16 处光源，亮度可设为 0–15，每处点亮时消耗 5 FE/t。
- 为本体玩家模块提供三档自动喂食。移植玩家供电模块 Mk1、Mk2，可分别控制快捷栏、装备、背包和可选的 Curios 饰品栏。
- 移植计时拓展、节能升级、自适应升级和路由器配置复制器。复制器预览所需物品，粘贴时使用已有材料，保留目标缓存、物品归属与安全授权。
- 气动工艺联动包含空气模块 Mk2、Mk3 和空气传输升级。缓存罐储气，调节拓展支持限压和保压。每件升级增加 150 mL 单次传输量，上限 35 件。
- Mekanism 联动包含化学品模块 Mk1–Mk3、化学品分配模块、传输升级与拓展。分别处理气体、灌注类型、颜料和浆液，支持 JEI 样本过滤。
- 新生魔艺联动支持魔源罐双向传输。Jade 显示路由器状态和槽位详情。保留传输光束、异常暂停和 `/mrmm status`。
- 适配 1.20.1 的 NBT、配方、界面、简体中文和英文说明。保留 0.7.2 的喂食遮挡和方向提示修复。此版本不含数据组件过滤器，不支持将 1.21.1 存档直接降级。

### English

First standalone Forge build. Install on both client and server with Forge 47.4.10+ and Modular Routers 12.1.1+.

- Ported fluid distribution and cross-dimensional Fluid Module Mk3, including tank and world interactions, filtering, rate limits and remainder handling.
- Added Precision Dropper and Light modules with sneak-use binding, editable coordinates and target previews. Drops support 1/16-block offsets. Each Light module supports up to 16 lights at levels 0–15, costing 5 FE/t per active light.
- Added three hunger thresholds to the stock Player Module. Player Power Mk1 and Mk2 can charge selected inventory sections and optional Curios equipment.
- Ported the Timing Augment, Efficiency and Adaptive upgrades, and Router Copier. Preview and paste configurations using available parts while preserving buffer items, ownership and security settings.
- PneumaticCraft integration provides Air Mk2 and Mk3, buffer canisters, regulator pressure limits and reserves. Each Air Transfer Upgrade adds 150 mL per operation, up to 35 upgrades.
- Mekanism integration provides Chemical Mk1–Mk3, distribution, a transfer upgrade and an augment. Gas, infusion, pigment and slurry use separate capabilities and typed JEI samples.
- Ars Nouveau supports bidirectional Source jar transfers. Jade shows router status and per-slot diagnostics. Includes transfer beams, fault pauses and `/mrmm status`.
- Adapted storage, crafting, screens and bilingual resources for 1.20.1. Includes the 0.7.2 feeding overlay and direction tooltip fixes. The Data Component Filter is excluded. Downgrading 1.21.1 worlds is unsupported.

### 可选联动 / Optional integrations

Mekanism 10.4.16+, PneumaticCraft 6.0.23+, Ars Nouveau 4.12.7+, Curios 5.14.1+, Jade 11.x, JEI 15.x, Patchouli 1.20.1.

## [0.7.2](https://github.com/xiezai-777/Modular-Routers-More-Modules/releases/tag/v0.7.2)

### 中文

- 修复玩家模块自动喂食时，路由器图标遮挡标题首字和第一个饥饿图标的问题。物品传输模式保留原版界面。
- 补齐化学品模块和化学品分配模块的简体中文方向提示。鼠标悬停时显示“传入路由器”或“从路由器传出”。
- 移除空气模块和魔源模块界面上的“过滤已禁用”文字，保留红叉和问号帮助。过滤功能仍然禁用。

### English

- Fixed the 3D router icon overlapping the feeding label and first hunger icon in all three feeding modes. Inventory mode retains the original Player Module interface.
- Added missing Simplified Chinese tooltips for both transfer directions on chemical modules and the Chemical Distributor.
- Removed the “No filter” label from Air and Source modules. Filters remain disabled, with the crossed-out panel and help overlay preserved.

## [0.7.1](https://github.com/xiezai-777/Modular-Routers-More-Modules/releases/tag/v0.7.1)

### 中文

- **玩家模块**。调整界面注册方式，修复重复创建界面导致的空指针风险。切换喂食模式时同步禁用过滤槽，切回物品传输后恢复原有样本。
- **光源与精确投掷**。潜行右键成功绑定目标时播放模块化路由器的提示音，音量跟随本体设置。
- **魔源模块**。禁用过滤槽、黑白名单和物品匹配开关，阻止 Shift 点击及 JEI 拖入写入过滤槽。保留方向、终止条件和拓展设置，更新问号帮助。
- **传输特效**。流体、化学品、空气、魔源和精确投掷成功时显示本体传输线，线上不显示物品。输入为蓝色，输出为橙色。跨维度、超出线条编码范围、玩家供电与喂食使用紫色短线。同一路由器到同一终点每 8 刻最多触发一次，持续 4 刻。安装两个消音升级可关闭。
- **空气模块**。方向箭头旁的 Mk2、Mk3 图标分别改为普通空气罐和强化空气罐。

### English

- **Player Module** registers a single screen to prevent null access from an uninitialized duplicate. Feeding disables filter slots on both sides and restores the original samples when switching back to item transfer.
- **Light and Precision Dropper** play the Modular Routers confirmation sound after a successful sneak-use binding and respect the configured volume.
- **Source Module** disables filter slots, allow/deny lists and item matching, including shift-click and JEI ghost placement. Direction, termination and augments remain available. Updated the help overlay.
- **Transfer effects** use stock beams without flying items for successful fluid, chemical, air, Source and precision drop operations. Blue indicates import and orange indicates export. Cross-dimensional and out-of-range targets, player charging and feeding use a short purple beam. Each router can pulse once per endpoint every 8 ticks for 4 ticks. Two Muffler Upgrades suppress the effect.
- **Air Modules** show a standard canister for Mk2 and a reinforced canister for Mk3 beside the direction arrow.

## [0.7.0](https://github.com/xiezai-777/Modular-Routers-More-Modules/releases/tag/v0.7.0)

### 中文

#### 新增功能

- **气动工艺联动**。空气模块 Mk2 支持同维度无线传输，基础范围 24 格，最高 64 格。Mk3 支持跨维度。潜行右键绑定机器或管道接口，在路由器缓存槽放入单个普通或强化空气罐即可双向传输。取出罐子时空气随罐带走。
- **气压与速率**。原版调节拓展支持输出限压和抽气保压，默认 4.50 bar。输出同时受机器危险压力限制。基础传输量为每次 1,000 mL，每件空气传输升级增加 150 mL，最多 35 件，单次上限 6,250 mL。两级均支持红石和计时拓展，Mk2 还支持距离拓展。空气模块禁用物品过滤。
- **精确投掷模块**。从缓存槽投出物品，落点可按 1/16 格微调，也可使用点击位置。物品初速度为零，生成后遵循正常重力和拾取规则。
- **光源模块**。单个模块可绑定 16 个位置，共用 0～15 级亮度。安装能量升级后，每个点亮的位置消耗 5 FE/t。重叠光源取最高亮度，断电、停用或移除后释放光源。
- **坐标绑定**。手持精确投掷或光源模块，潜行右键方块表面绑定相邻空间。支持目标选框、编辑 XYZ 和清除绑定。两种模块均限同维度，基础范围 24 格，最高 64 格，不强制加载区块。
- **自动喂食**。原版玩家模块新增三档饥饿阈值，分别在缺少任意、半份或整份食物的营养值时触发。每次消耗一份缓存食物，保留食用效果并返还容器。同一玩家至少间隔 10 刻。喂食时忽略过滤器，切回物品传输时保留原配置。
- **节能与自适应升级**。安装 1～4 件节能升级分别降低 15%、25%、32%、37% 的模块运行费用，向上取整。光源维持费用和实际传输的 FE 不变。自适应升级限 1 件，空闲时逐级延长运行间隔，缓存、红石、充电或配置变化时唤醒，并兼容同步升级。
- **路由器配置复制器**。潜行右键复制，右键粘贴，对空右键预览材料，连续两次潜行对空右键清空。复制模块、拓展、升级、目标和路由器设置。优先复用目标已有部件，再从背包取料。缺料时提示缺少的物品并仅应用可完成的部分，退料空间不足时取消。缓存物品、FE、绑定身份、授权名单及传输记录不复制。
- **玉（Jade）联动**。双端安装后，准星对准路由器即可查看运行间隔、红石状态和异常槽位数。潜行展开方向、近期单次传输量、光源数量和等待原因。服务端按路由器权限提供摘要，可在 Jade 设置中关闭。
- 新增模组图标、物品贴图、中英文界面帮助及 Patchouli 条目。补充 LaserIO 和 Actually Additions 素材署名与许可。

#### 合成与升级

- 新增或调整 21 件物品的配方。跨维度模块使用末影之眼和黑曜石，两种拓展使用拓展核心。光源模块使用萤石块，空气传输升级使用强化压力管道，配置复制器由空路由器和纸无序合成。请更新自动合成样板。
- 空气 Mk3、流体 Mk3 和玩家供电 Mk2 分别从上一级合成，精确投掷从原版投掷模块升级。保留兼容设置和拓展，升阶前请取下不兼容的拓展。玩家供电模块按合成者重新绑定。
- 化学品升阶和化学品传输拓展要求单件未配置的对应模块。配置复制器、流体分配模块和玩家供电 Mk1 的合成会拦截仍装有部件的材料，避免消耗内部物品。

#### 修复与存档保护

- 空气、魔源和玩家供电在无法确认写入结果时暂停，并随模块保存状态。主手持单件模块执行 `/mrmm status` 查看记录。权限等级 2 及以上的管理员可用 `/mrmm confirm <id>` 确认、`/mrmm abandon <id>` 放弃追查，或用 `/mrmm archive <id>` 归档流体和化学品记录。操作不会重放交易或自动补发资源。
- 修复流体余量返还及传输中更换容器、装备导致的错误写入或退款。加强模块重置、解绑、升阶和配置粘贴时对未结算资源及历史记录的保护。
- 修复多人编辑时旧菜单覆盖拓展、组件过滤器递归采样、计时控件显示滞后及精确投掷计时面板误丢物品的问题。粘贴前重新核对权限、槽位与背包内容。
- 修复光源过期计数、多目标重试提示、调节阈值误报和旧传输状态残留。改善 JEI、Mekanism、新生魔艺与 Curios 的可选加载，未安装 Curios 时关闭所有可见供电栏位即可停用供电。

### English

#### New features

- **PneumaticCraft** adds wireless Air Mk2 (24 blocks, up to 64) and cross-dimensional Air Mk3. Sneak-use a machine or tube face and put one standard or reinforced air canister in the router buffer. Air stays with the canister. Both tiers support bidirectional transfer, Redstone, Timing and the stock Regulator. Mk2 also accepts range augments. Item filters are disabled.
- **Pressure and throughput.** The Regulator limits filling and preserves a pressure reserve on extraction, defaulting to 4.50 bar. Filling also respects the machine's danger pressure. Each Air Transfer Upgrade adds 150 mL to the base 1,000 mL per operation, up to 6,250 mL with 35 upgrades.
- **Precision Dropper and Light.** Sneak-use a block face to bind adjacent space, preview targets, edit XYZ or clear bindings. Both operate in loaded chunks within 24 blocks in the same dimension, expandable to 64. The dropper uses hit positions or 1/16-block offsets with zero initial velocity. Light supports 16 points with shared brightness 0–15. Each lit point costs 5 FE/t with an Energy Upgrade. Overlaps use the highest brightness. Inactive sources release their lights.
- **Player feeding.** The stock Player Module feeds its owner from the buffer when missing any hunger, half a serving or a full serving. It preserves food effects, returns containers and waits at least 10 ticks between meals per player. Feeding ignores saved item filters.
- **Efficiency and Adaptive.** One to four Efficiency Upgrades reduce operation costs by 15%, 25%, 32% and 37%, rounded up. Continuous lighting and transferred FE retain their full cost. One Adaptive Upgrade slows idle routers, wakes on local changes and respects synchronization.
- **Router Copier.** Sneak-use to copy, use to paste, use in air to preview and sneak-use twice in air to clear. Reuses installed parts before consuming inventory items. Reports missing materials, applies complete modules and cancels if returns will not fit. Buffer items, FE, ownership, trust lists and journals stay local.
- **Jade.** Install on both sides to see intervals, redstone status and alerts. Sneak for slot details, directions, recent batch sizes, lit points and wait reasons. The server checks permissions. The overlay is configurable.
- Added a mod icon, item textures, bilingual help, Patchouli entries and asset credits for LaserIO and Actually Additions.

#### Crafting and fixes

- Added or revised 21 recipes. Update autocrafting patterns. Cross-dimensional tiers use an Eye of Ender and obsidian. Both augments use an Augment Core. Light uses glowstone, the air upgrade uses reinforced pressure tubing, and the copier uses a shapeless empty router and paper recipe.
- Upgrade Air Mk2, Fluid Mk2 and Player Power Mk1 to the next tier, or a stock Dropper to Precision Dropper. Compatible settings and augments carry over. Remove incompatible augments first. Player Power binds to the crafter. Chemical conversions require one pristine module. Copier, Fluid Distributor and Player Power Mk1 recipes reject inputs with installed parts.
- Unconfirmed air, Source and player charging operations pause across restarts. Hold one module and use `/mrmm status`. Operators with permission level 2+ can use `/mrmm confirm <id>`, `/mrmm abandon <id>` or `/mrmm archive <id>` to reconcile or archive records without replaying transfers or issuing refunds.
- Fixed fluid returns, stale tank and equipment writes, and unsafe refunds. Protected balances and records during resets, unbinding, tier changes and pasting.
- Fixed stale multiplayer menu edits, recursive filter samples, timing panel visibility and accidental item drops. Pasting rechecks access, slots and inventory before applying changes.
- Fixed expired light counts, multi-target retries, regulation alerts and stale transfer readings. Improved optional JEI, Mekanism, Ars Nouveau and Curios loading. Disabling all visible charging sections now stops the charger when Curios is absent.

## [0.6.5](https://github.com/xieshzai233/Modular-Routers-More-Modules/releases/tag/v0.6.5)

- 修复精确样本过滤中相同耐久会误触发组件“任一”匹配的问题。
- 补全流体和化学品传输故障日志中的请求、抽取、送达与退回信息。
- 预编译样本组件列表，正常传输时省去构建来源诊断 NBT 的开销。
- 重绘组件过滤器与玩家供电 Mk1、Mk2 界面，支持直接切换过滤页签，显示绑定玩家和供电范围。

- Fix damage alone satisfying ANY component matching on worn samples.
- Include settlement details in fluid and chemical transfer fault logs.
- Cache sample component keys and defer origin NBT creation until a transfer fails.
- Restyle the component filter and Player Power Mk1/Mk2 screens with Modular Routers textures, direct tabs, owner and range details.

## [0.6.4](https://github.com/xieshzai233/Modular-Routers-More-Modules/releases/tag/v0.6.4)

- 修复精确样本过滤崩溃、样本槽位映射和模式互斥问题。
- Fix exact-sample filter crashes, sample slot mapping and mode exclusivity.

## [0.6.3](https://github.com/xieshzai233/Modular-Routers-More-Modules/releases/tag/v0.6.3)

- 新增样本精确匹配与组件 AND/OR 模式，支持默认数据组件。
- Add exact sample matching, AND/OR component modes and default item component selection.

## [0.6.2](https://github.com/xieshzai233/Modular-Routers-More-Modules/releases/tag/v0.6.2)

- 修复流体余量编码、供电故障隔离、计时编辑冲突同步及调节取整。
- Fix fluid remainder encoding, player charging fault isolation, timing edit resync and regulation rounding.

## [0.6.1](https://github.com/xieshzai233/Modular-Routers-More-Modules/releases/tag/v0.6.1)

- 修复编辑器渲染与样本选择器提示，移除辐射防护拓展。
- Fix editor rendering and sample picker tooltips; remove the radiation safety augment.

[Earlier releases / 更早版本](https://github.com/xieshzai233/Modular-Routers-More-Modules/releases)
