package io.github.xieshzai233.routerlogistics.logic;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PressureAndRateTest {
    @Test void measuredPressureMustAgreeWithTheIntegerPlan() {
        assertTrue(AirTransfer.pressureAllows(false, 4.49f, 4490, 1000, 5, 450));
        assertTrue(AirTransfer.pressureAllows(true, 5.2f, 5200, 1000, 5, 450));
        assertFalse(AirTransfer.pressureAllows(false, 4.51f, 4490, 1000, 5, 450));
        assertFalse(AirTransfer.pressureAllows(false, Float.NaN, 0, 1000, 5, 450));
        assertFalse(AirTransfer.pressureAllows(false, 5f, 5000, 1000, 5, -1));
        for (boolean pull : new boolean[]{false, true})
            assertFalse(AirTransfer.pressureAllows(pull, 4.5f, 4500, 1000, 5, 450));
    }
    @Test void stopsExactlyAtThresholdEvenAtMaximumRate() {
        var move = AirTransfer.regulated(false, 30000, 30000, 4490, 1000, 5, 35, 450);
        assertEquals(10, move.amount());
        assertEquals(4500, move.receiverAfter());
        for (int stored : new int[]{4500, 4501, 5001})
            assertNull(AirTransfer.regulated(false, 30000, 30000, stored, 1000, 5, 35, 450));
    }
    @Test void reverseRoundsReserveUpAndOutputRoundsDown() {
        var push = AirTransfer.regulated(false, 9000, 30000, 0, 1001, 5, 35, 450);
        var pull = AirTransfer.regulated(true, 0, 30000, 6000, 1001, 5, 35, 450);
        assertEquals(4504, push.receiverAfter());
        assertEquals(4505, pull.senderAfter());
        assertNull(AirTransfer.regulated(true, 0, 30000, 4505, 1001, 5, 35, 450));
    }
    @Test void pressureDoesNotBypassDangerLimitOrRequireRegulator() {
        for (int setting : new int[]{-1, 900, 10000})
            assertEquals(1, AirTransfer.regulated(false, 30000, 30000, 4999, 1000, 5, 35, setting).amount());
        assertNull(AirTransfer.regulated(false, 100, 30000, 0, 1000, 5, 0, 0));
        assertNull(AirTransfer.regulated(false, 100, 30000, 0, 1000, 5, 0, 10001));
        assertNull(AirTransfer.regulated(true, 0, 30000, 500, 1000, Float.NaN, 35, 0));
    }
    @Test void pressureProductCannotOverflowInteger() {
        int max = Integer.MAX_VALUE;
        assertNull(AirTransfer.regulated(true, 0, max, max, max, 5, 35, 10000));
        assertEquals(6250, AirTransfer.regulated(false, max, max, 0, max, 5, 35, 10000).amount());
    }
    @Test void regulatorConservesAirAcrossSizesAndDirections() {
        for (int volume : new int[]{1, 31, 117, 999, 5000, 30000})
            for (int setting = 0; setting < 520; setting++)
                for (boolean pull : new boolean[]{false, true}) {
                    int stored = pull ? volume * 5 : 0;
                    var move = AirTransfer.regulated(pull, 9000, 30000, stored, volume, 5, 35, setting);
                    if (move == null) continue;
                    assertEquals(9000 + stored, move.senderAfter() + move.receiverAfter());
                    assertTrue(move.amount() > 0 && move.amount() <= 6250);
                    if (pull) assertTrue(100L * move.senderAfter() >= (long) setting * volume);
                    else assertTrue(100L * move.receiverAfter() <= (long) Math.min(setting, 500) * volume);
                }
    }
    @Test void feeRoundsUpAndSavingsHaveDiminishingReturns() {
        int[] costs = {100, 85, 75, 68, 63, 63};
        for (int i = 0; i < costs.length; i++) {
            assertEquals(costs[i], RouterRates.cost(100, i));
            assertEquals(1, RouterRates.cost(1, i));
            assertEquals(0, RouterRates.cost(0, i));
            assertTrue(RouterRates.cost(Integer.MAX_VALUE, i) > 0);
        }
        assertEquals(7, RouterRates.cost(10, 4));
    }
    @Test void adaptiveThresholdsUseElapsedTicks() {
        int[] at = {0, 40, 100, 300, 1200, 3600};
        int[] rate = {2, 4, 10, 20, 40, 80};
        for (int i = 1; i < at.length; i++) {
            assertEquals(rate[i-1], RouterRates.interval(2, at[i] - 1, false));
            assertEquals(rate[i], RouterRates.interval(2, at[i], false));
        }
    }
    @Test void synchronizedRatesStayOnPhaseAndNeverAccelerate() {
        for (int base = 1; base < 128; base++) for (int idle = 0; idle <= 4000; idle += 17) {
            int rate = RouterRates.interval(base, idle, true);
            assertTrue(rate >= base);
            assertEquals(0, rate % base);
            assertTrue(rate <= RouterRates.interval(base, idle, false));
        }
    }
    @Test void adaptiveRespectsHostEcoIntervalAndSyncPhase() {
        assertEquals(100, RouterRates.interval(20, 3600, false, 100));
        assertEquals(100, RouterRates.interval(20, 0, true, 100));
        assertEquals(108, RouterRates.interval(12, 3600, true, 100));
        assertEquals(80, RouterRates.interval(2, 3600, false, 20));
        assertEquals(12, RouterRates.interval(12, 0, true, 12));
        assertEquals(Integer.MAX_VALUE, RouterRates.interval(12, 0, true, Integer.MAX_VALUE));
    }

    @Test void feedingThresholdsHandleOddNutritionAndFullHunger() {
        assertFalse(RouterRates.hungry(0, 0, 5));
        assertFalse(RouterRates.hungry(1, 20, 5));
        assertFalse(RouterRates.hungry(1, 10, 0));
        assertTrue(RouterRates.hungry(1, 19, 5));
        assertFalse(RouterRates.hungry(2, 18, 5));
        assertTrue(RouterRates.hungry(2, 17, 5));
        assertFalse(RouterRates.hungry(3, 16, 5));
        assertTrue(RouterRates.hungry(3, 15, 5));
        assertFalse(RouterRates.hungry(2, 0, Integer.MAX_VALUE));
    }
}
