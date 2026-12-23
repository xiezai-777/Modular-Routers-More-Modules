package io.github.xieshzai233.routerlogistics.filter;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.xieshzai233.routerlogistics.RouterLogistics;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import me.desht.modularrouters.core.ModDataComponents;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Sophisticated-Storage-style exact sample matching: the filter holds a ghost copy of a real item and
 * compares item identity, optionally durability, and optionally components (with AND/OR semantics).
 * The sample stack itself lives in its own component so no SNBT size limit applies.
 */
public record ComponentSampleMatch(boolean matchDurability, boolean matchComponents, NbtMode nbtMode) {
    public enum NbtMode implements StringRepresentable {
        /** Every compared component of the sample must be present and equal on the target. */
        ALL,
        /** At least one compared component of the sample must be present and equal on the target. */
        ANY,
        /** Effective components, including defaults, must agree in both directions. */
        STRICT;

        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public static final ComponentSampleMatch DEFAULT = new ComponentSampleMatch(false, true, NbtMode.ALL);

    static final Codec<ComponentSampleMatch> CODEC = RecordCodecBuilder.create(b -> b.group(
            Codec.BOOL.optionalFieldOf("match_durability", false).forGetter(ComponentSampleMatch::matchDurability),
            Codec.BOOL.optionalFieldOf("match_components", true).forGetter(ComponentSampleMatch::matchComponents),
            StringRepresentable.fromEnum(NbtMode::values).optionalFieldOf("nbt_mode", NbtMode.ALL).forGetter(ComponentSampleMatch::nbtMode)
    ).apply(b, ComponentSampleMatch::new));

    static final StreamCodec<RegistryFriendlyByteBuf, ComponentSampleMatch> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, ComponentSampleMatch::matchDurability,
            ByteBufCodecs.BOOL, ComponentSampleMatch::matchComponents,
            ByteBufCodecs.VAR_INT.map(ComponentSampleMatch::decodeMode, NbtMode::ordinal), ComponentSampleMatch::nbtMode, ComponentSampleMatch::new);

    static NbtMode decodeMode(int index) {
        var modes = NbtMode.values();
        if (index < 0 || index >= modes.length) throw new io.netty.handler.codec.DecoderException("Invalid sample mode " + index);
        return modes[index];
    }

    public boolean typeOnly(ItemStack sample) {
        return !matchComponents || nbtMode != NbtMode.STRICT
                && sample.getComponentsPatch().entrySet().stream().allMatch(e -> e.getKey() == DataComponents.DAMAGE);
    }

    /** Held separately so the comparison rules load without the registry events used during mod loading. */
    private static final class Registration {
        private static final DeferredRegister.DataComponents TYPES = DeferredRegister.createDataComponents(
                Registries.DATA_COMPONENT_TYPE, RouterLogistics.ID);
        private static final java.util.function.Supplier<DataComponentType<ComponentSampleMatch>> SETTINGS =
                TYPES.registerComponentType("component_sample_match",
                        b -> b.persistent(CODEC).networkSynchronized(STREAM_CODEC));
        private static final java.util.function.Supplier<DataComponentType<ItemStack>> SAMPLE =
                TYPES.registerComponentType("component_sample",
                        b -> b.persistent(ItemStack.CODEC).networkSynchronized(ItemStack.STREAM_CODEC));
    }

    public static void register(IEventBus bus) { RouterLogistics.registerWithLegacyAliases(Registration.TYPES, bus); }

    public static ItemStack sample(ItemStack filter) {
        return filter.getOrDefault(Registration.SAMPLE.get(), ItemStack.EMPTY);
    }

    /** The sample component codec rejects empty stacks, so clearing removes the component instead. */
    static void storeSample(ItemStack filter, ItemStack sample) {
        if (sample == null || sample.isEmpty()) clearSample(filter);
        else filter.set(Registration.SAMPLE.get(), sample.copyWithCount(1));
    }

    static void clearSample(ItemStack filter) { filter.remove(Registration.SAMPLE.get()); }

    public static ComponentSampleMatch read(ItemStack filter) {
        return filter.getOrDefault(Registration.SETTINGS.get(), DEFAULT);
    }

    static void write(ItemStack filter, ComponentSampleMatch match) { filter.set(Registration.SETTINGS.get(), match); }

