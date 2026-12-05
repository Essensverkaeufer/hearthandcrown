package com.hearthandcrown.worldsim;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.core.village.VillageSavedData;
import com.hearthandcrown.worldsim.InsuranceLedger.Cause;
import com.hearthandcrown.worldsim.InsuranceLedger.Payout;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Comparator;
import java.util.UUID;

@EventBusSubscriber(modid = "hearthandcrown")
public final class DisasterInsurance {
    static final int FIRE_REPAIR_DELAY = 80;
    private static final int FIRE_BLOCK_LIMIT = 3;

    private DisasterInsurance() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hcinsurance")
                .executes(context -> report(context, false))
                .then(Commands.literal("history").executes(context -> report(context, true)))
                .then(Commands.literal("on").executes(context -> configure(context, true)))
                .then(Commands.literal("off").executes(context -> configure(context, false))));
    }

    private static int configure(CommandContext<CommandSourceStack> context, boolean enabled) {
        var source = context.getSource();
        var village = memberVillage(source);
        var level = source.getLevel();
        if (village == null || !VillageSavedData.get(level).canSpendTreasury(village.villageId(),
                source.getPlayer().getUUID())) {
            source.sendFailure(Component.translatable("hearthandcrown.insurance.officer_required"));
            return 0;
        }
        InsuranceLedger.get(level).setEnabled(village.villageId(), enabled);
        source.sendSuccess(() -> status(enabled), false);
        return 1;
    }

    private static int report(CommandContext<CommandSourceStack> context, boolean history) {
        var source = context.getSource();
        var village = memberVillage(source);
        if (village == null) {
            source.sendFailure(Component.translatable("hearthandcrown.insurance.member_required"));
            return 0;
        }
        var policy = InsuranceLedger.get(source.getLevel()).policies.get(village.villageId());
        if (!history) {
            source.sendSuccess(() -> status(policy != null && policy.enabled), false);
        } else if (policy == null || policy.payouts.isEmpty()) {
            source.sendSuccess(() -> Component.translatable("hearthandcrown.insurance.empty_history"), false);
        } else {
            for (var payout : policy.payouts.reversed()) {
                source.sendSuccess(() -> Component.translatable("hearthandcrown.insurance.history", payout.day(),
                        cause(payout.cause()), payout.emeralds()), false);
            }
        }
        return 1;
    }

    private static VillageData memberVillage(CommandSourceStack source) {
        var player = source.getPlayer();
        var level = source.getLevel();
        if (player == null || level != level.getServer().overworld()) {
            return null;
        }
        var villages = HearthServices.villagesOrStub();
        return villages.getNearestVillage(level, player.blockPosition(), 256)
                .filter(village -> villages.isMember(level, player, village.villageId())).orElse(null);
    }

    private static Component status(boolean enabled) {
        return Component.translatable(enabled ? "hearthandcrown.insurance.enabled" : "hearthandcrown.insurance.disabled");
    }

    private static Component cause(Cause cause) {
        return Component.translatable("hearthandcrown.insurance." + cause.key);
    }

    static void fundFire(ServerLevel level, VillageData village) {
        var ledger = InsuranceLedger.get(level);
        var policy = ledger.policies.get(village.villageId());
        if (policy == null) {
            return;
        }
        // An unfunded new fire must not inherit work queued for a prior fire.
        if (policy.fireRepairDue >= 0) {
            policy.fireRepairDue = -1;
            ledger.setDirty();
        }
        long now = level.getGameTime();
        if (fund(level, village, Cause.FIRE, now)) {
            policy.fireRepairDue = now + FIRE_REPAIR_DELAY;
        }
    }

    static boolean fund(ServerLevel level, VillageData village, Cause cause, long incident) {
        var ledger = InsuranceLedger.get(level);
        UUID id = village.villageId();
        var policy = ledger.policies.get(id);
        if (policy == null || !policy.enabled || policy.covered(cause, incident)) {
            return false;
        }
        var towns = VillageSavedData.get(level);
        if (towns.getVillage(id).map(VillageData::treasuryEmeralds).orElse(0) < cause.cost) {
            return false;
        }
        if (towns.withdrawEmeralds(id, cause.cost) != cause.cost) {
            return false;
        }
        var payout = new Payout(cause, incident, level.getDayTime() / 24_000L, cause.cost);
        ledger.record(policy, payout);
        var message = Component.translatable("hearthandcrown.insurance.paid", cause(cause), cause.cost);
        for (var player : level.players()) {
            if (village.memberPlayerIds().contains(player.getUUID())) {
                player.displayClientMessage(message, false);
            }
        }
        return true;
    }

    static void repairFires(ServerLevel level, DisasterLedger disasters, long now) {
        var insurance = InsuranceLedger.get(level);
        for (var entry : insurance.policies.entrySet()) {
            var policy = entry.getValue();
            if (policy.fireRepairDue < 0 || now < policy.fireRepairDue) {
                continue;
            }
            var origin = disasters.fires.get(entry.getKey());
            if (origin != null && !level.hasChunkAt(origin)) {
                continue;
            }
            if (origin != null) {
                VillageDisasters.firePositions(level, origin).stream()
                        .sorted(Comparator.comparingDouble(origin::distSqr)).limit(FIRE_BLOCK_LIMIT)
                        .forEach(pos -> level.removeBlock(pos, false));
            }
            policy.fireRepairDue = -1;
            insurance.setDirty();
        }
    }

    static boolean floodCovered(InsuranceLedger ledger, UUID village, long incident) {
        var policy = ledger.policies.get(village);
        return policy != null && policy.covered(Cause.FLOOD, incident);
    }
}
