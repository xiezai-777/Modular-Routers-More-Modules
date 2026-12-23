package io.github.xieshzai233.routerlogistics.module.fluid;

import io.github.xieshzai233.routerlogistics.transfer.CapabilityLease;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;

/** Empty means a world interaction is possible. A stale probe must never fall back to bucket placement. */
record FluidPort(CapabilityLease<IFluidHandler> lease) implements IFluidHandler {
    static Optional<IFluidHandler> at(Level level, BlockPos pos, Direction side) {
        if (!CapabilityLease.loaded(level, pos)) return null;
        var tile = level.getBlockEntity(pos);
        if (tile == null) return Optional.empty();
        if (!CapabilityLease.installed(level, pos, tile)) return null;
        var handle = tile.getCapability(ForgeCapabilities.FLUID_HANDLER, side);
        if (!CapabilityLease.installed(level, pos, tile)) return null;
        if (!handle.isPresent()) return Optional.empty();
        var lease = CapabilityLease.bind(handle, () -> CapabilityLease.installed(level, pos, tile));
        return lease == null ? null : Optional.of(new FluidPort(lease));
    }

    public int getTanks() { return lease.invoke(false, lease.value()::getTanks, 0); }
    public FluidStack getFluidInTank(int slot) {
        return lease.invoke(false, () -> lease.value().getFluidInTank(slot), FluidStack.EMPTY);
    }
    public int getTankCapacity(int slot) {
        return lease.invoke(false, () -> lease.value().getTankCapacity(slot), 0);
    }
    public boolean isFluidValid(int slot, FluidStack stack) {
        return lease.invoke(false, () -> lease.value().isFluidValid(slot, stack), false);
    }
    public int fill(FluidStack stack, FluidAction action) {
        return lease.invoke(action.execute(), () -> lease.value().fill(stack, action), 0);
    }
    public FluidStack drain(FluidStack stack, FluidAction action) {
        return lease.invoke(action.execute(), () -> lease.value().drain(stack, action), FluidStack.EMPTY);
    }
    public FluidStack drain(int max, FluidAction action) {
        return lease.invoke(action.execute(), () -> lease.value().drain(max, action), FluidStack.EMPTY);
    }
}
