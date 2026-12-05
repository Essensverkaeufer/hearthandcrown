package com.hearthandcrown.production;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.IVillagerProfile;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.BuildingRegistryImpl;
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
public final class WorkshopBoostGameTests {
    private WorkshopBoostGameTests() {}

    @GameTest(template = "test_floor")
    public static void workshopsReserveFuelAndWearToolsOnlyOnSuccess(GameTestHelper helper) {
        BlockPos inputRel = new BlockPos(1, 2, 1);
        BlockPos outputRel = new BlockPos(2, 2, 1);
        helper.setBlock(inputRel, Blocks.BARREL);
        helper.setBlock(outputRel, Blocks.BARREL);
        var input = (Container) helper.getBlockEntity(inputRel);
        var output = (Container) helper.getBlockEntity(outputRel);
        var inputPos = helper.absolutePos(inputRel);
        var outputPos = helper.absolutePos(outputRel);
        var lower = new BlockPos(Math.min(inputPos.getX(), outputPos.getX()), inputPos.getY(),
                Math.min(inputPos.getZ(), outputPos.getZ()));
        var upper = new BlockPos(Math.max(inputPos.getX(), outputPos.getX()), inputPos.getY(),
                Math.max(inputPos.getZ(), outputPos.getZ()));
        var citizen = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 2);
        var buildings = (BuildingRegistryImpl) HearthServices.buildingsOrStub();
        UUID village = UUID.randomUUID();
        UUID roomId = UUID.randomUUID();

        helper.runAfterDelay(3, () -> {
            try {
                var worker = citizen.profile().orElseThrow();
                var smithy = new RoomInstance(roomId, village, RoomType.SMITHY, inputPos, lower, upper, 1, 1, true);
                buildings.registerOrUpdate(smithy);
                input.setItem(0, new ItemStack(Items.RAW_IRON, 2));
                input.setItem(1, new ItemStack(Items.COAL));
                helper.assertTrue(craft(helper, smithy, worker, "iron_ingots", inputPos, outputPos)
                                == WorkshopCrafting.Result.STILL_WORKING && input.countItem(Items.COAL) == 1,
                        "The recipe's own coal is not spare fuel");

                input.setItem(1, new ItemStack(Items.COAL, 2));
                for (int slot = 0; slot < output.getContainerSize(); slot++) {
                    output.setItem(slot, new ItemStack(Items.STONE, 64));
                }
                helper.assertTrue(craft(helper, smithy, worker, "iron_ingots", inputPos, outputPos)
                                == WorkshopCrafting.Result.OUTPUT_FULL && input.countItem(Items.COAL) == 2,
                        "A failed batch must not spend any fuel");
                output.clearContent();
                helper.assertTrue(craft(helper, smithy, worker, "iron_ingots", inputPos, outputPos)
                                == WorkshopCrafting.Result.CRAFTED && input.countItem(Items.COAL) == 0
                                && output.getItem(0).is(Items.IRON_INGOT),
                        "Spare coal must accelerate a batch and be consumed along with the recipe's coal");

                var sawmill = new RoomInstance(roomId, village, RoomType.SAWMILL, inputPos, lower, upper, 1, 1, true);
                buildings.registerOrUpdate(sawmill);
                input.setItem(0, new ItemStack(Items.OAK_LOG));
                input.setItem(1, new ItemStack(Items.IRON_AXE));
                helper.assertTrue(craft(helper, sawmill, worker, "oak_planks", inputPos, outputPos)
                                == WorkshopCrafting.Result.CRAFTED && input.getItem(1).is(Items.IRON_AXE)
                                && input.getItem(1).getDamageValue() == 1,
                        "The sawmill must accelerate work and spend one durability");
                helper.succeed();
            } finally {
                buildings.remove(village, roomId);
                citizen.discard();
            }
        });
    }

    private static WorkshopCrafting.Result craft(GameTestHelper helper, RoomInstance station, IVillagerProfile worker,
                                                  String name, BlockPos input, BlockPos output) {
        var level = helper.getLevel();
        var recipeId = ResourceLocation.fromNamespaceAndPath("hearthandcrown", name);
        var recipe = WorkshopRecipes.atStation(level.getServer(), station.type()).get(recipeId);
        helper.assertTrue(recipe != null, "Missing " + name);
        int ticks = WorkshopBoost.boostedTicks(WorkshopCrafting.requiredWorkTicks(recipe, worker));
        return WorkshopCrafting.craftBatch(level, station.villageId(), station, worker, recipeId, input, output, ticks);
    }
}
