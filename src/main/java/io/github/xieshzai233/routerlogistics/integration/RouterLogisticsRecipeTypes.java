package io.github.xieshzai233.routerlogistics.integration;

import java.util.function.Supplier;
import java.util.stream.Stream;
import me.desht.modularrouters.core.ModDataComponents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.common.crafting.ICustomIngredient;
import net.neoforged.neoforge.common.crafting.IngredientType;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import io.github.xieshzai233.routerlogistics.RouterLogistics;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class RouterLogisticsRecipeTypes {
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, RouterLogistics.ID);
    public static final Supplier<SimpleCraftingRecipeSerializer<SafeModuleResetRecipe>> SAFE_MODULE_RESET =
            SERIALIZERS.register("safe_module_reset", () -> new SimpleCraftingRecipeSerializer<>(SafeModuleResetRecipe::new));
    public static final Supplier<RecipeSerializer<ChemicalTierRecipe>> CHEMICAL_TIER =
            SERIALIZERS.register("chemical_tier", ChemicalTierRecipe.Serializer::new);

    public static final Supplier<RecipeSerializer<ModuleTierRecipe>> MODULE_TIER =
            SERIALIZERS.register("module_tier", ModuleTierRecipe.Serializer::new);

    public static final Supplier<RecipeSerializer<PrecisionRecipe>> PRECISION =
            SERIALIZERS.register("precision", PrecisionRecipe.Serializer::new);

    private static final DeferredRegister<IngredientType<?>> INGREDIENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.INGREDIENT_TYPES, RouterLogistics.ID);
    private static final Supplier<IngredientType<EmptyEquipment>> EMPTY_EQUIPMENT =
            INGREDIENTS.register("empty_equipment", () -> new IngredientType<>(
                    BuiltInRegistries.ITEM.byNameCodec().fieldOf("item").xmap(EmptyEquipment::new, EmptyEquipment::item)));

    /** Recipes which consume the host and cannot carry its contents must not destroy installed items. */
    public record EmptyEquipment(Item item) implements ICustomIngredient {
        @Override public boolean test(ItemStack stack) {
            return stack != null && stack.is(item) && !stack.has(DataComponents.BLOCK_ENTITY_DATA)
                    && stack.getOrDefault(ModDataComponents.SAVED_MODULES.get(), ItemContainerContents.EMPTY).nonEmptyStream().findAny().isEmpty()
                    && stack.getOrDefault(ModDataComponents.SAVED_UPGRADES.get(), ItemContainerContents.EMPTY).nonEmptyStream().findAny().isEmpty()
                    && stack.getOrDefault(ModDataComponents.AUGMENTS.get(), ItemContainerContents.EMPTY).nonEmptyStream().findAny().isEmpty();
        }

        @Override public Stream<ItemStack> getItems() { return Stream.of(new ItemStack(item)); }
        @Override public boolean isSimple() { return false; }
        @Override public IngredientType<?> getType() { return EMPTY_EQUIPMENT.get(); }
    }

    private RouterLogisticsRecipeTypes() {}

    public static void register(net.neoforged.bus.api.IEventBus modBus) {
        INGREDIENTS.register(modBus);
        RouterLogistics.registerWithLegacyAliases(SERIALIZERS, modBus);
    }
}
