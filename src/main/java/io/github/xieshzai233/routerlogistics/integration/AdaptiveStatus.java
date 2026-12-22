package io.github.xieshzai233.routerlogistics.integration;

import net.minecraft.world.inventory.DataSlot;

public final class AdaptiveStatus {
    private AdaptiveStatus() {}
    public interface Metrics {
        int mrmm$get(int index);
        void mrmm$sync(int index, int value);
    }
    public static void data(Metrics metrics, java.util.function.Consumer<DataSlot> add) {
        for (int i = 0; i < 3; i++) {
            final int index = i;
            add.accept(new DataSlot() {
                @Override public int get() { return Math.min(32767, metrics.mrmm$get(index)); }
                @Override public void set(int value) { metrics.mrmm$sync(index, value); }
            });
        }
    }
}
