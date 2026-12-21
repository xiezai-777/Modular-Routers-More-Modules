package io.github.xieshzai233.routerlogistics.client;

import com.hollingsworth.arsnouveau.common.items.data.BlockFillContents;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import io.github.xieshzai233.routerlogistics.RouterLogistics;
import io.github.xieshzai233.routerlogistics.logic.AirTransfer;
import io.github.xieshzai233.routerlogistics.integration.TankRouting;
import me.desht.modularrouters.client.gui.MouseOverHelp;
import me.desht.modularrouters.client.gui.module.ModuleScreen;
import me.desht.modularrouters.item.module.IRangedModule;
import me.desht.modularrouters.client.gui.widgets.button.TexturedToggleButton;
import me.desht.modularrouters.client.util.XYPoint;
import me.desht.modularrouters.container.ModuleMenu;
import me.desht.modularrouters.core.ModDataComponents;
import me.desht.modularrouters.logic.settings.TransferDirection;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Preserve the native target/augment and inventory layout, adding the Source or air direction control. */
class TankTransferScreen extends ModuleScreen {
    private TransferDirection direction;
    private final ItemStack preview;
    private final String prefix;
    private final int rate;
    private final boolean air;
    protected MouseOverHelp help;
    private MouseOverHelp.Button question;

    TankTransferScreen(ModuleMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        direction = TankRouting.direction(moduleItemStack);
        air = menu.getType() == RouterLogistics.AIR_MENU.get();
        prefix = air ? "gui.mr_more_modules.air." : "gui.mr_more_modules.source.";
        rate = air ? AirTransfer.PER_RUN : TankRouting.PER_RUN;
        preview = air ? AirModuleScreen.icon(moduleItemStack.getItem() instanceof IRangedModule
                ? "air_canister" : "reinforced_air_canister") : SourceJarPreview.create();
    }

    @Override public void init() {
        boolean active = question != null && question.isToggled();
        help = new MouseOverHelp(this);
        super.init();
        for (var child : children()) {
            if (child instanceof MouseOverHelp.Button button) {
                question = button;
                button.setToggled(active);
            } else if (child instanceof TexturedToggleButton toggle) {
                int x = toggle.getX() - leftPos, y = toggle.getY() - topPos;
                // Only the five filter controls. Termination at (45,93) remains independent.
                if ((y == 75 && x <= 45) || (y == 93 && x <= 25)) {
                    toggle.setToggled(false);
                    toggle.active = toggle.visible = false;
                }
            }
        }
        help.setActive(active);
        if (!air) {
            help.addHelpRegion(leftPos + 6, topPos + 16, leftPos + 62, topPos + 92, prefix + "filters_help");
            help.addHelpRegion(leftPos + 44, topPos + 92, leftPos + 62, topPos + 110, prefix + "termination_help");
            help.addHelpRegion(leftPos + 68, topPos + 16, leftPos + 122, topPos + 70, "modularrouters.guiText.popup.noDirection");
            help.addHelpRegion(leftPos + 77, topPos + 74, leftPos + 113, topPos + 110, "modularrouters.guiText.popup.augments");
        }
        TransferDirectionIcons.addHelp(this, false,
                Component.translatable(prefix + "hint", rate));
        addRenderableWidget(new TexturedToggleButton(leftPos + TransferDirectionIcons.BUTTON_X,
                topPos + TransferDirectionIcons.BUTTON_Y, 16, 16, direction == TransferDirection.TO_ROUTER, this::sendToServer) {
            {
                setTooltips(directionTooltip("output"), directionTooltip("input"));
            }

            @Override protected XYPoint getTextureXY() { return new XYPoint(isToggled() ? 160 : 176, 16); }

            @Override public void toggle() {
                super.toggle();
                direction = isToggled() ? TransferDirection.TO_ROUTER : TransferDirection.FROM_ROUTER;
                moduleItemStack.set(ModDataComponents.FLUID_SETTINGS.get(), TankRouting.settings(direction));
            }
        });
    }

    @Override public MouseOverHelp getMouseOverHelp() {
        return help == null ? super.getMouseOverHelp() : help;
    }

    @Override public void containerTick() {
        super.containerTick();
        help.setActive(question != null && question.isToggled());
    }

    private Component directionTooltip(String mode) {
        return Component.translatable(prefix + mode).append("\n")
                .append(Component.translatable(prefix + "hint", rate));
    }

    @Override protected void renderBg(GuiGraphics graphics, float partialTicks, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTicks, mouseX, mouseY);
        graphics.blit(GUI_TEXTURE, leftPos + 8, topPos + 17, 204, 0, 52, 52);
        RouterPanel.centered(graphics, font, Component.translatable(prefix + "filters_off"),
                leftPos + 34, topPos + 78, 56, 0xff606060);
        TransferDirectionIcons.renderRouter(graphics, leftPos, topPos);
        TransferDirectionIcons.renderTarget(graphics, leftPos, topPos, preview);
    }

    /** Link Ars types only when an Ars module screen is actually opened. */
    private static final class SourceJarPreview {
        private static ItemStack create() {
            var stack = new ItemStack(BlockRegistry.SOURCE_JAR.get());
            // A detached display stack selects the half-full baked model; no inventory or tank is modified.
            stack.set(DataComponentRegistry.BLOCK_FILL_CONTENTS, new BlockFillContents(5_000));
            return stack;
        }
    }

    @Override protected void buildComponentPatch(DataComponentPatch.Builder builder) {
        super.buildComponentPatch(builder);
        builder.set(ModDataComponents.FLUID_SETTINGS.get(), TankRouting.settings(direction));
    }
}
