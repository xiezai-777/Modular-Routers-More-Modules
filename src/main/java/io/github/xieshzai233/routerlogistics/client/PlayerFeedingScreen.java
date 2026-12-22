package io.github.xieshzai233.routerlogistics.client;

import io.github.xieshzai233.routerlogistics.RouterLogistics;
import io.github.xieshzai233.routerlogistics.integration.AdaptiveStatus;
import io.github.xieshzai233.routerlogistics.integration.AirSlots;
import io.github.xieshzai233.routerlogistics.integration.LogisticsUpgrades;
import io.github.xieshzai233.routerlogistics.integration.Options;
import me.desht.modularrouters.client.gui.module.PlayerModuleScreen;
import me.desht.modularrouters.client.gui.MouseOverHelp;
import me.desht.modularrouters.client.util.ClientUtil;
import me.desht.modularrouters.container.ModuleMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.gui.widget.ExtendedButton;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import io.github.xieshzai233.routerlogistics.integration.Network;
import java.util.ArrayList;
import java.util.List;

/** All ordinary inventory modes keep the original screen and settings. */
public final class PlayerFeedingScreen extends PlayerModuleScreen {
    protected final net.minecraft.world.item.ItemStack moduleItemStack;
    private static final String KEY = "gui.mr_more_modules.feed.";
    private final List<AbstractWidget> transfer = new ArrayList<>();
    private ExtendedButton modeButton;
    private int mode;
    private MouseOverHelp feedingHelp;
    private MouseOverHelp.Button question;

    @EventBusSubscriber(modid = RouterLogistics.ID, value = Dist.CLIENT)
    public static final class Events {
        @SubscribeEvent public static void tooltip(ItemTooltipEvent event) {
            if (event.getItemStack().getItem() instanceof LogisticsUpgrades.Adaptive)
                ClientUtil.getOpenItemRouter().ifPresent(router -> {
                    if (router instanceof AdaptiveStatus.Metrics m && m.mrmm$get(1) > 0)
                        event.getToolTip().add(Component.translatable("gui.mr_more_modules.adaptive.status",
                                m.mrmm$get(0), m.mrmm$get(1), m.mrmm$get(2)));
                });
        }
    }

    public PlayerFeedingScreen(ModuleMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        moduleItemStack = menu.getLocator().getModuleStack(inv.player);
        mode = Options.food(moduleItemStack);
    }

    @Override public void onInitGui(ScreenEvent.Init.Post event) {
        if (event.getScreen() == this && modeButton != null) super.onInitGui(event);
    }

    @Override public void removed() {
        menu.removeSlotListener(this);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(this);
        super.removed();
    }

    @Override public void init() {
        getOrCreateTextFieldManager().clear();
        modeButton = null;
        feedingHelp = null;
        transfer.clear();
        super.init();
        for (var child : children()) if (child instanceof AbstractWidget w) {
            if (w instanceof MouseOverHelp.Button b) question = b;
            int x = w.getX() - leftPos, y = w.getY() - topPos;
            if (y == 32 && x >= 148 || y == 75 && x <= 45 || y == 93 && x <= 25) transfer.add(w);
        }
        modeButton = addRenderableWidget(new ExtendedButton(leftPos + 125, topPos + 53, 61, 17, Component.empty(), b -> {
            if (minecraft.player == null || minecraft.player.containerMenu != menu || minecraft.level == null) return;
            int next = (mode + 1) % 4;
            if (!Options.update(moduleItemStack, minecraft.level, Options.FOOD, next, BlockPos.ZERO)) return;
            mode = next;
            Network.sendToServer(new Options.Edit(menu.containerId, Options.FOOD, mode, BlockPos.ZERO));
            refreshMode();
        }));
        modeButton.active = moduleItemStack.getCount() == 1;
        modeButton.setTooltip(Tooltip.create(Component.translatable(KEY + "help")));
        refreshMode();
        super.getMouseOverHelp().addHelpRegion(leftPos + 124, topPos + 52, leftPos + 187, topPos + 71, KEY + "help");
        feedingHelp = new MouseOverHelp(this);
        feedingHelp.addHelpRegion(leftPos + 6, topPos + 16, leftPos + 62, topPos + 90, KEY + "help");
        feedingHelp.addHelpRegion(leftPos + 124, topPos + 21, leftPos + 187, topPos + 72, KEY + "help");
        feedingHelp.addHelpRegion(leftPos + 77, topPos + 74, leftPos + 113, topPos + 110, KEY + "help");
    }
    @Override public MouseOverHelp getMouseOverHelp() {
        return mode == 0 || feedingHelp == null ? super.getMouseOverHelp() : feedingHelp;
    }
    @Override public void containerTick() {
        super.containerTick();
        feedingHelp.setActive(question != null && question.isToggled());
    }
    @Override protected void setupButtonVisibility() {
        super.setupButtonVisibility();
        if (mode > 0) {
            var regulatorTextField = children().stream().filter(me.desht.modularrouters.client.gui.widgets.textfield.IntegerTextField.class::isInstance)
                    .map(me.desht.modularrouters.client.gui.widgets.textfield.IntegerTextField.class::cast).findFirst().orElse(null);
            if (regulatorTextField == null) return;
            regulatorTextField.setVisible(false);
            for (var child : children()) if (child instanceof AbstractWidget widget
                    && widget.getX() == regulatorTextField.getX() - 16 && widget.getY() == regulatorTextField.getY() - 2)
                widget.visible = false;
        }
    }

    private void refreshMode() {
        AirSlots.playerFilters(menu, mode != 0);
        for (var widget : transfer) widget.visible = widget.active = mode == 0;
        setupButtonVisibility();
        modeButton.setMessage(Component.translatable(KEY + mode));
    }
    @Override protected void renderBg(GuiGraphics g, float partial, int x, int y) {
        if (mode == 0) {
            super.renderBg(g, partial, x, y);
            return;
        }

        // PlayerModuleScreen always draws a depth-tested router model. Draw just the
        // AbstractModuleScreen background in feeding mode so the model never enters the depth buffer.
        var tint = RouterPanel.tint(((me.desht.modularrouters.item.module.ModuleItem) moduleItemStack.getItem()).getItemTint());
        g.setColor(tint.getRed() / 255f, tint.getGreen() / 255f, tint.getBlue() / 255f, 1f);
        try {
            g.blit(RouterPanel.MODULE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
            g.blit(RouterPanel.MODULE, leftPos + 69, topPos + 17, 204, 0, 52, 52);
            g.blit(RouterPanel.MODULE, leftPos + 8, topPos + 17, 204, 0, 52, 52);
        } finally {
            g.setColor(1f, 1f, 1f, 1f);
        }
        RouterPanel.centered(g, font, Component.translatable(KEY + "label"), leftPos + 156, topPos + 27, 60, RouterPanel.TEXT);
        for (int i = 0; i < 5; i++) {
            String food = i < (mode == 1 ? 1 : mode == 2 ? 3 : 5) ? "food_full" : "food_empty";
            g.blit(ResourceLocation.parse("textures/gui/icons.png"), leftPos + 134 + i * 9, topPos + 40, food.equals("food_full") ? 52 : 16, 27, 9, 9);
        }
    }
}
