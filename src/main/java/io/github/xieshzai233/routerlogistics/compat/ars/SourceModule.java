package io.github.xieshzai233.routerlogistics.compat.ars;

import io.github.xieshzai233.routerlogistics.integration.BaseLogic;
import io.github.xieshzai233.routerlogistics.transfer.SettingsStore;
import io.github.xieshzai233.routerlogistics.transfer.TankRouting;
import io.github.xieshzai233.routerlogistics.integration.TargetedItem;
import io.github.xieshzai233.routerlogistics.integration.Targets;
import io.github.xieshzai233.routerlogistics.transfer.TransferJournal;
import io.github.xieshzai233.routerlogistics.transfer.TransferModule;
import io.github.xieshzai233.routerlogistics.transfer.TransferPause;

import io.github.xieshzai233.routerlogistics.diagnostics.RouterActivity;
import io.github.xieshzai233.routerlogistics.diagnostics.TransferPulse;

import io.github.xieshzai233.routerlogistics.ServerPolicy;
import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import io.github.xieshzai233.routerlogistics.RouterLogistics;
import io.github.xieshzai233.routerlogistics.logic.SourceTransfer;
import java.util.List;
import me.desht.modularrouters.ModularRouters;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import me.desht.modularrouters.client.render.area.IPositionProvider;
import me.desht.modularrouters.client.util.TintColor;
import me.desht.modularrouters.container.ModuleMenu;
import me.desht.modularrouters.item.module.IRangedModule;

import me.desht.modularrouters.item.module.FluidModule1.FluidDirection;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Source moves between a single ordinary jar item and an ordinary jar block, not through fluid or FE. */
public final class SourceModule extends TargetedItem implements IRangedModule, IPositionProvider, TransferModule {
    public SourceModule() { super(Logic::new); }
    @Override public int getBaseRange() { return TankRouting.BASE_RANGE; }
    @Override public int getHardMaxRange() { return TankRouting.MAX_RANGE; }
    @Override public TintColor getItemTint() { return TintColor.WHITE; }
    @Override public int getEnergyCost(ItemStack stack) { return 0; }
    @Override public int getRenderColor(int index) { return 0x80ab73df; }
    @Override public MenuType<? extends ModuleMenu> getMenuType() { return RouterLogistics.SOURCE_MENU.get(); }
    @Override public boolean isValidTarget(UseOnContext context) { return jar(context.getLevel(), context.getClickedPos()) != null; }
    @Override public boolean isItemValidForFilter(ItemStack stack) { return stack.isEmpty(); }

    @Override protected void addSettingsInformation(ItemStack stack, List<Component> lines) {
        for (var target : Targets.read(stack)) lines.add(target.getTextComponent());
        lines.add(Component.translatable("gui.mr_more_modules.source." +
                (TankRouting.direction(stack) == FluidDirection.IN ? "input" : "output")));
        lines.add(Component.translatable("gui.mr_more_modules.source.rate", ServerPolicy.Rate.SOURCE.cap(TankRouting.PER_RUN)));
    }

    private static SourceJarTile jar(Level level, BlockPos pos) {
        if (!level.isLoaded(pos) || !level.getBlockState(pos).is(BlockRegistry.SOURCE_JAR.get())) return null;
        return level.getBlockEntity(pos) instanceof SourceJarTile tile && tile.getClass() == SourceJarTile.class
                && !tile.isRemoved() ? tile : null;
    }

    private static boolean ordinaryItem(ItemStack stack) {
        return stack.getCount() == 1 && stack.is(BlockRegistry.SOURCE_JAR.get().asItem())
                && (!stack.hasTag() || !stack.getTag().contains("BlockEntityTag")
                    || stack.getTag().contains("BlockEntityTag", net.minecraft.nbt.Tag.TAG_COMPOUND));
    }

    private static int contents(ItemStack stack) {
        var tag = stack.getTagElement("BlockEntityTag");
        return tag == null ? 0 : tag.getInt("source");
    }

    private static final class Logic extends BaseLogic {
        private final boolean inbound;
        private final ItemStack moduleStack;
        private boolean executing, uncertain;

