package com.hearthandcrown.villager.net;

import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server to client: everything the dialogue screen shows. Sent when a player talks to a villager
 * and again after every action, carrying the villager's reply in {@code line}.
 */
public record DialogueSnapshot(int entityId, String name, int profession, int tier, int mood, int bond,
                               String bondTier, Component line, int order, boolean canCommand,
                               boolean canAssign, boolean canTrade, boolean canMoveIn, boolean chattedToday, boolean giftedToday,
                               QuestState questState, Component questText) implements CustomPacketPayload {

    /** What the quest row of the screen offers. */
    public enum QuestState {
        NONE,
        /** This villager asked the player for items. */
        FETCH,
        /** This villager asked the player to carry an apology to someone else. */
        RECONCILE,
        /** Someone else asked the player to bring this villager an apology. */
        DELIVER
    }

    public static final Type<DialogueSnapshot> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "dialogue_snapshot"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DialogueSnapshot> CODEC =
            StreamCodec.of((buf, s) -> s.write(buf), DialogueSnapshot::read);

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(entityId);
        buf.writeUtf(name, 128);
        buf.writeVarInt(profession);
        buf.writeVarInt(tier);
        buf.writeVarInt(mood);
        buf.writeVarInt(bond);
        buf.writeUtf(bondTier, 32);
        ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, line);
        buf.writeVarInt(order);
        buf.writeBoolean(canCommand);
        buf.writeBoolean(canAssign);
        buf.writeBoolean(canTrade);
        buf.writeBoolean(canMoveIn);
        buf.writeBoolean(chattedToday);
        buf.writeBoolean(giftedToday);
        buf.writeEnum(questState);
        ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, questText);
    }

    private static DialogueSnapshot read(RegistryFriendlyByteBuf buf) {
        return new DialogueSnapshot(buf.readVarInt(), buf.readUtf(128), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarInt(), buf.readUtf(32),
                ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf), buf.readVarInt(), buf.readBoolean(),
                buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readEnum(QuestState.class),
                ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
