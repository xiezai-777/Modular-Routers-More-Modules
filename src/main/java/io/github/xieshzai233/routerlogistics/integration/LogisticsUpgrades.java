package io.github.xieshzai233.routerlogistics.integration;

import java.util.List;
import io.github.xieshzai233.routerlogistics.logic.AirTransfer;

import me.desht.modularrouters.client.util.TintColor;
import me.desht.modularrouters.item.upgrade.UpgradeItem;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Router-level upgrades.  The actual budgets are consumed by the add-on modules. */
public final class LogisticsUpgrades {
    private LogisticsUpgrades() {}

    public static final class Efficiency extends UpgradeItem {
        @Override public int getInstalledStackLimit() { return 4; }
        @Override protected void addExtraInformation(ItemStack stack, List<Component> lines) {
            lines.add(Component.translatable("item.mr_more_modules.efficiency_upgrade.info"));
        }
    }
    public static final class Adaptive extends UpgradeItem {
        @Override protected void addExtraInformation(ItemStack stack, List<Component> lines) {
            lines.add(Component.translatable("item.mr_more_modules.adaptive_upgrade.info"));
        }
    }

    public static final class AirTransferUpgrade extends UpgradeItem {
        @Override protected void addExtraInformation(ItemStack stack, List<Component> tooltip) {
            tooltip.add(Component.translatable("item.mr_more_modules.air_transfer_upgrade.info",
                    AirTransfer.BONUS_PER_UPGRADE, AirTransfer.MAX_UPGRADES));
        }

        @Override public int getInstalledStackLimit() { return AirTransfer.MAX_UPGRADES; }
    }

    public static final class ChemicalTransfer extends UpgradeItem {
        @Override protected void addExtraInformation(ItemStack stack, List<Component> tooltip) {
            tooltip.add(Component.translatable("item.mr_more_modules.chemical_transfer_upgrade.info"));
        }

        @Override public TintColor getItemTint() { return TintColor.WHITE; }
        @Override public int getInstalledStackLimit() { return 35; }
        @Override public boolean isCompatibleWith(UpgradeItem other) { return true; }
    }
}
