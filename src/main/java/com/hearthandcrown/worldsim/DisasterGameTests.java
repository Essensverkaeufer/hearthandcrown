package com.hearthandcrown.worldsim;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.villager.VillagerModule;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Set;
import java.util.UUID;

@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class DisasterGameTests {
    private DisasterGameTests() {}

    @GameTest(template = "test_floor", timeoutTicks = 120)
    public static void villagerExtinguishesRecordedFire(GameTestHelper helper) {
        var villager = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 2);
        var fire = new BlockPos(3, 3, 2);
        var water = new BlockPos(1, 2, 2);
        helper.setBlock(fire.below(), Blocks.NETHERRACK);
        helper.setBlock(fire, Blocks.FIRE);
        helper.setBlock(water, Blocks.WATER_CAULDRON);
        var level = helper.getLevel();
        var ledger = DisasterLedger.get(level);
        UUID village = UUID.randomUUID();
        helper.assertTrue(HearthServices.workTaskSources().stream().noneMatch(BucketBrigade.class::isInstance),
                "The schedule should not claim firefighting work");
        helper.runAfterDelay(3, () -> {
            villager.profile().orElseThrow().setVillageId(village);
            ledger.fires.put(village, helper.absolutePos(fire));
        });
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.AIR, fire);
            helper.assertBlockPresent(Blocks.CAULDRON, water);
            ledger.fires.remove(village);
            villager.discard();
        });
    }

    @GameTest(template = "test_floor", timeoutTicks = 120)
    public static void illnessAppliesAndExpires(GameTestHelper helper) {
        var villager = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 2);
        var level = helper.getLevel();
        var ledger = DisasterLedger.get(level);
        var village = new VillageData(UUID.randomUUID(), "Disaster test", villager.blockPosition(), Set.of(), 0, 0);
        var rules = new DisasterRules.Settings(false, 1, 1, 0, 0, 15, 18, 0.18);
        var illness = ResourceLocation.fromNamespaceAndPath("hearthandcrown", "illness");
        helper.runAfterDelay(3, () -> {
            var profile = villager.profile().orElseThrow();
            profile.setVillageId(village.villageId());
            helper.assertTrue(VillageDisasters.beginIllness(level, ledger, village, rules), "Expected an outbreak");
            helper.assertTrue(profile.getMoodModifiers().containsKey(illness), "Illness mood is absent");
            helper.assertTrue(villager.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(illness),
                    "Illness slowdown is absent");
            helper.succeedWhen(() -> {
                helper.assertTrue(!ledger.sick.containsKey(villager.getUUID()), "Illness has not expired");
                helper.assertTrue(!profile.getMoodModifiers().containsKey(illness), "Illness mood remains");
                helper.assertTrue(!villager.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(illness),
                        "Illness slowdown remains");
                villager.discard();
            });
        });
    }

    @GameTest(template = "test_floor")
    public static void disasterLedgerSurvivesSaveLoad(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess();
        var before = new DisasterLedger();
        UUID village = UUID.randomUUID();
        before.nextCheck.put(village, 24_000L);
        before.fires.put(village, new BlockPos(5, 65, -12));
        before.sick.put(UUID.randomUUID(), new DisasterLedger.Illness(village, 12_000));
        var after = DisasterLedger.load(before.save(new CompoundTag(), registry), registry);
        helper.assertTrue(before.nextCheck.equals(after.nextCheck), "Disaster calendar changed during save/load");
        helper.assertTrue(before.fires.equals(after.fires), "Fire locations changed during save/load");
        helper.assertTrue(before.sick.equals(after.sick), "Illness records changed during save/load");
        helper.succeed();
    }
}
