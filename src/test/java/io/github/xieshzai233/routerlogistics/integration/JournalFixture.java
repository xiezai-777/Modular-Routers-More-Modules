package io.github.xieshzai233.routerlogistics.integration;

import net.minecraft.nbt.CompoundTag;

/** Exercise real journal mutations from read-only diagnostic tests without exposing them at runtime. */
public final class JournalFixture {
    private JournalFixture() {}
    public static void appendPending(CompoundTag state, CompoundTag entry) { TransferJournal.appendPending(state, entry); }
    public static boolean archive(CompoundTag state, int index) { return TransferJournal.archive(state, index); }
}
