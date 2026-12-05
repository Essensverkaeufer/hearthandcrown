package com.hearthandcrown.villager.test;

import com.hearthandcrown.api.model.Trait;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import com.hearthandcrown.villager.profile.VillagerProfile;
import com.hearthandcrown.villager.social.SocialGraph;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;

/** Relationships, marriage, children and grief (#22). */
@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SocialGameTests {

    private SocialGameTests() {
    }

    /** Spawns two villagers with fixed traits and the same village, then runs {@code body}. */
    private static void pair(GameTestHelper helper, Trait ta, Trait tb, BiConsumer<VillagerProfile, VillagerProfile> body) {
        TownVillager a = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 1, 2, 2);
        TownVillager b = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 3, 2, 2);
        UUID village = UUID.randomUUID();
        helper.runAfterDelay(2, () -> {
            VillagerProfile pa = a.profile().orElseThrow();
            VillagerProfile pb = b.profile().orElseThrow();
            pa.setTraits(List.of(ta));
            pb.setTraits(List.of(tb));
            pa.setVillageId(village);
            pb.setVillageId(village);
            body.accept(pa, pb);
            helper.succeed();
        });
    }

    @GameTest(template = "test_floor")
    public static void chatBuildsAffinityBothWays(GameTestHelper helper) {
        pair(helper, Trait.CHEERFUL, Trait.CHARMING, (a, b) -> {
            SocialGraph.chat(helper.getLevel(), a, b, helper.getLevel().getRandom());
            int ab = a.getAffinity(b.getVillagerId());
            helper.assertTrue(ab > 0, "compatible traits should build affinity, got " + ab);
            helper.assertTrue(ab == b.getAffinity(a.getVillagerId()), "affinity not symmetric");
        });
    }

    @GameTest(template = "test_floor")
    public static void courtingCoupleMarries(GameTestHelper helper) {
        pair(helper, Trait.CHEERFUL, Trait.CHARMING, (a, b) -> {
            a.setAffinity(b.getVillagerId(), 70);
            b.setAffinity(a.getVillagerId(), 70);
            SocialGraph.ChatOutcome first = SocialGraph.chat(helper.getLevel(), a, b, helper.getLevel().getRandom());
            helper.assertTrue(first == SocialGraph.ChatOutcome.COURTING, "expected courting, got " + first);
            a.setAffinity(b.getVillagerId(), 84);
            b.setAffinity(a.getVillagerId(), 84);
            SocialGraph.ChatOutcome second = SocialGraph.chat(helper.getLevel(), a, b, helper.getLevel().getRandom());
            helper.assertTrue(second == SocialGraph.ChatOutcome.MARRIED, "expected marriage, got " + second);
            helper.assertTrue(a.isMarried() && b.getVillagerId().equals(a.getPartner())
                    && b.isMarried() && a.getVillagerId().equals(b.getPartner()), "not married to each other");
        });
    }

    @GameTest(template = "test_floor")
    public static void siblingsNeverCourt(GameTestHelper helper) {
        pair(helper, Trait.CHEERFUL, Trait.CHARMING, (a, b) -> {
            UUID mother = UUID.randomUUID();
            a.setParents(List.of(mother));
            b.setParents(List.of(mother));
            a.setAffinity(b.getVillagerId(), 95);
            b.setAffinity(a.getVillagerId(), 95);
            SocialGraph.chat(helper.getLevel(), a, b, helper.getLevel().getRandom());
            helper.assertTrue(a.getPartner() == null && b.getPartner() == null, "siblings started courting");
        });
    }

    @GameTest(template = "test_floor")
    public static void childInheritsFromBothParents(GameTestHelper helper) {
        pair(helper, Trait.CHEERFUL, Trait.CHARMING, (a, b) -> {
            SocialGraph.marry(helper.getLevel(), a, b);
            TownVillager child = SocialGraph.spawnChild(helper.getLevel(), a, b, UUID.randomUUID(),
                    helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 3)), helper.getLevel().getRandom());
            VillagerProfile c = VillagerModule.REGISTRY.profile(child.getUUID()).orElseThrow();
            helper.assertTrue(child.isBaby(), "child is not a baby");
            helper.assertTrue(c.getTraits().contains(Trait.CHEERFUL) && c.getTraits().contains(Trait.CHARMING),
                    "child should inherit one trait from each parent, got " + c.getTraits());
            helper.assertTrue(c.getParents().containsAll(List.of(a.getVillagerId(), b.getVillagerId())), "parents not recorded");
            helper.assertTrue(a.getChildren().contains(c.getVillagerId()), "parent does not know child");
            helper.assertTrue(c.getSurname().equals(a.getSurname()), "child should take the family surname");
        });
    }

    @GameTest(template = "test_floor")
    public static void spouseGrievesAndIsWidowed(GameTestHelper helper) {
        pair(helper, Trait.CHEERFUL, Trait.CHARMING, (a, b) -> {
            SocialGraph.marry(helper.getLevel(), a, b);
            a.setAlive(false);
            SocialGraph.onDeath(a);
            helper.assertTrue(b.getMoodModifiers().containsKey(SocialGraph.GRIEF), "spouse does not grieve");
            helper.assertTrue(b.getMoodModifiers().get(SocialGraph.GRIEF).delta() == -20f, "spouse grief should be -20");
            helper.assertTrue(b.getPartner() == null, "widow still has a partner");
        });
    }

    @GameTest(template = "test_floor")
    public static void friendsGossipAboutPlayers(GameTestHelper helper) {
        pair(helper, Trait.CHEERFUL, Trait.CHARMING, (a, b) -> {
            UUID player = UUID.randomUUID();
            com.hearthandcrown.villager.bond.PlayerBond.addBond(a, player, 60);
            SocialGraph.gossip(a, b);
            helper.assertTrue(b.getPlayerBond(player) == 0, "strangers don't gossip");
            a.setAffinity(b.getVillagerId(), 70);
            b.setAffinity(a.getVillagerId(), 70);
            SocialGraph.gossip(a, b);
            helper.assertTrue(b.getPlayerBond(player) == SocialGraph.GOSSIP_MAX, "friend should hear good things: " + b.getPlayerBond(player));
            helper.assertTrue(a.getPlayerBond(player) == 60 - SocialGraph.GOSSIP_MAX, "teller moves a bit too: " + a.getPlayerBond(player));
        });
    }
}
