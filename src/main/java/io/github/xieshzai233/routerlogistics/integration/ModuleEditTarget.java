package io.github.xieshzai233.routerlogistics.integration;

import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.IntFunction;
import me.desht.modularrouters.container.ModuleMenu;
import me.desht.modularrouters.container.handler.AugmentHandler;
import me.desht.modularrouters.container.handler.BaseModuleHandler.ModuleFilterHandler;
import me.desht.modularrouters.core.ModDataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.items.SlotItemHandler;

public final class ModuleEditTarget {
    private ModuleEditTarget() {}

    /** The locator follows a slot. Only the menu's original handler identifies the opened stack. */
    public static ItemStack resolve(ModuleMenu menu, Player player) {
        if (!menu.stillValid(player) || menu.slots.isEmpty()
                || !(menu.getSlot(0) instanceof SlotItemHandler filter)
                || !(filter.getItemHandler() instanceof ModuleFilterHandler handler)) return ItemStack.EMPTY;
        var holder = handler.getHolderStack();
        return current(menu, player, holder) ? holder : ItemStack.EMPTY;
    }

    private static boolean current(ModuleMenu menu, Player player, ItemStack holder) {
        if (holder.isEmpty() || player.isSpectator()) return false;
        var locator = menu.getLocator();
        var router = menu.getRouter();
        if (router == null) {
            if (locator.hand() == null) return false;
        } else {
            var pos = router.getBlockPos();
            if (router.isRemoved() || locator.routerSlot() < 0 || locator.routerSlot() >= router.getModules().getSlots()
                    || router.getLevel() != player.level() || !player.level().isLoaded(pos)
                    || locator.getRouter(player.level()).orElse(null) != router || !router.isPermitted(player)
                    || player.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) > 64) return false;
        }
        return locator.getModuleStack(player) == holder;
    }

    /** Each viewer has a separate augment handler, even when both refer to the same stack. */
    public static boolean canClick(ModuleMenu menu, Player player, AugmentHandler handler) {
        var holder = handler.getHolderStack();
        if (!current(menu, player, holder)) return false;
        var parts = holder.getOrDefault(ModDataComponents.AUGMENTS.get(), ItemContainerContents.EMPTY);
        return matchesSlots(parts.stream().toList(), handler.getSlots(), handler::getStackInSlot,
                ItemStack.EMPTY, ItemStack::matches);
    }

    static <T> boolean matchesSlots(List<T> stored, int slots, IntFunction<T> shown, T empty, BiPredicate<T, T> same) {
        if (stored.size() > slots) return false;
        for (int i = 0; i < slots; i++) {
            if (!same.test(i < stored.size() ? stored.get(i) : empty, shown.apply(i))) return false;
        }
        return true;
    }
}
