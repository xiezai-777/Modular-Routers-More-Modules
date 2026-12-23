package io.github.xieshzai233.routerlogistics.transfer;

import static org.junit.jupiter.api.Assertions.*;
import io.github.xieshzai233.routerlogistics.logic.TransferSettlement.Stage;
import io.github.xieshzai233.routerlogistics.logic.TransferSettlement;
import io.github.xieshzai233.routerlogistics.module.fluid.FluidRemainder;
import io.github.xieshzai233.routerlogistics.module.fluid.FluidTransfer;
import java.io.*;
import java.util.UUID;
import me.desht.modularrouters.logic.settings.TransferDirection;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;

class InterruptedTransferTest {
    static CompoundTag reload(CompoundTag state) throws IOException {
        var bytes = new ByteArrayOutputStream();
        NbtIo.write(state, new DataOutputStream(bytes));
        return NbtIo.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
    }

    @Test void pendingSurvivesBackoffAndTwoReloads() throws IOException {
        var state = new CompoundTag();
        var entry = TransferJournal.describe("nether/123/up", TransferDirection.TO_ROUTER,
                "fluid", Stage.DELIVERY_UNKNOWN, CompoundTag::new, 250, 10);
        TransferJournal.appendPending(state, entry);
        state = reload(reload(state));
        assertFalse(FluidRemainder.canStart(state));
        assertTrue(TransferPause.resolve(state, entry.getUUID("id"), TransferPause.Decision.ARCHIVE,
                UUID.randomUUID(), 10000));
        assertTrue(FluidRemainder.canStart(reload(state)));
        assertFalse(TransferPause.resolve(state, entry.getUUID("id"), TransferPause.Decision.ARCHIVE,
                UUID.randomUUID(), 10001));
        assertTrue(ModuleDataPolicy.hasProtectedState(state));
    }

    static class Reservoirs {
        int source = 500, target, capacity = 250, refundRoom = 250;
        int drains, deliveries, refunds;
        Stage fault;
        boolean after;
        void check(Stage stage, boolean written) {
            if (stage == fault && after == written) throw new IllegalStateException("injected " + stage);
        }
        TransferSettlement.Result<Integer> move() {
            return TransferSettlement.move(250, Integer::longValue, (a,b) -> true, n -> {
                drains++;
                check(Stage.DRAIN_UNKNOWN, false);
                int taken = Math.min(source, n);
                source -= taken;
                check(Stage.DRAIN_UNKNOWN, true);
                return taken;
            }, n -> {
                deliveries++;
                check(Stage.DELIVERY_UNKNOWN, false);
                int accepted = Math.min(n, capacity);
                target += accepted;
                check(Stage.DELIVERY_UNKNOWN, true);
                return accepted;
            }, n -> {
                refunds++;
                check(Stage.REFUND_UNKNOWN, false);
                int accepted = Math.min(n, refundRoom);
                source += accepted;
                check(Stage.REFUND_UNKNOWN, true);
                return accepted;
            }, (n,v) -> v.intValue());
        }
    }

    @Test void independentReadingsBalance() {
        for (int stock : new int[]{0, 500}) for (int cap : new int[]{0, 80, 250}) {
            var r = new Reservoirs();
            r.source = stock;
            r.capacity = cap;
            var result = r.move();
            assertNull(result.pending());
            assertEquals(stock, r.source + r.target);
            assertEquals(Math.min(stock, cap), r.target);
            assertEquals(r.target, result.quotaCharge());
            assertEquals(result.extracted(), result.delivered() + result.refunded());
        }
    }

    @Test void failuresBeforeAndAfterMutation() {
        for (var stage : new Stage[]{Stage.DRAIN_UNKNOWN, Stage.DELIVERY_UNKNOWN, Stage.REFUND_UNKNOWN}) {
            for (boolean after : new boolean[]{false, true}) {
                var r = new Reservoirs();
                r.capacity = 80;
                r.fault = stage;
                r.after = after;
                var result = r.move();
                assertEquals(stage, result.pending().stage());
                assertEquals(stage == Stage.REFUND_UNKNOWN ? 80 : 0, result.delivered());
                assertEquals(stage == Stage.DRAIN_UNKNOWN ? 0 : stage == Stage.DELIVERY_UNKNOWN ? 250 : 80,
                        result.quotaCharge());
                assertEquals(stage == Stage.REFUND_UNKNOWN ? 1 : 0, r.refunds);
                assertEquals(stage == Stage.DRAIN_UNKNOWN ? 0 : 1, r.deliveries);
                assertEquals(stage == Stage.DRAIN_UNKNOWN && !after ? 500 :
                        stage == Stage.REFUND_UNKNOWN && after ? 420 : 250, r.source);
                assertEquals(stage == Stage.REFUND_UNKNOWN || stage == Stage.DELIVERY_UNKNOWN && after ? 80 : 0, r.target);
            }
        }
    }

