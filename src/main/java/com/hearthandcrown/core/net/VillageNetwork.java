package com.hearthandcrown.core.net;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.IVillagerProfile;
import com.hearthandcrown.api.event.DisasterEvent;
import com.hearthandcrown.api.event.RaidTriggeredEvent;
import com.hearthandcrown.api.event.TradeCaravanArrivedEvent;
import com.hearthandcrown.api.model.DisasterType;
import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.client.ui.ClientVillageSnapshot;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registers and dispatches {@link VillageSnapshotPayload} every ~5s, on ledger open, and on alerts.
 */
@EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID)
public final class VillageNetwork {
    private static final int SYNC_INTERVAL_TICKS = 100;
    private static final long ALERT_DURATION_TICKS = 400L;

    private record TimedAlert(String text, long expiresAtTick) {
    }

    private static final Map<UUID, TimedAlert> ACTIVE_ALERTS = new ConcurrentHashMap<>();
    private static int tickCounter = 0;

    private VillageNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(VillageSnapshotPayload.TYPE, VillageSnapshotPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientVillageSnapshot.apply(payload)));
        registrar.playToServer(RequestVillageSnapshotPayload.TYPE, RequestVillageSnapshotPayload.CODEC,
                VillageNetwork::onRequest);
        registrar.playToClient(OnboardingToastPayload.TYPE, OnboardingToastPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(com.hearthandcrown.client.ui.OnboardingToastHandler::showToast));
        LecternNetwork.register(registrar);
        com.hearthandcrown.building.net.BlueprintNetwork.register(registrar);
    }

    private static void onRequest(RequestVillageSnapshotPayload payload, IPayloadContext ctx) {
        if (ctx.player() instanceof ServerPlayer player) {
            com.hearthandcrown.api.HearthMilestones.award(player, "open_ledger");
            sendSnapshot(player);
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        tickCounter++;
        if (tickCounter < SYNC_INTERVAL_TICKS) {
            return;
        }
        tickCounter = 0;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sendSnapshot(player);
        }
    }

    public static void sendSnapshot(ServerPlayer player) {
        // Clients without the mod (or GameTest mock players) cannot receive our payloads; sending would crash the server.
        if (!player.connection.hasChannel(VillageSnapshotPayload.TYPE)) {
            return;
        }
        if (!(player.level() instanceof ServerLevel level)
                || !player.connection.hasChannel(VillageSnapshotPayload.TYPE)) {
            return;
        }
        Optional<VillageData> villageOpt = HearthServices.villagesOrStub()
                .getNearestVillage(level, player.blockPosition(), VillageSavedData.DEFAULT_RADIUS);
        if (villageOpt.isEmpty()) {
            if (player.connection.hasChannel(VillageSnapshotPayload.TYPE)) player.connection.send(VillageSnapshotPayload.empty());
            return;
        }

        VillageData village = villageOpt.get();
        var buildings = HearthServices.buildingsOrStub();
        List<IVillagerProfile> profiles = HearthServices.villagerRegistryOrStub().getVillagers(village.villageId());
        List<VillageSnapshotPayload.VillagerSummary> roster = new ArrayList<>(profiles.size());
        float totalMood = 0.0f;
        for (IVillagerProfile p : profiles) {
            totalMood += p.getHappiness();
            List<String> traits = p.getTraits().stream().map(Enum::name).toList();
            String home = buildings.getHome(p.getVillagerId()).map(r -> r.type().name()).orElse("None");
            String work = buildings.getWorkplace(p.getVillagerId()).map(r -> r.type().name()).orElse("None");
            roster.add(new VillageSnapshotPayload.VillagerSummary(
                    p.getVillagerId(),
                    p.getFullName(),
                    p.getProfession().name(),
                    p.getSkillLevel(p.getProfession()),
                    p.getTier().name(),
                    Math.round(p.getHappiness()),
                    traits,
                    home,
                    work
            ));
        }
        int avgMood = profiles.isEmpty() ? 75 : Math.round(totalMood / profiles.size());
        VillageSavedData savedData = VillageSavedData.get(level);
        long day = level.getDayTime() / 24000L;
        if (savedData.getLastHistoryDay(village.villageId()) != day) {
            savedData.recordDailySnapshot(
                    village.villageId(), day, profiles.size(), avgMood, village.treasuryEmeralds());
        }
        int radius = savedData.getRadius(village.villageId());
        String alert = getActiveAlert(village.villageId(), level.getGameTime());
        List<VillageSnapshotPayload.RoomSummary> roomList = collectRoomSummaries(village.villageId());
        var econ = VillageSnapshotPayload.EconomySummary.from(
                HearthServices.economyOrStub().getVillageEconomy(level, village.villageId()));
        List<VillageSnapshotPayload.ConstructionSiteSummary> siteList =
                HearthAndCrownMod.BLUEPRINT_TASKS.getActiveSites(level, village.villageId()).stream()
                        .map(s -> new VillageSnapshotPayload.ConstructionSiteSummary(
                                s.siteId(), s.displayName(), s.origin(), s.percent(), s.missingSummary()))
                        .toList();
        List<VillageSnapshotPayload.HistoryPoint> historyList =
                savedData.getHistory(village.villageId()).stream()
                        .map(h -> new VillageSnapshotPayload.HistoryPoint(
                                h.day(), h.population(), h.avgMood(), h.treasury()))
                        .toList();
        if (econ.lastTaxIncome() > 0) {
            com.hearthandcrown.api.HearthMilestones.award(player, "collect_first_taxes");
        }
        var worldSim = HearthServices.worldSimOrStub();
        var tradeRoutes = worldSim.getTradeRoutes(level, village.villageId());
        var expeditions = worldSim.getExpeditions(level, village.villageId());
        String season = com.hearthandcrown.worldsim.VillageSeasons.current(level).name();
        player.connection.send(new VillageSnapshotPayload(
                true,
                village.villageId(),
                village.name(),
                village.centerPos(),
                radius,
                profiles.size(),
                avgMood,
                village.treasuryEmeralds(),
                alert,
                List.copyOf(roster),
                roomList,
                econ,
                List.of(),
                savedData.getBanner(village.villageId()),
                siteList,
                historyList,
                tradeRoutes,
                expeditions,
                season
        ));
    }

    private static List<VillageSnapshotPayload.RoomSummary> collectRoomSummaries(UUID villageId) {
        var buildings = HearthServices.buildingsOrStub();
        List<com.hearthandcrown.api.model.RoomInstance> instances;
        if (buildings instanceof com.hearthandcrown.building.BuildingRegistryImpl impl) {
            instances = impl.getAllRooms(villageId);
        } else {
            instances = new ArrayList<>();
            for (com.hearthandcrown.api.model.RoomType type : com.hearthandcrown.api.model.RoomType.values()) {
                instances.addAll(buildings.getRooms(villageId, type));
            }
        }
        return instances.stream()
                .map(r -> new VillageSnapshotPayload.RoomSummary(
                        r.type().name(), r.minCorner(), r.maxCorner(), r.valid()))
                .toList();
    }

    public static String getActiveAlert(UUID villageId, long gameTime) {
        TimedAlert alert = ACTIVE_ALERTS.get(villageId);
        if (alert == null) {
            return "";
        }
        if (gameTime > alert.expiresAtTick()) {
            ACTIVE_ALERTS.remove(villageId, alert);
            return "";
        }
        return alert.text();
    }

    public static void setAlert(UUID villageId, String alertText, long gameTime) {
        ACTIVE_ALERTS.put(villageId, new TimedAlert(alertText, gameTime + ALERT_DURATION_TICKS));
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                sendSnapshot(player);
            }
        }
    }

    @SubscribeEvent
    public static void onDisaster(DisasterEvent event) {
        String prefix = event.getType() == DisasterType.FIRE ? "[FIRE] Building on fire!" : "[ILLNESS] Villagers fell ill!";
        setAlert(event.getVillageId(), prefix, currentGameTime());
    }

    @SubscribeEvent
    public static void onRaid(RaidTriggeredEvent event) {
        setAlert(event.getVillageId(), "[RAID] Pillagers attacking! (Str " + event.getRaidStrength() + ")", currentGameTime());
    }

    @SubscribeEvent
    public static void onCaravan(TradeCaravanArrivedEvent event) {
        setAlert(event.getVillageId(), "[CARAVAN] Traders from " + event.getPartnerVillageName(), currentGameTime());
    }

    private static long currentGameTime() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server != null ? server.overworld().getGameTime() : 0L;
    }
}
