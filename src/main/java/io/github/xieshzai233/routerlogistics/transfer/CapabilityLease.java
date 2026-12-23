package io.github.xieshzai233.routerlogistics.transfer;

import io.github.xieshzai233.routerlogistics.logic.TransferSettlement;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.util.LazyOptional;

/** A single operation owns this reference. No listener or cache survives the scheduling pass. */
public record CapabilityLease<T>(LazyOptional<T> handle, T value, BooleanSupplier owner) {
    public static <T> CapabilityLease<T> bind(LazyOptional<T> handle, BooleanSupplier owner) {
        if (!owner.getAsBoolean()) return null;
        T value = handle.orElse(null);
        if (value == null) return null;
        var lease = new CapabilityLease<>(handle, value, owner);
        return lease.current() ? lease : null;
    }

    public boolean current() {
        return owner.getAsBoolean() && handle.isPresent() && handle.orElse(null) == value;
    }

    public <R> R invoke(boolean write, Supplier<R> call, R rejected) {
        if (write) return TransferSettlement.guardedWrite(this::current, call, rejected);
        if (!current()) return rejected;
        R result = call.get();
        return current() ? result : rejected;
    }

    public static boolean loaded(Level level, BlockPos pos) {
        return (!(level instanceof ServerLevel server) || server.getServer().getLevel(server.dimension()) == level)
                && level.isLoaded(pos);
    }

    public static boolean installed(Level level, BlockPos pos, BlockEntity expected) {
        return expected != null && !expected.isRemoved() && expected.getLevel() == level
                && loaded(level, pos) && level.getBlockEntity(pos) == expected;
    }
}
