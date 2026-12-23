package io.github.xieshzai233.routerlogistics.diagnostics;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class TransferPulseTest {
    @Test void repeatedTransfersLeaveAVisibleGapAndDoNotSuppressOtherTargets() {
        var activity = new RouterActivity();
        assertTrue(TransferPulse.DURATION > 0 && TransferPulse.DURATION + 1 < TransferPulse.INTERVAL);
        assertTrue(activity.shouldPulse(123, 0));
        assertFalse(activity.shouldPulse(123, 0));
        assertTrue(activity.shouldPulse(456, 0));
        for (int tick = 1; tick < TransferPulse.INTERVAL; tick++) {
            assertFalse(activity.shouldPulse(123, tick));
        }
        assertTrue(activity.shouldPulse(123, TransferPulse.INTERVAL));
        assertTrue(activity.shouldPulse(456, TransferPulse.INTERVAL));
    }

    @Test void separateRoutersAndClockRollbackCanPulseImmediately() {
        var first = new RouterActivity();
        assertTrue(first.shouldPulse(1, 100));
        assertTrue(new RouterActivity().shouldPulse(1, 100));
        assertTrue(first.shouldPulse(1, 10));
        assertFalse(first.shouldPulse(1, 11));
    }

    @Test void outOfRangeEndpointsMustNotBeClampedToAnUnrelatedBlock() {
        assertTrue(TransferPulse.fits(-128, 127, 0));
        assertTrue(TransferPulse.fits(127, 0, -128));
        for (int delta : new int[] {-129, 128, 1000, -1000}) {
            assertFalse(TransferPulse.fits(delta, 0, 0));
            assertFalse(TransferPulse.fits(0, delta, 0));
            assertFalse(TransferPulse.fits(0, 0, delta));
        }
    }
}
