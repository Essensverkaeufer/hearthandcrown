package com.hearthandcrown.worldsim;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.BuildingRegistryImpl;
import com.hearthandcrown.villager.Thought;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Illness cures (#99) and villager reactions to illness and fire (#73). */
@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class IllnessGameTests {

    private IllnessGameTests() {
    }

    private static void makeSick(GameTestHelper helper, TownVillager v, UUID village) {
        DisasterLedger.get(helper.getLevel()).sick.put(v.getUUID(),
                new DisasterLedger.Illness(village, helper.getLevel().getGameTime() + 24000));
    }

    @GameTest(template = "test_floor")
    public static void apiReportsAndCuresIllness(GameTestHelper helper) {
        TownVillager v = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 2);
        helper.runAfterDelay(2, () -> {
            var worldSim = HearthServices.worldSimOrStub();
            helper.assertTrue(!worldSim.isSick(v.getUUID()), "healthy villager reported sick");
            makeSick(helper, v, UUID.randomUUID());
            helper.assertTrue(worldSim.isSick(v.getUUID()), "sick villager not reported");
            helper.assertTrue(worldSim.cure(helper.getLevel(), v.getUUID()), "cure failed");
            helper.assertTrue(!worldSim.isSick(v.getUUID()) && !worldSim.cure(helper.getLevel(), v.getUUID()),
                    "still sick after the cure");
            helper.succeed();
        });
    }

    @GameTest(template = "test_floor", timeoutTicks = 300)
    public static void sickVillagerShowsSickBubble(GameTestHelper helper) {
        TownVillager v = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 2);
        helper.runAfterDelay(2, () -> makeSick(helper, v, UUID.randomUUID()));
        helper.succeedWhen(() -> helper.assertTrue(v.getThought() == Thought.SICK, "thought is " + v.getThought()));
    }

    @GameTest(template = "test_field", timeoutTicks = 900)
    public static void apothecaryBringsRemedyToPatient(GameTestHelper helper) {
        helper.getLevel().setDayTime(2000);
        BlockPos inputRel = new BlockPos(2, 2, 1);
        BlockPos outputRel = new BlockPos(4, 2, 1);
        helper.setBlock(inputRel, Blocks.CHEST);
        helper.setBlock(outputRel, Blocks.CHEST);
        ResourceLocation remedyId = ResourceLocation.fromNamespaceAndPath("hearthandcrown", "herbal_remedy");
        Container output = (Container) helper.getBlockEntity(outputRel);
        output.setItem(0, new ItemStack(BuiltInRegistries.ITEM.get(remedyId), 2));
        UUID village = UUID.randomUUID();
        ((BuildingRegistryImpl) HearthServices.buildingsOrStub()).registerOrUpdate(new RoomInstance(UUID.randomUUID(),
                village, RoomType.APOTHECARY, helper.absolutePos(new BlockPos(1, 2, 1)),
                helper.absolutePos(new BlockPos(0, 2, 0)), helper.absolutePos(new BlockPos(6, 3, 2)), 1, 1, true));

        TownVillager apothecary = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 3, 2, 3);
        TownVillager patient = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 12, 2, 5);
        helper.runAfterDelay(2, () -> {
            var a = apothecary.profile().orElseThrow();
            a.setTraits(List.of());
            a.setVillageId(village);
            a.setProfession(ProfessionType.APOTHECARY);
            var p = patient.profile().orElseThrow();
            p.setTraits(List.of());
            p.setVillageId(village);
            makeSick(helper, patient, village);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(!HearthServices.worldSimOrStub().isSick(patient.getUUID()), "patient still sick; apothecary " + apothecary.getActivity() + " " + apothecary.goalSelectorRunning() + " prof=" + apothecary.profile().map(x -> x.getProfession()).orElse(null) + " d=" + Math.sqrt(apothecary.distanceToSqr(patient)) + " t=" + helper.getLevel().getDayTime());
            helper.assertTrue(output.getItem(0).getCount() == 1, "remedy not taken from the apothecary stock");
        });
    }

    @GameTest(template = "test_field")
    public static void villagerPlansEscapeFromFire(GameTestHelper helper) {
        BlockPos fireRel = new BlockPos(5, 2, 3);
        helper.setBlock(fireRel.below(), Blocks.NETHERRACK);
        helper.setBlock(fireRel, Blocks.FIRE);
        UUID village = UUID.randomUUID();
        DisasterLedger.get(helper.getLevel()).fires.put(village, helper.absolutePos(fireRel));
        TownVillager v = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 7, 2, 3);
        // Ground navigation only plans once the mob stands on the ground, so give it a few ticks.
        helper.runAfterDelay(10, () -> {
            try {
                var flee = new com.hearthandcrown.ai.schedule.FleeFireGoal(v);
                helper.assertTrue(flee.planEscape(), "no escape planned with fire " + Math.sqrt(v.distanceToSqr(
                        helper.absolutePos(fireRel).getCenter())) + " blocks away, onGround=" + v.onGround()
                        + " fireNear=" + HearthServices.worldSimOrStub().isFireNear(helper.getLevel(), v.blockPosition(), 4));
                double d = flee.safeSpot().distanceTo(helper.absolutePos(fireRel).getCenter());
                helper.assertTrue(d > com.hearthandcrown.ai.schedule.FleeFireGoal.DANGER_RADIUS,
                        "escape spot only " + d + " blocks from the fire");
            } finally {
                DisasterLedger.get(helper.getLevel()).fires.remove(village);
            }
            helper.succeed();
        });
    }
}
