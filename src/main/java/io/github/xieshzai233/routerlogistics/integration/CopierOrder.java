package io.github.xieshzai233.routerlogistics.integration;

final class CopierOrder {
    private static final int SLOTS = 14;
    private CopierOrder() {}

    // Existing equipment, detached augments, main inventory, then hotbar.
    static int materialIndex(int step, int size) {
        if (step < SLOTS) return step;
        int extras = size - SLOTS - 36;
        return step < SLOTS + extras ? step + 36 : step - extras;
    }

}
