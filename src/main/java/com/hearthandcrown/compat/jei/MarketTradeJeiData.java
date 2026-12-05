package com.hearthandcrown.compat.jei;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.neoforged.neoforge.common.conditions.ConditionalOps;
import net.neoforged.neoforge.common.conditions.ICondition;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * JEI-independent loader for data-driven {@code market_trades/*.json} entries (#233),
 * filtering out trades whose {@code neoforge:conditions} do not hold.
 */
public final class MarketTradeJeiData {

    public record MarketTradeEntry(
            ResourceLocation id,
            ItemStack payment,
            ItemStack result,
            int dailyStock,
            Optional<String> season
    ) {
        public MarketTradeEntry(ResourceLocation id, ItemStack payment, ItemStack result, int dailyStock) {
            this(id, payment, result, dailyStock, Optional.empty());
        }
    }

    private record RawTrade(ItemCost payment, ItemStack result, int dailyStock, Optional<String> season) {
        static final Codec<RawTrade> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ItemCost.CODEC.fieldOf("payment").forGetter(RawTrade::payment),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(RawTrade::result),
                Codec.intRange(1, 64).fieldOf("daily_stock").forGetter(RawTrade::dailyStock),
                Codec.STRING.optionalFieldOf("season").forGetter(RawTrade::season)
        ).apply(instance, RawTrade::new));
    }

    private static final Codec<Optional<RawTrade>> CONDITIONAL_CODEC =
            ConditionalOps.createConditionalCodec(RawTrade.CODEC);

    private MarketTradeJeiData() {
    }

    public static Optional<MarketTradeEntry> parse(ResourceLocation id, JsonElement json,
                                                   HolderLookup.Provider registries,
                                                   ICondition.IContext context) {
        var ops = new ConditionalOps<>(registries.createSerializationContext(JsonOps.INSTANCE), context);
        return CONDITIONAL_CODEC.parse(ops, json)
                .result()
                .flatMap(opt -> opt)
                .filter(raw -> !raw.payment().itemStack().isEmpty() && !raw.result().isEmpty())
                .map(raw -> new MarketTradeEntry(
                        id,
                        raw.payment().itemStack().copy(),
                        raw.result().copy(),
                        raw.dailyStock(),
                        raw.season().map(s -> s.isBlank() ? null : Character.toUpperCase(s.charAt(0)) + s.substring(1).toLowerCase(java.util.Locale.ROOT))
                ));
    }

    public static List<MarketTradeEntry> loadAll(ResourceManager resourceManager,
                                                 HolderLookup.Provider registries,
                                                 ICondition.IContext context) {
        List<MarketTradeEntry> entries = new ArrayList<>();
        Map<ResourceLocation, Resource> resources = resourceManager.listResources(
                "market_trades",
                id -> id.getNamespace().equals(HearthAndCrownMod.MOD_ID) && id.getPath().endsWith(".json"));
        for (Map.Entry<ResourceLocation, Resource> entry : resources.entrySet()) {
            try (var reader = new InputStreamReader(entry.getValue().open(), StandardCharsets.UTF_8)) {
                JsonElement json = JsonParser.parseReader(reader);
                parse(entry.getKey(), json, registries, context).ifPresent(entries::add);
            } catch (Exception ignored) {
                // Skip trades whose optional modpack items or conditions fail to load
            }
        }
        entries.sort(Comparator.comparing(e -> e.id().toString()));
        return List.copyOf(entries);
    }
}
