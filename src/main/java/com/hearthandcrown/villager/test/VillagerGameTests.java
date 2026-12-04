package com.hearthandcrown.villager.test;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.model.Trait;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import com.hearthandcrown.villager.profile.TraitInfo;
import com.hearthandcrown.villager.profile.VillagerProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * In-world tests for the villager module. Run with {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VillagerGameTests {

    private VillagerGameTests() {
    }

    @GameTest(template = "test_floor")
    public static void villagerGetsProfile(GameTestHelper helper) {
        TownVillager villager = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 1, 2);
        helper.succeedWhen(() -> {
            VillagerProfile p = villager.profile().orElse(null);
            helper.assertTrue(p != null, "villager has no profile");
            helper.assertTrue(!p.getGivenName().isEmpty() && !p.getSurname().isEmpty(), "villager has no name");
            List<Trait> traits = p.getTraits();
            helper.assertTrue(traits.size() >= 2 && traits.size() <= 3, "expected 2-3 traits, got " + traits);
            for (Trait a : traits) {
                for (Trait b : traits) {
                    helper.assertTrue(a == b || !TraitInfo.conflicts(a, b), "conflicting traits " + traits);
                }
            }
            helper.assertTrue(villager.getCustomName() != null
                    && villager.getCustomName().getString().equals(p.getFullName()), "name not shown on entity");
            helper.assertTrue(HearthServices.villagerRegistryOrStub().getProfile(villager.getUUID()).isPresent(),
                    "registry does not know the villager");
        });
    }

    @GameTest(template = "test_floor")
    public static void professionSyncsToEntity(GameTestHelper helper) {
        TownVillager villager = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 1, 2);
        helper.runAfterDelay(5, () -> villager.profile().ifPresent(p -> p.setProfession(ProfessionType.BAKER)));
        helper.succeedWhen(() -> helper.assertTrue(villager.getSyncedProfession() == ProfessionType.BAKER,
                "profession not synced, got " + villager.getSyncedProfession()));
    }

    @GameTest(template = "test_floor")
    public static void moodModifierAppliesAndClears(GameTestHelper helper) {
        TownVillager villager = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 1, 2);
        ResourceLocation source = ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "test_mood");
        helper.runAfterDelay(5, () -> {
            VillagerProfile p = villager.profile().orElseThrow();
            float before = p.getHappiness();
            HearthServices.villagerRegistryOrStub().setHappinessModifier(villager.getUUID(), source, -20f, 0);
            helper.assertTrue(p.getHappiness() < before || before == 0f, "modifier did not lower mood");
            HearthServices.villagerRegistryOrStub().clearHappinessModifier(villager.getUUID(), source);
            helper.assertTrue(p.getHappiness() == before, "clearing modifier did not restore mood");
            helper.succeed();
        });
    }

    @GameTest(template = "test_floor")
    public static void deathMarksProfileDead(GameTestHelper helper) {
        TownVillager villager = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 1, 2);
        helper.runAfterDelay(5, () -> {
            VillagerProfile p = villager.profile().orElseThrow();
            villager.kill();
            helper.assertTrue(!p.isAlive(), "profile still alive after death");
            helper.succeed();
        });
    }
}
