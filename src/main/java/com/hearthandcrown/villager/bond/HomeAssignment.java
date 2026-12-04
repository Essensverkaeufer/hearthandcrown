package com.hearthandcrown.villager.bond;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.villager.VillagerModule;
import com.hearthandcrown.villager.profile.VillagerProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** "Move in here": a village member gives a villager a bed in the house they stand in (#115). */
public final class HomeAssignment {

    static final List<RoomType> HOUSES = List.of(RoomType.HOUSE_TIER_1, RoomType.HOUSE_TIER_2,
            RoomType.HOUSE_TIER_3, RoomType.MANOR);

    private HomeAssignment() {
    }

    /** The valid house of the villager's village that contains {@code pos}. */
    public static Optional<RoomInstance> houseAt(UUID village, BlockPos pos) {
        var buildings = HearthServices.buildingsOrStub();
        for (RoomType type : HOUSES) {
            for (RoomInstance room : buildings.getRooms(village, type)) {
                if (room.valid() && inside(room, pos)) return Optional.of(room);
            }
        }
        return Optional.empty();
    }

    /** Shown in the dialogue when the player could move this villager into the house they're in. */
    public static boolean canMoveIn(ServerLevel level, VillagerProfile p, Player player) {
        UUID village = p.getVillageId();
        if (village == null || !PlayerBond.isMember(level, p, player.getUUID())) return false;
        var house = houseAt(village, player.blockPosition());
        if (house.isEmpty()) return false;
        var buildings = HearthServices.buildingsOrStub();
        if (buildings.getHome(p.getVillagerId()).map(h -> h.roomId().equals(house.get().roomId())).orElse(false)) {
            return false; // already lives here
        }
        return occupants(village, house.get()) < house.get().capacity();
    }

    public static PlayerBond.Reply moveIn(ServerLevel level, VillagerProfile p, Player player) {
        if (!canMoveIn(level, p, player)) {
            return new PlayerBond.Reply(Component.translatable("dialogue.hearthandcrown.move_in.refuse"), false);
        }
        UUID village = p.getVillageId();
        RoomInstance house = houseAt(village, player.blockPosition()).orElseThrow();
        var buildings = HearthServices.buildingsOrStub();
        if (buildings.claimBedInRoom(village, p.getVillagerId(), house.roomId()).isEmpty()) {
            return new PlayerBond.Reply(Component.translatable("dialogue.hearthandcrown.move_in.refuse"), false);
        }
        if (p.isMarried() && p.getPartner() != null) {
            buildings.claimBedInRoom(village, p.getPartner(), house.roomId()); // spouse follows if there's a bed
        }
        VillagerModule.REGISTRY.markDirty();
        return new PlayerBond.Reply(Component.translatable("dialogue.hearthandcrown.move_in.ok"), true);
    }

    private static int occupants(UUID village, RoomInstance house) {
        var buildings = HearthServices.buildingsOrStub();
        return (int) HearthServices.villagerRegistryOrStub().getVillagers(village).stream()
                .filter(o -> buildings.getHome(o.getVillagerId()).map(h -> h.roomId().equals(house.roomId())).orElse(false))
                .count();
    }

    private static boolean inside(RoomInstance room, BlockPos p) {
        BlockPos min = room.minCorner();
        BlockPos max = room.maxCorner();
        return p.getX() >= min.getX() && p.getX() <= max.getX() && p.getY() >= min.getY() && p.getY() <= max.getY()
                && p.getZ() >= min.getZ() && p.getZ() <= max.getZ();
    }
}
