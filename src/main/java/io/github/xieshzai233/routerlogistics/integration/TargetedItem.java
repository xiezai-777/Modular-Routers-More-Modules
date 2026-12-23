package io.github.xieshzai233.routerlogistics.integration;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import me.desht.modularrouters.client.render.area.IPositionProvider;
import me.desht.modularrouters.core.ModItems;
import me.desht.modularrouters.core.ModSounds;
import me.desht.modularrouters.item.module.ModuleItem;
import me.desht.modularrouters.logic.ModuleTarget;
import me.desht.modularrouters.util.BlockUtil;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** The native TargetedModule constructor is package-private in MR 12. Only ranged tiers implement IRangedModule. */
public abstract class TargetedItem extends ModuleItem implements IPositionProvider {
    private static final String MESSAGE = "modularrouters.chatText.misc.";

    protected TargetedItem(BiFunction<ModularRouterBlockEntity, ItemStack, ? extends BaseLogic> compiler) {
        super(ModItems.defaultProps().stacksTo(1), compiler);
    }

    @Override public boolean isDirectional() { return false; }
    public int getMaxTargets() { return 1; }
    public boolean isRangeLimited() { return true; }
    public boolean isValidTarget(UseOnContext context) { return false; }
    public boolean canOperateInDimension(ResourceKey<Level> dimension) { return true; }
    @Override public List<ModuleTarget> getStoredPositions(ItemStack stack) { return Targets.read(stack); }

    @Override public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        var player = context.getPlayer();
        if (isDirectional() || player == null || !player.isShiftKeyDown()) return InteractionResult.PASS;
        var pos = context.getClickedPos();
        if (!level.mayInteract(player, pos) || !canOperateInDimension(level.dimension())) return InteractionResult.FAIL;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!isValidTarget(context)) return InteractionResult.PASS;
        var stack = context.getItemInHand();
        var target = new ModuleTarget(GlobalPos.of(level.dimension(), pos), context.getClickedFace(),
                BlockUtil.getBlockName(level, pos));
        var points = new ArrayList<>(Targets.read(stack));
        int max = getMaxTargets();
        boolean removed = max > 1 && points.remove(target);
        if (max == 1) points.clear();
        if (points.size() >= max) {
            player.displayClientMessage(Component.translatable(MESSAGE + "tooManyTargets", max), true);
            level.playSound(null, pos, ModSounds.ERROR.get(), SoundSource.BLOCKS, .5f, 1.3f);
            return InteractionResult.FAIL;
        }
        if (!removed) points.add(target);
        Targets.write(stack, points);
        var message = max == 1 ? Component.translatable(MESSAGE + "targetSet")
                : Component.translatable(MESSAGE + (removed ? "targetRemoved" : "targetAdded"), points.size(), max);
        player.displayClientMessage(message.append(target.getTextComponent()), true);
        level.playSound(null, pos, ModSounds.SUCCESS.get(), SoundSource.BLOCKS, .5f, removed ? 1.1f : 1.3f);
        return InteractionResult.CONSUME;
    }

    @Override public InteractionResultHolder<ItemStack> onSneakRightClick(ItemStack stack, Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide && !isDirectional() && getMaxTargets() == 1 && !Targets.read(stack).isEmpty()) {
            Targets.write(stack, List.of());
            player.displayClientMessage(Component.translatable(MESSAGE + "targetCleared"), true);
            level.playSound(null, player.blockPosition(), ModSounds.SUCCESS.get(), SoundSource.BLOCKS, .5f, 1.1f);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override protected void addSettingsInformation(ItemStack stack, List<Component> lines) {
        super.addSettingsInformation(stack, lines);
        if (!isDirectional()) for (var target : Targets.read(stack)) lines.add(target.getTextComponent());
    }
}
