package io.github.xieshzai233.routerlogistics.integration;

import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import static org.junit.jupiter.api.Assertions.*;

/** Verify call sites on the actual MR dependency without loading Minecraft registries. */
class ForgeCompatibilityTest {
    private static ClassNode read(String path) throws IOException {
        return readClass("/me/desht/modularrouters/" + path);
    }

    private static ClassNode readClass(String path) throws IOException {
        try (var stream = ForgeCompatibilityTest.class.getResourceAsStream(path + ".class")) {
            assertNotNull(stream, path);
            var node = new ClassNode();
            new ClassReader(stream).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return node;
        }
    }

    @Test void routerRedirectsHaveTheExpectedNumberOfCallSites() throws IOException {
        var router = read("block/tile/ModularRouterBlockEntity");
        int costs = 0, intervals = 0;
        for (var method : router.methods) for (var insn : method.instructions) {
            if (!(insn instanceof MethodInsnNode call)) continue;
            if (method.name.equals("executeModules") && method.desc.equals("(Z)V")
                    && call.owner.endsWith("/CompiledModule") && call.name.equals("getEnergyCost")) costs++;
            if (method.name.equals("serverTick") && call.owner.equals(router.name)
                    && call.name.equals("getTickRate")) intervals++;
        }
        assertEquals(2, costs);
        assertEquals(1, intervals);
    }

    @Test void playerAndMenuMixinsTargetTheForgeSignatures() throws IOException {
        var module = read("logic/compiled/CompiledPlayerModule");
        assertTrue(module.methods.stream().anyMatch(m -> m.name.equals("hasTarget") && m.desc.equals("()Z")));
        assertTrue(module.fields.stream().anyMatch(f -> f.name.equals("playerId") && f.desc.equals("Ljava/util/UUID;")));
        assertTrue(read("item/module/PlayerModule").methods.stream().anyMatch(m -> m.name.equals("getMenuType")));
        assertTrue(read("container/ModuleMenu").methods.stream().anyMatch(m -> m.name.equals("clicked") || m.name.equals("m_150399_")));
    }

    @Test void adaptiveTooltipUsesPublicRouterAccessWithoutMenuInjection() throws IOException {
        assertTrue(read("container/RouterMenu").methods.stream().anyMatch(m -> m.name.equals("getRouter")
                && (m.access & org.objectweb.asm.Opcodes.ACC_PUBLIC) != 0
                && m.desc.equals("()Lme/desht/modularrouters/block/tile/ModularRouterBlockEntity;")));
        try (var stream = getClass().getResourceAsStream("/mr_more_modules.mixins.json")) {
            assertNotNull(stream);
            var config = com.google.gson.JsonParser.parseString(
                    new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            assertTrue(config.get("required").getAsBoolean());
            assertEquals(1, config.getAsJsonObject("injectors").get("defaultRequire").getAsInt());
            var names = config.getAsJsonArray("mixins").asList().stream()
                    .map(com.google.gson.JsonElement::getAsString).toList();
            assertFalse(names.contains("RouterMenuMixin"));
            assertTrue(names.containsAll(java.util.List.of(
                    "RouterMixin", "ModuleMenuMixin", "PlayerMenuMixin", "PlayerModuleMixin")));
        }
    }

    @Test void commonEntryPointSignaturesDoNotRequireOptionalModsOrClientClasses() throws IOException {
        String root = "/io/github/xieshzai233/routerlogistics/";
        String[] optional = {"mekanism/", "mezz/jei/", "snownee/jade/", "top/theillusivec4/curios/",
                "com/hollingsworth/arsnouveau/", "me/desht/pneumaticcraft/", "net/minecraft/client/"};
        for (String name : new String[]{"RouterLogistics", "integration/Network", "integration/RouterLogisticsRecipeTypes",
                "upgrade/LogisticsUpgrades$ChemicalTransfer", "upgrade/LogisticsAugments$ChemicalTransfer",
                "module/player/PlayerPowerLogic", "compat/curios/PlayerPowerCurios$Equipped"}) {
            var type = readClass(root + name);
            var signatures = new java.util.ArrayList<String>(type.interfaces);
            signatures.add(type.superName);
            type.fields.forEach(field -> signatures.add(field.desc));
            type.methods.forEach(method -> signatures.add(method.desc));
            for (String signature : signatures) {
                for (String dependency : optional) {
                    assertFalse(signature.contains(dependency), name + ": " + signature);
                }
            }
        }
    }

    @Test void excludesTheDataComponentFilter() {
        for (String path : new String[]{"data/mr_more_modules/recipes/component_filter.json",
                "assets/mr_more_modules/models/item/component_filter.json",
                "assets/mr_more_modules/textures/item/component_filter.png"}) {
            assertNull(getClass().getResource("/" + path));
        }
    }
}
