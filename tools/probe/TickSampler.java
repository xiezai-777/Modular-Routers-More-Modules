package mrmm.benchmark;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.TickEvent.ServerTickEvent;
import net.minecraftforge.event.TickEvent.Phase;

/** Separate development jar for the baseline and candidate. No dependencies on MRMM internals. */
@Mod("mrmm_benchmark")
@EventBusSubscriber(modid = "mrmm_benchmark")
public final class TickSampler {
    private static final String SCENARIO = System.getProperty("mrmm.scenario", "");
    private static final String COUNTER = "#received";
    private static final StringBuilder CSV = new StringBuilder(
            "version,routers,load,adaptive,run,tick,mspt,wall_ms,delivered,heap_mib,uptime_ms\n");
    private static long start, first, last, sampled;
    private static int previous;
    private static boolean finished;

    @SubscribeEvent
    public static void pre(ServerTickEvent event) {
        if (event.phase != Phase.START) return;
        if (finished || SCENARIO.isEmpty()) return;
        start = System.nanoTime();
        if (first == 0) first = start;
    }

    @SubscribeEvent
    public static void post(ServerTickEvent event) {
        if (event.phase != Phase.END) return;
        if (finished || SCENARIO.isEmpty()) return;
        long end = System.nanoTime();
        if (start - first < 60_000_000_000L) return;
        if (!SCENARIO.matches("(baseline|candidate),(0|100|500|1000),(empty|idle|full),(on|off),[123]"))
            throw new IllegalArgumentException("Invalid mrmm.scenario");
        var board = event.getServer().getScoreboard();
        var objective = board.getObjective("mrmm_units");
        var counter = objective == null || !board.hasPlayerScore(COUNTER, objective) ? null : board.getOrCreatePlayerScore(COUNTER, objective);
        if (counter == null && SCENARIO.contains(",full,"))
            throw new IllegalStateException("Missing cumulative destination counter #received mrmm_units");
        int total = counter == null ? 0 : counter.getScore();
        if (last != 0) {
            if (total < previous) throw new IllegalStateException("Destination counter reset or overflow");
            long wall = end - last;
            sampled += wall;
            CSV.append(SCENARIO).append(',').append(event.getServer().getTickCount()).append(',')
                    .append((end - start) / 1e6).append(',').append(wall / 1e6).append(',')
                    .append(total - previous).append(',')
                    .append(ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed() / 1048576.0)
                    .append(',').append(ManagementFactory.getRuntimeMXBean().getUptime()).append('\n');
        }
        last = end;
        previous = total;
        if (sampled >= 180_000_000_000L) {
            finished = true;
            try {
                Files.writeString(Path.of("probe.csv"), CSV, StandardOpenOption.CREATE_NEW);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }
}
