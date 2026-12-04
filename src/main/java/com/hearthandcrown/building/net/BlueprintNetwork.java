package com.hearthandcrown.building.net;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.building.BlueprintManager;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Handles {@link PlaceBlueprintPayload} and {@link AssignVillagerHomePayload} on the server.
 */
public final class BlueprintNetwork {
    private static final BlueprintManager CATALOG = new BlueprintManager();
    private static final List<RoomType> HOUSE_TYPES = List.of(
            RoomType.HOUSE_TIER_1, RoomType.HOUSE_TIER_2, RoomType.HOUSE_TIER_3, RoomType.MANOR);

    private BlueprintNetwork() {
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToServer(PlaceBlueprintPayload.TYPE, PlaceBlueprintPayload.CODEC, BlueprintNetwork::onPlace);
        registrar.playToServer(AssignVillagerHomePayload.TYPE, AssignVillagerHomePayload.CODEC,
                BlueprintNetwork::onAssignVillagerHome);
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
