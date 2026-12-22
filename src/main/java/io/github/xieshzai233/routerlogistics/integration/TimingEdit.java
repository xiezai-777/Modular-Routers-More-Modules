package io.github.xieshzai233.routerlogistics.integration;

import io.github.xieshzai233.routerlogistics.RouterLogistics;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import me.desht.modularrouters.container.ModuleMenu;
import me.desht.modularrouters.item.augment.AugmentItem.AugmentCounter;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import io.github.xieshzai233.routerlogistics.integration.Network;

/** An edit affects only these two fields, never the host's settings or runtime state. */
public record TimingEdit(int menuId, int fieldMask, TimingSettings expected, TimingSettings update) {
    public static final int DELAY = 1, COOLDOWN = 2;

    /** Installed during client setup; the integration package stays free of client classes. */
    private static volatile java.util.function.Consumer<Rejected> clientReceiver = rejected -> {};

    public static void setClientReceiver(java.util.function.Consumer<Rejected> receiver) { clientReceiver = receiver; }

    void apply(net.minecraft.server.level.ServerPlayer player) {
        if (!(player.containerMenu instanceof ModuleMenu menu) || menu.containerId != menuId) return;
        var type = menu.getType();
        if (type != RouterLogistics.LOGISTICS_MENU.get() && type != RouterLogistics.DISTRIBUTION_MENU.get()
                && type != RouterLogistics.FLUID_MENU.get() && type != RouterLogistics.AIR_MENU.get()
                && type != RouterLogistics.PRECISION_MENU.get()) return;
        var router = menu.getRouter();
        var stack = ModuleEditTarget.resolve(menu, player);
        if (!(stack.getItem() instanceof me.desht.modularrouters.item.module.ModuleItem module)
                || RouterLogistics.TIMING_AUGMENT.get().getMaxAugments(module) == 0
                || new AugmentCounter(stack.copy()).getAugmentCount(RouterLogistics.TIMING_AUGMENT.get()) <= 0) return;
        var current = TimingSettings.read(stack);
        var merged = merge(current, fieldMask, expected, update);
        if (!merged.values().equals(current)) {
            TimingSettings.save(stack, merged.values());
            if (router != null) router.setChanged();
            else player.getInventory().setChanged();
        }
        if (merged.conflict()) {
            player.displayClientMessage(Component.translatable("gui.mr_more_modules.timing.conflict"), false);
            // Return the winning values so the editing client resyncs instead of resending its stale draft forever.
            io.github.xieshzai233.routerlogistics.integration.Network.sendToPlayer(
                    (net.minecraft.server.level.ServerPlayer) player, new Rejected(menu.containerId, merged.values()));
        }
    }

    static void receive(Rejected message) { clientReceiver.accept(message); }

    public record Rejected(int menuId, TimingSettings values) {
    }

    record Merge(TimingSettings values, boolean conflict) {}

    static Merge merge(TimingSettings current, int mask, TimingSettings expected, TimingSettings update) {
        if (mask == 0 || (mask & ~(DELAY | COOLDOWN)) != 0) return new Merge(current, false);
        boolean delayConflict = (mask & DELAY) != 0 && current.delay() != expected.delay() && current.delay() != update.delay();
        boolean cooldownConflict = (mask & COOLDOWN) != 0 && current.cooldown() != expected.cooldown() && current.cooldown() != update.cooldown();
        return new Merge(new TimingSettings(
                (mask & DELAY) != 0 && !delayConflict ? update.delay() : current.delay(),
                (mask & COOLDOWN) != 0 && !cooldownConflict ? update.cooldown() : current.cooldown()), delayConflict || cooldownConflict);
    }
}
