package io.github.xieshzai233.routerlogistics.client;

import io.github.xieshzai233.routerlogistics.integration.Options;
import io.github.xieshzai233.routerlogistics.module.world.PositionModules;
import me.desht.modularrouters.client.gui.MouseOverHelp;
import me.desht.modularrouters.client.gui.module.AbstractModuleScreen;
import me.desht.modularrouters.client.gui.widgets.button.TexturedToggleButton;
import me.desht.modularrouters.client.gui.widgets.textfield.TextFieldWidgetMR;
import me.desht.modularrouters.container.ModuleMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.client.gui.widget.ExtendedButton;
import io.github.xieshzai233.routerlogistics.integration.Network;
import java.util.ArrayList;
import java.util.List;

final class PointScreen extends AbstractModuleScreen {
    protected final net.minecraft.world.item.ItemStack moduleItemStack;
    private final boolean light;
    private final TimingControls timing;
    private final TextFieldWidgetMR[] fields = new TextFieldWidgetMR[6];
    private final List<BlockPos> points = new ArrayList<>();
    private int index, level, offset;
    private boolean hit;
    private MouseOverHelp help;
    private MouseOverHelp.Button question;
    private ExtendedButton hitButton;

    PointScreen(ModuleMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        moduleItemStack = menu.getLocator().getModuleStack(inventory.player);
        light = moduleItemStack.getItem() instanceof PositionModules.Light;
        timing = light ? null : new TimingControls(this, moduleItemStack);
        Options.points(moduleItemStack).forEach(t -> points.add(t.gPos.pos()));
        level = Options.brightness(moduleItemStack);
        offset = Options.offset(moduleItemStack);
        hit = Options.useHit(moduleItemStack);
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("gui.mr_more_modules.point." + key, args);
    }
    @Override protected void setupButtonVisibility() {
        super.setupButtonVisibility();
        if (light) RouterPanel.hideItemRegulator(this);
    }

