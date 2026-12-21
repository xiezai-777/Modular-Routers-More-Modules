# Modular Routers: More Modules

[![CurseForge downloads](https://img.shields.io/curseforge/dt/1865718?logo=curseforge&label=CurseForge)](https://www.curseforge.com/minecraft/mc-mods/modular-routers-more-modules)

A [Modular Routers](https://modrinth.com/mod/modular-routers) add-on for Minecraft 1.21.1 (NeoForge).
模块化路由器的功能性拓展，新增物流模块、过滤器和模组联动。

[CurseForge](https://www.curseforge.com/minecraft/mc-mods/modular-routers-more-modules) · [GitHub Releases](https://github.com/xiezai-777/Modular-Routers-More-Modules/releases) · [Changelog](CHANGELOG.md)

---

## English

**Modular Routers: More Modules** expands [Modular Routers](https://modrinth.com/mod/modular-routers) on Minecraft 1.21.1 (NeoForge) with additional logistics modules, precision filters, timing utilities, player charging, and optional cross-mod integrations.

### Features

- **Cross-Dimensional Fluid Logistics**: Transfer and distribute fluids across long distances and dimensions with upgraded fluid modules.
- **Data Component & Exact Sample Filtering**: Filter items accurately by Minecraft data components and exact item samples.
- **Timing Control**: Extend router tick and interval scheduling for finer automation timing.
- **Player Charging**: Wirelessly charge player inventory and equipment energy items.
- **Optional Mod Integrations: Mekanism & Ars Nouveau**: Support Mekanism chemicals (including chemical transfer and distribution) and Ars Nouveau Source logistics when the corresponding mods are installed.
- **Air Modules Mk2/Mk3** transfer compressed air from a buffered canister. Use the Regulator Augment to limit filling or maintain a pressure reserve.
- **Precision Dropper and Light** support editable coordinates. Drop items with 1/16-block offsets or maintain up to 16 lights at 5 FE/t each.
- **Player Module** can feed its owner from the buffer at three hunger thresholds.
- **Efficiency and Adaptive Upgrades** reduce operation costs and slow idle routers.
- **Router Copier** copies settings on sneak-use and applies them using available parts. Use in air to preview materials.
- **Jade** shows router status and per-slot details while sneaking. Hold a paused module and run `/mrmm status` to inspect it.

### Installation

| Dependency | Version | Requirement |
| --- | --- | --- |
| Minecraft | `1.21.1` | Required |
| NeoForge | `21.1.248+` | Required |
| Modular Routers | `13.2.7+` | Required |
| Mekanism | `10.7.19+` | Optional |
| Ars Nouveau | `5.10.3–5.x` | Optional |
| Curios | `9.5.1–9.x` | Optional |
| PneumaticCraft: Repressurized | `8.2.24–8.x` | Optional |
| Jade | `15.x` | Optional on both sides |

> **Note:** Must be installed on **both client and server**. Detailed mechanics and module recipes can be found in the in-game guidebook.

---

## 中文简介

**Modular Routers: More Modules** 是适用于 Minecraft 1.21.1 (NeoForge) 的 [Modular Routers](https://modrinth.com/mod/modular-routers) 拓展模组，提供更多物流模块、精准过滤器、计时工具、玩家供电及可选模组联动功能。

### 核心功能

- **跨维度流体传输与分配**：支持跨维度与多目标的流体传输及分配。
- **组件过滤与样本精确匹配**：支持按物品数据组件（Data Component）及样本精确匹配进行过滤。
- **计时拓展**：拓展路由器运行间隔与计时控制能力，实现更精细的自动化调度。
- **玩家供电**：为玩家背包与装备中的充能物品提供无线供电。
- **Mekanism 化学品与 Ars Nouveau 魔源可选联动**：安装对应模组后，可解锁 Mekanism 化学品传输分配与 Ars Nouveau 魔源（Source）物流支持。
- **空气模块 Mk2/Mk3** 使用缓存槽内的空气罐无线传输空气，Mk3 支持跨维度。原有调节拓展可限压充气、保压抽气。
- **精确投掷与光源模块** 支持编辑坐标。投掷位置可按 1/16 格微调，光源最多 16 处，每处消耗 5 FE/t。
- **玩家模块** 可使用缓存食物自动喂食，支持三档饥饿阈值。
- **节能升级与自适应升级** 分别降低运行耗电和空闲时的运行频率。
- **路由器配置复制器** 潜行右键复制，右键消耗已有部件粘贴，对空右键预览材料。
- **玉（Jade）** 显示路由器状态，潜行查看各槽位详情。手持暂停的模块执行 `/mrmm status` 可查看记录。

### 安装说明

| 依赖模组 / 环境 | 版本要求 | 说明 |
| --- | --- | --- |
| Minecraft | `1.21.1` | 必需 |
| NeoForge | `21.1.248+` | 必需 |
| Modular Routers | `13.2.7+` | 必需 |
| Mekanism | `10.7.19+` | 可选 |
| Ars Nouveau | `5.10.3–5.x` | 可选 |
| Curios | `9.5.1–9.x` | 可选 |
| PneumaticCraft: Repressurized | `8.2.24–8.x` | 可选 |
| Jade | `15.x` | 可选，双端安装 |

> **提示：** 客户端与服务端**均需安装**。具体玩法与模块说明请查阅游戏内说明书。

---

## Credits & License

- [Modular Routers](https://github.com/desht/ModularRouters) (Des Herriott) — base plates and runtime resources
- [Mekanism](https://github.com/mekanism/Mekanism) (CyanideX) — chemical tank textures
- [Mekanistic Routers](https://github.com/MatyrobbrtMods/MekanisticRouters) (Matyrobbrt) — chemical transfer approach
- [LaserIO and Actually Additions](docs/ASSETS.md) — adapted item textures

Developed and packaged with AI assistance (GPT6.2Sol & deepseekv4.1flash); documentation curated manually.

Licensed under the [MIT License](./LICENSE). Third-party licenses are included under `META-INF/THIRD-PARTY-LICENSES/` in the JAR. / 基于 [MIT 协议](./LICENSE)开源，第三方许可声明见 JAR 包内 `META-INF/THIRD-PARTY-LICENSES/`。
