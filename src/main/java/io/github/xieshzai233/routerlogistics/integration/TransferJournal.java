package io.github.xieshzai233.routerlogistics.integration;

import java.io.IOException;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

import io.github.xieshzai233.routerlogistics.RouterLogistics;
import io.github.xieshzai233.routerlogistics.logic.Quarantine;
import io.github.xieshzai233.routerlogistics.logic.TransferSettlement;
import io.github.xieshzai233.routerlogistics.logic.TransferSettlement.Stage;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import me.desht.modularrouters.item.module.FluidModule1.FluidDirection;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;

/** Diagnostic records are not inventory; acknowledgement cannot reissue any resource. */
public final class TransferJournal {
    public static final String KEY = "pending_transfers";
    public static final String ARCHIVE = "archived_transfers";
    public static final String UNREADABLE = "unreadable_pending_transfers";
    private static final int MAX_SAMPLE_BYTES = 2 * 1024;
    private static final int MAX_PENDING_ENTRIES = 32;
    private static final int MAX_ARCHIVED_ENTRIES = 64;
    private TransferJournal() {}

    static CompoundTag describe(String remote, FluidDirection direction, String kind,
                                Stage stage, Supplier<? extends Tag> sample, long amount, long now) {
        var entry = new CompoundTag();
        entry.putUUID("id", UUID.randomUUID());
        entry.putString("target", remote == null ? "" : remote);
        entry.putString("direction", direction.name());
        entry.putString("resource", kind);
        entry.putString("stage", stage.name());
        entry.putLong("amount", Math.max(0, amount));
        entry.putLong("tick", now);
        try {
            Tag encoded = sample.get();
            if (encoded != null) entry.put("sample", fitSample(encoded));
        } catch (RuntimeException | IOException failure) {
            entry.putString("sample_error", failure.getClass().getSimpleName());
        }
        return entry;
    }

    /** Capture pre-write facts now, but allocate diagnostic NBT only on failure. */
    public static Supplier<CompoundTag> origin(ModularRouterBlockEntity router) {
        var dimension = router.nonNullLevel().dimension().location();
        var pos = router.getBlockPos().immutable();
        var stack = router.getBufferItemStack();
        var item = stack.getItem();
        int count = stack.getCount();
        return () -> {
            var tag = new CompoundTag();
            tag.putString("dimension", dimension.toString());
            tag.putIntArray("pos", new int[]{pos.getX(), pos.getY(), pos.getZ()});
            tag.putString("buffer_item", BuiltInRegistries.ITEM.getKey(item).toString());
            tag.putInt("buffer_count", count);
            return tag;
        };
    }

    static <S> CompoundTag describeSettlement(String remote, FluidDirection direction, String kind,
                                               TransferSettlement.Result<S> result, Function<S, Tag> encode, long now) {
        var pending = result.pending();
        var entry = describe(remote, direction, kind, pending.stage(), () -> encode.apply(pending.sample()),
                pending.amount(), now);
        account(entry, result, encode);
        return entry;
    }

    /** Close the scheduler gate before invoking a third-party handler, even after quarantine expires. */
    public static <S> int settle(CompoundTag state, Supplier<TransferSettlement.Result<S>> operation,
                                 java.util.function.Consumer<TransferSettlement.Result<S>> onPending,
                                 java.util.function.IntConsumer charge) {
        if (blocked(state)) return 0;
        var result = operation.get();
        if (result.pending() != null) onPending.accept(result);
        if (result.quotaCharge() > 0) charge.accept((int) result.quotaCharge());
        return (int) result.delivered();
    }

    public static <S> void settlementFault(ModularRouterBlockEntity router, CompoundTag state, Supplier<CompoundTag> origin,
                                    String pauseKey, String remote, FluidDirection direction, String kind,
                                    TransferSettlement.Result<S> result, Function<S, Tag> encode) {
        long now = router.nonNullLevel().getGameTime();
        var entry = describeSettlement(remote, direction, kind, result, encode, now);
        logFault(state, origin, pauseKey, now, entry, result.fault());
    }

    public static void fault(ModularRouterBlockEntity router, CompoundTag state, Supplier<CompoundTag> origin,
                      String pauseKey, String remote, FluidDirection direction, String kind,
                      Stage stage, Supplier<? extends Tag> sample, long amount, RuntimeException fault) {
        long now = router.nonNullLevel().getGameTime();
        var entry = describe(remote, direction, kind, stage, sample, amount, now);
        logFault(state, origin, pauseKey, now, entry, fault);
    }

    private static void logFault(CompoundTag state, Supplier<CompoundTag> origin, String pauseKey, long now,
                                 CompoundTag entry, RuntimeException fault) {
        if (origin != null) {
            try { entry.put("router", origin.get()); }
            catch (RuntimeException evidenceFailure) { entry.putString("origin_error", evidenceFailure.getClass().getSimpleName()); }
        }
        SettingsStore.markFault(state, pauseKey, now, Quarantine.Reason.WRITE_THREW);
        entry.putString("failure", fault == null ? "unknown" : fault.getClass().getSimpleName());
        appendPending(state, entry);
        RouterLogistics.LOGGER.warn("Router Logistics transfer fault (not replayed): {}", entry);
    }

    /** Persist a bounded diagnostic record so an unknown transfer survives a restart. */
    static void appendPending(CompoundTag state, CompoundTag entry) {
        if (!validList(state, KEY)) {
            // getList would silently substitute an empty list. Keep the raw tag for recovery.
            if (state.contains(UNREADABLE)) return; // never overwrite an earlier recovery copy
            state.put(UNREADABLE, state.get(KEY));
        }
        ListTag pending = state.getList(KEY, Tag.TAG_COMPOUND);
        var record = entry.copy();
        if (!record.hasUUID("id")) record.putUUID("id", UUID.randomUUID());
        pending.add(record);
        identify(pending);
        while (pending.size() > MAX_PENDING_ENTRIES) pending.remove(0);
        state.put(KEY, pending);
    }

