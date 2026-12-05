package com.hearthandcrown.core.net;

import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Server-to-client snapshot for the Town Hall Lectern management screen.
 */
public record LecternSnapshotPayload(
        UUID villageId,
        BlockPos lecternPos,
        String villageName,
        int treasuryEmeralds,
        int radius,
        int maxRadius,
        int upgradeCost,
        boolean isOwner,
        boolean isOfficer,
        boolean isMember,
        String nearestCandidateName,
        List<MemberInfo> members,
        List<JoinRequestInfo> pendingRequests,
        boolean visitorAccessAllowed
) implements CustomPacketPayload {

    public LecternSnapshotPayload(UUID villageId, BlockPos lecternPos, String villageName,
                                  int treasuryEmeralds, int radius, int maxRadius, int upgradeCost,
                                  boolean isOwner, boolean isOfficer, boolean isMember,
                                  String nearestCandidateName, List<MemberInfo> members,
                                  List<JoinRequestInfo> pendingRequests) {
        this(villageId, lecternPos, villageName, treasuryEmeralds, radius, maxRadius, upgradeCost,
                isOwner, isOfficer, isMember, nearestCandidateName, members, pendingRequests, false);
    }

    public LecternSnapshotPayload(UUID villageId, BlockPos lecternPos, String villageName,
                                  int treasuryEmeralds, boolean isOwner, boolean isMember,
                                  String nearestCandidateName, List<MemberInfo> members) {
        this(villageId, lecternPos, villageName, treasuryEmeralds, 128, 192, 32,
                isOwner, false, isMember, nearestCandidateName, members, List.of(), false);
    }

    public record MemberInfo(UUID playerId, String name, boolean owner, boolean officer) {
        public MemberInfo(UUID playerId, String name, boolean owner) {
            this(playerId, name, owner, false);
        }
    }

    public record JoinRequestInfo(UUID playerId, String name) {
    }

    public static final Type<LecternSnapshotPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "lectern_snapshot"));

    public static final StreamCodec<RegistryFriendlyByteBuf, LecternSnapshotPayload> CODEC =
            StreamCodec.of((buf, p) -> p.write(buf), LecternSnapshotPayload::read);

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeUUID(villageId);
        buf.writeBlockPos(lecternPos);
        buf.writeUtf(villageName, 64);
        buf.writeVarInt(treasuryEmeralds);
        buf.writeVarInt(radius);
        buf.writeVarInt(maxRadius);
        buf.writeVarInt(upgradeCost);
        buf.writeBoolean(isOwner);
        buf.writeBoolean(isOfficer);
        buf.writeBoolean(isMember);
        buf.writeUtf(nearestCandidateName, 64);
        buf.writeVarInt(members.size());
        for (MemberInfo m : members) {
            buf.writeUUID(m.playerId());
            buf.writeUtf(m.name(), 64);
            buf.writeBoolean(m.owner());
            buf.writeBoolean(m.officer());
        }
        buf.writeVarInt(pendingRequests.size());
        for (JoinRequestInfo r : pendingRequests) {
            buf.writeUUID(r.playerId());
            buf.writeUtf(r.name(), 64);
        }
        buf.writeBoolean(visitorAccessAllowed);
    }

    public static LecternSnapshotPayload read(RegistryFriendlyByteBuf buf) {
        UUID vid = buf.readUUID();
        BlockPos pos = buf.readBlockPos();
        String name = buf.readUtf(64);
        int treasury = buf.readVarInt();
        int radius = buf.readVarInt();
        int maxRadius = buf.readVarInt();
        int upgradeCost = buf.readVarInt();
        boolean isOwner = buf.readBoolean();
        boolean isOfficer = buf.readBoolean();
        boolean isMember = buf.readBoolean();
        String candidate = buf.readUtf(64);
        int count = buf.readVarInt();
        List<MemberInfo> list = new ArrayList<>(Math.min(count, 64));
        for (int i = 0; i < count; i++) {
            list.add(new MemberInfo(buf.readUUID(), buf.readUtf(64), buf.readBoolean(), buf.readBoolean()));
        }
        int reqCount = buf.readVarInt();
        List<JoinRequestInfo> reqs = new ArrayList<>(Math.min(reqCount, 64));
        for (int i = 0; i < reqCount; i++) {
            reqs.add(new JoinRequestInfo(buf.readUUID(), buf.readUtf(64)));
        }
        boolean visitorAccess = buf.readBoolean();
        return new LecternSnapshotPayload(vid, pos, name, treasury, radius, maxRadius, upgradeCost,
                isOwner, isOfficer, isMember, candidate, List.copyOf(list), List.copyOf(reqs), visitorAccess);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
