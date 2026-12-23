package io.github.xieshzai233.routerlogistics.compat.curios;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.items.IItemHandler;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;

/** Loaded only after the optional Curios presence check. Cosmetics are not equipment. */
public final class PlayerPowerCurios {
    private PlayerPowerCurios() {}

    public static IItemHandler equipped(ServerPlayer player) {
        return CuriosApi.getCuriosInventory(player).map(ICuriosItemHandler::getEquippedCurios).orElse(null);
    }
}
