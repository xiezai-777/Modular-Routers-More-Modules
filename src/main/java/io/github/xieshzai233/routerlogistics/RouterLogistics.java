package io.github.xieshzai233.routerlogistics;

import io.github.xieshzai233.routerlogistics.module.world.PositionModules;
import io.github.xieshzai233.routerlogistics.module.world.ManagedLight;
import io.github.xieshzai233.routerlogistics.integration.Options;
import io.github.xieshzai233.routerlogistics.copier.RouterCopier;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import com.mojang.logging.LogUtils;
import io.github.xieshzai233.routerlogistics.integration.AirSlots;
import io.github.xieshzai233.routerlogistics.compat.ars.ArsNouveauIntegration;
import io.github.xieshzai233.routerlogistics.compat.pneumaticcraft.PneumaticIntegration;
import io.github.xieshzai233.routerlogistics.compat.mekanism.ChemicalFilterEdit;
import io.github.xieshzai233.routerlogistics.filter.ComponentFilter;
import io.github.xieshzai233.routerlogistics.filter.ComponentFilterEdit;
import io.github.xieshzai233.routerlogistics.filter.ComponentFilterMenu;
import io.github.xieshzai233.routerlogistics.filter.ComponentRule;
import io.github.xieshzai233.routerlogistics.filter.ComponentSampleMatch;
import io.github.xieshzai233.routerlogistics.upgrade.LogisticsAugments;
import io.github.xieshzai233.routerlogistics.upgrade.LogisticsUpgrades;
import io.github.xieshzai233.routerlogistics.module.fluid.LogisticsModule;
import io.github.xieshzai233.routerlogistics.compat.mekanism.MekanismIntegration;
import net.neoforged.fml.ModList;
import io.github.xieshzai233.routerlogistics.module.fluid.FluidModule3;
import io.github.xieshzai233.routerlogistics.integration.RouterLogisticsRecipeTypes;
import io.github.xieshzai233.routerlogistics.module.player.PlayerPowerEdit;
import io.github.xieshzai233.routerlogistics.module.player.PlayerPowerModule;
import io.github.xieshzai233.routerlogistics.module.player.PlayerPowerSettings;
import me.desht.modularrouters.container.ModuleMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

@Mod(RouterLogistics.ID)
public final class RouterLogistics {
    public static final String ID = "mr_more_modules";
    private static final String LEGACY_ID = "routerlogistics";
    public static final Logger LOGGER = LogUtils.getLogger();
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    public static final Supplier<MenuType<ModuleMenu>> LOGISTICS_MENU = optionalMenu("mekanism", "logistics_module",
            () -> IMenuTypeExtension.create((id, inv, buf) -> new ModuleMenu(singleMenuType(), id, inv, buf)));
    public static final Supplier<MenuType<ModuleMenu>> DISTRIBUTION_MENU = MENUS.register("logistics_distribution",
            () -> IMenuTypeExtension.create((id, inv, buf) -> new ModuleMenu(distributionMenuType(), id, inv, buf)));

    public static final Supplier<MenuType<ModuleMenu>> FLUID_MENU = MENUS.register("logistics_fluid",
            () -> IMenuTypeExtension.create((id, inv, buf) -> new ModuleMenu(fluidMenuType(), id, inv, buf)));

    public static final Supplier<MenuType<ModuleMenu>> PLAYER_POWER_MENU = MENUS.register("player_power",
            () -> IMenuTypeExtension.create((id, inv, buf) -> new ModuleMenu(playerPowerMenuType(), id, inv, buf)));

    public static final Supplier<MenuType<ModuleMenu>> AIR_MENU = optionalMenu("pneumaticcraft", "air_module",
            () -> IMenuTypeExtension.create((id, inv, buf) -> AirSlots.configure(new ModuleMenu(airMenuType(), id, inv, buf))));
    private static MenuType<ModuleMenu> airMenuType() { return AIR_MENU.get(); }

    public static final Supplier<MenuType<ModuleMenu>> SOURCE_MENU = optionalMenu("ars_nouveau", "source_module",
            () -> IMenuTypeExtension.create((id, inv, buf) -> AirSlots.disableFilters(new ModuleMenu(sourceMenuType(), id, inv, buf))));
    public static final Supplier<MenuType<ComponentFilterMenu>> COMPONENT_FILTER_MENU = MENUS.register("component_filter",
            () -> IMenuTypeExtension.create(ComponentFilterMenu::new));

    // Shared menu guards compare by identity. An absent optional menu never matches a live menu.
    private static Supplier<MenuType<ModuleMenu>> optionalMenu(String mod, String name, Supplier<MenuType<ModuleMenu>> factory) {
        return ModList.get().isLoaded(mod) ? MENUS.register(name, factory) : () -> null;
    }

