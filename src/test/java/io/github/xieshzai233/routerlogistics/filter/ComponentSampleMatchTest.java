package io.github.xieshzai233.routerlogistics.filter;

import static io.github.xieshzai233.routerlogistics.filter.ComponentSampleMatch.NbtMode.ALL;
import static io.github.xieshzai233.routerlogistics.filter.ComponentSampleMatch.NbtMode.ANY;
import static io.github.xieshzai233.routerlogistics.filter.ComponentSampleMatch.NbtMode.STRICT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Exercises the exact-sample comparison rules without booting NeoForge, the item registry or component types:
 * the comparison key is just a name, which is all the rules need.
 */
class ComponentSampleMatchTest {
    private static final String DAMAGE = "minecraft:damage", NAME = "minecraft:custom_name", ENCHANT = "minecraft:enchantments";

    private record Item(String id, int damage, Map<String, Object> patched) {
        Item(String id) { this(id, 0, Map.of()); }

        Item with(String key, Object value) {
            Map<String, Object> copy = new LinkedHashMap<>(patched);
            copy.put(key, value);
            return new Item(id, damage, copy);
        }

        Item worn(int newDamage) { return new Item(id, newDamage, patched).with(DAMAGE, newDamage); }
    }

    private static final ComponentSampleMatch.SampleAccess<Item, String> ACCESS =
            new ComponentSampleMatch.SampleAccess<Item, String>() {
                @Override public boolean sameItem(Item sample, Item target) { return sample.id().equals(target.id()); }
                @Override public int damage(Item item) { return item.damage(); }
                @Override public Set<String> patchedKeys(Item item) { return item.patched().keySet(); }
                @Override public Set<String> effectiveKeys(Item item) {
                    var keys = new java.util.HashSet<>(item.patched().keySet());
                    keys.add("default");
                    keys.removeIf(k -> component(item, k) == null);
                    return keys;
                }
                @Override public Object component(Item item, String key) {
                    return item.patched().getOrDefault(key, key.equals("default") ? 1 : null);
                }
            };

    private static boolean match(Item sample, Item target, boolean durability, boolean components,
                                 ComponentSampleMatch.NbtMode mode) {
        return ComponentSampleMatch.compileCore(ACCESS, sample, durability, components, mode, DAMAGE).test(target);
    }

    @Test void differentItemsNeverMatch() {
        var sample = new Item("minecraft:stick");
        var stone = new Item("minecraft:stone");
        assertFalse(match(sample, stone, false, true, ALL));
        assertFalse(match(sample, stone, false, false, ALL));
    }

    @Test void componentMatchingOffComparesOnlyTheItem() {
        var sample = new Item("minecraft:sword").with(NAME, "Sharp").with(ENCHANT, "sharpness");
        var target = new Item("minecraft:sword").with(NAME, "Dull").worn(3);
        assertTrue(match(sample, target, false, false, ALL));
        assertTrue(match(sample, target, false, false, ANY));
    }

    @Test void durabilityOnlyIgnoresOtherComponents() {
        var sample = new Item("minecraft:sword").with(NAME, "Sharp").worn(2);
        var sameWear = new Item("minecraft:sword").with(NAME, "Other").worn(2);
        var otherWear = new Item("minecraft:sword").with(NAME, "Sharp").worn(5);
        assertTrue(match(sample, sameWear, true, false, ALL));
        assertFalse(match(sample, otherWear, true, false, ALL));
    }

    /** Regression: with durability matching off, a different damage value must not break component matching. */
    @Test void damageDoesNotDecideWhenDurabilityMatchingIsOff() {
        var sample = new Item("minecraft:sword").with(ENCHANT, "sharpness").worn(1);
        var worn = new Item("minecraft:sword").with(ENCHANT, "sharpness").worn(9);
        assertTrue(match(sample, worn, false, true, ALL));
        assertTrue(match(sample, worn, false, true, ANY));
    }

    /** The mirrored case: equal damage alone must not satisfy the OR mode. */
    @Test void anyModeDoesNotMatchOnDamageAlone() {
        var sample = new Item("minecraft:sword").with(ENCHANT, "sharpness").worn(4);
        var onlySameWear = new Item("minecraft:sword").with(ENCHANT, "smite").worn(4);
        assertFalse(match(sample, onlySameWear, false, true, ANY));
    }

    @Test void matchingDamageCannotBypassOtherComponentsInAnyMode() {
        var sample = new Item("sword").with(ENCHANT, "sharpness").worn(4);
        var compiled = ComponentSampleMatch.compileCore(ACCESS, sample, true, true, ANY, DAMAGE);
        assertFalse(compiled.test(new Item("sword").with(ENCHANT, "smite").worn(4)));
        assertTrue(compiled.test(sample));
        assertFalse(compiled.test(sample.worn(5)));
    }

