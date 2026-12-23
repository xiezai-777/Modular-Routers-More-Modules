package io.github.xieshzai233.routerlogistics.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** Every shipped item needs a model, a recipe, both language keys and a book entry in the MR manual. */
class ResourceCoverageTest {
    private static final Map<String, String> ITEMS = Map.ofEntries(
            Map.entry("air_transfer_upgrade", "upgrades"),
            Map.entry("air_module_mk2", "modules"),
            Map.entry("air_module_mk3", "modules"),
            Map.entry("fluid_distribution_module", "modules"),
            Map.entry("fluid_module_mk3", "modules"),
            Map.entry("chemical_module_mk1", "modules"),
            Map.entry("chemical_module_mk2", "modules"),
            Map.entry("chemical_module_mk3", "modules"),
            Map.entry("chemical_distribution_module", "modules"),
            Map.entry("player_power_module_mk1", "modules"),
            Map.entry("player_power_module_mk2", "modules"),
            Map.entry("source_module", "modules"),
            Map.entry("component_filter", "filters"),
            Map.entry("timing_augment", "augments"),
            Map.entry("chemical_transfer_augment", "augments"),
            Map.entry("chemical_transfer_upgrade", "upgrades"));

    @Test void everyItemHasModelRecipeAndBothLanguages() throws Exception {
        for (var entry : ITEMS.entrySet()) {
            String id = entry.getKey();
            String model = text("assets/mr_more_modules/models/item/" + id + ".json");
            assertTrue(model.contains("mr_more_modules:item/"), id);
            String recipe = text("data/mr_more_modules/recipe/" + id + ".json");
            if (List.of("chemical_module_mk2", "chemical_module_mk3", "chemical_distribution_module").contains(id)) {
                assertTrue(recipe.contains("\"type\": \"mr_more_modules:chemical_tier\""), id);
            } else assertTrue(recipe.contains("mr_more_modules:" + id), id);
            for (String lang : List.of("en_us", "zh_cn")) {
                assertTrue(text("assets/mr_more_modules/lang/" + lang + ".json").contains("item.mr_more_modules." + id), id);
            }
        }
    }

    @Test void stateSensitiveRecipesUseGuardedSerializers() throws Exception {
        assertTrue(text("data/modularrouters/recipe/reset_module.json")
                .contains("\"type\": \"mr_more_modules:safe_module_reset\""));
        for (String id : List.of("chemical_module_mk2", "chemical_module_mk3", "chemical_distribution_module")) {
            assertTrue(text("data/mr_more_modules/recipe/" + id + ".json")
                    .contains("\"type\": \"mr_more_modules:chemical_tier\""), id);
        }
    }

    @Test void consumingRecipesRequireTheRouterAndModuleInputsToBeEmpty() throws Exception {
        var expected = Map.of("router_copier", List.of("modular_router"),
                "fluid_distribution_module", List.of("fluid_module_2"),
                "player_power_module_mk1", List.of("energy_output_module", "player_module"));
        for (var entry : expected.entrySet()) {
            var recipe = com.google.gson.JsonParser.parseString(
                    text("data/mr_more_modules/recipe/" + entry.getKey() + ".json")).getAsJsonObject();
            var ingredients = recipe.has("key") ? recipe.getAsJsonObject("key").asMap().values()
                    : recipe.getAsJsonArray("ingredients").asList();
            var guarded = new java.util.HashSet<String>();
            for (var ingredient : ingredients) {
                var input = ingredient.getAsJsonObject();
                if (input.has("type") && input.get("type").getAsString().equals("mr_more_modules:empty_equipment"))
                    guarded.add(input.get("item").getAsString());
            }
            assertEquals(entry.getValue().stream().map(id -> "modularrouters:" + id).collect(java.util.stream.Collectors.toSet()),
                    guarded, entry.getKey());
        }
    }

    @Test void higherTiersConsumeOneModuleOfThePreviousTier() throws Exception {
        var previous = Map.of(
                "fluid_module_mk3", "modularrouters:fluid_module_2",
                "chemical_module_mk2", "mr_more_modules:chemical_module_mk1",
                "chemical_module_mk3", "mr_more_modules:chemical_module_mk2",
                "air_module_mk3", "mr_more_modules:air_module_mk2",
                "player_power_module_mk2", "mr_more_modules:player_power_module_mk1");
        for (var entry : previous.entrySet()) {
            String id = entry.getKey();
            var recipe = com.google.gson.JsonParser.parseString(text("data/mr_more_modules/recipe/" + id + ".json")).getAsJsonObject();
            var inputs = new java.util.ArrayList<String>();
            if (recipe.has("pattern")) {
                var key = recipe.getAsJsonObject("key");
                for (var row : recipe.getAsJsonArray("pattern")) {
                    for (char c : row.getAsString().toCharArray()) {
                        if (c != ' ') inputs.add(key.getAsJsonObject(String.valueOf(c)).get("item").getAsString());
                    }
                }
            } else {
                for (var item : recipe.getAsJsonArray("ingredients")) inputs.add(item.getAsJsonObject().get("item").getAsString());
            }
            assertEquals(1, java.util.Collections.frequency(inputs, entry.getValue()), id);
            if (id.equals("player_power_module_mk2") || id.equals("air_module_mk3") || id.equals("fluid_module_mk3")) {
                assertEquals("mr_more_modules:module_tier", recipe.get("type").getAsString(), id);
            }
            if (id.equals("player_power_module_mk2")) {
                assertTrue(recipe.getAsJsonObject("result").getAsJsonObject("components")
                        .getAsJsonObject("minecraft:custom_data").get("routerlogistics_bind_player_power").getAsBoolean());
            }
        }
    }

