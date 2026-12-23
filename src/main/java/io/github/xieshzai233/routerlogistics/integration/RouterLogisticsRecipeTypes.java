package io.github.xieshzai233.routerlogistics.integration;

import io.github.xieshzai233.routerlogistics.transfer.ModuleDataPolicy;
import io.github.xieshzai233.routerlogistics.transfer.SettingsStore;

import io.github.xieshzai233.routerlogistics.copier.RouterCopier;

import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import io.github.xieshzai233.routerlogistics.RouterLogistics;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraftforge.registries.DeferredRegister;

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

    private static final net.minecraft.resources.ResourceLocation EMPTY =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(RouterLogistics.ID, "empty_equipment");
    private static final EmptySerializer SERIALIZER = new EmptySerializer();

    private static final class EmptyEquipment extends net.minecraftforge.common.crafting.AbstractIngredient {
        private final Item item;
        EmptyEquipment(Item item) {
            super(Stream.of(new ItemValue(new ItemStack(item))));
            this.item = item;
        }
        @Override public boolean test(ItemStack stack) {
            if (stack == null || !stack.is(item)) return false;
            var root = SettingsStore.root(stack);
            return !root.contains("BlockEntityTag") && !root.contains("Modules") && !root.contains("Upgrades")
                    && ModuleDataPolicy.emptyMekStorage(root)
                    && RouterCopier.augments(stack).isEmpty() && ModuleDataPolicy.resetAllowed(stack);
        }
        @Override public boolean isSimple() { return false; }
        @Override public EmptySerializer getSerializer() { return SERIALIZER; }
        @Override public com.google.gson.JsonObject toJson() {
            var json = new com.google.gson.JsonObject();
            json.addProperty("type", EMPTY.toString());
            json.addProperty("item", BuiltInRegistries.ITEM.getKey(item).toString());
            return json;
        }
    }

    private static final class EmptySerializer implements net.minecraftforge.common.crafting.IIngredientSerializer<EmptyEquipment> {
        public EmptyEquipment parse(com.google.gson.JsonObject json) {
            return new EmptyEquipment(net.minecraft.util.GsonHelper.getAsItem(json, "item"));
        }
        public EmptyEquipment parse(net.minecraft.network.FriendlyByteBuf buf) {
            return new EmptyEquipment(buf.readById(BuiltInRegistries.ITEM));
        }
        public void write(net.minecraft.network.FriendlyByteBuf buf, EmptyEquipment value) {
            buf.writeId(BuiltInRegistries.ITEM, value.item);
        }
    }

    public static void register(net.minecraftforge.eventbus.api.IEventBus modBus) {
        SERIALIZERS.register(modBus);
        modBus.addListener((net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent event) ->
                event.enqueueWork(() -> net.minecraftforge.common.crafting.CraftingHelper.register(EMPTY, SERIALIZER)));
    }
}
