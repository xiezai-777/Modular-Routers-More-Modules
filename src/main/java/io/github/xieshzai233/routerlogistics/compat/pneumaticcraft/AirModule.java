package io.github.xieshzai233.routerlogistics.compat.pneumaticcraft;

import io.github.xieshzai233.routerlogistics.integration.AirSlots;
import io.github.xieshzai233.routerlogistics.integration.BaseLogic;
import io.github.xieshzai233.routerlogistics.integration.Options;
import io.github.xieshzai233.routerlogistics.transfer.SettingsStore;
import io.github.xieshzai233.routerlogistics.transfer.TankRouting;
import io.github.xieshzai233.routerlogistics.integration.TargetedItem;
import io.github.xieshzai233.routerlogistics.integration.Targets;
import io.github.xieshzai233.routerlogistics.transfer.TransferJournal;
import io.github.xieshzai233.routerlogistics.transfer.TransferModule;
import io.github.xieshzai233.routerlogistics.transfer.TransferPause;

import io.github.xieshzai233.routerlogistics.diagnostics.RouterActivity;
import io.github.xieshzai233.routerlogistics.upgrade.TimingSettings;
import io.github.xieshzai233.routerlogistics.diagnostics.TransferPulse;

import io.github.xieshzai233.routerlogistics.ServerPolicy;
import io.github.xieshzai233.routerlogistics.transfer.CapabilityLease;
import io.github.xieshzai233.routerlogistics.RouterLogistics;
import io.github.xieshzai233.routerlogistics.logic.AirTransfer;
import io.github.xieshzai233.routerlogistics.logic.SourceTransfer;
import io.github.xieshzai233.routerlogistics.logic.TransferProbe;
import java.util.List;
import me.desht.modularrouters.ModularRouters;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import me.desht.modularrouters.client.render.area.IPositionProvider;
import me.desht.modularrouters.client.util.TintColor;
import me.desht.modularrouters.config.ConfigHolder;
import me.desht.modularrouters.container.ModuleMenu;
import me.desht.modularrouters.core.ModItems;
import me.desht.modularrouters.item.module.IRangedModule;

import me.desht.modularrouters.item.module.FluidModule1.FluidDirection;
import me.desht.pneumaticcraft.api.PNCCapabilities;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

class AirModule extends TargetedItem implements IPositionProvider, TransferModule, AirSlots.Host {
    private final boolean crossDimension;

    AirModule(boolean crossDimension) {
        super((router, stack) -> new Logic(router, stack, crossDimension));
        this.crossDimension = crossDimension;
    }

    static final class Ranged extends AirModule implements IRangedModule {
        Ranged() { super(false); }
        @Override public int getBaseRange() { return 24; }
        @Override public int getHardMaxRange() { return 64; }
    }

    @Override public boolean isRangeLimited() { return !crossDimension; }
    @Override public boolean canOperateInDimension(ResourceKey<Level> dimension) {
        return !ModularRouters.getDimensionBlacklist().test(dimension.location());
    }
    @Override public TintColor getItemTint() { return TintColor.WHITE; }
    @Override public MenuType<? extends ModuleMenu> getMenuType() { return RouterLogistics.AIR_MENU.get(); }
    @Override public boolean isItemValidForFilter(ItemStack stack) { return stack.isEmpty(); }
    @Override public int getEnergyCost(ItemStack stack) {
        var costs = ConfigHolder.common.energyCosts;
        return crossDimension ? costs.senderModule3EnergyCost.get() : costs.senderModule2EnergyCost.get();
    }

    private static me.desht.pneumaticcraft.api.tileentity.IAirHandlerMachine machine(Level level,
            net.minecraft.core.BlockPos pos, net.minecraft.core.Direction side) {
        var tile = level.getBlockEntity(pos);
        return tile == null ? null : tile.getCapability(PNCCapabilities.AIR_HANDLER_MACHINE_CAPABILITY, side).orElse(null);
    }

    @Override public boolean isValidTarget(UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        return level.isLoaded(pos) && canOperateInDimension(level.dimension())
                && TransferProbe.read(TransferProbe.Op.AIR_TARGET, () -> machine(level, pos, context.getClickedFace()) != null, false);
    }

    @Override public String getRegulatorTranslationKey(ItemStack stack) {
        return "gui.mr_more_modules.air.regulator";
    }

