package io.github.xieshzai233.routerlogistics.integration;

import io.github.xieshzai233.routerlogistics.transfer.ModuleDataPolicy;
import io.github.xieshzai233.routerlogistics.transfer.TransferModule;

import io.github.xieshzai233.routerlogistics.module.fluid.FluidModule3;
import io.github.xieshzai233.routerlogistics.module.player.PlayerPowerModule;

import io.github.xieshzai233.routerlogistics.copier.RouterCopier;

import me.desht.modularrouters.core.ModItems;
import me.desht.modularrouters.item.module.ModuleItem;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;

import net.minecraft.world.level.Level;

/** Keep the shaped layout for recipe viewers and carry compatible settings across fluid, air and power tiers. */
public final class ModuleTierRecipe extends ShapedRecipe {
    private final ShapedRecipe original;

    private ModuleTierRecipe(ShapedRecipe original) {
        super(original.getId(), original.getGroup(), original.category(), original.getWidth(), original.getHeight(),
                original.getIngredients(), original.getResultItem(null), original.showNotification());
        // Retain the original key and pattern for JSON encoding.
        this.original = original;
    }

    private ItemStack upgradeInput(CraftingContainer input) {
        if (!(getResultItem(null).getItem() instanceof ModuleItem target)) return ItemStack.EMPTY;
        ItemStack source = ItemStack.EMPTY;
        for (int i = 0; i < input.getContainerSize(); i++) {
            var stack = input.getItem(i);
            boolean fluid = stack.is(ModItems.FLUID_MODULE_2.get()) && target instanceof FluidModule3;
            if (!fluid && !(stack.getItem() instanceof TransferModule)) continue;
            if (!source.isEmpty() || !ModuleDataPolicy.resetAllowed(stack)) return ItemStack.EMPTY;
            if (stack.getCount() != 1 && (!fluid || !RouterCopier.augments(stack).isEmpty())) return ItemStack.EMPTY;
            boolean air = stack.getItem() instanceof AirSlots.Host && target instanceof AirSlots.Host;
            boolean power = stack.getItem() instanceof PlayerPowerModule && target instanceof PlayerPowerModule;
            if ((!air && !power && !fluid) || !RouterCopier.compatibleAugments(stack, target)) return ItemStack.EMPTY;
            source = stack;
        }
        return source;
    }

    @Override public boolean matches(CraftingContainer input, Level level) {
        return super.matches(input, level) && !upgradeInput(input).isEmpty();
    }

    @Override public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
        if (!super.matches(input, null)) return ItemStack.EMPTY;
        var source = upgradeInput(input);
        if (source.isEmpty()) return ItemStack.EMPTY;
        var result = super.assemble(input, registries);
        // Keep the output's bind-on-craft marker. Never copy the previous player's identity.
        RouterCopier.copySettings(source, result);
        RouterCopier.setAugments(result, RouterCopier.augments(source));
        return result;
    }

    @Override public RecipeSerializer<?> getSerializer() { return RouterLogisticsRecipeTypes.MODULE_TIER.get(); }

    public static final class Serializer implements RecipeSerializer<ModuleTierRecipe> {
        @Override public ModuleTierRecipe fromJson(ResourceLocation id, com.google.gson.JsonObject data) {
            return new ModuleTierRecipe(RecipeSerializer.SHAPED_RECIPE.fromJson(id, data));
        }
        @Override public ModuleTierRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            return new ModuleTierRecipe(RecipeSerializer.SHAPED_RECIPE.fromNetwork(id, buf));
        }
        @Override public void toNetwork(FriendlyByteBuf buf, ModuleTierRecipe value) {
            RecipeSerializer.SHAPED_RECIPE.toNetwork(buf, value.original);
        }
    }
}
