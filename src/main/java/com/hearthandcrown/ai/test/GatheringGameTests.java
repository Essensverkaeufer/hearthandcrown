package com.hearthandcrown.ai.test;

import com.hearthandcrown.ai.schedule.Gathering;
import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.BuildingRegistryImpl;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Lumberjacks and miners do physical work (#59). */
@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GatheringGameTests {

    private GatheringGameTests() {
    }

    /** Oak trunk of {@code height} on dirt at rel (x, 2, z), optionally with natural leaves on top. */
    private static BlockPos tree(GameTestHelper helper, int x, int z, int height, boolean leaves) {
        helper.setBlock(new BlockPos(x, 1, z), Blocks.DIRT);
        for (int y = 0; y < height; y++) helper.setBlock(new BlockPos(x, 2 + y, z), Blocks.OAK_LOG);
        if (leaves) {
            var leaf = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, false).setValue(LeavesBlock.DISTANCE, 1);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dz != 0) helper.setBlock(new BlockPos(x + dx, 1 + height, z + dz), leaf);
                }
            }
        }
        return helper.absolutePos(new BlockPos(x, 2, z));
    }

    private static RoomInstance room(GameTestHelper helper, RoomType type, BlockPos minRel, BlockPos maxRel, UUID village) {
        var r = new RoomInstance(UUID.randomUUID(), village, type, helper.absolutePos(minRel), helper.absolutePos(minRel),
                helper.absolutePos(maxRel), 1, 2, true);
        ((BuildingRegistryImpl) HearthServices.buildingsOrStub()).registerOrUpdate(r);
        return r;
    }

    @GameTest(template = "test_field")
    public static void fellsNaturalTreesButNotLogHouses(GameTestHelper helper) {
        UUID village = UUID.randomUUID();
        RoomInstance camp = room(helper, RoomType.LUMBER_CAMP, new BlockPos(0, 2, 0), new BlockPos(2, 3, 2), village);
        tree(helper, 12, 5, 3, false); // a log pillar without leaves: someone's build
        BlockPos base = tree(helper, 7, 3, 4, true);
        BlockPos found = Gathering.findTree(helper.getLevel(), camp, helper.absolutePos(new BlockPos(1, 2, 1)));
        helper.assertTrue(base.equals(found), "expected the natural tree at " + base + ", got " + found);
        List<ItemStack> drops = Gathering.fell(helper.getLevel(), base, null);
        int logs = drops.stream().filter(s -> s.is(Items.OAK_LOG)).mapToInt(ItemStack::getCount).sum();
        helper.assertTrue(logs == 4, "expected 4 logs, got " + drops);
        helper.assertTrue(helper.getLevel().getBlockState(base).is(Blocks.OAK_SAPLING), "no sapling replanted");
        helper.assertTrue(Gathering.findTree(helper.getLevel(), camp, base) == null, "the leafless pillar counted as a tree");
        helper.succeed();
    }

    @GameTest(template = "test_field", batch = "mining") // digs up to 10 blocks out: keep neighbours away
    public static void minesExposedRockOutsideRooms(GameTestHelper helper) {
        UUID village = UUID.randomUUID();
        RoomInstance mine = room(helper, RoomType.MINE, new BlockPos(1, 3, 1), new BlockPos(3, 4, 3), village);
        room(helper, RoomType.HOUSE_TIER_1, new BlockPos(9, 2, 1), new BlockPos(13, 4, 5), village);
        helper.setBlock(new BlockPos(10, 2, 2), Blocks.STONE); // inside the house: must stay
        helper.setBlock(new BlockPos(6, 2, 3), Blocks.STONE);   // free rock
        // The test floor is natural stone too, so the miner may dig it; what matters: never inside a room.
        boolean cobble = false;
        for (int i = 0; i < 40; i++) {
            BlockPos found = Gathering.findRock(helper.getLevel(), mine, helper.absolutePos(new BlockPos(2, 3, 2)));
            if (found == null) break;
            helper.assertTrue(!(found.getX() >= helper.absolutePos(new BlockPos(9, 2, 1)).getX()
                    && found.getX() <= helper.absolutePos(new BlockPos(13, 2, 1)).getX()
                    && found.getZ() >= helper.absolutePos(new BlockPos(9, 2, 1)).getZ()
                    && found.getZ() <= helper.absolutePos(new BlockPos(9, 2, 5)).getZ()
                    && found.getY() >= helper.absolutePos(new BlockPos(9, 2, 1)).getY()), "picked rock inside the house: " + found);
            var drops = Gathering.mine(helper.getLevel(), found, null);
            cobble |= drops.stream().anyMatch(s -> s.is(Items.COBBLESTONE));
        }
        helper.assertTrue(cobble, "stone should drop cobblestone");
        helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(10, 2, 2))).is(Blocks.STONE),
                "rock inside a room was touched");
        helper.succeed();
    }

    @GameTest(template = "test_field", timeoutTicks = 900)
    public static void lumberjackFellsATreeIntoTheCampChest(GameTestHelper helper) {
        helper.getLevel().setDayTime(2000);
        UUID village = UUID.randomUUID();
        helper.setBlock(new BlockPos(1, 2, 1), Blocks.CHEST);
        room(helper, RoomType.LUMBER_CAMP, new BlockPos(0, 2, 0), new BlockPos(3, 3, 3), village);
        BlockPos base = tree(helper, 9, 4, 3, true);
        TownVillager jack = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 2);
        helper.runAfterDelay(2, () -> {
            var p = jack.profile().orElseThrow();
            p.setTraits(List.of());
            p.setVillageId(village);
            p.setProfession(ProfessionType.LUMBERJACK);
        });
        helper.succeedWhen(() -> {
            var chest = (Container) helper.getBlockEntity(new BlockPos(1, 2, 1));
            int logs = 0;
            for (int i = 0; i < chest.getContainerSize(); i++) {
                if (chest.getItem(i).is(Items.OAK_LOG)) logs += chest.getItem(i).getCount();
            }
            helper.assertTrue(logs == 3, "camp chest has " + logs + " logs; tree base now "
                    + helper.getLevel().getBlockState(base) + ", jack " + jack.getActivity() + " " + jack.goalSelectorRunning());
        });
    }
}
