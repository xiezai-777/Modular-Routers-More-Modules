package io.github.xieshzai233.routerlogistics.integration;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AdaptiveStatusTest {
    private record Rates(int mrmm$baseInterval, int mrmm$currentInterval, int mrmm$idleSeconds)
            implements AdaptiveStatus.Metrics {}

    @Test void sendsInitialStateThenOnlyChangesIncludingRemoval() {
        var empty = AdaptiveStatus.snapshot(7, 123L, null);
        var running = AdaptiveStatus.snapshot(7, 123L, new Rates(10, 40, 60));
        var later = AdaptiveStatus.snapshot(7, 123L, new Rates(10, 40, 61));
        assertFalse(empty.shouldSend(null));
        assertTrue(running.shouldSend(null));
        assertTrue(running.shouldSend(empty));
        assertFalse(running.shouldSend(AdaptiveStatus.snapshot(7, 123L, new Rates(10, 40, 60))));
        assertTrue(later.shouldSend(running));
        assertTrue(empty.shouldSend(later));
        assertEquals(empty, AdaptiveStatus.snapshot(7, 123L, new Rates(10, 0, 60)));
        assertFalse(empty.shouldSend(empty));
    }

    @Test void ignoresUpdatesForOtherMenusOrRouters() {
        var status = new AdaptiveStatus(3, -43L, 20, 40, 90);
        assertTrue(status.matches(3, -43L));
        assertFalse(status.matches(2, -43L));
        assertFalse(status.matches(3, 43L));
    }

    @Test void wireFormatPreservesFullIntervalsAndPackedPositions() {
        var status = new AdaptiveStatus(99, Long.MIN_VALUE + 1, 12, 65536, 32767);
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            status.write(buf);
            assertEquals(status, AdaptiveStatus.read(buf));
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }
}
