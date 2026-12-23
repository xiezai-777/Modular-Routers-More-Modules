package io.github.xieshzai233.routerlogistics.client;

import io.github.xieshzai233.routerlogistics.ServerPolicy;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import io.github.xieshzai233.routerlogistics.RouterLogistics;
import io.github.xieshzai233.routerlogistics.logic.AirTransfer;
import io.github.xieshzai233.routerlogistics.integration.TankRouting;
import me.desht.modularrouters.client.gui.MouseOverHelp;
import me.desht.modularrouters.client.gui.module.AbstractModuleScreen;
import me.desht.modularrouters.client.gui.widgets.button.TexturedToggleButton;
import me.desht.modularrouters.client.util.XYPoint;
import me.desht.modularrouters.container.ModuleMenu;
import me.desht.modularrouters.item.module.FluidModule1.FluidDirection;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Preserve the native target/augment and inventory layout, adding the Source or air direction control. */
class TankTransferScreen extends AbstractModuleScreen {
    protected final net.minecraft.world.item.ItemStack moduleItemStack;
    private FluidDirection direction;
    private final ItemStack preview;
    private final String prefix;
    private final int rate;
    private final boolean air;
    protected MouseOverHelp help;
    private MouseOverHelp.Button question;

    TankTransferScreen(ModuleMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        moduleItemStack = menu.getLocator().getModuleStack(inventory.player);
        direction = TankRouting.direction(moduleItemStack);
        air = menu.getType() == RouterLogistics.AIR_MENU.get();
        prefix = air ? "gui.mr_more_modules.air." : "gui.mr_more_modules.source.";
        rate = air ? ServerPolicy.Rate.AIR.cap(AirTransfer.PER_RUN) : ServerPolicy.Rate.SOURCE.cap(TankRouting.PER_RUN);
        preview = air ? AirModuleScreen.icon(io.github.xieshzai233.routerlogistics.integration.AirSlots.ranged(moduleItemStack)
                ? "air_canister" : "reinforced_air_canister") : SourceJarPreview.create();
    }

    @Override public void init() {
        getOrCreateTextFieldManager().clear();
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
                prefix + "direction_help");
        addRenderableWidget(new TexturedToggleButton(leftPos + TransferDirectionIcons.BUTTON_X,
                topPos + TransferDirectionIcons.BUTTON_Y, 16, 16, direction == FluidDirection.IN, this::sendToServer) {
            @Override public java.util.List<Component> getTooltipLines() {
                return java.util.List.of(directionTooltip(isToggled() ? "input" : "output"));
            }

            @Override protected XYPoint getTextureXY() { return new XYPoint(isToggled() ? 160 : 176, 16); }

            @Override public void toggle() {
                super.toggle();
                direction = isToggled() ? FluidDirection.IN : FluidDirection.OUT;
                me.desht.modularrouters.util.ModuleHelper.validateNBTForWriting(moduleItemStack).putByte("FluidDir", (byte) direction.ordinal());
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

    @Override protected void setupButtonVisibility() {
        super.setupButtonVisibility();
        RouterPanel.hideItemRegulator(this);
    }

    @Override protected void renderBg(GuiGraphics graphics, float partialTicks, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTicks, mouseX, mouseY);
        graphics.blit(RouterPanel.MODULE, leftPos + 8, topPos + 17, 204, 0, 52, 52);
        TransferDirectionIcons.renderRouter(graphics, leftPos, topPos);
        TransferDirectionIcons.renderTarget(graphics, leftPos, topPos, preview);
    }

    /** Link Ars types only when an Ars module screen is actually opened. */
    private static final class SourceJarPreview {
        private static ItemStack create() {
            var stack = new ItemStack(BlockRegistry.SOURCE_JAR.get());
            // A detached display stack selects the half-full baked model; no inventory or tank is modified.
            stack.getOrCreateTagElement("BlockEntityTag").putInt("source", 5000);
            return stack;
        }
    }

    @Override protected net.minecraft.nbt.CompoundTag buildMessageData() {
        var tag = super.buildMessageData();
        tag.putByte("FluidDir", (byte) direction.ordinal());
        return tag;
    }
    @Override public void removed() {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(this);
        super.removed();
    }
}
