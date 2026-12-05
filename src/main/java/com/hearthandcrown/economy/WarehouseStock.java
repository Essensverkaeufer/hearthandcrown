package com.hearthandcrown.economy;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.core.village.VillageSavedData;
import com.hearthandcrown.production.Storage;
import com.hearthandcrown.production.WorkshopStorage;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.WeakHashMap;

/** Datapack stock targets and short-lived counts shared by needs and workshop crafting. */
@EventBusSubscriber(modid = "hearthandcrown")
public final class WarehouseStock extends SimpleJsonResourceReloadListener {
    static final int SAMPLE_TICKS = 100;
    private static final Map<RecipeManager, WarehouseStock> CATALOGS =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Codec<Target> TARGET_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BuiltInRegistries.ITEM.byNameCodec().fieldOf("item").forGetter(Target::item),
            Codec.intRange(0, 4096).fieldOf("minimum").forGetter(Target::minimum)
    ).apply(instance, Target::new));

    private record Target(Item item, int minimum) {}
    private record Sample(long tick, Map<UUID, Set<Item>> villages) {}

    private volatile Map<Item, Integer> targets = Map.of();
    private final Map<ServerLevel, Sample> samples = new WeakHashMap<>();

    private Map<UUID, Set<Item>> announced = Map.of();

    private WarehouseStock() {
        super(new Gson(), "warehouse_targets");
    }

    @SubscribeEvent
    public static void registerReloadListener(AddReloadListenerEvent event) {
        var catalog = new WarehouseStock();
        CATALOGS.put(event.getServerResources().getRecipeManager(), catalog);
        event.addListener(catalog);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        var server = event.getServer();
        var level = server.overworld();
        var catalog = CATALOGS.get(server.getRecipeManager());
        if (catalog != null && level.getGameTime() % SAMPLE_TICKS == 0) {
            catalog.notifyNewShortages(level);
        }
    }

    private void notifyNewShortages(ServerLevel level) {
        Map<UUID, Set<Item>> current = new HashMap<>();
        for (var village : VillageSavedData.get(level).allVillages()) {
            UUID id = village.villageId();
            if (!level.hasChunkAt(village.centerPos())) {
                Set<Item> previous = announced.get(id);
                if (previous != null) {
                    current.put(id, previous);
                }
                continue;
            }

            Set<Item> low = sample(level, id);
            if (low.isEmpty()) {
                continue;
            }
            current.put(id, low);
            var previous = announced.getOrDefault(id, Set.of());
            var goods = Component.empty();
            low.stream().filter(item -> !previous.contains(item))
                    .sorted(java.util.Comparator.comparing(BuiltInRegistries.ITEM::getKey))
                    .forEach(item -> {
                        if (!goods.getSiblings().isEmpty()) {
                            goods.append(", ");
                        }
                        goods.append(item.getDescription());
                    });
            if (!goods.getSiblings().isEmpty()) {
                var message = Component.translatable("hearthandcrown.warehouse.low_stock", goods);
                for (var player : level.players()) {
                    if (village.memberPlayerIds().contains(player.getUUID())) {
                        player.displayClientMessage(message, false);
                    }
                }
            }
        }
        announced = current;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> resources, ResourceManager manager,
                         ProfilerFiller profiler) {
        Map<Item, Integer> loaded = new HashMap<>();
        new TreeMap<>(resources).forEach((id, json) -> TARGET_CODEC.parse(JsonOps.INSTANCE, json)
                .ifError(error -> LogUtils.getLogger().error("Invalid warehouse target {}: {}", id, error.message()))
                .result().ifPresent(target -> loaded.put(target.item(), target.minimum())));
        targets = Map.copyOf(loaded);
    }

    public static Set<Item> lowStock(ServerLevel level, UUID villageId) {
        var catalog = CATALOGS.get(level.getServer().getRecipeManager());
        return catalog == null ? Set.of() : catalog.sample(level, villageId);
    }

    private Set<Item> sample(ServerLevel level, UUID villageId) {
        long tick = level.getGameTime() / SAMPLE_TICKS;
        var sample = samples.get(level);
        if (sample == null || sample.tick() != tick) {
            sample = new Sample(tick, new HashMap<>());
            samples.put(level, sample);
        }
        return sample.villages().computeIfAbsent(villageId, id -> inspect(level, id));
    }

    static List<Storage> inventories(ServerLevel level, UUID villageId) {
        var rooms = HearthServices.buildingsOrStub().getRooms(villageId, RoomType.WAREHOUSE).stream()
                .filter(room -> room.valid()).toList();
        if (rooms.stream().anyMatch(room -> !level.hasChunksAt(room.minCorner(), room.maxCorner()))) {
            return List.of();
        }
        return rooms.stream().flatMap(room -> WorkshopStorage.chests(level, room).stream())
                .distinct().toList();
    }

    private Set<Item> inspect(ServerLevel level, UUID villageId) {
        var storage = inventories(level, villageId);
        if (storage.isEmpty()) {
            return Set.of();
        }
        Map<Item, Integer> counts = new HashMap<>();
        for (Storage inventory : storage) {
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                var stack = inventory.getItem(slot);
                if (!stack.isEmpty() && targets.containsKey(stack.getItem())) {
                    counts.merge(stack.getItem(), stack.getCount(), Integer::sum);
                }
            }
        }
        Set<Item> low = new HashSet<>();
        targets.forEach((item, minimum) -> {
            if (counts.getOrDefault(item, 0) < minimum) {
                low.add(item);
            }
        });
        return Set.copyOf(low);
    }
}
