package io.github.xieshzai233.routerlogistics.integration;

import io.github.xieshzai233.routerlogistics.transfer.ModuleDataPolicy;

import io.github.xieshzai233.routerlogistics.module.player.PlayerPowerModule;

import io.github.xieshzai233.routerlogistics.copier.RouterCopier;

import me.desht.modularrouters.recipe.ResetModuleRecipe;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** Compatibility replacement for Modular Routers' generic reset recipe. */
public final class SafeModuleResetRecipe extends ResetModuleRecipe {
    public SafeModuleResetRecipe(ResourceLocation id, CraftingBookCategory category) { super(id, category); }

    @Override public boolean matches(CraftingContainer input, Level level) {
        for (int slot = 0; slot < input.getContainerSize(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (stack.getItem() instanceof PlayerPowerModule) {
                // Unbinding copies the stack, including unresolved evidence and the execution guard.
                if (!PlayerPowerModule.canUnbind(stack)) return false;
                continue;
            }
            if (!stack.isEmpty() && (!ModuleDataPolicy.resetAllowed(stack) || !RouterCopier.augments(stack).isEmpty())) return false;
        }
        return super.matches(input, level);
    }

    @Override public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
        if (!matches(input, null)) return ItemStack.EMPTY;
        for (int slot = 0; slot < input.getContainerSize(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (stack.getItem() instanceof PlayerPowerModule) return PlayerPowerModule.unbind(stack);
        }
        return super.assemble(input, registries);
    }

    @Override public RecipeSerializer<?> getSerializer() { return RouterLogisticsRecipeTypes.SAFE_MODULE_RESET.get(); }
}
