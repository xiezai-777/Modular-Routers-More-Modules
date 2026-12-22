package io.github.xieshzai233.routerlogistics.client;

import me.desht.modularrouters.client.gui.module.FluidModuleScreen;
import me.desht.modularrouters.container.ModuleMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** The native fluid screen, with pending number edits sent before its native navigation handlers. */
final class StockFluidScreen extends FluidModuleScreen {
    protected final net.minecraft.world.item.ItemStack moduleItemStack;
    private boolean initialized;
    private final TimingControls timing;

    StockFluidScreen(ModuleMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        moduleItemStack = menu.getLocator().getModuleStack(inventory.player);
        timing = new TimingControls(this, moduleItemStack);
    }

    @Override public void init() {
        getOrCreateTextFieldManager().clear();
        flush();
        boolean side = TimingControls.side(width, imageWidth);
        int screenWidth = width, screenHeight = height;
        if (side) width -= TimingControls.SIDE_WIDTH + TimingControls.GAP;
        else height -= TimingControls.BOTTOM_HEIGHT + TimingControls.GAP;
        try { super.init(); }
        finally { width = screenWidth; height = screenHeight; }
        initialized = true;
        timing.init(font, leftPos, topPos, imageWidth, imageHeight, side, getMouseOverHelp(), this::addWidget);
    }

    @Override public void containerTick() {
        super.containerTick();
        timing.tick();
    }

    @Override public boolean mouseClicked(double x, double y, int button) { timing.flush(); flush(); return super.mouseClicked(x, y, button); }
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        timing.beforeKey(key);
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE || me.desht.modularrouters.client.util.ClientUtil.isInvKey(key)
                || me.desht.modularrouters.client.ClientSetup.keybindConfigure.getKey().getValue() == key) flush();
        return super.keyPressed(key, scan, modifiers);
    }
    @Override public void onClose() { timing.flush(); flush(); super.onClose(); }
    @Override public void removed() {
        timing.flush(); flush();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(this);
        super.removed();
    }

    private void flush() {
        if (!initialized) return;
        me.desht.modularrouters.util.ModuleHelper.validateNBTForWriting(moduleItemStack).merge(buildMessageData());
        sendToServer();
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
