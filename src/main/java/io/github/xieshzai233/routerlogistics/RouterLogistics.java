package io.github.xieshzai233.routerlogistics;

import io.github.xieshzai233.routerlogistics.module.world.PositionModules;
import io.github.xieshzai233.routerlogistics.module.world.ManagedLight;
import io.github.xieshzai233.routerlogistics.copier.RouterCopier;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import io.github.xieshzai233.routerlogistics.filter.NbtFilter;
import io.github.xieshzai233.routerlogistics.filter.NbtFilterMenu;
import me.desht.modularrouters.util.MFLocator;

import com.mojang.logging.LogUtils;
import io.github.xieshzai233.routerlogistics.integration.AirSlots;
import io.github.xieshzai233.routerlogistics.compat.ars.ArsNouveauIntegration;
import io.github.xieshzai233.routerlogistics.compat.pneumaticcraft.PneumaticIntegration;
import io.github.xieshzai233.routerlogistics.upgrade.LogisticsAugments;
import io.github.xieshzai233.routerlogistics.upgrade.LogisticsUpgrades;
import io.github.xieshzai233.routerlogistics.module.fluid.LogisticsModule;
import io.github.xieshzai233.routerlogistics.compat.mekanism.MekanismIntegration;
import net.minecraftforge.fml.ModList;
import io.github.xieshzai233.routerlogistics.module.fluid.FluidModule3;
import io.github.xieshzai233.routerlogistics.integration.RouterLogisticsRecipeTypes;
import io.github.xieshzai233.routerlogistics.module.player.PlayerPowerModule;
import me.desht.modularrouters.container.ModuleMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import org.slf4j.Logger;

@Mod(RouterLogistics.ID)
public final class RouterLogistics {
    public static final String ID = "mr_more_modules";
    public static final Logger LOGGER = LogUtils.getLogger();
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    public static final Supplier<MenuType<NbtFilterMenu>> NBT_MENU = MENUS.register("nbt_filter",
            () -> IForgeMenuType.create((id, inv, buf) -> new NbtFilterMenu(id, inv, MFLocator.fromBuffer(buf))));
    public static final Supplier<MenuType<ModuleMenu>> LOGISTICS_MENU = !ModList.get().isLoaded("mekanism") ? () -> null : MENUS.register("logistics_module",
            () -> IForgeMenuType.create((id, inv, buf) -> AirSlots.configure(new ModuleMenu(singleMenuType(), id, inv, buf))));
    public static final Supplier<MenuType<ModuleMenu>> DISTRIBUTION_MENU = MENUS.register("logistics_distribution",
            () -> IForgeMenuType.create((id, inv, buf) -> AirSlots.configure(new ModuleMenu(distributionMenuType(), id, inv, buf))));

    public static final Supplier<MenuType<ModuleMenu>> FLUID_MENU = MENUS.register("logistics_fluid",
            () -> IForgeMenuType.create((id, inv, buf) -> AirSlots.configure(new ModuleMenu(fluidMenuType(), id, inv, buf))));

    public static final Supplier<MenuType<ModuleMenu>> PLAYER_POWER_MENU = MENUS.register("player_power",
            () -> IForgeMenuType.create((id, inv, buf) -> new ModuleMenu(playerPowerMenuType(), id, inv, buf)));

    public static final Supplier<MenuType<ModuleMenu>> AIR_MENU = !ModList.get().isLoaded("pneumaticcraft") ? () -> null : MENUS.register("air_module",
            () -> IForgeMenuType.create((id, inv, buf) -> AirSlots.configure(new ModuleMenu(airMenuType(), id, inv, buf))));
    private static MenuType<ModuleMenu> airMenuType() { return AIR_MENU.get(); }

    public static final Supplier<MenuType<ModuleMenu>> SOURCE_MENU = !ModList.get().isLoaded("ars_nouveau") ? () -> null : MENUS.register("source_module",
            () -> IForgeMenuType.create((id, inv, buf) -> AirSlots.configure(new ModuleMenu(sourceMenuType(), id, inv, buf))));

    private static MenuType<ModuleMenu> sourceMenuType() { return SOURCE_MENU.get(); }
    private static MenuType<ModuleMenu> playerPowerMenuType() { return PLAYER_POWER_MENU.get(); }
    private static MenuType<ModuleMenu> fluidMenuType() { return FLUID_MENU.get(); }
    private static MenuType<ModuleMenu> singleMenuType() { return LOGISTICS_MENU.get(); }
    private static MenuType<ModuleMenu> distributionMenuType() { return DISTRIBUTION_MENU.get(); }

