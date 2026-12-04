package com.hearthandcrown.compat;

import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class CuriosSignetGameTests {

    @GameTest(template = "test_floor")
    public static void hasMayorsSignetDetectsOffhandAndWorksWithoutCurios(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            helper.assertFalse(CuriosCompat.hasMayorsSignet(player),
                    "Player without signet must return false");

            player.setItemInHand(InteractionHand.OFF_HAND,
                    new ItemStack(HearthAndCrownMod.MAYORS_SIGNET.get()));
            helper.assertTrue(CuriosCompat.hasMayorsSignet(player),
                    "Player holding Mayor's Signet in offhand must return true");
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }
}
