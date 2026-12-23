package io.github.xieshzai233.routerlogistics.copier;

import io.github.xieshzai233.routerlogistics.integration.AirSlots;
import io.github.xieshzai233.routerlogistics.integration.Options;
import io.github.xieshzai233.routerlogistics.module.world.PositionModules;
import io.github.xieshzai233.routerlogistics.transfer.ModuleDataPolicy;
import io.github.xieshzai233.routerlogistics.transfer.SettingsStore;
import java.util.*;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import me.desht.modularrouters.core.ModDataComponents;
import me.desht.modularrouters.item.augment.AugmentItem;
import me.desht.modularrouters.item.module.ModuleItem;
import me.desht.modularrouters.item.upgrade.SecurityUpgrade;
import me.desht.modularrouters.item.upgrade.UpgradeItem;
import me.desht.modularrouters.logic.settings.RedstoneBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/** A blueprint contains settings, never a claim on items. All material movement uses server-owned stacks. */
public final class RouterCopier extends Item {
    private static final String KEY = "mrmm_blueprint";
    private static final int MODULES = 9, SLOTS = 14;
    public RouterCopier() { super(new Properties().stacksTo(1)); }

    public static CompoundTag blueprint(ItemStack tool) {
        return tool.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound(KEY);
    }
    public static Component tr(String key, Object... args) {
        return Component.translatable("gui.mr_more_modules.copier." + key, args);
    }
    public static List<ItemStack> preview(CompoundTag tag, HolderLookup.Provider provider) {
        var result = new ArrayList<ItemStack>();
        for (int i = 0; i < SLOTS; i++) result.add(ItemStack.parseOptional(provider, tag.getCompound("slot" + i)));
        return result;
    }
    public static List<ItemStack> augments(ItemStack module) {
        return module.getOrDefault(ModDataComponents.AUGMENTS.get(), ItemContainerContents.EMPTY).stream().toList();
    }
    @Override public void appendHoverText(ItemStack tool, TooltipContext ctx, List<Component> lines, TooltipFlag flags) {
        lines.add(tr("usage"));
        var tag = blueprint(tool);
        if (!tag.isEmpty()) lines.add(Component.literal(tag.getString("source")).withStyle(ChatFormatting.AQUA));
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var tool = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            if (blueprint(tool).isEmpty()) sp.displayClientMessage(tr("empty"), true);
            else if (!player.isShiftKeyDown()) {
                CustomData.update(DataComponents.CUSTOM_DATA, tool, t -> t.remove("clear_until"));
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, new Options.Preview(hand == InteractionHand.OFF_HAND));
            } else {
                long now = level.getGameTime();
                long end = tool.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getLong("clear_until");
                if (end > now && end <= now + 60) {
                    CustomData.update(DataComponents.CUSTOM_DATA, tool, t -> { t.remove(KEY); t.remove("clear_until"); });
                    sp.displayClientMessage(tr("cleared"), true);
                } else {
                    CustomData.update(DataComponents.CUSTOM_DATA, tool, t -> t.putLong("clear_until", now + 60));
                    sp.displayClientMessage(tr("confirm"), true);
                }
            }
        }
        return InteractionResultHolder.sidedSuccess(tool, level.isClientSide);
    }

    // Run before the router opens its own menu.
    @Override public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) { return useOn(ctx); }
    @Override public InteractionResult useOn(UseOnContext ctx) {
        if (!(ctx.getLevel().getBlockEntity(ctx.getClickedPos()) instanceof ModularRouterBlockEntity router)) return InteractionResult.PASS;
        if (!(ctx.getPlayer() instanceof ServerPlayer player)) return InteractionResult.SUCCESS;
        var tool = ctx.getItemInHand();
        if (!router.isPermitted(player) || !ctx.getLevel().mayInteract(player, ctx.getClickedPos()) || player.isSpectator()) {
            player.sendSystemMessage(tr("denied")); return InteractionResult.FAIL;
        }
        if (player.isShiftKeyDown()) {
            var tag = new CompoundTag();
            tag.putString("source", player.level().dimension().location() + "  " + ctx.getClickedPos().toShortString());
            tag.putString("redstone", router.getRedstoneBehaviour().name());
            tag.putString("energy", router.getEnergyDirection().name());
            tag.putBoolean("eco", router.getEcoMode());
            for (int i = 0; i < SLOTS; i++) {
                var stack = installed(router, i);
                if (stack.isEmpty()) continue;
                // Reject an unusable blueprint before overwriting the previous configuration.
                if (!valid(stack, i)) {
                    player.sendSystemMessage(tr("invalid"));
                    return InteractionResult.FAIL;
                }
                var clean = new ItemStack(stack.getItem(), stack.getCount());
                copySettings(stack, clean);
                if (i < MODULES) {
                    var augments = augments(stack).stream().map(a -> {
                        if (a.isEmpty()) return ItemStack.EMPTY;
                        var simple = new ItemStack(a.getItem(), a.getCount());
                        copySettings(a, simple);
                        return simple;
                    }).toList();
                    clean.set(ModDataComponents.AUGMENTS.get(), ItemContainerContents.fromItems(augments));
                }
                tag.put("slot" + i, clean.save(player.registryAccess()));
            }
            if (tag.sizeInBytes() > 524288) { player.sendSystemMessage(tr("large")); return InteractionResult.FAIL; }
            CustomData.update(DataComponents.CUSTOM_DATA, tool, t -> { t.put(KEY, tag); t.remove("clear_until"); });
            player.sendSystemMessage(tr("copied").copy().withStyle(ChatFormatting.GREEN));
        } else {
            var tag = blueprint(tool);
            if (tag.isEmpty()) { player.sendSystemMessage(tr("empty")); return InteractionResult.FAIL; }
            var targets = preview(tag, player.registryAccess());
            for (int i = 0; i < SLOTS; i++) {
                var stack = targets.get(i);
                if (stack.isEmpty() ? tag.contains("slot" + i) : !valid(stack, i)) {
                    player.sendSystemMessage(tr("invalid")); return InteractionResult.FAIL;
                }
            }
            new Plan(player, router, targets).paste(tag);
        }
        return InteractionResult.CONSUME;
    }

    private static boolean valid(ItemStack stack, int slot) {
        if (slot >= MODULES) return stack.getItem() instanceof UpgradeItem u && stack.getCount() <= u.getInstalledStackLimit();
        if (!(stack.getItem() instanceof ModuleItem module) || stack.getCount() != 1) return false;
        return compatibleAugments(stack, module);
    }

    public static boolean compatibleAugments(ItemStack stack, ModuleItem module) {
        var found = new HashSet<Item>();
        var list = augments(stack);
        if (list.size() > AugmentItem.SLOTS) return false;
        for (var a : list) if (!a.isEmpty() && (!(a.getItem() instanceof AugmentItem aug)
                || !found.add(aug) || a.getCount() > aug.getMaxAugments(module)
                || (module instanceof AirSlots.Host || module instanceof PositionModules.Light) && !AirSlots.allowed(module, a))) return false;
        return true;
    }

    private static ItemStack installed(ModularRouterBlockEntity router, int i) {
        return i < MODULES ? router.getModules().getStackInSlot(i) : router.getUpgrades().getStackInSlot(i - MODULES);
    }

    // Allowlist only configuration components. Owner, security ACL, pickaxe, FE, inventories and runtime NBT stay local.
    private static boolean setting(DataComponentType<?> type) {
        var id = BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type);
        if (id == null) return false;
        if (type == DataComponents.CUSTOM_NAME) return true;
        if (id.getNamespace().equals("mr_more_modules"))
            return id.getPath().equals("timing") || id.getPath().equals("player_power_sections");
        if (!id.getNamespace().equals("modularrouters")) return false;
        return id.getPath().endsWith("_settings") || switch (id.getPath()) {
            case "filter", "module_target_list", "ex2_template", "sync_tuning", "camouflage" -> true;
            default -> false;
        };
    }
    private static <T> void copyComponent(DataComponentType<T> key, ItemStack from, ItemStack to) {
        if (from.has(key)) to.set(key, from.get(key));
        else to.remove(key);
    }
    public static void copySettings(ItemStack from, ItemStack to) {
        var keys = new HashSet<>(to.getComponents().keySet());
        keys.addAll(from.getComponents().keySet());
        for (var key : keys) if (setting(key)) copyComponent(key, from, to);
        var settings = Options.read(from);
        var legacy = SettingsStore.config(from);
        if (!settings.isEmpty() || !legacy.isEmpty() || to.has(DataComponents.CUSTOM_DATA)) {
            CustomData.update(DataComponents.CUSTOM_DATA, to, t -> {
                t.remove(Options.KEY);
                t.remove("routerlogistics_config");
                if (!settings.isEmpty()) t.put(Options.KEY, settings);
                if (!legacy.isEmpty()) t.put("routerlogistics_config", legacy);
            });
        }
    }

    private static final class Plan {
        final ServerPlayer player;
        final ModularRouterBlockEntity router;
        final List<ItemStack> wanted;
        final ItemStack[] before = new ItemStack[SLOTS], result = new ItemStack[SLOTS];
        final ItemStack[] inventoryBefore = new ItemStack[36];
        final Map<Item, Integer> missing = new LinkedHashMap<>();
        // Pool layout: original router, 27 main slots, 9 hotbar slots, then detached augments.
        List<ItemStack> pool = new ArrayList<>();
        boolean blocked;
        Plan(ServerPlayer player, ModularRouterBlockEntity router, List<ItemStack> wanted) {
            this.player = player;
            this.router = router;
            this.wanted = wanted;
            Arrays.fill(result, ItemStack.EMPTY);
            for (int i = 0; i < SLOTS; i++) {
                var original = installed(router, i);
                before[i] = original.copy();
                pool.add(original.copy());
            }
            for (int i = 0; i < inventoryBefore.length; i++) {
                inventoryBefore[i] = player.getInventory().items.get(i).copy();
            }
            for (int i = 0; i < 36; i++) pool.add(inventoryBefore[(i + 9) % 36].copy());
        }

        private static List<ItemStack> clonePool(List<ItemStack> list) {
            return list.stream().map(ItemStack::copy).collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        }
        private ItemStack take(Item item, int count, int preferred) {
            var taken = ItemStack.EMPTY;
            for (int step = -1; step < pool.size() && taken.getCount() < count; step++) {
                int index = step < 0 ? preferred : CopierOrder.materialIndex(step, pool.size());
                if (index < 0 || (step >= 0 && index == preferred)) continue;
                var stock = pool.get(index);
                if (stock.isEmpty() || !stock.is(item) || !ModuleDataPolicy.resetAllowed(stock)
                        || !taken.isEmpty() && !ItemStack.isSameItemSameComponents(taken, stock)) continue;
                if (item instanceof SecurityUpgrade security && security.getOwnerProfile(stock)
                        .filter(profile -> player.getUUID().equals(profile.getId())).isEmpty()) continue;
                var portion = stock.split(count - taken.getCount());
                if (taken.isEmpty()) taken = portion;
                else taken.grow(portion.getCount());
            }
            if (taken.getCount() < count) missing.merge(item, count - taken.getCount(), Integer::sum);
            return taken;
        }

        private void module(int i, ItemStack requested) {
            var backup = clonePool(pool);
            var actual = take(requested.getItem(), 1, i);
            if (actual.isEmpty()) return;
            for (var old : augments(actual)) if (!old.isEmpty()) pool.add(old.copy());
            var fitted = new ArrayList<ItemStack>();
            boolean complete = true;
            for (var need : augments(requested)) {
                if (need.isEmpty()) { fitted.add(ItemStack.EMPTY); continue; }
                var part = take(need.getItem(), need.getCount(), -1);
                if (part.getCount() != need.getCount()) complete = false;
                else copySettings(need, part);
                fitted.add(part);
            }
            if (!complete) { pool = backup; return; }
            copySettings(requested, actual);
            actual.set(ModDataComponents.AUGMENTS.get(), ItemContainerContents.fromItems(fitted));
            result[i] = actual;
        }

        private boolean stow(ItemStack stack) {
            for (int pass = 0; pass < 2; pass++) {
                for (int j = SLOTS; j < SLOTS + 36 && !stack.isEmpty(); j++) {
                    var inv = pool.get(j);
                    if (pass == 0 && !inv.isEmpty() && ItemStack.isSameItemSameComponents(inv, stack))
                        inv.grow(stack.split(Math.max(0, inv.getMaxStackSize() - inv.getCount())).getCount());
                    if (pass == 1 && inv.isEmpty()) pool.set(j, stack.split(stack.getMaxStackSize()));
                }
            }
            return stack.isEmpty();
        }

        void paste(CompoundTag tag) { paste(tag, true); }

        void paste(CompoundTag tag, boolean redistribute) {
            if (!(router.getUpgrades() instanceof IItemHandlerModifiable upgrades)) return;
            for (int i = 0; i < SLOTS; i++) {
                // Never displace a security upgrade or module with unsettled resources.
                if (before[i].getItem() instanceof SecurityUpgrade || !ModuleDataPolicy.resetAllowed(before[i])) {
                    result[i] = before[i].copy();
                    pool.set(i, ItemStack.EMPTY);
                    if (!(before[i].getItem() instanceof SecurityUpgrade && wanted.get(i).is(before[i].getItem()))
                            && !ItemStack.matches(result[i], wanted.get(i))) blocked = true;
                }
            }
            if (redistribute) {
                for (int i = 0; i < MODULES; i++) {
                    var original = pool.get(i);
                    // Stacked modules carry a set of augments per item. module() splits these one at a time.
                    if (original.getCount() != 1 || !original.has(ModDataComponents.AUGMENTS.get())) continue;
                    var parts = augments(original);
                    if (parts.isEmpty()) continue;
                    for (var part : parts) if (!part.isEmpty()) pool.add(part.copy());
                    // A removed default component differs from an empty one during stacking and tier conversion.
                    copyComponent(ModDataComponents.AUGMENTS.get(), new ItemStack(original.getItem()), original);
                }
            }
            for (int i = 0; i < SLOTS; i++) {
                var request = wanted.get(i);
                if (request.isEmpty() || !result[i].isEmpty()) continue;
                if (i < MODULES) module(i, request);
                else {
                    // The player's own physical security upgrade retains its owner and trust list.
                    if (request.getItem() instanceof SecurityUpgrade &&
                            Arrays.stream(before).anyMatch(s -> s.getItem() instanceof SecurityUpgrade)) {
                        blocked = true;
                        continue;
                    }
                    var actual = take(request.getItem(), request.getCount(), i);
                    if (!actual.isEmpty()) {
                        copySettings(request, actual);
                        result[i] = actual;
                    }
                }
            }
            // Retry partial plans without borrowing from modules that may have to stay in place.
            if (redistribute && (!missing.isEmpty() || blocked)) {
                new Plan(player, router, wanted).paste(tag, false);
                return;
            }
            // A missing part must never empty an unrelated slot or enable a half-configured module.
            if (!missing.isEmpty() || blocked) {
                boolean available = false;
                for (int i = 0; i < SLOTS; i++) {
                    if (!result[i].isEmpty() && !wanted.get(i).isEmpty() && result[i].is(wanted.get(i).getItem()))
                        available = true;
                    if (result[i].isEmpty() && !pool.get(i).isEmpty()) {
                        result[i] = pool.get(i);
                        pool.set(i, ItemStack.EMPTY);
                    }
                }
                if (!available) {
                    player.sendSystemMessage(tr("failed", missingList()).copy().withStyle(ChatFormatting.RED));
                    return;
                }
            }
            for (int i = MODULES; i < SLOTS; i++) if (result[i].getItem() instanceof UpgradeItem a)
                for (int j = MODULES; j < i; j++) if (result[j].getItem() instanceof UpgradeItem b
                        && (a == b || !a.isCompatibleWith(b) || !b.isCompatibleWith(a))) {
                    player.sendSystemMessage(tr("invalid")); return;
                }
            for (int i = 0; i < pool.size(); i++) {
                if (i >= SLOTS && i < SLOTS + 36) continue;
                if (!stow(pool.get(i))) { player.sendSystemMessage(tr("space")); return; }
            }
            if (router.isRemoved() || !router.isPermitted(player)) return;
            // Close other installed-module editors before replacing their live handlers.
            for (var viewer : List.copyOf(player.level().players())) {
                if (viewer.containerMenu instanceof me.desht.modularrouters.container.ModuleMenu menu
                        && menu.getRouter() == router) viewer.closeContainer();
            }
            // Closing a menu can run callbacks which change inventory or permissions.
            if (router.isRemoved() || player.level() != router.getLevel() || player.isSpectator()
                    || !router.isPermitted(player) || !player.level().mayInteract(player, router.getBlockPos())) {
                player.sendSystemMessage(tr("denied"));
                return;
            }
            for (int i = 0; i < SLOTS; i++) if (!ItemStack.matches(before[i], installed(router, i))) {
                player.sendSystemMessage(tr("changed"));
                return;
            }
            for (int i = 0; i < inventoryBefore.length; i++) {
                if (!ItemStack.matches(inventoryBefore[i], player.getInventory().items.get(i))) {
                    player.sendSystemMessage(tr("changed"));
                    return;
                }
            }
            // Commit only changed slots. The server runs this whole operation on its main thread.
            for (int i = 0; i < 36; i++) {
                int slot = (i + 9) % 36;
                var after = pool.get(SLOTS + i);
                if (!ItemStack.matches(player.getInventory().items.get(slot), after)) player.getInventory().items.set(slot, after);
            }
            for (int i = 0; i < SLOTS; i++) if (!ItemStack.matches(before[i], result[i])) {
                if (i < MODULES) router.getModules().setStackInSlot(i, result[i]);
                else upgrades.setStackInSlot(i - MODULES, result[i]);
            }
            router.setEcoMode(tag.getBoolean("eco"));
            router.setEnergyDirection(ModularRouterBlockEntity.EnergyDirection.forValue(tag.getString("energy")));
            router.setRedstoneBehaviour(RedstoneBehaviour.forValue(tag.getString("redstone")));
            router.recompileNeeded(ModularRouterBlockEntity.RecompileFlag.UPGRADES);
            router.recompileNeeded(ModularRouterBlockEntity.RecompileFlag.MODULES);
            router.setChanged();
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
            if (blocked) player.sendSystemMessage(tr("protected").copy().withStyle(ChatFormatting.YELLOW));
            if (missing.isEmpty()) {
                if (!blocked) player.sendSystemMessage(tr("success").copy().withStyle(ChatFormatting.GREEN));
            } else {
                player.sendSystemMessage(tr("partial", missingList()).copy().withStyle(ChatFormatting.YELLOW));
            }
        }
        private Component missingList() {
            var list = Component.empty();
            missing.forEach((item, count) -> {
                if (!list.getSiblings().isEmpty()) list.append(", ");
                list.append(item.getDescription()).append(" ×" + count);
            });
            return list;
        }
    }
}