    @Override protected void addSettingsInformation(ItemStack stack, List<Component> lines) {
        for (var target : Targets.read(stack)) lines.add(target.getTextComponent());
        lines.add(Component.translatable("gui.mr_more_modules.air." +
                (TankRouting.direction(stack) == FluidDirection.IN ? "input" : "output")));
        lines.add(Component.translatable("gui.mr_more_modules.air.hint", AirTransfer.PER_RUN));
        if (new me.desht.modularrouters.item.augment.AugmentItem.AugmentCounter(stack)
                .getAugmentCount(ModItems.REGULATOR_AUGMENT.get()) > 0)
            lines.add(Component.translatable("gui.mr_more_modules.pressure", Options.bar(Options.pressure(stack))));
    }

    private static final class Logic extends BaseLogic {
        private final ItemStack moduleStack;
        private final boolean inbound, crossDimension;
        private boolean executing;

        Logic(ModularRouterBlockEntity router, ItemStack stack, boolean crossDimension) {
            super(router, stack);
            moduleStack = stack;
            inbound = TankRouting.direction(stack) == FluidDirection.IN;
            this.crossDimension = crossDimension;
        }

        @Override public void onCompiled(ModularRouterBlockEntity router) {
            // MR registers PULSE from the saved settings even after the augment was removed.
            if (getAugmentCount(ModItems.REDSTONE_AUGMENT) > 0) super.onCompiled(router);
            SettingsStore.resetTimingIfRemoved(router, moduleStack, getAugmentCount(RouterLogistics.TIMING_AUGMENT::get) > 0);
        }

        @Override public boolean shouldRun(boolean powered, boolean pulsed) {
            return getAugmentCount(ModItems.REDSTONE_AUGMENT) == 0 || super.shouldRun(powered, pulsed);
        }