        private Logic(ModularRouterBlockEntity router, ItemStack stack) {
            super(router, stack);
            moduleStack = stack;
            inbound = TankRouting.direction(stack) == FluidDirection.IN;
        }

        @Override public boolean execute(ModularRouterBlockEntity router) {
            if (moduleStack.getCount() != 1 || executing || uncertain
                    || !(router.getLevel() instanceof ServerLevel level) || router.isRemoved()
                    || ModularRouters.getDimensionBlacklist().test(level.dimension().location())) return false;
            var state = SettingsStore.state(moduleStack);
            if (TransferJournal.blocked(state) || TransferPause.SOURCE.active(state)) return false;
            if (!ServerPolicy.enabled(moduleStack.getItem())) return false;
            var target = getTarget();
            if (target == null || !target.isSameWorld(level)) return false;
            BlockPos pos = target.gPos.pos();
            var tile = jar(level, pos);
            if (tile == null || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.mayInteract(router.getFakePlayer(), pos)) {
                RouterActivity.record(router, moduleStack, RouterActivity.Outcome.TARGET, 0);
                return false;
            }
            var original = router.getBufferItemStack();
            if (!ordinaryItem(original)) {
                RouterActivity.record(router, moduleStack, RouterActivity.Outcome.CONTAINER, 0);
                return false;
            }
            int buffered = contents(original), stored = tile.getSource(), capacity = tile.getMaxSource();
            // Both ends are the same ordinary jar type; its default capacity is 10,000 in the pinned Ars version.
            int itemCapacity = 10_000;
            int senderBefore = inbound ? stored : buffered, receiverBefore = inbound ? buffered : stored;
            var move = SourceTransfer.plan(senderBefore, inbound ? capacity : itemCapacity,
                    receiverBefore, inbound ? itemCapacity : capacity, ServerPolicy.Rate.SOURCE.cap(TankRouting.PER_RUN));
            if (move == null) {
                RouterActivity.record(router, moduleStack, RouterActivity.Outcome.IDLE, 0);
                return false;
            }
            int newBufferAmount = inbound ? move.receiverAfter() : move.senderAfter();
            var updated = original.copy();
            var data = updated.getOrCreateTagElement("BlockEntityTag");
            if (newBufferAmount == 0) data.remove("source");
            else data.putInt("source", newBufferAmount);
            if (data.isEmpty()) updated.removeTagKey("BlockEntityTag");
            SourceTransfer.Port buffer = new SourceTransfer.Port() {
                private ItemStack expected = original;
                @Override public boolean at(int amount) {
                    return !router.isRemoved() && router.getBufferItemStack() == expected && ordinaryItem(expected)
                            && contents(expected) == amount;
                }
                @Override public void set(int amount) {
                    expected = amount == buffered ? original : updated;
                    router.setBufferItemStack(expected);
                }
            };
            SourceTransfer.Port world = new SourceTransfer.Port() {
                @Override public boolean at(int amount) { return jar(level, pos) == tile && tile.getSource() == amount; }
                @Override public void set(int amount) { tile.setSource(amount); }
            };
            executing = true;
            try {
                var evidence = TransferJournal.origin(router);
                var result = SourceTransfer.execute(inbound ? world : buffer, senderBefore, inbound ? buffer : world, receiverBefore, move);
                if (result == SourceTransfer.Result.UNCERTAIN) {
                    uncertain = true;
                    TransferPause.source(state, move.amount(), level.getGameTime(),
                            level.dimension().location().toString(), pos.asLong());
                    TransferPause.SOURCE.evidence(state, evidence.get(), inbound ? "TO_ROUTER" : "FROM_ROUTER");
                    SettingsStore.saveState(moduleStack, state);
                    router.setChanged();
                    RouterLogistics.LOGGER.warn("Source transfer amount {} could not be verified at {} (jar {}) in {}; "
                                    + "not replaying or refunding it; this module is paused until its state is cleared",
                            move.amount(), router.getBlockPos(), pos, level.dimension().location());
                }
                RouterActivity.transferred(router, moduleStack, result == SourceTransfer.Result.MOVED ? move.amount() : 0);
                if (result != SourceTransfer.Result.MOVED) return false;
                TransferPulse.sent(router, target, inbound);
                return true;
            } finally {
                executing = false;
            }
        }
    }
}
