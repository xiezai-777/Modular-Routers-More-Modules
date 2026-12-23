package io.github.xieshzai233.routerlogistics.module.world;

import io.github.xieshzai233.routerlogistics.integration.BaseLogic;
import io.github.xieshzai233.routerlogistics.integration.Options;
import io.github.xieshzai233.routerlogistics.integration.SettingsStore;
import io.github.xieshzai233.routerlogistics.integration.TransferModule;

import io.github.xieshzai233.routerlogistics.upgrade.TimingSettings;
import io.github.xieshzai233.routerlogistics.diagnostics.TransferPulse;

import io.github.xieshzai233.routerlogistics.ServerPolicy;
import io.github.xieshzai233.routerlogistics.RouterLogistics;
import io.github.xieshzai233.routerlogistics.logic.TransferProbe;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import me.desht.modularrouters.client.render.area.IPositionProvider;
import me.desht.modularrouters.client.util.TintColor;
import me.desht.modularrouters.container.ModuleMenu;
import me.desht.modularrouters.core.ModItems;
import me.desht.modularrouters.core.ModSounds;
import me.desht.modularrouters.item.augment.PickupDelayAugment;
import me.desht.modularrouters.item.module.DropperModule;
import me.desht.modularrouters.item.module.IRangedModule;

import me.desht.modularrouters.item.module.ModuleItem;
import me.desht.modularrouters.logic.ModuleTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;
import java.util.List;

public final class PositionModules {
    private PositionModules() {}

    public interface Point extends IRangedModule, IPositionProvider, TransferModule {
        @Override default int getBaseRange() { return 24; }
        @Override default int getHardMaxRange() { return 64; }
        default int getMaxTargets() { return 1; }
        @Override default List<ModuleTarget> getStoredPositions(ItemStack stack) { return Options.points(stack); }
    }

    private static int fraction(double p) { return net.minecraft.util.Mth.clamp((int) (16 * p), 0, 15); }

