package com.hearthandcrown.ai.test;

import com.hearthandcrown.ai.schedule.Commute;
import com.hearthandcrown.ai.schedule.EatGoal;
import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.Thought;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import com.hearthandcrown.villager.profile.SkillProgress;
import com.hearthandcrown.villager.profile.VillagerProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Commute penalty (#20), thought bubbles and skill levels (#21). */
@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MoraleGameTests {

    private MoraleGameTests() {
    }

    @GameTest(template = "test_floor")
    public static void commutePenaltyCurve(GameTestHelper helper) {
        helper.assertTrue(Commute.penalty(10) == 0f, "short commute penalised");
        helper.assertTrue(Commute.penalty(30) == 0f, "30s should be free");
        helper.assertTrue(Commute.penalty(31) == 1f, "31s should cost 1");
        helper.assertTrue(Commute.penalty(46) == 2f, "46s should cost 2");
        helper.assertTrue(Commute.penalty(600) == 8f, "penalty must cap at 8");
        helper.succeed();
    }

    @GameTest(template = "test_floor", timeoutTicks = 300)
    public static void hungryVillagerShowsBreadBubble(GameTestHelper helper) {
        TownVillager villager = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 2);
        helper.runAfterDelay(2, () -> HearthServices.villagerRegistryOrStub()
                .setHappinessModifier(villager.getUUID(), EatGoal.HUNGRY, -4f, 0));
        helper.succeedWhen(() -> helper.assertTrue(villager.getThought() == Thought.HUNGRY,
                "expected hungry bubble, got " + villager.getThought()));
    }

    @GameTest(template = "test_floor")
    public static void chatShowsHeart(GameTestHelper helper) {
        TownVillager villager = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 2);
        helper.runAfterDelay(2, () -> {
            villager.showThought(Thought.SOCIAL, 60);
            helper.assertTrue(villager.getThought() == Thought.SOCIAL, "override not shown");
            helper.succeed();
        });
    }

    @GameTest(template = "test_floor")
    public static void skillLevelsUp(GameTestHelper helper) {
        TownVillager villager = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 2);
        helper.runAfterDelay(2, () -> {
            VillagerProfile p = villager.profile().orElseThrow();
            p.setProfession(ProfessionType.BAKER);
            helper.assertTrue(!SkillProgress.award(p, SkillProgress.xpForNextLevel(1) - 1), "levelled too early");
            helper.assertTrue(SkillProgress.award(p, 1), "did not level up");
            helper.assertTrue(p.getSkillLevel(ProfessionType.BAKER) == 2 && p.getSkillXp(ProfessionType.BAKER) == 0,
                    "expected level 2 / 0 xp, got " + p.getSkillLevel(ProfessionType.BAKER) + " / " + p.getSkillXp(ProfessionType.BAKER));
            helper.succeed();
        });
    }
}
