package io.github.xieshzai233.routerlogistics.compat.mekanism;

import io.github.xieshzai233.routerlogistics.RouterLogistics;
import io.github.xieshzai233.routerlogistics.logic.TransferProbe;
import io.github.xieshzai233.routerlogistics.logic.TransferSettlement;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import mekanism.api.Action;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalHandler;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.ItemCapability;

/** The installed container is the inventory; this adapter never stores a separate chemical stack. */
public final class ChemicalTankSlot {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("mekanism", "chemical_handler");
    /**
     * Mekanism owns this capability name. Creation is guarded so a mismatched registration degrades to
     * "no chemical support" instead of failing class initialisation and taking the mod down with it.
     */
    public static final ItemCapability<IChemicalHandler, Void> ITEM = createItem();
    public static final BlockCapability<IChemicalHandler, Direction> BLOCK = createBlock();

    private ChemicalTankSlot() {}

    private static ItemCapability<IChemicalHandler, Void> createItem() {
        try {
            return ItemCapability.createVoid(ID, IChemicalHandler.class);
        } catch (RuntimeException | LinkageError failure) {
            RouterLogistics.LOGGER.error("Chemical item capability {} is unavailable", ID, failure);
            return null;
        }
    }

    private static BlockCapability<IChemicalHandler, Direction> createBlock() {
        try {
            return BlockCapability.createSided(ID, IChemicalHandler.class);
        } catch (RuntimeException | LinkageError failure) {
            RouterLogistics.LOGGER.error("Chemical block capability {} is unavailable", ID, failure);
            return null;
        }
    }

    public static IChemicalHandler installed(ModularRouterBlockEntity router) {
        if (ITEM == null) return null;
        return TransferProbe.read(TransferProbe.Op.INSTALLED_CHEMICAL_TANK, () -> {
            ItemStack stack = router.getBufferItemStack();
            if (stack.isEmpty() || stack.getCount() != 1) return null;
            var handler = router.getBufferCapability(ITEM);
            BooleanSupplier current = () -> !router.isRemoved() && router.getBufferItemStack() == stack && stack.getCount() == 1;
            return handler == null || !current.getAsBoolean() ? null : new Installed(handler, current);
        }, null);
    }

    // Preserve the item's own multi-tank insertion policy, including its simulated offers.
    private record Installed(IChemicalHandler tank, BooleanSupplier current) implements IChemicalHandler {
        private ChemicalStack invoke(Action action, Supplier<ChemicalStack> operation, ChemicalStack rejected) {
            if (action.execute()) return TransferSettlement.guardedWrite(current, operation, rejected);
            return current.getAsBoolean() ? operation.get() : rejected;
        }

        @Override public int getChemicalTanks() { return current.getAsBoolean() ? tank.getChemicalTanks() : 0; }
        @Override public ChemicalStack getChemicalInTank(int slot) {
            return current.getAsBoolean() ? tank.getChemicalInTank(slot) : ChemicalStack.EMPTY;
        }
        @Override public long getChemicalTankCapacity(int slot) {
            return current.getAsBoolean() ? tank.getChemicalTankCapacity(slot) : 0;
        }
        @Override public boolean isValid(int slot, ChemicalStack stack) {
            return current.getAsBoolean() && tank.isValid(slot, stack);
        }
        @Override public void setChemicalInTank(int slot, ChemicalStack stack) {
            if (!TransferSettlement.guardedWrite(current, () -> {
                tank.setChemicalInTank(slot, stack);
                return true;
            }, false)) throw new IllegalStateException("Chemical tank removed");
        }
        @Override public ChemicalStack extractChemical(int slot, long amount, Action action) {
            return invoke(action, () -> tank.extractChemical(slot, amount, action), ChemicalStack.EMPTY);
        }
        @Override public ChemicalStack insertChemical(int slot, ChemicalStack stack, Action action) {
            return invoke(action, () -> tank.insertChemical(slot, stack, action), stack);
        }
        @Override public ChemicalStack insertChemical(ChemicalStack stack, Action action) {
            return invoke(action, () -> tank.insertChemical(stack, action), stack);
        }
    }

    /** Obtain an isolated item-backed handler for planning; never commit a simulation to the router. */
    public static IChemicalHandler onCopy(ItemStack copy) {
        if (ITEM == null) return null;
        return TransferProbe.read(TransferProbe.Op.STAGED_CHEMICAL_TANK, () -> copy.isEmpty() || copy.getCount() != 1
                ? null : copy.getCapability(ITEM), null);
    }
}
