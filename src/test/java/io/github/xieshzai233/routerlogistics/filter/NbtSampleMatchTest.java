package io.github.xieshzai233.routerlogistics.filter;

import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import org.junit.jupiter.api.Test;

class NbtSampleMatchTest {
    private final Object sword = new Object();
    private CompoundTag tag(String letters) {
        var data = new CompoundTag();
        var display = new CompoundTag();
        if (letters.contains("A")) display.putString("Name", "A");
        if (letters.contains("C")) {
            var lore = new ListTag();
            lore.add(StringTag.valueOf("C"));
            display.put("Lore", lore);
        }
        if (!display.isEmpty()) data.put("display", display);
        if (letters.contains("B")) {
            var enchants = new ListTag();
            var enchant = new CompoundTag();
            enchant.putString("id","minecraft:sharpness");
            enchant.putShort("lvl", (short) 2);
            enchants.add(enchant);
            data.put("Enchantments", enchants);
        }
        return data;
    }

    private void row(String sample, String target, boolean all, boolean any, boolean strict) {
        for (var mode : NbtSampleMatch.Mode.values()) {
            var rules = new NbtSampleMatch(mode, false, true);
            boolean expected = new boolean[]{all, any, strict}[mode.ordinal()];
            assertEquals(expected, rules.matches(sword, 2, tag(sample), sword, 9, tag(target)), mode.name());
            assertFalse(rules.matches(sword, 2, tag(sample), new Object(), 2, tag(sample)));
            assertFalse(rules.matches(null, 0, null, sword, 0, null));
        }
    }

    @Test void truthTable() {
        row("AB","AB",true,true,true);
        row("AB","A",false,true,false);
        row("AB","ABC",true,true,false);
        row("AB","C",false,false,false);
        row("","B",true,true,false);
        row("","",true,true,true);
    }

    @Test void durabilityNeverTriggersAnyAndStrictIgnoresOnlyRootDamage() {
        var sample = tag("A");
        sample.putInt("Damage", 4);
        var target = tag("A");
        var any = new NbtSampleMatch(NbtSampleMatch.Mode.ANY, true, true);
        assertFalse(any.matches(sword,4,sample,sword,3,target));
        assertTrue(new NbtSampleMatch(NbtSampleMatch.Mode.STRICT,false,true).matches(sword,4,sample,sword,0,target));
        target.getCompound("display").putString("Name","other");
        assertFalse(any.matches(sword,4,sample,sword,4,target));
        assertFalse(any.matches(sword,4,sample,sword,4,null));
        assertTrue(new NbtSampleMatch(NbtSampleMatch.Mode.ALL,true,false).matches(sword,4,sample,sword,4,null));
        sample.remove("display");
        assertTrue(any.typeOnly(sample));
    }

    @Test void oldMissingAndInvalidFieldsAndRoundTrip() {
        var data = new CompoundTag();
        assertEquals(NbtSampleMatch.DEFAULT,NbtSampleMatch.read(data));
        for (int invalid : new int[]{-1, 3, Integer.MAX_VALUE}) {
            data.putInt("nbt_mode",invalid);
            assertEquals(NbtSampleMatch.DEFAULT,NbtSampleMatch.read(data));
        }
        for (var mode : NbtSampleMatch.Mode.values()) {
            var rules = new NbtSampleMatch(mode,true,false);
            rules.write(data);
            assertEquals(rules,NbtSampleMatch.read(data.copy()));
        }
    }
}
