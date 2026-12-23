package io.github.xieshzai233.routerlogistics.module.player;

import io.github.xieshzai233.routerlogistics.integration.ModuleEditTarget;

import io.github.xieshzai233.routerlogistics.RouterLogistics;
import me.desht.modularrouters.container.ModuleMenu;

/** Edits exactly one switch on the server-open module, without accepting a client-supplied locator. */
public record PlayerPowerEdit(int menuId, int section, boolean enabled) {

    public void apply(net.minecraft.server.level.ServerPlayer player) {
        if (!validSection(section, PlayerPowerSettings.hasCurios())) return;
        if (!(player.containerMenu instanceof ModuleMenu menu) || menu.containerId != menuId
                || menu.getType() != RouterLogistics.PLAYER_POWER_MENU.get()) return;
        var router = menu.getRouter();
        var stack = ModuleEditTarget.resolve(menu, player);
        if (!(stack.getItem() instanceof PlayerPowerModule)) return;
        PlayerPowerSettings.set(stack, section, enabled);
        if (router != null) router.setChanged();
        else player.getInventory().setChanged();
    }

    static boolean validSection(int section, boolean hasCurios) {
        return section == PlayerPowerSettings.HOTBAR || section == PlayerPowerSettings.EQUIPMENT
                || section == PlayerPowerSettings.BACKPACK || section == PlayerPowerSettings.CURIOS && hasCurios;
    }
}
