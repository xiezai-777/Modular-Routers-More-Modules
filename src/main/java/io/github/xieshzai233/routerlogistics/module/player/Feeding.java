package io.github.xieshzai233.routerlogistics.module.player;

import io.github.xieshzai233.routerlogistics.diagnostics.TransferPulse;
import io.github.xieshzai233.routerlogistics.logic.RouterRates;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import me.desht.modularrouters.ModularRouters;
import me.desht.modularrouters.ModularRoutersTags;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.EventHooks;

/** Work on one detached serving. Never swap the player's hand or consume a whole stack. */
public final class Feeding {
    private static final Map<ServerPlayer, Long> NEXT_MEAL = new WeakHashMap<>();
    private Feeding() {}

    public static boolean tryFeed(ModularRouterBlockEntity router, UUID id, int mode) {
        if (id == null || router.isRemoved() || !(router.getLevel() instanceof ServerLevel level)) return false;
        var p = level.getServer().getPlayerList().getPlayer(id);
        if (p == null || !p.isAlive() || p.isSpectator() || p.isRemoved() || p.isCreative() || p.isUsingItem()) return false;
        var banned = ModularRouters.getDimensionBlacklist();
        if (banned.test(level.dimension().location()) || banned.test(p.level().dimension().location())) return false;
        long now = level.getServer().overworld().getGameTime();
        if (now < NEXT_MEAL.getOrDefault(p, 0L)) return false;
        var input = router.getBufferItemStack();
        if (input.isEmpty() || input.is(Items.OMINOUS_BOTTLE) || input.is(ModularRoutersTags.Items.PLAYER_MODULE_BLACKLIST)) return false;
        try {
            var sample = input.copyWithCount(1);
            var food = sample.getFoodProperties(p);
            if (food == null || !RouterRates.hungry(mode, p.getFoodData().getFoodLevel(), food.nutrition())) return false;
            NEXT_MEAL.put(p, now + 1);
            if (EventHooks.onItemUseStart(p, sample, net.minecraft.world.InteractionHand.MAIN_HAND, sample.getUseDuration(p)) <= 0
                    || router.isRemoved() || p.isRemoved() || !p.isAlive() || p.isCreative() || p.isSpectator() || p.isUsingItem()
                    || banned.test(p.level().dimension().location())
                    || !RouterRates.hungry(mode, p.getFoodData().getFoodLevel(), food.nutrition())
                    || input != router.getBufferItemStack() || sample.getCount() != 1
                    || !net.minecraft.world.item.ItemStack.isSameItemSameComponents(input, sample)) return false;
            NEXT_MEAL.put(p, now + 10);
            var portion = router.extractBuffer(1);
            if (portion.isEmpty()) return false;
            var eaten = portion.finishUsingItem(p.level(), p);
            var rest = EventHooks.onItemUseFinish(p, sample, 0, eaten);
            if (!rest.isEmpty()) {
                var excess = router.isRemoved() ? rest : router.insertBuffer(rest);
                if (!excess.isEmpty()) p.getInventory().placeItemBackInInventory(excess);
            }
        } catch (RuntimeException failure) {
            // A mod may have applied its food effects before throwing. Do not duplicate the serving.
            io.github.xieshzai233.routerlogistics.RouterLogistics.LOGGER.warn("Food use failed at {}", router.getBlockPos(), failure);
            NEXT_MEAL.put(p, now + 100);
            return false;
        }
        TransferPulse.sent(router, null, false);
        return true;
    }
}
