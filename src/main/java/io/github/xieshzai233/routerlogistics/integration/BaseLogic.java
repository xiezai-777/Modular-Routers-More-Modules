package io.github.xieshzai233.routerlogistics.integration;

import java.util.List;
import java.util.function.Supplier;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import me.desht.modularrouters.core.ModItems;
import me.desht.modularrouters.item.augment.AugmentItem.AugmentCounter;
import me.desht.modularrouters.item.module.IRangedModule;
import me.desht.modularrouters.item.module.ModuleItem;
import me.desht.modularrouters.logic.ModuleTarget;
import me.desht.modularrouters.logic.compiled.CompiledSenderModule2;
import me.desht.modularrouters.util.ModuleHelper;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** MR 12 keeps its target list and augment accessors package-private. */
public abstract class BaseLogic extends CompiledSenderModule2 {
    private List<ModuleTarget> bound;
    private final Item moduleItem;
    public final Item moduleItem() { return moduleItem; }
    private final AugmentCounter augments;
    private final Direction facing;
    private final boolean adjacent;

    protected BaseLogic(ModularRouterBlockEntity router, ItemStack stack) {
        super(router, stack);
        moduleItem = stack.getItem();
        augments = new AugmentCounter(stack);
        adjacent = ((ModuleItem) stack.getItem()).isDirectional();
        facing = router == null ? null : router.getAbsoluteFacing(getDirection());
    }
    @Override protected final List<ModuleTarget> setupTargets(ModularRouterBlockEntity router, ItemStack stack) {
        // Called once from the MR superclass constructor, before the remaining fields are set.
        bound = resolve(router, stack);
        return bound;
    }

    private static List<ModuleTarget> resolve(ModularRouterBlockEntity router, ItemStack stack) {
        if (router == null || ((ModuleItem) stack.getItem()).isDirectional()) return List.of();
        var targets = Targets.read(stack);
        if (stack.getItem() instanceof TargetedItem item && !item.isRangeLimited()) return targets;
        if (!(stack.getItem() instanceof IRangedModule ranged)) return List.of();
        int range = ranged.getCurrentRange(ModuleHelper.getRangeModifier(stack));
        return targets.stream().filter(t -> t.isSameWorld(router.getLevel())
                && router.getBlockPos().distSqr(t.gPos.pos()) <= (double) range * range).toList();
    }
    protected final List<ModuleTarget> getTargets() { return bound; }
    protected final ModuleTarget getTarget() { return bound.isEmpty() ? null : bound.get(0); }
    protected final Direction getAbsoluteFacing() { return facing; }
    @Override public ModuleTarget getEffectiveTarget(ModularRouterBlockEntity router) { return getTarget(); }
    @Override public boolean hasTarget() { return adjacent ? getDirection() != ModuleItem.RelativeDirection.NONE : !bound.isEmpty(); }
    protected final int getAugmentCount(Supplier<? extends Item> type) { return augments.getAugmentCount(type.get()); }
    protected final int getItemsPerTick(ModularRouterBlockEntity router) {
        int count = getAugmentCount(ModItems.STACK_AUGMENT);
        return count > 0 ? 1 << Math.min(6, count) : router.getItemsPerTick();
    }
}
