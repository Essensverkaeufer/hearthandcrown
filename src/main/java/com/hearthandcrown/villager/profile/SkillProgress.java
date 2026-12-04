package com.hearthandcrown.villager.profile;

import com.hearthandcrown.api.model.ProfessionType;

/**
 * Profession XP and levels 1-100. Each completed unit of work grants XP; the XP needed for the
 * next level grows with the level, so early levels come quickly and 100 is a long-term goal.
 */
public final class SkillProgress {

    private SkillProgress() {
    }

    public static int xpForNextLevel(int level) {
        return 20 + level * 5;
    }

    /** Adds XP to the villager's current profession. Returns true if it levelled up. */
    public static boolean award(VillagerProfile profile, int xp) {
        ProfessionType job = profile.getProfession();
        if (job == ProfessionType.UNEMPLOYED || xp <= 0) return false;
        int level = profile.getSkillLevel(job);
        int total = profile.getSkillXp(job) + xp;
        boolean levelled = false;
        while (level < VillagerProfile.MAX_SKILL && total >= xpForNextLevel(level)) {
            total -= xpForNextLevel(level);
            level++;
            levelled = true;
        }
        profile.setSkillLevel(job, level);
        profile.setSkillXp(job, level >= VillagerProfile.MAX_SKILL ? 0 : total);
        return levelled;
    }
}
