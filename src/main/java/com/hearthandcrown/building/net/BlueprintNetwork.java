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
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Blueprint networking: placement, material lists, RTS home assignment (server) and the
 * data-driven catalog sync to clients.
 */
@EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID)
public final class BlueprintNetwork {
    private static final BlueprintManager CATALOG = new BlueprintManager();
    private static final List<RoomType> HOUSE_TYPES = List.of(
            RoomType.HOUSE_TIER_1, RoomType.HOUSE_TIER_2, RoomType.HOUSE_TIER_3, RoomType.MANOR);

    private BlueprintNetwork() {
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToServer(PlaceBlueprintPayload.TYPE, PlaceBlueprintPayload.CODEC, BlueprintNetwork::onPlace);
        registrar.playToServer(RequestBlueprintMaterialsPayload.TYPE, RequestBlueprintMaterialsPayload.CODEC,
                BlueprintNetwork::onRequestMaterials);
        registrar.playToClient(BlueprintMaterialsPayload.TYPE, BlueprintMaterialsPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() ->
                        com.hearthandcrown.client.ui.ClientBlueprintMaterials.apply(payload)));
        registrar.playToServer(AssignVillagerHomePayload.TYPE, AssignVillagerHomePayload.CODEC,
                BlueprintNetwork::onAssignVillagerHome);
        registrar.playToClient(BlueprintCatalogPayload.TYPE, BlueprintCatalogPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> BlueprintManager.setClientCatalog(payload.catalog())));
        registrar.playToServer(CancelBlueprintSitePayload.TYPE, CancelBlueprintSitePayload.CODEC,
                BlueprintNetwork::onCancelSite);
    }

    private static void onCancelSite(CancelBlueprintSitePayload payload, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (!VillageSavedData.get(level).isOwner(payload.villageId(), player.getUUID())) {
            player.displayClientMessage(Component.literal("Only the village owner can cancel construction."), true);
            return;
        }
        if (HearthAndCrownMod.BLUEPRINT_TASKS.cancelSite(payload.villageId(), payload.siteId())) {
            player.displayClientMessage(Component.literal("Construction site cancelled."), true);
            com.hearthandcrown.core.net.VillageNetwork.sendSnapshot(player);
        }
    }

    private static void onAssignVillagerHome(AssignVillagerHomePayload payload, IPayloadContext ctx) {
        if (ctx.player() instanceof ServerPlayer player) {
            assignVillagerHome(player, payload.villagerId(), payload.targetPos());
        }
    }

    /**
     * Validates village membership and assigns the villager a free bed in the HOUSE room containing {@code targetPos}.
     */
    public static Optional<BlockPos> assignVillagerHome(ServerPlayer player, UUID villagerId, BlockPos targetPos) {
        if (!(player.level() instanceof ServerLevel level)) {
            return Optional.empty();
        }
        Optional<VillageData> villageOpt = HearthServices.villagesOrStub()
                .getNearestVillage(level, targetPos, VillageSavedData.DEFAULT_RADIUS);
        if (villageOpt.isEmpty() || !villageOpt.get().memberPlayerIds().contains(player.getUUID())) {
            player.displayClientMessage(Component.literal("Must be a member of this village."), true);
            return Optional.empty();
        }
        UUID villageId = villageOpt.get().villageId();
        var buildings = HearthServices.buildingsOrStub();
        RoomInstance targetRoom = findHouseAt(buildings, villageId, targetPos);
        if (targetRoom == null) {
            player.displayClientMessage(Component.literal("Right-click a valid House to assign a bed."), true);
            return Optional.empty();
        }
        Optional<BlockPos> claimed = buildings.claimBedInRoom(villageId, villagerId, targetRoom.roomId());
        if (claimed.isPresent()) {
            com.hearthandcrown.api.HearthMilestones.award(player, "first_villager_home");
            player.displayClientMessage(
                    Component.literal("Assigned bed at " + claimed.get().toShortString()), true);
        } else {
            player.displayClientMessage(Component.literal("No free bed in that house."), true);
        }
        return claimed;
    }

    private static RoomInstance findHouseAt(com.hearthandcrown.api.IBuildingRegistry buildings,
                                            UUID villageId, BlockPos pos) {
        for (RoomType type : HOUSE_TYPES) {
            for (RoomInstance room : buildings.getRooms(villageId, type)) {
                if (!room.valid()) {
                    continue;
                }
                if (pos.equals(room.signPos()) || isInside(pos, room.minCorner(), room.maxCorner())) {
                    return room;
                }
            }
        }
        return null;
    }

    private static boolean isInside(BlockPos p, BlockPos min, BlockPos max) {
        return p.getX() >= min.getX() && p.getX() <= max.getX()
                && p.getY() >= min.getY() && p.getY() <= max.getY()
                && p.getZ() >= min.getZ() && p.getZ() <= max.getZ();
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

    public static boolean canPlaceBlueprint(ServerLevel level, ServerPlayer player, UUID villageId) {
        return HearthServices.villagesOrStub().getRole(level, player, villageId)
                .isAtLeast(com.hearthandcrown.api.model.VillageRole.OFFICER);
    }

    private static void onPlace(PlaceBlueprintPayload payload, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        Optional<VillageData> villageOpt = HearthServices.villagesOrStub()
                .getNearestVillage(level, payload.origin(), VillageSavedData.DEFAULT_RADIUS);
        if (villageOpt.isEmpty() || !canPlaceBlueprint(level, player, villageOpt.get().villageId())) {
            player.displayClientMessage(Component.literal("Only village officers or the owner can place blueprints."), true);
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
        if (player.connection.hasChannel(BlueprintMaterialsPayload.TYPE)) {
            player.connection.send(new BlueprintMaterialsPayload(def.id(), entries));
        }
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