    @Test void damageOnlyPatchLeavesNoComponentConstraint() {
        var sample = new Item("sword").worn(4);
        assertTrue(match(sample, sample.worn(5), false, true, ANY));
        assertTrue(match(sample, sample, true, true, ANY));
        assertFalse(match(sample, sample.worn(5), true, true, ANY));
    }

    @Test void allModeRequiresEveryComponent() {
        var sample = new Item("minecraft:book").with(NAME, "Tome").with(ENCHANT, "mending");
        assertTrue(match(sample, new Item("minecraft:book").with(NAME, "Tome").with(ENCHANT, "mending"),
                false, true, ALL));
        assertFalse(match(sample, new Item("minecraft:book").with(NAME, "Tome").with(ENCHANT, "unbreaking"),
                false, true, ALL));
        assertFalse(match(sample, new Item("minecraft:book").with(NAME, "Tome"), false, true, ALL));
    }

    @Test void anyModeNeedsOneMatch() {
        var sample = new Item("minecraft:book").with(NAME, "Tome").with(ENCHANT, "mending");
        assertTrue(match(sample, new Item("minecraft:book").with(NAME, "Other").with(ENCHANT, "mending"),
                false, true, ANY));
        assertFalse(match(sample, new Item("minecraft:book").with(NAME, "Other").with(ENCHANT, "other"),
                false, true, ANY));
    }

    @Test void sampleWithoutComponentsAcceptsBothModes() {
        var sample = new Item("minecraft:stick");
        var target = new Item("minecraft:stick").with(NAME, "Named");
        assertTrue(match(sample, target, false, true, ALL));
        assertTrue(match(sample, target, false, true, ANY));
    }

    @Test void durabilityAloneStillAppliesInEitherMode() {
        var sample = new Item("minecraft:pickaxe").worn(7);
        assertTrue(match(sample, new Item("minecraft:pickaxe").worn(7), true, true, ALL));
        assertFalse(match(sample, new Item("minecraft:pickaxe").worn(8), true, true, ANY));
    }

    @Test void swordTruthTable() {
        var plain = new Item("sword");
        var a = plain.with(NAME, "A");
        var ab = a.with(ENCHANT, "B");
        var c = plain.with("lore", "C");
        var other = new Item("axe").with(NAME, "A").with(ENCHANT, "B");
        check(ab, ab, true, true, true);
        check(ab, a, true, false, false);
        check(ab, ab.with("lore", "C"), true, true, false);
        check(ab, c, false, false, false);
        check(plain, plain.with(ENCHANT, "B"), true, true, false);
        check(ab, other, false, false, false);
        check(a, a.with(NAME, "Z"), false, false, false);
        check(plain, plain.with("default", 1), true, true, true);
        var removed = plain.with("default", null);
        check(removed, plain, false, false, false);
        check(removed, removed, true, true, true);
        check(plain, removed, true, true, false);
        assertTrue(match(ab, ab.worn(7), false, true, STRICT));
        assertFalse(match(ab, ab.worn(7), true, true, STRICT));
        assertTrue(match(ab, c, false, false, STRICT));
    }

    private static void check(Item sample, Item target, boolean any, boolean all, boolean strict) {
        assertEquals(any, match(sample, target, false, true, ANY));
        assertEquals(all, match(sample, target, false, true, ALL));
        assertEquals(strict, match(sample, target, false, true, STRICT));
    }

    @Test void oldSettingsStayLooseAndCorruptModesAreRejected() {
        var codec = ComponentSampleMatch.CODEC;
        var ops = com.mojang.serialization.JsonOps.INSTANCE;
        var old = new com.google.gson.JsonObject();
        assertEquals(ComponentSampleMatch.DEFAULT, codec.parse(ops, old).getOrThrow());
        old.addProperty("nbt_mode", "invalid");
        assertTrue(codec.parse(ops, old).isError());
        for (var mode : java.util.List.of(ALL, ANY, STRICT)) {
            var settings = new ComponentSampleMatch(true, true, mode);
            assertEquals(settings, codec.parse(ops, codec.encodeStart(ops, settings).getOrThrow()).getOrThrow());
        }
        assertEquals(ALL, ComponentSampleMatch.decodeMode(0));
        assertEquals(ANY, ComponentSampleMatch.decodeMode(1));
        assertEquals(STRICT, ComponentSampleMatch.decodeMode(2));
        assertThrows(io.netty.handler.codec.DecoderException.class, () -> ComponentSampleMatch.decodeMode(-1));
        assertThrows(io.netty.handler.codec.DecoderException.class, () -> ComponentSampleMatch.decodeMode(3));
    }
}
