package io.github.xieshzai233.routerlogistics.module.world;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class LightBudgetTest {
    @Test void overlappingLightKeepsHighestPaidBrightness() {
        var leases = new HashMap<Integer, Long>();
        leases.put(15, 100L);
        leases.put(6, 101L);
        var lit = new HashSet<>(leases.keySet());
        assertEquals(15, LightBudget.refresh(leases, 101, i -> i, lit::remove));
        assertEquals(leases.keySet(), lit);
        assertEquals(6, LightBudget.refresh(leases, 102, i -> i, lit::remove));
        assertEquals(leases.keySet(), lit);
        assertEquals(0, LightBudget.refresh(leases, 103, i -> i, lit::remove));
        assertEquals(leases.keySet(), lit);
        assertTrue(leases.isEmpty());
    }

    @Test void clockRollbackRevokesOnlyFutureLeasesAndClearsLitFlag() {
        var leases = new IdentityHashMap<String, Long>();
        leases.put("stale", 103L);
        leases.put("current", 101L);
        var cleared = new ArrayList<String>();
        assertEquals(9, LightBudget.refresh(leases, 101, owner -> 9, cleared::add));
        assertEquals(List.of("stale"), cleared);
        assertEquals(Set.of("current"), leases.keySet());
    }

    @Test void releasingOneOwnerDoesNotExtinguishOthers() {
        var leases = new HashMap<String, Long>();
        leases.put("A", 21L);
        leases.put("B", 21L);
        leases.remove("A");
        assertEquals(10, LightBudget.refresh(leases, 21, owner -> 10, owner -> fail()));
        assertEquals(16, LightBudget.POINTS);
        assertEquals(80, LightBudget.POINTS * LightBudget.COST);
    }
}
