package com.hearthandcrown.villager.net;

import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client to server: a button pressed on the dialogue screen. {@code arg} is the profession for ASSIGN. */
public record DialogueAction(int entityId, Kind kind, int arg) implements CustomPacketPayload {

    public enum Kind { CHAT, GIFT, FOLLOW, GUARD, RELEASE, ASSIGN, TURN_IN, APOLOGY, TRADE, MOVE_IN, EQUIP }

    public static final Type<DialogueAction> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "dialogue_action"));

    public static final StreamCodec<FriendlyByteBuf, DialogueAction> CODEC = StreamCodec.of(
            (buf, a) -> {
                buf.writeVarInt(a.entityId);
                buf.writeEnum(a.kind);
                buf.writeVarInt(a.arg);
            },
            buf -> new DialogueAction(buf.readVarInt(), buf.readEnum(Kind.class), buf.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
