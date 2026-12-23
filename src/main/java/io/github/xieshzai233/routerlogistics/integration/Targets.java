package io.github.xieshzai233.routerlogistics.integration;

import io.github.xieshzai233.routerlogistics.module.world.PositionModules;

import java.util.ArrayList;
import java.util.List;
import me.desht.modularrouters.logic.ModuleTarget;
import me.desht.modularrouters.util.ModuleHelper;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/** Use the native MR target keys, preserving order for light priorities. */
public final class Targets {
    public static List<ModuleTarget> read(ItemStack stack) {
        var tag = ModuleHelper.validateNBT(stack);
        int limit = stack.getItem() instanceof PositionModules.Point p ? p.getMaxTargets()
                : stack.getItem() instanceof TargetedItem t ? t.getMaxTargets() : 1;
        if (limit == 1) return tag.contains("Target", Tag.TAG_COMPOUND)
                ? List.of(ModuleTarget.fromNBT(tag.getCompound("Target"))) : List.of();
        var raw = tag.getList("MultiTarget", Tag.TAG_COMPOUND);
        var result = new ArrayList<ModuleTarget>();
        for (int i = 0; i < Math.min(limit, raw.size()); i++) result.add(ModuleTarget.fromNBT(raw.getCompound(i)));
        return List.copyOf(result);
    }

    static void write(ItemStack stack, List<ModuleTarget> targets) {
        var tag = ModuleHelper.validateNBTForWriting(stack);
        tag.remove("Target");
        tag.remove("MultiTarget");
        if (targets.isEmpty()) return;
        if (stack.getItem() instanceof PositionModules.Precision || stack.getItem() instanceof TargetedItem item && item.getMaxTargets() == 1) tag.put("Target", targets.get(0).toNBT());
        else {
            var list = new ListTag();
            targets.forEach(t -> list.add(t.toNBT()));
            tag.put("MultiTarget", list);
        }
    }
}
