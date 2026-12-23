package io.github.xieshzai233.routerlogistics.integration;

import io.github.xieshzai233.routerlogistics.transfer.ModuleDataPolicy;
import io.github.xieshzai233.routerlogistics.transfer.TransferModule;

import io.github.xieshzai233.routerlogistics.module.fluid.FluidModule3;
import io.github.xieshzai233.routerlogistics.module.player.PlayerPowerModule;

import io.github.xieshzai233.routerlogistics.copier.RouterCopier;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import me.desht.modularrouters.core.ModDataComponents;
import me.desht.modularrouters.core.ModItems;
import me.desht.modularrouters.item.module.ModuleItem;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.level.Level;

/** Keep the shaped layout for recipe viewers and carry compatible settings across fluid, air and power tiers. */
public final class ModuleTierRecipe extends ShapedRecipe {
    private final ShapedRecipe original;

    private ModuleTierRecipe(ShapedRecipe original) {
        super(original.getGroup(), original.category(),
                new ShapedRecipePattern(original.getWidth(), original.getHeight(), original.getIngredients(), Optional.empty()),
                original.getResultItem(null), original.showNotification());
        // Retain the original key and pattern for JSON encoding.
        this.original = original;
    }

    private ItemStack upgradeInput(CraftingInput input) {
        if (!(getResultItem(null).getItem() instanceof ModuleItem target)) return ItemStack.EMPTY;
        ItemStack source = ItemStack.EMPTY;
        for (int i = 0; i < input.size(); i++) {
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

    @Override public boolean matches(CraftingInput input, Level level) {
        return super.matches(input, level) && !upgradeInput(input).isEmpty();
    }

    @Override public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        if (!super.matches(input, null)) return ItemStack.EMPTY;
        var source = upgradeInput(input);
        if (source.isEmpty()) return ItemStack.EMPTY;
        var result = super.assemble(input, registries);
        // Keep the output's bind-on-craft marker. Never copy the previous player's identity.
        RouterCopier.copySettings(source, result);
        var augments = ModDataComponents.AUGMENTS.get();
        if (source.has(augments)) result.set(augments, source.get(augments));
        return result;
    }

    @Override public RecipeSerializer<?> getSerializer() { return RouterLogisticsRecipeTypes.MODULE_TIER.get(); }

    public static final class Serializer implements RecipeSerializer<ModuleTierRecipe> {
        @Override public MapCodec<ModuleTierRecipe> codec() {
            return RecipeSerializer.SHAPED_RECIPE.codec().xmap(ModuleTierRecipe::new, r -> r.original);
        }

        @Override public StreamCodec<RegistryFriendlyByteBuf, ModuleTierRecipe> streamCodec() {
            return RecipeSerializer.SHAPED_RECIPE.streamCodec().map(ModuleTierRecipe::new, r -> r.original);
        }
    }
}
