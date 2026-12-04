package com.hearthandcrown.compat.jade;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.IVillagerProfile;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.building.BuildingSavedData;
import com.hearthandcrown.building.RoomSignBlock;
import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

import java.util.Optional;

/**
 * Optional Jade integration providing server-synced tooltips for TownVillagers
 * and any block inside a registered village room.
 */
@WailaPlugin
public class HearthJadePlugin implements IWailaPlugin {
    public static final ResourceLocation ROOM_INFO_UID =
            ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "room_info");
    public static final ResourceLocation VILLAGER_UID =
            ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "villager_info");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerEntityDataProvider(VillagerServerData.INSTANCE, Entity.class);
        registration.registerBlockDataProvider(RoomServerData.INSTANCE, Block.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(RoomClientProvider.INSTANCE, Block.class);
        registration.registerEntityComponent(VillagerClientProvider.INSTANCE, Entity.class);
    }

    private enum VillagerServerData implements IServerDataProvider<EntityAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, EntityAccessor accessor) {
            Entity entity = accessor.getEntity();
            Optional<IVillagerProfile> profileOpt =
                    HearthServices.villagerRegistryOrStub().getProfile(entity.getUUID());
            if (profileOpt.isEmpty()) {
                return;
            }
            IVillagerProfile profile = profileOpt.get();
            data.putString("FullName", profile.getFullName());
            data.putString("Profession", profile.getProfession().name());
            data.putString("Tier", profile.getTier().name());
            data.putInt("SkillLevel", profile.getSkillLevel(profile.getProfession()));
            data.putFloat("Happiness", profile.getHappiness());

            if (accessor.getLevel() instanceof ServerLevel serverLevel) {
                HearthServices.villagesOrStub()
                        .getNearestVillage(serverLevel, entity.blockPosition(), 256)
                        .ifPresent(v -> data.putString("VillageName", v.name()));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return VILLAGER_UID;
        }
    }

    private enum VillagerClientProvider implements IEntityComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains("FullName")) {
                return;
            }
            tooltip.add(Component.literal(data.getString("FullName") + " [" + data.getString("Tier") + "]"));
            tooltip.add(Component.literal("Job: " + data.getString("Profession")
                    + " (Lv." + data.getInt("SkillLevel") + ")"));
            tooltip.add(Component.literal("Happiness: " + Math.round(data.getFloat("Happiness")) + "%"));
            if (data.contains("VillageName")) {
                tooltip.add(Component.literal("Village: " + data.getString("VillageName")));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return VILLAGER_UID;
        }
    }

    private enum RoomServerData implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getLevel() instanceof ServerLevel serverLevel)) {
                return;
            }
            BlockPos pos = accessor.getPosition();
            Optional<RoomInstance> roomOpt = findRoomContaining(serverLevel, pos);
            if (roomOpt.isEmpty()) {
                if (accessor.getBlock() instanceof RoomSignBlock signBlock) {
                    data.putString("RoomType", signBlock.getRoomType().name());
                    data.putBoolean("Valid", false);
                }
                return;
            }

            RoomInstance room = roomOpt.get();
            data.putString("RoomType", room.type().name());
            data.putBoolean("Valid", room.valid());
            data.putInt("TierScore", room.tierScore());
            data.putInt("Capacity", room.capacity());
            HearthServices.villagesOrStub().getVillage(serverLevel, room.villageId())
                    .map(VillageData::name)
                    .ifPresent(name -> data.putString("VillageName", name));
            if (room.valid()) {
                int createBonus = com.hearthandcrown.compat.CreateCompat.getBonusPercent(
                        serverLevel, room.signPos(), room.type());
                if (createBonus > 0) {
                    data.putInt("CreateBonusPct", createBonus);
                }
            }
        }

        private static Optional<RoomInstance> findRoomContaining(ServerLevel level, BlockPos pos) {
            BuildingSavedData saved = BuildingSavedData.get(level);
            // Access persisted rooms via reflection-free scan of known village rooms is in BuildingSavedData
            // Check nearest village's registered rooms by type
            Optional<VillageData> villageOpt = HearthServices.villagesOrStub().getNearestVillage(level, pos, 256);
            if (villageOpt.isEmpty()) {
                return Optional.empty();
            }
            var registry = HearthServices.buildingsOrStub();
            for (var type : com.hearthandcrown.api.model.RoomType.values()) {
                for (RoomInstance room : registry.getRooms(villageOpt.get().villageId(), type)) {
                    if (isInside(pos, room.minCorner(), room.maxCorner())) {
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

        @Override
        public ResourceLocation getUid() {
            return ROOM_INFO_UID;
        }
    }

    private enum RoomClientProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains("RoomType")) {
                return;
            }
            String status = data.getBoolean("Valid") ? "Valid" : "Unvalidated";
            tooltip.add(Component.literal("Building: " + data.getString("RoomType") + " (" + status + ")"));
            if (data.contains("VillageName")) {
                tooltip.add(Component.literal("Village: " + data.getString("VillageName")));
            }
            if (data.getInt("CreateBonusPct") > 0) {
                tooltip.add(Component.literal("Powered by Create +" + data.getInt("CreateBonusPct") + "%"));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return ROOM_INFO_UID;
        }
    }
}
