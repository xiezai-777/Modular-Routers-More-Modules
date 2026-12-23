package io.github.xieshzai233.routerlogistics.compat.mekanism;

import io.github.xieshzai233.routerlogistics.transfer.CapabilityLease;
import io.github.xieshzai233.routerlogistics.logic.TransferProbe;
import io.github.xieshzai233.routerlogistics.logic.TransferSettlement;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import mekanism.api.Action;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.ChemicalType;
import mekanism.api.chemical.IChemicalHandler;
import mekanism.api.chemical.gas.GasStack;
import mekanism.api.chemical.gas.attribute.GasAttributes;
import mekanism.common.capabilities.Capabilities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.ICapabilityProvider;

/** Mekanism 10.4 exposes one capability per chemical family. Only scan order is shared. */
final class ChemicalTankSlot {
    private record Tank(IChemicalHandler<?, ?> handler, int index) {}
    private final List<Tank> tanks = new ArrayList<>();
    private final EnumMap<ChemicalType, IChemicalHandler<?, ?>> handlers = new EnumMap<>(ChemicalType.class);
    private final BooleanSupplier current;
    private final List<CapabilityLease<?>> leases = new ArrayList<>();

    private ChemicalTankSlot(ICapabilityProvider provider, Direction side, BooleanSupplier current) {
        this.current = () -> current.getAsBoolean() && leases.stream().allMatch(CapabilityLease::current);
        add(ChemicalType.GAS, provider.getCapability(Capabilities.GAS_HANDLER, side), current);
        add(ChemicalType.INFUSION, provider.getCapability(Capabilities.INFUSION_HANDLER, side), current);
        add(ChemicalType.PIGMENT, provider.getCapability(Capabilities.PIGMENT_HANDLER, side), current);
        add(ChemicalType.SLURRY, provider.getCapability(Capabilities.SLURRY_HANDLER, side), current);
    }

    private void add(ChemicalType family, net.minecraftforge.common.util.LazyOptional<? extends IChemicalHandler<?, ?>> handle,
                     BooleanSupplier owner) {
        var lease = CapabilityLease.bind(handle, owner);
        if (lease == null) return;
        leases.add(lease);
        var handler = lease.value();
        handlers.put(family, handler);
        int count = handler.getTanks();
        for (int i = 0; i < count; i++) tanks.add(new Tank(handler, i));
    }

    private ChemicalTankSlot available() {
        return tanks.isEmpty() || !current.getAsBoolean() ? null : this;
    }

    static ChemicalTankSlot at(Level level, BlockPos pos, Direction face) {
        if (!CapabilityLease.loaded(level, pos)) return null;
        var block = level.getBlockEntity(pos);
        return block == null ? null : new ChemicalTankSlot(block, face,
                () -> CapabilityLease.installed(level, pos, block)).available();
    }

    static ChemicalTankSlot installed(ModularRouterBlockEntity router) {
        return TransferProbe.read(TransferProbe.Op.INSTALLED_CHEMICAL_TANK, () -> {
            ItemStack stack = router.getBufferItemStack();
            if (stack.isEmpty() || stack.getCount() != 1) return null;
            return new ChemicalTankSlot(stack, null, () -> !router.isRemoved()
                    && router.getBufferItemStack() == stack && stack.getCount() == 1).available();
        }, null);
    }

    static ChemicalTankSlot onCopy(ItemStack copy) {
        return TransferProbe.read(TransferProbe.Op.STAGED_CHEMICAL_TANK, () -> copy.isEmpty() || copy.getCount() != 1
                ? null : new ChemicalTankSlot(copy, null, () -> true).available(), null);
    }

    int getChemicalTanks() { return current.getAsBoolean() ? tanks.size() : 0; }
    ChemicalStack<?> getChemicalInTank(int slot) {
        Tank tank = tanks.get(slot);
        return invoke(Action.SIMULATE, () -> tank.handler.getChemicalInTank(tank.index), GasStack.EMPTY);
    }

    private ChemicalStack<?> invoke(Action action, Supplier<ChemicalStack<?>> operation, ChemicalStack<?> rejected) {
        if (action.execute()) return TransferSettlement.guardedWrite(current, operation, rejected);
        if (!current.getAsBoolean()) return rejected;
        var result = operation.get();
        return current.getAsBoolean() ? result : rejected;
    }

    ChemicalStack<?> extractChemical(int slot, long amount, Action action) {
        Tank tank = tanks.get(slot);
        return invoke(action, () -> tank.handler.extractChemical(tank.index, amount, action), GasStack.EMPTY);
    }

    // Java cannot express the link between a chemical family enum and the handler's stack parameter.
    @SuppressWarnings({"rawtypes", "unchecked"})
    ChemicalStack<?> insertChemical(ChemicalStack<?> stack, Action action) {
        IChemicalHandler handler = handlers.get(ChemicalType.getTypeFor(stack));
        return handler == null ? stack : invoke(action, () -> handler.insertChemical(stack, action), stack);
    }

    static boolean radioactive(ChemicalStack<?> stack) { return stack.has(GasAttributes.Radiation.class); }
    static boolean same(ChemicalStack<?> a, ChemicalStack<?> b) { return a.getType() == b.getType(); }
    static ChemicalStack<?> sized(ChemicalStack<?> stack, long amount) {
        var copy = stack.copy();
        copy.setAmount(amount);
        return copy;
    }
}
