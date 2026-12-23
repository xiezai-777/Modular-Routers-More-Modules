package io.github.xieshzai233.routerlogistics;

import static org.junit.jupiter.api.Assertions.*;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import io.github.xieshzai233.routerlogistics.logic.AirTransfer;
import io.github.xieshzai233.routerlogistics.logic.PlayerPowerTransfer;
import io.github.xieshzai233.routerlogistics.logic.RouterRates;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.neoforged.fml.config.IConfigSpec;
import org.junit.jupiter.api.Test;

class ServerPolicyTest {
    private record FileConfig(CommentedConfig config) implements IConfigSpec.ILoadedConfig {
        public void save() {}
    }

    @Test void actualTomlAndDefaults() throws Exception {
        var config = new TomlParser().parse(Files.readString(Path.of("docs/mr_more_modules-server.toml")));
        var spec = ServerPolicy.SPEC;
        // The spec also normalizes comments. No user values may need correction.
        assertEquals(0, spec.correct(config, (action, path, old, updated) -> fail(path.toString())));
        assertTrue(spec.isCorrect(config));
        try {
            spec.acceptConfig(new FileConfig(config));
            assertFalse(ServerPolicy.cross());
            assertEquals(2, ServerPolicy.multiplier());
            assertEquals(40, ServerPolicy.sleep());
            assertEquals(8, ServerPolicy.lightTargets());
            var targets = List.of(1,2,3,4,5);
            assertEquals(List.of(1,2,3,4), ServerPolicy.scheduled(targets));
            assertEquals(5, targets.size());
            assertEquals(1000, ServerPolicy.Rate.FLUID.cap(5000));
            assertEquals(250, ServerPolicy.Rate.CHEMICAL.cap(5000));
            assertEquals(500, ServerPolicy.Rate.SOURCE.cap(1000));
            int limit = ServerPolicy.Rate.POWER.cap(PlayerPowerTransfer.batchLimit(1000, 9));
            var budget = new PlayerPowerTransfer.Budget();
            assertEquals(1500, budget.reserve(1, limit, 1500));
            assertEquals(500, budget.reserve(1, limit, 1500));
            assertEquals(0, budget.reserve(1, limit, 1500));
            assertEquals(2000, budget.available(2, limit));
            assertEquals(750, AirTransfer.regulated(false, 10000, 10000, 0, 1000, 5, 35, 450,
                    ServerPolicy.Rate.AIR.maximum()).amount());

            var old = CommentedConfig.inMemory();
            spec.correct(old);
            spec.acceptConfig(new FileConfig(old));
            assertTrue(ServerPolicy.cross());
            assertEquals(1, ServerPolicy.multiplier());
            assertEquals(80, ServerPolicy.sleep());
            assertEquals(16, ServerPolicy.lightTargets());
            assertEquals(8, ServerPolicy.distributionTargets());
            for (var resource : ServerPolicy.Rate.values()) assertEquals(Integer.MAX_VALUE, resource.cap(Integer.MAX_VALUE));
            assertTrue(ServerPolicy.enabled("fluid_module_mk3"));
            old.set("distributionTargets", 1);
            old.set("modules.fluid_module_mk3", false);
            old.set("rates.airML", 0);
            spec.acceptConfig(new FileConfig(old));
            assertFalse(ServerPolicy.enabled("fluid_module_mk3"));
            assertEquals(List.of(1), ServerPolicy.scheduled(targets));
            assertNull(AirTransfer.regulated(true, 0, 10000, 5000, 1000, 5, 35, 450, ServerPolicy.Rate.AIR.maximum()));
            for (var key : List.of("distributionTargets", "lightTargets", "adaptiveMaxTicks", "rates.powerFE")) {
                old.set(key, -2);
                assertFalse(spec.isCorrect(old));
                spec.correct(old);
            }
        } finally {
            spec.acceptConfig(null);
        }
    }

    @Test void feeAndSleepBounds() {
        assertEquals(7, RouterRates.remoteCost(7, false, 0));
        assertEquals(0, RouterRates.remoteCost(7, true, 0));
        assertEquals(0, RouterRates.remoteCost(0, true, 1000));
        assertEquals(4, RouterRates.remoteCost(7, true, .5));
        assertEquals(Integer.MAX_VALUE, RouterRates.remoteCost(Integer.MAX_VALUE, true, 1000));
        assertEquals(20, RouterRates.interval(20, 3600, false, 1));
        assertEquals(36, RouterRates.interval(6, 3600, true, 40));
        assertEquals(6, RouterRates.interval(6, 0, true, 40));
        for (int idle = 0; idle < 4000; idle++) {
            assertEquals(RouterRates.interval(3, idle, false), RouterRates.interval(3, idle, false, 80));
            assertTrue(RouterRates.interval(3, idle, false, 7) <= 7);
        }
    }
}
