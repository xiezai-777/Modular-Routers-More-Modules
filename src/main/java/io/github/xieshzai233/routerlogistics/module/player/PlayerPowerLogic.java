package io.github.xieshzai233.routerlogistics.module.player;

import io.github.xieshzai233.routerlogistics.integration.BaseLogic;
import io.github.xieshzai233.routerlogistics.compat.curios.PlayerPowerCurios;
import io.github.xieshzai233.routerlogistics.transfer.SettingsStore;
import io.github.xieshzai233.routerlogistics.transfer.TransferJournal;
import io.github.xieshzai233.routerlogistics.transfer.TransferPause;

import io.github.xieshzai233.routerlogistics.diagnostics.TransferPulse;

import io.github.xieshzai233.routerlogistics.ServerPolicy;
import io.github.xieshzai233.routerlogistics.transfer.CapabilityLease;
import io.github.xieshzai233.routerlogistics.RouterLogistics;
import io.github.xieshzai233.routerlogistics.logic.PlayerPowerTransfer;
import io.github.xieshzai233.routerlogistics.logic.TransferProbe;
import io.github.xieshzai233.routerlogistics.logic.TransferSettlement;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.concurrent.ConcurrentHashMap;
import java.util.WeakHashMap;
import me.desht.modularrouters.ModularRouters;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import me.desht.modularrouters.core.ModItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;

final class PlayerPowerLogic extends BaseLogic {
    // Server-thread-only. Weak keys avoid retaining unloaded router block entities.
    private static final Map<ModularRouterBlockEntity, PlayerPowerTransfer.Budget> BUDGETS = new WeakHashMap<>();
    private static final Map<TransferSettlement.Stage, Long> LOGGED_AT = new ConcurrentHashMap<>();
    private final ItemStack moduleStack;
    private final PlayerPowerModule powerModule;
    private int cursor;

    PlayerPowerLogic(ModularRouterBlockEntity router, ItemStack stack) {
        super(router, stack);
        moduleStack = stack;
        powerModule = (PlayerPowerModule) stack.getItem();
    }

    // Settings hidden by the new GUI must not silently affect old installed modules.
    @Override public void onCompiled(ModularRouterBlockEntity router) {
        // This settings-only module must never register an old hidden pulse setting.
    }
    @Override public boolean shouldRun(boolean powered, boolean pulsed) { return true; }
    @Override public me.desht.modularrouters.item.module.ModuleItem.Termination termination() {
        return me.desht.modularrouters.item.module.ModuleItem.Termination.NONE;
    }

    @Override public boolean hasTarget() {
        return !TransferPause.POWER.active(SettingsStore.state(moduleStack))
                && PlayerPowerSettings.active(moduleStack) != 0 && powerModule.getOwnerID(moduleStack) != null;
    }

    @Override public boolean execute(ModularRouterBlockEntity router) {
        if (!ServerPolicy.enabled(powerModule) || router.isRemoved() || moduleStack.getCount() != 1 || !(router.getLevel() instanceof ServerLevel level)
                || router.getUpgradeCount(ModItems.ENERGY_UPGRADE.get()) <= 0) return false;
        var state = SettingsStore.state(moduleStack);
        if (TransferJournal.blocked(state) || TransferPause.POWER.active(state)) return false;
        var owner = powerModule.getOwnerID(moduleStack);
        if (owner == null) return false;
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(owner);
        if (player == null || !player.isAlive() || player.isSpectator() || player.isRemoved()) return false;
        var denied = ModularRouters.getDimensionBlacklist();
        if (((!powerModule.crossDimension() || !ServerPolicy.cross()) && player.level() != level) || denied.test(level.dimension().location())
                || denied.test(player.level().dimension().location())) return false;

        IEnergyStorage source = router.getEnergyStorage();
        int base = router.getEnergyXferRate();
        int limit = ServerPolicy.Rate.POWER.cap(PlayerPowerTransfer.batchLimit(base, router.getUpgradeCount(ModItems.SPEED_UPGRADE.get())));
        if (limit <= 0 || source.getEnergyStored() <= 0) return false;
        long now = level.getGameTime();
        var budget = BUDGETS.computeIfAbsent(router, unused -> new PlayerPowerTransfer.Budget());
        if (budget.available(now, limit) <= 0 || source.extractEnergy(Math.min(base, budget.available(now, limit)), true) <= 0) return false;
        var inventory = player.getInventory();
        int mask = PlayerPowerSettings.active(moduleStack);
        var curios = (mask & PlayerPowerSettings.CURIOS) != 0
                ? TransferProbe.read(TransferProbe.Op.PLAYER_POWER_CURIOS, () -> PlayerPowerCurios.equipped(player), null) : null;
        int equipped = curios == null ? 0 : TransferProbe.read(TransferProbe.Op.PLAYER_POWER_CURIOS, curios.inventory()::getSlots, 0);
        int total = inventory.getContainerSize();
        if (equipped > 0 && equipped <= Integer.MAX_VALUE - total) total += equipped;
        if (total == 0) return false;
        int start = Math.floorMod(cursor, total);
        boolean charged = false;
        for (int offset = 0; offset < total; offset++) {
            int remaining = budget.available(now, limit);
            if (remaining <= 0 || source.getEnergyStored() <= 0) break;
            int slot = (int) (((long) start + offset) % total);
            cursor = (slot + 1) % total;
            var candidate = TransferProbe.read(TransferProbe.Op.PLAYER_POWER_ITEM,
                    () -> candidate(inventory, curios, slot, mask, remaining), null);
            if (candidate == null) continue;
            int reserved = budget.reserve(now, limit, candidate.request());
            if (reserved <= 0) break;
            var origin = TransferJournal.origin(router);
            TransferSettlement.Result<Integer> result;
            try {
                result = PlayerPowerTransfer.settle(reserved,
                        n -> PlayerPowerTransfer.inBufferBatches(n, base, amount -> source.extractEnergy(amount, false)),
                        n -> TransferSettlement.guardedWrite(candidate.current(),
                                () -> candidate.receiver().receiveEnergy(n, false), 0),
                        n -> PlayerPowerTransfer.inBufferBatches(n, base, amount -> source.receiveEnergy(amount, false)));
            } catch (RuntimeException fault) {
                // A misbehaving item must not abort the router's whole module pass.
                var pending = new TransferSettlement.Result<>(0, 0, 0,
                        new TransferSettlement.Pending<>(TransferSettlement.Stage.DELIVERY_UNKNOWN, reserved, reserved), fault);
                markUncertain(router, state, pending, origin.get(), player, slot);
                logFault(router, pending);
                break;
            }
            budget.release(reserved - PlayerPowerTransfer.used(reserved, result));
            if (result.delivered() > 0) charged = true;
            if (result.pending() != null) {
                markUncertain(router, state, result, origin.get(), player, slot);
                logFault(router, result);
                break; // Do not continue this pass after an untrusted write.
            }
        }
        if (charged) {
            inventory.setChanged();
            TransferPulse.sent(router, null, false);
        }
        return charged;
    }

