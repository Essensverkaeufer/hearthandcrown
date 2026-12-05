package com.hearthandcrown.villager.social;

import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.villager.Thought;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.profile.SkillProgress;
import com.hearthandcrown.villager.profile.VillagerProfile;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * Apprentices learn faster next to a master (#250): when a villager earns work XP while a much more
 * skilled villager of the same trade and village works nearby, the XP is multiplied by
 * {@link #MASTER_MULTIPLIER}. Now and then the apprentice shows a happy thought and sparkles.
 */
public final class Mentoring {

    /** A master needs at least this skill in the trade. */
    public static final int MASTER_MIN_SKILL = 40;
    /** ...and must be this many levels ahead of the apprentice. */
    public static final int MIN_GAP = 15;
    /** Blocks between apprentice and master (they share a workshop or work side by side). */
    public static final double RANGE = 8.0;
    public static final int MASTER_MULTIPLIER = 2;

    private Mentoring() {
    }

    /**
     * Awards work XP, doubled when a master is nearby. Use this instead of
     * {@link SkillProgress#award} for XP earned by working. Returns true if the villager levelled up.
     */
    public static boolean awardWork(TownVillager villager, VillagerProfile p, int xp) {
        if (!(villager.level() instanceof ServerLevel level)) return SkillProgress.award(p, xp);
        TownVillager master = findMaster(level, villager, p);
        if (master == null) return SkillProgress.award(p, xp);
        if (villager.getRandom().nextInt(4) == 0) {
            villager.showThought(Thought.HAPPY, 60);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, villager.getX(), villager.getY() + 1.8, villager.getZ(),
                    4, 0.3, 0.3, 0.3, 0.0);
            villager.getLookControl().setLookAt(master, 30f, 30f);
        }
        return SkillProgress.award(p, xp * MASTER_MULTIPLIER);
    }

    /** The most skilled master of the apprentice's trade working nearby, or null. */
    @Nullable
    public static TownVillager findMaster(ServerLevel level, TownVillager apprentice, VillagerProfile p) {
        ProfessionType job = p.getProfession();
        if (job == ProfessionType.UNEMPLOYED || p.getVillageId() == null) return null;
        int needed = Math.max(MASTER_MIN_SKILL, p.getSkillLevel(job) + MIN_GAP);
        TownVillager best = null;
        int bestSkill = -1;
        for (TownVillager other : level.getEntitiesOfClass(TownVillager.class, apprentice.getBoundingBox().inflate(RANGE),
                o -> o != apprentice && o.isAlive() && !o.isBaby() && !o.isSleeping())) {
            VillagerProfile op = other.profile().orElse(null);
            if (op == null || op.getProfession() != job || !Objects.equals(op.getVillageId(), p.getVillageId())) continue;
            int skill = op.getSkillLevel(job);
            if (skill >= needed && skill > bestSkill && other.distanceTo(apprentice) <= RANGE) {
                best = other;
                bestSkill = skill;
            }
        }
        return best;
    }
}
