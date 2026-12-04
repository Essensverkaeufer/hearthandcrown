package com.hearthandcrown.core.net;

import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client-to-server request sent when opening the Town Ledger to refresh village data immediately.
 */
public record RequestVillageSnapshotPayload() implements CustomPacketPayload {
    public static final Type<RequestVillageSnapshotPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "request_village_snapshot"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RequestVillageSnapshotPayload> CODEC =
            StreamCodec.unit(new RequestVillageSnapshotPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
