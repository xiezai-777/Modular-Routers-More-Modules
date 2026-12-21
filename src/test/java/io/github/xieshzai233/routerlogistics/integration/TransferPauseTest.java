package io.github.xieshzai233.routerlogistics.integration;

import static org.junit.jupiter.api.Assertions.*;

import io.github.xieshzai233.routerlogistics.integration.TransferPause.Decision;
import io.github.xieshzai233.routerlogistics.logic.PlayerPowerTransfer;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

class TransferPauseTest {
    private final UUID actor = UUID.randomUUID();

    private static CompoundTag reload(CompoundTag state) throws IOException {
        var bytes = new ByteArrayOutputStream();
        NbtIo.writeCompressed(state, bytes);
        return NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray()), NbtAccounter.unlimitedHeap());
    }

    @Test void airPauseRetainsCrossDimensionEvidenceThroughReload() throws IOException {
        var state = new CompoundTag();
        TransferPause.AIR.atTarget(state, 930, 40, "minecraft:the_nether", 4321);
        var saved = reload(state);
        assertTrue(TransferPause.AIR.active(saved));
        assertTrue(ModuleDataPolicy.hasProtectedState(saved));
        var id = TransferPause.id(TransferPause.AIR.describe(saved));
        assertTrue(TransferPause.resolve(saved, id, Decision.CONFIRM, actor, 50));
        var record = saved.getList(TransferJournal.ARCHIVE, Tag.TAG_COMPOUND).getCompound(0);
        assertEquals("minecraft:the_nether", record.getString("dimension"));
        assertEquals(930, record.getLong("amount"));
        assertFalse(TransferPause.AIR.active(saved));
    }

    @Test void sourceSurvivesSaveAndConfirmationPreservesEvidence() throws IOException {
        var state = new CompoundTag();
        TransferPause.source(state, 125, 18, "minecraft:overworld", 321);
        var saved = reload(state);
        assertTrue(TransferPause.SOURCE.active(saved));
        assertTrue(ModuleDataPolicy.hasProtectedState(saved));
        var id = TransferPause.id(TransferPause.SOURCE.describe(saved));
        assertFalse(TransferPause.resolve(saved, id, Decision.ARCHIVE, actor, 20));
        assertTrue(TransferPause.resolve(saved, id, Decision.CONFIRM, actor, 21));
        assertFalse(TransferPause.SOURCE.active(reload(saved)));
        assertTrue(ModuleDataPolicy.hasProtectedState(saved));
        var record = saved.getList(TransferJournal.ARCHIVE, Tag.TAG_COMPOUND).getCompound(0);
        assertEquals(125, record.getLong("amount"));
        assertEquals(321, record.getLong("target"));
        assertEquals("minecraft:overworld", record.getString("dimension"));
        assertEquals(actor, record.getUUID("operator"));
        assertEquals(21, record.getLong("resolved_tick"));
        assertEquals("CONFIRM", record.getString("decision"));
        assertFalse(TransferPause.resolve(saved, id, Decision.CONFIRM, actor, 22));
    }

    @Test void failedPowerDeliveryPausesUntilExplicitAbandonment() throws IOException {
        var result = PlayerPowerTransfer.settle(80, n -> n, n -> { throw new IllegalStateException(); },
                n -> fail("unknown delivery must never refund"));
        var state = new CompoundTag();
        TransferPause.power(state, result.pending(), 50);
        var saved = reload(state);
        assertTrue(TransferPause.POWER.active(saved));
        var entry = TransferPause.POWER.describe(saved);
        assertEquals("DELIVERY_UNKNOWN", entry.getString("stage"));
        assertEquals(80, entry.getLong("amount"));
        var id = TransferPause.id(entry);
        assertTrue(TransferPause.resolve(saved, id, Decision.ABANDON, actor, 70));
        assertFalse(TransferPause.POWER.active(reload(saved)));
        assertEquals("ABANDON", saved.getList(TransferJournal.ARCHIVE, Tag.TAG_COMPOUND).getCompound(0).getString("decision"));
        TransferPause.power(saved, result.pending(), 50);
        assertFalse(TransferPause.resolve(saved, id, Decision.CONFIRM, actor, 71));
        assertTrue(TransferPause.POWER.active(saved));
    }

    @Test void legacyPauseAndPendingJournalResolveIndependently() throws IOException {
        var state = new CompoundTag();
        state.putString("source_uncertain_transfer", "manual_confirmation_required");
        state.putLong("source_uncertain_transfer_tick", 500);
        state.putLong("source_uncertain_transfer_amount", 120);
        state.putInt("cursor", 3);
        var pending = new CompoundTag();
        pending.putUUID("id", UUID.randomUUID());
        TransferJournal.appendPending(state, pending);
        var id = TransferPause.id(TransferPause.SOURCE.describe(state));
        var saved = reload(state);
        assertTrue(TransferPause.resolve(saved, pending.getUUID("id"), Decision.ARCHIVE, actor, 501));
        assertTrue(TransferPause.SOURCE.active(saved));
        assertTrue(TransferPause.resolve(saved, id, Decision.CONFIRM, actor, 502));
        assertEquals(3, saved.getInt("cursor"));
        assertEquals(2, saved.getList(TransferJournal.ARCHIVE, Tag.TAG_COMPOUND).size());
    }

    @Test void malformedJournalCannotBeOverwrittenByResolutionOrReset() {
        var state = new CompoundTag();
        TransferPause.source(state, 42, 1, "test", 2);
        state.putString(TransferJournal.ARCHIVE, "unexpected");
        var before = state.copy();
        var id = TransferPause.id(TransferPause.SOURCE.describe(state));
        assertFalse(TransferPause.resolve(state, id, Decision.CONFIRM, actor, 10));
        assertEquals(before, state);
        var malformed = new CompoundTag();
        malformed.putInt(TransferJournal.KEY, 1);
        assertTrue(ModuleDataPolicy.hasProtectedState(malformed));
    }

    @Test void resolutionEvictsOnlyOldestArchiveRecord() {
        var state = new CompoundTag();
        for (int i = 0; i < 65; i++) {
            TransferPause.source(state, 1, i, "test", 2);
            var id = TransferPause.id(TransferPause.SOURCE.describe(state));
            assertTrue(TransferPause.resolve(state, id, Decision.CONFIRM, actor, i));
        }
        var archive = state.getList(TransferJournal.ARCHIVE, Tag.TAG_COMPOUND);
        assertEquals(64, archive.size());
        assertEquals(1, archive.getCompound(0).getLong("tick"));
    }

    @Test void unreadablePendingDataSurvivesAppendingAnotherFault() throws IOException {
        var state = new CompoundTag();
        state.putString(TransferJournal.KEY, "legacy");
        var entry = new CompoundTag();
        entry.putInt("amount", 8);
        TransferJournal.appendPending(state, entry);
        state = reload(state);
        assertEquals("legacy", state.getString(TransferJournal.UNREADABLE));
        assertTrue(ModuleDataPolicy.hasProtectedState(state));
        assertEquals(8, state.getList(TransferJournal.KEY, Tag.TAG_COMPOUND).getCompound(0).getInt("amount"));
    }

    @Test void identicalLegacyEntriesKeepDistinctHandlesAcrossRemovalAndReload() throws IOException {
        var state = new CompoundTag();
        var list = new net.minecraft.nbt.ListTag();
        for (int i = 0; i < 3; i++) list.add(new CompoundTag());
        state.put(TransferJournal.KEY, list);
        var before = state.copy();
        var projected = TransferJournal.identifiedPending(state);
        assertEquals(before, state);
        var first = projected.getCompound(0).getUUID("id");
        var second = projected.getCompound(1).getUUID("id");
        var third = projected.getCompound(2).getUUID("id");
        assertNotEquals(first, second);
        assertTrue(TransferPause.resolve(state, first, Decision.ARCHIVE, actor, 1));
        state = reload(state);
        assertFalse(TransferPause.resolve(state, first, Decision.ARCHIVE, actor, 2));
        assertTrue(TransferPause.resolve(state, third, Decision.ARCHIVE, actor, 3));
        assertTrue(TransferPause.resolve(state, second, Decision.ARCHIVE, actor, 4));
        assertFalse(TransferPause.resolve(state, second, Decision.ARCHIVE, actor, 5));
    }
}
