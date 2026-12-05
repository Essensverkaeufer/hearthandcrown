package com.hearthandcrown.economy;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.BuildingRegistryImpl;
import com.hearthandcrown.production.WorkshopCrafting;
import com.hearthandcrown.production.WorkshopRecipes;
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

import java.util.Set;
import java.util.UUID;

@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class WarehouseStockGameTests {
    private WarehouseStockGameTests() {}

    @GameTest(template = "test_floor", batch = "warehouse_stock_timing", timeoutTicks = 130)
    public static void shortageSpeedsBakeryUntilWarehouseRecovers(GameTestHelper helper) {
        BlockPos stock = new BlockPos(1, 2, 1);
        BlockPos input = new BlockPos(2, 2, 1);
        BlockPos output = new BlockPos(3, 2, 1);
        for (BlockPos pos : new BlockPos[]{stock, input, output}) {
            helper.setBlock(pos, Blocks.BARREL);
        }
        var level = helper.getLevel();
        var bakeryInput = (Container) helper.getBlockEntity(input);
        var bakeryOutput = (Container) helper.getBlockEntity(output);
        var warehouse = (Container) helper.getBlockEntity(stock);
        var citizen = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 2);

        UUID villageId = UUID.randomUUID();
        var buildings = (BuildingRegistryImpl) HearthServices.buildingsOrStub();
        BlockPos stockPos = helper.absolutePos(stock);
        BlockPos inputPos = helper.absolutePos(input);
        BlockPos outputPos = helper.absolutePos(output);
        var warehouseRoom = new RoomInstance(UUID.randomUUID(), villageId, RoomType.WAREHOUSE, stockPos,
                stockPos, stockPos, 1, 1, true);
        var lower = new BlockPos(Math.min(inputPos.getX(), outputPos.getX()), inputPos.getY(),
                Math.min(inputPos.getZ(), outputPos.getZ()));
        var upper = new BlockPos(Math.max(inputPos.getX(), outputPos.getX()), inputPos.getY(),
                Math.max(inputPos.getZ(), outputPos.getZ()));
        var bakery = new RoomInstance(UUID.randomUUID(), villageId, RoomType.BAKERY, inputPos,
                lower, upper, 1, 1, true);
        buildings.registerOrUpdate(warehouseRoom);
        buildings.registerOrUpdate(bakery);

        helper.runAfterDelay(3, () -> {
            var profile = citizen.profile().orElseThrow();
            profile.setVillageId(villageId);
            citizen.setNoAi(true);
            var id = ResourceLocation.fromNamespaceAndPath("hearthandcrown", "bread");
            var recipe = WorkshopRecipes.atStation(level.getServer(), RoomType.BAKERY).get(id);
            helper.assertTrue(recipe != null, "Bread recipe must load");
            var dough = recipe.ingredients().getFirst().ingredient().getItems()[0];
            bakeryInput.setItem(0, dough.copyWithCount(2));
            warehouse.setItem(0, new ItemStack(Items.BREAD, 15));
            warehouse.setItem(1, new ItemStack(Items.COAL, 16));
            warehouse.setItem(2, new ItemStack(Items.OAK_PLANKS, 24));
            int normalTicks = WorkshopCrafting.requiredWorkTicks(recipe, profile);
            int boostedTicks = normalTicks - normalTicks / 4;

            helper.assertTrue(WarehouseStock.lowStock(level, villageId).equals(Set.of(Items.BREAD)),
                    "Only bread is below its datapack target");
            helper.assertTrue(HearthServices.economyOrStub().evaluateVillagerNeeds(villageId, profile).needs()
                            .stream().anyMatch(need -> need.needId().equals("warehouse_stock") && !need.isSatisfied()),
                    "Needs tracking must report the shortage");
            helper.assertTrue(WorkshopCrafting.craftBatch(level, villageId, bakery, profile, id,
                    inputPos, outputPos, boostedTicks - 1) == WorkshopCrafting.Result.STILL_WORKING,
                    "The boosted recipe still requires work");
            helper.assertTrue(WorkshopCrafting.craftBatch(level, villageId, bakery, profile, id,
                    inputPos, outputPos, boostedTicks) == WorkshopCrafting.Result.CRAFTED
                    && bakeryOutput.getItem(0).is(Items.BREAD), "Bread must craft earlier while stock is low");

            warehouse.setItem(0, new ItemStack(Items.BREAD, 16));
            long sampledAt = level.getGameTime();
            helper.runAfterDelay(WarehouseStock.SAMPLE_TICKS, () -> {
                try {
                    helper.assertTrue(WarehouseStock.lowStock(level, villageId).isEmpty(),
                            "Replenishing bread must clear the shortage after " + (level.getGameTime() - sampledAt)
                                    + " ticks; barrel has " + warehouse.getItem(0));
                    helper.assertTrue(WorkshopCrafting.craftBatch(level, villageId, bakery, profile, id,
                            inputPos, outputPos, boostedTicks) == WorkshopCrafting.Result.STILL_WORKING,
                            "Crafting must return to normal speed after recovery");
                    helper.succeed();
                } finally {
                    buildings.remove(villageId, bakery.roomId());
                    buildings.remove(villageId, warehouseRoom.roomId());
                    citizen.discard();
                }
            });
        });
    }
}
