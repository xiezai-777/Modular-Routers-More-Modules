package io.github.xieshzai233.routerlogistics.module.world;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class DropTest {
    @Test void discardedCustomDropsBelongToForgeOnlyOnce() {
        assertFalse(PositionModules.shouldRefundDrop(true, false, false));
        assertFalse(PositionModules.shouldRefundDrop(true, true, false));
        assertFalse(PositionModules.shouldRefundDrop(false, true, true));
        assertTrue(PositionModules.shouldRefundDrop(false, true, false));
        assertTrue(PositionModules.shouldRefundDrop(false, false, false));
    }

    @Test void lightExecutionAndMaintenanceShareOnePaymentPerTick() {
        var payment = new LightBudget.Tick();
        assertTrue(payment.begin(20));
        assertFalse(payment.begin(20));
        assertTrue(payment.begin(21));
        assertFalse(payment.begin(21));
        assertTrue(payment.begin(10));
    }
}
