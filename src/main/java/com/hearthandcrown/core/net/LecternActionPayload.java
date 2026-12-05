package com.hearthandcrown.core.net;

import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/**
 * Client-to-server action sent from the Town Hall Lectern screen.
 */
public record LecternActionPayload(
        UUID villageId,
        BlockPos lecternPos,
        ActionKind kind,
        String textArg,
        UUID targetPlayerId
) implements CustomPacketPayload {

    public enum ActionKind {
        RENAME,
        DEPOSIT_1,
        DEPOSIT_16,
        WITHDRAW_1,
        WITHDRAW_16,
        INVITE_NEAREST,
        KICK,
        EXPAND_RADIUS,
        ACCEPT_JOIN,
        DENY_JOIN,
        PROMOTE_OFFICER,
        DEMOTE_OFFICER,
        TOGGLE_VISITOR_ACCESS
    }

    public static final Type<LecternActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "lectern_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, LecternActionPayload> CODEC =
            StreamCodec.of((buf, p) -> p.write(buf), LecternActionPayload::read);

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeUUID(villageId);
        buf.writeBlockPos(lecternPos);
        buf.writeEnum(kind);
        buf.writeUtf(textArg == null ? "" : textArg, 64);
        buf.writeUUID(targetPlayerId == null ? new UUID(0L, 0L) : targetPlayerId);
    }

    public static LecternActionPayload read(RegistryFriendlyByteBuf buf) {
        return new LecternActionPayload(
                buf.readUUID(),
                buf.readBlockPos(),
                buf.readEnum(ActionKind.class),
                buf.readUtf(64),
                buf.readUUID()
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
