package com.hearthandcrown.building.net;

import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.BlueprintManager;
import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * Server-to-client sync of data-driven {@link BlueprintManager.BlueprintDefinition} catalog.
 */
public record BlueprintCatalogPayload(List<BlueprintManager.BlueprintDefinition> catalog) implements CustomPacketPayload {

    public static final Type<BlueprintCatalogPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "blueprint_catalog"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BlueprintCatalogPayload> CODEC =
            StreamCodec.of((buf, p) -> p.write(buf), BlueprintCatalogPayload::read);

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(catalog.size());
        for (BlueprintManager.BlueprintDefinition bp : catalog) {
            buf.writeResourceLocation(bp.id());
            buf.writeUtf(bp.displayName(), 64);
            buf.writeEnum(bp.roomType());
            buf.writeVarInt(bp.tier());
            buf.writeVarInt(bp.width());
            buf.writeVarInt(bp.height());
            buf.writeVarInt(bp.depth());
        }
    }

    public static BlueprintCatalogPayload read(RegistryFriendlyByteBuf buf) {
        int count = buf.readVarInt();
        List<BlueprintManager.BlueprintDefinition> list = new ArrayList<>(Math.min(count, 256));
        for (int i = 0; i < count; i++) {
            list.add(new BlueprintManager.BlueprintDefinition(
                    buf.readResourceLocation(),
                    buf.readUtf(64),
                    buf.readEnum(RoomType.class),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt()
            ));
        }
        return new BlueprintCatalogPayload(List.copyOf(list));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
