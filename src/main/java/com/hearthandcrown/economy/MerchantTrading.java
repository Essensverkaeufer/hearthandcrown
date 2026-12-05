package com.hearthandcrown.economy;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.core.village.VillageSavedData;
import com.hearthandcrown.worldsim.VillageSeasons;
import com.hearthandcrown.worldsim.VillageSeasons.Season;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Merchant villagers sell the village's {@code market_trades} (#105), each with their own daily
 * stock, at a price that depends on the player's bond with the merchant (#83). Emerald payments
 * go into the village treasury.
 */
@EventBusSubscriber(modid = "hearthandcrown")
public final class MerchantTrading {

    /** Bond thresholds, matching villager/ PlayerBond tiers: friend 30, close friend 60, devoted 85. */
    static final int FRIEND = 30;
    static final int CLOSE_FRIEND = 60;
    static final int DEVOTED = 85;

    /** Which trade id each handed-out offer came from. Offers are fresh objects per call. */
    private record Quote(String id, Season season) {}

    private static final Map<MerchantOffer, Quote> QUOTES = Collections.synchronizedMap(new WeakHashMap<>());

    private MerchantTrading() {
    }

    static MerchantOffers offers(ServerLevel level, UUID villageId, UUID merchant, Player player) {
        return offers(level, villageId, merchant, player, VillageSeasons.current(level));
    }

    static MerchantOffers offers(ServerLevel level, UUID villageId, UUID merchant, Player player, Season season) {
        MerchantOffers out = new MerchantOffers();
        if (!hasMarket(villageId)) {
            return out;
        }
        int bond = HearthServices.villagerRegistryOrStub().getPlayerBond(merchant, player.getUUID());
        long day = MarketPriceMemory.day(level);
        CompoundTag stock = Ledger.get(level).today(merchant, day);
        var prices = MarketPriceMemory.get(level);
        int stockFactor = com.hearthandcrown.worldsim.MarketDay.isMarketDay(level) ? 2 : 1; // market day (#240)
        MarketStalls.trades(level, season).forEach((id, trade) -> {
            int max = trade.dailyStock() * stockFactor;
            int used = Math.clamp(stock.getInt(id.toString()), 0, max);
            var offer = prices.quote(villageId, day, trade, used, max, bond);
            out.add(offer);
            QUOTES.put(offer, new Quote(id.toString(), season));
        });
        return out;
    }

    static void traded(ServerLevel level, UUID villageId, UUID merchant, MerchantOffer offer) {
        var quote = QUOTES.get(offer);
        if (quote == null) {
            return;
        }
        Ledger ledger = Ledger.get(level);
        long day = MarketPriceMemory.day(level);
        CompoundTag stock = ledger.today(merchant, day);
        stock.putInt(quote.id(), stock.getInt(quote.id()) + 1);
        ledger.setDirty();
        MarketPriceMemory.get(level).record(villageId, day, offer);
        if (offer.getCostA().is(Items.EMERALD)) {
            VillageSavedData.get(level).depositEmeralds(villageId, offer.getCostA().getCount());
        }
    }

    @SubscribeEvent
    public static void closeOutOfSeasonMenus(ServerTickEvent.Post event) {
        var server = event.getServer();
        var level = server.overworld();
        if (level.getGameTime() % 20 != 0) {
            return;
        }
        for (var player : server.getPlayerList().getPlayers()) {
            if (player.containerMenu instanceof MerchantMenu menu) {
                var current = VillageSeasons.current(player.serverLevel());
                boolean expired = menu.getOffers().stream().map(QUOTES::get)
                        .anyMatch(quote -> quote != null && quote.season() != current);
                if (expired) {
                    player.closeContainer();
                }
            }
        }
    }

    /**
     * Price change in payment items for a bond: friends get 5 %, close friends 10 %, devoted 15 % off
     * (close friends and up always save at least one on prices of 2+); wary players pay 10 % more.
     */
    static int priceDiff(int baseCount, int bond) {
        if (bond < 0) {
            return Math.max(1, Math.round(baseCount * 0.10f));
        }
        float pct = bond >= DEVOTED ? 0.15f : bond >= CLOSE_FRIEND ? 0.10f : bond >= FRIEND ? 0.05f : 0f;
        int off = Math.round(baseCount * pct);
        if (bond >= CLOSE_FRIEND && baseCount >= 2) {
            off = Math.max(1, off);
        }
        return -Math.min(off, baseCount - 1);
    }

    private static boolean hasMarket(UUID villageId) {
        return HearthServices.buildingsOrStub().getRooms(villageId, RoomType.MARKET).stream().anyMatch(r -> r.valid());
    }

    /** Per-merchant uses of each trade today. */
    static final class Ledger extends SavedData {
        private final Map<UUID, CompoundTag> merchants = new HashMap<>();

        static Ledger get(ServerLevel level) {
            return level.getServer().overworld().getDataStorage().computeIfAbsent(
                    new Factory<>(Ledger::new, Ledger::load), "hearthandcrown_merchants");
        }

        CompoundTag today(UUID merchant, long day) {
            CompoundTag tag = merchants.get(merchant);
            if (tag == null || tag.getLong("day") != day) {
                tag = new CompoundTag();
                tag.putLong("day", day);
                merchants.put(merchant, tag);
                setDirty();
            }
            return tag;
        }

        @Override
        public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
            CompoundTag all = new CompoundTag();
            merchants.forEach((id, tag) -> all.put(id.toString(), tag.copy()));
            root.put("Merchants", all);
            return root;
        }

        private static Ledger load(CompoundTag root, HolderLookup.Provider registries) {
            Ledger ledger = new Ledger();
            CompoundTag all = root.getCompound("Merchants");
            for (String key : all.getAllKeys()) {
                try {
                    ledger.merchants.put(UUID.fromString(key), all.getCompound(key).copy());
                } catch (IllegalArgumentException ignored) {
                    // skip corrupt entries
                }
            }
            return ledger;
        }
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("hearthandcrown", path);
    }
}
