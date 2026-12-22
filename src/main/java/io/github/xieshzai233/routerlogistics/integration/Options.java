package io.github.xieshzai233.routerlogistics.integration;

import io.github.xieshzai233.routerlogistics.RouterLogistics;
import io.github.xieshzai233.routerlogistics.logic.AirTransfer;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import me.desht.modularrouters.container.ModuleMenu;
import me.desht.modularrouters.item.module.PlayerModule;
import me.desht.modularrouters.logic.ModuleTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class Options {
    static final String KEY = "mrmm_options";
    public static final int PRESSURE = 0, FOOD = 1, BRIGHTNESS = 2, OFFSET = 3, POSITION = 4, DELETE = 5, CLEAR = 6, HIT = 7;
    private Options() {}

    static CompoundTag read(ItemStack stack) {
        return SettingsStore.root(stack).getCompound(KEY);
    }

    static void write(ItemStack stack, CompoundTag options) {
        SettingsStore.update(stack, root -> root.put(KEY, options));
    }

    public static int pressure(ItemStack stack) { return net.minecraft.util.Mth.clamp(value(stack, "pressure", AirTransfer.DEFAULT_PRESSURE), 0, AirTransfer.MAX_PRESSURE); }
    public static String bar(int value) { return String.format(Locale.ROOT, "%.2f", value / 100.0); }
    public static int food(ItemStack stack) { return net.minecraft.util.Mth.clamp(value(stack, "food", 0), 0, 3); }
    public static int brightness(ItemStack stack) { return net.minecraft.util.Mth.clamp(value(stack, "brightness", 15), 0, 15); }
    public static int offset(ItemStack stack) { return value(stack, "offset", 0x818); }
    public static boolean useHit(ItemStack stack) { return value(stack, "hit", 0) == 1; }
    private static int value(ItemStack stack, String key, int fallback) {
        var tag = read(stack);
        return tag.contains(key) ? tag.getInt(key) : fallback;
    }

    public static List<ModuleTarget> points(ItemStack stack) {
        return Targets.read(stack);
    }

    public static boolean update(ItemStack stack, Level level, int action, int value, BlockPos pos) {
        var item = stack.getItem();
        boolean light = item instanceof PositionModules.Light;
        boolean precision = item instanceof PositionModules.Precision;
        var options = read(stack);
        switch (action) {
            case PRESSURE -> {
                if (!(item instanceof AirSlots.Host) || value < 0 || value > AirTransfer.MAX_PRESSURE) return false;
                options.putInt("pressure", value);
            }
            case FOOD -> {
                if (!(item instanceof PlayerModule) || value < 0 || value > 3) return false;
                // MR 12 resolves the Player Module owner only after its native settings tag exists.
                me.desht.modularrouters.util.ModuleHelper.validateNBTForWriting(stack);
                options.putInt("food", value);
            }
            case BRIGHTNESS -> {
                if (!light || value < 0 || value > 15) return false;
                options.putInt("brightness", value);
            }
            case OFFSET, HIT -> {
                if (!precision || value < 0 || value > (action == HIT ? 1 : 4095)) return false;
                options.putInt(action == HIT ? "hit" : "offset", value);
            }
            case POSITION, DELETE, CLEAR -> {
                if (!light && !precision) return false;
                var list = new ArrayList<>(points(stack));
                if (action == CLEAR) list.clear();
                else if (action == DELETE) {
                    if (value < 0 || value >= list.size()) return false;
                    list.remove(value);
                } else {
                    if (level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)
                            || value < 0 || value > list.size() || value >= (light ? 16 : 1)) return false;
                    var target = new ModuleTarget(GlobalPos.of(level.dimension(), pos), Direction.UP);
                    for (int i = 0; i < list.size(); i++)
                        if (i != value && list.get(i).gPos.equals(target.gPos)) return false;
                    if (value == list.size()) list.add(target);
                    else list.set(value, target);
                }
                Targets.write(stack, list);
                return true;
            }
            default -> { return false; }
        }
        write(stack, options);
        return true;
    }

    private static java.util.function.Consumer<Boolean> openPreview = offhand -> {};
    public static void previewReceiver(java.util.function.Consumer<Boolean> receiver) { openPreview = receiver; }
    static void receive(Preview msg) { openPreview.accept(msg.offhand); }
    public record Preview(boolean offhand) {
    }

    /** No client-supplied stack, dimension or router locator is accepted. */
    public record Edit(int menu, int action, int value, BlockPos pos) {
        void apply(net.minecraft.server.level.ServerPlayer player) {
            if (!(player.containerMenu instanceof ModuleMenu m) || m.containerId != menu) return;
            var stack = ModuleEditTarget.resolve(m, player);
            if (stack.getCount() != 1 || !update(stack, player.level(), action, value, pos)) return;
            if (action == FOOD) AirSlots.playerFilters(m, value != 0);
            var router = m.getRouter();
            if (router != null) {
                router.recompileNeeded(1);
                router.setChanged();
            } else player.getInventory().setChanged();
            m.broadcastChanges();
        }
    }
}
