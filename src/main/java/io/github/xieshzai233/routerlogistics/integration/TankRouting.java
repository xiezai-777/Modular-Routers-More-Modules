package io.github.xieshzai233.routerlogistics.integration;


import me.desht.modularrouters.item.module.FluidModule1.FluidDirection;
import net.minecraft.world.item.ItemStack;

/** Wire format shared by the client and server, for Source and air, without optional mod types. */
public final class TankRouting {
    public static final int BASE_RANGE = 64, MAX_RANGE = 128, PER_RUN = 1_000;
    private TankRouting() {}

    public static FluidDirection direction(ItemStack stack) {
        return me.desht.modularrouters.util.ModuleHelper.validateNBT(stack).getByte("FluidDir") == 0
                ? FluidDirection.IN : FluidDirection.OUT;
    }
}
