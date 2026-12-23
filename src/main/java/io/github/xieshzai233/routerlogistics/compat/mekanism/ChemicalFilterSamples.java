package io.github.xieshzai233.routerlogistics.compat.mekanism;

import io.github.xieshzai233.routerlogistics.logic.TransferProbe;
import mekanism.api.Action;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.ChemicalType;
import mekanism.api.chemical.gas.GasStack;
import mekanism.api.chemical.infuse.InfusionStack;
import mekanism.api.chemical.pigment.PigmentStack;
import mekanism.api.chemical.slurry.SlurryStack;
import mekanism.common.registries.MekanismItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public final class ChemicalFilterSamples {
    private ChemicalFilterSamples() {}

    public static ResourceLocation idFromContainer(ItemStack sample) {
        return sampleId(ChemicalModule.chemicalFrom(sample));
    }

    /** Different registries can use the same name. Carry the family in the wire path. */
    public static ResourceLocation sampleId(Object ingredient) {
        if (!(ingredient instanceof ChemicalStack<?> sample) || sample.isEmpty() || ChemicalTankSlot.radioactive(sample)) return null;
        var name = sample.getTypeRegistryName();
        return ResourceLocation.fromNamespaceAndPath(name.getNamespace(), ChemicalType.getTypeFor(sample).name().toLowerCase(java.util.Locale.ROOT)
                + "/" + name.getPath());
    }

    static ItemStack dropper(ResourceLocation id) {
        return TransferProbe.read(TransferProbe.Op.CHEMICAL_FILTER_DROPPER, () -> {
            int split = id.getPath().indexOf('/');
            if (split < 1) return ItemStack.EMPTY;
            var name = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), id.getPath().substring(split + 1));
            ChemicalStack<?> sample = switch (id.getPath().substring(0, split)) {
                case "gas" -> new GasStack(MekanismAPI.gasRegistry().getValue(name), 1);
                case "infusion" -> new InfusionStack(MekanismAPI.infuseTypeRegistry().getValue(name), 1);
                case "pigment" -> new PigmentStack(MekanismAPI.pigmentRegistry().getValue(name), 1);
                case "slurry" -> new SlurryStack(MekanismAPI.slurryRegistry().getValue(name), 1);
                default -> null;
            };
            if (!id.equals(sampleId(sample))) return ItemStack.EMPTY;
            var dropper = new ItemStack(MekanismItems.GAUGE_DROPPER.get());
            var handler = ChemicalTankSlot.onCopy(dropper);
            if (handler == null || !handler.insertChemical(sample, Action.EXECUTE).isEmpty()) return ItemStack.EMPTY;
            return id.equals(idFromContainer(dropper)) ? dropper : ItemStack.EMPTY;
        }, ItemStack.EMPTY);
    }
}
