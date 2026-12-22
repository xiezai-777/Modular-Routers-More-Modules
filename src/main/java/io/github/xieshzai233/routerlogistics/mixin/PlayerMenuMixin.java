package io.github.xieshzai233.routerlogistics.mixin;

import io.github.xieshzai233.routerlogistics.RouterLogistics;
import me.desht.modularrouters.item.module.PlayerModule;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PlayerModule.class, remap = false)
abstract class PlayerMenuMixin {
    @Inject(method = "getMenuType", at = @At("HEAD"), cancellable = true)
    private void mrmm$menu(CallbackInfoReturnable<MenuType<?>> ci) {
        ci.setReturnValue(RouterLogistics.FEED_MENU.get());
    }
}
