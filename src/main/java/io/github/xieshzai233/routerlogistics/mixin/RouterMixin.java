package io.github.xieshzai233.routerlogistics.mixin;

import io.github.xieshzai233.routerlogistics.ServerPolicy;
import io.github.xieshzai233.routerlogistics.RouterLogistics;
import io.github.xieshzai233.routerlogistics.upgrade.AdaptiveStatus;
import io.github.xieshzai233.routerlogistics.diagnostics.RouterActivity;
import io.github.xieshzai233.routerlogistics.module.world.ManagedLight;
import io.github.xieshzai233.routerlogistics.logic.RouterRates;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import me.desht.modularrouters.logic.compiled.CompiledModule;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value = ModularRouterBlockEntity.class, remap = false)
abstract class RouterMixin implements AdaptiveStatus.Metrics, RouterActivity.Host {
    @Shadow private boolean active;
    @Unique private RouterActivity mrmm$observations;

    @Override public boolean mrmm$active() { return active; }
    @Override public RouterActivity mrmm$activity() {
        if (mrmm$observations == null) mrmm$observations = new RouterActivity();
        return mrmm$observations;
    }

    @Shadow private int tickRate;
    @Shadow private int counter;
    @Shadow private int tunedSyncValue;
    @Unique private int mrmm$idle, mrmm$rate, mrmm$power, mrmm$energy;
    @Unique private boolean mrmm$pulse;
    @Unique private ItemStack mrmm$buffer;
    @Unique private final int[] mrmm$client = new int[3];

    @Unique private ModularRouterBlockEntity mrmm$self() { return (ModularRouterBlockEntity) (Object) this; }

    // The only two calls are the eligibility check and the successful operation's fee.
    @Redirect(method = "runAllModules", at = @At(value = "INVOKE",
            target = "Lme/desht/modularrouters/logic/compiled/CompiledModule;getEnergyCost()I"), require = 2)
    private int mrmm$fee(CompiledModule module) {
        return ServerPolicy.fee(mrmm$self(), module);
    }

    @Inject(method = "compile", at = @At("RETURN"))
    private void mrmm$wake(CallbackInfo ci) {
        mrmm$idle = mrmm$rate = 0;
        mrmm$buffer = null;
        mrmm$observations = null;
    }

    @Inject(method = "runAllModules", at = @At("HEAD"))
    private void mrmm$begin(boolean powered, boolean pulsed, CallbackInfoReturnable<Boolean> result) {
        ManagedLight.beginPass(mrmm$self());
    }

    @Inject(method = "runAllModules", at = @At("RETURN"))
    private void mrmm$ran(boolean powered, boolean pulsed, CallbackInfoReturnable<Boolean> result) {
        mrmm$pulse |= pulsed;
        if (result.getReturnValueZ() || pulsed) mrmm$idle = 0;
    }

    @Redirect(method = "serverTick", at = @At(value = "INVOKE",
            target = "Lme/desht/modularrouters/block/tile/ModularRouterBlockEntity;getTickRate()I"))
    private int mrmm$interval(ModularRouterBlockEntity router) {
        if (router.getUpgradeCount(RouterLogistics.ADAPTIVE.get()) == 0) return router.getTickRate();
        var stack = router.getBufferItemStack();
        int energy = router.getEnergyStorage().getEnergyStored();
        int power = router.getRedstonePower();
        if (mrmm$buffer == null || !ItemStack.matches(stack, mrmm$buffer) || power != mrmm$power
                || energy > mrmm$energy) {
            mrmm$buffer = stack.copy();
            mrmm$idle = 0;
        }
        mrmm$power = power;
        mrmm$energy = energy;
        mrmm$idle = Math.min(655340, mrmm$idle + 1);
        mrmm$rate = RouterRates.interval(tickRate, mrmm$idle, tunedSyncValue >= 0, ServerPolicy.sleep());
        // If woken mid-period, resume on the next synchronized phase, not the wake tick.
        if (tunedSyncValue >= 0 && counter > mrmm$rate && counter % tickRate != 0)
            counter %= tickRate;
        return mrmm$rate;
    }

    @Inject(method = "serverTick", at = @At("TAIL"))
    private void mrmm$light(CallbackInfo ci) {
        ManagedLight.maintain(mrmm$self(), mrmm$pulse);
        mrmm$pulse = false;
    }

    @Override public int mrmm$get(int index) {
        if (mrmm$self().nonNullLevel().isClientSide) return mrmm$client[index];
        return switch (index) { case 0 -> tickRate; case 1 -> mrmm$rate; default -> mrmm$idle / 20; };
    }
    @Override public void mrmm$sync(int index, int value) { mrmm$client[index] = value; }
}
