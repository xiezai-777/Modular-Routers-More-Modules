package io.github.xieshzai233.routerlogistics.module.fluid;

import io.github.xieshzai233.routerlogistics.logic.FluidPass;
import io.github.xieshzai233.routerlogistics.logic.TransferSettlement;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TransferRegressionTest {
    @Test void refusedRefundBlocksFurtherDebitsUntilFullyReturned() {
        var state = new CompoundTag();
        var template = new CompoundTag();
        template.putString("FluidName", "minecraft:water");
        template.putInt("amount", 1000);
        long debited = 0;
        for (int amount : new int[]{250, 100}) {
            if (!FluidRemainder.canStart(state)) break;
            var result = TransferSettlement.move(amount, Integer::longValue, Integer::equals,
                    n -> n, n -> 0, n -> 0, (n, limit) -> limit.intValue());
            debited += result.extracted();
            assertEquals(TransferSettlement.Stage.REFUND_REFUSED, result.pending().stage());
            FluidRemainder.storeAmount(state, template, (int) result.pending().amount());
        }
        assertEquals(250, debited);
        var balance = state.getCompound(FluidRemainder.RETURN_ONLY);
        assertEquals(debited, balance.getInt("Amount"));
        assertEquals(1000, template.getInt("amount"));
        var partial = FluidPass.refund(balance.getInt("Amount"), n -> n, n -> 210);
        FluidRemainder.storeAmount(state, balance, partial.remaining());
        assertFalse(FluidRemainder.canStart(state));
        assertEquals(40, state.getCompound(FluidRemainder.RETURN_ONLY).getInt("Amount"));
        FluidRemainder.storeAmount(state, balance, 0);
        assertTrue(FluidRemainder.canStart(state));
    }

    @Test void legacyOverrideWinsOverOriginalOfferWithoutMutatingEvidence() {
        var sample = new CompoundTag();
        sample.putInt("amount", 1000);
        sample.putLong("Amount", 40);
        sample.putString("FluidName", "minecraft:water");
        var normalized = FluidRemainder.forDecoding(sample);
        assertEquals(40, normalized.getInt("Amount"));
        assertFalse(normalized.contains("amount"));
        assertEquals("minecraft:water", normalized.getString("FluidName"));
        assertEquals(1000, sample.getInt("amount"));
        sample.putLong("Amount", Long.MAX_VALUE);
        assertNull(FluidRemainder.forDecoding(sample));
        sample.putString("Amount", "corrupt");
        assertNull(FluidRemainder.forDecoding(sample));
    }

    @Test void swappedBufferRejectsBeforeDebitAndCannotOverwriteReplacement() {
        var live = new AtomicReference<>(new Object());
        var slot = new FluidTransfer.BufferSlot<>(live.get(), live::get, Object::new, live::set);
        var replacement = new Object();
        live.set(replacement);
        assertEquals(0, slot.invoke(true, () -> fail("stale handler"), 0));
        assertSame(replacement, live.get());
    }

    @Test void swapDuringWriteIsUncertainAndNeverRetried() {
        var live = new AtomicReference<>(new Object());
        var slot = new FluidTransfer.BufferSlot<>(live.get(), live::get, Object::new, live::set);
        var replacement = new Object();
        var result = TransferSettlement.move(80, Integer::longValue, Integer::equals, n -> n,
                n -> slot.invoke(true, () -> { live.set(replacement); return n; }, 0),
                n -> fail("ambiguous delivery"), (n, limit) -> limit.intValue());
        assertEquals(TransferSettlement.Stage.DELIVERY_UNKNOWN, result.pending().stage());
        assertEquals(80, result.quotaCharge());
        assertSame(replacement, live.get());
    }

    @Test void ownContainerChangesAreTrackedEvenAcrossHandlerExceptions() {
        var live = new AtomicReference<>(new Object());
        var initial = live.get();
        var result = new AtomicReference<>(new Object());
        var slot = new FluidTransfer.BufferSlot<>(initial, live::get, result::get, live::set);
        assertEquals(1, slot.invoke(false, () -> 1, 0));
        assertSame(initial, live.get());
        assertEquals(1, slot.invoke(true, () -> 1, 0));
        assertSame(result.get(), live.get());
        result.set(initial);
        assertThrows(IllegalArgumentException.class, () -> slot.invoke(true, () -> {
            throw new IllegalArgumentException();
        }, 0));
        assertSame(initial, live.get());
    }
}
