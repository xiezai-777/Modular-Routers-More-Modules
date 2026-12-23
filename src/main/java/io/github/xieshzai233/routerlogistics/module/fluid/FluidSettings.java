package io.github.xieshzai233.routerlogistics.module.fluid;

import net.minecraft.nbt.CompoundTag;

/** Compare two snapshots of the native fluid GUI, including its implicit defaults. */
public final class FluidSettings {
    private FluidSettings() {}

    public static CompoundTag changes(CompoundTag previous, CompoundTag current) {
        var changes = new CompoundTag();
        for (var key : current.getAllKeys()) {
            var value = current.get(key);
            if (value != null && !value.equals(previous.get(key))) changes.put(key, value.copy());
        }
        // Unit and amount describe a single threshold. A concurrent unit switch
        // must never reinterpret a percentage as millibuckets or vice versa.
        if (changes.contains("RegulateAbsolute") || changes.contains("RegulatorAmount")) {
            changes.putBoolean("RegulateAbsolute", current.getBoolean("RegulateAbsolute"));
            changes.putInt("RegulatorAmount", current.getInt("RegulatorAmount"));
        }
        return changes;
    }
}
