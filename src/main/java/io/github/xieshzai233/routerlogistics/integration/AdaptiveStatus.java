package io.github.xieshzai233.routerlogistics.integration;

import io.github.xieshzai233.routerlogistics.RouterLogistics;
import me.desht.modularrouters.api.event.RegisterRouterContainerData;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.DataSlot;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@EventBusSubscriber(modid = RouterLogistics.ID)
public final class AdaptiveStatus {
    private AdaptiveStatus() {}
    public interface Metrics {
        int mrmm$get(int index);
        void mrmm$sync(int index, int value);
    }
    @SubscribeEvent public static void data(RegisterRouterContainerData event) {
        if (!(event.getRouter() instanceof Metrics metrics)) return;
        for (int i = 0; i < 3; i++) {
            final int index = i;
            event.register(new ResourceLocation(RouterLogistics.ID, "adaptive_" + i), new DataSlot() {
                @Override public int get() { return Math.min(32767, metrics.mrmm$get(index)); }
                @Override public void set(int value) { metrics.mrmm$sync(index, value); }
            });
        }
    }
}
