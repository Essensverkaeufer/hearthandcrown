package com.hearthandcrown.core.net;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.IVillagerProfile;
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
import java.util.Optional;

/**
 * Registers and dispatches {@link VillageSnapshotPayload} every ~5s and on ledger open.
 */
@EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID)
public final class VillageNetwork {
    private static final int SYNC_INTERVAL_TICKS = 100;
    private static int tickCounter = 0;

    private VillageNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(VillageSnapshotPayload.TYPE, VillageSnapshotPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientVillageSnapshot.apply(payload)));
        registrar.playToServer(RequestVillageSnapshotPayload.TYPE, RequestVillageSnapshotPayload.CODEC,
                VillageNetwork::onRequest);
        LecternNetwork.register(registrar);
    }

    private static void onRequest(RequestVillageSnapshotPayload payload, IPayloadContext ctx) {
        if (ctx.player() instanceof ServerPlayer player) {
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
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        Optional<VillageData> villageOpt = HearthServices.villagesOrStub()
                .getNearestVillage(level, player.blockPosition(), VillageSavedData.DEFAULT_RADIUS);
        if (villageOpt.isEmpty()) {
            if (player.connection.hasChannel(VillageSnapshotPayload.TYPE)) player.connection.send(VillageSnapshotPayload.empty());
            return;
        }

        VillageData village = villageOpt.get();
        List<IVillagerProfile> profiles = HearthServices.villagerRegistryOrStub().getVillagers(village.villageId());
        List<VillageSnapshotPayload.VillagerSummary> roster = new ArrayList<>(profiles.size());
        float totalMood = 0.0f;
        for (IVillagerProfile p : profiles) {
            totalMood += p.getHappiness();
            roster.add(new VillageSnapshotPayload.VillagerSummary(
                    p.getFullName(),
                    p.getProfession().name(),
                    p.getTier().name(),
                    Math.round(p.getHappiness())
            ));
        }
        int avgMood = profiles.isEmpty() ? 75 : Math.round(totalMood / profiles.size());
        int radius = VillageSavedData.get(level).getRadius(village.villageId());
        player.connection.send(new VillageSnapshotPayload(
                true,
                village.villageId(),
                village.name(),
                village.centerPos(),
                radius,
                profiles.size(),
                avgMood,
                village.treasuryEmeralds(),
                "",
                List.copyOf(roster)
        ));
    }
}
