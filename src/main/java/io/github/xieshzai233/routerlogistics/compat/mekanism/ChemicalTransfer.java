package io.github.xieshzai233.routerlogistics.compat.mekanism;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

import io.github.xieshzai233.routerlogistics.logic.Allocation;
import io.github.xieshzai233.routerlogistics.logic.TransferProbe;
import io.github.xieshzai233.routerlogistics.logic.TransferSettlement;
import mekanism.api.Action;
import mekanism.api.chemical.ChemicalStack;

/** Direct capability transport; never copy the router's entire chemical tank (Mekanistic Routers, MIT). */
final class ChemicalTransfer {
    private ChemicalTransfer() {}

    record Candidate(int slot, ChemicalStack<?> sample) {}

    static List<Candidate> candidates(ChemicalTankSlot source, int max, Predicate<ChemicalStack<?>> filter, int startSlot) {
        if (source == null || max <= 0) return List.of();
        int tanks = TransferProbe.read(TransferProbe.Op.CHEMICAL_TANK_COUNT, source::getChemicalTanks, 0);
        var candidates = new ArrayList<Candidate>();
        for (int offset = 0; offset < tanks; offset++) {
            int index = Allocation.cyclicIndex(startSlot, offset, tanks);
            var candidate = TransferProbe.read(TransferProbe.Op.CHEMICAL_EXTRACTION_SIMULATION, () -> {
                var sample = source.extractChemical(index, max, Action.SIMULATE);
                return sample == null || sample.isEmpty() || sample.getAmount() > max
                        || ChemicalTankSlot.radioactive(sample) || !filter.test(sample) ? null : sample.copy();
            }, null);
            if (candidate != null) candidates.add(new Candidate(index, candidate));
        }
        return candidates;
    }

    static int capacity(ChemicalTankSlot dest, ChemicalStack<?> candidate) {
        if (dest == null) return 0;
        return TransferProbe.read(TransferProbe.Op.CHEMICAL_INSERTION_SIMULATION, () -> (int) insert(dest, candidate, Action.SIMULATE), 0);
    }

    static TransferSettlement.Result<ChemicalStack<?>> move(ChemicalTankSlot source, ChemicalTankSlot dest,
                                                         Candidate candidate, int max) {
        var offered = ChemicalTankSlot.sized(candidate.sample(), Math.min(max, candidate.sample().getAmount()));
        return move(source, dest, candidate, max, capacity(dest, offered));
    }

    static TransferSettlement.Result<ChemicalStack<?>> move(ChemicalTankSlot source, ChemicalTankSlot dest,
                                                         Candidate candidate, int max, int plannedCapacity) {
        var offered = ChemicalTankSlot.sized(candidate.sample(), Math.min(max, candidate.sample().getAmount()));
        int capacity = (int) Math.max(0, Math.min(plannedCapacity, offered.getAmount()));
        if (capacity == 0) return new TransferSettlement.Result<>(0, 0, 0, null, null);
        return TransferSettlement.move(ChemicalTankSlot.sized(offered, capacity), ChemicalStack::getAmount,
                ChemicalTankSlot::same,
                batch -> source.extractChemical(candidate.slot(), batch.getAmount(), Action.EXECUTE),
                batch -> insert(dest, batch, Action.EXECUTE), batch -> insert(source, batch, Action.EXECUTE),
                ChemicalTankSlot::sized);
    }

    private static long insert(ChemicalTankSlot handler, ChemicalStack<?> sample, Action action) {
        long offered = sample.getAmount();
        var remainder = Objects.requireNonNull(handler.insertChemical(sample.copy(), action), "Null chemical remainder");
        if (!remainder.isEmpty() && !ChemicalTankSlot.same(sample, remainder)) {
            throw new IllegalStateException("Remainder contains a different chemical");
        }
        return offered - TransferSettlement.checked(remainder.getAmount(), offered);
    }
}
