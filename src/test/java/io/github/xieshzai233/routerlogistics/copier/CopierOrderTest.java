package io.github.xieshzai233.routerlogistics.copier;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class CopierOrderTest {
    @Test void copierScansEverySlotOnceBeforeTakingFromInventory() {
        for (int extras = 0; extras <= 72; extras++) {
            var order = new LinkedHashSet<Integer>();
            int size = 50 + extras;
            for (int i = 0; i < size; i++) {
                int index = CopierOrder.materialIndex(i, size);
                assertTrue(index >= 0 && index < size);
                assertTrue(order.add(index));
                if (i < 14) assertEquals(i, index);
                else if (i < 14 + extras) assertTrue(index >= 50);
                else assertEquals(i - extras, index);
            }
        }
    }
}
