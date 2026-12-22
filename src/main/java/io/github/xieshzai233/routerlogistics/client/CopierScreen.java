package io.github.xieshzai233.routerlogistics.client;

import io.github.xieshzai233.routerlogistics.integration.RouterCopier;
import me.desht.modularrouters.client.gui.MouseOverHelp;
import me.desht.modularrouters.client.util.TintColor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import java.util.*;
import static io.github.xieshzai233.routerlogistics.integration.RouterCopier.tr;

/** Blueprint slots are previews only. No client-supplied material lists are sent to the server. */
final class CopierScreen extends Screen {
    private final List<ItemStack> slots;
    private final List<Map.Entry<Item, Integer>> materials;
    private final Component source;
    private MouseOverHelp.Button question;
    private int left, top, scroll;

    static void open(boolean offhand) {
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        var stack = offhand ? mc.player.getOffhandItem() : mc.player.getMainHandItem();
        if (stack.getItem() instanceof RouterCopier && !RouterCopier.blueprint(stack).isEmpty())
            mc.setScreen(new CopierScreen(stack));
    }
    private CopierScreen(ItemStack stack) {
        super(stack.getHoverName());
        var tag = RouterCopier.blueprint(stack);
        source = Component.literal(tag.getString("source"));
        slots = RouterCopier.preview(tag, Minecraft.getInstance().player.level().registryAccess());
        Map<Item, Integer> required = new LinkedHashMap<>();
        for (var part : slots) if (!part.isEmpty()) {
            required.merge(part.getItem(), part.getCount(), Integer::sum);
            for (var a : RouterCopier.augments(part)) if (!a.isEmpty()) required.merge(a.getItem(), a.getCount(), Integer::sum);
        }
        materials = List.copyOf(required.entrySet());
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override protected void init() {
        left = (width - RouterPanel.WIDTH) / 2;
        top = (height - 194) / 2;
        question = addRenderableWidget(new MouseOverHelp.Button(left + 159, top + 2));
    }
    @Override public boolean mouseScrolled(double x, double y, double amount) {
        scroll = net.minecraft.util.Mth.clamp(scroll - (int) Math.signum(amount), 0, Math.max(0, materials.size() - 5));
        return true;
    }
    @Override public void render(GuiGraphics g, int mx, int my, float delta) {
        renderBackground(g);
        super.render(g, mx, my, delta);
        RouterPanel.frame(g, left, top, 194, TintColor.WHITE);
        RouterPanel.centered(g, font, title, left + 83, top + 7, 144, RouterPanel.TEXT);
        RouterPanel.centered(g, font, source, left + 88, top + 20, 160, RouterPanel.TEXT);
        ItemStack hover = ItemStack.EMPTY;
        for (int i = 0; i < slots.size(); i++) {
            int x = left + 7 + i % 9 * 18, y = top + 33 + i / 9 * 19;
            var item = slots.get(i);
            RouterPanel.slot(g, x, y);
            g.renderItem(item, x + 1, y + 1);
            g.renderItemDecorations(font, item, x + 1, y + 1);
            if (mx >= x && mx < x + 18 && my >= y && my < y + 18) hover = item;
        }
        RouterPanel.centered(g, font, tr("materials", scroll + Math.min(5, materials.size()), materials.size()),
                left + 88, top + 76, 158, RouterPanel.TEXT);
        for (int i = scroll; i < Math.min(scroll + 5, materials.size()); i++) {
            var entry = materials.get(i);
            var stack = new ItemStack(entry.getKey());
            int have = minecraft.player.getInventory().items.stream().filter(s -> s.is(entry.getKey())).mapToInt(ItemStack::getCount).sum();
            int y = top + 90 + (i - scroll) * 19;
            RouterPanel.slot(g, left + 7, y);
            g.renderItem(stack, left + 8, y + 1);
            RouterPanel.centered(g, font, stack.getHoverName(), left + 77, y + 5, 98, RouterPanel.TEXT);
            String count = have + "/" + entry.getValue();
            g.drawString(font, count, left + 168 - font.width(count), y + 5, have >= entry.getValue() ? 0x16642c : 0xa53020, false);
        }
        question.render(g, mx, my, delta);
        if (question.isToggled()) g.renderTooltip(font, font.split(tr("help"), 175), mx, my);
        else if (!hover.isEmpty()) g.renderTooltip(font, hover, mx, my);
    }
}
