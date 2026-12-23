package io.github.xieshzai233.routerlogistics.module.player;

import com.mojang.serialization.Codec;
import io.github.xieshzai233.routerlogistics.RouterLogistics;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PlayerPowerSettings {
    public static final int HOTBAR = 1, EQUIPMENT = 2, BACKPACK = 4, CURIOS = 8;
    public static final int DEFAULT = HOTBAR | EQUIPMENT | BACKPACK | CURIOS;

    private static final class Registration {
        private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(
                Registries.DATA_COMPONENT_TYPE, RouterLogistics.ID);
        private static final java.util.function.Supplier<DataComponentType<Integer>> SECTIONS =
                COMPONENTS.registerComponentType("player_power_sections", b -> b
                        .persistent(Codec.intRange(0, DEFAULT)).networkSynchronized(ByteBufCodecs.VAR_INT));
    }

    private PlayerPowerSettings() {}

    public static void register(IEventBus bus) { RouterLogistics.registerWithLegacyAliases(Registration.COMPONENTS, bus); }
    public static boolean hasCurios() { return ModList.get().isLoaded("curios"); }
    public static int read(ItemStack stack) { return stack.getOrDefault(Registration.SECTIONS.get(), DEFAULT) & DEFAULT; }
    // Retain saved Curios preferences across modpack changes, but only schedule available sections.
    public static int active(ItemStack stack) { return active(read(stack), hasCurios()); }
    static int active(int saved, boolean curios) { return saved & (curios ? DEFAULT : HOTBAR | EQUIPMENT | BACKPACK); }

    public static void set(ItemStack stack, int section, boolean enabled) {
        stack.set(Registration.SECTIONS.get(), updated(read(stack), section, enabled));
    }
    static int updated(int current, int section, boolean enabled) {
        return enabled ? current | section : current & ~section;
    }
}
