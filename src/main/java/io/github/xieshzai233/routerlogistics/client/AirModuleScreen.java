package io.github.xieshzai233.routerlogistics.client;

import me.desht.modularrouters.client.gui.widgets.textfield.TextFieldWidgetMR;
import me.desht.modularrouters.core.ModItems;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import io.github.xieshzai233.routerlogistics.integration.Options;
import io.github.xieshzai233.routerlogistics.integration.Network;
import net.minecraft.core.BlockPos;
import me.desht.modularrouters.container.ModuleMenu;
import me.desht.modularrouters.item.module.IRangedModule;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Keep the original AbstractModuleScreen, including its redstone, termination, back and help buttons. */
final class AirModuleScreen extends TankTransferScreen {
    private static final String KEY = "gui.mr_more_modules.air.";
    private final TimingControls timing;
    private final ItemStack canister = icon("air_canister");
    private final ItemStack reinforced = icon("reinforced_air_canister");
    private final ItemStack gauge = icon("pressure_gauge");
    private TextFieldWidgetMR pressure;
    private int limit;

    AirModuleScreen(ModuleMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        timing = new TimingControls(menu, moduleItemStack);
        limit = Options.pressure(moduleItemStack);
    }

    static ItemStack icon(String name) {
        return BuiltInRegistries.ITEM.getOptional(new ResourceLocation("pneumaticcraft", name))
                .map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    @Override public void init() {
        super.init();
        pressure = addWidget(new TextFieldWidgetMR(getOrCreateTextFieldManager(), font, leftPos + 137, topPos + 74, 49, 14) {
            @Override public boolean mouseScrolled(double x, double y, double sy) {
                if (!visible || !isMouseOver(x, y) || sy == 0) return false;
                commitPressure();
                int step = hasShiftDown() ? 100 : hasControlDown() ? 1 : 10;
                setValue(Options.bar(net.minecraft.util.Mth.clamp(limit + (sy > 0 ? step : -step), 0, 10000)));
                commitPressure();
                return true;
            }
        });
        pressure.setMaxLength(6);
        pressure.setFilter(s -> s.matches("[0-9]{0,3}([.,][0-9]{0,2})?"));
        pressure.setValue(Options.bar(limit));
        pressure.setTooltip(Tooltip.create(Component.translatable(KEY + "pressure_help")));
        setupButtonVisibility();
        timing.initInline(font, leftPos, topPos, help, this::addWidget);
        boolean ranged = io.github.xieshzai233.routerlogistics.integration.AirSlots.ranged(moduleItemStack);
        help.addHelpRegion(leftPos + 7, topPos + 16, leftPos + 61, topPos + 70,
                KEY + "buffer_help", screen -> !timing.visible());
        help.addHelpRegion(leftPos + 68, topPos + 16, leftPos + 122, topPos + 70,
                KEY + (ranged ? "range_help" : "cross_help"), screen -> !timing.visible());
        region(6, 74, 62, 92, "filters_help");
        region(44, 92, 62, 110, "termination_help");
        region(77, 74, 113, 110, ranged ? "augments_mk2" : "augments_mk3");
        region(125, 18, 185, 38, ranged ? "range_help" : "cross_help");
        region(119, 72, 187, 90, "pressure_help");
        region(125, 61, 185, 71, "buffer_help");
        region(169, 92, 187, 110, "redstone_help");
    }

    // Editing 4.50 as 5.00 must not drop the reserve to 0 on a partial keystroke.
    private void commitPressure() {
        if (pressure == null || !pressure.isVisible()) return;
        String value = pressure.getValue().replace(',', '.');
        if (!value.isEmpty() && !value.equals(".")) {
            int next = new java.math.BigDecimal(value).movePointRight(2).intValueExact();
            if (next <= io.github.xieshzai233.routerlogistics.logic.AirTransfer.MAX_PRESSURE && next != limit) {
                limit = next;
                Network.sendToServer(new Options.Edit(menu.containerId, Options.PRESSURE, limit, BlockPos.ZERO));
            }
        }
        pressure.setValue(Options.bar(limit));
    }

    @Override protected void setupButtonVisibility() {
        super.setupButtonVisibility();
        var regulatorTextField = children().stream().filter(me.desht.modularrouters.client.gui.widgets.textfield.IntegerTextField.class::isInstance)
                .map(me.desht.modularrouters.client.gui.widgets.textfield.IntegerTextField.class::cast).findFirst().orElse(null);
        if (regulatorTextField == null) return;
        regulatorTextField.setVisible(false);
        // The stock item-count tooltip sits 16 px to the left of the hidden regulator field.
        for (var child : children()) if (child instanceof AbstractWidget widget
                && widget.getX() == regulatorTextField.getX() - 16 && widget.getY() == regulatorTextField.getY() - 2)
            widget.visible = false;
        if (pressure != null) pressure.setVisible(new me.desht.modularrouters.item.augment.AugmentItem.AugmentCounter(moduleItemStack).getAugmentCount(ModItems.REGULATOR_AUGMENT.get()) > 0);
    }

    private void region(int x, int y, int endX, int endY, String key) {
        help.addHelpRegion(leftPos + x, topPos + y, leftPos + endX, topPos + endY, KEY + key);
    }

    @Override protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        super.renderBg(g, partial, mx, my);
        if (timing.visible()) timing.render(g, font);
        Component range = io.github.xieshzai233.routerlogistics.integration.AirSlots.ranged(moduleItemStack) && moduleItemStack.getItem() instanceof IRangedModule ranged
                ? Component.translatable(KEY + "range", ranged.getCurrentRange(moduleItemStack))
                : Component.translatable(KEY + "cross");
        RouterPanel.centered(g, font, range, leftPos + 155, topPos + 25, 60, RouterPanel.TEXT);
        if (pressure != null && pressure.isVisible()) {
            g.renderItem(gauge, leftPos + 119, topPos + 73);
            RouterPanel.centered(g, font, Component.literal("bar"), leftPos + 161, topPos + 63, 44, RouterPanel.TEXT);
        } else {
            g.renderItem(canister, leftPos + 137, topPos + 66);
            g.renderItem(reinforced, leftPos + 157, topPos + 66);
        }
    }

    @Override public void containerTick() {
        super.containerTick();
        timing.tick();
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (!pressure.isMouseOver(x, y)) commitPressure();
        timing.flush();
        return super.mouseClicked(x, y, button);
    }

    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (pressure.isFocused() && (key == 257 || key == 335 || key == 258 || key == 256)) {
            commitPressure();
            if (key == 257 || key == 335) return true;
        }
        timing.beforeKey(key);
        return super.keyPressed(key, scan, modifiers);
    }

    @Override public void onClose() { commitPressure(); timing.flush(); super.onClose(); }
    @Override public void removed() { commitPressure(); timing.flush(); super.removed(); }
}
