package io.github.xieshzai233.routerlogistics;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Exercise JVM descriptor linkage without registry initialization. This does not start a game. */
class OptionalLinkageTest {
    private static final String ROOT = "io.github.xieshzai233.routerlogistics.";
    private static final List<String> OPTIONAL = List.of("mekanism.", "me.desht.pneumaticcraft.",
            "com.hollingsworth.arsnouveau.", "top.theillusivec4.curios.", "snownee.jade.", "mezz.jei.");

    @Test void commonEntrypointsLinkWithoutOptionalModsOrMinecraftClient() throws Exception {
        var classes = RouterLogistics.class.getProtectionDomain().getCodeSource().getLocation();
        try (var loader = new URLClassLoader(new URL[]{classes}, getClass().getClassLoader()) {
            @Override protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (name.startsWith("net.minecraft.client.") || OPTIONAL.stream().anyMatch(name::startsWith))
                    throw new ClassNotFoundException(name);
                if (!name.startsWith(ROOT)) return super.loadClass(name, resolve);
                var type = findLoadedClass(name);
                if (type == null) type = findClass(name);
                if (resolve) resolveClass(type);
                return type;
            }
        }) {
            for (var name : List.of("RouterLogistics", "ServerPolicy", "integration.Options",
                    "integration.AirSlots", "integration.RouterLogisticsRecipeTypes", "integration.ModuleEditTarget",
                    "filter.ComponentFilterMenu", "filter.ComponentFilterEdit", "filter.ComponentSampleMatch",
                    "module.fluid.FluidModule3", "module.fluid.LogisticsModule", "module.player.PlayerPowerLogic",
                    "module.player.PlayerPowerEdit", "module.world.ManagedLight", "upgrade.TimingEdit",
                    "diagnostics.RouterDiagnostics", "transfer.TransferCommands", "copier.RouterCopier",
                    "mixin.RouterMixin", "mixin.ModuleMenuMixin", "mixin.PlayerModuleMixin")) {
                var type = Class.forName(ROOT + name, false, loader);
                assertSame(loader, type.getClassLoader());
                assertDoesNotThrow(type::getDeclaredMethods, name);
                assertDoesNotThrow(type::getDeclaredFields, name);
                assertDoesNotThrow(type::getDeclaredConstructors, name);
            }
            assertThrows(ClassNotFoundException.class, () -> loader.loadClass("snownee.jade.api.IWailaPlugin"));
        }
    }
}
