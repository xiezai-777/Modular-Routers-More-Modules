package io.github.xieshzai233.routerlogistics.copier;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class SurplusTest {
    @Test void surplusOfRelocatedUpgradeGoesBackToInventoryDuringPartialPaste() {
        var speed = new Object();
        var installed = new Object[14];
        installed[9] = speed;
        assertTrue(CopierOrder.upgradeAllocated(speed, 9, 14, i -> installed[i]));
        assertFalse(CopierOrder.upgradeAllocated(new Object(), 9, 14, i -> installed[i]));
        installed[9] = null;
        installed[13] = speed;
        assertTrue(CopierOrder.upgradeAllocated(speed, 9, 14, i -> installed[i]));
    }
}
