package io.github.xieshzai233.routerlogistics.filter;

import io.github.xieshzai233.routerlogistics.RouterLogistics;
import java.util.Locale;
import me.desht.modularrouters.container.AbstractInvSmartFilterMenu;
import me.desht.modularrouters.container.handler.BaseModuleHandler.ModuleFilterHandler;
import me.desht.modularrouters.item.smartfilter.SmartFilterItem;
import me.desht.modularrouters.util.MFLocator;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;

/** The ghost slot is display only. Inventory clicks sample the authoritative server slot. */
public final class NbtFilterMenu extends AbstractInvSmartFilterMenu {
    private final ItemStack host;
    private ItemStack expected;
    private final DataSlot flags = DataSlot.standalone();

    public NbtFilterMenu(int id, Inventory inv, MFLocator locator) {
        super(RouterLogistics.NBT_MENU.get(), id, inv, locator);
        host = locator.filterSlot < 0 ? filterStack : locator.getModuleStack(inv.player);
        expected = filterStack.copy();
        handler.setStackInSlot(0, NbtFilter.sample(filterStack));
        addDataSlot(flags);
        sync(NbtSampleMatch.read(NbtFilter.data(filterStack)));
    }

    private void sync(NbtSampleMatch rules) {
        flags.set(rules.mode().ordinal() | (rules.durability() ? 4 : 0) | (rules.nbt() ? 8 : 0));
    }

    public NbtSampleMatch rules() {
        int bits = flags.get();
        var modes = NbtSampleMatch.Mode.values();
        int mode = bits & 3;
        return new NbtSampleMatch(mode < modes.length ? modes[mode] : NbtSampleMatch.Mode.ALL,
                (bits & 4) != 0, (bits & 8) != 0);
    }

    public static Component label(NbtSampleMatch rules) {
        return Component.translatable("gui.mr_more_modules.nbt." +
                (rules.nbt() ? rules.mode().name().toLowerCase(Locale.ROOT) : "off"));
    }

    @Override public boolean stillValid(Player player) {
        if (player.level().isClientSide) return true;
        if (player.isSpectator() || !(expected.getItem() instanceof NbtFilter)) return false;
        if (locator.routerPos != null) {
            if (router == null || router.isRemoved() || player.level() != router.getLevel()
                    || !player.level().isLoaded(locator.routerPos) || !player.blockPosition().closerThan(locator.routerPos, 8)
                    || locator.getRouter(player.level()).orElse(null) != router || !router.isPermitted(player)
                    || locator.routerSlot < 0 || locator.routerSlot >= router.getModules().getSlots()) return false;
        }
        if (locator.filterSlot < 0) {
            if (locator.hand == null || player.getItemInHand(locator.hand) != host) return false;
        } else if (locator.filterSlot >= 9 || host != locator.getModuleStack(player)) return false;
        return ItemStack.matches(expected, locator.getTargetItem(player));
    }

    @Override public void clicked(int slot, int button, ClickType type, Player player) {
        if (player.level().isClientSide || !stillValid(player) || slot < 0 || slot >= slots.size()
                || type != ClickType.PICKUP && type != ClickType.QUICK_MOVE) return;
        var item = slot == 0 ? ItemStack.EMPTY : getSlot(slot).getItem();
        if (slot != 0 && (item.isEmpty() || item.getItem() instanceof SmartFilterItem || item == host)) return;
        var data = NbtFilter.data(expected).copy();
        if (item.isEmpty()) data.remove("sample");
        else {
            var sample = new CompoundTag();
            sample.putString("id", BuiltInRegistries.ITEM.getKey(item.getItem()).toString());
            sample.putByte("Count", (byte) 1);
            var tag = item.getTag();
            if (tag != null) sample.put("tag", tag);
            if (!NbtFilter.safe(sample, 0) || sample.sizeInBytes() > 16384) return;
            data.put("sample", sample.copy());
        }
        save(player, data);
    }

    @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }

    @Override public boolean clickMenuButton(Player player, int id) {
        if (player.level().isClientSide || !stillValid(player) || id < 0 || id > 2) return false;
        var old = rules();
        var next = switch (id) {
            case 0 -> new NbtSampleMatch(NbtSampleMatch.Mode.values()[(old.mode().ordinal()+1)%3], old.durability(), true);
            case 1 -> new NbtSampleMatch(old.mode(), !old.durability(), old.nbt());
            default -> new NbtSampleMatch(old.mode(), old.durability(), !old.nbt());
        };
        var data = NbtFilter.data(expected).copy();
        next.write(data);
        save(player, data);
        return true;
    }

    private void save(Player player, CompoundTag data) {
        var edited = expected.copy();
        edited.addTagElement(NbtFilter.KEY, data);
        if (locator.filterSlot < 0) host.setTag(edited.getTag().copy());
        else {
            var filters = new ModuleFilterHandler(host, router);
            filters.setStackInSlot(locator.filterSlot, edited);
            filters.save();
            if (router != null) {
                router.recompileNeeded(1);
                router.setChanged();
            }
        }
        expected = edited.copy();
        handler.setStackInSlot(0, NbtFilter.sample(edited));
        sync(NbtSampleMatch.read(data));
        player.getInventory().setChanged();
        broadcastChanges();
    }
}
