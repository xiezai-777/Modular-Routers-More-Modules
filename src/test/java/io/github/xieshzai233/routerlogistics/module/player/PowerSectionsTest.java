package io.github.xieshzai233.routerlogistics.module.player;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class PowerSectionsTest {
    @Test void missingCuriosDoesNotKeepAnOtherwiseDisabledChargerRunning() {
        int saved = PlayerPowerSettings.CURIOS;
        assertEquals(0, PlayerPowerSettings.active(saved, false));
        assertEquals(saved, PlayerPowerSettings.active(saved, true));
        assertEquals(PlayerPowerSettings.EQUIPMENT,
                PlayerPowerSettings.active(saved | PlayerPowerSettings.EQUIPMENT, false));
        assertEquals(0, PlayerPowerSettings.active(0, true));
    }
}
