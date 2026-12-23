package io.github.xieshzai233.routerlogistics.integration;

import io.github.xieshzai233.routerlogistics.transfer.ModuleDataPolicy;

import io.github.xieshzai233.routerlogistics.copier.RouterCopier;

import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;

/** Retains the original data-driven ingredients and result; guards only the module input. */
public record PrecisionRecipe(ShapedRecipe recipe) implements CraftingRecipe {
    @Override public ResourceLocation getId() { return recipe.getId(); }
    private boolean safeInput(CraftingContainer input) {
        int modules = 0;
        for (int i = 0; i < input.getContainerSize(); i++) {
            var stack = input.getItem(i);
            if (stack.is(me.desht.modularrouters.core.ModItems.DROPPER_MODULE.get())) {
                if (stack.getCount() != 1 || !ModuleDataPolicy.resetAllowed(stack)) return false;
                var augments = RouterCopier.augments(stack);
                if (augments.size() > me.desht.modularrouters.item.augment.AugmentItem.SLOTS) return false;
                for (var part : augments) if (!part.isEmpty() && (!(part.getItem() instanceof me.desht.modularrouters.item.augment.AugmentItem augment)
                        || part.getCount() > augment.getMaxAugments(io.github.xieshzai233.routerlogistics.RouterLogistics.PRECISION.get()))) return false;
                modules++;
            }
        }
        return modules == 1;
    }

    @Override public boolean matches(CraftingContainer input, Level level) {
        return safeInput(input) && recipe.matches(input, level);
    }

    @Override public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
        if (!safeInput(input)) return ItemStack.EMPTY;
        var result = recipe.assemble(input, registries);
        for (int i = 0; i < input.getContainerSize(); i++) {
            var old = input.getItem(i);
            if (!old.is(me.desht.modularrouters.core.ModItems.DROPPER_MODULE.get())) continue;
            RouterCopier.copySettings(old, result);
            RouterCopier.setAugments(result, RouterCopier.augments(old));
        }
        return result;
    }

    @Override public CraftingBookCategory category() { return recipe.category(); }
    @Override public String getGroup() { return recipe.getGroup(); }
    @Override public boolean canCraftInDimensions(int w, int h) { return recipe.canCraftInDimensions(w, h); }
    @Override public ItemStack getResultItem(RegistryAccess registries) { return recipe.getResultItem(registries); }
    @Override public NonNullList<Ingredient> getIngredients() { return recipe.getIngredients(); }
    @Override public RecipeSerializer<?> getSerializer() { return RouterLogisticsRecipeTypes.PRECISION.get(); }

    public static final class Serializer implements RecipeSerializer<PrecisionRecipe> {
        @Override public PrecisionRecipe fromJson(ResourceLocation id, com.google.gson.JsonObject data) {
            return new PrecisionRecipe(RecipeSerializer.SHAPED_RECIPE.fromJson(id, data));
        }
        @Override public PrecisionRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            return new PrecisionRecipe(RecipeSerializer.SHAPED_RECIPE.fromNetwork(id, buf));
        }
        @Override public void toNetwork(FriendlyByteBuf buf, PrecisionRecipe value) {
            RecipeSerializer.SHAPED_RECIPE.toNetwork(buf, value.recipe);
        }
    }
}
