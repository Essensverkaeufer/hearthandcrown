package com.hearthandcrown.production;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

import com.hearthandcrown.api.model.RoomType;

/** Modded storage support (#98): chests, barrels and item-handler storage all work as workshop stock. */
@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class StorageGameTests {

    private StorageGameTests() {
    }

    @GameTest(template = "test_floor")
    public static void chestsAndBarrelsAreStorageButFurnacesAreNot(GameTestHelper helper) {
        helper.setBlock(new BlockPos(0, 2, 0), Blocks.CHEST);
        helper.setBlock(new BlockPos(2, 2, 0), Blocks.BARREL);
        helper.setBlock(new BlockPos(4, 2, 0), Blocks.FURNACE);
        helper.assertTrue(Storage.at(helper.getLevel(), helper.absolutePos(new BlockPos(0, 2, 0))) != null, "chest is not storage");
        helper.assertTrue(Storage.at(helper.getLevel(), helper.absolutePos(new BlockPos(2, 2, 0))) != null, "barrel is not storage");
        helper.assertTrue(Storage.at(helper.getLevel(), helper.absolutePos(new BlockPos(4, 2, 0))) == null, "a furnace must not count as storage");
        helper.assertTrue(Storage.at(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 1))) == null, "air is not storage");
        helper.succeed();
    }

    @GameTest(template = "test_floor")
    public static void workshopCraftsFromBarrelIntoChest(GameTestHelper helper) {
        helper.setBlock(new BlockPos(0, 2, 0), Blocks.BARREL);
        helper.setBlock(new BlockPos(4, 2, 0), Blocks.CHEST);
        Storage in = Storage.at(helper.getLevel(), helper.absolutePos(new BlockPos(0, 2, 0)));
        Storage out = Storage.at(helper.getLevel(), helper.absolutePos(new BlockPos(4, 2, 0)));
        in.setItem(0, new ItemStack(Items.WHEAT, 4));
        helper.assertTrue(WorkshopCrafting.craft(in, out, flour(helper), false) == WorkshopCrafting.Result.CRAFTED, "barrel input failed");
        helper.assertTrue(in.getItem(0).getCount() == 2 && out.getItem(0).is(flourItem()), "wrong stock after crafting");
        helper.succeed();
    }

    @GameTest(template = "test_floor")
    public static void workshopCraftsThroughItemHandlerStorage(GameTestHelper helper) {
        // The shape Sophisticated Storage / Create vaults expose: a bare IItemHandler, no vanilla Container.
        ItemStackHandler inHandler = new ItemStackHandler(9);
        ItemStackHandler outHandler = new ItemStackHandler(9);
        inHandler.setStackInSlot(3, new ItemStack(Items.WHEAT, 5));
        Storage in = Storage.ofHandler(BlockPos.ZERO, inHandler);
        Storage out = Storage.ofHandler(BlockPos.ZERO.above(), outHandler);
        helper.assertTrue(in.isModded() && in.getContainerSize() == 9, "handler not wrapped");
        helper.assertTrue(WorkshopCrafting.craft(in, out, flour(helper), false) == WorkshopCrafting.Result.CRAFTED, "handler input failed");
        helper.assertTrue(WorkshopCrafting.craft(in, out, flour(helper), false) == WorkshopCrafting.Result.CRAFTED, "second batch failed");
        helper.assertTrue(inHandler.getStackInSlot(3).getCount() == 1, "wheat not taken from the handler: " + inHandler.getStackInSlot(3));
        int flour = 0;
        for (int i = 0; i < outHandler.getSlots(); i++) {
            if (outHandler.getStackInSlot(i).is(flourItem())) flour += outHandler.getStackInSlot(i).getCount();
        }
        helper.assertTrue(flour == 2, "expected 2 flour in the handler, got " + flour);
        helper.assertTrue(WorkshopCrafting.craft(in, out, flour(helper), false) == WorkshopCrafting.Result.MISSING_INPUTS,
                "1 wheat should not be enough");
        helper.succeed();
    }

    private static WorkshopRecipe flour(GameTestHelper helper) {
        WorkshopRecipe r = WorkshopRecipes.atStation(helper.getLevel().getServer(), RoomType.MILL)
                .get(ResourceLocation.fromNamespaceAndPath("hearthandcrown", "flour"));
        helper.assertTrue(r != null, "flour recipe missing");
        return r;
    }

    private static net.minecraft.world.item.Item flourItem() {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("hearthandcrown", "flour"));
    }
}
