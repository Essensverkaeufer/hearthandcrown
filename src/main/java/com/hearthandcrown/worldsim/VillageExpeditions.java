package com.hearthandcrown.worldsim;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.IVillagerProfile;
import com.hearthandcrown.api.model.VillageData;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/** Runs charter expeditions without leaving active entities in unloaded chunks. */
@EventBusSubscriber(modid = "hearthandcrown")
public final class VillageExpeditions {
    private static final ResourceLocation CHARTER = id("town_charter");
    private static final ResourceLocation RECRUIT = id("town_villager");
    private static final double DEPARTURE_RANGE = 24 * 24;

    private VillageExpeditions() {}

    enum Destination {
        RUINS(24_000, 0.12f), CAVERNS(36_000, 0.10f), COAST(18_000, 0.20f);

        final long ticks;
        final float recruitChance;

        Destination(long ticks, float recruitChance) {
            this.ticks = ticks;
            this.recruitChance = recruitChance;
        }

        String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        var command = Commands.literal("hcexpedition");
        var send = Commands.literal("send");
        for (Destination destination : Destination.values()) {
            send.then(destinationCommand(destination));
        }
        command.then(send)
                .then(Commands.literal("status").executes(context -> status(context.getSource())))
                .then(Commands.literal("claim").executes(context -> claim(context.getSource())));
        event.getDispatcher().register(command);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> destinationCommand(Destination destination) {
        return Commands.literal(destination.key())
                .then(Commands.argument("size", IntegerArgumentType.integer(2, 5))
                        .executes(context -> send(context.getSource(), destination,
                                IntegerArgumentType.getInteger(context, "size"))));
    }

    private static int send(CommandSourceStack source, Destination destination, int count) {
        var village = charterVillage(source);
        if (village.isEmpty()) {
            return fail(source, "Hold the Town Charter near your village center.");
        }
        var level = source.getLevel();
        VillageData town = village.orElseThrow();
        var ledger = ExpeditionLedger.get(level);
        if (ledger.parties.containsKey(town.villageId())) {
            return fail(source, "This village already has an expedition or unclaimed expedition goods.");
        }
        var party = depart(level, town, destination, count);
        if (party.isEmpty()) {
            return fail(source, "Gather enough adult villagers near the village center.");
        }
        source.sendSuccess(() -> Component.literal("Sent " + count + " villagers to the " + destination.key() + "."), false);
        return count;
    }

    static Optional<ExpeditionLedger.Party> depart(ServerLevel level, VillageData town, Destination destination,
                                                   int count) {
        ExpeditionLedger ledger = ExpeditionLedger.get(level);
        if (count < 2 || count > 5 || ledger.parties.containsKey(town.villageId())) {
            return Optional.empty();
        }
        var registry = HearthServices.villagerRegistryOrStub();
        var candidates = registry.getVillagers(town.villageId()).stream()
                .map(IVillagerProfile::getVillagerId).filter(id -> !registry.isAway(id))
                .map(id -> registry.findLoadedEntity(level, id).orElse(null))
                .filter(entity -> entity instanceof LivingEntity living && living.isAlive() && !living.isBaby()
                        && !living.isPassenger() && !living.isVehicle()
                        && living.distanceToSqr(town.centerPos().getCenter()) <= DEPARTURE_RANGE)
                .sorted(Comparator.comparingDouble(entity -> entity.distanceToSqr(town.centerPos().getCenter())))
                .limit(count).toList();
        if (candidates.size() != count) {
            return Optional.empty();
        }

        List<CompoundTag> snapshots = new ArrayList<>();
        for (Entity entity : candidates) {
            var snapshot = new CompoundTag();
            if (!entity.save(snapshot)) {
                return Optional.empty();
            }
            snapshots.add(snapshot);
        }
        UUID id = UUID.randomUUID();
        var rewards = rewards(level, destination, id.getLeastSignificantBits());
        var party = new ExpeditionLedger.Party(id, town.villageId(), destination.key(),
                level.getGameTime() + destination.ticks, snapshots, rewards,
                level.getRandom().nextFloat() < destination.recruitChance, false);
        ledger.parties.put(town.villageId(), party);
        ledger.setDirty();
        for (Entity entity : candidates) {
            registry.setAway(entity.getUUID(), true);
            entity.discard();
        }
        return Optional.of(party);
    }

    private static List<ItemStack> rewards(ServerLevel level, Destination destination, long seed) {
        var key = ResourceKey.create(Registries.LOOT_TABLE, id("expeditions/" + destination.key()));
        var table = level.getServer().reloadableRegistries().getLootTable(key);
        return table.getRandomItems(new LootParams.Builder(level).create(LootContextParamSets.EMPTY), seed);
    }

    private static int claim(CommandSourceStack source) {
        var town = charterVillage(source);
        if (town.isEmpty()) {
            return fail(source, "Hold the Town Charter near your village center.");
        }
        var ledger = ExpeditionLedger.get(source.getLevel());
        var party = ledger.parties.get(town.orElseThrow().villageId());
        if (party == null || !party.returned) {
            return fail(source, "There are no returned expedition goods.");
        }
        var player = source.getPlayer();
        if (player == null) {
            return 0;
        }
        int delivered = 0;
        for (ItemStack stack : party.rewards) {
            int before = stack.getCount();
            player.getInventory().add(stack);
            delivered += before - stack.getCount();
        }
        party.rewards.removeIf(ItemStack::isEmpty);
        if (party.rewards.isEmpty()) {
            ledger.parties.remove(party.village);
        }
        ledger.setDirty();
        int total = delivered;
        source.sendSuccess(() -> Component.literal("Collected " + total + " expedition items."
                + (party.rewards.isEmpty() ? "" : " The remaining goods are held for you.")), false);
        return delivered;
    }

