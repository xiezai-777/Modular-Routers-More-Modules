package io.github.xieshzai233.routerlogistics.module.fluid;

import io.github.xieshzai233.routerlogistics.integration.SettingsStore;
import io.github.xieshzai233.routerlogistics.integration.TransferJournal;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Keep legacy balances as evidence: any old stack may be a fragment of a prior split. */
public final class FluidRemainder {
    public static final String LEGACY = "held_fluid";
    public static final String RETURN_ONLY = "fluid_to_return";

    private FluidRemainder() {}

    static boolean canRun(int count) {
        return count == 1;
    }

    // A module owns a single return balance. Never debit another target while it is occupied.
    public static boolean canStart(CompoundTag state) {
        return !TransferJournal.blocked(state) && !state.contains(RETURN_ONLY);
    }

    static boolean canReturn(int count, int maxStackSize, CompoundTag state) {
        return canRun(count) && maxStackSize == 1 && !TransferJournal.blocked(state) && state.contains(RETURN_ONLY);
    }

    /** Forge 1.20.1 reads uppercase "Amount". Never retain the original request alongside the balance. */
    static void storeAmount(CompoundTag state, CompoundTag template, int amount) {
        if (amount <= 0) { state.remove(RETURN_ONLY); return; }
        var balance = template.copy();
        balance.remove("amount");
        balance.putInt("Amount", amount);
        state.put(RETURN_ONLY, balance);
    }

    /** In older saves the uppercase override is the balance, while lowercase can still be the full request. */
    public static long storedAmount(CompoundTag balance) {
        return balance.contains("Amount", Tag.TAG_ANY_NUMERIC) ? balance.getLong("Amount") : balance.getLong("amount");
    }

    static CompoundTag forDecoding(CompoundTag sample) {
        if (sample.contains("Amount") && !sample.contains("Amount", Tag.TAG_ANY_NUMERIC)) return null;
        long amount = storedAmount(sample);
        if (amount <= 0 || amount > Integer.MAX_VALUE) return null;
        var normalized = sample.copy();
        for (String key : new String[]{"amount", "stage", "extracted", "delivered", "initial_refund", "quota", "origin"})
            normalized.remove(key);
        normalized.putInt("Amount", (int) amount);
        return normalized;
    }

    static void addNotes(net.minecraft.world.item.ItemStack stack, java.util.List<net.minecraft.network.chat.Component> lines) {
        var state = SettingsStore.state(stack);
        for (String key : new String[]{LEGACY, RETURN_ONLY}) {
            var sample = state.getCompound(key);
            if (!sample.isEmpty()) lines.add(net.minecraft.network.chat.Component.translatable(
                    "item.mr_more_modules.fluid_distribution_module." + (key.equals(LEGACY) ? "legacy_balance" : "return_balance"),
                    storedAmount(sample), sample.getString("FluidName")).withStyle(net.minecraft.ChatFormatting.YELLOW));
        }
    }

    static void tryReturn(me.desht.modularrouters.block.tile.ModularRouterBlockEntity router,
                          net.minecraft.server.level.ServerLevel level, net.minecraft.world.item.ItemStack stack, CompoundTag state) {
        if (!canReturn(stack.getCount(), stack.getMaxStackSize(), state)) return;
        var sample = state.getCompound(RETURN_ONLY);
        var balance = io.github.xieshzai233.routerlogistics.logic.TransferProbe.read(io.github.xieshzai233.routerlogistics.logic.TransferProbe.Op.FLUID_REMAINDER_DECODING, () -> {
            var normalized = forDecoding(sample);
            return normalized == null ? net.minecraftforge.fluids.FluidStack.EMPTY
                    : net.minecraftforge.fluids.FluidStack.loadFluidStackFromNBT(normalized);
        }, net.minecraftforge.fluids.FluidStack.EMPTY);
        if (balance.isEmpty()) return;
        var buffer = io.github.xieshzai233.routerlogistics.logic.TransferProbe.read(io.github.xieshzai233.routerlogistics.logic.TransferProbe.Op.REFUND_BUFFER, () -> FluidTransfer.buffer(router), null);
        if (buffer == null) return;
        var origin = TransferJournal.origin(router);
        var result = io.github.xieshzai233.routerlogistics.logic.FluidPass.refund(balance.getAmount(),
                amount -> buffer.fill(new net.minecraftforge.fluids.FluidStack(balance, amount), net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE),
                amount -> buffer.fill(new net.minecraftforge.fluids.FluidStack(balance, amount), net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE));
        storeAmount(state, sample, (int) Math.min(Integer.MAX_VALUE, result.remaining()));
        if (result.fault() != null) TransferJournal.fault(router, state, origin, null, null,
                me.desht.modularrouters.item.module.FluidModule1.FluidDirection.IN, "fluid",
                io.github.xieshzai233.routerlogistics.logic.TransferSettlement.Stage.REFUND_UNKNOWN,
                sample::copy, result.uncertainOffer(), result.fault());
    }

    static void store(CompoundTag state, Tag remainder) {
        if (remainder instanceof CompoundTag compound && compound.isEmpty()) state.remove(RETURN_ONLY);
        else state.put(RETURN_ONLY, remainder.copy());
    }
}
