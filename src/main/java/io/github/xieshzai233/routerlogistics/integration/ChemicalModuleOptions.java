package io.github.xieshzai233.routerlogistics.integration;

import io.github.xieshzai233.routerlogistics.transfer.TransferModule;

/** Shared chemical module contract, with no optional Mekanism types. */
public interface ChemicalModuleOptions extends TransferModule {
    boolean isDistribution();
}
