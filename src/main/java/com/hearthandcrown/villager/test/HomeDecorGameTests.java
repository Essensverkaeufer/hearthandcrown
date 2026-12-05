package com.hearthandcrown.villager.test;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.BuildingRegistryImpl;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.village.VillageSavedData;
import com.hearthandcrown.villager.HomeDecor;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import com.hearthandcrown.villager.profile.VillagerProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Happy villagers decorate their home (#249). */
@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HomeDecorGameTests {

    private HomeDecorGameTests() {
    }

    /** Furnishes a 3x3 home on the floor: bed, crafting table, a plank "table". Returns the room. */
    private static RoomInstance furnishedHome(GameTestHelper helper, UUID village) {
        BlockPos foot = helper.absolutePos(new BlockPos(1, 2, 2));
        helper.getLevel().setBlock(foot, Blocks.RED_BED.defaultBlockState()
                .setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT), 3);
        helper.getLevel().setBlock(foot.north(), Blocks.RED_BED.defaultBlockState()
                .setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD), 3);
        helper.setBlock(new BlockPos(3, 2, 1), Blocks.CRAFTING_TABLE);
        helper.setBlock(new BlockPos(3, 2, 3), Blocks.OAK_PLANKS);
        RoomInstance home = new RoomInstance(UUID.randomUUID(), village, RoomType.HOUSE_TIER_1,
                helper.absolutePos(new BlockPos(2, 2, 2)), helper.absolutePos(new BlockPos(1, 2, 1)),
                helper.absolutePos(new BlockPos(3, 4, 3)), 1, 2, true);
        ((BuildingRegistryImpl) HearthServices.buildingsOrStub()).registerOrUpdate(home);
        return home;
    }

    @GameTest(template = "test_floor")
    public static void decorationsFillFreeSpotsUpToTheCap(GameTestHelper helper) {
        var level = helper.getLevel();
        UUID village = VillageSavedData.get(level).createVillage("Cosyton", helper.absolutePos(new BlockPos(2, 2, 2)),
                UUID.randomUUID()).villageId();
        RoomInstance home = furnishedHome(helper, village);
        RandomSource random = RandomSource.create(249);

        List<HomeDecor.Decoration> placed = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            HomeDecor.Decoration d = HomeDecor.tryDecorate(level, home, random);
            if (d != null) placed.add(d);
        }
        helper.assertTrue(placed.size() == HomeDecor.CAP_PER_ROOM, "expected " + HomeDecor.CAP_PER_ROOM
                + " decorations, placed " + placed);
        helper.assertTrue(HomeDecor.countDecorations(level, home) == HomeDecor.CAP_PER_ROOM, "cap exceeded");
        helper.assertTrue(placed.get(0).state().is(Blocks.LANTERN), "an unlit home should get a lantern first, got "
                + placed.get(0).state());
        for (HomeDecor.Decoration d : placed) {
            BlockPos p = d.pos();
            boolean inside = p.getX() >= home.minCorner().getX() && p.getX() <= home.maxCorner().getX()
                    && p.getY() >= home.minCorner().getY() && p.getY() <= home.maxCorner().getY()
                    && p.getZ() >= home.minCorner().getZ() && p.getZ() <= home.maxCorner().getZ();
            helper.assertTrue(inside, "decoration outside the room: " + p);
        }
        helper.assertBlockPresent(Blocks.CRAFTING_TABLE, new BlockPos(3, 2, 1));
        helper.assertBlockPresent(Blocks.OAK_PLANKS, new BlockPos(3, 2, 3));
        helper.assertBlockPresent(Blocks.RED_BED, new BlockPos(1, 2, 2));
        helper.assertBlockPresent(Blocks.RED_BED, new BlockPos(1, 2, 1));
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(3, 3, 1)); // nothing on the workstation
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(1, 3, 1)); // nothing on the bed
        helper.succeed();
    }

    /** Own batch: moves the clock to the evening. */
    @GameTest(template = "test_floor", batch = "home_decor", timeoutTicks = 600)
    public static void happyVillagerDecoratesTheirHomeInTheEvening(GameTestHelper helper) {
        var level = helper.getLevel();
        level.setDayTime(12000); // 18:00, free time
        TownVillager v = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 3);
        UUID village = VillageSavedData.get(level).createVillage("Cosyton", helper.absolutePos(new BlockPos(2, 2, 2)),
                UUID.randomUUID()).villageId();
        RoomInstance home = furnishedHome(helper, village);
        helper.runAfterDelay(2, () -> {
            VillagerProfile p = v.profile().orElseThrow();
            p.setTraits(List.of());
            p.setVillageId(village);
            p.putMoodModifier(ResourceLocation.fromNamespaceAndPath("hearthandcrown", "test_joy"),
                    new VillagerProfile.MoodModifier(80f, Long.MAX_VALUE));
            HearthServices.buildingsOrStub().claimBedInRoom(village, p.getVillagerId(), home.roomId());
        });
        helper.succeedWhen(() -> {
            level.setDayTime(12000);
            int n = HomeDecor.countDecorations(level, home);
            float mood = v.profile().map(VillagerProfile::getHappiness).orElse(-1f);
            helper.assertTrue(n >= 1, "no decoration yet (mood " + mood + ", activity " + v.getActivity()
                    + ", goals " + v.goalSelectorRunning() + ")");
        });
    }
}
