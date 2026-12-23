package io.github.xieshzai233.routerlogistics.transfer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import me.desht.modularrouters.item.module.FluidModule1.FluidDirection;
import me.desht.modularrouters.logic.compiled.CompiledDistributorModule.DistributionStrategy;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class StockRoutingTest {
    @Test void defaultAndOldDirectionSurviveWithoutStrategy() {
        var data = new CompoundTag();
        assertEquals(FluidDirection.OUT, StockRouting.settings(data).direction());
        assertEquals(DistributionStrategy.ROUND_ROBIN, StockRouting.settings(data).strategy());
        data.putBoolean("Pulling", true);
        assertEquals(FluidDirection.IN, StockRouting.settings(data).direction());
        assertEquals(DistributionStrategy.ROUND_ROBIN, StockRouting.settings(data).strategy());
        data.putInt("DistStrategy", -1);
        assertEquals(DistributionStrategy.ROUND_ROBIN, StockRouting.settings(data).strategy());
        data.putInt("DistStrategy", DistributionStrategy.FURTHEST_FIRST.ordinal());
        assertEquals(DistributionStrategy.FURTHEST_FIRST, StockRouting.settings(data).strategy());
    }
}
