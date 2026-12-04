package com.hearthandcrown.building.net;

import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/**
 * Client-to-server request to assign a selected villager's home bed to the clicked HOUSE room.
 */
public record AssignVillagerHomePayload(UUID villagerId, BlockPos targetPos) implements CustomPacketPayload {

    public static final Type<AssignVillagerHomePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "assign_villager_home"));

    public static final StreamCodec<RegistryFriendlyByteBuf, AssignVillagerHomePayload> CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeUUID(p.villagerId());
                        buf.writeBlockPos(p.targetPos());
                    },
                    buf -> new AssignVillagerHomePayload(buf.readUUID(), buf.readBlockPos())
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
