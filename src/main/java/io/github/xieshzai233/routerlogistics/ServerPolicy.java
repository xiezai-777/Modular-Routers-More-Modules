package io.github.xieshzai233.routerlogistics;

import io.github.xieshzai233.routerlogistics.logic.RouterRates;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import me.desht.modularrouters.logic.ModuleTarget;
import me.desht.modularrouters.logic.compiled.CompiledModule;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeConfigSpec;

/** Server config is synced by Forge. Do not read a value before a world is loaded. */
public final class ServerPolicy {
    private ServerPolicy() {}

    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    private static final Map<String, ForgeConfigSpec.BooleanValue> MODULES = new LinkedHashMap<>();
    static {
        BUILDER.push("modules");
        for (String name : List.of("fluid_distribution_module", "fluid_module_mk3", "chemical_module_mk1",
                "chemical_module_mk2", "chemical_module_mk3", "chemical_distribution_module",
                "air_module_mk2", "air_module_mk3", "source_module", "player_power_module_mk1",
                "player_power_module_mk2", "precision_dropper_module", "light_module", "feeding")) {
            MODULES.put(name, BUILDER.define(name, true));
        }
        BUILDER.pop();
    }

    public enum Rate {
        FLUID("fluidMB"), CHEMICAL("chemical"), AIR("airML"), SOURCE("source"), POWER("powerFE");

        final String key;
        Rate(String key) { this.key = key; }
        public int cap(int nativeLimit) { return limit(nativeLimit, maximum()); }
        public int maximum() { return SPEC.isLoaded() ? CAPS.get(this).get() : -1; }
    }

    private static final Map<Rate, ForgeConfigSpec.IntValue> CAPS = new java.util.EnumMap<>(Rate.class);
    static {
        BUILDER.comment("Per module activation, except power (per router tick). -1 = native, 0 = off.").push("rates");
        for (Rate rate : Rate.values()) CAPS.put(rate, BUILDER.defineInRange(rate.key, -1, -1, Integer.MAX_VALUE));
        BUILDER.pop();
    }
    private static final ForgeConfigSpec.BooleanValue CROSS = BUILDER.define("crossDimension", true);
    private static final ForgeConfigSpec.DoubleValue MULTIPLIER =
            BUILDER.defineInRange("crossDimensionEnergyMultiplier", 1.0, 0.0, 1000.0);
    private static final ForgeConfigSpec.IntValue DISTRIBUTION = BUILDER.defineInRange("distributionTargets", 8, 1, 8);
    private static final ForgeConfigSpec.IntValue LIGHTS = BUILDER.defineInRange("lightTargets", 16, 1, 16);
    private static final ForgeConfigSpec.IntValue SLEEP = BUILDER.defineInRange("adaptiveMaxTicks", 80, 1, 1200);
    public static final ForgeConfigSpec SPEC = BUILDER.build();

    public static int limit(int nativeLimit, int cap) {
        return Math.max(0, cap == -1 ? nativeLimit : Math.min(nativeLimit, cap));
    }

    public static boolean enabled(String key) {
        var value = MODULES.get(key);
        return value == null || !SPEC.isLoaded() || value.get();
    }

    public static boolean enabled(Item item) {
        var key = BuiltInRegistries.ITEM.getKey(item);
        return !RouterLogistics.ID.equals(key.getNamespace()) || enabled(key.getPath());
    }

    public static boolean cross() { return !SPEC.isLoaded() || CROSS.get(); }
    public static double multiplier() { return SPEC.isLoaded() ? MULTIPLIER.get() : 1; }
    public static int distributionTargets() { return SPEC.isLoaded() ? DISTRIBUTION.get() : 8; }
    public static int lightTargets() { return SPEC.isLoaded() ? LIGHTS.get() : 16; }
    public static int sleep() { return SPEC.isLoaded() ? SLEEP.get() : 80; }

    public static <T> List<T> scheduled(List<T> targets) {
        return targets.subList(0, Math.min(targets.size(), distributionTargets()));
    }

    public static boolean remoteFee(Item item) {
        var key = BuiltInRegistries.ITEM.getKey(item);
        return RouterLogistics.ID.equals(key.getNamespace()) && switch (key.getPath()) {
            case "fluid_module_mk3", "chemical_module_mk3", "air_module_mk3" -> true;
            default -> false;
        };
    }

    /** Both MR's executeModules checks call here, so the same rounded fee is billed once. */
    public static int fee(ModularRouterBlockEntity router, CompiledModule module) {
        int discounted = RouterRates.cost(module.getEnergyCost(), router.getUpgradeCount(RouterLogistics.EFFICIENCY.get()));
        if (discounted == 0 || !(module instanceof io.github.xieshzai233.routerlogistics.integration.BaseLogic logic)
                || !remoteFee(logic.moduleItem())) return discounted;
        var target = module.getEffectiveTarget(router);
        return RouterRates.remoteCost(discounted, target != null && !target.isSameWorld(router.nonNullLevel()), multiplier());
    }

    public static boolean permits(ModularRouterBlockEntity router, CompiledModule module, ModuleTarget target) {
        if (target.isSameWorld(router.nonNullLevel())) return true;
        if (!cross()) return false;
        int cost = fee(router, module);
        var energy = router.getEnergyStorage();
        return cost == 0 || energy.getEnergyStored() >= cost && energy.extractEnergy(cost, true) == cost;
    }
}
