package io.github.xieshzai233.routerlogistics.diagnostics;

import java.util.IdentityHashMap;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import net.minecraft.world.item.ItemStack;

/** Server-thread observations of real transfer attempts. Never persisted or used to drive a module. */
public final class RouterActivity {
    public interface Host {
        RouterActivity mrmm$activity();
        boolean mrmm$active();
    }

    // Enabled only when Jade registers its common provider. No Jade types in the execution path.
    private static boolean enabled;
    static void enable() { enabled = true; }

    public enum Outcome { MOVED, IDLE, CONTAINER, TARGET, UNAVAILABLE, LIMIT, PRESSURE, REGULATED }
    static final class Sample {
        Outcome outcome;
        int amount;
        long tick;

        void update(Outcome outcome, int amount, long tick) {
            this.outcome = outcome;
            this.amount = amount;
            this.tick = tick;
        }

        boolean recent(long now, int interval) {
            return now >= tick && now - tick <= Math.max(40L, 2L * interval);
        }
    }

    // Each router owns at most one entry per installed module. Recompiling drops the table.
    private final IdentityHashMap<ItemStack, Sample> samples = new IdentityHashMap<>();
    Sample get(ItemStack stack) { return samples.get(stack); }

    // Beams are independent of the opt-in Jade samples.
    private TransferPulse pulses;
    boolean shouldPulse(long endpoint, long now) {
        if (pulses == null) pulses = new TransferPulse();
        return pulses.ready(endpoint, now);
    }

    public static void record(ModularRouterBlockEntity router, ItemStack module, Outcome outcome, int amount) {
        if (!enabled || !(router instanceof Host host) || router.isRemoved() || router.getLevel() == null) return;
        host.mrmm$activity().samples.computeIfAbsent(module, ignored -> new Sample())
                .update(outcome, amount, router.nonNullLevel().getGameTime());
    }

    public static void transferred(ModularRouterBlockEntity router, ItemStack module, int amount) {
        record(router, module, amount > 0 ? Outcome.MOVED : Outcome.IDLE, amount);
    }
}
