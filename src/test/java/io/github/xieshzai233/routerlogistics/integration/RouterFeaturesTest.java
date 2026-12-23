package io.github.xieshzai233.routerlogistics.integration;

import io.github.xieshzai233.routerlogistics.transfer.ModuleDataPolicy;

import java.util.*;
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

    @Test void canceledDropCannotBeClearedOrCopiedOver() {
        var state = new CompoundTag();
        state.put("drop_return", new CompoundTag());
        assertTrue(ModuleDataPolicy.hasProtectedState(state));
    }
}
