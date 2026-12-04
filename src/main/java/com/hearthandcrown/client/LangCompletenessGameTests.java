package com.hearthandcrown.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class LangCompletenessGameTests {

    @GameTest(template = "test_floor")
    public static void germanTranslationCoversAllEnglishKeys(GameTestHelper helper) {
        JsonObject en = loadLang(helper, "/assets/hearthandcrown/lang/en_us.json");
        JsonObject de = loadLang(helper, "/assets/hearthandcrown/lang/de_de.json");

        for (Map.Entry<String, JsonElement> entry : en.entrySet()) {
            String key = entry.getKey();
            helper.assertTrue(de.has(key), "Missing de_de translation for key: " + key);
            int enPlaceholders = countPlaceholders(entry.getValue().getAsString());
            int dePlaceholders = countPlaceholders(de.get(key).getAsString());
            helper.assertTrue(enPlaceholders == dePlaceholders,
                    "Placeholder count mismatch for " + key + " (en=" + enPlaceholders + ", de=" + dePlaceholders + ")");
        }
        helper.succeed();
    }

    private static JsonObject loadLang(GameTestHelper helper, String resourcePath) {
        try (var stream = LangCompletenessGameTests.class.getResourceAsStream(resourcePath)) {
            helper.assertTrue(stream != null, "Missing lang resource: " + resourcePath);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception e) {
            helper.fail("Failed to read " + resourcePath + ": " + e.getMessage());
            return new JsonObject();
        }
    }

    private static int countPlaceholders(String text) {
        int count = 0;
        int idx = 0;
        while ((idx = text.indexOf("%s", idx)) >= 0) {
            count++;
            idx += 2;
        }
        return count;
    }
}
