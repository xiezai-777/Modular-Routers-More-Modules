package io.github.xieshzai233.routerlogistics.client;

import io.github.xieshzai233.routerlogistics.RouterLogistics;
import io.github.xieshzai233.routerlogistics.integration.AdaptiveStatus;
import io.github.xieshzai233.routerlogistics.integration.ChemicalModuleOptions;
import io.github.xieshzai233.routerlogistics.integration.StockRouting;
import io.github.xieshzai233.routerlogistics.integration.TimingEdit;
import me.desht.modularrouters.item.module.FluidModule1.FluidDirection;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = RouterLogistics.ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class LogisticsScreens {
    private LogisticsScreens() {}

    @SubscribeEvent
    public static void registerDistributorModels(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            register();
            TimingEdit.setClientReceiver(TimingControls::receive);
            AdaptiveStatus.setClientReceiver(AdaptiveTooltip::receive);
            io.github.xieshzai233.routerlogistics.integration.Options.previewReceiver(CopierScreen::open);
            var property = ResourceLocation.fromNamespaceAndPath(RouterLogistics.ID, "distribution_input");
            for (String id : java.util.List.of("chemical_distribution_module", "fluid_distribution_module")) {
                // The chemical distributor is not registered if Mekanism is absent.
                BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(RouterLogistics.ID, id))
                        .ifPresent(item -> ItemProperties.register(item, property, (stack, level, entity, seed) ->
                                StockRouting.settings(stack).direction() == FluidDirection.IN ? 1f : 0f));
            }
        });
    }

    private static void register() {
        net.minecraft.client.gui.screens.MenuScreens.register(RouterLogistics.NBT_MENU.get(), NbtFilterScreen::new);
        net.minecraft.client.gui.screens.MenuScreens.register(RouterLogistics.FEED_MENU.get(), PlayerFeedingScreen::new);
        if (ModList.get().isLoaded("mekanism")) {
            net.minecraft.client.gui.screens.MenuScreens.register(RouterLogistics.LOGISTICS_MENU.get(), ChemicalDirectionScreen::new);
        }
        net.minecraft.client.gui.screens.MenuScreens.register(RouterLogistics.FLUID_MENU.get(), StockFluidScreen::new);
        net.minecraft.client.gui.screens.MenuScreens.register(RouterLogistics.PRECISION_MENU.get(), PointScreen::new);
        net.minecraft.client.gui.screens.MenuScreens.register(RouterLogistics.LIGHT_MENU.get(), PointScreen::new);
        net.minecraft.client.gui.screens.MenuScreens.register(RouterLogistics.PLAYER_POWER_MENU.get(), PlayerPowerScreen::new);
        if (ModList.get().isLoaded("pneumaticcraft")) {
            net.minecraft.client.gui.screens.MenuScreens.register(RouterLogistics.AIR_MENU.get(), AirModuleScreen::new);
        }
        if (ModList.get().isLoaded("ars_nouveau")) {
            net.minecraft.client.gui.screens.MenuScreens.register(RouterLogistics.SOURCE_MENU.get(), TankTransferScreen::new);
        }
        net.minecraft.client.gui.screens.MenuScreens.<me.desht.modularrouters.container.ModuleMenu, StockDistributorScreen>register(
                RouterLogistics.DISTRIBUTION_MENU.get(), (menu, inventory, title) -> {
            var stack = menu.getLocator().getModuleStack(inventory.player);
            return stack.getItem() instanceof ChemicalModuleOptions ? new ChemicalDistributorScreen(menu, inventory, title)
                    : new StockDistributorScreen(menu, inventory, title);
        });
    }
}