    @Test void everyManualEntryMatchesAnItemAndItsRecipe() throws Exception {
        for (var entry : ITEMS.entrySet()) {
            String id = entry.getKey();
            String folder = entry.getValue();
            for (String lang : List.of("en_us", "zh_cn")) {
                String path = "assets/modularrouters/patchouli_books/book/" + lang + "/entries/" + folder + "/mr_more_modules/" + id + ".json";
                String book = text(path);
                assertTrue(book.contains("\"category\": \"modularrouters:" + folder + "\""), path);
                assertTrue(book.contains("\"icon\": \"mr_more_modules:" + id + "\""), path);
                assertTrue(book.contains("\"recipe\": \"mr_more_modules:" + id + "\""), path);
            }
        }
    }

    @Test void chemicalEntriesAreHiddenWithoutMekanism() throws Exception {
        for (String id : List.of("chemical_module_mk1", "chemical_module_mk2", "chemical_module_mk3",
                "chemical_distribution_module", "chemical_transfer_augment", "chemical_transfer_upgrade")) {
            String folder = ITEMS.get(id);
            for (String lang : List.of("en_us", "zh_cn")) {
                String path = "assets/modularrouters/patchouli_books/book/" + lang + "/entries/" + folder + "/mr_more_modules/" + id + ".json";
                assertTrue(text(path).contains("\"flag\": \"mod:mekanism\""), path);
            }
        }
    }

    @Test void airModulesAreOptionalAndUseMatchingTierRails() throws Exception {
        assertTrue(text("META-INF/neoforge.mods.toml").contains("modId=\"pneumaticcraft\"\ntype=\"optional\""));
        assertTrue(getClass().getResource("/data/mr_more_modules/recipe/air_module_mk1.json") == null);
        for (int tier : List.of(2, 3)) {
            String id = "air_module_mk" + tier;
            String recipe = text("data/mr_more_modules/recipe/" + id + ".json");
            assertTrue(recipe.contains("neoforge:mod_loaded") && recipe.contains("\"modid\": \"pneumaticcraft\""));
            for (String lang : List.of("en_us", "zh_cn")) {
                assertTrue(text("assets/modularrouters/patchouli_books/book/" + lang
                        + "/entries/modules/mr_more_modules/" + id + ".json").contains("mod:pneumaticcraft"));
            }
            try (var in = stream("assets/mr_more_modules/textures/item/" + id + ".png")) {
                var image = ImageIO.read(in);
                assertEquals(32, image.getWidth());
                assertEquals(32, image.getHeight());
                assertEquals(0xffaa0f01, image.getRGB(2, 15));
                assertEquals(0xffaa0f01, image.getRGB(28, 15));
                assertEquals(tier == 3 ? 0xffaa0f01 : 0, image.getRGB(15, 2));
                assertEquals(0, image.getRGB(15, 4));
            }
        }
    }