    private static int status(CommandSourceStack source) {
        var town = charterVillage(source);
        if (town.isEmpty()) {
            return fail(source, "Hold the Town Charter near your village center.");
        }
        var party = ExpeditionLedger.get(source.getLevel()).parties.get(town.orElseThrow().villageId());
        if (party == null) {
            source.sendSuccess(() -> Component.literal("No active expedition."), false);
            return 0;
        }
        long seconds = Math.max(0, (party.arrival - source.getLevel().getGameTime() + 19) / 20);
        source.sendSuccess(() -> Component.literal(party.returned
                ? "The " + party.destination + " expedition has returned. Use /hcexpedition claim."
                : "Traveling to " + party.destination + " · " + seconds + " seconds until return."), false);
        return 1;
    }

    private static Optional<VillageData> charterVillage(CommandSourceStack source) {
        var player = source.getPlayer();
        if (player == null || source.getLevel() != source.getServer().overworld()) {
            return Optional.empty();
        }
        Item charter = BuiltInRegistries.ITEM.get(CHARTER);
        if (!player.getMainHandItem().is(charter) && !player.getOffhandItem().is(charter)) {
            return Optional.empty();
        }
        var villages = HearthServices.villagesOrStub();
        return villages.getNearestVillage(source.getLevel(), player.blockPosition(), 24)
                .filter(village -> villages.isMember(source.getLevel(), player, village.villageId()));
    }

    private static int fail(CommandSourceStack source, String text) {
        source.sendFailure(Component.literal(text));
        return 0;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        var level = event.getServer().overworld();
        long now = level.getGameTime();
        if (now % 20 != 0) {
            return;
        }
        var ledger = ExpeditionLedger.get(level);
        for (var party : ledger.parties.values()) {
            if (!party.returned && now >= party.arrival) {
                returnParty(level, ledger, party);
            }
        }
    }

    static void returnParty(ServerLevel level, ExpeditionLedger ledger, ExpeditionLedger.Party party) {
        var town = HearthServices.villagesOrStub().getVillage(level, party.village).orElse(null);
        if (party.returned || town == null || !level.hasChunkAt(town.centerPos())) {
            return;
        }
        var registry = HearthServices.villagerRegistryOrStub();
        var iterator = party.travelers.iterator();
        while (iterator.hasNext()) {
            var snapshot = iterator.next();
            UUID id = snapshot.getUUID("UUID");
            Entity existing = level.getEntity(id);
            var entity = existing == null ? EntityType.loadEntityRecursive(snapshot.copy(), level, e -> e) : existing;
            if (entity != null && (existing != null || restore(level, town.centerPos(), entity))) {
                registry.setAway(id, false);
                iterator.remove();
                ledger.setDirty();
            }
        }
        if (!party.travelers.isEmpty()) {
            return;
        }
        String recruitName = null;
        if (party.recruit) {
            // A recruit joins the village properly (profile bound to the village) via the villager API (#103, #109).
            var recruit = registry.spawnVillager(level, party.village, town.centerPos(), null);
            if (recruit.isEmpty()) {
                return; // try again next tick
            }
            recruitName = registry.getProfile(recruit.get()).map(p -> p.getFullName()).orElse(null);
        }
        party.returned = true;
        ledger.setDirty();
        announceReturn(level, town, party, recruitName);
    }

    /** Chat summary for the village members, with a clickable claim (#103). */
    static Component returnSummary(ExpeditionLedger.Party party, @org.jetbrains.annotations.Nullable String recruitName) {
        var loot = Component.empty();
        boolean first = true;
        for (ItemStack stack : party.rewards) {
            if (stack.isEmpty()) continue;
            if (!first) loot.append(", ");
            loot.append(stack.getCount() + "× ").append(stack.getHoverName());
            first = false;
        }
        var msg = Component.translatable("message.hearthandcrown.expedition.returned",
                Component.translatable("expedition.hearthandcrown." + party.destination), first ? Component.literal("-") : loot);
        if (recruitName != null) {
            msg.append(" ").append(Component.translatable("message.hearthandcrown.expedition.recruit", recruitName));
        }
        msg.append(" ").append(Component.translatable("message.hearthandcrown.expedition.claim").withStyle(style -> style
                .withColor(net.minecraft.ChatFormatting.GOLD).withUnderlined(true)
                .withClickEvent(new net.minecraft.network.chat.ClickEvent(
                        net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND, "/hcexpedition claim"))));
        return msg;
    }

    private static void announceReturn(ServerLevel level, VillageData town, ExpeditionLedger.Party party,
                                       @org.jetbrains.annotations.Nullable String recruitName) {
        com.hearthandcrown.villager.VillageMilestones.awardMembers(level, town.villageId(), "expedition_returned");
        var msg = returnSummary(party, recruitName);
        level.players().stream().filter(p -> town.memberPlayerIds().contains(p.getUUID()))
                .forEach(p -> p.displayClientMessage(msg, false));
    }

    private static boolean restore(ServerLevel level, BlockPos center, Entity entity) {
        for (BlockPos column : BlockPos.betweenClosed(center.offset(-3, 0, -3), center.offset(3, 0, 3))) {
            if (level.hasChunkAt(column)) {
                var at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
                entity.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
                entity.setDeltaMovement(0, 0, 0);
                if (level.noCollision(entity) && level.addFreshEntity(entity)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("hearthandcrown", path);
    }
}
