package io.github.xieshzai233.routerlogistics.integration;

import java.util.*;
import me.desht.modularrouters.item.augment.FilterRoundRobinAugment;
import me.desht.modularrouters.item.augment.RedstoneAugment;
import me.desht.modularrouters.item.augment.RegulatorAugment;
import me.desht.modularrouters.item.augment.StackAugment;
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

    @Test void targetedModulesAcceptOnlyStockSettingsTheyUse() {
        for (var module : List.<Class<? extends TargetedItem>>of(
                ChemicalModule.class, LogisticsModule.class, SourceModule.class, FluidModule3.class)) {
            assertEquals(module == FluidModule3.class, AirSlots.allowedTargeted(module, RegulatorAugment.class));
            assertEquals(module == ChemicalModule.class, AirSlots.allowedTargeted(module, StackAugment.class));
            assertFalse(AirSlots.allowedTargeted(module, FilterRoundRobinAugment.class));
            assertTrue(AirSlots.allowedTargeted(module, RedstoneAugment.class));
        }
    }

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

    @Test void closingAnUnmodifiedFluidScreenDoesNotUndoOtherViewersEdits() {
        var original = new CompoundTag();
        original.putByte("FluidDir", (byte) 0);
        original.putInt("MaxTransfer", 1000);
        var server = original.copy();
        server.putByte("FluidDir", (byte) 1);
        assertTrue(FluidSettings.changes(original, original.copy()).isEmpty());
        var edited = original.copy();
        edited.putInt("MaxTransfer", 500);
        server.merge(FluidSettings.changes(original, edited));
        assertEquals(1, server.getByte("FluidDir"));
        assertEquals(500, server.getInt("MaxTransfer"));
        edited.putBoolean("RegulateAbsolute", true);
        edited.putInt("RegulatorAmount", 3000);
        var next = edited.copy();
        next.putInt("RegulatorAmount", 4000);
        var threshold = FluidSettings.changes(edited, next);
        assertTrue(threshold.getBoolean("RegulateAbsolute"));
        assertEquals(4000, threshold.getInt("RegulatorAmount"));
        assertEquals(2, threshold.getAllKeys().size());
    }

    @Test void alternatingChemicalInputsDoNotResetEachOthersTankOrder() {
        var state = new CompoundTag();
        int[] choices = new int[8];
        for (int run = 0; run < choices.length; run++) {
            String key = ChemicalCursor.key(run % 2);
            int slot = io.github.xieshzai233.routerlogistics.logic.Allocation.cyclicIndex(state.getInt(key), 0, 2);
            choices[run] = slot;
            state.putInt(key, slot + 1);
        }
        assertArrayEquals(new int[]{0, 0, 1, 1, 0, 0, 1, 1}, choices);
        assertEquals("chemical_slot_cursor", ChemicalCursor.key(-1));
        assertFalse(ModuleDataPolicy.hasProtectedState(state));
        state.putInt("chemical_input_cursor_8", 1);
        assertTrue(ModuleDataPolicy.hasProtectedState(state));
    }

    @Test void canceledDropCannotBeClearedOrCopiedOver() {
        var state = new CompoundTag();
        state.put("drop_return", new CompoundTag());
        assertTrue(ModuleDataPolicy.hasProtectedState(state));
    }
}
