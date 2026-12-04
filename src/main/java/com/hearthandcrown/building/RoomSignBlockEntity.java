package com.hearthandcrown.building;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public class RoomSignBlockEntity extends BlockEntity {
    private static final int RESCAN_INTERVAL_TICKS = 100;
    private static final int OUTLINE_DURATION_TICKS = 100;

    private UUID roomId = UUID.randomUUID();
    private UUID villageId;
    private RoomType roomType;
    private boolean lastValid = false;
    private RoomInstance lastInstance;
    private int rescanCooldown = 0;
    private int outlineTicks = 0;

    public RoomSignBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, state.getBlock() instanceof RoomSignBlock rsb ? rsb.getRoomType() : RoomType.HOUSE_TIER_1);
    }

    public RoomSignBlockEntity(BlockPos pos, BlockState state, RoomType roomType) {
        super(HearthAndCrownMod.ROOM_SIGN_BE.get(), pos, state);
        this.roomType = roomType;
    }

    public RoomType getRoomType() {
        return roomType;
    }

    public boolean isLastValid() {
        return lastValid;
    }

    public int getOutlineTicks() {
        return outlineTicks;
    }

    public void triggerOutline() {
        this.outlineTicks = OUTLINE_DURATION_TICKS;
    }

    public void serverTick(ServerLevel level) {
        if (outlineTicks > 0) {
            if (outlineTicks % 10 == 0 && lastInstance != null) {
                RoomScanner.spawnOutlineParticles(level, lastInstance, lastValid);
            }
            outlineTicks--;
        }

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
        this.lastInstance = result.instance();
        boolean changed = this.lastValid != result.isValid();
        this.lastValid = result.isValid();
        HearthServices.buildings().ifPresent(reg -> {
            if (reg instanceof BuildingRegistryImpl impl) {
                impl.registerOrUpdate(result.instance());
            }
        });
        setChanged();
        if (changed) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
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
        tag.putBoolean("LastValid", lastValid);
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
        lastValid = tag.getBoolean("LastValid");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