    @Test void fluidCallerChargesOnceAndDoesNotReplayKnownOrUnknownAfterReload() throws IOException {
        for (var stage : Stage.values()) {
            var state = new CompoundTag();
            var r = new Reservoirs();
            r.capacity = 80;
            r.refundRoom = 30;
            r.fault = stage;
            r.after = true;
            var template = new CompoundTag();
            template.putString("id", "minecraft:water");
            var charges = new java.util.ArrayList<Integer>();
            for (int pass = 0; pass < 3; pass++) {
                var saved = state;
                int moved = FluidTransfer.settle(saved, template, r::move,
                        result -> TransferJournal.appendPending(saved, TransferJournal.describeSettlement(
                                "test/123/up", TransferDirection.FROM_ROUTER, "fluid", result, n -> template, 10)),
                        charges::add, CompoundTag::new);
                assertEquals(pass == 0 && (stage == Stage.REFUND_REFUSED || stage == Stage.REFUND_UNKNOWN) ? 80 : 0, moved);
                assertTrue(ModuleDataPolicy.hasProtectedState(saved));
                state = reload(state);
            }
            assertEquals(1, r.drains);
            assertEquals(stage == Stage.DRAIN_UNKNOWN ? java.util.List.of() :
                    java.util.List.of(stage == Stage.DELIVERY_UNKNOWN ? 250 : 80), charges);
            if (stage == Stage.REFUND_REFUSED) {
                long outstanding = FluidRemainder.storedAmount(state.getCompound(FluidRemainder.RETURN_ONLY));
                assertEquals("REFUND_REFUSED", state.getCompound(FluidRemainder.RETURN_ONLY).getString("stage"));
                assertEquals(140, outstanding);
                assertEquals(500, r.source + r.target + outstanding);
                assertFalse(TransferJournal.hasRecords(state));
            } else {
                assertFalse(state.contains(FluidRemainder.RETURN_ONLY));
                assertEquals(stage.name(), TransferJournal.identifiedPending(state).getCompound(0).getString("stage"));
            }
        }
    }

    @Test void wrongKindAndImpossibleDebitNeverReachDestination() {
        for (int answer : new int[]{-1, 251, 100}) {
            var result = TransferSettlement.move(250, Integer::longValue, Integer::equals,
                    n -> answer, n -> fail("wrong batch"), n -> fail("unverified debit"), (n,v) -> v.intValue());
            assertEquals(Stage.DRAIN_UNKNOWN, result.pending().stage());
        }
    }

    @Test void chemicalJournalBlocksAllTargetsAcrossTwoReloadsWithoutMintingABalance() throws IOException {
        for (var stage : Stage.values()) {
            var state = new CompoundTag();
            var r = new Reservoirs();
            r.capacity = 80;
            r.refundRoom = 30;
            r.fault = stage;
            r.after = true;
            var charges = new java.util.ArrayList<Integer>();
            for (int i = 0; i < 3; i++) {
                var current = state;
                TransferJournal.settle(current, r::move, result -> TransferJournal.appendPending(current,
                        TransferJournal.describeSettlement("nether/42/up", TransferDirection.FROM_ROUTER,
                                "chemical", result, amount -> {
                                    var tag = new CompoundTag();
                                    tag.putString("id", "mekanism:oxygen");
                                    tag.putLong("amount", amount);
                                    return tag;
                                }, 10)), charges::add);
                state = reload(current);
            }
            assertEquals(1, r.drains);
            assertFalse(state.contains(FluidRemainder.RETURN_ONLY));
            var entries = TransferJournal.identifiedPending(state);
            assertEquals(1, entries.size());
            var entry = entries.getCompound(0);
            assertEquals(stage.name(), entry.getString("stage"));
            assertEquals(stage == Stage.REFUND_REFUSED, entry.getBoolean("confirmed_remainder"));
            assertEquals(stage == Stage.DRAIN_UNKNOWN ? 0 : 1, charges.size());
            if (stage == Stage.REFUND_REFUSED) {
                assertEquals(140, entry.getLong("amount"));
                assertEquals(80, entry.getLong("quota"));
                assertEquals(500, r.source + r.target + entry.getLong("amount"));
            }
            assertTrue(TransferPause.resolve(state, entry.getUUID("id"), TransferPause.Decision.ARCHIVE,
                    UUID.randomUUID(), 200));
            assertFalse(TransferJournal.blocked(reload(state)));
            assertFalse(state.contains(FluidRemainder.RETURN_ONLY));
            assertEquals(1, r.drains);
        }
    }
}
