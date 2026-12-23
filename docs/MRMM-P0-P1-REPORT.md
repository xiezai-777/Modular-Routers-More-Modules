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
