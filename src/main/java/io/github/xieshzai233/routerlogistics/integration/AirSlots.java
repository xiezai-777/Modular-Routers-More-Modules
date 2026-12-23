package io.github.xieshzai233.routerlogistics.integration;

import io.github.xieshzai233.routerlogistics.module.fluid.FluidModule3;
import io.github.xieshzai233.routerlogistics.module.world.PositionModules;

import io.github.xieshzai233.routerlogistics.RouterLogistics;
import me.desht.modularrouters.container.FilterSlot;
import me.desht.modularrouters.container.ModuleMenu;
import me.desht.modularrouters.container.handler.AugmentHandler;
import me.desht.modularrouters.core.ModItems;
import me.desht.modularrouters.item.augment.AugmentItem;
import me.desht.modularrouters.item.augment.FilterRoundRobinAugment;
import me.desht.modularrouters.item.augment.RegulatorAugment;
import me.desht.modularrouters.item.augment.StackAugment;
import me.desht.modularrouters.item.module.IRangedModule;
import me.desht.modularrouters.item.module.ModuleItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.items.SlotItemHandler;

/** MR creates its own ModuleMenu on the server. Keep its handlers, slot numbers and shift-click routing. */
@EventBusSubscriber(modid = RouterLogistics.ID)
public final class AirSlots {
    private AirSlots() {}

    public static boolean ranged(ItemStack stack) { return stack.getItem() instanceof IRangedModule; }

    public interface Host {}

    @SubscribeEvent
    public static void opened(PlayerContainerEvent.Open event) {
        if (!(event.getContainer() instanceof ModuleMenu menu)) return;
        if (menu.getType() == RouterLogistics.FEED_MENU.get())
            playerFilters(menu, Options.food(menu.getLocator().getModuleStack(event.getEntity())) != 0);
        else if (menu.getType() == RouterLogistics.SOURCE_MENU.get() || menu.getType() == RouterLogistics.AIR_MENU.get()
                || menu.getType() == RouterLogistics.LIGHT_MENU.get() || menu.getType() == RouterLogistics.FLUID_MENU.get()
                || menu.getType() == RouterLogistics.LOGISTICS_MENU.get() || menu.getType() == RouterLogistics.DISTRIBUTION_MENU.get())
            configure(menu);
    }

    // MR's JEI ghost handler accepts any FilterSlot, even an inactive one.
    // Keep the original slot and handler so returning to item mode preserves every sample.
    private static final class DisabledFilter extends SlotItemHandler {
        private final FilterSlot original;

        DisabledFilter(FilterSlot original, int slot) {
            super(original.getItemHandler(), slot, original.x, original.y);
            this.original = original;
        }
        @Override public boolean isActive() { return false; }
        @Override public boolean mayPlace(ItemStack stack) { return false; }
        @Override public boolean mayPickup(Player player) { return false; }
    }

    public static void playerFilters(ModuleMenu menu, boolean feeding) {
        if (feeding) {
            disableFilters(menu);
        } else {
            for (int i = 0; i < ModuleMenu.AUGMENT_START; i++) {
                if (menu.getSlot(i) instanceof DisabledFilter slot) menu.slots.set(i, slot.original);
            }
        }
    }

    public static ModuleMenu disableFilters(ModuleMenu menu) {
        for (int i = 0; i < ModuleMenu.AUGMENT_START; i++) {
            if (!(menu.getSlot(i) instanceof FilterSlot filter)) continue;
            Slot replacement = new DisabledFilter(filter, i);
            replacement.index = i;
            menu.slots.set(i, replacement);
        }
        return menu;
    }

    public static ModuleMenu configure(ModuleMenu menu) {
        if (menu.getType() == RouterLogistics.AIR_MENU.get() || menu.getType() == RouterLogistics.LIGHT_MENU.get()
                || menu.getType() == RouterLogistics.SOURCE_MENU.get()) disableFilters(menu);
        for (int i = ModuleMenu.AUGMENT_START; i < ModuleMenu.AUGMENT_START + AugmentItem.SLOTS; i++) {
            Slot old = menu.getSlot(i);
            Slot replacement;
            if (old instanceof SlotItemHandler slot && slot.getItemHandler() instanceof AugmentHandler handler) {
                var module = (ModuleItem) handler.getHolderStack().getItem();
                replacement = new SlotItemHandler(handler, i - ModuleMenu.AUGMENT_START, old.x, old.y) {
                    @Override public boolean mayPlace(ItemStack stack) {
                        return allowed(module, stack) && super.mayPlace(stack);
                    }

                    @Override public int getMaxStackSize(ItemStack stack) {
                        return allowed(module, stack) && stack.getItem() instanceof AugmentItem augment
                                ? augment.getMaxAugments(module) : 0;
                    }
                };
            } else continue;
            replacement.index = old.index;
            menu.slots.set(i, replacement);
        }
        return menu;
    }

    // Non-air logistics modules rely on MR's handler for all other augments.
    // Restrict the exact stock types so third-party augments keep their own rules.
    public static boolean allowedTargeted(Class<? extends TargetedItem> module, Class<? extends Item> augment) {
        if (augment == RegulatorAugment.class) return module == FluidModule3.class;
        if (augment == StackAugment.class) return ChemicalModuleOptions.class.isAssignableFrom(module);
        return augment != FilterRoundRobinAugment.class;
    }

    public static boolean allowed(ModuleItem module, ItemStack stack) {
        if (module instanceof TargetedItem targeted && !(module instanceof Host))
            return allowedTargeted(targeted.getClass(), stack.getItem().getClass());
        if (!(module instanceof Host || module instanceof PositionModules.Light)) return true;
        return stack.is(ModItems.REDSTONE_AUGMENT.get())
                || module instanceof Host && (stack.is(RouterLogistics.TIMING_AUGMENT.get()) || stack.is(ModItems.REGULATOR_AUGMENT.get()))
                || module instanceof IRangedModule && (stack.is(ModItems.RANGE_UP_AUGMENT.get())
                || stack.is(ModItems.RANGE_DOWN_AUGMENT.get()));
    }
}
