package io.github.xieshzai233.routerlogistics.client;

import io.github.xieshzai233.routerlogistics.module.fluid.FluidSettings;
import me.desht.modularrouters.client.gui.module.FluidModuleScreen;
import me.desht.modularrouters.container.ModuleMenu;
import me.desht.modularrouters.network.ModuleSettingsMessage;
import me.desht.modularrouters.network.PacketHandler;
import me.desht.modularrouters.util.ModuleHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** The native fluid screen, with pending number edits sent before its native navigation handlers. */
final class StockFluidScreen extends FluidModuleScreen {
    protected final net.minecraft.world.item.ItemStack moduleItemStack;
    private CompoundTag lastSent;
    private final TimingControls timing;

    StockFluidScreen(ModuleMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        moduleItemStack = menu.getLocator().getModuleStack(inventory.player);
        timing = new TimingControls(this, moduleItemStack);
    }

    @Override public void init() {
        sendToServer();
        lastSent = null;
        getOrCreateTextFieldManager().clear();
        boolean side = TimingControls.side(width, imageWidth);
        int screenWidth = width, screenHeight = height;
        if (side) width -= TimingControls.SIDE_WIDTH + TimingControls.GAP;
        else height -= TimingControls.BOTTOM_HEIGHT + TimingControls.GAP;
        try { super.init(); }
        finally { width = screenWidth; height = screenHeight; }
        lastSent = buildMessageData();
        timing.init(font, leftPos, topPos, imageWidth, imageHeight, side, getMouseOverHelp(), this::addWidget);
    }

    @Override public void containerTick() {
        super.containerTick();
        timing.tick();
    }

    @Override public boolean mouseClicked(double x, double y, int button) { timing.flush(); sendToServer(); return super.mouseClicked(x, y, button); }
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        timing.beforeKey(key);
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE || me.desht.modularrouters.client.util.ClientUtil.isInvKey(key)
                || me.desht.modularrouters.client.ClientSetup.keybindConfigure.getKey().getValue() == key) sendToServer();
        return super.keyPressed(key, scan, modifiers);
    }
    @Override public void onClose() { timing.flush(); sendToServer(); super.onClose(); }
    @Override public void removed() {
        lastSent = null;
        timing.flush();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(this);
        super.removed();
    }

    // MR's toggles and delayed text-field callbacks also call this method. Its
    // packet merges keys, so an untouched field must never be sent by this viewer.
    @Override public void sendToServer() {
        if (lastSent == null || minecraft == null || minecraft.player == null
                || minecraft.player.containerMenu != menu) return;
        var current = buildMessageData();
        var changes = FluidSettings.changes(lastSent, current);
        if (changes.isEmpty()) return;
        lastSent = current;
        ModuleHelper.validateNBTForWriting(moduleItemStack).merge(changes);
        PacketHandler.NETWORK.sendToServer(new ModuleSettingsMessage(menu.getLocator(), changes));
    }

    @Override protected void renderBg(net.minecraft.client.gui.GuiGraphics graphics, float partial, int mx, int my) {
        // The stock fluid background already draws the router and water bucket around its arrow.
        super.renderBg(graphics, partial, mx, my);
        timing.render(graphics, font);
    }

    @Override protected boolean hasClickedOutside(double x, double y, int left, int top, int button) {
        return !timing.contains(x, y) && super.hasClickedOutside(x, y, left, top, button);
    }
}
