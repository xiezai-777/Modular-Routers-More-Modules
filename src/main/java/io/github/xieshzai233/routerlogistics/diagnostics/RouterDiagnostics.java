package io.github.xieshzai233.routerlogistics.diagnostics;

import io.github.xieshzai233.routerlogistics.upgrade.AdaptiveStatus;
import io.github.xieshzai233.routerlogistics.integration.AirSlots;
import io.github.xieshzai233.routerlogistics.integration.ChemicalModuleOptions;
import io.github.xieshzai233.routerlogistics.module.fluid.FluidModule3;
import io.github.xieshzai233.routerlogistics.module.fluid.FluidRemainder;
import io.github.xieshzai233.routerlogistics.module.fluid.LogisticsModule;
import io.github.xieshzai233.routerlogistics.module.world.ManagedLight;
import io.github.xieshzai233.routerlogistics.integration.Options;
import io.github.xieshzai233.routerlogistics.module.player.PlayerPowerModule;
import io.github.xieshzai233.routerlogistics.module.player.PlayerPowerSettings;
import io.github.xieshzai233.routerlogistics.module.world.PositionModules;
import io.github.xieshzai233.routerlogistics.integration.SettingsStore;
import io.github.xieshzai233.routerlogistics.integration.StockRouting;
import io.github.xieshzai233.routerlogistics.integration.TankRouting;
import io.github.xieshzai233.routerlogistics.integration.TargetedItem;
import io.github.xieshzai233.routerlogistics.integration.Targets;
import io.github.xieshzai233.routerlogistics.upgrade.TimingSettings;
import io.github.xieshzai233.routerlogistics.integration.TransferJournal;
import io.github.xieshzai233.routerlogistics.integration.TransferModule;
import io.github.xieshzai233.routerlogistics.integration.TransferPause;

import io.github.xieshzai233.routerlogistics.ServerPolicy;
import io.github.xieshzai233.routerlogistics.RouterLogistics;
import io.github.xieshzai233.routerlogistics.logic.AirTransfer;
import io.github.xieshzai233.routerlogistics.logic.RouterRates;
import java.util.Locale;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import me.desht.modularrouters.core.ModItems;
import me.desht.modularrouters.item.augment.AugmentItem.AugmentCounter;
import me.desht.modularrouters.item.module.IRangedModule;

import me.desht.modularrouters.item.module.ModuleItem;
import me.desht.modularrouters.logic.ModuleTarget;
import me.desht.modularrouters.logic.RouterRedstoneBehaviour;
import me.desht.modularrouters.item.module.ModuleItem.RelativeDirection;
import me.desht.modularrouters.item.module.FluidModule1.FluidDirection;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/** Data for one permitted viewer. Never serialize stacks, player profiles, targets or journal entries. */
final class RouterDiagnostics {
    private RouterDiagnostics() {}

    static final String KEY = "mr_more_modules:router_status";

    static int interval(boolean pulse, int standard, int adaptive) {
        return pulse ? 0 : adaptive > 0 ? adaptive : standard;
    }

    static String runState(RouterRedstoneBehaviour mode, boolean powered, boolean active) {
        return switch (mode) {
            case NEVER -> "disabled";
            case PULSE -> active ? "active" : "pulse";
            default -> !mode.shouldRun(powered, false) ? "signal" : active ? "active" : "idle";
        };
    }

    static CompoundTag snapshot(ModularRouterBlockEntity router) {
        var data = new CompoundTag();
        var mode = router.getRedstoneBehaviour();
        boolean powered = (mode == RouterRedstoneBehaviour.LOW || mode == RouterRedstoneBehaviour.HIGH) && router.getRedstonePower() > 0;
        boolean active = router instanceof RouterActivity.Host host && host.mrmm$active();
        int adaptive = router instanceof AdaptiveStatus.Metrics metrics
                && router.getUpgradeCount(RouterLogistics.ADAPTIVE.get()) > 0 ? metrics.mrmm$currentInterval() : 0;
        int rate = interval(mode == RouterRedstoneBehaviour.PULSE, router.getTickRate(), adaptive);
        data.putString("run", runState(mode, powered, active));
        data.putInt("interval", rate);
        int energy = router.getEnergyStorage().getEnergyStored();
        data.putInt("fe", energy);
        data.putInt("capacity", router.getEnergyCapacity());
        var buffer = router.getBufferItemStack();
        if (!buffer.isEmpty()) {
            data.putString("buffer", buffer.getItem().getDescriptionId());
            data.putInt("count", buffer.getCount());
        }
        var list = new ListTag();
        var modules = router.getModules();
        int alerts = 0;
        for (int i = 0; i < modules.getSlots(); i++) {
            var stack = modules.getStackInSlot(i);
            if (stack.isEmpty()) continue;
            var row = new CompoundTag();
            row.putInt("slot", i + 1);
            row.putString("name", stack.getItem().getDescriptionId());
            if (stack.getItem() instanceof TransferModule && stack.getItem() instanceof ModuleItem module) {
                describe(router, stack, module, row, rate, energy);
                if (row.getBoolean("alert")) alerts++;
            }
            list.add(row);
        }
        data.put("modules", list);
        data.putInt("alerts", alerts);
        return data;
    }

