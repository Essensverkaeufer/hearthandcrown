package com.hearthandcrown.economy;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.core.village.VillageSavedData;
import com.hearthandcrown.economy.GuildContractLedger.Contract;
import com.hearthandcrown.economy.GuildContractLedger.Offer;
import com.hearthandcrown.economy.GuildContractLedger.Status;
import com.hearthandcrown.production.Storage;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@EventBusSubscriber(modid = "hearthandcrown")
public final class GuildExports {
    static final long TERM = 3 * 24_000L;
    static final long INTERVAL = 7 * 24_000L;
    private static final long SAMPLE_TICKS = 100;
    private static final int PRESTIGE = 1;

    public record ActiveContractSummary(ResourceLocation item, int amount, int emeralds, long remainingTicks) {}

    /** Read-only view for the ledger, with elapsed contracts hidden until the next server sample. */
    public static Optional<ActiveContractSummary> activeSummary(ServerLevel level, UUID village) {
        var overworld = level.getServer().overworld();
        return activeSummary(GuildContractLedger.get(overworld), village, overworld.getGameTime());
    }

    static Optional<ActiveContractSummary> activeSummary(GuildContractLedger ledger, UUID village, long now) {
        var contract = ledger.contract(village);
        if (contract == null || contract.status() != Status.ACTIVE || contract.deadline() <= now) {
            return Optional.empty();
        }
        var offer = contract.offer();
        return Optional.of(new ActiveContractSummary(BuiltInRegistries.ITEM.getKey(offer.item), offer.count,
                offer.emeralds, contract.deadline() - now));
    }

    private record Shipment(Storage stock, int slot, ItemStack stack) {}

    private GuildExports() {}

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        var level = event.getServer().overworld();
        long now = level.getGameTime();
        if (now % SAMPLE_TICKS == 0) {
            for (var village : VillageSavedData.get(level).allVillages()) {
                if (level.hasChunkAt(village.centerPos())) {
                    check(level, GuildContractLedger.get(level), village, now);
                }
            }
        }
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hcguild").executes(context -> {
            var source = context.getSource();
            var player = source.getPlayer();
            var level = source.getLevel();
            var villages = HearthServices.villagesOrStub();
            var village = player != null && level == level.getServer().overworld()
                    ? villages.getNearestVillage(level, player.blockPosition(), 256)
                    .filter(town -> villages.isMember(level, player, town.villageId())).orElse(null)
                    : null;
            if (village == null) {
                source.sendFailure(Component.translatable("hearthandcrown.guild.member_required"));
                return 0;
            }
            var contract = GuildContractLedger.get(level).contract(village.villageId());
            source.sendSuccess(() -> report(contract, level.getGameTime()), false);
            return 1;
        }));
    }

    static void check(ServerLevel level, GuildContractLedger ledger, VillageData village, long now) {
        UUID id = village.villageId();
        var contract = ledger.contract(id);
        if (contract != null && contract.status() == Status.ACTIVE) {
            if (now >= contract.deadline()) {
                ledger.put(id, new Contract(contract.offer(), contract.deadline(), Status.EXPIRED));
                notifyMembers(level, village, Component.translatable("hearthandcrown.guild.expired"));
                return;
            }
            var offer = contract.offer();
            if (village.treasuryEmeralds() <= Integer.MAX_VALUE - offer.emeralds
                    && village.prestige() <= Integer.MAX_VALUE - PRESTIGE
                    && deliver(level, village, offer)) {
                var completed = new Contract(offer, contract.deadline(), Status.FULFILLED);
                ledger.put(id, completed);
                notifyMembers(level, village, report(completed, now));
            }
            return;
        }

        if (contract != null && now - contract.deadline() < INTERVAL - TERM) {
            return;
        }
        if (WarehouseStock.inventories(level, id).isEmpty()) {
            return;
        }
        var offer = contract == null || contract.offer() == Offer.TOOLS ? Offer.BREAD : Offer.TOOLS;
        var issued = new Contract(offer, now + TERM, Status.ACTIVE);
        ledger.put(id, issued);
        notifyMembers(level, village, report(issued, now));
    }

    private static boolean deliver(ServerLevel level, VillageData village, Offer offer) {
        var shipments = new ArrayList<Shipment>();
        int remaining = offer.count;
        var requested = offer.item.getDefaultInstance();
        for (Storage inventory : WarehouseStock.inventories(level, village.villageId())) {
            for (int slot = 0; slot < inventory.getContainerSize() && remaining > 0; slot++) {
                if (!ItemStack.isSameItemSameComponents(inventory.getItem(slot), requested)) {
                    continue;
                }
                var stack = inventory.simulateExtraction(slot, remaining);
                if (ItemStack.isSameItemSameComponents(stack, requested) && stack.getCount() <= remaining) {
                    shipments.add(new Shipment(inventory, slot, stack.copy()));
                    remaining -= stack.getCount();
                }
            }
        }
        if (remaining > 0) {
            return false;
        }
        var removed = new ArrayList<Shipment>();
        for (var shipment : shipments) {
            var actual = shipment.stock().removeItem(shipment.slot(), shipment.stack().getCount());
            if (!actual.isEmpty()) {
                removed.add(new Shipment(shipment.stock(), shipment.slot(), actual));
            }
            if (!ItemStack.matches(actual, shipment.stack())) {
                restore(level, removed);
                return false;
            }
            shipment.stock().setChanged();
        }
        if (!VillageSavedData.get(level).grantReward(village.villageId(), offer.emeralds, PRESTIGE)) {
            restore(level, removed);
            return false;
        }
        return true;
    }

    private static void restore(ServerLevel level, List<Shipment> removed) {
        for (var shipment : removed.reversed()) {
            var stack = shipment.stock().restoreExtraction(shipment.slot(), shipment.stack());
            if (!stack.isEmpty()) {
                var pos = shipment.stock().getBlockPos();
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, stack);
            }
        }
    }

    private static Component report(Contract contract, long now) {
        if (contract == null) {
            return Component.translatable("hearthandcrown.guild.no_contract");
        }
        var offer = contract.offer();
        return switch (contract.status()) {
            case ACTIVE -> Component.translatable("hearthandcrown.guild.active", offer.count, offer.item.getDescription(),
                    offer.emeralds, Math.max(0, (contract.deadline() - now + 23_999) / 24_000));
            case FULFILLED -> Component.translatable("hearthandcrown.guild.fulfilled", offer.emeralds, PRESTIGE);
            case EXPIRED -> Component.translatable("hearthandcrown.guild.expired");
        };
    }

    private static void notifyMembers(ServerLevel level, VillageData village, Component message) {
        for (var player : level.players()) {
            if (village.memberPlayerIds().contains(player.getUUID())) {
                player.displayClientMessage(message, false);
            }
        }
    }
}
