package io.github.xieshzai233.routerlogistics.integration;

import static org.junit.jupiter.api.Assertions.*;
import io.github.xieshzai233.routerlogistics.logic.TransferSettlement.Stage;
import io.github.xieshzai233.routerlogistics.logic.TransferSettlement;
import java.io.*;
import java.util.UUID;
import me.desht.modularrouters.item.module.FluidModule1.FluidDirection;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;

class InterruptedTransferTest {
    static CompoundTag reload(CompoundTag state) throws IOException {
        var bytes = new ByteArrayOutputStream();
        NbtIo.write(state, new DataOutputStream(bytes));
        return NbtIo.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
    }

    @Test void pendingSurvivesBackoffAndTwoReloads() throws IOException {
        var state = new CompoundTag();
        var entry = TransferJournal.describe("nether/123/up", FluidDirection.IN,
                "fluid", Stage.DELIVERY_UNKNOWN, CompoundTag::new, 250, 10);
        TransferJournal.appendPending(state, entry);
        state = reload(reload(state));
        assertFalse(FluidRemainder.canStart(state));
        assertTrue(TransferPause.resolve(state, entry.getUUID("id"), TransferPause.Decision.ARCHIVE,
                UUID.randomUUID(), 10000));
        assertTrue(FluidRemainder.canStart(reload(state)));
        assertFalse(TransferPause.resolve(state, entry.getUUID("id"), TransferPause.Decision.ARCHIVE,
                UUID.randomUUID(), 10001));
        assertTrue(ModuleDataPolicy.hasProtectedState(state));
    }

}
