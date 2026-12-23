package io.github.xieshzai233.routerlogistics.diagnostics;

import io.github.xieshzai233.routerlogistics.module.fluid.FluidRemainder;
import io.github.xieshzai233.routerlogistics.integration.JournalFixture;
import io.github.xieshzai233.routerlogistics.integration.SettingsStore;
import io.github.xieshzai233.routerlogistics.upgrade.TimingSettings;
import io.github.xieshzai233.routerlogistics.integration.TransferJournal;
import io.github.xieshzai233.routerlogistics.integration.TransferPause;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import io.github.xieshzai233.routerlogistics.logic.Quarantine;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import me.desht.modularrouters.logic.RouterRedstoneBehaviour;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

// These checks also run without Jade or any optional transport mods.
class JadeDiagnosticsTest {
    @Test void pulseAndAdaptiveIntervalsReflectTheActualScheduler() {
        assertEquals(0, RouterDiagnostics.interval(true, 20, 80));
        assertEquals(80, RouterDiagnostics.interval(false, 2, 80));
        assertEquals(40, RouterDiagnostics.interval(false, 40, 0));
        assertEquals("pulse", RouterDiagnostics.runState(RouterRedstoneBehaviour.PULSE, true, false));
        assertEquals("active", RouterDiagnostics.runState(RouterRedstoneBehaviour.PULSE, false, true));
        assertEquals("signal", RouterDiagnostics.runState(RouterRedstoneBehaviour.LOW, true, true));
        assertEquals("signal", RouterDiagnostics.runState(RouterRedstoneBehaviour.HIGH, false, false));
        assertEquals("disabled", RouterDiagnostics.runState(RouterRedstoneBehaviour.NEVER, false, true));
        assertEquals("idle", RouterDiagnostics.runState(RouterRedstoneBehaviour.ALWAYS, false, false));
    }

    @Test void inspectionDoesNotAdvanceDelayOrCooldown() {
        var state = new CompoundTag();
        var timing = new TimingSettings(10, 40);
        assertEquals(0, RouterDiagnostics.waitTicks(state, 100, timing));
        assertTrue(state.isEmpty());
        state.putLong("timing_first_attempt", 97);
        assertEquals(7, RouterDiagnostics.waitTicks(state, 100, timing));
        state.putLong("timing_last_success", 98);
        var before = state.copy();
        assertEquals(38, RouterDiagnostics.waitTicks(state, 100, timing));
        assertEquals(0, RouterDiagnostics.waitTicks(state, 99_999, timing));
        assertEquals(0, RouterDiagnostics.waitTicks(state, 1, timing));
        assertEquals(before, state);
    }

    @Test void pauseDoesNotExposeOwnerLocationOrRawTransferEvidence() {
        var state = new CompoundTag();
        TransferPause.AIR.atTarget(state, 450, 42, "private:dimension", 1234);
        var before = state.copy();
        var row = new CompoundTag();
        assertTrue(RouterDiagnostics.fault(state, row, 45));
        assertEquals("paused", row.getString("status"));
        assertEquals(Set.of("alert", "status"), row.getAllKeys());
        assertEquals(before, state);
    }

    @Test void pendingIsNotPausedAndArchivedHistoryDoesNotRaiseAnAlert() {
        var state = new CompoundTag();
        var entry = new CompoundTag();
        entry.putString("target", "private");
        JournalFixture.appendPending(state, entry);
        var row = new CompoundTag();
        assertFalse(RouterDiagnostics.fault(state, row, 1));
        assertTrue(row.getBoolean("pending"));
        assertTrue(row.getBoolean("alert"));
        var sample = new RouterActivity.Sample();
        sample.update(RouterActivity.Outcome.MOVED, 123, 1);
        RouterDiagnostics.showSample(row, sample, "fluid");
        assertEquals("fluid", row.getString("status"));
        assertEquals(123, row.getInt("value"));
        assertTrue(row.getBoolean("pending"));
        assertFalse(row.toString().contains("private"));
        assertTrue(JournalFixture.archive(state, 0));
        assertFalse(RouterDiagnostics.fault(state, new CompoundTag(), 1));
        state.putString(TransferJournal.KEY, "broken");
        assertTrue(RouterDiagnostics.fault(state, row, 1));
        assertEquals("unreadable", row.getString("status"));
    }