    private void markUncertain(ModularRouterBlockEntity router, net.minecraft.nbt.CompoundTag state,
                               TransferSettlement.Result<Integer> result, net.minecraft.nbt.CompoundTag origin,
                               ServerPlayer player, int slot) {
        var pending = result.pending();
        if (pending == null) return;
        TransferPause.power(state, pending, router.nonNullLevel().getGameTime());
        origin.putUUID("player", player.getUUID());
        origin.putString("player_dimension", player.level().dimension().location().toString());
        origin.putInt("slot", slot);
        origin.putLong("delivered", result.delivered());
        origin.putLong("extracted", result.extracted());
        origin.putLong("refunded", result.refunded());
        TransferPause.POWER.evidence(state, origin, "FROM_ROUTER");
        SettingsStore.saveState(moduleStack, state);
        router.setChanged();
    }

    private Candidate candidate(Inventory inventory, PlayerPowerCurios.Equipped curios, int slot, int mask, int allowance) {
        int vanillaSlots = inventory.getContainerSize();
        int section = slot < Inventory.getSelectionSize() ? PlayerPowerSettings.HOTBAR
                : slot < inventory.items.size() ? PlayerPowerSettings.BACKPACK
                : slot < vanillaSlots ? PlayerPowerSettings.EQUIPMENT : PlayerPowerSettings.CURIOS;
        if ((mask & section) == 0) return null;
        java.util.function.Supplier<ItemStack> currentItem = slot < vanillaSlots
                ? () -> inventory.getItem(slot)
                : () -> curios.current().getAsBoolean() ? curios.inventory().getStackInSlot(slot - vanillaSlots) : ItemStack.EMPTY;
        var item = currentItem.get();
        int count = item.getCount();
        var player = (ServerPlayer) inventory.player;
        var level = player.serverLevel();
        if (item.isEmpty() || item.is(net.minecraft.tags.ItemTags.create(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("modularrouters", "player_module_blacklist")))) return null;
        var lease = CapabilityLease.bind(item.getCapability(ForgeCapabilities.ENERGY),
                () -> !player.isRemoved() && player.level() == level && player.isAlive()
                        && level.getServer().getPlayerList().getPlayer(player.getUUID()) == player
                        && currentItem.get() == item && item.getCount() == count);
        if (lease == null) return null;
        BooleanSupplier current = () -> TransferProbe.read(TransferProbe.Op.PLAYER_POWER_ITEM, lease::current, false);
        IEnergyStorage receiver = lease.value();
        if (receiver == null || !receiver.canReceive()) return null;
        int requested = (int) TransferSettlement.checked(receiver.receiveEnergy(allowance, true), allowance);
        return requested == 0 || !current.getAsBoolean() ? null : new Candidate(receiver, requested, current);
    }

    private static void logFault(ModularRouterBlockEntity router, TransferSettlement.Result<Integer> result) {
        var pending = result.pending();
        long now = System.nanoTime();
        // compute: keep the previous timestamp when still throttled, otherwise claim this report.
        if (LOGGED_AT.compute(pending.stage(),
                (stage, last) -> last != null && now - last < 60_000_000_000L ? last : now) != now) return;
        RouterLogistics.LOGGER.warn("Player power at {}: {} ({} FE)", router.getBlockPos(), pending.stage(), pending.amount(), result.fault());
    }

    private record Candidate(IEnergyStorage receiver, int request, BooleanSupplier current) {}
}
