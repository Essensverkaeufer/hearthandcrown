package com.hearthandcrown.building.net;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.building.BlueprintManager;
import com.hearthandcrown.building.BlueprintStructureLoader;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.village.VillageSavedData;
import com.hearthandcrown.production.Storage;
import com.hearthandcrown.production.WorkshopStorage;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Handles {@link PlaceBlueprintPayload} and {@link RequestBlueprintMaterialsPayload} on the server.
 */
public final class BlueprintNetwork {
    private static final BlueprintManager CATALOG = new BlueprintManager();

    private BlueprintNetwork() {
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToServer(PlaceBlueprintPayload.TYPE, PlaceBlueprintPayload.CODEC, BlueprintNetwork::onPlace);
        registrar.playToServer(RequestBlueprintMaterialsPayload.TYPE, RequestBlueprintMaterialsPayload.CODEC,
                BlueprintNetwork::onRequestMaterials);
        registrar.playToClient(BlueprintMaterialsPayload.TYPE, BlueprintMaterialsPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() ->
                        com.hearthandcrown.client.ui.ClientBlueprintMaterials.apply(payload)));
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

    private static void onRequestMaterials(RequestBlueprintMaterialsPayload payload, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (!player.connection.hasChannel(BlueprintMaterialsPayload.TYPE)) {
            return;
        }
        BlueprintManager.BlueprintDefinition def = CATALOG.getCatalog().stream()
                .filter(b -> b.id().equals(payload.blueprintId()))
                .findFirst()
                .orElse(null);
        if (def == null) {
            return;
        }
        Optional<VillageData> villageOpt = HearthServices.villagesOrStub()
                .getNearestVillage(level, player.blockPosition(), VillageSavedData.DEFAULT_RADIUS);
        UUID villageId = villageOpt.map(VillageData::villageId).orElse(null);
        List<BlueprintMaterialsPayload.MaterialEntry> entries = computeMaterials(level, villageId, def);
        player.connection.send(new BlueprintMaterialsPayload(def.id(), entries));
    }

    public static List<BlueprintMaterialsPayload.MaterialEntry> computeMaterials(
            ServerLevel level, UUID villageId, BlueprintManager.BlueprintDefinition def) {
        Map<Item, Integer> needed = BlueprintStructureLoader.countRequiredMaterials(level, def);
        Map<Item, Integer> stock = new HashMap<>();
        if (villageId != null) {
            for (RoomInstance wh : HearthServices.buildingsOrStub().getRooms(villageId, RoomType.WAREHOUSE)) {
                for (Storage storage : WorkshopStorage.chests(level, wh)) {
                    for (int i = 0; i < storage.getContainerSize(); i++) {
                        ItemStack s = storage.getItem(i);
                        if (!s.isEmpty()) {
                            stock.merge(s.getItem(), s.getCount(), Integer::sum);
                        }
                    }
                }
            }
        }

        List<BlueprintMaterialsPayload.MaterialEntry> result = new ArrayList<>();
        for (Map.Entry<Item, Integer> e : needed.entrySet()) {
            String name = Component.translatable(e.getKey().getDescriptionId()).getString();
            result.add(new BlueprintMaterialsPayload.MaterialEntry(
                    name, e.getValue(), stock.getOrDefault(e.getKey(), 0)));
        }
        return List.copyOf(result);
    }
}
