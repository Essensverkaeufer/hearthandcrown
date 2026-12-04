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
}
