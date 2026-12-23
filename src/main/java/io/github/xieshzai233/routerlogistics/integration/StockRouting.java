package io.github.xieshzai233.routerlogistics.integration;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import me.desht.modularrouters.logic.ModuleTarget;
import io.github.xieshzai233.routerlogistics.integration.StockRouting.DistributorSettings;
import me.desht.modularrouters.logic.compiled.CompiledDistributorModule.DistributionStrategy;
import me.desht.modularrouters.item.module.FluidModule1.FluidDirection;
import net.minecraft.world.item.ItemStack;

public final class StockRouting {
    private StockRouting() {}

    public record DistributorSettings(DistributionStrategy strategy, FluidDirection direction) {}

    public static DistributorSettings settings(ItemStack stack) {
        var tag = me.desht.modularrouters.util.ModuleHelper.validateNBT(stack);
        int mode = tag.getInt("DistStrategy");
        var modes = DistributionStrategy.values();
        return new DistributorSettings(mode >= 0 && mode < modes.length ? modes[mode] : DistributionStrategy.ROUND_ROBIN,
                tag.getBoolean("Pulling") ? FluidDirection.IN : FluidDirection.OUT);
    }

    static DistributorSettings legacy(boolean pull) {
        return new DistributorSettings(DistributionStrategy.ROUND_ROBIN,
                pull ? FluidDirection.IN : FluidDirection.OUT);
    }

    /** Same selection rules as the stock distributor, with stable tie order and no chunk loads. */
    public static List<ModuleTarget> candidates(ModularRouterBlockEntity router, List<ModuleTarget> targets,
                                         DistributionStrategy strategy, int cursor) {
        var order = new ArrayList<>(targets);
        if (order.isEmpty()) return order;
        return switch (strategy) {
            case RANDOM -> List.of(order.get(router.nonNullLevel().random.nextInt(order.size())));
            case ROUND_ROBIN -> {
                java.util.Collections.rotate(order, -Math.floorMod(cursor, order.size()));
                yield order;
            }
            case NEAREST_FIRST, FURTHEST_FIRST -> {
                Comparator<ModuleTarget> distance = Comparator.comparingDouble(t -> t.gPos.pos().distSqr(router.getBlockPos()));
                order.sort(strategy == DistributionStrategy.NEAREST_FIRST ? distance : distance.reversed());
                yield order;
            }
        };
    }

    public static int after(List<ModuleTarget> targets, ModuleTarget target) {
        return (targets.indexOf(target) + 1) % targets.size();
    }
}
