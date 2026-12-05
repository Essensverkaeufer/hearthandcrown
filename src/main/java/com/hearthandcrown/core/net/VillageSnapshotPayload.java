package com.hearthandcrown.core.net;

import com.hearthandcrown.api.model.ExpeditionSummary;
import com.hearthandcrown.api.model.TradeRouteSummary;
import com.hearthandcrown.api.model.VillageEconomy;
import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server-to-client snapshot of the player's current village for HUD, Border, and Town Ledger display.
 */
public record VillageSnapshotPayload(
        boolean inVillage,
        UUID villageId,
        String villageName,
        BlockPos centerPos,
        int radius,
        int population,
        int happinessPercent,
        int treasuryEmeralds,
        String activeAlert,
        List<VillagerSummary> roster,
        List<RoomSummary> rooms,
        EconomySummary economy,
        List<String> tradeSummaries,
        ItemStack banner,
        List<ConstructionSiteSummary> constructionSites,
        List<HistoryPoint> history,
        List<TradeRouteSummary> tradeRoutes,
        List<ExpeditionSummary> expeditions,
        String season
) implements CustomPacketPayload {

    public record ConstructionSiteSummary(UUID siteId, String name, BlockPos origin, int percent, String missingSummary) {
    }

    public record HistoryPoint(long day, int population, int avgMood, int treasury) {
    }

    /** 18-arg compat constructor without season. */
    public VillageSnapshotPayload(boolean inVillage, UUID villageId, String villageName, BlockPos centerPos, int radius,
                                  int population, int happinessPercent, int treasuryEmeralds, String activeAlert,
                                  List<VillagerSummary> roster, List<RoomSummary> rooms, EconomySummary economy,
                                  List<String> tradeSummaries, ItemStack banner,
                                  List<ConstructionSiteSummary> constructionSites, List<HistoryPoint> history,
                                  List<TradeRouteSummary> tradeRoutes, List<ExpeditionSummary> expeditions) {
        this(inVillage, villageId, villageName, centerPos, radius, population, happinessPercent, treasuryEmeralds,
                activeAlert, roster, rooms, economy, tradeSummaries, banner, constructionSites, history,
                tradeRoutes, expeditions, "SPRING");
    }

    /** 16-arg compat constructor without structured trade/expedition lists. */
    public VillageSnapshotPayload(boolean inVillage, UUID villageId, String villageName, BlockPos centerPos, int radius,
                                  int population, int happinessPercent, int treasuryEmeralds, String activeAlert,
                                  List<VillagerSummary> roster, List<RoomSummary> rooms, EconomySummary economy,
                                  List<String> tradeSummaries, ItemStack banner,
                                  List<ConstructionSiteSummary> constructionSites, List<HistoryPoint> history) {
        this(inVillage, villageId, villageName, centerPos, radius, population, happinessPercent, treasuryEmeralds,
                activeAlert, roster, rooms, economy, tradeSummaries, banner, constructionSites, history,
                List.of(), List.of(), "SPRING");
    }

    /** 15-arg compat constructor without history. */
    public VillageSnapshotPayload(boolean inVillage, UUID villageId, String villageName, BlockPos centerPos, int radius,
                                  int population, int happinessPercent, int treasuryEmeralds, String activeAlert,
                                  List<VillagerSummary> roster, List<RoomSummary> rooms, EconomySummary economy,
                                  List<String> tradeSummaries, ItemStack banner,
                                  List<ConstructionSiteSummary> constructionSites) {
        this(inVillage, villageId, villageName, centerPos, radius, population, happinessPercent, treasuryEmeralds,
                activeAlert, roster, rooms, economy, tradeSummaries, banner, constructionSites, List.of(),
                List.of(), List.of(), "SPRING");
    }

    /** 14-arg compat constructor without constructionSites. */
    public VillageSnapshotPayload(boolean inVillage, UUID villageId, String villageName, BlockPos centerPos, int radius,
                                  int population, int happinessPercent, int treasuryEmeralds, String activeAlert,
                                  List<VillagerSummary> roster, List<RoomSummary> rooms, EconomySummary economy,
                                  List<String> tradeSummaries, ItemStack banner) {
        this(inVillage, villageId, villageName, centerPos, radius, population, happinessPercent, treasuryEmeralds,
                activeAlert, roster, rooms, economy, tradeSummaries, banner, List.of(), List.of());
    }

    /** Banner without economy data (#157 form). */
    public VillageSnapshotPayload(boolean inVillage, UUID villageId, String villageName, BlockPos centerPos, int radius,
                                  int population, int happinessPercent, int treasuryEmeralds, String activeAlert,
                                  List<VillagerSummary> roster, List<RoomSummary> rooms, ItemStack banner) {
        this(inVillage, villageId, villageName, centerPos, radius, population, happinessPercent, treasuryEmeralds,
                activeAlert, roster, rooms, EconomySummary.EMPTY, List.of(), banner, List.of(), List.of());
    }

    /** Without banner (#157): empty banner. */
    public VillageSnapshotPayload(boolean inVillage, UUID villageId, String villageName, BlockPos centerPos, int radius,
                                  int population, int happinessPercent, int treasuryEmeralds, String activeAlert,
                                  List<VillagerSummary> roster, List<RoomSummary> rooms, EconomySummary economy,
                                  List<String> tradeSummaries) {
        this(inVillage, villageId, villageName, centerPos, radius, population, happinessPercent, treasuryEmeralds,
                activeAlert, roster, rooms, economy, tradeSummaries, ItemStack.EMPTY, List.of(), List.of());
    }

    public VillageSnapshotPayload(boolean inVillage, UUID villageId, String villageName,
                                  BlockPos centerPos, int radius, int population,
                                  int happinessPercent, int treasuryEmeralds,
                                  String activeAlert, List<VillagerSummary> roster,
                                  List<RoomSummary> rooms) {
        this(inVillage, villageId, villageName, centerPos, radius, population,
                happinessPercent, treasuryEmeralds, activeAlert, roster, rooms, EconomySummary.EMPTY, List.of(), ItemStack.EMPTY);
    }

    public VillageSnapshotPayload(boolean inVillage, UUID villageId, String villageName,
                                  BlockPos centerPos, int radius, int population,
                                  int happinessPercent, int treasuryEmeralds,
                                  String activeAlert, List<VillagerSummary> roster) {
        this(inVillage, villageId, villageName, centerPos, radius, population,
                happinessPercent, treasuryEmeralds, activeAlert, roster, List.of(), EconomySummary.EMPTY, List.of(), ItemStack.EMPTY);
    }

    public VillageSnapshotPayload(boolean inVillage, UUID villageId, String villageName,
                                  int population, int happinessPercent, int treasuryEmeralds,
                                  String activeAlert, List<VillagerSummary> roster) {
        this(inVillage, villageId, villageName, BlockPos.ZERO, 128, population,
                happinessPercent, treasuryEmeralds, activeAlert, roster, List.of(), EconomySummary.EMPTY, List.of(), ItemStack.EMPTY);
    }

    public record EconomySummary(
            int expectedDailyTax,
            int lastTaxIncome,
            long lastTaxDay,
            List<ItemStack> topStock,
            Map<String, Integer> unmetNeedsByTier,
            Map<String, Integer> workersByWorkshop
    ) {
        public static final EconomySummary EMPTY = new EconomySummary(0, 0, -1L, List.of(), Map.of(), Map.of());

        public static EconomySummary from(VillageEconomy econ) {
            if (econ == null) {
                return EMPTY;
            }
            Map<String, Integer> unmet = new LinkedHashMap<>();
            econ.unmetNeedsByTier().forEach((tier, count) -> unmet.put(tier.name(), count));
            Map<String, Integer> workers = new LinkedHashMap<>();
            econ.workersByWorkshop().forEach((room, count) -> workers.put(room.name(), count));
            return new EconomySummary(
                    econ.expectedDailyTax(),
                    econ.lastTaxIncome(),
                    econ.lastTaxDay(),
                    List.copyOf(econ.topStock()),
                    Map.copyOf(unmet),
                    Map.copyOf(workers)
            );
        }
    }

    public record VillagerSummary(
            UUID villagerId,
            String name,
            String profession,
            int skillLevel,
            String tier,
            int happiness,
            List<String> traits,
            String homeRoom,
            String workplaceRoom
    ) {
        /** Short form used by the RTS panel (#139). */
        public VillagerSummary(UUID villagerId, String name, String profession, String tier, int happiness) {
            this(villagerId, name, profession, 1, tier, happiness, List.of(), "", "");
        }

        public VillagerSummary(String name, String profession, String tier, int happiness) {
            this(UUID.nameUUIDFromBytes(name.getBytes()), name, profession, 1, tier, happiness,
                    List.of(), "None", "None");
        }
    }

    public record RoomSummary(String roomType, BlockPos min, BlockPos max, boolean valid) {
    }

    public static final Type<VillageSnapshotPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "village_snapshot"));

    public static final StreamCodec<RegistryFriendlyByteBuf, VillageSnapshotPayload> CODEC =
            StreamCodec.of((buf, p) -> p.write(buf), VillageSnapshotPayload::read);

    public static VillageSnapshotPayload empty() {
        return new VillageSnapshotPayload(false, new UUID(0L, 0L), "Unclaimed Wilds",
                BlockPos.ZERO, 128, 0, 75, 0, "", List.of(), List.of(), EconomySummary.EMPTY, List.of(), ItemStack.EMPTY);
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeBoolean(inVillage);
        buf.writeUUID(villageId);
        buf.writeUtf(villageName, 128);
        buf.writeBlockPos(centerPos);
        buf.writeVarInt(radius);
        buf.writeVarInt(population);
        buf.writeVarInt(happinessPercent);
        buf.writeVarInt(treasuryEmeralds);
        buf.writeUtf(activeAlert, 256);
        buf.writeVarInt(roster.size());
        for (VillagerSummary v : roster) {
            buf.writeUUID(v.villagerId());
            buf.writeUtf(v.name(), 64);
            buf.writeUtf(v.profession(), 32);
            buf.writeVarInt(v.skillLevel());
            buf.writeUtf(v.tier(), 32);
            buf.writeVarInt(v.happiness());
            List<String> traits = v.traits() == null ? List.of() : v.traits();
            buf.writeVarInt(traits.size());
            for (String trait : traits) {
                buf.writeUtf(trait, 32);
            }
            buf.writeUtf(v.homeRoom() == null ? "None" : v.homeRoom(), 32);
            buf.writeUtf(v.workplaceRoom() == null ? "None" : v.workplaceRoom(), 32);
        }
        List<RoomSummary> roomList = rooms == null ? List.of() : rooms;
        buf.writeVarInt(roomList.size());
        for (RoomSummary r : roomList) {
            buf.writeUtf(r.roomType(), 32);
            buf.writeBlockPos(r.min());
            buf.writeBlockPos(r.max());
            buf.writeBoolean(r.valid());
        }
        EconomySummary econ = economy == null ? EconomySummary.EMPTY : economy;
        buf.writeVarInt(econ.expectedDailyTax());
        buf.writeVarInt(econ.lastTaxIncome());
        buf.writeVarLong(econ.lastTaxDay());
        buf.writeVarInt(econ.topStock().size());
        for (ItemStack st : econ.topStock()) {
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, st);
        }
        writeCountMap(buf, econ.unmetNeedsByTier());
        writeCountMap(buf, econ.workersByWorkshop());
        List<String> trades = tradeSummaries == null ? List.of() : tradeSummaries;
        buf.writeVarInt(trades.size());
        for (String line : trades) {
            buf.writeUtf(line, 128);
        }
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, banner == null ? ItemStack.EMPTY : banner);
        List<ConstructionSiteSummary> sites = constructionSites == null ? List.of() : constructionSites;
        buf.writeVarInt(sites.size());
        for (ConstructionSiteSummary s : sites) {
            buf.writeUUID(s.siteId());
            buf.writeUtf(s.name(), 64);
            buf.writeBlockPos(s.origin());
            buf.writeVarInt(s.percent());
            buf.writeUtf(s.missingSummary() == null ? "" : s.missingSummary(), 128);
        }
        List<HistoryPoint> hist = history == null ? List.of() : history;
        buf.writeVarInt(hist.size());
        for (HistoryPoint h : hist) {
            buf.writeVarLong(h.day());
            buf.writeVarInt(h.population());
            buf.writeVarInt(h.avgMood());
            buf.writeVarInt(h.treasury());
        }
        List<TradeRouteSummary> routes = tradeRoutes == null ? List.of() : tradeRoutes;
        buf.writeVarInt(routes.size());
        for (TradeRouteSummary r : routes) {
            buf.writeUUID(r.routeId());
            buf.writeUtf(r.partnerName(), 64);
            buf.writeResourceLocation(r.item());
            buf.writeVarInt(r.amount());
            buf.writeBoolean(r.importing());
            buf.writeVarInt(r.price());
            buf.writeVarLong(r.nextCaravan());
        }
        List<ExpeditionSummary> exps = expeditions == null ? List.of() : expeditions;
        buf.writeVarInt(exps.size());
        for (ExpeditionSummary e : exps) {
            buf.writeUUID(e.partyId());
            buf.writeUtf(e.destination(), 64);
            buf.writeVarInt(e.partySize());
            buf.writeVarLong(e.arrival());
            buf.writeBoolean(e.recruitChance());
            buf.writeBoolean(e.returned());
        }
        buf.writeUtf(season == null ? "SPRING" : season, 16);
    }

    private static void writeCountMap(RegistryFriendlyByteBuf buf, Map<String, Integer> map) {
        buf.writeVarInt(map.size());
        map.forEach((k, v) -> {
            buf.writeUtf(k, 32);
            buf.writeVarInt(v);
        });
    }

    private static Map<String, Integer> readCountMap(RegistryFriendlyByteBuf buf) {
        int n = buf.readVarInt();
        Map<String, Integer> map = new LinkedHashMap<>(Math.min(n, 64));
        for (int i = 0; i < n; i++) {
            map.put(buf.readUtf(32), buf.readVarInt());
        }
        return Map.copyOf(map);
    }

    public static VillageSnapshotPayload read(RegistryFriendlyByteBuf buf) {
        boolean inVillage = buf.readBoolean();
        UUID villageId = buf.readUUID();
        String name = buf.readUtf(128);
        BlockPos center = buf.readBlockPos();
        int radius = buf.readVarInt();
        int population = buf.readVarInt();
        int happiness = buf.readVarInt();
        int treasury = buf.readVarInt();
        String alert = buf.readUtf(256);
        int count = buf.readVarInt();
        List<VillagerSummary> roster = new ArrayList<>(Math.min(count, 256));
        for (int i = 0; i < count; i++) {
            UUID vid = buf.readUUID();
            String vName = buf.readUtf(64);
            String prof = buf.readUtf(32);
            int skill = buf.readVarInt();
            String tier = buf.readUtf(32);
            int happy = buf.readVarInt();
            int traitCount = buf.readVarInt();
            List<String> traits = new ArrayList<>(Math.min(traitCount, 16));
            for (int t = 0; t < traitCount; t++) {
                traits.add(buf.readUtf(32));
            }
            String home = buf.readUtf(32);
            String work = buf.readUtf(32);
            roster.add(new VillagerSummary(vid, vName, prof, skill, tier, happy, List.copyOf(traits), home, work));
        }
        int roomCount = buf.readVarInt();
        List<RoomSummary> rooms = new ArrayList<>(Math.min(roomCount, 256));
        for (int i = 0; i < roomCount; i++) {
            rooms.add(new RoomSummary(buf.readUtf(32), buf.readBlockPos(), buf.readBlockPos(), buf.readBoolean()));
        }
        int expectedTax = buf.readVarInt();
        int lastTax = buf.readVarInt();
        long lastDay = buf.readVarLong();
        int stockCount = buf.readVarInt();
        List<ItemStack> stock = new ArrayList<>(Math.min(stockCount, 16));
        for (int i = 0; i < stockCount; i++) {
            stock.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
        }
        Map<String, Integer> unmet = readCountMap(buf);
        Map<String, Integer> workers = readCountMap(buf);
        EconomySummary econ = new EconomySummary(expectedTax, lastTax, lastDay, List.copyOf(stock), unmet, workers);
        int tradeCount = buf.readVarInt();
        List<String> trades = new ArrayList<>(Math.min(tradeCount, 64));
        for (int i = 0; i < tradeCount; i++) {
            trades.add(buf.readUtf(128));
        }
        ItemStack banner = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
        int siteCount = buf.readVarInt();
        List<ConstructionSiteSummary> sites = new ArrayList<>(Math.min(siteCount, 64));
        for (int i = 0; i < siteCount; i++) {
            sites.add(new ConstructionSiteSummary(
                    buf.readUUID(), buf.readUtf(64), buf.readBlockPos(), buf.readVarInt(), buf.readUtf(128)));
        }
        int histCount = buf.readVarInt();
        List<HistoryPoint> hist = new ArrayList<>(Math.min(histCount, 64));
        for (int i = 0; i < histCount; i++) {
            hist.add(new HistoryPoint(buf.readVarLong(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));
        }
        int routeCount = buf.readVarInt();
        List<TradeRouteSummary> routes = new ArrayList<>(Math.min(routeCount, 64));
        for (int i = 0; i < routeCount; i++) {
            routes.add(new TradeRouteSummary(
                    buf.readUUID(), buf.readUtf(64), buf.readResourceLocation(),
                    buf.readVarInt(), buf.readBoolean(), buf.readVarInt(), buf.readVarLong()));
        }
        int expCount = buf.readVarInt();
        List<ExpeditionSummary> exps = new ArrayList<>(Math.min(expCount, 64));
        for (int i = 0; i < expCount; i++) {
            exps.add(new ExpeditionSummary(
                    buf.readUUID(), buf.readUtf(64), buf.readVarInt(),
                    buf.readVarLong(), buf.readBoolean(), buf.readBoolean()));
        }
        String season = buf.readUtf(16);
        return new VillageSnapshotPayload(inVillage, villageId, name, center, radius,
                population, happiness, treasury, alert, List.copyOf(roster), List.copyOf(rooms),
                econ, List.copyOf(trades), banner, List.copyOf(sites), List.copyOf(hist),
                List.copyOf(routes), List.copyOf(exps), season);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