    public static final Supplier<MenuType<ModuleMenu>> PRECISION_MENU = MENUS.register("precision",
            () -> IForgeMenuType.create((id, inv, buf) -> new ModuleMenu(precisionMenu(), id, inv, buf)));
    public static final Supplier<MenuType<ModuleMenu>> LIGHT_MENU = MENUS.register("light",
            () -> IForgeMenuType.create((id, inv, buf) -> AirSlots.configure(new ModuleMenu(lightMenu(), id, inv, buf))));
    public static final Supplier<MenuType<ModuleMenu>> FEED_MENU = MENUS.register("player_feed",
            () -> IForgeMenuType.create((id, inv, buf) -> new ModuleMenu(feedMenu(), id, inv, buf)));
    private static MenuType<ModuleMenu> feedMenu() { return FEED_MENU.get(); }
    private static MenuType<ModuleMenu> precisionMenu() { return PRECISION_MENU.get(); }
    private static MenuType<ModuleMenu> lightMenu() { return LIGHT_MENU.get(); }

    public static final Supplier<PositionModules.Precision> PRECISION = ITEMS.register("precision_dropper_module", PositionModules.Precision::new);
    public static final Supplier<PositionModules.Light> LIGHT = ITEMS.register("light_module", PositionModules.Light::new);
    public static final Supplier<LogisticsUpgrades.Efficiency> EFFICIENCY = ITEMS.register("efficiency_upgrade", LogisticsUpgrades.Efficiency::new);
    public static final Supplier<LogisticsUpgrades.Adaptive> ADAPTIVE = ITEMS.register("adaptive_upgrade", LogisticsUpgrades.Adaptive::new);
    public static final Supplier<RouterCopier> COPIER = ITEMS.register("router_copier", RouterCopier::new);

    private static final Supplier<FluidModule3> FLUID_MK3 = ITEMS.register("fluid_module_mk3", FluidModule3::new);
    public static final Supplier<LogisticsAugments.Timing> TIMING_AUGMENT = ITEMS.register("timing_augment", LogisticsAugments.Timing::new);
    public static final Supplier<LogisticsAugments.ChemicalTransfer> CHEMICAL_TRANSFER_AUGMENT = !ModList.get().isLoaded("mekanism") ? () -> null : ITEMS.register("chemical_transfer_augment", LogisticsAugments.ChemicalTransfer::new);
    public static final Supplier<LogisticsUpgrades.ChemicalTransfer> CHEMICAL_TRANSFER_UPGRADE = !ModList.get().isLoaded("mekanism") ? () -> null : ITEMS.register("chemical_transfer_upgrade", LogisticsUpgrades.ChemicalTransfer::new);
    private static final List<Supplier<? extends Item>> BASE_ITEMS = List.of(
            ITEMS.register("fluid_distribution_module", LogisticsModule::new), FLUID_MK3, TIMING_AUGMENT,
            ITEMS.register("player_power_module_mk1", () -> new PlayerPowerModule(false)),
            ITEMS.register("player_power_module_mk2", () -> new PlayerPowerModule(true)),
            PRECISION, LIGHT, EFFICIENCY, ADAPTIVE, COPIER, ITEMS.register("nbt_filter", NbtFilter::new));

    public RouterLogistics() {
        net.minecraftforge.fml.ModLoadingContext.get().registerConfig(
                net.minecraftforge.fml.config.ModConfig.Type.SERVER, ServerPolicy.SPEC);
        IEventBus modBus = net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get().getModEventBus();
        // Optional menu suppliers return null when absent so generic menu type checks remain safe.
        List<Supplier<? extends Item>> chemicalItems = new ArrayList<>();
        if (ModList.get().isLoaded("mekanism")) {
            chemicalItems.addAll(MekanismIntegration.registerModules(ITEMS));
            chemicalItems.add(CHEMICAL_TRANSFER_AUGMENT);
            chemicalItems.add(CHEMICAL_TRANSFER_UPGRADE);
        }
        List<Supplier<? extends Item>> airItems = ModList.get().isLoaded("pneumaticcraft")
                ? PneumaticIntegration.register(ITEMS) : List.of();
        Supplier<? extends Item> sourceModule = ModList.get().isLoaded("ars_nouveau")
                ? ArsNouveauIntegration.register(ITEMS) : null;
        TABS.register("logistics", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.mr_more_modules"))
                .icon(() -> new ItemStack(FLUID_MK3.get()))
                .displayItems((parameters, output) -> {
                    BASE_ITEMS.forEach(item -> output.accept(item.get()));
                    chemicalItems.forEach(item -> output.accept(item.get()));
                    airItems.forEach(item -> output.accept(item.get()));
                    if (sourceModule != null) output.accept(sourceModule.get());
                }).build());
        ManagedLight.register(modBus);
        ITEMS.register(modBus);
        TABS.register(modBus);
        MENUS.register(modBus);
        RouterLogisticsRecipeTypes.register(modBus);
        io.github.xieshzai233.routerlogistics.integration.Network.register();
    }
}