    private static MenuType<ModuleMenu> sourceMenuType() { return SOURCE_MENU.get(); }
    private static MenuType<ModuleMenu> playerPowerMenuType() { return PLAYER_POWER_MENU.get(); }
    private static MenuType<ModuleMenu> fluidMenuType() { return FLUID_MENU.get(); }
    private static MenuType<ModuleMenu> singleMenuType() { return LOGISTICS_MENU.get(); }
    private static MenuType<ModuleMenu> distributionMenuType() { return DISTRIBUTION_MENU.get(); }

    public static final Supplier<MenuType<ModuleMenu>> PRECISION_MENU = MENUS.register("precision",
            () -> IMenuTypeExtension.create((id, inv, buf) -> new ModuleMenu(precisionMenu(), id, inv, buf)));
    public static final Supplier<MenuType<ModuleMenu>> LIGHT_MENU = MENUS.register("light",
            () -> IMenuTypeExtension.create((id, inv, buf) -> AirSlots.configure(new ModuleMenu(lightMenu(), id, inv, buf))));
    private static MenuType<ModuleMenu> precisionMenu() { return PRECISION_MENU.get(); }
    private static MenuType<ModuleMenu> lightMenu() { return LIGHT_MENU.get(); }

    public static final Supplier<PositionModules.Precision> PRECISION = ITEMS.register("precision_dropper_module", PositionModules.Precision::new);
    public static final Supplier<PositionModules.Light> LIGHT = ITEMS.register("light_module", PositionModules.Light::new);
    public static final Supplier<LogisticsUpgrades.Efficiency> EFFICIENCY = ITEMS.register("efficiency_upgrade", LogisticsUpgrades.Efficiency::new);
    public static final Supplier<LogisticsUpgrades.Adaptive> ADAPTIVE = ITEMS.register("adaptive_upgrade", LogisticsUpgrades.Adaptive::new);
    public static final Supplier<RouterCopier> COPIER = ITEMS.register("router_copier", RouterCopier::new);

    private static final Supplier<FluidModule3> FLUID_MK3 = ITEMS.register("fluid_module_mk3", FluidModule3::new);
    public static final Supplier<LogisticsAugments.Timing> TIMING_AUGMENT = ITEMS.register("timing_augment", LogisticsAugments.Timing::new);
    public static final Supplier<LogisticsAugments.ChemicalTransfer> CHEMICAL_TRANSFER_AUGMENT = ModList.get().isLoaded("mekanism")
            ? ITEMS.register("chemical_transfer_augment", LogisticsAugments.ChemicalTransfer::new) : () -> null;
    public static final Supplier<LogisticsUpgrades.ChemicalTransfer> CHEMICAL_TRANSFER_UPGRADE = ModList.get().isLoaded("mekanism")
            ? ITEMS.register("chemical_transfer_upgrade", LogisticsUpgrades.ChemicalTransfer::new) : () -> null;
    private static final List<Supplier<? extends Item>> BASE_ITEMS = List.of(
            ITEMS.register("fluid_distribution_module", LogisticsModule::new), FLUID_MK3, TIMING_AUGMENT,
            ITEMS.register("player_power_module_mk1", () -> new PlayerPowerModule(false)),
            ITEMS.register("player_power_module_mk2", () -> new PlayerPowerModule(true)),
            ITEMS.register("component_filter", ComponentFilter::new), PRECISION, LIGHT, EFFICIENCY, ADAPTIVE, COPIER);

    public RouterLogistics(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER, ServerPolicy.SPEC);
        // Optional items and their menus are registered only with the owning mod present.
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
        modBus.addListener(Options.Edit::register);
        registerWithLegacyAliases(ITEMS, modBus);
        registerWithLegacyAliases(TABS, modBus);
        registerWithLegacyAliases(MENUS, modBus);
        RouterLogisticsRecipeTypes.register(modBus);
        PlayerPowerSettings.register(modBus);
        ComponentRule.register(modBus);
        ComponentSampleMatch.register(modBus);
        modBus.addListener(ComponentFilterEdit::register);
        modBus.addListener(PlayerPowerEdit::register);
        modBus.addListener(ChemicalFilterEdit::register);
        io.github.xieshzai233.routerlogistics.upgrade.TimingSettings.register(modBus);
        modBus.addListener(io.github.xieshzai233.routerlogistics.upgrade.TimingEdit::register);
    }

    /** Keep the v0.5.x item and data-component names readable without duplicate registry instances. */
    public static void registerWithLegacyAliases(DeferredRegister<?> register, IEventBus bus) {
        for (var entry : register.getEntries()) {
            ResourceLocation id = entry.getId();
            register.addAlias(ResourceLocation.fromNamespaceAndPath(LEGACY_ID, id.getPath()), id);
        }
        register.register(bus);
    }
}
