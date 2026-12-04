package com.hearthandcrown.building.net;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.building.BlueprintManager;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.Optional;

/**
 * Handles {@link PlaceBlueprintPayload} on the server, validating village membership and queuing Builder tasks.
 */
public final class BlueprintNetwork {
    private static final BlueprintManager CATALOG = new BlueprintManager();

    private BlueprintNetwork() {
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToServer(PlaceBlueprintPayload.TYPE, PlaceBlueprintPayload.CODEC, BlueprintNetwork::onPlace);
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
        level.playSound(null, payload.origin(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.35f, 1.1f);
        player.displayClientMessage(
                Component.literal("Queued construction: " + def.displayName()), true);
    }
}
