package com.hearthandcrown.worldsim;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.BuildingRegistryImpl;
import com.hearthandcrown.core.village.VillageSavedData;
import com.hearthandcrown.villager.VillagerModule;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class CaravanEscortGameTests {
    private CaravanEscortGameTests() {}

    @GameTest(template = "test_floor", batch = "caravan_escort", timeoutTicks = 40)
    public static void guardsPreventCaravanLossAndEarnBonus(GameTestHelper helper) {
        var relative = new BlockPos(2, 2, 2);
        helper.setBlock(relative, Blocks.BARREL);
        var post = helper.absolutePos(relative);
        var barrel = (Container) helper.getBlockEntity(relative);
        var level = helper.getLevel();
        var towns = VillageSavedData.get(level);
        var town = towns.createVillage("Caravan escort test", post, UUID.randomUUID());
        UUID village = town.villageId();
        int wealth = VillageTrade.AMBUSH_MIN_TREASURY;
        towns.depositEmeralds(village, wealth);
        int size = 16;
        helper.assertTrue(VillageTrade.receivedCargo(size, wealth, false, 0) == 11,
                "A successful ambush must remove part of the unguarded cargo");
        helper.assertTrue(VillageTrade.receivedCargo(size, wealth - 1, false, 0) == size
                        && VillageTrade.receivedCargo(size, wealth, false, 99) == size,
                "Village wealth and the ambush chance must both apply");
        helper.assertTrue(VillageTrade.receivedCargo(size, wealth, true, 0) == 17,
                "Escorts must prevent the same ambush and grant bonus cargo");

        var buildings = (BuildingRegistryImpl) HearthServices.buildingsOrStub();
        UUID roomId = UUID.randomUUID();
        buildings.registerOrUpdate(new RoomInstance(roomId, village, RoomType.MARKET, post, post,
                post, 1, 1, true));
        var guard = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 1, 2, 2);
        helper.runAfterDelay(3, () -> {
            try {
                var profile = guard.profile().orElseThrow();
                profile.setVillageId(village);
                helper.assertTrue(!VillageTrade.hasActiveEscort(level, town),
                        "An ordinary resident must not count as an escort");
                // Match the barracks-training path, which stores the guard assignment in DefenseLedger.
                DefenseLedger.get(level).assignments.put(guard.getUUID(),
                        new DefenseLedger.Assignment(village, ProfessionType.GUARD, java.util.List.of()));
                helper.assertTrue(VillageTrade.hasActiveEscort(level, town), "A present trained guard must escort");

                long now = level.getGameTime();
                var ledger = new TradeLedger();
                var route = new TradeLedger.Route(UUID.fromString("a843ad45-1702-42d7-8cb7-627cd52a811b"),
                        village, 1, post, ResourceLocation.withDefaultNamespace("wheat"), size, true, now, 2);
                barrel.setItem(0, new ItemStack(Items.EMERALD, size * 2));
                helper.assertTrue(VillageTrade.advance(level, ledger, route, now)
                                && barrel.countItem(Items.WHEAT) == 17 && barrel.countItem(Items.EMERALD) == 0,
                        "A guarded route must actually deliver the bonus for the original cost");
                helper.succeed();
            } finally {
                DefenseLedger.get(level).assignments.remove(guard.getUUID());
                buildings.remove(village, roomId);
                guard.discard();
            }
        });
    }
}
