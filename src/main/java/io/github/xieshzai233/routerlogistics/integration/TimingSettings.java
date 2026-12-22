package io.github.xieshzai233.routerlogistics.integration;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.xieshzai233.routerlogistics.RouterLogistics;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;

/** Timings are stored on the host, separate from both stock controls and transfer bookkeeping. */
public record TimingSettings(int delay, int cooldown) {
    public static final int MAX_TICKS = 1_000_000;
    public static final int DEFAULT_COOLDOWN = 20;
    public static final TimingSettings DEFAULT = new TimingSettings(0, DEFAULT_COOLDOWN);

    public static final Codec<TimingSettings> CODEC = RecordCodecBuilder.create(builder -> builder.group(
            Codec.intRange(0, MAX_TICKS).optionalFieldOf("delay", 0).forGetter(TimingSettings::delay),
            Codec.intRange(0, MAX_TICKS).optionalFieldOf("cooldown", DEFAULT_COOLDOWN).forGetter(TimingSettings::cooldown)
    ).apply(builder, TimingSettings::new));
    public TimingSettings {
        delay = net.minecraft.util.Mth.clamp(delay, 0, MAX_TICKS);
        cooldown = net.minecraft.util.Mth.clamp(cooldown, 0, MAX_TICKS);
    }

    public static TimingSettings read(ItemStack stack) {
        var config = SettingsStore.config(stack);
        return new TimingSettings(config.getInt("delay"), config.contains("cooldown") ? config.getInt("cooldown") : DEFAULT_COOLDOWN);
    }

    static void save(ItemStack stack, TimingSettings settings) {
        var config = stack.getOrCreateTagElement("routerlogistics_config");
        config.putInt("delay", settings.delay);
        config.putInt("cooldown", settings.cooldown);
    }
}
