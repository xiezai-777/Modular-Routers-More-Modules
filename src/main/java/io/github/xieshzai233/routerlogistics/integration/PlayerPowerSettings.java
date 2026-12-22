package io.github.xieshzai233.routerlogistics.integration;

import com.mojang.serialization.Codec;
import io.github.xieshzai233.routerlogistics.RouterLogistics;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.DeferredRegister;

public final class PlayerPowerSettings {
    public static final int HOTBAR = 1, EQUIPMENT = 2, BACKPACK = 4, CURIOS = 8;
    public static final int DEFAULT = HOTBAR | EQUIPMENT | BACKPACK | CURIOS;

    private static final String KEY = "mrmm_sections";
    public static boolean hasCurios() { return ModList.get().isLoaded("curios"); }
    public static int read(ItemStack stack) { return (stack.hasTag() && stack.getTag().contains(KEY) ? stack.getTag().getInt(KEY) : DEFAULT) & DEFAULT; }
    // Retain saved Curios preferences across modpack changes, but only schedule available sections.
    static int active(ItemStack stack) { return active(read(stack), hasCurios()); }
    static int active(int saved, boolean curios) { return saved & (curios ? DEFAULT : HOTBAR | EQUIPMENT | BACKPACK); }

    public static void set(ItemStack stack, int section, boolean enabled) {
        stack.getOrCreateTag().putInt(KEY, updated(read(stack), section, enabled));
    }
    static int updated(int current, int section, boolean enabled) {
        return enabled ? current | section : current & ~section;
    }
}
