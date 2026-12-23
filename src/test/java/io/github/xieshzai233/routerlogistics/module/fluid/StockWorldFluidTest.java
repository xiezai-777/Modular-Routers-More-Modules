package io.github.xieshzai233.routerlogistics.module.fluid;

import static org.junit.jupiter.api.Assertions.*;

import io.github.xieshzai233.routerlogistics.logic.TransferSettlement;
import org.junit.jupiter.api.Test;

class StockWorldFluidTest {
    @Test void worldOperationsRequireAWholeBucketOfAllowance() {
        assertFalse(WorldFluidTransfer.wholeBucketFits(999));
        assertTrue(WorldFluidTransfer.wholeBucketFits(1000));
        assertTrue(WorldFluidTransfer.wholeBucketFits(1001));
    }

    @Test void rejectedPlacementRefundsButUnconfirmedPlacementIsNeverReplayed() {
        var rejected = TransferSettlement.move(1000L, n -> n, (a, b) -> true,
                n -> n, n -> 0, n -> n, (n, size) -> size);
        assertEquals(1000, rejected.refunded());
        assertEquals(0, rejected.delivered());
        assertEquals(0, rejected.quotaCharge());
        var unknown = TransferSettlement.move(1000L, n -> n, (a, b) -> true, n -> n,
                n -> { throw new IllegalStateException("outcome unknown"); },
                n -> fail("unconfirmed world placement cannot be refunded"), (n, size) -> size);
        assertEquals(1000, unknown.quotaCharge());
        assertEquals(0, unknown.delivered());
    }
}
