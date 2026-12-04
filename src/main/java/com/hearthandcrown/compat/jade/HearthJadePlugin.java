package com.hearthandcrown.compat.jade;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.IVillagerProfile;
import com.hearthandcrown.building.RoomSignBlock;
import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Jade tooltip integration for Requirement Signs and TownVillagers.
 */
@WailaPlugin
public class HearthJadePlugin implements IWailaPlugin {
    public static final ResourceLocation ROOM_SIGN_UID =
            ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "room_sign");
    public static final ResourceLocation VILLAGER_UID =
            ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "villager_info");

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(RoomSignProvider.INSTANCE, RoomSignBlock.class);
        registration.registerEntityComponent(VillagerProvider.INSTANCE, Entity.class);
    }

    private enum RoomSignProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (accessor.getBlock() instanceof RoomSignBlock signBlock) {
                tooltip.add(Component.literal("Room: " + signBlock.getRoomType().name()));
                tooltip.add(Component.literal("Right-click sign to scan & validate"));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return ROOM_SIGN_UID;
        }
    }

    private enum VillagerProvider implements IEntityComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            Entity entity = accessor.getEntity();
            Optional<IVillagerProfile> profileOpt = HearthServices.villagerRegistryOrStub().getProfile(entity.getUUID());
            if (profileOpt.isEmpty()) {
                return;
            }
            IVillagerProfile profile = profileOpt.get();
            tooltip.add(Component.literal(profile.getFullName() + " [" + profile.getTier().name() + "]"));
            tooltip.add(Component.literal("Job: " + profile.getProfession().name()
                    + " (Lv." + profile.getSkillLevel(profile.getProfession()) + ")"));
            tooltip.add(Component.literal("Happiness: " + Math.round(profile.getHappiness()) + "%"));
            if (!profile.getTraits().isEmpty()) {
                String traits = profile.getTraits().stream()
                        .map(Enum::name)
                        .collect(Collectors.joining(", "));
                tooltip.add(Component.literal("Traits: " + traits));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return VILLAGER_UID;
        }
    }
}
