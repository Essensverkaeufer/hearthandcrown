package com.hearthandcrown.compat.jade;

import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.block.TownHallLecternBlock;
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

/**
 * Optional Jade integration providing server-synced tooltips for TownVillagers,
 * Town Hall Lecterns, and any block inside a registered village room.
 */
@WailaPlugin
public class HearthJadePlugin implements IWailaPlugin {
    public static final ResourceLocation ROOM_INFO_UID =
            ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "room_info");
    public static final ResourceLocation LECTERN_INFO_UID =
            ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "lectern_info");
    public static final ResourceLocation VILLAGER_UID =
            ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "villager_info");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerEntityDataProvider(VillagerServerData.INSTANCE, Entity.class);
        registration.registerBlockDataProvider(RoomServerData.INSTANCE, Block.class);
        registration.registerBlockDataProvider(LecternServerData.INSTANCE, TownHallLecternBlock.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(RoomClientProvider.INSTANCE, Block.class);
        registration.registerBlockComponent(LecternClientProvider.INSTANCE, TownHallLecternBlock.class);
        registration.registerEntityComponent(VillagerClientProvider.INSTANCE, Entity.class);
    }

    private enum VillagerServerData implements IServerDataProvider<EntityAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, EntityAccessor accessor) {
            JadeVillagerData.appendServerData(data, accessor.getEntity(), accessor.getPlayer());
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
            for (Component line : JadeVillagerData.buildTooltipLines(accessor.getServerData())) {
                tooltip.add(line);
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
            if (accessor.getLevel() instanceof ServerLevel serverLevel) {
                JadeRoomData.appendServerData(data, serverLevel, accessor.getPosition(), accessor.getBlock());
            }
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
            for (Component line : JadeRoomData.buildTooltipLines(accessor.getServerData())) {
                tooltip.add(line);
            }
        }

        @Override
        public ResourceLocation getUid() {
            return ROOM_INFO_UID;
        }
    }

    private enum LecternServerData implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getLevel() instanceof ServerLevel serverLevel) {
                JadeLecternData.appendServerData(data, serverLevel, accessor.getPosition(), accessor.getBlock());
            }
        }

        @Override
        public ResourceLocation getUid() {
            return LECTERN_INFO_UID;
        }
    }

    private enum LecternClientProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            for (Component line : JadeLecternData.buildTooltipLines(accessor.getServerData())) {
                tooltip.add(line);
            }
        }

        @Override
        public ResourceLocation getUid() {
            return LECTERN_INFO_UID;
        }
    }
}
