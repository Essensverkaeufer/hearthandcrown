package com.hearthandcrown.worldsim;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.BuildingRegistryImpl;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Defenders take gear from the barracks (#241). */
@GameTestHolder("hearthandcrown")
@PrefixGameTestTemplate(false)
public final class GuardGearGameTests {

    private GuardGearGameTests() {
    }

    @GameTest(template = "test_floor")
    public static void defendersArmThemselvesFromTheBarracks(GameTestHelper helper) {
        BlockPos chestRel = new BlockPos(0, 2, 0);
        helper.setBlock(chestRel, Blocks.CHEST);
        Container chest = (Container) helper.getBlockEntity(chestRel);
        chest.setItem(0, new ItemStack(Items.WOODEN_SWORD));
        chest.setItem(1, new ItemStack(Items.IRON_SWORD));
        chest.setItem(2, new ItemStack(Items.IRON_CHESTPLATE));
        chest.setItem(3, new ItemStack(Items.BOW));
        UUID village = UUID.randomUUID();
        BlockPos at = helper.absolutePos(chestRel);
        ((BuildingRegistryImpl) HearthServices.buildingsOrStub()).registerOrUpdate(new RoomInstance(UUID.randomUUID(),
                village, RoomType.BARRACKS, at, at, at.offset(2, 1, 2), 1, 4, true));
        TownVillager guard = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 2);
        TownVillager archer = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 3, 2, 3);
        TownVillager veteran = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 1, 2, 3);
        helper.runAfterDelay(2, () -> {
            for (var e : List.of(List.of(guard, ProfessionType.GUARD), List.of(archer, ProfessionType.ARCHER),
                    List.of(veteran, ProfessionType.KNIGHT))) {
                var v = (TownVillager) e.get(0);
                v.profile().orElseThrow().setVillageId(village);
                v.profile().orElseThrow().setProfession((ProfessionType) e.get(1));
            }
            veteran.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD)); // a player's gift
            var level = helper.getLevel();
            GuardOutfitter.outfit(level, guard);
            helper.assertTrue(guard.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.IRON_SWORD), "guard should take the iron sword");
            helper.assertTrue(guard.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE), "guard should wear the chestplate");
            GuardOutfitter.outfit(level, archer);
            helper.assertTrue(archer.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.BOW), "archer should take the bow");
            GuardOutfitter.outfit(level, veteran);
            helper.assertTrue(veteran.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.DIAMOND_SWORD), "player-given diamond sword kept");
            helper.assertTrue(chest.getItem(0).is(Items.WOODEN_SWORD), "the worse sword stays in storage");
            helper.succeed();
        });
    }
}
