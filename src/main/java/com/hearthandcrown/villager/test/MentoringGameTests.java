package com.hearthandcrown.villager.test;

import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.village.VillageSavedData;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import com.hearthandcrown.villager.profile.SkillProgress;
import com.hearthandcrown.villager.profile.VillagerProfile;
import com.hearthandcrown.villager.social.Mentoring;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Apprentices learn faster next to a master of their trade (#250). */
@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MentoringGameTests {

    private MentoringGameTests() {
    }

    private static VillagerProfile setUp(TownVillager v, UUID village, ProfessionType job, int skill) {
        VillagerProfile p = v.profile().orElseThrow();
        p.setTraits(List.of());
        p.setVillageId(village);
        p.setProfession(job);
        p.setSkillLevel(job, skill);
        p.setSkillXp(job, 0);
        return p;
    }

    /** All XP ever earned in the current trade. */
    private static int totalXp(VillagerProfile p) {
        int level = p.getSkillLevel(p.getProfession());
        int sum = p.getSkillXp(p.getProfession());
        for (int l = 1; l < level; l++) sum += SkillProgress.xpForNextLevel(l);
        return sum;
    }

    @GameTest(template = "test_field")
    public static void apprenticeLearnsFasterNextToAMaster(GameTestHelper helper) {
        // Solo apprentice on the left, next to a skilled villager of ANOTHER trade; paired one on the right.
        TownVillager solo = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 1, 2, 3);
        TownVillager wrongTrade = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 1, 2, 5);
        TownVillager paired = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 13, 2, 3);
        TownVillager master = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 13, 2, 5);
        helper.runAfterDelay(2, () -> {
            var level = helper.getLevel();
            UUID village = VillageSavedData.get(level).createVillage("Guildford", helper.absolutePos(new BlockPos(7, 2, 3)),
                    UUID.randomUUID()).villageId();
            VillagerProfile ps = setUp(solo, village, ProfessionType.BAKER, 5);
            setUp(wrongTrade, village, ProfessionType.FARMER, 80);
            VillagerProfile pp = setUp(paired, village, ProfessionType.BAKER, 5);
            VillagerProfile pm = setUp(master, village, ProfessionType.BAKER, 60);

            helper.assertTrue(Mentoring.findMaster(level, solo, ps) == null, "a farmer must not mentor a baker (distance to "
                    + "master " + solo.distanceTo(master) + ")");
            helper.assertTrue(Mentoring.findMaster(level, paired, pp) == master, "master not found at distance "
                    + paired.distanceTo(master));
            helper.assertTrue(Mentoring.findMaster(level, master, pm) == null, "the master has nobody to learn from");

            int masterXpBefore = totalXp(pm);
            int soloStart = totalXp(ps);
            int pairedStart = totalXp(pp);
            for (int i = 0; i < 10; i++) {
                Mentoring.awardWork(solo, ps, 5);
                Mentoring.awardWork(paired, pp, 5);
            }
            int soloXp = totalXp(ps) - soloStart;
            int pairedXp = totalXp(pp) - pairedStart;
            helper.assertTrue(soloXp == 50, "solo apprentice should earn plain XP, got " + soloXp);
            helper.assertTrue(pairedXp == 50 * Mentoring.MASTER_MULTIPLIER, "paired apprentice should earn "
                    + Mentoring.MASTER_MULTIPLIER + "x XP, got " + pairedXp);
            helper.assertTrue(pp.getSkillLevel(ProfessionType.BAKER) > ps.getSkillLevel(ProfessionType.BAKER),
                    "paired apprentice should be ahead: " + pp.getSkillLevel(ProfessionType.BAKER) + " vs "
                            + ps.getSkillLevel(ProfessionType.BAKER));
            helper.assertTrue(totalXp(pm) == masterXpBefore, "teaching must not cost the master XP");

            // Once the apprentice is close to the master's level, the bonus stops.
            pp.setSkillLevel(ProfessionType.BAKER, 50);
            helper.assertTrue(Mentoring.findMaster(level, paired, pp) == null, "a near-equal is no longer an apprentice");
            helper.succeed();
        });
    }
}
