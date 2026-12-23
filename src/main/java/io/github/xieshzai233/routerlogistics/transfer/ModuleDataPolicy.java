package io.github.xieshzai233.routerlogistics.transfer;

import io.github.xieshzai233.routerlogistics.integration.ChemicalCursor;
import io.github.xieshzai233.routerlogistics.integration.ChemicalModuleOptions;

import io.github.xieshzai233.routerlogistics.module.fluid.FluidRemainder;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** Central policy for operations that replace a module stack with a newly constructed stack. */
public final class ModuleDataPolicy {
    private ModuleDataPolicy() {}

    // Mekanism 10.4 writes only occupied tank and inventory slots to these lists.
    // Check stored data even if a chemical can no longer be resolved in the registry.
    public static boolean emptyMekStorage(CompoundTag root) {
        if (!root.contains("mekData")) return true;
        if (!(root.get("mekData") instanceof CompoundTag data)) return false;
        for (String key : java.util.List.of("GasTanks", "InfusionTanks", "PigmentTanks", "SlurryTanks", "Items")) {
            if (data.contains(key) && (!(data.get(key) instanceof net.minecraft.nbt.ListTag list) || !list.isEmpty()))
                return false;
        }
        return true;
    }

    public static boolean resetAllowed(ItemStack stack) {
        if (!(stack.getItem() instanceof TransferModule)) return true;
        var root = SettingsStore.root(stack);
        for (String key : new String[]{SettingsStore.STATE, "routerlogistics_chemical_state"}) {
            if (root.contains(key) && !root.contains(key, net.minecraft.nbt.Tag.TAG_COMPOUND)) return false;
            var state = root.getCompound(key);
            if (hasProtectedState(state)) return false;
        }
        return true;
    }

    /** Tier conversion is permitted only from a pristine stack; never discard targets, filters, augments, or journals. */
    public static boolean pristineForTierConversion(ItemStack stack) {
        if (!(stack.getItem() instanceof ChemicalModuleOptions) || stack.getCount() != 1) return false;
        var fresh = new ItemStack(stack.getItem());
        return ItemStack.isSameItemSameTags(stack, fresh);
    }

    public static boolean hasProtectedState(CompoundTag state) {
        if (!TransferJournal.validLists(state) || TransferJournal.hasRecords(state)) return true;
        if (state.contains(FluidRemainder.RETURN_ONLY) || state.contains(FluidRemainder.LEGACY)) return true;
        // Disposable runtime keys. Several are no longer written since 0.5.0 (fair_cursor, fairness_signature,
        // allocation_fairness, timing_cooldown*, revision, pending, remaining_ticks) but stay listed so stacks
        // saved by older versions can still be reset. Pause markers and any other unknown keys fail closed.
        for (String key : state.getAllKeys()) {
            if (!key.equals(TransferJournal.KEY) && !key.equals(TransferJournal.ARCHIVE)
                    && !key.equals("cursor") && !key.equals("fair_cursor") && !ChemicalCursor.isCursor(key)
                    && !key.equals("fairness_signature") && !key.equals("allocation_fairness") && !key.equals("timing_cooldown_until")
                    && !key.equals("timing_first_attempt") && !key.equals("timing_last_success") && !key.equals("timing_cooldown") && !key.equals("revision") && !key.equals("pending")
                    && !key.equals("remaining_ticks") && !key.startsWith("quarantine_")) return true;
        }
        return false;
    }
}
