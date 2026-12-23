package io.github.xieshzai233.routerlogistics.diagnostics;

import java.util.HashMap;
import java.util.Map;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import me.desht.modularrouters.core.ModItems;
import me.desht.modularrouters.logic.ModuleTarget;
import me.desht.modularrouters.logic.settings.RelativeDirection;
import me.desht.modularrouters.util.BeamData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Cosmetic only. MR batches and sends the empty-stack beams at the end of its module pass. */
public final class TransferPulse {
    static final int DURATION = 4;
    static final int INTERVAL = 8;
    private final Map<Long, Long> last = new HashMap<>();

    boolean ready(long endpoint, long now) {
        Long previous = last.get(endpoint);
        if (previous != null && previous <= now && now - previous < INTERVAL) return false;
        last.values().removeIf(tick -> tick > now || now - tick >= INTERVAL);
        last.put(endpoint, now);
        return true;
    }

    // MR's beam packet stores each relative coordinate in one signed byte.
    static boolean fits(int x, int y, int z) {
        return x >= Byte.MIN_VALUE && x <= Byte.MAX_VALUE
                && y >= Byte.MIN_VALUE && y <= Byte.MAX_VALUE
                && z >= Byte.MIN_VALUE && z <= Byte.MAX_VALUE;
    }

    public static void sent(ModularRouterBlockEntity router, ModuleTarget target, boolean inbound) {
        if (router.isRemoved() || !(router.getLevel() instanceof ServerLevel level)
                || !(router instanceof RouterActivity.Host host)
                || router.getUpgradeCount(ModItems.MUFFLER_UPGRADE.get()) >= 2) return;
        BlockPos start = router.getBlockPos();
        BlockPos end = target != null && target.isSameWorld(level) ? target.gPos.pos() : null;
        if (start.equals(end)) return;
        int color = inbound ? 0x6080FF : 0xFF8000;
        if (end == null || !fits(end.getX() - start.getX(), end.getY() - start.getY(), end.getZ() - start.getZ())) {
            // Sender Mk3's short local beam. Never broadcast a player's position or a foreign coordinate.
            end = start.relative(router.getAbsoluteFacing(RelativeDirection.FRONT));
            color = 0x800080;
        }
        if (host.mrmm$activity().shouldPulse(end.asLong(), level.getGameTime())) {
            router.addItemBeam(new BeamData.Builder(start, end, DURATION, color).build());
        }
    }
}
