# Forge 1.20.1 移植验收

## 分批迁移映射

旧包为 `io.github.xieshzai233.routerlogistics.integration`。保留 logic、Forge 网络、MR12 共用菜单、配方、目标基类和无可选类型的接口。

|批次|目标包|职责|
|---|---|---|
|1|filter、upgrade、copier、diagnostics|物品栏索引和 NBT 过滤、计时与升级、自适应同步、复制器、Jade 和光束|
|2|module.fluid、module.player、module.world|流体与世界桶操作、玩家供电与喂食、投掷与光源|
|3|transfer、compat.mekanism、compat.pneumaticcraft、compat.ars、compat.curios|记录与暂停、能力有效性、各联动适配|

网络消息 ID、原有注册名、Mixin 目标和 NBT 键保留。
