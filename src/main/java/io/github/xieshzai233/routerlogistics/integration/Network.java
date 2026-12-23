package io.github.xieshzai233.routerlogistics.integration;

import io.github.xieshzai233.routerlogistics.compat.mekanism.ChemicalFilterEdit;

import io.github.xieshzai233.routerlogistics.module.player.PlayerPowerEdit;

import io.github.xieshzai233.routerlogistics.upgrade.AdaptiveStatus;
import io.github.xieshzai233.routerlogistics.upgrade.TimingEdit;
import io.github.xieshzai233.routerlogistics.upgrade.TimingSettings;

import io.github.xieshzai233.routerlogistics.RouterLogistics;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import static net.minecraftforge.network.NetworkDirection.*;

public final class Network {
    // Old clients expect three extra vanilla data slots in RouterMenu.
    private static final String PROTOCOL = "2";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(RouterLogistics.ID, "modules"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    public static void register() {
        CHANNEL.messageBuilder(Options.Edit.class, 0, PLAY_TO_SERVER)
                .encoder((e,b) -> b.writeVarInt(e.menu()).writeVarInt(e.action()).writeVarInt(e.value()).writeBlockPos(e.pos()))
                .decoder(b -> new Options.Edit(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readBlockPos()))
                .consumerMainThread((e,c) -> e.apply(c.get().getSender())).add();
        CHANNEL.messageBuilder(Options.Preview.class, 1, PLAY_TO_CLIENT)
                .encoder((e,b) -> b.writeBoolean(e.offhand())).decoder(b -> new Options.Preview(b.readBoolean()))
                .consumerMainThread((e,c) -> Options.receive(e)).add();
        CHANNEL.messageBuilder(PlayerPowerEdit.class, 2, PLAY_TO_SERVER)
                .encoder((e,b) -> b.writeVarInt(e.menuId()).writeVarInt(e.section()).writeBoolean(e.enabled()))
                .decoder(b -> new PlayerPowerEdit(b.readVarInt(), b.readVarInt(), b.readBoolean()))
                .consumerMainThread((e,c) -> e.apply(c.get().getSender())).add();
        CHANNEL.messageBuilder(ChemicalFilterEdit.class, 3, PLAY_TO_SERVER)
                .encoder((e,b) -> b.writeVarInt(e.menuId()).writeVarInt(e.slot()).writeOptional(e.ingredient(), FriendlyByteBuf::writeResourceLocation))
                .decoder(b -> new ChemicalFilterEdit(b.readVarInt(), b.readVarInt(), b.readOptional(FriendlyByteBuf::readResourceLocation)))
                .consumerMainThread((e,c) -> {
                    if (ModList.get().isLoaded("mekanism")) e.apply(c.get().getSender());
                }).add();
        CHANNEL.messageBuilder(TimingEdit.class, 4, PLAY_TO_SERVER)
                .encoder((e,b) -> {
                    b.writeVarInt(e.menuId()).writeVarInt(e.fieldMask());
                    write(b, e.expected());
                    write(b, e.update());
                }).decoder(b -> new TimingEdit(b.readVarInt(), b.readVarInt(), read(b), read(b)))
                .consumerMainThread((e,c) -> e.apply(c.get().getSender())).add();
        CHANNEL.messageBuilder(TimingEdit.Rejected.class, 5, PLAY_TO_CLIENT)
                .encoder((e,b) -> write(b.writeVarInt(e.menuId()), e.values()))
                .decoder(b -> new TimingEdit.Rejected(b.readVarInt(), read(b)))
                .consumerMainThread((e,c) -> TimingEdit.receive(e)).add();
        CHANNEL.messageBuilder(AdaptiveStatus.class, 6, PLAY_TO_CLIENT)
                .encoder(AdaptiveStatus::write).decoder(AdaptiveStatus::read)
                .consumerMainThread((e,c) -> AdaptiveStatus.receive(e)).add();
    }

    private static void write(FriendlyByteBuf b, TimingSettings settings) {
        b.writeVarInt(settings.delay()).writeVarInt(settings.cooldown());
    }
    private static TimingSettings read(FriendlyByteBuf b) {
        return new TimingSettings(b.readVarInt(), b.readVarInt());
    }
    public static void sendToServer(Object message) { CHANNEL.sendToServer(message); }
    public static void sendToPlayer(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }
}
