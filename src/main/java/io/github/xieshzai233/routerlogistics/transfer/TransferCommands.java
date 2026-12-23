package io.github.xieshzai233.routerlogistics.transfer;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.xieshzai233.routerlogistics.RouterLogistics;
import io.github.xieshzai233.routerlogistics.ServerPolicy.Rate;
import io.github.xieshzai233.routerlogistics.ServerPolicy;
import io.github.xieshzai233.routerlogistics.integration.AirSlots;
import io.github.xieshzai233.routerlogistics.integration.ChemicalModuleOptions;
import io.github.xieshzai233.routerlogistics.integration.Options;
import io.github.xieshzai233.routerlogistics.module.fluid.FluidModule3;
import io.github.xieshzai233.routerlogistics.module.fluid.FluidRemainder;
import io.github.xieshzai233.routerlogistics.module.fluid.LogisticsModule;
import io.github.xieshzai233.routerlogistics.module.player.PlayerPowerModule;
import io.github.xieshzai233.routerlogistics.module.world.PositionModules;
import io.github.xieshzai233.routerlogistics.transfer.TransferPause.Decision;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = RouterLogistics.ID)
public final class TransferCommands {
    private static final String PREFIX = "transfer.mr_more_modules.";

    private TransferCommands() {}

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        var item = stack.getItem();
        if (item instanceof me.desht.modularrouters.item.module.PlayerModule && Options.food(stack) != 0
                && !ServerPolicy.enabled("feeding")) event.getToolTip().add(Component.translatable(PREFIX + "disabled"));
        if (!(item instanceof TransferModule)) return;
        var lines = event.getToolTip();
        if (!ServerPolicy.enabled(item)) lines.add(Component.translatable(PREFIX + "disabled").withStyle(ChatFormatting.RED));
        Rate rate = item instanceof ChemicalModuleOptions ? Rate.CHEMICAL : item instanceof AirSlots.Host ? Rate.AIR
                : item instanceof PlayerPowerModule ? Rate.POWER : item instanceof FluidModule3 || item instanceof LogisticsModule
                ? Rate.FLUID : item instanceof PositionModules.Point ? null : Rate.SOURCE;
        if (rate != null && rate.maximum() >= 0) lines.add(Component.translatable(
                PREFIX + (rate == Rate.POWER ? "tick_cap" : "run_cap"), rate.maximum()).withStyle(ChatFormatting.YELLOW));
        if (ServerPolicy.remoteFee(item) || item instanceof PlayerPowerModule power && power.crossDimension()) {
            if (!ServerPolicy.cross()) lines.add(Component.translatable(PREFIX + "local_only").withStyle(ChatFormatting.YELLOW));
            else if (ServerPolicy.remoteFee(item) && ServerPolicy.multiplier() != 1)
                lines.add(Component.translatable(PREFIX + "multiplier", ServerPolicy.multiplier()));
        }
        int count = Options.points(stack).size();
        int max = item instanceof PositionModules.Light ? ServerPolicy.lightTargets() : ServerPolicy.distributionTargets();
        if (count > max) lines.add(Component.translatable(PREFIX + "targets", max, count).withStyle(ChatFormatting.YELLOW));
        var state = SettingsStore.state(stack);
        for (var pause : TransferPause.values()) {
            if (pause.active(state)) {
                var entry = pause.describe(state);
                event.getToolTip().add(Component.translatable(PREFIX + "paused", entry.getLong("amount"),
                        entry.getString("resource")).withStyle(ChatFormatting.RED));
            }
        }
        if (TransferJournal.blocked(state)) {
            event.getToolTip().add(Component.translatable(PREFIX + "locked").withStyle(ChatFormatting.RED));
        }
        if (TransferJournal.hasRecords(state)) {
            event.getToolTip().add(summary(state).copy().withStyle(ChatFormatting.GOLD));
        }
    }

    private static Component summary(CompoundTag state) {
        return Component.translatable(PREFIX + "counts", state.getList(TransferJournal.KEY, Tag.TAG_COMPOUND).size(),
                state.getList(TransferJournal.ARCHIVE, Tag.TAG_COMPOUND).size());
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        var root = literal("mrmm").then(literal("status").executes(ctx -> run(ctx.getSource(), null, null)));
        for (var decision : Decision.values()) {
            root.then(literal(decision.name().toLowerCase(Locale.ROOT)).requires(source -> source.hasPermission(2))
                    .then(argument("id", UuidArgument.uuid()).executes(ctx ->
                            run(ctx.getSource(), decision, UuidArgument.getUuid(ctx, "id")))));
        }
        event.getDispatcher().register(root);
    }

    private static int run(CommandSourceStack source, Decision decision, UUID id) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        var stack = player.getMainHandItem();
        if (stack.getCount() != 1 || !(stack.getItem() instanceof TransferModule)) {
            source.sendFailure(Component.translatable(PREFIX + "hold"));
            return 0;
        }
        var state = SettingsStore.state(stack);
        if (decision == null) {
            source.sendSystemMessage(summary(state));
            if (TransferJournal.blocked(state)) source.sendSystemMessage(Component.translatable(PREFIX + "locked"));
            if (state.contains(FluidRemainder.RETURN_ONLY)) {
                var balance = state.getCompound(FluidRemainder.RETURN_ONLY);
                source.sendSystemMessage(Component.translatable("item.mr_more_modules.fluid_distribution_module.return_balance",
                        FluidRemainder.storedAmount(balance), balance.getString("id")).withStyle(style ->
                                style.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(
                                        balance.getString("stage") + " " + balance.getCompound("origin")
                                                + " / " + balance.getLong("delivered") + " mB")))));
            }
            if (!TransferJournal.validLists(state) || state.contains(TransferJournal.UNREADABLE)) {
                source.sendSystemMessage(Component.translatable(PREFIX + "unreadable").withStyle(ChatFormatting.YELLOW));
            }
            for (var pause : TransferPause.values()) {
                if (pause.active(state)) show(source, "review", pause.describe(state));
            }
            for (var entry : TransferJournal.identifiedPending(state)) {
                show(source, "pending", (CompoundTag) entry);
            }
            var history = state.getList(TransferJournal.ARCHIVE, Tag.TAG_COMPOUND);
            if (!history.isEmpty()) show(source, "latest", history.getCompound(history.size() - 1));
            return 1;
        }
        if (!TransferPause.resolve(state, id, decision, player.getUUID(), player.level().getGameTime())) {
            source.sendFailure(Component.translatable(PREFIX + "stale"));
            return 0;
        }
        SettingsStore.saveState(stack, state);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        source.sendSuccess(() -> Component.translatable(PREFIX + "done", decision.name(), id.toString()), true);
        return 1;
    }

    private static void show(CommandSourceStack source, String key, CompoundTag entry) {
        String id = TransferPause.id(entry).toString();
        var handle = Component.literal(id).withStyle(style -> style.withUnderlined(true)
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(entry.toString())))
                .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, id)));
        source.sendSystemMessage(Component.translatable(PREFIX + key, handle, entry.getLong("amount"),
                entry.getString("resource"), entry.getString("stage"), entry.getLong("tick"), entry.getString("decision")));
    }
}
