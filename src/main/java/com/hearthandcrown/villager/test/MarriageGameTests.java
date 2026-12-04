package com.hearthandcrown.villager.test;

import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import com.hearthandcrown.villager.bond.PlayerBond;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Player marriage with a Promise Ring (#113). */
@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MarriageGameTests {

    private MarriageGameTests() {
    }

    @GameTest(template = "test_floor")
    public static void proposalNeedsDevotedBond(GameTestHelper helper) {
        TownVillager v = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 2);
        helper.runAfterDelay(2, () -> {
            var p = v.profile().orElseThrow();
            p.setTraits(List.of());
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            ItemStack ring = new ItemStack(VillagerModule.PROMISE_RING.get());
            PlayerBond.addBond(p, player.getUUID(), 50);
            helper.assertTrue(!PlayerBond.propose(helper.getLevel(), p, player, ring).changed(), "accepted at bond 50");
            helper.assertTrue(!ring.isEmpty() && p.getPlayerSpouse() == null, "ring taken or married on refusal");

            PlayerBond.addBond(p, player.getUUID(), 40); // 90
            helper.assertTrue(PlayerBond.propose(helper.getLevel(), p, player, ring).changed(), "refused at devoted bond");
            helper.assertTrue(ring.isEmpty() && player.getUUID().equals(p.getPlayerSpouse()), "not married");
            var greeting = PlayerBond.greeting(p, player.getUUID(), helper.getLevel().getRandom());
            helper.assertTrue(greeting.getContents() instanceof TranslatableContents t && t.getKey().endsWith("greet.spouse"),
                    "spouse greeting missing: " + greeting);
            int before = player.getInventory().items.stream().mapToInt(ItemStack::getCount).sum();
            PlayerBond.chat(helper.getLevel(), p, player, helper.getLevel().getRandom());
            int after = player.getInventory().items.stream().mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(after > before || p.getQuest() != null, "spouse should give a present when chatting");

            Player rival = helper.makeMockPlayer(GameType.SURVIVAL);
            PlayerBond.addBond(p, rival.getUUID(), 95);
            ItemStack ring2 = new ItemStack(VillagerModule.PROMISE_RING.get());
            helper.assertTrue(!PlayerBond.propose(helper.getLevel(), p, rival, ring2).changed() && !ring2.isEmpty(),
                    "a married villager accepted a second proposal");
            helper.succeed();
        });
    }
}
