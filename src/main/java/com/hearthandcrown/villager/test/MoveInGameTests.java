package com.hearthandcrown.villager.test;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.BuildingRegistryImpl;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.village.VillageSavedData;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import com.hearthandcrown.villager.bond.HomeAssignment;
import com.hearthandcrown.villager.social.SocialGraph;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** "Move in here" from the dialogue (#115). */
@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MoveInGameTests {

    private MoveInGameTests() {
    }

    @GameTest(template = "test_floor")
    public static void memberMovesCoupleIntoHouse(GameTestHelper helper) {
        TownVillager a = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 1, 2, 1);
        TownVillager b = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 3, 2, 1);
        helper.runAfterDelay(2, () -> {
            var level = helper.getLevel();
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            BlockPos inside = helper.absolutePos(new BlockPos(2, 2, 3));
            player.moveTo(inside.getX() + 0.5, inside.getY(), inside.getZ() + 0.5);
            UUID village = VillageSavedData.get(level).createVillage("Hearthome", inside, player.getUUID()).villageId();
            RoomInstance house = new RoomInstance(UUID.randomUUID(), village, RoomType.HOUSE_TIER_1, inside,
                    helper.absolutePos(new BlockPos(0, 2, 2)), helper.absolutePos(new BlockPos(4, 3, 4)), 1, 2, true);
            ((BuildingRegistryImpl) HearthServices.buildingsOrStub()).registerOrUpdate(house);
            var pa = a.profile().orElseThrow();
            var pb = b.profile().orElseThrow();
            pa.setVillageId(village);
            pb.setVillageId(village);
            SocialGraph.marry(level, pa, pb);

            helper.assertTrue(HomeAssignment.canMoveIn(level, pa, player), "member in a house with beds should offer move-in");
            helper.assertTrue(HomeAssignment.moveIn(level, pa, player).changed(), "move-in refused");
            var buildings = HearthServices.buildingsOrStub();
            helper.assertTrue(buildings.getHome(pa.getVillagerId()).map(h -> h.roomId().equals(house.roomId())).orElse(false),
                    "villager not living in the house");
            helper.assertTrue(buildings.getHome(pb.getVillagerId()).map(h -> h.roomId().equals(house.roomId())).orElse(false),
                    "spouse did not move along");
            helper.assertTrue(!HomeAssignment.canMoveIn(level, pa, player), "should not offer moving into their own home");

            Player stranger = helper.makeMockPlayer(GameType.SURVIVAL);
            stranger.moveTo(inside.getX() + 0.5, inside.getY(), inside.getZ() + 0.5);
            helper.assertTrue(!HomeAssignment.canMoveIn(level, pb, stranger), "non-members can't assign homes");
            helper.succeed();
        });
    }
}
