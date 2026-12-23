package io.github.xieshzai233.routerlogistics.module.fluid;

import io.github.xieshzai233.routerlogistics.integration.BaseLogic;
import io.github.xieshzai233.routerlogistics.integration.SettingsStore;
import io.github.xieshzai233.routerlogistics.integration.StockRouting;
import io.github.xieshzai233.routerlogistics.integration.TargetedItem;
import io.github.xieshzai233.routerlogistics.integration.TransferJournal;
import io.github.xieshzai233.routerlogistics.integration.TransferModule;

import io.github.xieshzai233.routerlogistics.diagnostics.RouterActivity;
import io.github.xieshzai233.routerlogistics.upgrade.TimingSettings;
import io.github.xieshzai233.routerlogistics.diagnostics.TransferPulse;

import io.github.xieshzai233.routerlogistics.ServerPolicy;
import java.util.Comparator;
import java.util.List;

import io.github.xieshzai233.routerlogistics.RouterLogistics;
import io.github.xieshzai233.routerlogistics.logic.Quarantine;
import io.github.xieshzai233.routerlogistics.logic.TransferProbe;
import me.desht.modularrouters.logic.filter.matchers.IItemMatcher;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import me.desht.modularrouters.client.util.TintColor;
import me.desht.modularrouters.config.ConfigHolder;
import me.desht.modularrouters.container.ModuleMenu;
import me.desht.modularrouters.logic.ModuleTarget;
import me.desht.modularrouters.logic.filter.matchers.FluidMatcher;
import me.desht.modularrouters.item.module.FluidModule1.FluidDirection;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraftforge.fluids.FluidStack;

/** Same-dimension fluid distributor, using stock direction and target selection. */
public final class LogisticsModule extends TargetedItem implements TransferModule, me.desht.modularrouters.item.module.IRangedModule {
    @Override public int getBaseRange() { return ConfigHolder.common.module.sender2BaseRange.get(); }
    @Override public int getHardMaxRange() { return ConfigHolder.common.module.sender2MaxRange.get(); }
    public LogisticsModule() { super(Logic::new); }
    @Override public IItemMatcher getFilterItemMatcher(ItemStack stack) { return new FluidMatcher(stack); }
    @Override public TintColor getItemTint() { return TintColor.WHITE; }
    @Override public int getMaxTargets() { return 8; }
    @Override public MenuType<? extends ModuleMenu> getMenuType() { return RouterLogistics.DISTRIBUTION_MENU.get(); }
    @Override public int getEnergyCost(ItemStack stack) { return ConfigHolder.common.energyCosts.fluidModule2EnergyCost.get(); }

    @Override public boolean isValidTarget(UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        return level.isLoaded(pos) && TransferProbe.read(TransferProbe.Op.FLUID_BINDING, () ->
                net.minecraftforge.fluids.FluidUtil.getFluidHandler(level, pos, context.getClickedFace()).isPresent(), false);
    }

