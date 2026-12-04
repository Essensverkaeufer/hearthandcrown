package com.hearthandcrown.worldsim;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = "hearthandcrown")
public final class DisasterRules extends SimpleJsonResourceReloadListener {
    private static final ResourceLocation RULES = ResourceLocation.fromNamespaceAndPath("hearthandcrown", "rules");
    private static final Map<RecipeManager, DisasterRules> LOADERS =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Settings DEFAULTS = new Settings(true, 6, 12, 0.35f, 0.5f, 24_000, 18f, 0.18);
    private volatile Settings settings = DEFAULTS;

    private DisasterRules() {
        super(new Gson(), "disasters");
    }

    @SubscribeEvent
    public static void register(AddReloadListenerEvent event) {
        var catalog = new DisasterRules();
        LOADERS.put(event.getServerResources().getRecipeManager(), catalog);
        event.addListener(catalog);
    }

    static Settings get(MinecraftServer server) {
        var catalog = LOADERS.get(server.getRecipeManager());
        return catalog == null ? DEFAULTS : catalog.settings;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> resources, ResourceManager manager,
                         ProfilerFiller profiler) {
        var config = resources.get(RULES);
        if (config != null) {
            settings = Settings.CODEC.parse(JsonOps.INSTANCE, config)
                    .ifError(error -> LogUtils.getLogger().error("Invalid disaster rules: {}", error.message()))
                    .result().orElse(DEFAULTS);
        }
    }

    record Settings(boolean enabled, int minimumDays, int maximumDays, float incidentChance, float fireChance,
                    int illnessTicks, float illnessMood, double illnessSlow) {
        private static final Codec<Settings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.BOOL.fieldOf("enabled").forGetter(Settings::enabled),
                Codec.intRange(1, 180).fieldOf("minimum_days").forGetter(Settings::minimumDays),
                Codec.intRange(1, 180).fieldOf("maximum_days").forGetter(Settings::maximumDays),
                Codec.floatRange(0, 1).fieldOf("incident_chance").forGetter(Settings::incidentChance),
                Codec.floatRange(0, 1).fieldOf("fire_chance").forGetter(Settings::fireChance),
                Codec.intRange(1_200, 240_000).fieldOf("illness_ticks").forGetter(Settings::illnessTicks),
                Codec.floatRange(0, 50).fieldOf("illness_mood").forGetter(Settings::illnessMood),
                Codec.doubleRange(0, 0.8).fieldOf("illness_slow").forGetter(Settings::illnessSlow)
        ).apply(instance, Settings::new));
    }
}
