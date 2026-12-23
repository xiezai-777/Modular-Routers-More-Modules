package io.github.xieshzai233.routerlogistics.transfer;

import static org.junit.jupiter.api.Assertions.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraftforge.common.util.LazyOptional;
import org.junit.jupiter.api.Test;

class CapabilityLeaseTest {
    @Test void invalidatedAfterSimulationNeverWrites() {
        var amount = new AtomicInteger();
        var handle = LazyOptional.of(() -> amount);
        var lease = CapabilityLease.bind(handle, () -> true);
        assertEquals(25, lease.invoke(false, () -> 25, 0).intValue());
        handle.invalidate();
        assertEquals(0, lease.invoke(true, amount::incrementAndGet, 0).intValue());
        assertEquals(0, amount.get());
        assertNull(CapabilityLease.bind(handle, () -> true));
    }

    @Test void invalidationDuringWriteIsUncertain() {
        var amount = new AtomicInteger();
        var handle = LazyOptional.of(() -> amount);
        var lease = CapabilityLease.bind(handle, () -> true);
        assertThrows(IllegalStateException.class, () -> lease.invoke(true, () -> {
            handle.invalidate();
            return amount.incrementAndGet();
        }, 0));
        assertEquals(1, amount.get());
        assertFalse(lease.current());
    }

    @Test void unloadReplacementAndDimensionChangeRequireFreshLookup() {
        var machine = new AtomicInteger();
        var world = new Object();
        var active = new AtomicReference<>(world);
        var tile = new AtomicReference<>(machine);
        var old = CapabilityLease.bind(LazyOptional.of(() -> machine),
                () -> active.get() == world && tile.get() == machine);
        tile.set(null);
        assertFalse(old.current());
        var replacement = new AtomicInteger();
        tile.set(replacement);
        assertFalse(old.current());
        var fresh = CapabilityLease.bind(LazyOptional.of(() -> replacement),
                () -> active.get() == world && tile.get() == replacement);
        assertEquals(1, fresh.invoke(true, replacement::incrementAndGet, 0).intValue());
        active.set(new Object());
        assertEquals(0, fresh.invoke(true, replacement::incrementAndGet, 0).intValue());
        assertEquals(1, replacement.get());
        assertEquals(0, machine.get());
    }
}
