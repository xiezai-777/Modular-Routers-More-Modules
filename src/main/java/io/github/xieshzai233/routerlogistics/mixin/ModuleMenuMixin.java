package io.github.xieshzai233.routerlogistics.mixin;

import io.github.xieshzai233.routerlogistics.RouterLogistics;
import io.github.xieshzai233.routerlogistics.integration.Options;
import io.github.xieshzai233.routerlogistics.integration.ModuleEditTarget;
import me.desht.modularrouters.container.ModuleMenu;
import me.desht.modularrouters.container.handler.AugmentHandler;
import me.desht.modularrouters.item.augment.AugmentItem;
import me.desht.modularrouters.item.module.PlayerModule;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ModuleMenu.class, remap = false)
abstract class ModuleMenuMixin {
    @Shadow @Final private AugmentHandler augmentHandler;

    @Inject(method = {"clicked", "m_150399_"}, at = @At("HEAD"), cancellable = true)
    private void mrmm$guard(int slot, int button, ClickType type, Player player, CallbackInfo ci) {
        var menu = (ModuleMenu) (Object) this;
        var stack = augmentHandler.getHolderStack();
        if (!player.level().isClientSide && !ModuleEditTarget.canClick(menu, player, augmentHandler)) {
            ci.cancel();
            player.closeContainer();
            return;
        }
        if (slot < 0 || slot >= menu.slots.size()) return;
        boolean feeding = stack.getItem() instanceof PlayerModule && Options.food(stack) != 0;
        if (!feeding && menu.getType() != RouterLogistics.AIR_MENU.get()
                && menu.getType() != RouterLogistics.LIGHT_MENU.get()
                && menu.getType() != RouterLogistics.SOURCE_MENU.get()) return;
        // MR also writes ghost slots on inventory shift-click even when their widgets are hidden.
        if (slot < ModuleMenu.AUGMENT_START || type == ClickType.QUICK_MOVE
                && slot >= ModuleMenu.AUGMENT_START + AugmentItem.SLOTS
                && !(menu.getSlot(slot).getItem().getItem() instanceof AugmentItem)) ci.cancel();
    }
}
