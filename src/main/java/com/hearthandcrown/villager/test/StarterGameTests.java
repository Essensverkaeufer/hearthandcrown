package com.hearthandcrown.villager.test;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.event.VillageFoundedEvent;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.StarterVillagers;
import com.hearthandcrown.villager.TownVillager;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Founding a village spawns starter villagers (#60). */
@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StarterGameTests {

    private StarterGameTests() {
    }

    @GameTest(template = "test_field")
    public static void foundingSpawnsSettlers(GameTestHelper helper) {
        UUID village = UUID.randomUUID();
        BlockPos center = helper.absolutePos(new BlockPos(7, 1, 3));
        NeoForge.EVENT_BUS.post(new VillageFoundedEvent(village, helper.getLevel(), center,
                helper.makeMockPlayer(GameType.SURVIVAL)));
        helper.runAfterDelay(2, () -> {
            var settlers = HearthServices.villagerRegistryOrStub().getVillagers(village);
            helper.assertTrue(settlers.size() == StarterVillagers.COUNT,
                    "expected " + StarterVillagers.COUNT + " settlers, got " + settlers.size());
            for (var s : settlers) {
                helper.assertTrue(helper.getLevel().getEntity(s.getVillagerId()) instanceof TownVillager v && v.isAlive(),
                        "settler entity missing: " + s.getFullName());
                helper.getLevel().getEntity(s.getVillagerId()).discard();
            }
            helper.succeed();
        });
    }

    @GameTest(template = "test_field")
    public static void registrySpawnsRecruitWithJob(GameTestHelper helper) {
        UUID village = UUID.randomUUID();
        var registry = HearthServices.villagerRegistryOrStub();
        var id = registry.spawnVillager(helper.getLevel(), village, helper.absolutePos(new BlockPos(7, 1, 3)),
                com.hearthandcrown.api.model.ProfessionType.MINER);
        helper.assertTrue(id.isPresent(), "spawnVillager returned empty");
        var profile = registry.getProfile(id.get()).orElseThrow();
        helper.assertTrue(profile.getProfession() == com.hearthandcrown.api.model.ProfessionType.MINER, "job not set");
        helper.assertTrue(registry.getVillagers(village).size() == 1, "recruit not in the village");
        helper.assertTrue(helper.getLevel().getEntity(id.get()) instanceof TownVillager, "no entity");
        helper.getLevel().getEntity(id.get()).discard();
        helper.succeed();
    }
}
