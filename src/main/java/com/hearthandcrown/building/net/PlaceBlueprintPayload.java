package com.hearthandcrown.building.net;

import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client-to-server request to queue a blueprint construction site in RTS mode (#93).
 */
public record PlaceBlueprintPayload(
        ResourceLocation blueprintId,
        BlockPos origin,
        int rotationSteps
) implements CustomPacketPayload {

    public static final Type<PlaceBlueprintPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "place_blueprint"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PlaceBlueprintPayload> CODEC =
            StreamCodec.of((buf, p) -> p.write(buf), PlaceBlueprintPayload::read);

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(blueprintId);
        buf.writeBlockPos(origin);
        buf.writeVarInt(rotationSteps);
    }

    public static PlaceBlueprintPayload read(RegistryFriendlyByteBuf buf) {
        return new PlaceBlueprintPayload(buf.readResourceLocation(), buf.readBlockPos(), buf.readVarInt());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
