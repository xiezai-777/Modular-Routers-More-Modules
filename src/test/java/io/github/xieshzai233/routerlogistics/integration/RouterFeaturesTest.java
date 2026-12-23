package io.github.xieshzai233.routerlogistics.integration;

import io.github.xieshzai233.routerlogistics.transfer.ChemicalCursor;

import io.github.xieshzai233.routerlogistics.compat.mekanism.ChemicalModule;
import io.github.xieshzai233.routerlogistics.transfer.ModuleDataPolicy;
import io.github.xieshzai233.routerlogistics.compat.ars.SourceModule;

import io.github.xieshzai233.routerlogistics.module.fluid.FluidModule3;
import io.github.xieshzai233.routerlogistics.module.fluid.FluidSettings;
import io.github.xieshzai233.routerlogistics.module.fluid.LogisticsModule;

import java.util.*;
import me.desht.modularrouters.item.augment.FilterRoundRobinAugment;
import me.desht.modularrouters.item.augment.RedstoneAugment;
import me.desht.modularrouters.item.augment.RegulatorAugment;
import me.desht.modularrouters.item.augment.StackAugment;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RouterFeaturesTest {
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
