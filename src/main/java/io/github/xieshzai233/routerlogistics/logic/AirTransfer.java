package io.github.xieshzai233.routerlogistics.logic;

/** PneumaticCraft stores compressed air in mL, with pressure = air / volume. */
public final class AirTransfer {
    public static final int PER_RUN = 1_000;

    public static final int BONUS_PER_UPGRADE = 150;
    public static final int MAX_UPGRADES = 35;

    public static int limit(int upgrades) {
        return PER_RUN + BONUS_PER_UPGRADE * net.minecraft.util.Mth.clamp(upgrades, 0, MAX_UPGRADES);
    }

    private AirTransfer() {}

    public static boolean accepts(String namespace, String path, int count) {
        return count == 1 && "pneumaticcraft".equals(namespace)
                && ("air_canister".equals(path) || "reinforced_air_canister".equals(path));
    }

    /** Each operation holds only the ports for this pass. Air is never accumulated on the module. */
    public record Batch(SourceTransfer.Port buffer, int buffered, SourceTransfer.Port machine,
                        int stored, SourceTransfer.Move move) {
        public SourceTransfer.Result execute(boolean inbound) {
            return inbound ? SourceTransfer.execute(machine, stored, buffer, buffered, move)
                    : SourceTransfer.execute(buffer, buffered, machine, stored, move);
        }
    }

    public static final int DEFAULT_PRESSURE = 450; // hundredths of a bar
    public static final int MAX_PRESSURE = 10_000;

    // The integer plan assumes PNC's pressure = air / volume. Reject inconsistent third-party readings.
    public static boolean pressureAllows(boolean inbound, float measured, int stored, int volume, float danger, int threshold) {
        if (!Float.isFinite(measured) || volume <= 0 || stored < 0 || !Float.isFinite(danger) || danger <= 0
                || Math.abs(measured - (float) stored / volume) > Math.ulp(measured) * 2) return false;
        if (!inbound && measured >= danger) return false;
        return threshold < 0 || (inbound ? measured > threshold / 100f : measured < threshold / 100f);
    }

    public static SourceTransfer.Move regulated(boolean inbound, int tank, int tankCapacity, int stored,
            int volume, float danger, int upgrades, int hundredths) {
        return regulated(inbound, tank, tankCapacity, stored, volume, danger, upgrades, hundredths, -1);
    }

    public static SourceTransfer.Move regulated(boolean inbound, int tank, int tankCapacity, int stored,
            int volume, float danger, int upgrades, int hundredths, int cap) {
        int budget = cap == -1 ? limit(upgrades) : Math.min(cap, limit(upgrades));
        int safe = capacity(volume, danger);
        if (hundredths < 0) return limited(inbound, tank, tankCapacity, stored, safe, budget);
        if (safe <= 0 || hundredths > MAX_PRESSURE || stored < 0) return null;
        long product = (long) volume * hundredths;
        if (!inbound) return limited(false, tank, tankCapacity, stored, (int) Math.min(safe, product / 100), budget);
        // Round the reserve up and the fill limit down. Avoid float rounding at the boundary.
        long available = stored - (product + 99) / 100;
        if (available <= 0) return null;
        return SourceTransfer.plan(stored, Math.max(stored, safe), tank, tankCapacity,
                (int) Math.min(available, budget));
    }

    public static int capacity(int volume, float pressure) {
        if (volume <= 0 || !Float.isFinite(pressure) || pressure <= 0) return 0;
        return (int) Math.floor((double) volume * pressure);
    }

    public static SourceTransfer.Move plan(boolean inbound, int tank, int tankCapacity, int machine, int safeCapacity) {
        return plan(inbound, tank, tankCapacity, machine, safeCapacity, 0);
    }

    public static SourceTransfer.Move plan(boolean inbound, int tank, int tankCapacity, int machine, int safeCapacity,
                                           int upgrades) {
        return limited(inbound, tank, tankCapacity, machine, safeCapacity, limit(upgrades));
    }

    private static SourceTransfer.Move limited(boolean inbound, int tank, int tankCapacity, int machine, int safeCapacity,
                                               int limit) {
        // A machine above its danger threshold can still be drained. Never create a vacuum.
        if (safeCapacity <= 0 || tank < 0 || machine < 0) return null;
        return inbound
                ? SourceTransfer.plan(machine, Math.max(machine, safeCapacity), tank, tankCapacity, limit)
                : SourceTransfer.plan(tank, tankCapacity, machine, safeCapacity, limit);
    }
}
