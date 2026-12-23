package io.github.xieshzai233.routerlogistics.integration;

import io.github.xieshzai233.routerlogistics.logic.TransferSettlement;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Keep the original flat keys readable by older saves and by the execution guards. */
public enum TransferPause {
    AIR("air_uncertain_transfer", "mL"),
    SOURCE("source_uncertain_transfer", "source"),
    POWER("player_power_uncertain_transfer", "FE");

    private final String key;
    private final String resource;

    TransferPause(String key, String resource) {
        this.key = key;
        this.resource = resource;
    }

    public boolean active(CompoundTag state) { return state.contains(key); }

    public static void source(CompoundTag state, long amount, long tick, String dimension, long target) {
        SOURCE.atTarget(state, amount, tick, dimension, target);
    }

    public void atTarget(CompoundTag state, long amount, long tick, String dimension, long target) {
        mark(state, "manual_confirmation_required", amount, tick);
        state.putString(key + "_dimension", dimension);
        state.putLong(key + "_target", target);
    }

    public static void power(CompoundTag state, TransferSettlement.Pending<Integer> pending, long tick) {
        POWER.mark(state, pending.stage().name(), pending.amount(), tick);
    }

    public void evidence(CompoundTag state, CompoundTag origin, String direction) {
        state.put(key + "_origin", origin);
        state.putString(key + "_direction", direction);
    }

    private void mark(CompoundTag state, String stage, long amount, long tick) {
        state.putString(key, stage);
        state.putLong(key + "_amount", amount);
        state.putLong(key + "_tick", tick);
        state.putUUID(key + "_id", UUID.randomUUID());
    }

    CompoundTag describe(CompoundTag state) {
        var entry = new CompoundTag();
        entry.putString("resource", resource);
        entry.putString("stage", state.getString(key));
        for (String field : new String[]{"amount", "tick", "dimension", "target", "id", "origin", "direction"}) {
            Tag value = state.get(key + "_" + field);
            if (value != null) entry.put(field, value.copy());
        }
        return entry;
    }

    // Old saves have no UUID. A read-only status query must still return a stable handle.
    static UUID id(CompoundTag entry) {
        return entry.hasUUID("id") ? entry.getUUID("id")
                : UUID.nameUUIDFromBytes(entry.toString().getBytes(StandardCharsets.UTF_8));
    }

    enum Decision { CONFIRM, ABANDON, ARCHIVE }

    static boolean resolve(CompoundTag state, UUID id, Decision decision, UUID actor, long tick) {
        if (!TransferJournal.validLists(state)) return false;
        if (decision == Decision.ARCHIVE) {
            var pending = TransferJournal.identifiedPending(state);
            for (int i = 0; i < pending.size(); i++) {
                var entry = pending.getCompound(i);
                if (!id(entry).equals(id)) continue;
                audit(entry, decision, actor, tick);
                state.put(TransferJournal.KEY, pending);
                return TransferJournal.archive(state, i);
            }
            return false;
        }
        for (var pause : values()) {
            if (!pause.active(state)) continue;
            var entry = pause.describe(state);
            if (!id(entry).equals(id)) continue;
            audit(entry, decision, actor, tick);
            TransferJournal.archiveEntry(state, entry);
            state.remove(pause.key);
            for (String field : new String[]{"amount", "tick", "dimension", "target", "id", "origin", "direction"}) {
                state.remove(pause.key + "_" + field);
            }
            return true;
        }
        return false;
    }

    private static void audit(CompoundTag entry, Decision decision, UUID actor, long tick) {
        entry.putUUID("id", id(entry));
        entry.putString("decision", decision.name());
        entry.putUUID("operator", actor);
        entry.putLong("resolved_tick", tick);
    }
}
