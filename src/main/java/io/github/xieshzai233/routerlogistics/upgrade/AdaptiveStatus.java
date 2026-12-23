package io.github.xieshzai233.routerlogistics.upgrade;

import io.github.xieshzai233.routerlogistics.integration.Network;

import io.github.xieshzai233.routerlogistics.RouterLogistics;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import me.desht.modularrouters.container.RouterMenu;
import me.desht.modularrouters.logic.RouterRedstoneBehaviour;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

/** Keep the stock menu's constructor and energy data slots untouched on both sides. */
@EventBusSubscriber(modid = RouterLogistics.ID)
public record AdaptiveStatus(int menuId, long position, int base, int current, int idleSeconds) {
    public interface Metrics {
        int mrmm$baseInterval();
        int mrmm$currentInterval();
        int mrmm$idleSeconds();
    }

    // Server thread only. Each open menu belongs to exactly one viewer.
    private static final Map<RouterMenu, AdaptiveStatus> LAST_SENT = new WeakHashMap<>();
    private static volatile Consumer<AdaptiveStatus> clientReceiver = status -> {};

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || !(player.containerMenu instanceof RouterMenu menu)) return;
        var previous = LAST_SENT.get(menu);
        if (previous != null && player.tickCount % 5 != 0) return;
        var router = menu.getRouter();
        if (router == null || router.isRemoved() || router.getLevel() != player.level()
                || !menu.stillValid(player) || !router.isPermitted(player)) return;
        boolean enabled = router.getUpgradeCount(RouterLogistics.ADAPTIVE.get()) > 0
                && router.getRedstoneBehaviour() != RouterRedstoneBehaviour.PULSE;
        var status = snapshot(menu.containerId, router.getBlockPos().asLong(),
                enabled && router instanceof Metrics metrics ? metrics : null);
        if (status.shouldSend(previous)) Network.sendToPlayer(player, status);
        if (!status.equals(previous)) LAST_SENT.put(menu, status);
    }

    static AdaptiveStatus snapshot(int menu, long pos, Metrics metrics) {
        if (metrics == null || metrics.mrmm$currentInterval() <= 0) return new AdaptiveStatus(menu, pos, 0, 0, 0);
        return new AdaptiveStatus(menu, pos, metrics.mrmm$baseInterval(),
                metrics.mrmm$currentInterval(), metrics.mrmm$idleSeconds());
    }

    boolean shouldSend(AdaptiveStatus previous) {
        // Send one clearing update if the upgrade is removed while the menu stays open.
        return previous == null ? current > 0 : !equals(previous);
    }

    public boolean matches(int menu, long pos) { return menuId == menu && position == pos; }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(menuId).writeLong(position);
        buf.writeVarInt(base).writeVarInt(current).writeVarInt(idleSeconds);
    }

    public static AdaptiveStatus read(FriendlyByteBuf buf) {
        return new AdaptiveStatus(buf.readVarInt(), buf.readLong(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    public static void setClientReceiver(Consumer<AdaptiveStatus> receiver) { clientReceiver = receiver; }
    public static void receive(AdaptiveStatus status) { clientReceiver.accept(status); }
}
