package io.github.xieshzai233.routerlogistics.module.fluid;

import io.github.xieshzai233.routerlogistics.integration.TransferJournal;

import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

import io.github.xieshzai233.routerlogistics.logic.TransferProbe;
import io.github.xieshzai233.routerlogistics.logic.TransferSettlement;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import me.desht.modularrouters.item.module.FluidModule1.FluidDirection;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;

public final class FluidTransfer {
    private FluidTransfer() {}

    /** Capture the slot before capability lookup, which may itself invoke another mod. */
    static IFluidHandler buffer(ModularRouterBlockEntity router) {
        var original = router.getBufferItemStack();
        var handle = net.minecraftforge.fluids.FluidUtil.getFluidHandler(original);
        var item = handle.orElse(null);
        if (item == null || original.isEmpty() || router.isRemoved() || original != router.getBufferItemStack()) return null;
        var slot = new BufferSlot<>(original, () -> router.isRemoved() || !handle.isPresent() ? null : router.getBufferItemStack(),
                item::getContainer, router::setBufferItemStack);
        return new IFluidHandler() {
            public int getTanks() { return slot.current() ? item.getTanks() : 0; }
            public FluidStack getFluidInTank(int index) { return slot.current() ? item.getFluidInTank(index) : FluidStack.EMPTY; }
            public int getTankCapacity(int index) { return slot.current() ? item.getTankCapacity(index) : 0; }
            public boolean isFluidValid(int index, FluidStack stack) { return slot.current() && item.isFluidValid(index, stack); }
            public int fill(FluidStack stack, FluidAction action) {
                return slot.invoke(action.execute(), () -> item.fill(stack, action), 0);
            }
            public FluidStack drain(FluidStack stack, FluidAction action) {
                return slot.invoke(action.execute(), () -> item.drain(stack, action), FluidStack.EMPTY);
            }
            public FluidStack drain(int max, FluidAction action) {
                return slot.invoke(action.execute(), () -> item.drain(max, action), FluidStack.EMPTY);
            }
        };
    }

    /** A stale slot rejects before any write. A change during a write is an uncertain settlement. */
    static final class BufferSlot<S> {
        private S expected;
        private final Supplier<S> live, container;
        private final Consumer<S> replace;

        BufferSlot(S expected, Supplier<S> live, Supplier<S> container, Consumer<S> replace) {
            this.expected = expected;
            this.live = live;
            this.container = container;
            this.replace = replace;
        }

        boolean current() { return expected == live.get(); }

        <T> T invoke(boolean execute, Supplier<T> call, T rejected) {
            if (!current()) return rejected;
            if (!execute) return call.get();
            try {
                return call.get();
            } finally {
                // A handler may replace its own container (e.g. a bucket), even on failure.
                // Never publish that result over a different item installed by a callback.
                S updated = java.util.Objects.requireNonNull(container.get(), "Null fluid container");
                if (!current()) throw new IllegalStateException("Router buffer changed during fluid transfer");
                expected = updated;
                replace.accept(updated);
                if (!current()) throw new IllegalStateException("Router buffer changed during container update");
            }
        }
    }

    static FluidStack sample(IFluidHandler source, int max, Predicate<FluidStack> filter,
                             java.util.function.ToIntFunction<FluidStack> capacity) {
        return TransferProbe.read(TransferProbe.Op.FLUID_TRANSFER_SIMULATION, () -> {
            for (int i = 0; i < source.getTanks(); i++) {
                var contents = source.getFluidInTank(i);
                if (contents == null || contents.isEmpty() || !filter.test(contents)) continue;
                var candidate = source.drain(new net.minecraftforge.fluids.FluidStack(contents, max), FluidAction.SIMULATE);
                if (candidate == null || candidate.isEmpty() || candidate.getAmount() > max
                        || !contents.isFluidEqual(candidate)) continue;
                int room = capacity.applyAsInt(candidate.copy());
                if (room > 0 && room <= candidate.getAmount()) return new net.minecraftforge.fluids.FluidStack(candidate, room);
            }
            return FluidStack.EMPTY;
        }, FluidStack.EMPTY);
    }

    static int move(ModularRouterBlockEntity router, CompoundTag state, String target, String pauseKey,
                    FluidDirection direction, IFluidHandler source, IFluidHandler destination,
                    int max, Predicate<FluidStack> filter, net.minecraft.world.item.ItemStack module) {
        var request = sample(source, max, filter, batch -> destination.fill(batch, FluidAction.SIMULATE));
        return execute(router, state, target, pauseKey, direction, source, destination, request, false, module);
    }

    static int execute(ModularRouterBlockEntity router, CompoundTag state, String target, String pauseKey,
                       FluidDirection direction, IFluidHandler source, IFluidHandler destination,
                       FluidStack request, boolean world, net.minecraft.world.item.ItemStack module) {
        if (!FluidRemainder.canStart(state) || request.isEmpty() || !FluidRemainder.canRun(module.getCount())) return 0;
        var template = TransferProbe.read(TransferProbe.Op.RETURN_BALANCE_ENCODING, () -> request.writeToNBT(new CompoundTag()), null);
        if (template == null) return 0;
        // Never attach new spendable volume to an item that can be split.
        if (module.getMaxStackSize() != 1) return 0;
        var origin = TransferJournal.origin(router);
        return settle(state, template, () -> TransferSettlement.move(request, FluidStack::getAmount, FluidStack::isFluidEqual,
                batch -> source.drain(batch, FluidAction.EXECUTE), batch -> destination.fill(batch, FluidAction.EXECUTE),
                batch -> world && direction == FluidDirection.IN ? 0 : source.fill(batch, FluidAction.EXECUTE),
                (stack, amount) -> new FluidStack(stack, amount.intValue())),
                result -> TransferJournal.settlementFault(router, state, origin, pauseKey, target, direction, "fluid",
                        result, stack -> stack.writeToNBT(new CompoundTag())), charge -> router.transferredFluid(charge, direction),
                () -> {
                    var facts = origin.get();
                    facts.putString("target", target == null ? "" : target);
                    facts.putString("direction", direction.name());
                    facts.putLong("tick", router.nonNullLevel().getGameTime());
                    return facts;
                });
    }

    public static <S> int settle(CompoundTag state, CompoundTag template, Supplier<TransferSettlement.Result<S>> operation,
                          Consumer<TransferSettlement.Result<S>> journal, java.util.function.IntConsumer charge,
                          Supplier<CompoundTag> origin) {
        if (!FluidRemainder.canStart(state)) return 0;
        return TransferJournal.settle(state, operation, result -> {
            var pending = result.pending();
            if (pending.stage() == TransferSettlement.Stage.REFUND_REFUSED) {
                FluidRemainder.storeAmount(state, template, (int) pending.amount());
                var balance = state.getCompound(FluidRemainder.RETURN_ONLY);
                balance.putString("stage", pending.stage().name());
                balance.putLong("extracted", result.extracted());
                balance.putLong("delivered", result.delivered());
                balance.putLong("initial_refund", result.refunded());
                balance.putLong("quota", result.quotaCharge());
                balance.put("origin", origin.get());
            } else {
                journal.accept(result);
            }
        }, charge);
    }
}
