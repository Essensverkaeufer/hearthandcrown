package com.hearthandcrown.building.net;

import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * Server-to-client blueprint material breakdown paired with current warehouse stock (#137).
 */
public record BlueprintMaterialsPayload(
        ResourceLocation blueprintId,
        List<MaterialEntry> materials
) implements CustomPacketPayload {

    public record MaterialEntry(String itemName, int needed, int inWarehouse) {
        public boolean hasEnough() {
            return inWarehouse >= needed;
        }
    }

    public static final Type<BlueprintMaterialsPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "blueprint_materials"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BlueprintMaterialsPayload> CODEC =
            StreamCodec.of((buf, p) -> p.write(buf), BlueprintMaterialsPayload::read);

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(blueprintId);
        buf.writeVarInt(materials.size());
        for (MaterialEntry m : materials) {
            buf.writeUtf(m.itemName(), 64);
            buf.writeVarInt(m.needed());
            buf.writeVarInt(m.inWarehouse());
        }
    }

    public static BlueprintMaterialsPayload read(RegistryFriendlyByteBuf buf) {
        ResourceLocation id = buf.readResourceLocation();
        int count = buf.readVarInt();
        List<MaterialEntry> list = new ArrayList<>(Math.min(count, 64));
        for (int i = 0; i < count; i++) {
            list.add(new MaterialEntry(buf.readUtf(64), buf.readVarInt(), buf.readVarInt()));
        }
        return new BlueprintMaterialsPayload(id, List.copyOf(list));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
