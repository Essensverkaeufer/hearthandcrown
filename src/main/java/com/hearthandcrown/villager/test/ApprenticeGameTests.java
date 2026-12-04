package com.hearthandcrown.villager.test;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.BuildingRegistryImpl;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import com.hearthandcrown.villager.social.Apprenticeship;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Children grow up into apprentices (#111). */
@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ApprenticeGameTests {

    private ApprenticeGameTests() {
    }

    @GameTest(template = "test_floor", timeoutTicks = 200)
    public static void childTakesUpParentsTrade(GameTestHelper helper) {
        TownVillager parent = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 1, 2, 1);
        TownVillager child = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 3, 2, 3);
        UUID village = UUID.randomUUID();
        helper.runAfterDelay(2, () -> {
            var pp = parent.profile().orElseThrow();
            pp.setVillageId(village);
            pp.setProfession(ProfessionType.BAKER);
            var cp = child.profile().orElseThrow();
            cp.setVillageId(village);
            cp.setParents(List.of(parent.getUUID()));
            child.setAge(-20);
        });
        helper.succeedWhen(() -> {
            var cp = child.profile().orElse(null);
            helper.assertTrue(cp != null && !child.isBaby(), "still a child (or no profile yet)");
            helper.assertTrue(cp.getProfession() == ProfessionType.BAKER, "apprentice trade " + cp.getProfession());
            helper.assertTrue(cp.getSkillLevel(ProfessionType.BAKER) >= Apprenticeship.STARTING_SKILL, "skill not started");
            helper.assertTrue(parent.profile().map(x -> x.getMoodModifiers().containsKey(Apprenticeship.PROUD)).orElse(false),
                    "parent not proud");
        });
    }

    @GameTest(template = "test_floor", timeoutTicks = 200)
    public static void orphanTakesTheUnstaffedWorkshop(GameTestHelper helper) {
        TownVillager child = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 2);
        UUID village = UUID.randomUUID();
        BlockPos at = helper.absolutePos(new BlockPos(0, 2, 0));
        ((BuildingRegistryImpl) HearthServices.buildingsOrStub()).registerOrUpdate(new RoomInstance(UUID.randomUUID(),
                village, RoomType.SMITHY, at, at, at.offset(3, 2, 3), 1, 1, true));
        helper.runAfterDelay(2, () -> {
            child.profile().orElseThrow().setVillageId(village);
            child.setAge(-20);
        });
        helper.succeedWhen(() -> {
            var job = child.profile().map(x -> x.getProfession()).orElse(null);
            helper.assertTrue(job == ProfessionType.BLACKSMITH, "expected the empty smithy, got " + job);
        });
    }
}
