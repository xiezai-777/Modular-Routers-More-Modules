package io.github.xieshzai233.routerlogistics.integration;

final class CopierOrder {
    private static final int SLOTS = 14;
    private CopierOrder() {}

    static <T> boolean upgradeAllocated(T item, int first, int end, java.util.function.IntFunction<T> planned) {
        for (int slot = first; slot < end; slot++) if (planned.apply(slot) == item) return true;
        return false;
    }

    // Existing equipment, detached augments, main inventory, then hotbar.
    static int materialIndex(int step, int size) {
        if (step < SLOTS) return step;
        int extras = size - SLOTS - 36;
        return step < SLOTS + extras ? step + 36 : step - extras;
    }

}
