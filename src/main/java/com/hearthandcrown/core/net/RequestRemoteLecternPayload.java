package com.hearthandcrown.core.net;

import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client-to-server request to open the Town Hall Lectern remotely using the Mayor's Signet.
 */
public record RequestRemoteLecternPayload() implements CustomPacketPayload {

    public static final Type<RequestRemoteLecternPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "request_remote_lectern"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RequestRemoteLecternPayload> CODEC =
            StreamCodec.unit(new RequestRemoteLecternPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
