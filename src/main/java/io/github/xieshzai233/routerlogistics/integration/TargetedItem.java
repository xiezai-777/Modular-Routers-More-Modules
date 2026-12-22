package io.github.xieshzai233.routerlogistics.integration;

import java.util.List;
import java.util.function.BiFunction;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import me.desht.modularrouters.client.render.area.IPositionProvider;
import me.desht.modularrouters.item.module.ModuleItem;
import me.desht.modularrouters.item.module.SenderModule2;
import me.desht.modularrouters.logic.ModuleTarget;
import me.desht.modularrouters.logic.compiled.CompiledModule;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** MR 12 exposes the native binding interaction through SenderModule2. */
abstract class TargetedItem extends SenderModule2 {
    TargetedItem(BiFunction<ModularRouterBlockEntity, ItemStack, ? extends BaseLogic> compiler) {
        super(compiler);
    }
    @Override public int getMaxStackSize(ItemStack stack) { return 1; }
    @Override public int getMaxTargets() { return 1; }
    @Override public List<ModuleTarget> getStoredPositions(ItemStack stack) { return Targets.read(stack); }
    public boolean canOperateInDimension(ResourceKey<Level> dimension) { return true; }
    @Override public boolean isRangeLimited() { return true; }
    @Override public InteractionResult useOn(UseOnContext context) {
        if (isDirectional() || !canOperateInDimension(context.getLevel().dimension())) return InteractionResult.PASS;
        return super.useOn(context);
    }
}
