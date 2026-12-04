package com.hearthandcrown.building;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

public class RoomSignBlockEntity extends BlockEntity {
    private static final int RESCAN_INTERVAL_TICKS = 100;

    private UUID roomId = UUID.randomUUID();
    private UUID villageId;
    private RoomType roomType;
    private int rescanCooldown = 0;

    public RoomSignBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, state.getBlock() instanceof RoomSignBlock rsb ? rsb.getRoomType() : RoomType.HOUSE_TIER_1);
    }

    public RoomSignBlockEntity(BlockPos pos, BlockState state, RoomType roomType) {
        super(HearthAndCrownMod.ROOM_SIGN_BE.get(), pos, state);
        this.roomType = roomType;
    }

    public void serverTick(ServerLevel level) {
        if (villageId == null) {
            return;
        }
        if (rescanCooldown > 0) {
            rescanCooldown--;
            return;
        }
        rescanCooldown = RESCAN_INTERVAL_TICKS;
        validateRoom(level, villageId);
    }

    public RoomScanner.ScanResult validateRoom(ServerLevel level, UUID villageId) {
        this.villageId = villageId;
        RoomScanner.ScanResult result = RoomScanner.scanRoom(level, villageId, roomId, roomType, worldPosition);
        HearthServices.buildings().ifPresent(reg -> {
            if (reg instanceof BuildingRegistryImpl impl) {
                impl.registerOrUpdate(result.instance());
            }
        });
        setChanged();
        return result;
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (villageId != null) {
            HearthServices.buildings().ifPresent(reg -> {
                if (reg instanceof BuildingRegistryImpl impl) {
                    impl.remove(villageId, roomId);
                }
            });
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putUUID("RoomId", roomId);
        if (villageId != null) {
            tag.putUUID("VillageId", villageId);
        }
        tag.putString("RoomType", roomType.name());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.hasUUID("RoomId")) {
            roomId = tag.getUUID("RoomId");
        }
        if (tag.hasUUID("VillageId")) {
            villageId = tag.getUUID("VillageId");
        }
        if (tag.contains("RoomType")) {
            roomType = RoomType.valueOf(tag.getString("RoomType"));
        }
    }
}