    @Override public MouseOverHelp getMouseOverHelp() { return help == null ? super.getMouseOverHelp() : help; }
    @Override public void init() {
        getOrCreateTextFieldManager().clear();
        boolean active = question != null && question.isToggled();
        help = new MouseOverHelp(this);
        int w = width, h = height;
        boolean side = TimingControls.side(width, imageWidth);
        if (!light) {
            if (side) width -= TimingControls.SIDE_WIDTH + TimingControls.GAP;
            else height -= TimingControls.BOTTOM_HEIGHT + TimingControls.GAP;
        }
        try { super.init(); } finally { width = w; height = h; }
        for (var child : children()) {
            if (child instanceof MouseOverHelp.Button b) { question = b; b.setToggled(active); }
            if (light && child instanceof TexturedToggleButton b) {
                int x = b.getX() - leftPos, y = b.getY() - topPos;
                if (y == 75 && x <= 45 || y == 93 && x <= 25) b.visible = b.active = false;
            }
        }
        if (!light) timing.init(font, leftPos, topPos, imageWidth, imageHeight, side, help, this::addWidget);
        for (int i = 0; i < (light ? 3 : 6); i++) {
            boolean fine = i >= 3;
            var field = addWidget(new TextFieldWidgetMR(getOrCreateTextFieldManager(), font, leftPos + (fine ? 136 : 78),
                    topPos + 18 + 17 * (i % 3), fine ? 19 : 55, 14));
            field.setMaxLength(fine ? 2 : 9);
            field.setFilter(t -> t.matches(fine ? "[0-9]{0,2}" : "-?[0-9]{0,8}"));
            field.setTooltip(Tooltip.create(tr(fine ? "offset" : "coords")));
            fields[i] = field;
        }
        button(160, 17, 25, "OK", "save", this::save);
        button(160, 35, 25, "×", "remove", this::remove);
        if (light) {
            button(7, 17, 16, "<", "cycle", () -> select(-1));
            button(46, 17, 16, ">", "cycle", () -> select(1));
            button(136, 17, 20, "+", "new", () -> { if (points.size() < 16) { index = points.size(); load(); } });
            button(160, 53, 25, "×*", "clear", () -> {
                if (hasShiftDown()) { send(Options.CLEAR, 0, BlockPos.ZERO); points.clear(); index = 0; load(); }
            });
            addRenderableWidget(new AbstractSliderButton(leftPos + 7, topPos + 48, 55, 18, tr("level", level), level / 15.0) {
                @Override protected void updateMessage() { setMessage(tr("level", level)); }
                @Override protected void applyValue() {
                    int next = (int) Math.round(value * 15);
                    if (next != level) { level = next; send(Options.BRIGHTNESS, level, BlockPos.ZERO); }
                }
            });
        } else {
            hitButton = button(160, 53, 25, hit ? "+" : "-", "hit", () -> {
                hit = !hit; hitButton.setMessage(Component.literal(hit ? "+" : "-"));
                send(Options.HIT, hit ? 1 : 0, BlockPos.ZERO);
            });
            region(6, 15, 61, 69, "filter");
        }
        region(66, 16, 156, 69, light ? "coords" : "offset");
        region(158, 16, 187, 69, light ? "actions" : "hit");
        region(6, 72, 188, 111, light ? "lightHelp" : "dropHelp");
        if (light) region(6, 16, 63, 69, "lightHelp");
        load();
    }
    private void region(int x, int y, int right, int bottom, String key) {
        help.addHelpRegion(leftPos + x, topPos + y, leftPos + right, topPos + bottom, "gui.mr_more_modules.point." + key);
    }
    private ExtendedButton button(int x, int y, int width, String text, String tip, Runnable click) {
        var b = addRenderableWidget(new ExtendedButton(leftPos + x, topPos + y, width, 16, Component.literal(text), btn -> click.run()));
        b.setTooltip(Tooltip.create(tr(tip)));
        return b;
    }
    private void select(int delta) {
        index = points.isEmpty() ? 0 : Math.floorMod(index + delta, points.size());
        load();
    }
    private void load() {
        var p = index < points.size() ? points.get(index) : minecraft.player.blockPosition();
        int[] values = {p.getX(), p.getY(), p.getZ(), offset >> 8 & 15, offset >> 4 & 15, offset & 15};
        for (int i = 0; i < (light ? 3 : 6); i++) fields[i].setValue(Integer.toString(values[i]));
    }
    private void send(int action, int value, BlockPos pos) {
        Network.sendToServer(new Options.Edit(menu.containerId, action, value, pos));
    }
    private void remove() {
        if (index >= points.size()) return;
        send(Options.DELETE, index, BlockPos.ZERO);
        points.remove(index);
        index = Math.max(0, Math.min(index, points.size() - 1));
        load();
    }
    private void save() {
        int[] n = new int[6];
        try {
            for (int i = 0; i < (light ? 3 : 6); i++) n[i] = Integer.parseInt(fields[i].getValue());
        } catch (NumberFormatException e) { invalid(); return; }
        var p = new BlockPos(n[0], n[1], n[2]);
        if (minecraft.level.isOutsideBuildHeight(p) || !minecraft.level.getWorldBorder().isWithinBounds(p)
                || points.contains(p) && points.indexOf(p) != index || n[3] > 15 || n[4] > 15 || n[5] > 15) {
            invalid(); return;
        }
        if (index < points.size()) points.set(index, p); else points.add(p);
        send(Options.POSITION, index, p);
        if (!light) {
            offset = n[3] << 8 | n[4] << 4 | n[5];
            send(Options.OFFSET, offset, p);
        }
        minecraft.player.displayClientMessage(tr("bound", p.toShortString(), index + 1, light ? 16 : 1), true);
    }
    private void invalid() { minecraft.player.displayClientMessage(tr("invalid"), true); }

    @Override protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        super.renderBg(g, partial, mx, my);
        g.fill(leftPos + (light ? 6 : 67), topPos + 16, leftPos + 187, topPos + 70, 0xffc6c6c6);
        for (int i = 0; i < 3; i++) g.drawString(font, "XYZ".substring(i, i + 1), leftPos + 69, topPos + 21 + i * 17, RouterPanel.TEXT, false);
        if (light) {
            RouterPanel.centered(g, font, Component.literal(index < points.size() ? "" + (index + 1) : "+"), leftPos + 34, topPos + 21, 20, RouterPanel.TEXT);
            RouterPanel.centered(g, font, Component.literal(points.size() + "/16"), leftPos + 34, topPos + 36, 52, RouterPanel.TEXT);
            RouterPanel.centered(g, font, Component.literal((level > 0 ? 5 * points.size() : 0) + " FE/t"), leftPos + 34, topPos + 79, 53, RouterPanel.TEXT);
        } else timing.render(g, font);
    }
    @Override public void containerTick() {
        super.containerTick();
        help.setActive(question != null && question.isToggled());
        if (!light) timing.tick();
    }
    @Override public void removed() {
        if (!light) timing.flush();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(this);
        super.removed();
    }
    @Override public void onClose() { if (!light) timing.flush(); super.onClose(); }
    @Override protected boolean hasClickedOutside(double x, double y, int left, int top, int button) {
        return (light || !timing.contains(x, y)) && super.hasClickedOutside(x, y, left, top, button);
    }
    @Override public boolean mouseClicked(double x, double y, int button) {
        if (!light) timing.flush();
        return super.mouseClicked(x, y, button);
    }
    @Override public boolean keyPressed(int key, int scan, int mod) {
        if (!light) timing.beforeKey(key);
        return super.keyPressed(key, scan, mod);
    }
}
