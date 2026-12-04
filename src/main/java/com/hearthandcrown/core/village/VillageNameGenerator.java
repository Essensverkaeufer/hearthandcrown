package com.hearthandcrown.core.village;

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
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Data-driven medieval village name generator reading {@code data/<namespace>/village_names/*.json}.
 */
@EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID)
public final class VillageNameGenerator extends SimpleJsonResourceReloadListener {

    private static final List<String> FALLBACK_PREFIXES = List.of(
            "Oak", "Mill", "Ash", "Alder", "Briar", "Willow", "Stone", "Meadow",
            "Silver", "Thorn", "Cedar", "Raven", "Copper", "Frost", "Bramble", "Hazel"
    );
    private static final List<String> FALLBACK_SUFFIXES = List.of(
            "haven", "brook", "ford", "stead", "wick", "dale", "hollow", "ridge",
            "worth", "croft", "mead", "watch", "bridge", "field", "hurst", "ton"
    );

    private static volatile List<String> prefixes = FALLBACK_PREFIXES;
    private static volatile List<String> suffixes = FALLBACK_SUFFIXES;

    public VillageNameGenerator() {
        super(new Gson(), "village_names");
    }

    @SubscribeEvent
    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new VillageNameGenerator());
    }

    public static String generate(RandomSource random) {
        List<String> p = prefixes;
        List<String> s = suffixes;
        String prefix = p.get(random.nextInt(p.size()));
        String suffix = s.get(random.nextInt(s.size()));
        return prefix + suffix;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        List<String> newPrefixes = new ArrayList<>();
        List<String> newSuffixes = new ArrayList<>();
        files.forEach((id, json) -> {
            try {
                JsonObject obj = json.getAsJsonObject();
                addAll(obj.getAsJsonArray("prefixes"), newPrefixes);
                addAll(obj.getAsJsonArray("suffixes"), newSuffixes);
            } catch (RuntimeException e) {
                HearthAndCrownMod.LOGGER.warn("Bad village name file {}: {}", id, e.getMessage());
            }
        });
        prefixes = newPrefixes.isEmpty() ? FALLBACK_PREFIXES : List.copyOf(newPrefixes);
        suffixes = newSuffixes.isEmpty() ? FALLBACK_SUFFIXES : List.copyOf(newSuffixes);
        HearthAndCrownMod.LOGGER.info("Loaded {} village prefixes and {} suffixes", prefixes.size(), suffixes.size());
    }

    private static void addAll(JsonArray array, List<String> into) {
        if (array == null) {
            return;
        }
        array.forEach(e -> {
            String s = e.getAsString().trim();
            if (!s.isEmpty()) {
                into.add(s);
            }
        });
    }
}
