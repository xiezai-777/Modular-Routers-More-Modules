package io.github.xieshzai233.routerlogistics.mixin;

import io.github.xieshzai233.routerlogistics.client.PlayerFeedingScreen;
import me.desht.modularrouters.client.ModularRoutersClient;
import me.desht.modularrouters.container.ModuleMenu;
import me.desht.modularrouters.core.ModMenuTypes;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = ModularRoutersClient.class, remap = false)
abstract class PlayerScreenRegistrationMixin {
    // ModuleScreen subscribes to Init.Post in its constructor. Replacing an already constructed
    // screen leaves an uninitialized listener behind. Replace only the player factory instead.
    @ModifyArg(method = "registerScreens", index = 1, at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/client/event/RegisterMenuScreensEvent;register(Lnet/minecraft/world/inventory/MenuType;Lnet/minecraft/client/gui/screens/MenuScreens$ScreenConstructor;)V"))
    private MenuScreens.ScreenConstructor<?, ?> mrmm$playerFactory(MenuType<?> type, MenuScreens.ScreenConstructor<?, ?> factory) {
        if (type != ModMenuTypes.PLAYER_MENU.get()) return factory;
        MenuScreens.ScreenConstructor<ModuleMenu, PlayerFeedingScreen> player = PlayerFeedingScreen::new;
        return player;
    }
}
