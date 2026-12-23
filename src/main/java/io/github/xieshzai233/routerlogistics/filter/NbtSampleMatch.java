package io.github.xieshzai233.routerlogistics.filter;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import java.util.Objects;

/** Compare item tags only. Lists and arrays are atomic, compounds contribute individual leaves. */
public record NbtSampleMatch(Mode mode, boolean durability, boolean nbt) {
    public enum Mode { ALL, ANY, STRICT }
    public static final NbtSampleMatch DEFAULT = new NbtSampleMatch(Mode.ALL, false, true);

    public static NbtSampleMatch read(CompoundTag data) {
        int index = data.getInt("nbt_mode");
        var mode = index >= 0 && index < Mode.values().length ? Mode.values()[index] : Mode.ALL;
        return new NbtSampleMatch(mode, data.getBoolean("match_durability"),
                !data.contains("match_nbt") || data.getBoolean("match_nbt"));
    }

    public void write(CompoundTag data) {
        data.putInt("nbt_mode", mode.ordinal());
        data.putBoolean("match_durability", durability);
        data.putBoolean("match_nbt", nbt);
    }

    public boolean typeOnly(CompoundTag sample) {
        return !nbt || mode != Mode.STRICT && count(sample) == 0;
    }

    private static int count(CompoundTag tag) {
        return tag == null ? 0 : tag.size() - (tag.contains("Damage") ? 1 : 0);
    }

    public boolean matches(Object sampleItem, int damage, CompoundTag sample,
                           Object targetItem, int actualDamage, CompoundTag target) {
        if (sampleItem == null || sampleItem != targetItem || durability && damage != actualDamage) return false;
        if (typeOnly(sample)) return true;
        if (mode == Mode.STRICT && count(sample) != count(target)) return false;
        if (count(sample) == 0) return true;
        return compare(sample, target, 0);
    }

    private boolean compare(CompoundTag sample, CompoundTag target, int depth) {
        if (target == null || depth > 32) return false;
        boolean any = mode == Mode.ANY;
        for (String key : sample.getAllKeys()) {
            if (depth == 0 && key.equals("Damage")) continue;
            Tag a = sample.get(key), b = target.get(key);
            boolean same = mode != Mode.STRICT && a instanceof CompoundTag child && !child.isEmpty()
                    ? b instanceof CompoundTag other && compare(child, other, depth + 1)
                    : Objects.equals(a, b);
            if (same == any) return any;
        }
        return !any;
    }
}
