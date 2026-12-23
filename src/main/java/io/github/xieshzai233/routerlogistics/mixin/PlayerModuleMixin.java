package io.github.xieshzai233.routerlogistics.mixin;

import io.github.xieshzai233.routerlogistics.ServerPolicy;
import io.github.xieshzai233.routerlogistics.module.player.Feeding;
import io.github.xieshzai233.routerlogistics.integration.Options;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import me.desht.modularrouters.logic.compiled.CompiledPlayerModule;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value = CompiledPlayerModule.class, remap = false)
abstract class PlayerModuleMixin {
    @Shadow @Final private java.util.UUID playerId;
    @Unique private int mrmm$feeding;
    @Inject(method = "<init>", at = @At("RETURN"))
    private void mrmm$mode(ModularRouterBlockEntity router, ItemStack stack, CallbackInfo ci) {
        mrmm$feeding = Options.food(stack);
    }
    // MR caches the pre-respawn player in a weak reference. Feeding.tryFeed
    // resolves the live server player by UUID on every attempt.
    @Inject(method = "hasTarget", at = @At("HEAD"), cancellable = true)
    private void mrmm$feedingTarget(CallbackInfoReturnable<Boolean> ci) {
        if (mrmm$feeding != 0) ci.setReturnValue(playerId != null);
    }

    @Inject(method = "execute", at = @At("HEAD"), cancellable = true)
    private void mrmm$feed(ModularRouterBlockEntity router, CallbackInfoReturnable<Boolean> ci) {
        if (mrmm$feeding != 0)
            ci.setReturnValue(ServerPolicy.enabled("feeding") && Feeding.tryFeed(router, playerId, mrmm$feeding));
    }
}