    // Archived entries are history. Only actionable records pause scheduling.
    static boolean fault(CompoundTag state, CompoundTag row, long now) {
        if (!TransferJournal.validLists(state) || state.contains(TransferJournal.UNREADABLE)) {
            return warn(row, "unreadable");
        }
        for (var pause : TransferPause.values()) {
            if (pause.active(state)) return warn(row, "paused");
        }
        if (state.contains(FluidRemainder.RETURN_ONLY) || state.contains("drop_return")) return warn(row, "return");
        if (!state.getList(TransferJournal.KEY, Tag.TAG_COMPOUND).isEmpty()) {
            if (TransferJournal.blocked(state)) return warn(row, "paused");
            row.putBoolean("pending", true);
            row.putBoolean("alert", true);
        }
        var retry = SettingsStore.quarantine(state, null);
        if (retry.blocked(now)) {
            row.putLong("value", retry.remaining(now));
            return warn(row, "retry");
        }
        return false;
    }

    private static boolean warn(CompoundTag row, String reason) {
        row.putBoolean("alert", true);
        row.putString("status", reason);
        return true;
    }

    static long waitTicks(CompoundTag state, long now, TimingSettings timing) {
        long last = state.getLong("timing_last_success");
        if (state.contains("timing_last_success") && last >= 0 && last <= now)
            return Math.max(0, timing.cooldown() - (now - last));
        long first = state.getLong("timing_first_attempt");
        if (!state.contains("timing_first_attempt") || first < 0 || first > now) return 0;
        return Math.max(0, timing.delay() - (now - first));
    }

    // A slot is blocked only if none of its eligible targets can run. Never expose target keys.
    static final class Targets {
        boolean inRange, dimensionAvailable, loaded, ready;
        long earliest = Long.MAX_VALUE;

        void loaded(long wait) {
            loaded = true;
            if (wait == 0) ready = true;
            else earliest = Math.min(earliest, wait);
        }

        boolean blocked(CompoundTag row) {
            if (ready) return false;
            if (loaded) {
                row.putLong("value", earliest);
                return warn(row, "retry");
            }
            return warn(row, !inRange ? "range" : !dimensionAvailable ? "dimension" : "unloaded");
        }
    }

    private static boolean targetsBlocked(ModularRouterBlockEntity router, ItemStack stack, ModuleItem module,
                                          AugmentCounter augments, CompoundTag state, CompoundTag row, long now) {
        var points = Options.points(stack);
        if (points.isEmpty()) return warn(row, "unbound");
        if (module instanceof LogisticsModule || module instanceof ChemicalModuleOptions c && c.isDistribution())
            points = ServerPolicy.scheduled(LogisticsModule.orderedTargets(points));
        if (!(router.getLevel() instanceof ServerLevel origin)) return false;
        boolean limited = !(module instanceof TargetedItem item) || item.isRangeLimited();
        double range = limited && module instanceof IRangedModule ranged
                ? ranged.getCurrentRange(augments.getAugmentCount(ModItems.RANGE_UP_AUGMENT.get())
                        - augments.getAugmentCount(ModItems.RANGE_DOWN_AUGMENT.get())) : -1;
        boolean checkDimension = !limited || module instanceof AirSlots.Host;
        boolean checkRetry = module instanceof ChemicalModuleOptions || module instanceof LogisticsModule;
        var targets = new Targets();
        int count = Math.min(points.size(), module instanceof PositionModules.Light ? ServerPolicy.lightTargets() : 16);
        for (int i = 0; i < count; i++) {
            var target = points.get(i);
            if (range >= 0 && (!target.isSameWorld(origin)
                    || router.getBlockPos().distSqr(target.gPos.pos()) > range * range)) continue;
            targets.inRange = true;
            var dimension = target.gPos.dimension();
            if (!target.isSameWorld(origin) && !ServerPolicy.cross()) continue;
            if (checkDimension && module instanceof TargetedItem bound && (!bound.canOperateInDimension(dimension)
                    || !bound.canOperateInDimension(origin.dimension()))) continue;
            var remote = origin.getServer().getLevel(dimension);
            if (remote == null) continue;
            targets.dimensionAvailable = true;
            // Only inspect chunk presence. Do not load chunks or query machine capabilities.
            if (!remote.isLoaded(target.gPos.pos())) continue;
            targets.loaded(checkRetry ? SettingsStore.quarantine(state, LogisticsModule.targetKey(target)).remaining(now) : 0);
            if (targets.ready) break;
        }
        return targets.blocked(row);
    }

