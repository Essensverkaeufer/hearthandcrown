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
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID)
public class RoomSignBlockEntity extends BlockEntity {
    public static final int FALLBACK_RESCAN_TICKS = 3600; // 3 minutes
    private static final int OUTLINE_DURATION_TICKS = 100;
    private static final Set<RoomSignBlockEntity> ACTIVE_SIGNS = ConcurrentHashMap.newKeySet();

    private UUID roomId = UUID.randomUUID();
    private UUID villageId;
    private RoomType roomType;
    private boolean lastValid = false;
    private RoomInstance lastInstance;
    private boolean dirty = true;
    private int rescanCooldown = FALLBACK_RESCAN_TICKS;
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
        ACTIVE_SIGNS.add(this);
        if (outlineTicks > 0) {
            if (outlineTicks % 10 == 0 && lastInstance != null) {
                RoomScanner.spawnOutlineParticles(level, lastInstance, lastValid);
            }
            outlineTicks--;
        }

        if (villageId == null) {
            return;
        }
        if (dirty) {
            dirty = false;
            rescanCooldown = FALLBACK_RESCAN_TICKS;
            validateRoom(level, villageId);
            return;
        }
        if (rescanCooldown > 0) {
            rescanCooldown--;
            return;
        }
        rescanCooldown = FALLBACK_RESCAN_TICKS;
        validateRoom(level, villageId);
    }

    public void markDirtyForRescan() {
        this.dirty = true;
    }

    public boolean isWithinScanBounds(BlockPos pos) {
        if (lastInstance != null) {
            BlockPos min = lastInstance.minCorner();
            BlockPos max = lastInstance.maxCorner();
            return pos.getX() >= min.getX() - 1 && pos.getX() <= max.getX() + 1
                    && pos.getY() >= min.getY() - 1 && pos.getY() <= max.getY() + 1
                    && pos.getZ() >= min.getZ() - 1 && pos.getZ() <= max.getZ() + 1;
        }
        return Math.abs(pos.getX() - worldPosition.getX()) <= 16
                && Math.abs(pos.getZ() - worldPosition.getZ()) <= 16
                && pos.getY() >= worldPosition.getY() - 2
                && pos.getY() <= worldPosition.getY() + 8;
    }

    @SubscribeEvent
    public static void onBlockPlaced(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            notifyBlockChanged(level, event.getPos());
        }
    }

    @SubscribeEvent
    public static void onBlockBroken(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            notifyBlockChanged(level, event.getPos());
        }
    }

    public static void notifyBlockChanged(ServerLevel level, BlockPos pos) {
        for (RoomSignBlockEntity sign : ACTIVE_SIGNS) {
            if (!sign.isRemoved() && sign.getLevel() == level && sign.isWithinScanBounds(pos)) {
                sign.markDirtyForRescan();
            }
        }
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
        ACTIVE_SIGNS.remove(this);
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
    public void onChunkUnloaded() {
        ACTIVE_SIGNS.remove(this);
        super.onChunkUnloaded();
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
