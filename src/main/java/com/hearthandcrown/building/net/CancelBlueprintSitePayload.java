package com.hearthandcrown.building.net;

import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/**
 * Client-to-server request from the Town Ledger to cancel an active construction site (owner-only).
 */
public record CancelBlueprintSitePayload(UUID villageId, UUID siteId) implements CustomPacketPayload {

    public static final Type<CancelBlueprintSitePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "cancel_blueprint_site"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CancelBlueprintSitePayload> CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeUUID(p.villageId());
                        buf.writeUUID(p.siteId());
                    },
                    buf -> new CancelBlueprintSitePayload(buf.readUUID(), buf.readUUID())
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
