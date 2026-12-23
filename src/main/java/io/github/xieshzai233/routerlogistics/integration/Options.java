package io.github.xieshzai233.routerlogistics.integration;

import io.github.xieshzai233.routerlogistics.module.world.PositionModules;

import io.github.xieshzai233.routerlogistics.RouterLogistics;
import io.github.xieshzai233.routerlogistics.logic.AirTransfer;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import me.desht.modularrouters.container.ModuleMenu;
import me.desht.modularrouters.core.ModDataComponents;
import me.desht.modularrouters.item.module.PlayerModule;
import me.desht.modularrouters.logic.ModuleTarget;
import me.desht.modularrouters.logic.ModuleTargetList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class Options {
    public static final String KEY = "mrmm_options";
    public static final int PRESSURE = 0, FOOD = 1, BRIGHTNESS = 2, OFFSET = 3, POSITION = 4, DELETE = 5, CLEAR = 6, HIT = 7;
    private Options() {}

    public static CompoundTag read(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound(KEY);
    }

    static void write(ItemStack stack, CompoundTag options) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, root -> root.put(KEY, options));
    }

    public static int pressure(ItemStack stack) { return Math.clamp(value(stack, "pressure", AirTransfer.DEFAULT_PRESSURE), 0, AirTransfer.MAX_PRESSURE); }
    public static String bar(int value) { return String.format(Locale.ROOT, "%.2f", value / 100.0); }
    public static int food(ItemStack stack) { return Math.clamp(value(stack, "food", 0), 0, 3); }
    public static int brightness(ItemStack stack) { return Math.clamp(value(stack, "brightness", 15), 0, 15); }
    public static int offset(ItemStack stack) { return value(stack, "offset", 0x818); }
    public static boolean useHit(ItemStack stack) { return value(stack, "hit", 0) == 1; }
    private static int value(ItemStack stack, String key, int fallback) {
        var tag = read(stack);
        return tag.contains(key) ? tag.getInt(key) : fallback;
    }

    public static List<ModuleTarget> points(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.MODULE_TARGET_LIST.get(), ModuleTargetList.EMPTY).targets();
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
                stack.set(ModDataComponents.MODULE_TARGET_LIST.get(), new ModuleTargetList(List.copyOf(list)));
                return true;
            }
            default -> { return false; }
        }
        write(stack, options);
        return true;
    }

    private static java.util.function.Consumer<Boolean> openPreview = offhand -> {};
    public static void previewReceiver(java.util.function.Consumer<Boolean> receiver) { openPreview = receiver; }
    public record Preview(boolean offhand) implements CustomPacketPayload {
        private static final Type<Preview> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RouterLogistics.ID, "preview"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Preview> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Preview::offhand, Preview::new);
        @Override public Type<Preview> type() { return TYPE; }
    }

    /** No client-supplied stack, dimension or router locator is accepted. */
    public record Edit(int menu, int action, int value, BlockPos pos) implements CustomPacketPayload {
        private static final Type<Edit> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RouterLogistics.ID, "option"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Edit> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Edit::menu, ByteBufCodecs.VAR_INT, Edit::action,
                ByteBufCodecs.VAR_INT, Edit::value, BlockPos.STREAM_CODEC, Edit::pos, Edit::new);
        @Override public Type<Edit> type() { return TYPE; }
        public static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").playToClient(Preview.TYPE, Preview.CODEC,
                    (msg, ctx) -> ctx.enqueueWork(() -> openPreview.accept(msg.offhand)));
            event.registrar("1").playToServer(TYPE, CODEC, (edit, ctx) -> ctx.enqueueWork(() -> {
                var player = ctx.player();
                if (!(player.containerMenu instanceof ModuleMenu m) || m.containerId != edit.menu) return;
                var stack = ModuleEditTarget.resolve(m, player);
                if (stack.getCount() != 1 || !update(stack, player.level(), edit.action, edit.value, edit.pos)) return;
                if (edit.action == FOOD) AirSlots.playerFilters(m, edit.value != 0);
                var router = m.getRouter();
                if (router != null) {
                    router.recompileNeeded(ModularRouterBlockEntity.RecompileFlag.MODULES);
                    router.setChanged();
                } else player.getInventory().setChanged();
                m.broadcastChanges();
            }));
        }
    }
}
