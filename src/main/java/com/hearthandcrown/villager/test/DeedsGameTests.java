package com.hearthandcrown.villager.test;

import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.Thought;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import com.hearthandcrown.villager.bond.PlayerDeeds;
import com.hearthandcrown.villager.profile.VillagerProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;

/** Villagers react to how the player treats them (#112). */
@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DeedsGameTests {

    private DeedsGameTests() {
    }

    /** Two peaceful villagers of one village, side by side, then {@code body}. */
    private static void pair(GameTestHelper helper, BiConsumer<TownVillager, TownVillager> body) {
        TownVillager a = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 1, 2, 2);
        TownVillager b = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 3, 2, 2);
        UUID village = UUID.randomUUID();
        helper.runAfterDelay(2, () -> {
            for (TownVillager v : List.of(a, b)) {
                VillagerProfile p = v.profile().orElseThrow();
                p.setTraits(List.of());
                p.setVillageId(village);
            }
            body.accept(a, b);
            helper.succeed();
        });
    }

    private static int bond(TownVillager v, Player player) {
        return v.profile().orElseThrow().getPlayerBond(player.getUUID());
    }

    @GameTest(template = "test_floor")
    public static void hittingAngersVictimAndWitness(GameTestHelper helper) {
        pair(helper, (a, b) -> {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            a.hurt(helper.getLevel().damageSources().playerAttack(player), 1f);
            helper.assertTrue(bond(a, player) == PlayerDeeds.HIT_VICTIM, "victim bond " + bond(a, player));
            helper.assertTrue(bond(b, player) == PlayerDeeds.HIT_WITNESS, "witness bond " + bond(b, player));
            helper.assertTrue(a.getThought() == Thought.ANGRY, "victim should be angry, is " + a.getThought());
        });
    }

    @GameTest(template = "test_floor")
    public static void killingAVillagerTurnsTheVillage(GameTestHelper helper) {
        pair(helper, (a, b) -> {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            a.hurt(helper.getLevel().damageSources().playerAttack(player), 1000f);
            helper.assertTrue(!a.isAlive(), "victim survived");
            helper.assertTrue(bond(b, player) <= PlayerDeeds.KILL_VILLAGE, "village bond after a killing: " + bond(b, player));
        });
    }

    @GameTest(template = "test_floor")
    public static void killingTheirAttackerEarnsThanks(GameTestHelper helper) {
        pair(helper, (a, b) -> {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            Zombie zombie = helper.spawn(EntityType.ZOMBIE, 2, 2, 4);
            zombie.setTarget(a);
            zombie.hurt(helper.getLevel().damageSources().playerAttack(player), 1000f);
            helper.assertTrue(!zombie.isAlive(), "zombie survived");
            helper.assertTrue(bond(a, player) == PlayerDeeds.RESCUE_TARGET, "rescued villager bond " + bond(a, player));
            helper.assertTrue(bond(b, player) == PlayerDeeds.RESCUE_WITNESS, "witness bond " + bond(b, player));
        });
    }
}
