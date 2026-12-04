package com.hearthandcrown.villager.social;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.IVillagerProfile;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.VillagerModule;
import com.hearthandcrown.villager.profile.VillagerProfile;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Children who grow up become apprentices (#111): they take up a parent's trade, or a workshop
 * that has nobody working it, starting at skill 5. The village hears about it and the parents
 * are proud.
 */
public final class Apprenticeship {

    public static final int STARTING_SKILL = 5;
    public static final ResourceLocation PROUD = ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "proud");

    private Apprenticeship() {
    }

    /** Called once when a TownVillager child becomes an adult. */
    public static void onGrownUp(ServerLevel level, VillagerProfile p, RandomSource random) {
        ProfessionType job = chooseTrade(p, random);
        p.setProfession(job);
        if (job != ProfessionType.UNEMPLOYED) {
            p.setSkillLevel(job, Math.max(p.getSkillLevel(job), STARTING_SKILL));
        }
        var registry = HearthServices.villagerRegistryOrStub();
        for (UUID parent : p.getParents()) {
            registry.setHappinessModifier(parent, PROUD, 6f, 2 * 24000);
        }
        VillagerModule.REGISTRY.markDirty();
        Component trade = Component.translatable("profession.hearthandcrown." + job.name().toLowerCase(Locale.ROOT));
        Component msg = job == ProfessionType.UNEMPLOYED
                ? Component.translatable("message.hearthandcrown.grown_up", p.getGivenName())
                : Component.translatable("message.hearthandcrown.apprentice", p.getGivenName(), trade);
        SocialGraph.announceTo(level, p, msg);
    }

    /** A parent's trade if any, otherwise a workshop of the village with nobody working it. */
    static ProfessionType chooseTrade(VillagerProfile p, RandomSource random) {
        List<ProfessionType> parentTrades = new ArrayList<>();
        for (UUID parent : p.getParents()) {
            VillagerModule.REGISTRY.profile(parent)
                    .map(VillagerProfile::getProfession)
                    .filter(job -> job != ProfessionType.UNEMPLOYED)
                    .ifPresent(parentTrades::add);
        }
        if (!parentTrades.isEmpty()) return parentTrades.get(random.nextInt(parentTrades.size()));
        UUID village = p.getVillageId();
        if (village == null) return ProfessionType.UNEMPLOYED;
        List<IVillagerProfile> people = HearthServices.villagerRegistryOrStub().getVillagers(village);
        for (ProfessionType job : ProfessionType.values()) {
            if (job.workplace().isEmpty()) continue;
            boolean hasRoom = HearthServices.buildingsOrStub().getRooms(village, job.workplace().get()).stream()
                    .anyMatch(r -> r.valid());
            boolean staffed = people.stream().anyMatch(o -> o.getProfession() == job);
            if (hasRoom && !staffed) return job;
        }
        return ProfessionType.UNEMPLOYED;
    }
}
