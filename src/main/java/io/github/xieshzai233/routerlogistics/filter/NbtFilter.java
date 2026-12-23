package io.github.xieshzai233.routerlogistics.filter;

import java.util.List;
import me.desht.modularrouters.item.smartfilter.SmartFilterItem;
import me.desht.modularrouters.logic.filter.matchers.IItemMatcher;
import me.desht.modularrouters.network.FilterSettingsMessage;
import me.desht.modularrouters.network.GuiSyncMessage;
import me.desht.modularrouters.util.MFLocator;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Store just the sampled item and its ordinary item tag, never a live stack or serialized capabilities. */
public final class NbtFilter extends SmartFilterItem {
    static final String KEY = "mrmm_nbt_filter";
    static CompoundTag data(ItemStack stack) {
        var tag = stack.getTagElement(KEY);
        return tag == null ? new CompoundTag() : tag;
    }

    static ItemStack sample(ItemStack filter) {
        var saved = data(filter).getCompound("sample");
        if (saved.isEmpty() || !safe(saved, 0)) return ItemStack.EMPTY;
        var stack = ItemStack.of(saved);
        return stack.getItem() instanceof SmartFilterItem ? ItemStack.EMPTY : stack;
    }

    static boolean safe(Tag tag, int depth) {
        if (depth > 24) return false;
        if (tag instanceof CompoundTag c) {
            if (c.contains(KEY) || c.contains("ModuleFilter") || "mr_more_modules:nbt_filter".equals(c.getString("id")))
                return false;
            for (var key : c.getAllKeys()) if (!safe(c.get(key), depth + 1)) return false;
        } else if (tag instanceof ListTag list) {
            for (Tag element : list) if (!safe(element, depth + 1)) return false;
        }
        return true;
    }

    @Override public IItemMatcher compile(ItemStack filter, ItemStack module) {
        var sample = sample(filter);
        if (sample.isEmpty()) return (stack, flags) -> false;
        var rules = NbtSampleMatch.read(data(filter));
        return (stack, flags) -> !stack.isEmpty() && rules.matches(sample.getItem(), sample.getDamageValue(),
                sample.getTag(), stack.getItem(), stack.getDamageValue(), stack.getTag());
    }

    @Override public int getSize(ItemStack stack) { return sample(stack).isEmpty() ? 0 : 1; }

    @Override public NbtFilterMenu createMenu(int id, Inventory inventory, MFLocator locator) {
        return new NbtFilterMenu(id, inventory, locator);
    }

    @Override public GuiSyncMessage onReceiveSettingsMessage(Player player, FilterSettingsMessage message,
                                                             ItemStack filter, ItemStack module) {
        // Only the open container accepts edits, via vanilla slot and button packets.
        return null;
    }

    @Override protected void addExtraInformation(ItemStack stack, List<Component> lines) {
        var sample = sample(stack);
        lines.add(sample.isEmpty() ? Component.translatable("gui.mr_more_modules.nbt.empty") : sample.getHoverName());
        lines.add(NbtFilterMenu.label(NbtSampleMatch.read(data(stack))));
    }
}
