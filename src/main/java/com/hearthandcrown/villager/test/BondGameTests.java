package com.hearthandcrown.villager.test;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.Trait;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import com.hearthandcrown.villager.bond.FavorQuest;
import com.hearthandcrown.villager.bond.PlayerBond;
import com.hearthandcrown.villager.bond.PlayerOrder;
import com.hearthandcrown.villager.net.DialogueSnapshot;
import com.hearthandcrown.villager.profile.VillagerProfile;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** Player bond: gifts, chats, orders, favors and the dialogue payload (#23). */
@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BondGameTests {

    private BondGameTests() {
    }

    private static void withVillager(GameTestHelper helper, Trait trait, Consumer<VillagerProfile> body) {
        TownVillager v = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 2, 2, 2);
        helper.runAfterDelay(2, () -> {
            VillagerProfile p = v.profile().orElseThrow();
            p.setTraits(List.of(trait));
            body.accept(p);
            helper.succeed();
        });
    }

    @GameTest(template = "test_floor")
    public static void lovedGiftOncePerDay(GameTestHelper helper) {
        withVillager(helper, Trait.GLUTTON, p -> {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            ItemStack cake = new ItemStack(Items.CAKE, 1);
            ItemStack cookies = new ItemStack(Items.COOKIE, 4);
            PlayerBond.Reply first = PlayerBond.gift(helper.getLevel(), p, player, cake);
            helper.assertTrue(first.changed() && cake.isEmpty(), "gift was not taken");
            helper.assertTrue(p.getPlayerBond(player.getUUID()) == 8, "loved gift should give 8 bond, got " + p.getPlayerBond(player.getUUID()));
            PlayerBond.Reply second = PlayerBond.gift(helper.getLevel(), p, player, cookies);
            helper.assertTrue(!second.changed() && cookies.getCount() == 4, "a second gift the same day was accepted");
            helper.assertTrue(p.getMoodModifiers().containsKey(PlayerBond.GIFT), "loved gift gave no mood boost");
        });
    }

    @GameTest(template = "test_floor")
    public static void dislikedGiftHurts(GameTestHelper helper) {
        withVillager(helper, Trait.LOYAL, p -> {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            PlayerBond.gift(helper.getLevel(), p, player, new ItemStack(Items.ROTTEN_FLESH));
            helper.assertTrue(p.getPlayerBond(player.getUUID()) == -5, "rotten flesh should cost 5 bond");
        });
    }

    @GameTest(template = "test_floor")
    public static void chatBuildsBondOncePerDay(GameTestHelper helper) {
        withVillager(helper, Trait.LOYAL, p -> {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            PlayerBond.chat(helper.getLevel(), p, player, helper.getLevel().getRandom());
            PlayerBond.Reply again = PlayerBond.chat(helper.getLevel(), p, player, helper.getLevel().getRandom());
            helper.assertTrue(!again.changed(), "second chat the same day should not count");
            helper.assertTrue(p.getPlayerBond(player.getUUID()) == PlayerBond.CHAT_BOND, "chat bond wrong: " + p.getPlayerBond(player.getUUID()));
        });
    }

    @GameTest(template = "test_floor")
    public static void onlyFriendsGiveOrders(GameTestHelper helper) {
        withVillager(helper, Trait.LOYAL, p -> {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            BlockPos here = helper.absolutePos(new BlockPos(2, 2, 2));
            PlayerBond.Reply refused = PlayerBond.order(helper.getLevel(), p, player, PlayerOrder.FOLLOW, here);
            helper.assertTrue(!refused.changed() && p.getOrder() == PlayerOrder.NONE, "a stranger could give orders");
            PlayerBond.addBond(p, player.getUUID(), PlayerBond.FRIEND);
            PlayerBond.order(helper.getLevel(), p, player, PlayerOrder.GUARD, here);
            helper.assertTrue(p.getOrder() == PlayerOrder.GUARD && here.equals(p.getGuardPos()), "friend's guard order ignored");
            PlayerBond.order(helper.getLevel(), p, player, PlayerOrder.NONE, here);
            helper.assertTrue(p.getOrder() == PlayerOrder.NONE && p.getGuardPos() == null, "release did not clear the order");
        });
    }

    @GameTest(template = "test_field", timeoutTicks = 300, batch = "bond_follow")
    public static void followerWalksToPlayer(GameTestHelper helper) {
        TownVillager v = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 1, 2, 3);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos target = helper.absolutePos(new BlockPos(13, 2, 3));
        player.moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5);
        helper.runAfterDelay(2, () -> {
            VillagerProfile p = v.profile().orElseThrow();
            p.setOrder(PlayerOrder.FOLLOW, player.getUUID(), null);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(v.distanceToSqr(player) < 4.5 * 4.5, "follower is " + Math.sqrt(v.distanceToSqr(player)) + " blocks away");
            helper.getLevel().getServer().getPlayerList().remove(player);
        });
    }

    @GameTest(template = "test_floor")
    public static void fetchFavorTurnIn(GameTestHelper helper) {
        withVillager(helper, Trait.LOYAL, p -> {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.getInventory().add(new ItemStack(Items.BREAD, 5));
            p.setQuest(FavorQuest.fetch(player.getUUID(), Items.BREAD, 3, helper.getLevel().getGameTime() + 24000));
            PlayerBond.Reply r = PlayerBond.turnIn(helper.getLevel(), p, player);
            helper.assertTrue(r.changed(), "turn-in refused: " + r.line().getString());
            helper.assertTrue(player.getInventory().countItem(Items.BREAD) == 2, "wrong bread left");
            helper.assertTrue(player.getInventory().countItem(Items.EMERALD) >= 2, "no emerald reward");
            helper.assertTrue(p.getQuest() == null && p.getPlayerBond(player.getUUID()) == PlayerBond.FAVOR_BOND, "favor not completed");
        });
    }

    @GameTest(template = "test_floor")
    public static void fetchFavorNeedsAllItems(GameTestHelper helper) {
        withVillager(helper, Trait.LOYAL, p -> {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.getInventory().add(new ItemStack(Items.BREAD, 1));
            p.setQuest(FavorQuest.fetch(player.getUUID(), Items.BREAD, 3, helper.getLevel().getGameTime() + 24000));
            helper.assertTrue(!PlayerBond.turnIn(helper.getLevel(), p, player).changed(), "turn-in accepted with too few items");
            helper.assertTrue(player.getInventory().countItem(Items.BREAD) == 1 && p.getQuest() != null, "items or quest lost");
        });
    }

    @GameTest(template = "test_floor")
    public static void apologyReconcilesRivals(GameTestHelper helper) {
        TownVillager va = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 1, 2, 2);
        TownVillager vb = helper.spawn(VillagerModule.TOWN_VILLAGER.get(), 3, 2, 2);
        helper.runAfterDelay(2, () -> {
            VillagerProfile a = va.profile().orElseThrow();
            VillagerProfile b = vb.profile().orElseThrow();
            UUID village = UUID.randomUUID();
            a.setVillageId(village);
            b.setVillageId(village);
            a.setAffinity(b.getVillagerId(), -40);
            b.setAffinity(a.getVillagerId(), -40);
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            a.setQuest(FavorQuest.reconcile(player.getUUID(), b.getVillagerId(), b.getFullName(), helper.getLevel().getGameTime() + 24000));
            PlayerBond.Reply r = PlayerBond.deliverApology(helper.getLevel(), b, player);
            helper.assertTrue(r != null && r.changed(), "apology not delivered");
            helper.assertTrue(a.getAffinity(b.getVillagerId()) >= 10 && b.getAffinity(a.getVillagerId()) >= 10, "rivals not reconciled");
            helper.assertTrue(a.getQuest() == null && a.getPlayerBond(player.getUUID()) == PlayerBond.FAVOR_BOND, "requester not rewarded");
            helper.succeed();
        });
    }

    @GameTest(template = "test_floor")
    public static void highBondLiftsMood(GameTestHelper helper) {
        withVillager(helper, Trait.LOYAL, p -> {
            UUID player = UUID.randomUUID();
            float before = p.getHappiness();
            PlayerBond.addBond(p, player, PlayerBond.CLOSE_FRIEND);
            helper.assertTrue(p.getHappiness() > before, "close friendship should lift mood");
            helper.assertTrue(HearthServices.villagerRegistryOrStub().getPlayerBond(p.getVillagerId(), player) == PlayerBond.CLOSE_FRIEND,
                    "registry API does not report the bond");
        });
    }

    @GameTest(template = "test_floor")
    public static void profileKeepsBondQuestAndOrder(GameTestHelper helper) {
        UUID player = UUID.randomUUID();
        VillagerProfile p = new VillagerProfile(UUID.randomUUID(), "Ada", "Miller");
        p.setBondEntry(player, new VillagerProfile.PlayerBondEntry(42, 7, 8));
        p.setQuest(FavorQuest.fetch(player, Items.HONEY_BOTTLE, 3, 1234));
        p.setOrder(PlayerOrder.GUARD, player, new BlockPos(1, 2, 3));
        VillagerProfile q = VillagerProfile.load(p.save());
        helper.assertTrue(q.getBondEntry(player).equals(p.getBondEntry(player)), "bond lost");
        helper.assertTrue(p.getQuest().equals(q.getQuest()), "quest lost");
        helper.assertTrue(q.getOrder() == PlayerOrder.GUARD && new BlockPos(1, 2, 3).equals(q.getGuardPos())
                && player.equals(q.getOrderPlayer()), "order lost");
        helper.succeed();
    }

    @GameTest(template = "test_floor")
    public static void snapshotSurvivesNetwork(GameTestHelper helper) {
        DialogueSnapshot s = new DialogueSnapshot(7, "Ada Miller", 3, 1, 72, 34, "friend",
                Component.translatable("dialogue.hearthandcrown.chat.weather"), 1, true, false, true, false, true, false,
                DialogueSnapshot.QuestState.FETCH, Component.literal("bring 3 bread"));
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        DialogueSnapshot.CODEC.encode(buf, s);
        DialogueSnapshot back = DialogueSnapshot.CODEC.decode(buf);
        helper.assertTrue(s.equals(back), "snapshot changed over the wire: " + back);
        helper.succeed();
    }
}
