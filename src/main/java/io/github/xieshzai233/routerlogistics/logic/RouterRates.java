package io.github.xieshzai233.routerlogistics.logic;

/** Rules shared by server execution and tests. No resource transfer goes through the cost discount. */
public final class RouterRates {
    private RouterRates() {}
    public static int savings(int count) {
        return switch (net.minecraft.util.Mth.clamp(count, 0, 4)) {
            case 1 -> 15;
            case 2 -> 25;
            case 3 -> 32;
            case 4 -> 37;
            default -> 0;
        };
    }
    public static int cost(int fee, int count) {
        return fee <= 0 ? 0 : (int) (((long) fee * (100 - savings(count)) + 99) / 100);
    }
    public static int interval(int base, int idle, boolean synced) {
        return adaptive(base, idle, synced, 80);
    }
    public static int remoteCost(int discounted, boolean remote, double multiplier) {
        if (!remote || discounted <= 0) return Math.max(0, discounted);
        if (!Double.isFinite(multiplier) || multiplier < 0) return Integer.MAX_VALUE;
        if (multiplier == 1) return discounted;
        // Decimal TOML rates (e.g. 1.1 × 100) must not round up a floating-point artifact.
        var scaled = java.math.BigDecimal.valueOf(multiplier).multiply(java.math.BigDecimal.valueOf(discounted));
        return scaled.min(java.math.BigDecimal.valueOf(Integer.MAX_VALUE))
                .setScale(0, java.math.RoundingMode.CEILING).intValueExact();
    }
    public static int adaptive(int base, int idle, boolean synced, int maximum) {
        int stage = idle >= 3600 ? maximum : idle >= 1200 ? 40 : idle >= 300 ? 20
                : idle >= 100 ? 10 : idle >= 40 ? 4 : 0;
        int interval = Math.max(base, Math.min(maximum, stage));
        return synced && base > 0 ? (interval / base) * base : interval;
    }
    /** Respect MR's eco interval while keeping synchronized routers on their original phase. */
    public static int interval(int base, int idle, boolean synced, int hostInterval) {
        return interval(base, idle, synced, hostInterval, 80);
    }
    public static int interval(int base, int idle, boolean synced, int hostInterval, int maximum) {
        int adaptive = adaptive(base, idle, synced, maximum);
        if (adaptive >= hostInterval) return adaptive;
        if (!synced || base <= 0) return hostInterval;
        long aligned = ((long) hostInterval + base - 1) / base * base;
        return (int) Math.min(Integer.MAX_VALUE, aligned);
    }

    public static boolean hungry(int mode, int food, int nutrition) {
        int missing = 20 - food;
        if (missing <= 0 || nutrition <= 0) return false;
        return switch (mode) {
            case 1 -> true;
            case 2 -> missing >= (nutrition + 1L) / 2;
            case 3 -> missing >= nutrition;
            default -> false;
        };
    }
}
