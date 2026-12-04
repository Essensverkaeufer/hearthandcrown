package com.hearthandcrown.ai.test;

import com.hearthandcrown.ai.road.VillagerSpeed;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Road pathing and speed tests (#15). Run with {@code ./gradlew runGameTestServer}. */
@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RoadGameTests {

    private RoadGameTests() {
    }

    @GameTest(template = "test_floor")
    public static void pavedRoadGivesSpeedBonus(GameTestHelper helper) {
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE_BRICKS);
            }
        }
        TownVillager villager = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 2);
        helper.succeedWhen(() -> {
            AttributeModifier mod = villager.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(VillagerSpeed.ROAD_SPEED);
            helper.assertTrue(mod != null && mod.amount() == 0.35, "expected +35% road speed, got " + mod);
        });
    }

    @GameTest(template = "test_floor")
    public static void plainGroundGivesNoBonus(GameTestHelper helper) {
        TownVillager villager = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 2);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(villager.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(VillagerSpeed.ROAD_SPEED) == null,
                    "unexpected road bonus on plain stone");
            helper.succeed();
        });
    }

    /**
     * Straight line start->goal is 12 blocks off-road; a dirt-path detour along z=1 is 16 blocks.
     * With the off-road malus the planner must take the road.
     */
    @GameTest(template = "test_field")
    public static void pathPrefersRoadDetour(GameTestHelper helper) {
        for (int x = 1; x <= 13; x++) {
            helper.setBlock(x, 1, 1, Blocks.DIRT_PATH);
        }
        for (int z = 1; z <= 3; z++) {
            helper.setBlock(1, 1, z, Blocks.DIRT_PATH);
            helper.setBlock(13, 1, z, Blocks.DIRT_PATH);
        }
        TownVillager villager = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 1, 2, 3);
        helper.runAfterDelay(2, () -> {
            villager.getNavigation().stop();
            BlockPos goal = helper.absolutePos(new BlockPos(13, 2, 3));
            Path path = villager.getNavigation().createPath(goal, 0);
            helper.assertTrue(path != null && path.canReach(), "no path found");
            int onRoad = 0;
            for (int i = 0; i < path.getNodeCount(); i++) {
                Node n = path.getNode(i);
                BlockPos below = new BlockPos(n.x, n.y - 1, n.z);
                BlockPos at = new BlockPos(n.x, n.y, n.z);
                if (helper.getLevel().getBlockState(below).is(Blocks.DIRT_PATH)
                        || helper.getLevel().getBlockState(at).is(Blocks.DIRT_PATH)) {
                    onRoad++;
                }
            }
            float share = onRoad / (float) path.getNodeCount();
            StringBuilder nodes = new StringBuilder();
            BlockPos origin = helper.absolutePos(BlockPos.ZERO);
            for (int i = 0; i < path.getNodeCount(); i++) {
                Node n = path.getNode(i);
                nodes.append('(').append(n.x - origin.getX()).append(',').append(n.y - origin.getY()).append(',')
                        .append(n.z - origin.getZ()).append(" m=").append(n.costMalus).append(')');
            }
            helper.assertTrue(share >= 0.75f, "path ignores the road: " + onRoad + "/" + path.getNodeCount()
                    + " nodes on road, evaluator=" + villager.getNavigation().getNodeEvaluator().getClass().getSimpleName()
                    + " nodes=" + nodes);
            helper.succeed();
        });
    }
}
