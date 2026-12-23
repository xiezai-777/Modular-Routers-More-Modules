package io.github.xieshzai233.routerlogistics.compat.curios;

import io.github.xieshzai233.routerlogistics.transfer.CapabilityLease;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.items.IItemHandler;
import top.theillusivec4.curios.api.CuriosApi;

/** Loaded only after the optional Curios presence check. Cosmetics are not equipment. */
public final class PlayerPowerCurios {
    private PlayerPowerCurios() {}

    public record Equipped(IItemHandler inventory, BooleanSupplier current) {}

    public static Equipped equipped(ServerPlayer player) {
        var level = player.serverLevel();
        var lease = CapabilityLease.bind(CuriosApi.getCuriosInventory(player),
                () -> !player.isRemoved() && player.isAlive() && player.level() == level
                        && level.getServer().getPlayerList().getPlayer(player.getUUID()) == player);
        if (lease == null) return null;
        var inventory = lease.invoke(false, () -> lease.value().getEquippedCurios(), null);
        return inventory == null ? null : new Equipped(inventory, lease::current);
    }
}
