package io.github.xieshzai233.routerlogistics.client;

import io.github.xieshzai233.routerlogistics.filter.NbtFilterMenu;
import me.desht.modularrouters.client.gui.widgets.button.BackButton;
import me.desht.modularrouters.network.OpenGuiMessage;
import me.desht.modularrouters.network.PacketHandler;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.client.gui.widget.ExtendedButton;

final class NbtFilterScreen extends AbstractContainerScreen<NbtFilterMenu> {
    private static final ResourceLocation PANEL = ResourceLocation.fromNamespaceAndPath(
            "modularrouters", "textures/gui/tagfilter.png");
    private static final String PREFIX = "gui.mr_more_modules.nbt.";
    private ExtendedButton mode, damage, nbt;

    NbtFilterScreen(NbtFilterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 256;
        imageHeight = 252;
    }

    @Override protected void init() {
        super.init();
        mode = button(8, 44, 240, 0);
        damage = button(8, 67, 118, 1);
        nbt = button(130, 67, 118, 2);
        if (menu.getLocator().filterSlot >= 0)
            addRenderableWidget(new BackButton(leftPos - 12, topPos, button -> onClose()));
    }

    private ExtendedButton button(int x, int y, int width, int id) {
        return addRenderableWidget(new ExtendedButton(leftPos+x, topPos+y, width, 18, Component.empty(),
                button -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id)));
    }

    @Override public void onClose() {
        var loc = menu.getLocator();
        if (loc.filterSlot < 0) super.onClose();
        else PacketHandler.NETWORK.sendToServer(loc.routerPos == null
                ? OpenGuiMessage.openModuleInHand(loc) : OpenGuiMessage.openModuleInRouter(loc));
    }

    @Override public void render(GuiGraphics g, int x, int y, float partial) {
        var rules = menu.rules();
        mode.setMessage(NbtFilterMenu.label(rules));
        mode.active = rules.nbt();
        damage.setMessage(Component.translatable(PREFIX + "damage", Component.translatable(
                rules.durability() ? "options.on" : "options.off")));
        nbt.setMessage(Component.translatable(PREFIX + "tags", Component.translatable(
                rules.nbt() ? "options.on" : "options.off")));
        renderBackground(g);
        super.render(g, x, y, partial);
        renderTooltip(g, x, y);
    }

    @Override protected void renderBg(GuiGraphics g, float partial, int x, int y) {
        g.blit(PANEL, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        g.fill(leftPos+6, topPos+40, leftPos+250, topPos+157, 0xffc6c6c6);
    }

    @Override protected void renderLabels(GuiGraphics g, int x, int y) {
        g.drawString(font, title, (imageWidth-font.width(title))/2, 7, 0x404040, false);
        var sample = menu.getSlot(0).getItem();
        var label = sample.isEmpty() ? Component.translatable(PREFIX + "empty") : sample.getHoverName();
        g.drawString(font, font.substrByWidth(label, 193).getString(), 29, 23, 0x404040, false);
        var rules = menu.rules();
        String hint = sample.isEmpty() ? "choose" : rules.typeOnly(sample.getTag()) ? "type"
                : rules.mode() == io.github.xieshzai233.routerlogistics.filter.NbtSampleMatch.Mode.STRICT
                ? "exact" : "extra";
        g.drawWordWrap(font, Component.translatable(PREFIX + hint), 9, 94, 234, 0x404040);
        g.drawString(font, playerInventoryTitle, 8, 149, 0x404040, false);
    }
}
