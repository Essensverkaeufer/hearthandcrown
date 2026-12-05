package com.hearthandcrown.core.net;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.api.model.VillageRole;
import com.hearthandcrown.compat.CuriosCompat;
import com.hearthandcrown.core.HearthConfig;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Registers and handles Town Hall Lectern S2C/C2S payloads (#89).
 */
public final class LecternNetwork {
    private static final double REACH_SQR = 10 * 10;

    private LecternNetwork() {
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(LecternSnapshotPayload.TYPE, LecternSnapshotPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() ->
                        com.hearthandcrown.client.TownHallLecternScreen.openOrUpdate(payload)));
        registrar.playToServer(LecternActionPayload.TYPE, LecternActionPayload.CODEC, LecternNetwork::onAction);
        registrar.playToServer(RequestRemoteLecternPayload.TYPE, RequestRemoteLecternPayload.CODEC,
                LecternNetwork::onRequestRemote);
    }

    private static void onRequestRemote(RequestRemoteLecternPayload payload, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (!CuriosCompat.hasMayorsSignet(player)) {
            player.displayClientMessage(
                    Component.literal("Equip Mayor's Signet (Curios or offhand) to open Lectern remotely."), true);
            return;
        }
        Optional<VillageData> villageOpt = HearthServices.villagesOrStub()
                .getNearestVillage(level, player.blockPosition(), VillageSavedData.DEFAULT_RADIUS);
        if (villageOpt.isEmpty() || !villageOpt.get().memberPlayerIds().contains(player.getUUID())) {
            player.displayClientMessage(Component.literal("Must be inside your own village."), true);
            return;
        }
        open(player, villageOpt.get().centerPos(), villageOpt.get());
    }

    public static void open(ServerPlayer player, BlockPos lecternPos, VillageData village) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (player.connection.hasChannel(LecternSnapshotPayload.TYPE)) player.connection.send(buildSnapshot(level, player, lecternPos, village));
    }

    private static void onAction(LecternActionPayload action, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        boolean remote = CuriosCompat.hasMayorsSignet(player);
        if (!remote && player.blockPosition().distSqr(action.lecternPos()) > REACH_SQR) {
            return;
        }

        VillageSavedData data = VillageSavedData.get(level);
        Optional<VillageData> villageOpt = data.getVillage(action.villageId());
        if (villageOpt.isEmpty()) {
            return;
        }
        VillageData village = villageOpt.get();
        UUID actorId = player.getUUID();
        boolean isMember = data.canDepositTreasury(village.villageId(), actorId);
        boolean canManage = data.canSpendTreasury(village.villageId(), actorId);
        boolean isOwner = data.isOwner(village.villageId(), actorId);

        switch (action.kind()) {
            case RENAME -> {
                if (isOwner) {
                    data.renameVillage(village.villageId(), action.textArg());
                }
            }
            case DEPOSIT_1 -> depositFromPlayer(player, data, village.villageId(), 1, isMember);
            case DEPOSIT_16 -> depositFromPlayer(player, data, village.villageId(), 16, isMember);
            case WITHDRAW_1 -> withdrawToPlayer(player, data, village.villageId(), 1, canManage);
            case WITHDRAW_16 -> withdrawToPlayer(player, data, village.villageId(), 16, canManage);
            case INVITE_NEAREST -> {
                if (data.canInvite(village.villageId(), actorId)) {
                    findNearestNonMember(level, player, village)
                            .ifPresent(cand -> data.addMember(village.villageId(), cand.getUUID()));
                }
            }
            case KICK -> {
                if (isOwner) {
                    data.removeMember(village.villageId(), action.targetPlayerId());
                }
            }
            case EXPAND_RADIUS -> {
                if (canManage && data.tryExpandRadius(
                        village.villageId(),
                        HearthConfig.radiusUpgradeStep(),
                        HearthConfig.maxVillageRadius(),
                        HearthConfig.radiusUpgradeCost())) {
                    VillageNetwork.sendSnapshot(player);
                }
            }
            case ACCEPT_JOIN -> {
                if (data.canAcceptJoinRequests(village.villageId(), actorId)) {
                    data.acceptJoinRequest(village.villageId(), action.targetPlayerId(), level.getGameTime());
                }
            }
            case DENY_JOIN -> {
                if (data.canAcceptJoinRequests(village.villageId(), actorId)) {
                    data.denyJoinRequest(village.villageId(), action.targetPlayerId());
                }
            }
            case PROMOTE_OFFICER -> {
                if (isOwner) {
                    data.setOfficer(village.villageId(), actorId, action.targetPlayerId(), true);
                }
            }
            case DEMOTE_OFFICER -> {
                if (isOwner) {
                    data.setOfficer(village.villageId(), actorId, action.targetPlayerId(), false);
                }
            }
            case TOGGLE_VISITOR_ACCESS -> {
                if (canManage) {
                    data.setVisitorAccessAllowed(village.villageId(), actorId,
                            !data.isVisitorAccessAllowed(village.villageId()));
                }
            }
        }

        data.getVillage(village.villageId())
                .filter(updated -> player.connection.hasChannel(LecternSnapshotPayload.TYPE))
                .ifPresent(updated -> player.connection.send(buildSnapshot(level, player, action.lecternPos(), updated)));
    }

    private static void depositFromPlayer(ServerPlayer player, VillageSavedData data, UUID villageId, int maxCount, boolean isMember) {
        if (!isMember) {
            return;
        }
        int remaining = maxCount;
        int deposited = 0;
        for (int i = 0; i < player.getInventory().getContainerSize() && remaining > 0; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(Items.EMERALD)) {
                int take = Math.min(remaining, stack.getCount());
                stack.shrink(take);
                remaining -= take;
                deposited += take;
            }
        }
        if (deposited > 0) {
            data.depositEmeralds(villageId, deposited);
        }
    }

    private static void withdrawToPlayer(ServerPlayer player, VillageSavedData data, UUID villageId, int requested, boolean isMember) {
        if (!isMember) {
            return;
        }
        int taken = data.withdrawEmeralds(villageId, requested);
        if (taken > 0) {
            ItemStack emeralds = new ItemStack(Items.EMERALD, taken);
            if (!player.getInventory().add(emeralds)) {
                player.drop(emeralds, false);
            }
        }
    }

    private static Optional<ServerPlayer> findNearestNonMember(ServerLevel level, ServerPlayer actor, VillageData village) {
        ServerPlayer best = null;
        double bestDist = 32.0 * 32.0;
        for (ServerPlayer p : level.players()) {
            if (!p.getUUID().equals(actor.getUUID())
                    && !village.memberPlayerIds().contains(p.getUUID())
                    && p.distanceToSqr(actor) < bestDist) {
                bestDist = p.distanceToSqr(actor);
                best = p;
            }
        }
        return Optional.ofNullable(best);
    }

    private static LecternSnapshotPayload buildSnapshot(ServerLevel level, ServerPlayer viewer,
                                                        BlockPos lecternPos, VillageData village) {
        VillageSavedData data = VillageSavedData.get(level);
        List<LecternSnapshotPayload.MemberInfo> members = new ArrayList<>();
        for (UUID id : village.memberPlayerIds()) {
            ServerPlayer online = level.getServer().getPlayerList().getPlayer(id);
            String name = online != null ? online.getName().getString() : id.toString().substring(0, 8);
            VillageRole role = data.getRole(village.villageId(), id);
            members.add(new LecternSnapshotPayload.MemberInfo(
                    id, name, role == VillageRole.OWNER, role == VillageRole.OFFICER));
        }
        String candidate = findNearestNonMember(level, viewer, village)
                .map(p -> p.getName().getString())
                .orElse("");
        VillageRole viewerRole = data.getRole(village.villageId(), viewer.getUUID());
        boolean canManage = viewerRole.isAtLeast(VillageRole.OFFICER);
        List<LecternSnapshotPayload.JoinRequestInfo> pending = canManage
                ? data.getPendingRequests(village.villageId(), level.getGameTime()).stream()
                        .map(r -> new LecternSnapshotPayload.JoinRequestInfo(r.playerId(), r.playerName()))
                        .toList()
                : List.of();
        return new LecternSnapshotPayload(
                village.villageId(),
                lecternPos,
                village.name(),
                village.treasuryEmeralds(),
                data.getRadius(village.villageId()),
                HearthConfig.maxVillageRadius(),
                HearthConfig.radiusUpgradeCost(),
                viewerRole == VillageRole.OWNER,
                viewerRole == VillageRole.OFFICER,
                viewerRole.isAtLeast(VillageRole.MEMBER),
                candidate,
                List.copyOf(members),
                pending,
                data.isVisitorAccessAllowed(village.villageId())
        );
    }
}
