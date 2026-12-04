package com.hearthandcrown.worldsim;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.IVillagerProfile;
import com.hearthandcrown.api.event.RaidTriggeredEvent;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@EventBusSubscriber(modid = "hearthandcrown")
public final class VillageDefense {
    static final long ALARM_TICKS = 1_200;
    private static final long DAY = 24_000;
    private static final List<ProfessionType> ROLES = List.of(ProfessionType.GUARD, ProfessionType.ARCHER,
            ProfessionType.KNIGHT);
    private static final TagKey<EntityType<?>> REINFORCEMENTS = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath("hearthandcrown", "raid_reinforcements"));
    private static final TagKey<EntityType<?>> ELITES = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath("hearthandcrown", "raid_elites"));
    private static final String RAIDER = "hearthandcrown_village_raider";

    private VillageDefense() {}

    @SubscribeEvent
    public static void registerGoals(FMLCommonSetupEvent event) {
        HearthServices.registerGoalProvider(new DefenseGoals());
    }

    @SubscribeEvent
    public static void registerCommands(RegisterCommandsEvent event) {
        var root = Commands.literal("hcdefense");
        var train = Commands.literal("train");
        for (ProfessionType role : ROLES) {
            train.then(Commands.literal(role.name().toLowerCase(Locale.ROOT))
                    .then(Commands.argument("villager", UuidArgument.uuid())
                            .executes(context -> train(context.getSource(), UuidArgument.getUuid(context, "villager"),
                                    role))));
        }
        root.then(train).then(Commands.literal("patrol")
                .then(Commands.argument("villager", UuidArgument.uuid())
                        .then(Commands.literal("add").then(Commands.argument("point", BlockPosArgument.blockPos())
                                .executes(context -> patrol(context.getSource(), UuidArgument.getUuid(context, "villager"),
                                        BlockPosArgument.getLoadedBlockPos(context, "point")))))
                        .then(Commands.literal("clear").executes(context ->
                                patrol(context.getSource(), UuidArgument.getUuid(context, "villager"), null)))));
        event.getDispatcher().register(root);
    }

    private static int train(CommandSourceStack source, UUID citizenId, ProfessionType role) {
        var town = memberVillage(source);
        var player = source.getPlayer();
        var level = source.getLevel();
        var citizens = HearthServices.villagerRegistryOrStub();
        if (town.isEmpty() || player == null || citizens.isAway(citizenId)
                || !isResident(town.orElseThrow().villageId(), citizenId)
                || !(citizens.findLoadedEntity(level, citizenId).orElse(null) instanceof LivingEntity citizen)
                || !citizen.isAlive() || citizen.isBaby()) {
            return fail(source, "Select a present adult villager from your village.");
        }
        UUID village = town.orElseThrow().villageId();
        boolean atBarracks = HearthServices.buildingsOrStub().getRooms(village, RoomType.BARRACKS).stream()
                .anyMatch(room -> room.valid() && contains(room, player.blockPosition()) && contains(room, citizen.blockPosition()));
        if (!atBarracks) {
            return fail(source, "You and the villager must be inside the same validated barracks.");
        }
        var data = DefenseLedger.get(level);
        var old = data.assignments.get(citizenId);
        if (old != null && old.village().equals(village) && old.role() == role) {
            return fail(source, "This villager already has that defense training.");
        }
        int cost = switch (role) {
            case GUARD -> 4;
            case ARCHER -> 6;
            case KNIGHT -> 10;
            default -> throw new IllegalArgumentException("Invalid defense role");
        };
        if (!player.getAbilities().instabuild && player.getInventory().countItem(Items.EMERALD) < cost) {
            return fail(source, "Training costs " + cost + " emeralds.");
        }
        if (!player.getAbilities().instabuild) {
            for (int slot = 0; slot < player.getInventory().getContainerSize() && cost > 0; slot++) {
                var stack = player.getInventory().getItem(slot);
                if (stack.is(Items.EMERALD)) {
                    int amount = Math.min(cost, stack.getCount());
                    stack.shrink(amount);
                    cost -= amount;
                }
            }
            player.getInventory().setChanged();
        }
        data.assignments.put(citizenId, new DefenseLedger.Assignment(village, role,
                old != null && old.village().equals(village) ? old.patrol() : List.of()));
        data.setDirty();
        source.sendSuccess(() -> Component.literal("Trained " + citizen.getName().getString() + " as "
                + role.name().toLowerCase(Locale.ROOT) + "."), false);
        return 1;
    }

    private static int patrol(CommandSourceStack source, UUID citizen, BlockPos point) {
        var town = memberVillage(source);
        if (town.isEmpty() || !isResident(town.orElseThrow().villageId(), citizen)) {
            return fail(source, "Select a defender from your village.");
        }
        var village = town.orElseThrow();
        var data = DefenseLedger.get(source.getLevel());
        var assignment = data.assignments.get(citizen);
        if (assignment == null || !assignment.village().equals(village.villageId())) {
            var profession = HearthServices.villagerRegistryOrStub().getProfile(citizen)
                    .map(IVillagerProfile::getProfession).orElse(ProfessionType.UNEMPLOYED);
            if (!isDefenseRole(profession)) {
                return fail(source, "Train this villager at a barracks first.");
            }
            assignment = new DefenseLedger.Assignment(village.villageId(), profession, List.of());
        }
        var points = new ArrayList<>(assignment.patrol());
        if (point == null) {
            points.clear();
        } else {
            int radius = VillageSavedData.get(source.getLevel()).getRadius(village.villageId());
            if (point.distSqr(village.centerPos()) > (double) radius * radius || points.size() >= 8) {
                return fail(source, "A patrol can have up to eight waypoints within the village.");
            }
            if (!points.contains(point)) {
                points.add(point.immutable());
            }
        }
        data.assignments.put(citizen, new DefenseLedger.Assignment(village.villageId(), assignment.role(), points));
        data.setDirty();
        source.sendSuccess(() -> Component.literal(point == null ? "Patrol cleared." : "Patrol waypoint saved."), false);
        return 1;
    }

    private static Optional<VillageData> memberVillage(CommandSourceStack source) {
        var player = source.getPlayer();
        if (player == null || source.getLevel() != source.getServer().overworld()) {
            return Optional.empty();
        }
        var villages = HearthServices.villagesOrStub();
        return villages.getNearestVillage(source.getLevel(), player.blockPosition(), 256)
                .filter(village -> villages.isMember(source.getLevel(), player, village.villageId()));
    }

    private static boolean isResident(UUID village, UUID citizen) {
        return HearthServices.villagerRegistryOrStub().getVillagers(village).stream()
                .anyMatch(profile -> profile.getVillagerId().equals(citizen));
    }

    static boolean isDefenseRole(ProfessionType role) {
        return ROLES.contains(role);
    }

    private static int fail(CommandSourceStack source, String text) {
        source.sendFailure(Component.literal(text));
        return 0;
    }

    private static boolean contains(RoomInstance room, BlockPos pos) {
        var min = room.minCorner();
        var max = room.maxCorner();
        return pos.getX() >= min.getX() && pos.getX() <= max.getX()
                && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }

    @SubscribeEvent
    public static void bell(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getLevel() instanceof ServerLevel level)
                || level != level.getServer().overworld() || !level.getBlockState(event.getPos()).is(Blocks.BELL)) {
            return;
        }
        var villages = HearthServices.villagesOrStub();
        villages.getNearestVillage(level, event.getPos(), 128)
                .filter(village -> villages.isMember(level, event.getEntity(), village.villageId()))
                .ifPresent(village -> {
                    Ring result = ring(level, village.villageId(), event.getPos());
                    if (result != Ring.COOLDOWN) {
                        var msg = net.minecraft.network.chat.Component.translatable(result == Ring.ALARM
                                ? "message.hearthandcrown.alarm.start" : "message.hearthandcrown.alarm.clear", village.name());
                        level.players().stream().filter(p -> village.memberPlayerIds().contains(p.getUUID()))
                                .forEach(p -> p.displayClientMessage(msg, false));
                    }
                });
    }

    /** What ringing the town bell did (#100). */
    enum Ring { ALARM, ALL_CLEAR, COOLDOWN }

    /** Rings may not toggle the alarm faster than this (30 s). */
    static final long RING_COOLDOWN = 600;
    private static final java.util.Map<UUID, Long> LAST_RING = new java.util.HashMap<>();

    /** Starts the alarm (rally at the bell), or ends a running one; ignored during the cooldown. */
    static Ring ring(ServerLevel level, UUID village, BlockPos rally) {
        long now = level.getGameTime();
        Long last = LAST_RING.get(village);
        if (last != null && now - last < RING_COOLDOWN && now >= last) {
            return Ring.COOLDOWN;
        }
        LAST_RING.put(village, now);
        var alarms = DefenseLedger.get(level).alarms;
        var running = alarms.get(village);
        if (running != null && running.expires() > now) {
            alarms.remove(village);
            DefenseLedger.get(level).setDirty();
            return Ring.ALL_CLEAR;
        }
        alarms.put(village, new DefenseLedger.Alarm(rally.immutable(), now + ALARM_TICKS));
        DefenseLedger.get(level).setDirty();
        return Ring.ALARM;
    }

    /** Raids that last longer than this are closed out without the 'repelled' award. */
    static final long RAID_TIMEOUT = 2 * DAY;

    static void trackRaid(ServerLevel level, UUID village, List<UUID> raiders) {
        DefenseLedger.get(level).activeRaids.put(village, new DefenseLedger.ActiveRaid(raiders, level.getGameTime()));
        DefenseLedger.get(level).setDirty();
    }

    /** Every 2 s: a raid whose raiders are all gone is over (#207). */
    @SubscribeEvent
    public static void raidEnds(ServerTickEvent.Post event) {
        var level = event.getServer().overworld();
        if (level.getGameTime() % 40 == 0) checkRaids(level, true);
    }

    /**
     * Ends finished raids. With {@code needWitness}, a raid is only judged while a member is inside the
     * village (otherwise its raiders may just be in unloaded chunks). Returns how many raids ended.
     */
    static int checkRaids(ServerLevel level, boolean needWitness) {
        var data = DefenseLedger.get(level);
        var charter = VillageSavedData.get(level);
        int ended = 0;
        var it = data.activeRaids.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            UUID village = entry.getKey();
            var raid = entry.getValue();
            var town = charter.getVillage(village).orElse(null);
            boolean timedOut = level.getGameTime() - raid.started() > RAID_TIMEOUT;
            List<net.minecraft.server.level.ServerPlayer> present = town == null ? List.of() : level.players().stream()
                    .filter(p -> town.memberPlayerIds().contains(p.getUUID()))
                    .filter(p -> p.distanceToSqr(town.centerPos().getCenter())
                            <= (double) charter.getRadius(village) * charter.getRadius(village))
                    .toList();
            if (!timedOut && needWitness && present.isEmpty()) continue;
            boolean anyAlive = raid.raiders().stream().map(level::getEntity).anyMatch(e -> e != null && e.isAlive());
            if (anyAlive && !timedOut) continue;
            it.remove();
            data.alarms.remove(village);
            data.setDirty();
            boolean repelled = !anyAlive;
            NeoForge.EVENT_BUS.post(new com.hearthandcrown.api.event.RaidEndedEvent(village, raid.raiders().size(), repelled));
            if (repelled) {
                present.forEach(p -> com.hearthandcrown.api.HearthMilestones.award(p, "raid_repelled"));
                var msg = Component.translatable("message.hearthandcrown.raid.repelled", town == null ? "" : town.name());
                present.forEach(p -> p.displayClientMessage(msg, false));
            }
            ended++;
        }
        return ended;
    }

    /** Raids raise (or extend) the alarm unconditionally; only players toggle it with the bell. */
    static void raiseAlarm(ServerLevel level, UUID village, BlockPos rally) {
        DefenseLedger.get(level).alarms.put(village, new DefenseLedger.Alarm(rally.immutable(),
                level.getGameTime() + ALARM_TICKS));
        DefenseLedger.get(level).setDirty();
    }

    /** Test hook: forget ring cooldowns. */
    static void resetRings() {
        LAST_RING.clear();
    }

    @SubscribeEvent
    public static void raids(ServerTickEvent.Post event) {
        var level = event.getServer().overworld();
        long now = level.getGameTime();
        if (now % 200 != 0 || level.getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }
        var data = DefenseLedger.get(level);
        data.alarms.values().removeIf(alarm -> alarm.expires() <= now);
        var charter = VillageSavedData.get(level);
        for (var village : charter.allVillages()) {
            int radius = charter.getRadius(village.villageId());
            if (level.players().stream().noneMatch(player ->
                    player.distanceToSqr(village.centerPos().getCenter()) <= (double) radius * radius)) {
                continue;
            }
            var residents = HearthServices.villagerRegistryOrStub().getVillagers(village.villageId());
            if (residents.isEmpty()) {
                continue;
            }
            Long due = data.nextRaid.get(village.villageId());
            if (due == null) {
                data.nextRaid.put(village.villageId(), now + nextRaidDelay(level));
                data.setDirty();
            } else if (due <= now) {
                int tier = residents.stream().mapToInt(profile -> profile.getTier().getLevel()).max().orElse(1);
                int amount = strength(village.treasuryEmeralds(), tier, residents.size());
                boolean spawned = spawnRaid(level, village, radius, amount, tier);
                data.nextRaid.put(village.villageId(), now + (spawned ? nextRaidDelay(level) : 1_200));
                data.setDirty();
            }
        }
    }

    static int strength(int emeralds, int tier, int population) {
        return Math.clamp(2 + tier + Math.max(0, emeralds) / 80 + population / 4, 3, 16);
    }

    private static long nextRaidDelay(ServerLevel level) {
        return (4 + level.getRandom().nextInt(4)) * DAY;
    }

    /**
     * Who comes (#101): the first two are always pillager scouts; villages with Burghers or better
     * (tier 3+) also face elites, (tier - 2) + treasury/400 of them, at most a quarter of the raid;
     * the rest are common raiders. Both pools are entity tags, so Illager Invasion mobs join when present.
     */
    static List<EntityType<?>> composition(int strength, int tier, int emeralds, net.minecraft.util.RandomSource random,
                                           List<EntityType<?>> common, List<EntityType<?>> elite) {
        int elites = tier >= 3 && !elite.isEmpty()
                ? Math.min(Math.max(1, strength / 4), (tier - 2) + Math.max(0, emeralds) / 400) : 0;
        elites = Math.max(0, Math.min(elites, strength - 2));
        List<EntityType<?>> out = new java.util.ArrayList<>(strength);
        for (int i = 0; i < strength; i++) {
            if (i < 2) {
                out.add(EntityType.PILLAGER);
            } else if (i >= strength - elites) {
                out.add(elite.get(random.nextInt(elite.size())));
            } else {
                out.add(common.isEmpty() ? EntityType.PILLAGER : common.get(random.nextInt(common.size())));
            }
        }
        return out;
    }

    private static List<EntityType<?>> tagged(TagKey<EntityType<?>> tag) {
        List<EntityType<?>> out = new java.util.ArrayList<>();
        BuiltInRegistries.ENTITY_TYPE.getTag(tag).ifPresent(t -> t.forEach(holder -> out.add(holder.value())));
        return out;
    }

    private static boolean spawnRaid(ServerLevel level, VillageData village, int radius, int strength, int tier) {
        var center = village.centerPos();
        int distance = Math.min(radius, 80);
        var lineup = composition(strength, tier, village.treasuryEmeralds(), level.getRandom(),
                tagged(REINFORCEMENTS), tagged(ELITES));
        for (int trial = 0; trial < 8; trial++) {
            double angle = level.getRandom().nextDouble() * Math.PI * 2;
            var edge = center.offset((int) (Math.cos(angle) * distance), 0, (int) (Math.sin(angle) * distance));
            if (!level.hasChunkAt(edge)) {
                continue;
            }
            var origin = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, edge);
            int count = 0;
            List<UUID> spawnedRaiders = new java.util.ArrayList<>();
            for (int i = 0; i < strength; i++) {
                var column = origin.offset(level.getRandom().nextInt(9) - 4, 0, level.getRandom().nextInt(9) - 4);
                if (!level.hasChunkAt(column)) {
                    continue;
                }
                var pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
                EntityType<?> type = lineup.get(i);
                if (!(type.create(level, entity -> {}, pos, MobSpawnType.EVENT, false, false) instanceof Raider raider)) {
                    continue;
                }
                raider.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                raider.addTag(RAIDER);
                raider.setCanJoinRaid(false);
                raider.setPatrolTarget(center);
                if (level.noCollision(raider) && level.addFreshEntity(raider)) {
                    raider.getNavigation().moveTo(center.getX() + 0.5, center.getY(), center.getZ() + 0.5, 0.65);
                    spawnedRaiders.add(raider.getUUID());
                    count++;
                }
            }
            if (count > 0) {
                trackRaid(level, village.villageId(), spawnedRaiders);
                raiseAlarm(level, village.villageId(), center);
                NeoForge.EVENT_BUS.post(new RaidTriggeredEvent(village.villageId(), count, origin));
                return true;
            }
        }
        return false;
    }
}
