package io.github.xieshzai233.routerlogistics.integration;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.InvocationHandler;
import java.util.ArrayList;
import java.util.List;
import me.desht.modularrouters.block.ModularRouterBlock;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import snownee.jade.api.*;
import snownee.jade.api.config.IPluginConfig;

/** Exercise the actual Jade callbacks without a client, a world, or optional transport mods. */
class JadePluginTest {
    private final CompoundTag root = new CompoundTag();
    private final List<String> lines = new ArrayList<>();
    private Component lastLine;
    private boolean expanded, storage;
    private boolean enabled = true;
    private IServerDataProvider<BlockAccessor> server;
    private IBlockComponentProvider display;

    private static <T> T stub(Class<T> type, InvocationHandler handler) {
        // JDK proxies initialize Block through Jade 11 registration signatures before game bootstrap.
        return org.mockito.Mockito.mock(type, call -> handler.invoke(call.getMock(), call.getMethod(), call.getArguments()));
    }

    private final BlockAccessor accessor = stub(BlockAccessor.class, (proxy, method, args) -> switch (method.getName()) {
        case "getServerData" -> root;
        case "showDetails" -> expanded;
        case "getBlockEntity" -> null;
        default -> throw new AssertionError(method);
    });

    @BeforeEach @SuppressWarnings("unchecked")
    void register() {
        var plugin = new JadeIntegration();
        assertNotNull(JadeIntegration.class.getAnnotation(WailaPlugin.class));
        plugin.register(stub(IWailaCommonRegistration.class, (proxy, method, args) -> {
            assertEquals("registerBlockDataProvider", method.getName());
            assertSame(ModularRouterBlockEntity.class, args[1]);
            server = (IServerDataProvider<BlockAccessor>) args[0];
            return null;
        }));
        plugin.registerClient(stub(IWailaClientRegistration.class, (proxy, method, args) -> {
            assertEquals("registerBlockComponent", method.getName());
            assertSame(ModularRouterBlock.class, args[1]);
            display = (IBlockComponentProvider) args[0];
            return null;
        }));
        assertEquals(server.getUid(), display.getUid());
        assertEquals(RouterDiagnostics.KEY, display.getUid().toString());
        assertFalse(display.isRequired());
        var data = new CompoundTag();
        root.put(RouterDiagnostics.KEY, data);
        data.putString("run", "active");
        data.putInt("interval", 8);
        data.putInt("fe", 800);
        data.putInt("capacity", 1000);
        data.putString("buffer", "item.minecraft.diamond");
        data.putInt("count", 2);
        var modules = new ListTag();
        data.put("modules", modules);
        var row = new CompoundTag();
        modules.add(row);
        row.putInt("slot", 3);
        row.putString("name", "item.mr_more_modules.air_module_mk2");
        row.putString("direction", "in");
        row.putString("status", "air");
        row.putInt("value", 500);
    }

    private List<String> render() {
        lines.clear();
        var config = stub(IPluginConfig.class, (proxy, method, args) -> enabled);
        var tooltip = stub(ITooltip.class, (proxy, method, args) -> switch (method.getName()) {
            case "get" -> storage ? List.of("already displayed") : List.of();
            case "add" -> {
                lastLine = (Component) args[0];
                var content = (TranslatableContents) lastLine.getContents();
                lines.add(content.getKey().substring("jade.mr_more_modules.".length()));
                yield null;
            }
            default -> throw new AssertionError(method);
        });
        display.appendTooltip(tooltip, accessor, config);
        return lines;
    }

    @Test void missingRouterOrDeniedAccessCannotReusePreviousData() {
        root.putBoolean("Denied", true);
        assertTrue(render().isEmpty());
        server.appendServerData(root, accessor);
        assertFalse(root.contains(RouterDiagnostics.KEY));
        root.remove("Denied");
        root.put(RouterDiagnostics.KEY, new CompoundTag());
        server.appendServerData(root, accessor);
        assertTrue(root.isEmpty());
        assertTrue(render().isEmpty());
    }

    @Test void pendingNoticeDoesNotReplaceTransferDetails() {
        expanded = true;
        var row = root.getCompound(RouterDiagnostics.KEY).getList("modules", Tag.TAG_COMPOUND).getCompound(0);
        row.putBoolean("pending", true);
        render();
        var keys = lastLine.getSiblings().stream().map(Component::getContents)
                .filter(TranslatableContents.class::isInstance).map(TranslatableContents.class::cast)
                .map(TranslatableContents::getKey).toList();
        assertEquals(List.of("jade.mr_more_modules.in", "jade.mr_more_modules.air", "jade.mr_more_modules.pending"), keys);
    }

    @Test void pluginCanBeDisabled() {
        enabled = false;
        assertTrue(render().isEmpty());
    }

    @Test void expandSwitchesToSlotsWithoutDuplicatingStorageProviders() {
        assertEquals(List.of("active", "energy_bar", "buffer", "details"), render());
        storage = true;
        assertEquals(List.of("active", "details"), render());
        expanded = true;
        assertEquals(List.of("active", "slot"), render());
    }
}
