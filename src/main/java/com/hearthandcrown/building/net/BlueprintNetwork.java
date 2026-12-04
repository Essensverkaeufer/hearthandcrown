package com.hearthandcrown.building.net;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.building.BlueprintManager;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.Optional;

/**
 * Handles {@link PlaceBlueprintPayload} and {@link BlueprintCatalogPayload} sync.
 */
@EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID)
public final class BlueprintNetwork {
    private static final BlueprintManager CATALOG = new BlueprintManager();

    private BlueprintNetwork() {
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToServer(PlaceBlueprintPayload.TYPE, PlaceBlueprintPayload.CODEC, BlueprintNetwork::onPlace);
        registrar.playToClient(BlueprintCatalogPayload.TYPE, BlueprintCatalogPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> BlueprintManager.setClientCatalog(payload.catalog())));
    }

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        BlueprintCatalogPayload payload = new BlueprintCatalogPayload(BlueprintManager.getServerCatalog());
        if (event.getPlayer() != null) {
            sendCatalog(event.getPlayer(), payload);
        } else {
            event.getRelevantPlayers().forEach(p -> sendCatalog(p, payload));
        }
    }

    private static void sendCatalog(ServerPlayer player, BlueprintCatalogPayload payload) {
        if (player.connection.hasChannel(BlueprintCatalogPayload.TYPE)) {
            player.connection.send(payload);
        }
    }

    private static void onPlace(PlaceBlueprintPayload payload, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        Optional<VillageData> villageOpt = HearthServices.villagesOrStub()
                .getNearestVillage(level, payload.origin(), VillageSavedData.DEFAULT_RADIUS);
        if (villageOpt.isEmpty() || !villageOpt.get().memberPlayerIds().contains(player.getUUID())) {
            player.displayClientMessage(Component.literal("Must place blueprints inside your village."), true);
            return;
        }
        BlueprintManager.BlueprintDefinition def = CATALOG.getCatalog().stream()
                .filter(b -> b.id().equals(payload.blueprintId()))
                .findFirst()
                .orElse(null);
        if (def == null) {
            return;
        }
        HearthAndCrownMod.BLUEPRINT_TASKS.enqueueSite(
                level, villageOpt.get().villageId(), def, payload.origin(), payload.rotationSteps());
        player.displayClientMessage(
                Component.literal("Queued construction: " + def.displayName()), true);
    }
}
