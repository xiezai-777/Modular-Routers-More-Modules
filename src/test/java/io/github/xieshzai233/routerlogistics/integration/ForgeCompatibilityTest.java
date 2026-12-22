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
        try (var stream = ForgeCompatibilityTest.class.getResourceAsStream("/me/desht/modularrouters/" + path + ".class")) {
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
        assertTrue(read("container/RouterMenu").methods.stream().anyMatch(m -> m.name.equals("<init>")
                && m.desc.equals("(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/core/BlockPos;)V")));
    }

    @Test void excludesTheDataComponentFilter() {
        for (String path : new String[]{"data/mr_more_modules/recipes/component_filter.json",
                "assets/mr_more_modules/models/item/component_filter.json",
                "assets/mr_more_modules/textures/item/component_filter.png"}) {
            assertNull(getClass().getResource("/" + path));
        }
    }
}
