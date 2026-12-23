package io.github.xieshzai233.routerlogistics.module.world;

import java.util.Map;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;

final class LightBudget {
    static final int COST = 5;
    static final int POINTS = 16;
    private LightBudget() {}

    // Module execution and end-of-tick maintenance can run in either order.
    static final class Tick {
        private long last = Long.MIN_VALUE;

        boolean begin(long now) {
            if (last == now) return false;
            last = now;
            return true;
        }
    }

    // Leave one tick for another router which ticks later in the same level.
    static boolean expired(long last, long now) {
        return last < now - 1 || last > now;
    }

    static <S> int refresh(Map<S, Long> owners, long now, ToIntFunction<S> brightness, Consumer<S> onExpiry) {
        int best = 0;
        var it = owners.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            var source = entry.getKey();
            if (expired(entry.getValue(), now)) {
                it.remove();
                onExpiry.accept(source);
            } else {
                best = Math.max(best, brightness.applyAsInt(source));
            }
        }
        return best;
    }
}
