package com.hearthandcrown.core;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class OnboardingGameTests {

    @GameTest(template = "test_floor")
    public static void onboardingRunsOncePerPlayer(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            CompoundTag modPersisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
            helper.assertTrue(modPersisted.getBoolean(OnboardingHandler.ONBOARDED_KEY),
                    "PlayerLoggedInEvent should mark player onboarded on first join");
            helper.assertFalse(OnboardingHandler.tryOnboard(player),
                    "Relog must not repeat onboarding");

            // Simulate a fresh player state and verify tryOnboard runs once then stops
            modPersisted.remove(OnboardingHandler.ONBOARDED_KEY);
            player.getPersistentData().put(Player.PERSISTED_NBT_TAG, modPersisted);
            helper.assertTrue(OnboardingHandler.tryOnboard(player),
                    "Fresh player should trigger onboarding");
            helper.assertFalse(OnboardingHandler.tryOnboard(player),
                    "Second call must not repeat onboarding");
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }
}
