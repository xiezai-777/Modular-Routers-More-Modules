package io.github.xieshzai233.routerlogistics.integration;

import io.github.xieshzai233.routerlogistics.transfer.ModuleDataPolicy;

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
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;

/** Preserve data-driven ingredient checks, including the empty tank, when converting a module. */
public record ChemicalTierRecipe(ShapelessRecipe recipe) implements CraftingRecipe {
    @Override public ResourceLocation getId() { return recipe.getId(); }
    private boolean safeInput(CraftingContainer input) {
        int modules = 0;
        for (int i = 0; i < input.getContainerSize(); i++) {
            var stack = input.getItem(i);
            if (stack.getItem() instanceof ChemicalModuleOptions) {
                if (!ModuleDataPolicy.pristineForTierConversion(stack)) return false;
                modules++;
            }
        }
        return modules == 1;
    }

    @Override public boolean matches(CraftingContainer input, Level level) {
        return safeInput(input) && recipe.matches(input, level);
    }

    @Override public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
        // ShapelessRecipe does not consult the level. Recheck the ingredients in case
        // the input tank changed after the recipe was matched.
        return matches(input, null) ? recipe.assemble(input, registries) : ItemStack.EMPTY;
    }

    @Override public CraftingBookCategory category() { return recipe.category(); }
    @Override public String getGroup() { return recipe.getGroup(); }
    @Override public boolean canCraftInDimensions(int w, int h) { return recipe.canCraftInDimensions(w, h); }
    @Override public ItemStack getResultItem(RegistryAccess registries) { return recipe.getResultItem(registries); }
    @Override public NonNullList<Ingredient> getIngredients() { return recipe.getIngredients(); }
    @Override public RecipeSerializer<?> getSerializer() { return RouterLogisticsRecipeTypes.CHEMICAL_TIER.get(); }

    public static final class Serializer implements RecipeSerializer<ChemicalTierRecipe> {
        @Override public ChemicalTierRecipe fromJson(ResourceLocation id, com.google.gson.JsonObject data) {
            return new ChemicalTierRecipe(RecipeSerializer.SHAPELESS_RECIPE.fromJson(id, data));
        }
        @Override public ChemicalTierRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            return new ChemicalTierRecipe(RecipeSerializer.SHAPELESS_RECIPE.fromNetwork(id, buf));
        }
        @Override public void toNetwork(FriendlyByteBuf buf, ChemicalTierRecipe value) {
            RecipeSerializer.SHAPELESS_RECIPE.toNetwork(buf, value.recipe);
        }
    }
}
