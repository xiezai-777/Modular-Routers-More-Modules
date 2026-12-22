package io.github.xieshzai233.routerlogistics.mixin;

import io.github.xieshzai233.routerlogistics.integration.AdaptiveStatus;
import me.desht.modularrouters.container.RouterMenu;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RouterMenu.class, remap = false)
abstract class RouterMenuMixin extends AbstractContainerMenu {
    protected RouterMenuMixin(MenuType<?> type, int id) { super(type, id); }

    @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/core/BlockPos;)V", at = @At("RETURN"))
    private void mrmm$metrics(CallbackInfo ci) {
        if (((RouterMenu)(Object)this).getRouter() instanceof AdaptiveStatus.Metrics metrics)
            AdaptiveStatus.data(metrics, this::addDataSlot);
    }
}