    private static InteractionResult bind(UseOnContext ctx, boolean light) {
        var level = ctx.getLevel();
        var player = ctx.getPlayer();
        var stack = ctx.getItemInHand();
        if (player == null || !player.isShiftKeyDown()) return InteractionResult.PASS;
        if (!level.isClientSide) {
            var pos = ctx.getClickedPos().relative(ctx.getClickedFace());
            int index = light ? Options.points(stack).size() : 0;
            if (stack.getCount() != 1 || !level.mayInteract(player, ctx.getClickedPos())
                    || !level.mayInteract(player, pos) || !Options.update(stack, level, Options.POSITION, index, pos)) {
                player.displayClientMessage(Component.translatable("gui.mr_more_modules.point.invalid"), true);
                return InteractionResult.FAIL;
            }
            if (!light && Options.useHit(stack)) {
                Vec3 local = ctx.getClickLocation().subtract(Vec3.atLowerCornerOf(pos));
                Options.update(stack, level, Options.OFFSET,
                        net.minecraft.util.Mth.clamp(fraction(local.x), 2, 14) << 8 | Math.min(fraction(local.y), 12) << 4
                                | net.minecraft.util.Mth.clamp(fraction(local.z), 2, 14), pos);
            }
            player.getInventory().setChanged();
            level.playSound(null, pos, ModSounds.SUCCESS.get(), SoundSource.BLOCKS,
                    0.5f, 1.3f);
            player.displayClientMessage(Component.translatable("gui.mr_more_modules.point.bound",
                    pos.toShortString(), index + 1, light ? 16 : 1), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static final class Precision extends DropperModule implements Point {
        public Precision() { super(Drop::new); }
        @Override public int getMaxStackSize(ItemStack stack) { return 1; }
        @Override public boolean isDirectional() { return false; }
        @Override public TintColor getItemTint() { return TintColor.WHITE; }
        @Override public MenuType<? extends ModuleMenu> getMenuType() { return RouterLogistics.PRECISION_MENU.get(); }
        @Override public InteractionResult useOn(UseOnContext ctx) { return bind(ctx, false); }
    }

    public static final class Light extends ModuleItem implements Point {
        public Light() { super(ModItems.defaultProps().stacksTo(1), Illumination::new); }
        @Override public TintColor getItemTint() { return TintColor.WHITE; }
        @Override public MenuType<? extends ModuleMenu> getMenuType() { return RouterLogistics.LIGHT_MENU.get(); }
        @Override public boolean isDirectional() { return false; }
        @Override public int getMaxTargets() { return 16; }
        @Override public boolean isItemValidForFilter(ItemStack stack) { return stack.isEmpty(); }
        @Override public int getEnergyCost(ItemStack stack) { return 0; }
        @Override public InteractionResult useOn(UseOnContext ctx) { return bind(ctx, true); }
        @Override protected void addSettingsInformation(ItemStack stack, List<Component> lines) {
            lines.add(Component.translatable("gui.mr_more_modules.point.level", Options.brightness(stack)));
        }
    }

    private static final class Illumination extends BaseLogic {
        private final ItemStack stack;
        Illumination(ModularRouterBlockEntity router, ItemStack stack) { super(router, stack); this.stack = stack; }
        @Override public void onCompiled(ModularRouterBlockEntity router) {
            if (getAugmentCount(ModItems.REDSTONE_AUGMENT) > 0) super.onCompiled(router);
            ManagedLight.attach(router, stack, getTargets());
        }
        @Override public void cleanup(ModularRouterBlockEntity router) { ManagedLight.detach(router, stack); }
        @Override public boolean execute(ModularRouterBlockEntity router) { return ServerPolicy.enabled("light_module") && ManagedLight.select(router, stack); }
        @Override public boolean shouldRun(boolean powered, boolean pulsed) {
            return getAugmentCount(ModItems.REDSTONE_AUGMENT) == 0 || super.shouldRun(powered, pulsed);
        }
    }

    static boolean shouldRefundDrop(boolean added, boolean custom, boolean discarded) {
        return !added && !(custom && discarded);
    }

    private static final class Drop extends BaseLogic {
        private final ItemStack stack;
        private final boolean timed;
        private boolean executing;
        Drop(ModularRouterBlockEntity router, ItemStack stack) {
            super(router, stack);
            this.stack = stack;
            timed = getAugmentCount(RouterLogistics.TIMING_AUGMENT::get) > 0;
        }
        @Override public void onCompiled(ModularRouterBlockEntity router) {
            if (getAugmentCount(ModItems.REDSTONE_AUGMENT) > 0) super.onCompiled(router);
            SettingsStore.resetTimingIfRemoved(router, stack, timed);
        }
        @Override public boolean shouldRun(boolean powered, boolean pulsed) {
            return getAugmentCount(ModItems.REDSTONE_AUGMENT) == 0 || super.shouldRun(powered, pulsed);
        }
        @Override public boolean hasTarget() {
            return super.hasTarget() || SettingsStore.state(stack).contains("drop_return");
        }
        @Override public boolean execute(ModularRouterBlockEntity router) {
            if (executing || !(router.getLevel() instanceof ServerLevel level)) return false;
            var state = SettingsStore.state(stack);
            if (state.contains("drop_return")) {
                var held = ItemStack.of(state.getCompound("drop_return"));
                if (held.isEmpty()) return false;
                executing = true;
                try {
                    var rest = router.insertBuffer(held);
                    if (rest.isEmpty()) state.remove("drop_return");
                    else state.put("drop_return", rest.save(new net.minecraft.nbt.CompoundTag()));
                    SettingsStore.saveState(stack, state);
                    router.setChanged();
                    return false;
                } finally { executing = false; }
            }
            if (!ServerPolicy.enabled(stack.getItem())) return false;
            var target = getTarget();
            if (target == null) return false;
            BlockPos pos = target.gPos.pos();
            if (!target.isSameWorld(level) || !level.isLoaded(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.mayInteract(router.getFakePlayer(), pos) || router.isRemoved()) return false;
            var before = state.copy();
            long now = level.getGameTime();
            executing = true;
            try {
                if (timed && !SettingsStore.timingReady(state, now, TimingSettings.read(stack))) return false;
                var buffered = router.getBufferItemStack();
                int count = Math.min(getItemsPerTick(router), buffered.getCount() - getRegulationAmount());
                if (count <= 0 || !getFilter().test(buffered)) return false;
                int offset = Options.offset(stack);
                var entity = new ItemEntity(level, pos.getX() + (offset >> 8 & 15) / 16.0,
                        pos.getY() + (offset >> 4 & 15) / 16.0, pos.getZ() + (offset & 15) / 16.0,
                        buffered.copyWithCount(count));
                entity.setDeltaMovement(Vec3.ZERO);
                entity.setPickUpDelay(getAugmentCount(ModItems.PICKUP_DELAY_AUGMENT) * PickupDelayAugment.TICKS_PER_AUGMENT);
                Boolean custom = TransferProbe.read(TransferProbe.Op.DROP_ENTITY,
                        () -> buffered.getItem().hasCustomEntity(entity.getItem()), null);
                if (custom == null) return false;
                var box = entity.getBoundingBox();
                if (!level.hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ)) || !level.noCollision(entity)
                        || router.getBufferItemStack() != buffered) return false;
                var debit = router.extractBuffer(count);
                if (debit.isEmpty()) return false;
                entity.setItem(debit.copy());
                // Forge discards the original and queues the replacement when a custom
                // entity takes over. Only a rejected drop still belonging to us can be returned.
                boolean added = level.addFreshEntity(entity);
                if (shouldRefundDrop(added, custom, entity.isRemoved())) {
                    var rest = router.insertBuffer(debit);
                    if (!rest.isEmpty()) {
                        // Keep a refused drop on the module instead of discarding it on a reentrant slot change.
                        state.put("drop_return", rest.save(new net.minecraft.nbt.CompoundTag()));
                    }
                    return false;
                }
                if (timed) SettingsStore.timingSuccess(state, now);
                TransferPulse.sent(router, target, false);
                return true;
            } finally {
                if (!before.equals(state)) { SettingsStore.saveState(stack, state); router.setChanged(); }
                executing = false;
            }
        }
    }
}
