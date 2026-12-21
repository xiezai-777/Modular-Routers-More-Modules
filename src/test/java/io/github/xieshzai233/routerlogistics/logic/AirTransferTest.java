package io.github.xieshzai233.routerlogistics.logic;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class AirTransferTest {
    @Test void upgradeLimitAppliesPerTransferInBothDirections() {
        assertEquals(1000, AirTransfer.limit(-1));
        assertEquals(1000, AirTransfer.limit(0));
        assertEquals(1150, AirTransfer.limit(1));
        assertEquals(6250, AirTransfer.limit(35));
        assertEquals(6250, AirTransfer.limit(Integer.MAX_VALUE));
        for (int count = 0; count <= 36; count++) {
            int expected = 1000 + 150 * Math.min(35, count);
            for (boolean pull : new boolean[]{false, true}) {
                var move = AirTransfer.plan(pull, 10000, 30000, 10000, 30000, count);
                assertEquals(expected, move.amount());
                assertEquals(20000, move.senderAfter() + move.receiverAfter());
            }
        }
    }

    @Test void upgradesCannotOverfillOrOverdrawEitherEnd() {
        assertEquals(1, AirTransfer.plan(false, 9000, 30000, 4999, 5000, 35).amount());
        assertEquals(2, AirTransfer.plan(true, 29998, 30000, 5000, 5000, 35).amount());
        assertEquals(3, AirTransfer.plan(true, 0, 30000, 3, 5000, 35).amount());
        assertEquals(4, AirTransfer.plan(false, 4, 30000, 0, 5000, 35).amount());
        assertNull(AirTransfer.plan(false, 9000, 30000, 5000, 5000, 35));
    }

    @Test void safePressureAndRateBoundBothDirections() {
        int tank = AirTransfer.capacity(3000, 10);
        int machine = AirTransfer.capacity(1000, 5);
        assertEquals(30000, tank);
        assertEquals(new SourceTransfer.Move(100, 4900, 30000),
                AirTransfer.plan(true, 29900, tank, 5000, machine));
        assertEquals(new SourceTransfer.Move(10, 4990, 5000),
                AirTransfer.plan(false, 5000, tank, 4990, machine));
        assertEquals(1000, AirTransfer.plan(false, 30000, tank, 0, machine).amount());
        assertEquals(1000, AirTransfer.plan(true, 0, tank, 6000, machine).amount());
        assertNull(AirTransfer.plan(false, 30000, tank, 5000, machine));
    }

    @Test void neverPullsVacuumOrFillsInvalidHandlers() {
        assertNull(AirTransfer.plan(true, 0, 30000, -10, 5000));
        assertNull(AirTransfer.plan(false, 0, 30000, 20, 5000));
        assertNull(AirTransfer.plan(true, 0, 0, 20, 5000));
        assertEquals(0, AirTransfer.capacity(1000, Float.NaN));
        assertEquals(0, AirTransfer.capacity(1000, Float.POSITIVE_INFINITY));
        assertEquals(0, AirTransfer.capacity(-1, 5));
        assertEquals(Integer.MAX_VALUE, AirTransfer.capacity(Integer.MAX_VALUE, 20));
    }

    @Test void noAirLostOrCreatedAtBoundaryAmounts() {
        for (int tank : new int[]{0, 1, 999, 1000, 29999, 30000}) {
            for (int machine : new int[]{0, 1, 1000, 4999, 5000}) {
                for (boolean pull : new boolean[]{true, false}) {
                    var move = AirTransfer.plan(pull, tank, 30000, machine, 5000);
                    int expected = Math.min(1000, pull ? Math.min(machine, 30000 - tank) : Math.min(tank, 5000 - machine));
                    if (expected == 0) assertNull(move);
                    else {
                        assertEquals(expected, move.amount());
                        assertEquals(tank + machine, move.senderAfter() + move.receiverAfter());
                    }
                }
            }
        }
    }

    @Test void onlyOneOrdinaryOrReinforcedCanisterCanBeTheBuffer() {
        assertTrue(AirTransfer.accepts("pneumaticcraft", "air_canister", 1));
        assertTrue(AirTransfer.accepts("pneumaticcraft", "reinforced_air_canister", 1));
        assertFalse(AirTransfer.accepts("minecraft", "air", 0));
        assertFalse(AirTransfer.accepts("pneumaticcraft", "air_canister", 2));
        assertFalse(AirTransfer.accepts("other", "air_canister", 1));
        assertFalse(AirTransfer.accepts("pneumaticcraft", "air_canister_array", 1));
    }

    @Test void airStaysInTheRemovedCanisterAndNeverCarriesOverToTheNextOne() {
        var machine = new Store(4000);
        var first = new Store(0);
        assertEquals(SourceTransfer.Result.MOVED, batch(first, machine, true).execute(true));
        assertEquals(1000, first.air);
        assertEquals(3000, machine.air);
        var second = new Store(0);
        assertEquals(SourceTransfer.Result.NO_MOVE, batch(second, machine, false).execute(false));
        assertEquals(1000, first.air);
        assertEquals(0, second.air);
        assertEquals(SourceTransfer.Result.MOVED, batch(first, machine, false).execute(false));
        assertEquals(0, first.air);
        assertEquals(4000, machine.air);
    }

    @Test void removingCanisterDuringImportReversesOnlyTheKnownMachineDebit() {
        var machine = new Store(4000);
        var tank = new Store(100);
        machine.afterSet = () -> tank.present = false;
        assertEquals(SourceTransfer.Result.NO_MOVE, batch(tank, machine, true).execute(true));
        assertEquals(4000, machine.air);
        assertEquals(100, tank.air);
    }

    @Test void fullCanisterOrMissingMachineCannotSpendAir() {
        var machine = new Store(4000);
        var tank = new Store(30000);
        assertEquals(SourceTransfer.Result.NO_MOVE, batch(tank, machine, true).execute(true));
        machine.present = false;
        assertEquals(SourceTransfer.Result.NO_MOVE, batch(tank, machine, false).execute(false));
        assertEquals(4000, machine.air);
        assertEquals(30000, tank.air);
    }

    private static AirTransfer.Batch batch(Store tank, Store machine, boolean inbound) {
        return new AirTransfer.Batch(tank, tank.air, machine, machine.air,
                AirTransfer.plan(inbound, tank.air, 30000, machine.air, 5000));
    }

    private static final class Store implements SourceTransfer.Port {
        int air;
        boolean present = true;
        Runnable afterSet = () -> {};
        Store(int air) { this.air = air; }
        @Override public boolean at(int amount) { return present && air == amount; }
        @Override public void set(int amount) { air = amount; afterSet.run(); }
    }
}
