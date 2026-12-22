package io.github.xieshzai233.routerlogistics.client;

import io.github.xieshzai233.routerlogistics.RouterLogistics;
import io.github.xieshzai233.routerlogistics.integration.AdaptiveStatus;
import io.github.xieshzai233.routerlogistics.integration.LogisticsUpgrades;
import java.lang.ref.WeakReference;
import me.desht.modularrouters.client.util.ClientUtil;
import me.desht.modularrouters.container.RouterMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@EventBusSubscriber(modid = RouterLogistics.ID, value = Dist.CLIENT)
public final class AdaptiveTooltip {
    private static WeakReference<RouterMenu> viewer = new WeakReference<>(null);
    private static AdaptiveStatus latest;

    private AdaptiveTooltip() {}

    static void receive(AdaptiveStatus status) {
        var player = Minecraft.getInstance().player;
        if (player == null || !(player.containerMenu instanceof RouterMenu menu)
                || !status.matches(menu.containerId, menu.getRouter().getBlockPos().asLong())) return;
        viewer = new WeakReference<>(menu);
        latest = status;
    }

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event) {
        if (!(event.getItemStack().getItem() instanceof LogisticsUpgrades.Adaptive)
                || latest == null || latest.current() <= 0) return;
        var player = Minecraft.getInstance().player;
        if (player == null || player.containerMenu != viewer.get() || ClientUtil.getOpenItemRouter().isEmpty()) return;
        event.getToolTip().add(Component.translatable("gui.mr_more_modules.adaptive.status",
                latest.base(), latest.current(), latest.idleSeconds()));
    }
}