    @Override public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        if (!FluidRemainder.canRun(stack.getCount())) {
            lines.add(Component.translatable("item.mr_more_modules.fluid_distribution_module.single_only").withStyle(ChatFormatting.YELLOW));
        }
        FluidRemainder.addNotes(stack, lines);
    }

    public static List<ModuleTarget> orderedTargets(List<ModuleTarget> targets) {
        return targets.stream().sorted(Comparator.comparingLong((ModuleTarget t) -> t.gPos.pos().asLong())
                .thenComparingInt(t -> t.face == null ? -1 : t.face.ordinal())).toList();
    }

    public static String targetKey(ModuleTarget target) {
        return target.gPos.dimension().location() + "/" + target.gPos.pos().asLong() + "/"
                + (target.face == null ? "none" : target.face.getName());
    }

    private static final class Logic extends BaseLogic {
        private final ItemStack stack;
        private boolean executing;

        private Logic(ModularRouterBlockEntity router, ItemStack stack) { super(router, stack); this.stack = stack; }

        @Override public boolean hasTarget() {
            return super.hasTarget() || FluidRemainder.canReturn(stack.getCount(), stack.getMaxStackSize(), SettingsStore.state(stack));
        }

        @Override public void onCompiled(ModularRouterBlockEntity router) {
            super.onCompiled(router);
            SettingsStore.resetTimingIfRemoved(router, stack, getAugmentCount(RouterLogistics.TIMING_AUGMENT::get) > 0);
        }

        @Override public boolean execute(ModularRouterBlockEntity router) {
            if (executing || !FluidRemainder.canRun(stack.getCount()) || !(router.getLevel() instanceof ServerLevel level)) return false;
            var before = SettingsStore.state(stack);
            var state = before.copy();
            long now = level.getGameTime();
            if (TransferJournal.blocked(state) || SettingsStore.quarantine(state, null).blocked(now)) return false;
            executing = true;
            try {
                if (state.contains(FluidRemainder.RETURN_ONLY)) {
                    FluidRemainder.tryReturn(router, level, stack, state);
                    return false;
                }
                if (!ServerPolicy.enabled(stack.getItem())) return false;
                boolean timing = getAugmentCount(RouterLogistics.TIMING_AUGMENT::get) > 0;
                if (timing && !SettingsStore.timingReady(state, now, TimingSettings.read(stack))) return false;
                boolean moved = route(router, level, state);
                if (moved && timing) SettingsStore.timingSuccess(state, now);
                return moved;
            } finally {
                if (!before.equals(state)) { SettingsStore.saveState(stack, state); router.setChanged(); }
                executing = false;
            }
        }

        private boolean route(ModularRouterBlockEntity router, ServerLevel level, CompoundTag state) {
            var settings = StockRouting.settings(stack);
            var direction = settings.direction();
            int limit = ServerPolicy.Rate.FLUID.cap(router.getCurrentFluidTransferAllowance(direction));
            if (limit <= 0) {
                RouterActivity.record(router, stack, RouterActivity.Outcome.LIMIT, 0);
                return false;
            }
            var buffer = TransferProbe.read(TransferProbe.Op.DISTRIBUTOR_BUFFER, () -> FluidTransfer.buffer(router), null);
            if (buffer == null) {
                RouterActivity.record(router, stack, RouterActivity.Outcome.CONTAINER, 0);
                return false;
            }
            var targets = ServerPolicy.scheduled(orderedTargets(getTargets()));
            long now = level.getGameTime();
            for (var target : StockRouting.candidates(router, targets, settings.strategy(), state.getInt("cursor"))) {
                String key = targetKey(target);
                if (!target.isSameWorld(level) || router.getBlockPos().equals(target.gPos.pos())
                        || !level.isLoaded(target.gPos.pos()) || SettingsStore.quarantine(state, key).blocked(now)) continue;
                var remote = TransferProbe.read(TransferProbe.Op.DISTRIBUTOR_TARGET, () -> FluidPort.at(level, target.gPos.pos(), target.face).orElse(null), null);
                if (remote == null) continue;
                boolean pull = direction == FluidDirection.IN;
                int moved = FluidTransfer.move(router, state, key, key, direction, pull ? remote : buffer,
                        pull ? buffer : remote, limit, this::allows, stack);
                if (moved > 0 || !FluidRemainder.canStart(state) || SettingsStore.quarantine(state, key).blocked(now)) {
                    state.putInt("cursor", StockRouting.after(targets, target));
                    if (!SettingsStore.quarantine(state, key).blocked(now)) SettingsStore.storeQuarantine(state, key, Quarantine.CLEAR);
                    RouterActivity.transferred(router, stack, moved);
                    if (moved > 0) TransferPulse.sent(router, target, pull);
                    return moved > 0;
                }
            }
            RouterActivity.transferred(router, stack, 0);
            return false;
        }

        private boolean allows(FluidStack fluid) { return getFilter().testFluid(fluid.getFluid()); }
    }
}
