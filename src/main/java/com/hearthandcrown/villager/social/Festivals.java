package com.hearthandcrown.villager.social;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.Thought;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.profile.VillagerProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Weddings and births start a village festival (#251): for half a day the village celebrates at the
 * tavern (or the village center). Villagers nearby cheer right away; in the evening villagers walk
 * over (see {@code FestivalGoal}) and keep their festive mood topped up while they are there.
 * Festivals live in memory: a restart simply ends the party early.
 */
public final class Festivals {

    public enum Reason { WEDDING, BIRTH }

    public record Festival(Reason reason, BlockPos spot, long endsAt) {
    }

    public static final ResourceLocation FESTIVE = ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "festival");
    public static final long DURATION_TICKS = 12_000L;
    public static final double CHEER_RADIUS = 48.0;
    public static final float CHEER_MOOD = 4f;
    public static final float ATTEND_MOOD = 8f;

    private static final Map<UUID, Festival> ACTIVE = new ConcurrentHashMap<>();

    private Festivals() {
    }

    /** Starts (or extends) the village's festival and lets nearby villagers cheer. */
    public static Optional<Festival> start(ServerLevel level, UUID villageId, Reason reason, VillagerProfile about,
                                           String honoured) {
        if (villageId == null) return Optional.empty();
        BlockPos spot = gatheringSpot(level, villageId);
        if (spot == null) return Optional.empty();
        Festival festival = new Festival(reason, spot, level.getGameTime() + DURATION_TICKS);
        ACTIVE.put(villageId, festival);
        var registry = HearthServices.villagerRegistryOrStub();
        for (TownVillager v : level.getEntitiesOfClass(TownVillager.class, new AABB(spot).inflate(CHEER_RADIUS),
                v -> v.isAlive() && v.profile().map(p -> villageId.equals(p.getVillageId())).orElse(false))) {
            registry.setHappinessModifier(v.getUUID(), FESTIVE, CHEER_MOOD, 24_000);
            v.showThought(Thought.HAPPY, 100);
        }
        String key = reason == Reason.WEDDING ? "message.hearthandcrown.festival.wedding" : "message.hearthandcrown.festival.birth";
        SocialGraph.announceTo(level, about, Component.translatable(key, honoured));
        return Optional.of(festival);
    }

    public static Optional<Festival> active(ServerLevel level, UUID villageId) {
        if (villageId == null) return Optional.empty();
        Festival f = ACTIVE.get(villageId);
        if (f == null) return Optional.empty();
        if (level.getGameTime() >= f.endsAt()) {
            ACTIVE.remove(villageId, f);
            return Optional.empty();
        }
        return Optional.of(f);
    }

    /** A villager celebrating at the festival: full festive mood plus some sparkle now and then. */
    public static void celebrate(ServerLevel level, TownVillager v) {
        HearthServices.villagerRegistryOrStub().setHappinessModifier(v.getUUID(), FESTIVE, ATTEND_MOOD, 24_000);
        if (v.getRandom().nextInt(6) == 0) {
            v.showThought(Thought.HAPPY, 60);
            level.sendParticles(ParticleTypes.NOTE, v.getX(), v.getY() + 2.1, v.getZ(), 1, 0.2, 0.1, 0.2, 1.0);
        }
    }

    /** Ends every festival (tests). */
    public static void clear() {
        ACTIVE.clear();
    }

    private static BlockPos gatheringSpot(ServerLevel level, UUID villageId) {
        var tavern = HearthServices.buildingsOrStub().getRooms(villageId, RoomType.TAVERN).stream()
                .filter(RoomInstance::valid).findFirst();
        if (tavern.isPresent()) {
            RoomInstance r = tavern.get();
            return new BlockPos((r.minCorner().getX() + r.maxCorner().getX()) / 2, r.minCorner().getY(),
                    (r.minCorner().getZ() + r.maxCorner().getZ()) / 2);
        }
        return HearthServices.villagesOrStub().getVillage(level, villageId).map(v -> v.centerPos()).orElse(null);
    }
}
