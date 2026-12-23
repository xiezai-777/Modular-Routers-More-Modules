package io.github.xieshzai233.routerlogistics.integration;

import me.desht.modularrouters.block.ModularRouterBlock;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.*;
import snownee.jade.api.config.IPluginConfig;

/** Jade discovers this class. Nothing in the core mod loads it when Jade is absent. */
@WailaPlugin
public final class JadeIntegration implements IWailaPlugin {
    private static final ResourceLocation ID = ResourceLocation.parse(RouterDiagnostics.KEY);

    @Override public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(new Data(), ModularRouterBlockEntity.class);
        RouterActivity.enable();
    }

    @Override public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(new Display(), ModularRouterBlock.class);
    }

    private static final class Data implements IServerDataProvider<BlockAccessor> {
        @Override public ResourceLocation getUid() { return ID; }

        @Override public void appendServerData(CompoundTag tag, BlockAccessor accessor) {
            tag.remove(RouterDiagnostics.KEY);
            if (tag.getBoolean("Denied") || !(accessor.getBlockEntity() instanceof ModularRouterBlockEntity router)
                    || router.isRemoved() || accessor.getPlayer() == null || !router.isPermitted(accessor.getPlayer())) return;
            tag.put(RouterDiagnostics.KEY, RouterDiagnostics.snapshot(router));
        }
    }

    private static final class Display implements IBlockComponentProvider {
        @Override public ResourceLocation getUid() { return ID; }
        // Run after the standard storage providers so their bars and icons take precedence.
        @Override public int getDefaultPriority() { return 1100; }

        private static MutableComponent text(String key, Object... args) {
            return Component.translatable("jade.mr_more_modules." + key, args);
        }

        @Override public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (!config.get(this)) return;
            var tag = accessor.getServerData();
            if (tag.getBoolean("Denied") || !tag.contains(RouterDiagnostics.KEY, Tag.TAG_COMPOUND)) return;
            var data = tag.getCompound(RouterDiagnostics.KEY);
            String run = data.getString("run");
            var line = text(run).withStyle(run.equals("active") ? ChatFormatting.GREEN : ChatFormatting.YELLOW);
            int ticks = data.getInt("interval");
            if (ticks > 0) line.append(text("interval", ticks).withStyle(ChatFormatting.AQUA));
            int alerts = data.getInt("alerts");
            if (alerts > 0) line.append(text("alerts", alerts).withStyle(ChatFormatting.GOLD));
            tooltip.add(line);
            if (data.getInt("capacity") > 0 && tooltip.get(snownee.jade.api.Identifiers.UNIVERSAL_ENERGY_STORAGE).isEmpty()) {
                tooltip.add(text("energy_bar", data.getInt("fe"), data.getInt("capacity")));
            }
            if (tooltip.get(snownee.jade.api.Identifiers.UNIVERSAL_ITEM_STORAGE).isEmpty()) {
                tooltip.add(data.contains("buffer") ? text("buffer", Component.translatable(data.getString("buffer")), data.getInt("count"))
                        : text("empty").withStyle(ChatFormatting.GRAY));
            }
            var modules = data.getList("modules", Tag.TAG_COMPOUND);
            if (modules.isEmpty()) return;
            if (!accessor.showDetails()) {
                tooltip.add(text("details").withStyle(ChatFormatting.GRAY));
                return;
            }
            for (int i = 0; i < modules.size(); i++) {
                var row = modules.getCompound(i);
                var name = text("slot", row.getInt("slot"), Component.translatable(row.getString("name")));
                if (row.contains("direction")) name.append(text(row.getString("direction")).withStyle(ChatFormatting.AQUA));
                if (row.contains("status")) {
                    name.append(" · ").append(text(row.getString("status"), row.getLong("value"), row.getInt("total"))
                            .withStyle(row.getBoolean("alert") ? ChatFormatting.GOLD : ChatFormatting.GRAY));
                }
                if (row.getBoolean("pending")) name.append(" · ").append(text("pending").withStyle(ChatFormatting.GOLD));
                tooltip.add(name);
            }
        }
    }
}
