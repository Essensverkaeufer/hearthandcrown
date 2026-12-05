package com.hearthandcrown.compat.jade;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.building.BuildingSavedData;
import com.hearthandcrown.building.RoomScanner;
import com.hearthandcrown.building.RoomSignBlock;
import com.hearthandcrown.compat.CreateCompat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Jade-independent helper for building server-synced room & Room Sign NBT data and tooltip lines (#286).
 */
public final class JadeRoomData {

    private JadeRoomData() {
    }

    public static void appendServerData(CompoundTag data, ServerLevel serverLevel, BlockPos pos, Block block) {
        Optional<RoomInstance> roomOpt = findRoomContaining(serverLevel, pos);
        if (roomOpt.isEmpty()) {
            if (block instanceof RoomSignBlock signBlock) {
                data.putString("RoomType", signBlock.getRoomType().name());
                data.putBoolean("Valid", false);
                data.putBoolean("UnvalidatedSign", true);
            }
            return;
        }

        RoomInstance room = roomOpt.get();
        data.putString("RoomType", room.type().name());
        data.putBoolean("Valid", room.valid());
        data.putInt("TierScore", room.tierScore());
        data.putInt("Capacity", room.capacity());
        data.putInt("Occupants", BuildingSavedData.get(serverLevel).countOccupants(room.roomId()));

        HearthServices.villagesOrStub().getVillage(serverLevel, room.villageId())
                .map(VillageData::name)
                .ifPresent(name -> data.putString("VillageName", name));

        if (room.valid()) {
            int createBonus = CreateCompat.getBonusPercent(serverLevel, room.signPos(), room.type());
            if (createBonus > 0) {
                data.putInt("CreateBonusPct", createBonus);
            }
            RoomScanner.missingForNextTier(serverLevel, room.type(), room)
                    .ifPresent(hint -> data.putString("NextTierHint", hint));
        }
    }

    public static List<Component> buildTooltipLines(CompoundTag data) {
        if (!data.contains("RoomType")) {
            return List.of();
        }
        List<Component> lines = new ArrayList<>();
        boolean valid = data.getBoolean("Valid");
        String status = valid ? "Valid" : "Unvalidated";
        lines.add(Component.literal("Building: " + data.getString("RoomType") + " (" + status + ")")
                .withStyle(valid ? ChatFormatting.GREEN : ChatFormatting.YELLOW));

        if (data.getBoolean("UnvalidatedSign")) {
            lines.add(Component.literal("Right-click sign to validate room").withStyle(ChatFormatting.GRAY));
            return lines;
        }

        if (data.contains("Capacity")) {
            lines.add(Component.literal("Tier " + data.getInt("TierScore")
                    + " | Occupants: " + data.getInt("Occupants") + "/" + data.getInt("Capacity"))
                    .withStyle(ChatFormatting.WHITE));
        }
        if (data.contains("NextTierHint")) {
            String hint = data.getString("NextTierHint");
            lines.add(Component.literal(hint).withStyle(
                    hint.startsWith("Ready") ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        }
        if (data.getInt("CreateBonusPct") > 0) {
            lines.add(Component.literal("Powered by Create +" + data.getInt("CreateBonusPct") + "%")
                    .withStyle(ChatFormatting.AQUA));
        }
        if (data.contains("VillageName")) {
            lines.add(Component.literal("Village: " + data.getString("VillageName"))
                    .withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    private static Optional<RoomInstance> findRoomContaining(ServerLevel level, BlockPos pos) {
        Optional<VillageData> villageOpt = HearthServices.villagesOrStub().getNearestVillage(level, pos, 256);
        if (villageOpt.isEmpty()) {
            return Optional.empty();
        }
        var registry = HearthServices.buildingsOrStub();
        for (RoomType type : RoomType.values()) {
            for (RoomInstance room : registry.getRooms(villageOpt.get().villageId(), type)) {
                if (pos.equals(room.signPos()) || isInside(pos, room.minCorner(), room.maxCorner())) {
                    return Optional.of(room);
                }
            }
        }
        return Optional.empty();
    }

    private static boolean isInside(BlockPos p, BlockPos min, BlockPos max) {
        return p.getX() >= min.getX() && p.getX() <= max.getX()
                && p.getY() >= min.getY() - 1 && p.getY() <= max.getY() + 1
                && p.getZ() >= min.getZ() && p.getZ() <= max.getZ();
    }
}