    private static void describe(ModularRouterBlockEntity router, ItemStack stack, ModuleItem module,
                                 CompoundTag row, int rate, int energy) {
        long now = router.nonNullLevel().getGameTime();
        var state = SettingsStore.state(stack);
        if (fault(state, row, now)) return;
        if (!ServerPolicy.enabled(module)) { row.putString("status", "disabled"); return; }
        if (stack.getCount() != 1) { warn(row, "single"); return; }
        if (module instanceof PlayerPowerModule power) {
            if (power.getOwnerID(stack) == null) warn(row, "unbound");
            else if (PlayerPowerSettings.active(stack) == 0) row.putString("status", "disabled");
            else if (router.getEnergyCapacity() == 0) warn(row, "upgrade");
            else if (energy == 0) warn(row, "energy");
            return;
        }
        boolean point = module instanceof PositionModules.Point;
        boolean air = module instanceof AirSlots.Host;
        boolean chemical = module instanceof ChemicalModuleOptions;
        // MR's AugmentHandler writes back while initializing the counter. Inspect only a detached copy.
        var augments = new AugmentCounter(stack.copy());
        if (!point) {
            var direction = chemical || module instanceof LogisticsModule
                    ? StockRouting.settings(stack).direction() : TankRouting.direction(stack);
            row.putString("direction", direction == FluidDirection.IN ? "in" : "out");
        }
        if (!module.isDirectional()) {
            if (targetsBlocked(router, stack, module, augments, state, row, now)) return;
        } else if (module.isDirectional()) {
            var face = me.desht.modularrouters.util.ModuleHelper.getRelativeDirection(stack);
            if (face == RelativeDirection.NONE) { warn(row, "face"); return; }
            if (chemical) {
                var dir = router.getAbsoluteFacing(face);
                var pos = GlobalPos.of(router.nonNullLevel().dimension(), router.getBlockPos().relative(dir));
                var key = LogisticsModule.targetKey(new ModuleTarget(pos, dir.getOpposite(), ""));
                long wait = SettingsStore.quarantine(state, key).remaining(now);
                if (wait > 0) {
                    row.putLong("value", wait);
                    warn(row, "retry");
                    return;
                }
            }
        }
        // Only air and position modules explicitly ignore saved redstone settings without an augment.
        if ((!air && !point) || augments.getAugmentCount(ModItems.REDSTONE_AUGMENT.get()) > 0) {
            var control = me.desht.modularrouters.util.ModuleHelper.getRedstoneBehaviour(stack);
            boolean powered = (control == RouterRedstoneBehaviour.HIGH || control == RouterRedstoneBehaviour.LOW)
                    && router.getRedstonePower() > 0;
            if (!control.shouldRun(powered, false)) {
                row.putString("status", runState(control, powered, false));
                return;
            }
        }
        if (module instanceof PositionModules.Light) {
            int lit = ManagedLight.litCount(router, stack);
            row.putInt("value", lit);
            row.putInt("total", Math.min(ServerPolicy.lightTargets(), Options.points(stack).size()));
            if (Options.brightness(stack) == 0) row.putString("status", "disabled");
            else if (router.getEnergyCapacity() == 0) warn(row, "upgrade");
            else if (lit == 0 && energy < ManagedLight.COST) warn(row, "energy");
            else row.putString("status", "lit");
            return;
        }
        int cost = RouterRates.cost(module.getEnergyCost(ItemStack.EMPTY), router.getUpgradeCount(RouterLogistics.EFFICIENCY.get()));
        if (ServerPolicy.remoteFee(module) && !Options.points(stack).isEmpty())
            cost = RouterRates.remoteCost(cost, !Options.points(stack).get(0).isSameWorld(router.nonNullLevel()), ServerPolicy.multiplier());
        if (energy < cost) { warn(row, "energy"); return; }
        var buffer = router.getBufferItemStack();
        if (buffer.isEmpty()) { row.putString("status", "empty"); return; }
        if (air) {
            var id = BuiltInRegistries.ITEM.getKey(buffer.getItem());
            if (!AirTransfer.accepts(id.getNamespace(), id.getPath(), buffer.getCount())) {
                warn(row, "canister");
                return;
            }
        }
        if (augments.getAugmentCount(RouterLogistics.TIMING_AUGMENT.get()) > 0) {
            long left = waitTicks(state, now, TimingSettings.read(stack));
            if (left > 0) {
                row.putLong("value", left);
                row.putString("status", "timer");
                return;
            }
        }
        if (point || !(router instanceof RouterActivity.Host host)) return;
        var sample = host.mrmm$activity().get(stack);
        if (sample == null || !sample.recent(now, rate)) return;
        String unit = chemical ? "chemical" : air ? "air"
                : module instanceof FluidModule3 || module instanceof LogisticsModule ? "fluid" : "source";
        showSample(row, sample, unit);
    }

    static void showSample(CompoundTag row, RouterActivity.Sample sample, String unit) {
        if (sample.outcome == RouterActivity.Outcome.MOVED) {
            row.putString("status", unit);
            row.putInt("value", sample.amount);
        } else {
            row.putString("status", sample.outcome.name().toLowerCase(Locale.ROOT));
            if (sample.outcome == RouterActivity.Outcome.TARGET || sample.outcome == RouterActivity.Outcome.CONTAINER
                    || sample.outcome == RouterActivity.Outcome.UNAVAILABLE)
                row.putBoolean("alert", true);
        }
    }
}
