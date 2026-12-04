package com.hearthandcrown.villager.test;

import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import com.hearthandcrown.villager.bond.Customization;
import com.hearthandcrown.villager.bond.PlayerBond;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Rename and equip villagers (#24). */
@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CustomizeGameTests {

    private CustomizeGameTests() {
    }

    @GameTest(template = "test_floor")
    public static void nameTagRenamesTheProfile(GameTestHelper helper) {
        TownVillager v = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 2);
        helper.runAfterDelay(2, () -> {
            var p = v.profile().orElseThrow();
            String before = p.getFullName();
            Player stranger = helper.makeMockPlayer(GameType.SURVIVAL);
            ItemStack tag = new ItemStack(Items.NAME_TAG);
            tag.set(DataComponents.CUSTOM_NAME, Component.literal("Ada Lovelace"));
            Customization.rename(helper.getLevel(), v, stranger, tag);
            helper.assertTrue(p.getFullName().equals(before) && !tag.isEmpty(), "a stranger renamed the villager");

            Player friend = helper.makeMockPlayer(GameType.SURVIVAL);
            PlayerBond.addBond(p, friend.getUUID(), PlayerBond.FRIEND);
            helper.assertTrue(Customization.rename(helper.getLevel(), v, friend, tag), "rename not handled");
            helper.assertTrue(p.getFullName().equals("Ada Lovelace"), "name is " + p.getFullName());
            helper.assertTrue(tag.isEmpty(), "name tag not used up");
            helper.succeed();
        });
    }

    @GameTest(template = "test_floor")
    public static void equipArmorAndGetTheOldPieceBack(GameTestHelper helper) {
        TownVillager v = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 2);
        helper.runAfterDelay(2, () -> {
            var p = v.profile().orElseThrow();
            Player friend = helper.makeMockPlayer(GameType.SURVIVAL);
            PlayerBond.addBond(p, friend.getUUID(), PlayerBond.FRIEND);
            ItemStack iron = new ItemStack(Items.IRON_CHESTPLATE);
            helper.assertTrue(Customization.equip(helper.getLevel(), v, p, friend, iron).changed(), "equip refused");
            helper.assertTrue(v.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE) && iron.isEmpty(),
                    "chestplate not worn");
            ItemStack diamond = new ItemStack(Items.DIAMOND_CHESTPLATE);
            Customization.equip(helper.getLevel(), v, p, friend, diamond);
            helper.assertTrue(v.getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE), "upgrade not worn");
            helper.assertTrue(friend.getInventory().countItem(Items.IRON_CHESTPLATE) == 1, "old chestplate not returned");
            ItemStack sword = new ItemStack(Items.IRON_SWORD);
            Customization.equip(helper.getLevel(), v, p, friend, sword);
            helper.assertTrue(v.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.IRON_SWORD), "sword not in hand");
            helper.assertTrue(!Customization.equip(helper.getLevel(), v, p, friend, new ItemStack(Items.BREAD)).changed(),
                    "bread is not wearable");
            helper.succeed();
        });
    }
}
