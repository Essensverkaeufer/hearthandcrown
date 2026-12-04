package com.hearthandcrown.villager;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.IVillagerProfile;
import com.hearthandcrown.api.IVillagerRegistry;
import com.hearthandcrown.api.event.VillagerTierChangedEvent;
import com.hearthandcrown.api.model.NeedEvaluation;
import com.hearthandcrown.api.model.NeedStatus;
import com.hearthandcrown.villager.profile.NameGenerator;
import com.hearthandcrown.villager.profile.TraitInfo;
import com.hearthandcrown.villager.profile.VillagerProfile;
import com.hearthandcrown.villager.profile.VillagerRoster;
import com.hearthandcrown.villager.social.SocialGraph;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Server-side implementation of {@link IVillagerRegistry}, backed by {@link VillagerRoster}.
 */
public final class VillagerRegistryImpl implements IVillagerRegistry {

    public static final int SKIN_VARIANTS = 7;
    public static final int HAIR_VARIANTS = 4;
    private static final int NEEDS_REFRESH_TICKS = 1200;

    @Nullable
    private MinecraftServer server;
    private long lastFamilyNight = -1;
    private long lastImmigrationDay = -1;

    // --- lifecycle (wired in VillagerModule) ------------------------------------------------

    void onServerStarting(ServerStartingEvent event) {
        server = event.getServer();
    }

    void onServerStopped(ServerStoppedEvent event) {
        server = null;
        lastFamilyNight = -1;
        lastImmigrationDay = -1;
    }

    void onServerTick(ServerTickEvent.Post event) {
        if (server == null) return;
        long time = server.overworld().getGameTime();
        if (time % 20 != 0) return;
        VillagerRoster roster = roster();
        boolean refreshNeeds = time % NEEDS_REFRESH_TICKS == 0;
        boolean dirty = false;
        for (VillagerProfile p : roster.all()) {
            if (!p.isAlive()) continue;
            dirty |= p.pruneMoodModifiers(time);
            if (refreshNeeds && p.getVillageId() != null && !p.isAway()) {
                NeedEvaluation eval = HearthServices.economyOrStub().evaluateVillagerNeeds(p.getVillageId(), p);
                p.setUnmetNeeds(eval.needs().stream().filter(n -> !n.isSatisfied()).toList());
                dirty = true;
            }
        }
        if (dirty) roster.setDirty();
        long night = (server.overworld().getDayTime() + 6000L) / 24000L; // changes at midnight
        long day = server.overworld().getDayTime() / 24000L; // changes at dawn
        if (day != lastImmigrationDay) {
            if (lastImmigrationDay >= 0) Immigration.dailyCheck(server.overworld(), day);
            lastImmigrationDay = day;
        }
        if (night != lastFamilyNight) {
            if (lastFamilyNight >= 0) nightlyFamilies();
            lastFamilyNight = night;
        }
    }

    /** Married couples that are both loaded and grown up may have a child tonight (#22). */
    private void nightlyFamilies() {
        List<VillagerProfile> all = List.copyOf(roster().all());
        for (VillagerProfile a : all) {
            if (!a.isAlive() || !a.isMarried() || a.getPartner() == null) continue;
            if (a.getVillagerId().compareTo(a.getPartner()) > 0) continue; // each couple once
            VillagerProfile b = roster().find(a.getPartner()).orElse(null);
            if (b == null || !b.isAlive() || a.isAway() || b.isAway()) continue;
            for (ServerLevel level : server.getAllLevels()) {
                if (level.getEntity(a.getVillagerId()) instanceof TownVillager ea && !ea.isBaby()
                        && level.getEntity(b.getVillagerId()) instanceof TownVillager eb && !eb.isBaby()) {
                    SocialGraph.tryHaveChild(level, a, b, ea.blockPosition(), level.getRandom());
                    break;
                }
            }
        }
    }

