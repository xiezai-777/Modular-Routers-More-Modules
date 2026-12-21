package io.github.xieshzai233.routerlogistics.integration;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RouterFeaturesTest {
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

    @Test void missingCuriosDoesNotKeepAnOtherwiseDisabledChargerRunning() {
        int saved = PlayerPowerSettings.CURIOS;
        assertEquals(0, PlayerPowerSettings.active(saved, false));
        assertEquals(saved, PlayerPowerSettings.active(saved, true));
        assertEquals(PlayerPowerSettings.EQUIPMENT,
                PlayerPowerSettings.active(saved | PlayerPowerSettings.EQUIPMENT, false));
        assertEquals(0, PlayerPowerSettings.active(0, true));
    }

    @Test void staleAugmentViewCannotUndoAnotherEditorsChange() {
        var shown = List.of(0, 2, 0, 0);
        assertTrue(ModuleEditTarget.matchesSlots(List.of(0, 2), 4, shown::get, 0, Integer::equals));
        assertFalse(ModuleEditTarget.matchesSlots(List.of(), 4, shown::get, 0, Integer::equals));
        assertFalse(ModuleEditTarget.matchesSlots(List.of(0, 1), 4, shown::get, 0, Integer::equals));
        assertFalse(ModuleEditTarget.matchesSlots(List.of(2), 4, shown::get, 0, Integer::equals));
        assertFalse(ModuleEditTarget.matchesSlots(List.of(0, 2, 0, 0, 1), 4, shown::get, 0, Integer::equals));
    }

    @Test void canceledDropCannotBeClearedOrCopiedOver() {
        var state = new CompoundTag();
        state.put("drop_return", new CompoundTag());
        assertTrue(ModuleDataPolicy.hasProtectedState(state));
    }
}
