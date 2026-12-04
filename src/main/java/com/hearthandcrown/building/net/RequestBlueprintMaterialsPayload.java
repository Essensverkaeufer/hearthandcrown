package com.hearthandcrown.building.net;

import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client-to-server request for real blueprint material counts and warehouse stock (#137).
 */
public record RequestBlueprintMaterialsPayload(ResourceLocation blueprintId) implements CustomPacketPayload {
    public static final Type<RequestBlueprintMaterialsPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "request_blueprint_materials"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RequestBlueprintMaterialsPayload> CODEC =
            StreamCodec.of((buf, p) -> buf.writeResourceLocation(p.blueprintId()),
                    buf -> new RequestBlueprintMaterialsPayload(buf.readResourceLocation()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
