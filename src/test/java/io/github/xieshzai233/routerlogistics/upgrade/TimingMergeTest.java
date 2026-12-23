package io.github.xieshzai233.routerlogistics.upgrade;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class TimingMergeTest {
    @Test void timingDefaultsAndIndependentEditsAreStable() {
        assertEquals(new TimingSettings(0, 20), TimingSettings.DEFAULT);
        assertEquals(new TimingSettings(0, TimingSettings.MAX_TICKS), new TimingSettings(-2, Integer.MAX_VALUE));
        var current = new TimingSettings(10, 40);
        var edited = TimingEdit.merge(current, TimingEdit.DELAY, new TimingSettings(10, 20), new TimingSettings(15, 20));
        assertEquals(new TimingSettings(15, 40), edited.values());
        assertFalse(edited.conflict());
        var conflict = TimingEdit.merge(current, TimingEdit.DELAY, TimingSettings.DEFAULT, new TimingSettings(15, 20));
        assertEquals(current, conflict.values());
        assertTrue(conflict.conflict());
    }
}
