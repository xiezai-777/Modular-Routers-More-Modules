package io.github.xieshzai233.routerlogistics.client;

import com.hollingsworth.arsnouveau.common.items.data.BlockFillContents;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import io.github.xieshzai233.routerlogistics.RouterLogistics;
import io.github.xieshzai233.routerlogistics.logic.AirTransfer;
import io.github.xieshzai233.routerlogistics.integration.TankRouting;
import me.desht.modularrouters.client.gui.module.ModuleScreen;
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

    TankTransferScreen(ModuleMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        direction = TankRouting.direction(moduleItemStack);
        boolean air = menu.getType() == RouterLogistics.AIR_MENU.get();
        prefix = air ? "gui.mr_more_modules.air." : "gui.mr_more_modules.source.";
        rate = air ? AirTransfer.PER_RUN : TankRouting.PER_RUN;
        preview = air ? moduleItemStack.copy() : SourceJarPreview.create();
    }

    @Override public void init() {
        super.init();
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

    private Component directionTooltip(String mode) {
        return Component.translatable(prefix + mode).append("\n")
                .append(Component.translatable(prefix + "hint", rate));
    }

    @Override protected void renderBg(GuiGraphics graphics, float partialTicks, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTicks, mouseX, mouseY);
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