    @Test void retryAndReturnBalanceDoNotMutateTheModule() {
        var state = new CompoundTag();
        SettingsStore.markFault(state, null, 10, Quarantine.Reason.WRITE_THREW);
        var before = state.copy();
        var row = new CompoundTag();
        assertTrue(RouterDiagnostics.fault(state, row, 20));
        assertEquals(90L, row.getLong("value"));
        assertFalse(RouterDiagnostics.fault(state, new CompoundTag(), 110));
        assertEquals(before, state);
        state.put(FluidRemainder.RETURN_ONLY, new CompoundTag());
        assertTrue(RouterDiagnostics.fault(state, row, 110));
        assertEquals("return", row.getString("status"));
    }

    @Test void allTargetsMustBeBlockedBeforeReportingFailure() {
        var targets = new RouterDiagnostics.Targets();
        var row = new CompoundTag();
        assertTrue(targets.blocked(row));
        assertEquals("range", row.getString("status"));
        targets.inRange = true;
        assertTrue(targets.blocked(row));
        assertEquals("dimension", row.getString("status"));
        targets.dimensionAvailable = true;
        assertTrue(targets.blocked(row));
        assertEquals("unloaded", row.getString("status"));
        targets.loaded(120);
        targets.loaded(50);
        assertTrue(targets.blocked(row));
        assertEquals("retry", row.getString("status"));
        assertEquals(50L, row.getLong("value"));
        targets.loaded(0);
        var ok = new CompoundTag();
        assertFalse(targets.blocked(ok));
        assertTrue(ok.isEmpty());
    }

    @Test void unavailableProbeSupersedesPreviousTransferAndIsNotRegulation() {
        var sample = new RouterActivity.Sample();
        sample.update(RouterActivity.Outcome.MOVED, 500, 10);
        sample.update(RouterActivity.Outcome.UNAVAILABLE, 0, 11);
        var row = new CompoundTag();
        RouterDiagnostics.showSample(row, sample, "fluid");
        assertEquals("unavailable", row.getString("status"));
        assertTrue(row.getBoolean("alert"));
        assertFalse(row.contains("value"));
        sample.update(RouterActivity.Outcome.REGULATED, 0, 12);
        var regulated = new CompoundTag();
        RouterDiagnostics.showSample(regulated, sample, "fluid");
        assertEquals("regulated", regulated.getString("status"));
        assertFalse(regulated.getBoolean("alert"));
    }

    @Test void timerUsesSchedulerFallbackWhenLastSuccessIsInTheFuture() {
        var state = new CompoundTag();
        state.putLong("timing_last_success", 500);
        state.putInt("timing_first_attempt", 98);
        var timing = new TimingSettings(10, 40);
        assertEquals(8, RouterDiagnostics.waitTicks(state, 100, timing));
        assertFalse(SettingsStore.timingReady(state.copy(), 100, timing));
        assertEquals(0, RouterDiagnostics.waitTicks(state, 108, timing));
        assertTrue(SettingsStore.timingReady(state.copy(), 108, timing));
        assertEquals(500, state.getLong("timing_last_success"));
    }

    @Test void measurementsExpireAndDoNotSurviveTimeReversal() {
        var sample = new RouterActivity.Sample();
        sample.update(RouterActivity.Outcome.MOVED, 500, 10);
        assertTrue(sample.recent(50, 1));
        assertFalse(sample.recent(51, 1));
        assertTrue(sample.recent(170, 80));
        assertFalse(sample.recent(9, 80));
        sample.update(RouterActivity.Outcome.PRESSURE, 0, 40);
        assertEquals(0, sample.amount);
    }

    @Test void bothLanguagesCoverEveryDiagnostic() throws Exception {
        var keys = new TreeSet<>(Set.of("active", "idle", "disabled", "signal", "pulse", "interval",
                "energy_bar", "buffer", "empty", "details", "alerts", "slot", "in", "out", "unreadable",
                "return", "retry", "pending", "paused", "single", "unbound", "face", "range", "lit",
                "energy", "upgrade", "canister", "timer", "chemical", "fluid", "source", "air", "dimension", "unloaded"));
        for (var outcome : RouterActivity.Outcome.values()) {
            if (outcome != RouterActivity.Outcome.MOVED) keys.add(outcome.name().toLowerCase(Locale.ROOT));
        }
        for (String lang : new String[]{"zh_cn","en_us"}) {
            try (var stream = getClass().getResourceAsStream("/assets/mr_more_modules/lang/" + lang + ".json")) {
                assertNotNull(stream);
                var strings = JsonParser.parseString(new String(stream.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
                assertTrue(strings.has("config.jade.plugin_mr_more_modules.router_status"));
                for (String key : keys) assertTrue(strings.has("jade.mr_more_modules." + key), lang + " " + key);
            }
        }
    }
}
