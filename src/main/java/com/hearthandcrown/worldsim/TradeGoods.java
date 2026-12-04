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
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = "hearthandcrown")
public final class TradeGoods extends SimpleJsonResourceReloadListener {
    private static final Map<RecipeManager, TradeGoods> CATALOGS =
            Collections.synchronizedMap(new WeakHashMap<>());
    private volatile Map<ResourceLocation, Good> goods = Map.of();

    private TradeGoods() {
        super(new Gson(), "trade_goods");
    }

    @SubscribeEvent
    public static void register(AddReloadListenerEvent event) {
        var catalog = new TradeGoods();
        CATALOGS.put(event.getServerResources().getRecipeManager(), catalog);
        event.addListener(catalog);
    }

    static Map<ResourceLocation, Good> get(MinecraftServer server) {
        TradeGoods catalog = CATALOGS.get(server.getRecipeManager());
        return catalog == null ? Map.of() : catalog.goods;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> resources, ResourceManager manager,
                         ProfilerFiller profiler) {
        Map<ResourceLocation, Good> parsed = new HashMap<>();
        resources.forEach((id, json) -> Good.CODEC.parse(JsonOps.INSTANCE, json)
                .ifError(error -> LogUtils.getLogger().error("Invalid trade good {}: {}", id, error.message()))
                .result().ifPresent(good -> parsed.put(good.item(), good)));
        goods = Map.copyOf(parsed);
    }

    record Good(ResourceLocation item, int stock, int buy, int sell) {
        private static final Codec<Good> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceLocation.CODEC.fieldOf("item").forGetter(Good::item),
                Codec.intRange(4, 256).fieldOf("stock").forGetter(Good::stock),
                Codec.intRange(2, 64).fieldOf("import_emeralds").forGetter(Good::buy),
                Codec.intRange(1, 63).fieldOf("export_emeralds").forGetter(Good::sell)
        ).apply(instance, Good::new));
    }
}
