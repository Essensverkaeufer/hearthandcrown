package com.hearthandcrown.compat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Verifies that all Patchouli Town Chronicle JSON definitions parse cleanly and that every
 * referenced translation key exists in both en_us.json and de_de.json (#284).
 */
@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PatchouliChronicleGameTests {

    private static final List<String> LOCALES = List.of("en_us", "de_de");
    private static final List<String> EXPECTED_ENTRIES = List.of(
            "founding",
            "rooms",
            "tiers",
            "roads",
            "defense",
            "disasters",
            "seasons",
            "trade_guild",
            "roles_protection",
            "community"
    );

    private PatchouliChronicleGameTests() {
    }

    @GameTest(template = "test_floor")
    public static void chronicleEntriesAndTranslationsAreComplete(GameTestHelper helper) {
        JsonObject enLang = readJson(helper, "assets/hearthandcrown/lang/en_us.json");
        JsonObject deLang = readJson(helper, "assets/hearthandcrown/lang/de_de.json");

        JsonObject book = readJson(helper, "assets/hearthandcrown/patchouli_books/chronicle/book.json");
        assertLangKey(helper, "book.name", book.get("name").getAsString(), enLang, deLang);
        assertLangKey(helper, "book.landing_text", book.get("landing_text").getAsString(), enLang, deLang);

        for (String locale : LOCALES) {
            JsonObject guide = readJson(helper,
                    "assets/hearthandcrown/patchouli_books/chronicle/" + locale + "/categories/guide.json");
            assertLangKey(helper, locale + "/guide.name", guide.get("name").getAsString(), enLang, deLang);
            assertLangKey(helper, locale + "/guide.description", guide.get("description").getAsString(), enLang, deLang);

            for (String entryName : EXPECTED_ENTRIES) {
                String path = "assets/hearthandcrown/patchouli_books/chronicle/" + locale + "/entries/" + entryName + ".json";
                JsonObject entry = readJson(helper, path);
                helper.assertTrue(entry.has("name") && entry.has("icon") && entry.has("category") && entry.has("pages"),
                        "Missing required Patchouli fields in " + path);
                assertLangKey(helper, path + ".name", entry.get("name").getAsString(), enLang, deLang);

                JsonArray pages = entry.getAsJsonArray("pages");
                helper.assertTrue(!pages.isEmpty(), "Patchouli entry has no pages: " + path);
                for (int i = 0; i < pages.size(); i++) {
                    JsonObject page = pages.get(i).getAsJsonObject();
                    helper.assertTrue(page.has("type") && page.has("text"),
                            "Patchouli page missing type/text in " + path + " page " + i);
                    assertLangKey(helper, path + ".pages[" + i + "].text",
                            page.get("text").getAsString(), enLang, deLang);
                }
            }
        }

        helper.succeed();
    }

    private static JsonObject readJson(GameTestHelper helper, String resourcePath) {
        InputStream stream = PatchouliChronicleGameTests.class.getClassLoader().getResourceAsStream(resourcePath);
        helper.assertTrue(stream != null, "Missing classpath resource: " + resourcePath);
        try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            JsonElement parsed = JsonParser.parseReader(reader);
            helper.assertTrue(parsed != null && parsed.isJsonObject(), "Expected JSON object in " + resourcePath);
            return parsed.getAsJsonObject();
        } catch (Exception e) {
            helper.fail("Failed to parse JSON resource " + resourcePath + ": " + e.getMessage());
            throw new IllegalStateException(e);
        }
    }

    private static void assertLangKey(GameTestHelper helper, String context, String key,
                                      JsonObject enLang, JsonObject deLang) {
        helper.assertTrue(enLang.has(key) && !enLang.get(key).getAsString().isBlank(),
                "Missing or blank en_us key '" + key + "' referenced by " + context);
        helper.assertTrue(deLang.has(key) && !deLang.get(key).getAsString().isBlank(),
                "Missing or blank de_de key '" + key + "' referenced by " + context);
    }
}