    /** Project stable IDs for read-only status. Persist them before removing or evicting a sibling. */
    static ListTag identifiedPending(CompoundTag state) {
        var pending = state.getList(KEY, Tag.TAG_COMPOUND).copy();
        identify(pending);
        return pending;
    }

    private static void identify(ListTag pending) {
        var used = new java.util.HashSet<UUID>();
        for (int i = 0; i < pending.size(); i++) {
            var entry = pending.getCompound(i);
            var original = TransferPause.id(entry);
            var id = original;
            int suffix = 0;
            while (!used.add(id)) {
                id = UUID.nameUUIDFromBytes((original + "/" + ++suffix).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            if (!entry.hasUUID("id") || !original.equals(id)) entry.putUUID("id", id);
        }
    }

    /** Move one pending record to the bounded archive after explicit acknowledgement. */
    static boolean archive(CompoundTag state, int index) {
        ListTag pending = state.getList(KEY, Tag.TAG_COMPOUND);
        if (!validLists(state) || index < 0 || index >= pending.size()) return false;
        identify(pending);
        archiveEntry(state, (CompoundTag) pending.remove(index));
        state.put(KEY, pending);
        return true;
    }

    public static boolean validLists(CompoundTag state) {
        return validList(state, KEY) && validList(state, ARCHIVE);
    }

    private static boolean validList(CompoundTag state, String key) {
        return !state.contains(key) || state.get(key) instanceof ListTag list
                && (list.isEmpty() || list.getElementType() == Tag.TAG_COMPOUND);
    }

    /** Quarantine expires, but an unacknowledged write must survive every retry deadline. */
    public static boolean blocked(CompoundTag state) {
        if (!validLists(state) || state.contains(UNREADABLE)) return true;
        for (var record : state.getList(KEY, Tag.TAG_COMPOUND)) {
            // Pre-settlement history without a stage or amount was informational only.
            var entry = (CompoundTag) record;
            if (entry.contains("stage") || entry.contains("amount")) return true;
        }
        return false;
    }

    static boolean hasRecords(CompoundTag state) {
        return !state.getList(KEY, Tag.TAG_COMPOUND).isEmpty() || !state.getList(ARCHIVE, Tag.TAG_COMPOUND).isEmpty();
    }

    static void archiveEntry(CompoundTag state, CompoundTag entry) {
        ListTag archived = state.getList(ARCHIVE, Tag.TAG_COMPOUND);
        while (archived.size() >= MAX_ARCHIVED_ENTRIES) archived.remove(0);
        archived.add(entry);
        state.put(ARCHIVE, archived);
    }

    static <S> void account(CompoundTag entry, TransferSettlement.Result<S> result, Function<S, Tag> encode) {
        try {
            if (result.request() != null) entry.put("request", fitSample(encode.apply(result.request())));
        } catch (RuntimeException | IOException failure) {
            entry.putString("request_error", failure.getClass().getSimpleName());
        }
        try {
            if (result.observedDrain() != null) entry.put("observed_drain", fitSample(encode.apply(result.observedDrain())));
        } catch (RuntimeException | IOException failure) {
            entry.putString("observed_drain_error", failure.getClass().getSimpleName());
        }
        entry.putLong("quota", result.quotaCharge());
        entry.putBoolean("confirmed_remainder", result.pending() != null && result.pending().stage() == Stage.REFUND_REFUSED);
        entry.putLong("extracted", result.extracted());
        entry.putLong("delivered", result.delivered());
        entry.putLong("refunded", result.refunded());
    }

    private static Tag fitSample(Tag sample) throws IOException {
        if (!(sample instanceof CompoundTag compound)) {
            var minimal = new CompoundTag();
            minimal.putString("kind", sample.getClass().getSimpleName());
            minimal.putBoolean("truncated", true);
            return minimal;
        }
        var compact = new CompoundTag();
        for (String field : new String[]{"id", "FluidName", "gasName", "infuseTypeName", "pigmentName", "slurryName"}) {
            if (!compound.contains(field, Tag.TAG_STRING)) continue;
            String id = compound.getString(field);
            compact.putString("id", id.substring(0, Math.min(256, id.length())));
        }
        if (compound.contains("Amount")) compact.putLong("amount", compound.getLong("Amount"));
        else if (compound.contains("amount")) compact.putLong("amount", compound.getLong("amount"));
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            var bounded = new BoundedDigestOutput(digest, MAX_SAMPLE_BYTES);
            NbtIo.writeCompressed(compound, bounded);
            compact.putString("fingerprint", java.util.HexFormat.of().formatHex(digest.digest()));
        } catch (IOException | NoSuchAlgorithmException | RuntimeException tooLargeOrUnencodable) {
            compact.putBoolean("truncated", true);
            compact.putString("encoding_error", tooLargeOrUnencodable.getClass().getSimpleName());
        }
        return compact;
    }

    private static final class BoundedDigestOutput extends OutputStream {
        private final MessageDigest digest;
        private final int limit;
        private int count;

        BoundedDigestOutput(MessageDigest digest, int limit) { this.digest = digest; this.limit = limit; }
        @Override public void write(int value) throws IOException {
            if (count == limit) throw new IOException("Evidence exceeds configured byte limit");
            digest.update((byte) value);
            count++;
        }
        @Override public void write(byte[] bytes, int offset, int length) throws IOException {
            if (length > limit - count) throw new IOException("Evidence exceeds configured byte limit");
            digest.update(bytes, offset, length);
            count += length;
        }
    }
}
