package io.github.xieshzai233.routerlogistics.integration;

import io.github.xieshzai233.routerlogistics.copier.RouterCopier;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;

/** Retains the original data-driven ingredients and result; guards only the module input. */
public record PrecisionRecipe(ShapedRecipe recipe) implements CraftingRecipe {
    private boolean safeInput(CraftingInput input) {
        int modules = 0;
        for (int i = 0; i < input.size(); i++) {
            var stack = input.getItem(i);
            if (stack.is(me.desht.modularrouters.core.ModItems.DROPPER_MODULE.get())) {
                if (stack.getCount() != 1 || stack.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA)) return false;
                var augments = RouterCopier.augments(stack);
                if (augments.size() > me.desht.modularrouters.item.augment.AugmentItem.SLOTS) return false;
                for (var part : augments) if (!part.isEmpty() && (!(part.getItem() instanceof me.desht.modularrouters.item.augment.AugmentItem augment)
                        || part.getCount() > augment.getMaxAugments(io.github.xieshzai233.routerlogistics.RouterLogistics.PRECISION.get()))) return false;
                modules++;
            }
        }
        return modules == 1;
    }

    @Override public boolean matches(CraftingInput input, Level level) {
        return safeInput(input) && recipe.matches(input, level);
    }

    @Override public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        if (!safeInput(input)) return ItemStack.EMPTY;
        var result = recipe.assemble(input, registries);
        for (int i = 0; i < input.size(); i++) {
            var old = input.getItem(i);
            if (!old.is(me.desht.modularrouters.core.ModItems.DROPPER_MODULE.get())) continue;
            RouterCopier.copySettings(old, result);
            var augments = me.desht.modularrouters.core.ModDataComponents.AUGMENTS.get();
            if (old.has(augments)) result.set(augments, old.get(augments));
        }
        return result;
    }

    @Override public CraftingBookCategory category() { return recipe.category(); }
    @Override public String getGroup() { return recipe.getGroup(); }
    @Override public boolean canCraftInDimensions(int w, int h) { return recipe.canCraftInDimensions(w, h); }
    @Override public ItemStack getResultItem(HolderLookup.Provider registries) { return recipe.getResultItem(registries); }
    @Override public NonNullList<Ingredient> getIngredients() { return recipe.getIngredients(); }
    @Override public RecipeSerializer<?> getSerializer() { return RouterLogisticsRecipeTypes.PRECISION.get(); }

    public static final class Serializer implements RecipeSerializer<PrecisionRecipe> {
        @Override public MapCodec<PrecisionRecipe> codec() {
            return RecipeSerializer.SHAPED_RECIPE.codec().xmap(PrecisionRecipe::new, PrecisionRecipe::recipe);
        }
        @Override public StreamCodec<RegistryFriendlyByteBuf, PrecisionRecipe> streamCodec() {
            return RecipeSerializer.SHAPED_RECIPE.streamCodec().map(PrecisionRecipe::new, PrecisionRecipe::recipe);
        }
    }
}
