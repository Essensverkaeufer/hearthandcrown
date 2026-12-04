package com.hearthandcrown.villager.profile;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Medieval name generator. Name lists are data-driven: every JSON file in
 * {@code data/<namespace>/villager_names/} with {@code "given": [...]} and {@code "surnames": [...]}
 * is merged, so modpacks can add names.
 */
public final class NameGenerator extends SimpleJsonResourceReloadListener {

    private static final List<String> FALLBACK_GIVEN = List.of("Alaric", "Edith", "Hans", "Matilda", "Osric", "Wynn");
    private static final List<String> FALLBACK_SURNAMES = List.of("Miller", "Cooper", "Thatcher", "Ashdown");

    private static volatile List<String> given = FALLBACK_GIVEN;
    private static volatile List<String> surnames = FALLBACK_SURNAMES;

    public NameGenerator() {
        super(new Gson(), "villager_names");
    }

    public static String randomGiven(RandomSource random) {
        List<String> list = given;
        return list.get(random.nextInt(list.size()));
    }

    public static String randomSurname(RandomSource random) {
        List<String> list = surnames;
        return list.get(random.nextInt(list.size()));
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        List<String> newGiven = new ArrayList<>();
        List<String> newSurnames = new ArrayList<>();
        files.forEach((id, json) -> {
            try {
                JsonObject obj = json.getAsJsonObject();
                addAll(obj.getAsJsonArray("given"), newGiven);
                addAll(obj.getAsJsonArray("surnames"), newSurnames);
            } catch (RuntimeException e) {
                HearthAndCrownMod.LOGGER.warn("Bad villager name file {}: {}", id, e.getMessage());
            }
        });
        given = newGiven.isEmpty() ? FALLBACK_GIVEN : List.copyOf(newGiven);
        surnames = newSurnames.isEmpty() ? FALLBACK_SURNAMES : List.copyOf(newSurnames);
        HearthAndCrownMod.LOGGER.info("Loaded {} given names and {} surnames", given.size(), surnames.size());
    }

    private static void addAll(JsonArray array, List<String> into) {
        if (array == null) return;
        array.forEach(e -> {
            String s = e.getAsString().trim();
            if (!s.isEmpty()) into.add(s);
        });
    }
}
