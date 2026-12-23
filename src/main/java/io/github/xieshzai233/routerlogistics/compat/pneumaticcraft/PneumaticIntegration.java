package io.github.xieshzai233.routerlogistics.compat.pneumaticcraft;

import io.github.xieshzai233.routerlogistics.upgrade.LogisticsUpgrades;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Entered only after checking the pneumaticcraft mod id. */
public final class PneumaticIntegration {
    private static Supplier<LogisticsUpgrades.AirTransferUpgrade> airUpgrade;

    static LogisticsUpgrades.AirTransferUpgrade airUpgrade() { return airUpgrade.get(); }

    private PneumaticIntegration() {}

    public static List<Supplier<? extends Item>> register(DeferredRegister.Items items) {
        airUpgrade = items.register("air_transfer_upgrade", LogisticsUpgrades.AirTransferUpgrade::new);
        return List.of(items.register("air_module_mk2", AirModule.Ranged::new),
                items.register("air_module_mk3", () -> new AirModule(true)), airUpgrade);
    }
}