    @Test void airUpgradeNeedsPneumaticCraftAndUsesNative32PixelLayers() throws Exception {
        String id = "air_transfer_upgrade";
        String recipe = text("data/mr_more_modules/recipe/" + id + ".json");
        assertTrue(recipe.contains("neoforge:mod_loaded") && recipe.contains("\"modid\": \"pneumaticcraft\""));
        for (String lang : List.of("en_us", "zh_cn")) {
            assertTrue(text("assets/modularrouters/patchouli_books/book/" + lang
                    + "/entries/upgrades/mr_more_modules/" + id + ".json").contains("mod:pneumaticcraft"));
        }
        String textures = "assets/mr_more_modules/textures/item/";
        try (var back = stream(textures + "base/" + id + "_plate.png"); var front = stream(textures + id + ".png")) {
            var plate = ImageIO.read(back);
            var tanks = ImageIO.read(front);
            for (var layer : List.of(plate, tanks)) {
                assertEquals(32, layer.getWidth());
                assertEquals(32, layer.getHeight());
            }
            for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
                if ((tanks.getRGB(x, y) >>> 24) != 0) assertEquals(255, plate.getRGB(x, y) >>> 24);
            }
        }
    }

    @Test void sharedDirectionButtonsHaveSimplifiedChineseTooltips() throws Exception {
        var strings = com.google.gson.JsonParser.parseString(
                text("assets/mr_more_modules/lang/zh_cn.json")).getAsJsonObject();
        var into = me.desht.modularrouters.logic.settings.TransferDirection.TO_ROUTER;
        var out = me.desht.modularrouters.logic.settings.TransferDirection.FROM_ROUTER;
        assertEquals("传入路由器", strings.get(into.getTranslationKey()).getAsString());
        assertEquals("从路由器传出", strings.get(out.getTranslationKey()).getAsString());
    }

    @Test void airScreenHelpCoversBothTiersInBothLanguages() throws Exception {
        for (String lang : List.of("en_us", "zh_cn")) {
            var strings = com.google.gson.JsonParser.parseString(
                    text("assets/mr_more_modules/lang/" + lang + ".json")).getAsJsonObject();
            for (String key : List.of("range", "cross", "filters_help", "buffer_help",
                    "range_help", "cross_help", "augments_mk2", "augments_mk3", "termination_help",
                    "redstone_help", "input", "output", "hint")) {
                assertTrue(!strings.get("gui.mr_more_modules.air." + key).getAsString().isBlank(), lang + key);
            }
        }
    }

    @Test void basePlatesAreThirtyTwoPixels() throws Exception {
        for (String plate : List.of("module_plate_32", "augment_plate_32", "upgrade_plate_32")) {
            try (InputStream in = stream("assets/mr_more_modules/textures/item/base/" + plate + ".png")) {
                var image = ImageIO.read(in);
                assertNotNull(image, plate);
                assertEquals(32, image.getWidth(), plate);
                assertEquals(32, image.getHeight(), plate);
            }
        }
    }

    @Test void distributorsHaveDistinctInputAndOutputArtworkOnTheSamePlate() throws Exception {
        for (String id : List.of("chemical_distribution_module", "fluid_distribution_module")) {
            String models = "assets/mr_more_modules/models/item/";
            String textures = "assets/mr_more_modules/textures/item/";
            var output = com.google.gson.JsonParser.parseString(text(models + id + ".json")).getAsJsonObject();
            var input = com.google.gson.JsonParser.parseString(text(models + id + "_pull.json")).getAsJsonObject();
            var override = output.getAsJsonArray("overrides").get(0).getAsJsonObject();
            assertEquals(1f, override.getAsJsonObject("predicate").get("mr_more_modules:distribution_input").getAsFloat());
            assertEquals("mr_more_modules:item/" + id + "_pull", override.get("model").getAsString());
            var outgoing = output.getAsJsonObject("textures");
            var incoming = input.getAsJsonObject("textures");
            for (String layer : List.of("layer0", "layer1")) assertEquals(outgoing.get(layer), incoming.get(layer));
            assertEquals("mr_more_modules:item/" + id, outgoing.get("layer2").getAsString());
            assertEquals("mr_more_modules:item/" + id + "_pull", incoming.get("layer2").getAsString());
            try (InputStream outPng = stream(textures + id + ".png"); InputStream inPng = stream(textures + id + "_pull.png")) {
                var outImage = ImageIO.read(outPng);
                var inImage = ImageIO.read(inPng);
                assertNotNull(outImage, id);
                assertNotNull(inImage, id);
                assertEquals(32, outImage.getWidth(), id);
                assertEquals(32, outImage.getHeight(), id);
                assertEquals(32, inImage.getWidth(), id);
                assertEquals(32, inImage.getHeight(), id);
                int differences = 0;
                for (int y = 0; y < 32; y++) {
                    for (int x = 0; x < 32; x++) {
                        if (outImage.getRGB(x, y) == inImage.getRGB(x, y)) continue;
                        assertTrue(x < 10 || x >= 22, id + " changed the central subject");
                        differences++;
                    }
                }
                assertTrue(differences > 0, id + " has identical mode artwork");
            }
        }
    }

    private String text(String path) throws Exception {
        try (InputStream in = stream(path)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private InputStream stream(String path) {
        InputStream in = getClass().getClassLoader().getResourceAsStream(path);
        assertNotNull(in, path);
        return in;
    }

    @Test void optionalContentRequiresItsOwnerInBothBooksAndRecipes() throws Exception {
        for (var item : ITEMS.entrySet()) {
            String id = item.getKey();
            String owner = id.startsWith("chemical_") ? "mekanism" : id.startsWith("air_") ? "pneumaticcraft"
                    : id.equals("source_module") ? "ars_nouveau" : null;
            if (owner == null) continue;
            var recipe = com.google.gson.JsonParser.parseString(text("data/mr_more_modules/recipe/" + id + ".json")).getAsJsonObject();
            var condition = recipe.getAsJsonArray("neoforge:conditions").get(0).getAsJsonObject();
            assertEquals("neoforge:mod_loaded", condition.get("type").getAsString(), id);
            assertEquals(owner, condition.get("modid").getAsString(), id);
            for (var lang : List.of("en_us", "zh_cn")) {
                String path = "assets/modularrouters/patchouli_books/book/" + lang + "/entries/" + item.getValue()
                        + "/mr_more_modules/" + id + ".json";
                assertTrue(text(path).contains("mod:" + owner), path);
            }
        }
    }
}
