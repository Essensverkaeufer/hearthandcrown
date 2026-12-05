package com.hearthandcrown.worldsim;

import com.hearthandcrown.core.SavedDataMigration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class TradeLedger extends SavedData {
    private static final String NAME = "hearthandcrown_trade";
    private static final int DATA_VERSION = 1;
    final Map<UUID, Route> routes = new HashMap<>();
    private final Map<PartnerKey, Partner> partners = new HashMap<>();

    static TradeLedger get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new Factory<>(TradeLedger::new, TradeLedger::load), NAME);
    }

    Partner partner(UUID village, int index) {
        return partners.computeIfAbsent(new PartnerKey(village, index), key -> new Partner());
    }

    List<Route> routes(UUID village) {
        return routes.values().stream().filter(route -> route.village.equals(village)).toList();
    }

    @Override
    public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        var storedRoutes = new ListTag();
        routes.values().forEach(route -> {
            var row = new CompoundTag();
            row.putUUID("Id", route.id);
            row.putUUID("Village", route.village);
            row.putInt("Partner", route.partner);
            row.put("Post", NbtUtils.writeBlockPos(route.post));
            row.putString("Item", route.item.toString());
            row.putInt("Amount", route.amount);
            row.putBoolean("Import", route.importing);
            row.putLong("Next", route.next);
            row.putInt("Price", route.price);
            row.putInt("Distance", route.distance);
            storedRoutes.add(row);
        });
        root.put("Routes", storedRoutes);

        var storedPartners = new ListTag();
        partners.forEach((key, partner) -> {
            var row = new CompoundTag();
            row.putUUID("Village", key.village());
            row.putInt("Partner", key.index());
            row.putInt("Reputation", partner.reputation);
            var stocks = new ListTag();
            partner.stocks.forEach((item, stock) -> {
                var entry = new CompoundTag();
                entry.putString("Item", item.toString());
                entry.putLong("Day", stock.day());
                entry.putInt("Balance", stock.balance());
                stocks.add(entry);
            });
            row.put("Stock", stocks);
            storedPartners.add(row);
        });
        root.put("Partners", storedPartners);
        SavedDataMigration.writeVersion(root, DATA_VERSION);
        return root;
    }

    static TradeLedger load(CompoundTag root, HolderLookup.Provider registries) {
        SavedDataMigration.migrate(root, DATA_VERSION, Map.of(0, TradeLedger::addRouteDistances));
        var data = new TradeLedger();
        for (Tag tag : root.getList("Routes", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) tag;
            var item = ResourceLocation.tryParse(row.getString("Item"));
            int amount = row.getInt("Amount");
            int partner = row.getInt("Partner");
            if (item != null && amount > 0 && amount <= 64 && partner >= 1 && partner <= 3
                    && row.hasUUID("Id") && row.hasUUID("Village")) {
                NbtUtils.readBlockPos(row, "Post").ifPresent(post -> {
                    var route = new Route(row.getUUID("Id"), row.getUUID("Village"), partner, post,
                            item, amount, row.getBoolean("Import"), row.getLong("Next"), row.getInt("Price"),
                            row.getInt("Distance"));
                    data.routes.put(route.id, route);
                });
            }
        }
        for (Tag tag : root.getList("Partners", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) tag;
            if (!row.hasUUID("Village")) {
                continue;
            }
            Partner partner = data.partner(row.getUUID("Village"), row.getInt("Partner"));
            partner.reputation = Math.clamp(row.getInt("Reputation"), 0, 100);
            for (Tag entry : row.getList("Stock", Tag.TAG_COMPOUND)) {
                var stock = (CompoundTag) entry;
                var item = ResourceLocation.tryParse(stock.getString("Item"));
                if (item != null) {
                    partner.stocks.put(item, new Stock(stock.getLong("Day"), stock.getInt("Balance")));
                }
            }
        }
        return data;
    }

    private static void addRouteDistances(CompoundTag root) {
        for (Tag tag : root.getList("Routes", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) tag;
            if (!row.contains("Distance", Tag.TAG_INT)) {
                row.putInt("Distance", RegionalTrade.distance(row.getInt("Partner")));
            }
        }
    }

    record PartnerKey(UUID village, int index) {}
    private record Stock(long day, int balance) {}

    static final class Partner {
        private final Map<ResourceLocation, Stock> stocks = new HashMap<>();
        int reputation;

        int balance(ResourceLocation item, long day) {
            Stock stock = stocks.get(item);
            return stock != null && stock.day() == day ? stock.balance() : 0;
        }

        void traded(ResourceLocation item, long day, int delta) {
            stocks.put(item, new Stock(day, balance(item, day) + delta));
            reputation = Math.min(100, reputation + 2);
        }
    }

    static final class Route {
        final UUID id;
        final UUID village;
        final int partner;
        final BlockPos post;
        final ResourceLocation item;
        final int amount;
        final boolean importing;
        final int distance;
        long next;
        int price;

        Route(UUID id, UUID village, int partner, BlockPos post, ResourceLocation item, int amount,
              boolean importing, long next, int price) {
            this(id, village, partner, post, item, amount, importing, next, price, RegionalTrade.distance(partner));
        }

        Route(UUID id, UUID village, int partner, BlockPos post, ResourceLocation item, int amount,
              boolean importing, long next, int price, int distance) {
            this.id = id;
            this.village = village;
            this.partner = partner;
            this.post = post.immutable();
            this.item = item;
            this.amount = amount;
            this.importing = importing;
            this.distance = distance > 0 ? distance : RegionalTrade.distance(partner);
            this.next = next;
            this.price = price;
        }
    }
}