        @Override public boolean execute(ModularRouterBlockEntity router) {
            if (executing || router.isRemoved() || moduleStack.getCount() != 1
                    || !(router.getLevel() instanceof ServerLevel origin)) return false;
            if (!ServerPolicy.enabled(moduleStack.getItem())) return false;
            var original = router.getBufferItemStack();
            if (original.isEmpty()) return false;
            var id = BuiltInRegistries.ITEM.getKey(original.getItem());
            if (!AirTransfer.accepts(id.getNamespace(), id.getPath(), original.getCount())) return false;
            var target = getTarget();
            if (target == null || !ServerPolicy.permits(router, this, target) || target.face == null
                    || (!crossDimension && !target.isSameWorld(origin))) return false;
            var dimension = target.gPos.dimension();
            var denied = ModularRouters.getDimensionBlacklist();
            if (denied.test(origin.dimension().location()) || denied.test(dimension.location())) return false;
            var level = origin.getServer().getLevel(dimension);
            var pos = target.gPos.pos();
            if (level == null || !level.isLoaded(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || (level == origin && pos.equals(router.getBlockPos()))
                    || !level.mayInteract(router.getFakePlayer(), pos)) {
                RouterActivity.record(router, moduleStack, RouterActivity.Outcome.TARGET, 0);
                return false;
            }
            var state = SettingsStore.state(moduleStack);
            if (TransferJournal.blocked(state) || TransferPause.AIR.active(state)) return false;
            boolean timed = getAugmentCount(RouterLogistics.TIMING_AUGMENT::get) > 0;
            var before = state.copy();
            long now = origin.getGameTime();
            executing = true;
            try {
                if (timed && !SettingsStore.timingReady(state, now, TimingSettings.read(moduleStack))) return false;
                var updated = original.copy();
                // All preparation mutates only a detached canister. Live writes start in execute() below.
                // A failed probe must supersede the previous transfer, even when a capability throws.
                RouterActivity.record(router, moduleStack, RouterActivity.Outcome.UNAVAILABLE, 0);
                var prepared = TransferProbe.read(TransferProbe.Op.AIR_TARGET, () -> {
                    var tank = updated.getCapability(PNCCapabilities.AIR_HANDLER_ITEM_CAPABILITY).orElse(null);
                    if (!CapabilityLease.loaded(level, pos)) return null;
                    var tile = level.getBlockEntity(pos);
                    var lease = tile == null ? null : CapabilityLease.bind(
                            tile.getCapability(PNCCapabilities.AIR_HANDLER_MACHINE_CAPABILITY, target.face),
                            () -> CapabilityLease.installed(level, pos, tile));
                    var machine = lease == null ? null : lease.value();
                    if (tank == null || machine == null) {
                        RouterActivity.record(router, moduleStack,
                                tank == null ? RouterActivity.Outcome.CONTAINER : RouterActivity.Outcome.TARGET, 0);
                        return null;
                    }
                    int buffered = tank.getAir(), stored = machine.getAir();
                    int pressure = getAugmentCount(ModItems.REGULATOR_AUGMENT) > 0 ? Options.pressure(moduleStack) : -1;
                    int volume = machine.getVolume();
                    float danger = machine.getDangerPressure();
                    float measured = machine.getPressure();
                    if (!AirTransfer.pressureAllows(inbound, measured, stored, volume, danger, pressure)) {
                        RouterActivity.record(router, moduleStack, RouterActivity.Outcome.PRESSURE, 0);
                        return null;
                    }
                    var move = AirTransfer.regulated(inbound, buffered, AirTransfer.capacity(tank.getVolume(), tank.maxPressure()),
                            stored, volume, danger, router.getUpgradeCount(PneumaticIntegration.airUpgrade()), pressure,
                            ServerPolicy.Rate.AIR.maximum());
                    if (move == null) {
                        RouterActivity.transferred(router, moduleStack, 0);
                        return null;
                    }
                    int after = inbound ? move.receiverAfter() : move.senderAfter();
                    tank.addAir(after - buffered);
                    if (tank.getAir() != after || tank.getContainer() != updated) {
                        RouterActivity.record(router, moduleStack, RouterActivity.Outcome.CONTAINER, 0);
                        return null;
                    }

                    SourceTransfer.Port buffer = new SourceTransfer.Port() {
                        private ItemStack expected = original;
                        @Override public boolean at(int amount) {
                            if (router.isRemoved() || router.getBufferItemStack() != expected || expected.getCount() != 1) return false;
                            var current = expected.getCapability(PNCCapabilities.AIR_HANDLER_ITEM_CAPABILITY).orElse(null);
                            return current != null && current.getAir() == amount;
                        }
                        @Override public void set(int amount) {
                            expected = amount == buffered ? original : updated;
                            router.setBufferItemStack(expected);
                        }
                    };
                    SourceTransfer.Port world = new SourceTransfer.Port() {
                        @Override public boolean at(int amount) {
                            return lease.current() && machine(level, pos, target.face) == machine && machine.getAir() == amount
                                    && (amount != stored || machine.getPressure() == measured)
                                    && machine.getVolume() == volume && machine.getDangerPressure() == danger
                                    && (inbound || AirTransfer.capacity(machine.getVolume(), machine.getDangerPressure())
                                            >= move.receiverAfter());
                        }
                        @Override public void set(int amount) {
                            int delta = amount - machine.getAir();
                            if (!lease.current()) throw new IllegalStateException("Air machine disappeared");
                            machine.addAir(delta);
                            if (lease.current()) tile.setChanged();
                        }
                    };
                    return new AirTransfer.Batch(buffer, buffered, world, stored, move);
                }, null);
                if (prepared == null) return false;
                var evidence = TransferJournal.origin(router);
                var result = prepared.execute(inbound);
                if (result == SourceTransfer.Result.UNCERTAIN) {
                    TransferPause.AIR.atTarget(state, prepared.move().amount(), origin.getGameTime(),
                            dimension.location().toString(), pos.asLong());
                    TransferPause.AIR.evidence(state, evidence.get(), inbound ? "TO_ROUTER" : "FROM_ROUTER");
                    RouterLogistics.LOGGER.warn("Air module paused after unverified transfer of {} mL at {}",
                            prepared.move().amount(), target.gPos);
                }
                RouterActivity.transferred(router, moduleStack, result == SourceTransfer.Result.MOVED ? prepared.move().amount() : 0);
                if (result != SourceTransfer.Result.MOVED) return false;
                if (timed) SettingsStore.timingSuccess(state, now);
                TransferPulse.sent(router, target, inbound);
                return true;
            } finally {
                if (!before.equals(state)) {
                    SettingsStore.saveState(moduleStack, state);
                    router.setChanged();
                }
                executing = false;
            }
        }
    }
}