    static boolean hasSample(ItemStack filter) { return !sample(filter).isEmpty(); }

    /**
     * Rejects samples that would keep growing (a filter holding a sample, or anything that cannot travel in a
     * container). Nesting filters would otherwise copy the whole stack again on every save.
     */
    static boolean acceptableSample(ItemStack sample) {
        if (sample == null || sample.isEmpty()) return true;
        if (!safeTree(sample, 0)) return false;
        return sample.getItem().canFitInsideContainerItems();
    }

    // Server-side inventory samples can themselves contain a filter, including one in another router.
    private static boolean safeTree(ItemStack stack, int depth) {
        if (depth > 8 || stack.getItem() instanceof ComponentFilter || hasSample(stack)) return false;
        for (var key : java.util.List.of(ModDataComponents.FILTER.get(), ModDataComponents.SAVED_MODULES.get(),
                DataComponents.CONTAINER)) {
            var contents = stack.get(key);
            if (contents != null && !contents.nonEmptyStream().allMatch(child -> safeTree(child, depth + 1))) return false;
        }
        var bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null) for (var child : bundle.items()) if (!safeTree(child, depth + 1)) return false;
        return true;
    }

    /**
     * Read-only view of the fields the comparison needs. The key type is generic so unit tests can use plain
     * strings instead of component types (which cannot be built without the game's registries).
     */
    interface SampleAccess<S, K> {
        boolean sameItem(S sample, S target);
        int damage(S stack);
        Set<K> patchedKeys(S stack);
        Set<K> effectiveKeys(S stack);
        Object component(S stack, K type);
    }

    private static final class Stacks implements SampleAccess<ItemStack, DataComponentType<?>> {
        @Override public boolean sameItem(ItemStack sample, ItemStack target) { return target.is(sample.getItem()); }
        @Override public int damage(ItemStack stack) { return stack.getDamageValue(); }
        @Override public Set<DataComponentType<?>> patchedKeys(ItemStack stack) {
            Set<DataComponentType<?>> keys = new java.util.LinkedHashSet<>();
            for (var entry : stack.getComponentsPatch().entrySet()) keys.add(entry.getKey());
            return keys;
        }
        @Override public Set<DataComponentType<?>> effectiveKeys(ItemStack stack) {
            return stack.getComponents().keySet();
        }
        @Override public Object component(ItemStack stack, DataComponentType<?> type) { return stack.get(type); }
    }

    private static final Stacks STACKS = new Stacks();

    /** Compile once per filter. Damage is a separate constraint and never a vote in ANY mode. */
    static <S, K> Predicate<S> compileCore(SampleAccess<S, K> access, S sample, boolean matchDurability,
                                           boolean matchComponents, NbtMode mode, K damageKey) {
        int damage = matchDurability ? access.damage(sample) : 0;
        boolean strict = matchComponents && mode == NbtMode.STRICT;
        var keys = matchComponents
                ? (strict ? access.effectiveKeys(sample) : access.patchedKeys(sample)).stream().filter(key -> !Objects.equals(key, damageKey)).toList()
                : java.util.List.<K>of();
        return target -> {
            if (!access.sameItem(sample, target)) return false;
            if (matchDurability && damage != access.damage(target)) return false;
            if (strict) {
                var actual = access.effectiveKeys(target);
                if (actual.size() - (actual.contains(damageKey) ? 1 : 0) != keys.size()) return false;
            }
            for (int i = 0; i < keys.size(); i++) {
                K key = keys.get(i);
                boolean equal = Objects.equals(access.component(sample, key), access.component(target, key));
                if (mode == NbtMode.ANY && equal) return true;
                if (mode != NbtMode.ANY && !equal) return false;
            }
            return mode != NbtMode.ANY || keys.isEmpty();
        };
    }

    Predicate<ItemStack> compile(ItemStack filter) {
        var sample = sample(filter).copy();
        if (sample.isEmpty()) return stack -> false;
        return compileCore(STACKS, sample, matchDurability, matchComponents, nbtMode, DataComponents.DAMAGE);
    }

    public boolean matches(ItemStack stack, ItemStack filter) {
        return !stack.isEmpty() && compile(filter).test(stack);
    }
}
