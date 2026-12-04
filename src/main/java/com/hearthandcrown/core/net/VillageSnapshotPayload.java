package com.hearthandcrown.core.net;

import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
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
        List<RoomSummary> rooms
) implements CustomPacketPayload {

    public VillageSnapshotPayload(boolean inVillage, UUID villageId, String villageName,
                                  BlockPos centerPos, int radius, int population,
                                  int happinessPercent, int treasuryEmeralds,
                                  String activeAlert, List<VillagerSummary> roster) {
        this(inVillage, villageId, villageName, centerPos, radius, population,
                happinessPercent, treasuryEmeralds, activeAlert, roster, List.of());
    }

    public VillageSnapshotPayload(boolean inVillage, UUID villageId, String villageName,
                                  int population, int happinessPercent, int treasuryEmeralds,
                                  String activeAlert, List<VillagerSummary> roster) {
        this(inVillage, villageId, villageName, BlockPos.ZERO, 128, population,
                happinessPercent, treasuryEmeralds, activeAlert, roster, List.of());
    }

    public record VillagerSummary(UUID villagerId, String name, String profession, String tier, int happiness) {
    }

    public record RoomSummary(String roomType, BlockPos min, BlockPos max, boolean valid) {
    }

    public static final Type<VillageSnapshotPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "village_snapshot"));

    public static final StreamCodec<RegistryFriendlyByteBuf, VillageSnapshotPayload> CODEC =
            StreamCodec.of((buf, p) -> p.write(buf), VillageSnapshotPayload::read);

    public static VillageSnapshotPayload empty() {
        return new VillageSnapshotPayload(false, new UUID(0L, 0L), "Unclaimed Wilds",
                BlockPos.ZERO, 128, 0, 75, 0, "", List.of(), List.of());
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
            buf.writeUtf(v.tier(), 32);
            buf.writeVarInt(v.happiness());
        }
        List<RoomSummary> roomList = rooms == null ? List.of() : rooms;
        buf.writeVarInt(roomList.size());
        for (RoomSummary r : roomList) {
            buf.writeUtf(r.roomType(), 32);
            buf.writeBlockPos(r.min());
            buf.writeBlockPos(r.max());
            buf.writeBoolean(r.valid());
        }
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
            roster.add(new VillagerSummary(
                    buf.readUUID(), buf.readUtf(64), buf.readUtf(32), buf.readUtf(32), buf.readVarInt()));
        }
        int roomCount = buf.readVarInt();
        List<RoomSummary> rooms = new ArrayList<>(Math.min(roomCount, 256));
        for (int i = 0; i < roomCount; i++) {
            rooms.add(new RoomSummary(buf.readUtf(32), buf.readBlockPos(), buf.readBlockPos(), buf.readBoolean()));
        }
        return new VillageSnapshotPayload(inVillage, villageId, name, center, radius,
                population, happiness, treasury, alert, List.copyOf(roster), List.copyOf(rooms));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