    void onTierChanged(VillagerTierChangedEvent event) {
        profile(event.getVillagerId()).ifPresent(p -> {
            p.setTier(event.getNewTier());
            roster().setDirty();
            if (server != null && p.getVillageId() != null) {
                switch (event.getNewTier()) {
                    case ARTISAN -> VillageMilestones.awardMembers(server.overworld(), p.getVillageId(), "first_artisan");
                    case NOBLE -> VillageMilestones.awardMembers(server.overworld(), p.getVillageId(), "first_noble");
                    default -> {
                    }
                }
            }
        });
    }

    // --- villager/ internal API -------------------------------------------------------------

    public boolean isRunning() {
        return server != null;
    }

    public VillagerRoster roster() {
        if (server == null) throw new IllegalStateException("Villager registry used without a running server");
        return VillagerRoster.get(server);
    }

    public Optional<VillagerProfile> profile(UUID villagerId) {
        return server == null ? Optional.empty() : roster().find(villagerId);
    }

    /** Creates and stores a fresh random profile for a new villager. */
    public VillagerProfile createProfile(UUID villagerId, RandomSource random) {
        VillagerProfile p = new VillagerProfile(villagerId, NameGenerator.randomGiven(random), NameGenerator.randomSurname(random));
        p.setTraits(TraitInfo.roll(random));
        p.setSkinVariant(random.nextInt(SKIN_VARIANTS));
        p.setHairVariant(random.nextInt(HAIR_VARIANTS));
        return roster().add(p);
    }

    public void markDirty() {
        if (server != null) roster().setDirty();
    }

    // --- IVillagerRegistry -----------------------------------------------------------------

    @Override
    public List<IVillagerProfile> getVillagers(UUID villageId) {
        if (server == null) return List.of();
        return roster().all().stream()
                .filter(p -> p.isAlive() && villageId.equals(p.getVillageId()))
                .map(p -> (IVillagerProfile) p)
                .toList();
    }

    @Override
    public Optional<IVillagerProfile> getProfile(UUID villagerId) {
        return profile(villagerId).map(p -> p);
    }

    @Override
    public Optional<Entity> findLoadedEntity(ServerLevel level, UUID villagerId) {
        Entity entity = level.getEntity(villagerId);
        return entity instanceof TownVillager ? Optional.of(entity) : Optional.empty();
    }

    @Override
    public Optional<UUID> spawnVillager(ServerLevel level, UUID villageId, net.minecraft.core.BlockPos near,
                                        @Nullable com.hearthandcrown.api.model.ProfessionType job) {
        if (server == null) return Optional.empty();
        TownVillager v = StarterVillagers.spawnOne(level, villageId, near, job);
        return v == null ? Optional.empty() : Optional.of(v.getUUID());
    }

    @Override
    public int getPlayerBond(UUID villagerId, UUID playerId) {
        return profile(villagerId).map(p -> p.getPlayerBond(playerId)).orElse(0);
    }

    @Override
    public void setHappinessModifier(UUID villagerId, ResourceLocation source, float delta, long durationTicks) {
        profile(villagerId).ifPresent(p -> {
            long expires = durationTicks <= 0 ? 0 : server.overworld().getGameTime() + durationTicks;
            p.putMoodModifier(source, new VillagerProfile.MoodModifier(delta, expires));
            roster().setDirty();
        });
    }

    @Override
    public void clearHappinessModifier(UUID villagerId, ResourceLocation source) {
        profile(villagerId).ifPresent(p -> {
            p.removeMoodModifier(source);
            roster().setDirty();
        });
    }

    @Override
    public void setAway(UUID villagerId, boolean away) {
        profile(villagerId).ifPresent(p -> {
            p.setAway(away);
            roster().setDirty();
        });
    }

    @Override
    public boolean isAway(UUID villagerId) {
        return profile(villagerId).map(VillagerProfile::isAway).orElse(false);
    }

    /** Unmet needs as a short readable list, for debug output. */
    static String describeNeeds(List<NeedStatus> needs) {
        return needs.isEmpty() ? "none" : String.join(", ", needs.stream().map(NeedStatus::needId).toList());
    }
}
