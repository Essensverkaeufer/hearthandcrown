package com.hearthandcrown.villager.bond;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.IVillagerRegistry;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.model.Trait;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.VillagerModule;
import com.hearthandcrown.villager.profile.VillagerProfile;
import com.hearthandcrown.villager.profile.VillagerProfile.PlayerBondEntry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Player-villager bond (#23): daily chats, gifts, standing orders, job assignment and personal
 * favor quests. All methods are server-side and return the line the villager says back.
 */
public final class PlayerBond {

    public static final int ACQUAINTANCE = 10;
    public static final int FRIEND = 30;
    public static final int CLOSE_FRIEND = 60;
    public static final int DEVOTED = 85;

    public static final int CHAT_BOND = 2;
    public static final int FAVOR_BOND = 15;
    public static final long QUEST_DAYS = 3;
    public static final float QUEST_OFFER_CHANCE = 0.4f;
    public static final float RETURN_GIFT_CHANCE = 0.2f;

    public static final ResourceLocation GIFT = id("gift");
    public static final ResourceLocation BELOVED = id("beloved");
    public static final ResourceLocation FAVOR_DONE = id("favor_done");
    public static final ResourceLocation RECONCILED = id("reconciled");

    public enum Tier {
        WARY(Integer.MIN_VALUE), STRANGER(0), ACQUAINTANCE(PlayerBond.ACQUAINTANCE), FRIEND(PlayerBond.FRIEND),
        CLOSE_FRIEND(PlayerBond.CLOSE_FRIEND), DEVOTED(PlayerBond.DEVOTED);

        public final int min;

        Tier(int min) {
            this.min = min;
        }

        public static Tier of(int bond) {
            Tier out = WARY;
            for (Tier t : values()) {
                if (bond >= t.min) out = t;
            }
            return out;
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** What the villager says, and whether anything changed. */
    public record Reply(Component line, boolean changed) {
        public static Reply say(String key, Object... args) {
            return new Reply(Component.translatable("dialogue.hearthandcrown." + key, args), true);
        }

        public static Reply refuse(String key, Object... args) {
            return new Reply(Component.translatable("dialogue.hearthandcrown." + key, args), false);
        }
    }

    private PlayerBond() {
    }

    public static long day(ServerLevel level) {
        return level.getDayTime() / 24000L;
    }

    public static Tier tier(VillagerProfile p, UUID player) {
        return Tier.of(p.getPlayerBond(player));
    }

    /** Changes the bond and keeps the "beloved" mood boost in step with the villager's best bond. */
    public static void addBond(VillagerProfile p, UUID player, int delta) {
        PlayerBondEntry e = p.getBondEntry(player);
        if (e.bond() < DEVOTED && e.bond() + delta >= DEVOTED) {
            com.hearthandcrown.villager.VillageMilestones.awardPlayer(player, "devoted_bond");
        }
        p.setBondEntry(player, new PlayerBondEntry(e.bond() + delta, e.lastChatDay(), e.lastGiftDay()));
        int best = p.getPlayerBonds().values().stream().mapToInt(PlayerBondEntry::bond).max().orElse(0);
        IVillagerRegistry registry = HearthServices.villagerRegistryOrStub();
        if (best >= CLOSE_FRIEND) {
            registry.setHappinessModifier(p.getVillagerId(), BELOVED, 5f, 0);
        } else {
            registry.clearHappinessModifier(p.getVillagerId(), BELOVED);
        }
        VillagerModule.REGISTRY.markDirty();
    }

    // --- chat ------------------------------------------------------------------------------

    /** Greeting line for opening the screen; no side effects. */
    public static Component greeting(VillagerProfile p, UUID player, RandomSource random) {
        Tier tier = tier(p, player);
        if (isSpouse(p, player)) return Component.translatable("dialogue.hearthandcrown.greet.spouse");
        if (p.getHappiness() < 30) return Component.translatable("dialogue.hearthandcrown.greet.unhappy");
        return Component.translatable("dialogue.hearthandcrown.greet." + tier.key() + "." + random.nextInt(3), p.getGivenName());
    }

    /** Once a day a chat builds bond; it may lead to a favor request or a small present. */
    public static Reply chat(ServerLevel level, VillagerProfile p, Player player, RandomSource random) {
        UUID id = player.getUUID();
        PlayerBondEntry e = p.getBondEntry(id);
        long today = day(level);
        if (e.lastChatDay() == today) {
            return Reply.refuse("chat.again." + random.nextInt(2));
        }
        int gain = CHAT_BOND + (p.getTraits().contains(Trait.CHARMING) || p.getTraits().contains(Trait.CHEERFUL) ? 1 : 0)
                - (p.getTraits().contains(Trait.SHY) || p.getTraits().contains(Trait.GRUMPY) ? 1 : 0);
        p.setBondEntry(id, new PlayerBondEntry(e.bond(), today, e.lastGiftDay()));
        addBond(p, id, Math.max(1, gain));

        FavorQuest quest = activeQuest(level, p);
        if (quest == null && p.getPlayerBond(id) >= ACQUAINTANCE && random.nextFloat() < QUEST_OFFER_CHANCE) {
            FavorQuest offered = offerQuest(level, p, id, random);
            if (offered != null) {
                p.setQuest(offered);
                return Reply.say(offered.kind() == FavorQuest.Kind.FETCH ? "quest.offer.fetch" : "quest.offer.reconcile",
                        questArgs(offered));
            }
        }
        if (isSpouse(p, id) || (p.getPlayerBond(id) >= CLOSE_FRIEND && random.nextFloat() < RETURN_GIFT_CHANCE)) {
            ItemStack present = present(p.getProfession());
            give(player, present);
            return Reply.say("chat.present", present.getHoverName());
        }
        return Reply.say("chat." + topic(p, random));
    }

    private static String topic(VillagerProfile p, RandomSource random) {
        List<String> topics = new ArrayList<>(List.of("weather", "village", "work"));
        if (p.isMarried()) topics.add("family");
        if (!p.getUnmetNeeds().isEmpty()) topics.add("needs");
        if (p.getTraits().contains(Trait.CURIOUS)) topics.add("curious");
        if (p.getTraits().contains(Trait.GRUMPY)) topics.add("grumpy");
        return topics.get(random.nextInt(topics.size()));
    }

    private static ItemStack present(ProfessionType job) {
        return switch (job) {
            case FARMER -> new ItemStack(Items.CARROT, 4);
            case BAKER, MILLER -> new ItemStack(Items.BREAD, 3);
            case CHEF -> new ItemStack(Items.COOKED_BEEF, 2);
            case LUMBERJACK -> new ItemStack(Items.OAK_LOG, 8);
            case MINER -> new ItemStack(Items.IRON_INGOT, 2);
            case BLACKSMITH -> new ItemStack(Items.IRON_NUGGET, 9);
            case BREWER -> new ItemStack(Items.HONEY_BOTTLE, 1);
            case APOTHECARY -> new ItemStack(Items.GLISTERING_MELON_SLICE, 1);
            case MERCHANT, NOBLE_STEWARD -> new ItemStack(Items.EMERALD, 2);
            default -> new ItemStack(Items.APPLE, 3);
        };
    }

    // --- marriage (#113) --------------------------------------------------------------------

    public static final ResourceLocation WED = id("wed");

    /** Proposing with a Promise Ring: accepted at Devoted bond by an unmarried adult. The ring is kept on refusal. */
    public static Reply propose(ServerLevel level, VillagerProfile p, Player player, ItemStack ring) {
        UUID id = player.getUUID();
        if (id.equals(p.getPlayerSpouse())) return Reply.refuse("marry.already");
        if (p.getPlayerSpouse() != null || p.getPartner() != null) return Reply.refuse("marry.taken");
        if (p.getPlayerBond(id) < DEVOTED) return Reply.refuse("marry.too_soon");
        p.setPlayerSpouse(id);
        if (!player.getAbilities().instabuild) ring.shrink(1);
        HearthServices.villagerRegistryOrStub().setHappinessModifier(p.getVillagerId(), WED, 10f, 3 * 24000);
        VillagerModule.REGISTRY.markDirty();
        com.hearthandcrown.villager.social.SocialGraph.announceTo(level, p,
                Component.translatable("message.hearthandcrown.married_player", p.getFullName(), player.getName()));
        return Reply.say("marry.yes", player.getName());
    }

    public static boolean isSpouse(VillagerProfile p, UUID player) {
        return player.equals(p.getPlayerSpouse());
    }

    // --- gifts -----------------------------------------------------------------------------

    /** Gives one of {@code stack} (taken from the player's hand). One gift per villager per day. */
    public static Reply gift(ServerLevel level, VillagerProfile p, Player player, ItemStack stack) {
        if (stack.isEmpty()) return Reply.refuse("gift.empty");
        UUID id = player.getUUID();
        PlayerBondEntry e = p.getBondEntry(id);
        long today = day(level);
        if (e.lastGiftDay() == today) return Reply.refuse("gift.again");
        GiftTaste.Reaction reaction = GiftTaste.react(p.getTraits(), stack);
        Component name = stack.getHoverName();
        if (!player.getAbilities().instabuild) stack.shrink(1);
        p.setBondEntry(id, new PlayerBondEntry(e.bond(), e.lastChatDay(), today));
        addBond(p, id, GiftTaste.bondDelta(reaction));
        IVillagerRegistry registry = HearthServices.villagerRegistryOrStub();
        switch (reaction) {
            case LOVED -> registry.setHappinessModifier(p.getVillagerId(), GIFT, 4f, 24000);
            case LIKED -> registry.setHappinessModifier(p.getVillagerId(), GIFT, 2f, 24000);
            case DISLIKED -> registry.setHappinessModifier(p.getVillagerId(), GIFT, -2f, 12000);
            default -> {
            }
        }
        return Reply.say("gift." + reaction.name().toLowerCase(Locale.ROOT), name);
    }

    // --- orders & jobs ---------------------------------------------------------------------

    /** Players of the villager's village, or anyone they count as a friend, may give orders. */
    public static boolean canCommand(ServerLevel level, VillagerProfile p, UUID player) {
        return isMember(level, p, player) || p.getPlayerBond(player) >= FRIEND;
    }

    public static boolean isMember(ServerLevel level, VillagerProfile p, UUID player) {
        UUID village = p.getVillageId();
        return village != null && HearthServices.villagesOrStub().getVillage(level, village)
                .map(v -> v.memberPlayerIds().contains(player)).orElse(false);
    }

    public static Reply order(ServerLevel level, VillagerProfile p, Player player, PlayerOrder order, BlockPos at) {
        if (order != PlayerOrder.NONE && !canCommand(level, p, player.getUUID())) return Reply.refuse("order.refuse");
        if (order == PlayerOrder.NONE && p.getOrder() == PlayerOrder.NONE) return Reply.refuse("order.nothing");
        p.setOrder(order, player.getUUID(), at);
        VillagerModule.REGISTRY.markDirty();
        return Reply.say("order." + order.name().toLowerCase(Locale.ROOT));
    }

    public static Reply assign(ServerLevel level, VillagerProfile p, Player player, ProfessionType job) {
        if (!isMember(level, p, player.getUUID())) return Reply.refuse("assign.refuse");
        if (p.getProfession() == job) return Reply.refuse("assign.same");
        p.setProfession(job);
        VillagerModule.REGISTRY.markDirty();
        return Reply.say("assign.ok", Component.translatable("profession.hearthandcrown." + job.name().toLowerCase(Locale.ROOT)));
    }

    // --- favor quests ----------------------------------------------------------------------

    /** The villager's open favor, or null. Drops it once it has expired. */
    @Nullable
    public static FavorQuest activeQuest(ServerLevel level, VillagerProfile p) {
        FavorQuest q = p.getQuest();
        if (q != null && q.expired(level.getGameTime())) {
            p.setQuest(null);
            VillagerModule.REGISTRY.markDirty();
            return null;
        }
        return q;
    }

    @Nullable
    static FavorQuest offerQuest(ServerLevel level, VillagerProfile p, UUID player, RandomSource random) {
        long expires = level.getGameTime() + QUEST_DAYS * 24000L;
        VillagerProfile rival = worstRival(p);
        if (rival != null && random.nextFloat() < 0.35f) {
            return FavorQuest.reconcile(player, rival.getVillagerId(), rival.getFullName(), expires);
        }
        List<Item> wanted = new ArrayList<>(GiftTaste.favorites(p.getTraits()));
        wanted.removeIf(i -> i.getDefaultMaxStackSize() == 1 || i == Items.DIAMOND);
        wanted.addAll(List.of(Items.HONEY_BOTTLE, Items.BREAD, Items.OAK_LOG, Items.APPLE, Items.WHEAT));
        Item item = wanted.get(random.nextInt(wanted.size()));
        int count = item.getDefaultMaxStackSize() <= 16 ? 2 + random.nextInt(2) : 3 + random.nextInt(6);
        return FavorQuest.fetch(player, item, count, expires);
    }

    @Nullable
    private static VillagerProfile worstRival(VillagerProfile p) {
        if (p.getVillageId() == null) return null;
        VillagerProfile worst = null;
        int lowest = -20;
        for (Map.Entry<UUID, Integer> e : p.getAffinities().entrySet()) {
            if (e.getValue() > lowest) continue;
            VillagerProfile other = VillagerModule.REGISTRY.profile(e.getKey()).orElse(null);
            if (other != null && other.isAlive() && p.getVillageId().equals(other.getVillageId())) {
                worst = other;
                lowest = e.getValue();
            }
        }
        return worst;
    }

    public static Object[] questArgs(FavorQuest q) {
        return q.kind() == FavorQuest.Kind.FETCH
                ? new Object[]{q.count(), q.itemOrAir().getDescription()}
                : new Object[]{q.targetName()};
    }

    /** Hands over the items a FETCH favor asked for. */
    public static Reply turnIn(ServerLevel level, VillagerProfile p, Player player) {
        FavorQuest q = activeQuest(level, p);
        if (q == null || q.kind() != FavorQuest.Kind.FETCH || !q.player().equals(player.getUUID())) {
            return Reply.refuse("quest.none");
        }
        Item item = q.itemOrAir();
        int have = player.getInventory().countItem(item);
        if (have < q.count() && !player.getAbilities().instabuild) {
            return Reply.refuse("quest.missing", q.count() - have, item.getDescription());
        }
        if (!player.getAbilities().instabuild) {
            int left = q.count();
            var inv = player.getInventory();
            for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
                ItemStack s = inv.getItem(i);
                if (s.is(item)) {
                    int take = Math.min(left, s.getCount());
                    s.shrink(take);
                    left -= take;
                }
            }
        }
        p.setQuest(null);
        reward(p, player, level.getRandom());
        return Reply.say("quest.done.fetch");
    }

    /**
     * Carries an apology to {@code target} on behalf of whoever asked this player to. Returns
     * null if no villager asked this player to talk to {@code target}.
     */
    @Nullable
    public static Reply deliverApology(ServerLevel level, VillagerProfile target, Player player) {
        VillagerProfile requester = apologyFrom(level, target, player.getUUID());
        if (requester == null) return null;
        int ab = Math.max(requester.getAffinity(target.getVillagerId()) + 30, 10);
        int ba = Math.max(target.getAffinity(requester.getVillagerId()) + 30, 10);
        requester.setAffinity(target.getVillagerId(), ab);
        target.setAffinity(requester.getVillagerId(), ba);
        IVillagerRegistry registry = HearthServices.villagerRegistryOrStub();
        registry.setHappinessModifier(requester.getVillagerId(), RECONCILED, 4f, 48000);
        registry.setHappinessModifier(target.getVillagerId(), RECONCILED, 4f, 48000);
        requester.setQuest(null);
        reward(requester, player, level.getRandom());
        addBond(target, player.getUUID(), 3);
        return Reply.say("quest.done.reconcile", requester.getGivenName());
    }

    /** The villager who asked {@code player} to make peace with {@code target}, if any. */
    @Nullable
    public static VillagerProfile apologyFrom(ServerLevel level, VillagerProfile target, UUID player) {
        if (!VillagerModule.REGISTRY.isRunning()) return null;
        for (VillagerProfile other : VillagerModule.REGISTRY.roster().all()) {
            FavorQuest q = other.getQuest();
            if (q != null && q.kind() == FavorQuest.Kind.RECONCILE && player.equals(q.player())
                    && target.getVillagerId().equals(q.target()) && !q.expired(level.getGameTime())) {
                return other;
            }
        }
        return null;
    }

    private static void reward(VillagerProfile p, Player player, RandomSource random) {
        com.hearthandcrown.villager.VillageMilestones.awardPlayer(player.getUUID(), "favor_completed");
        addBond(p, player.getUUID(), FAVOR_BOND);
        HearthServices.villagerRegistryOrStub().setHappinessModifier(p.getVillagerId(), FAVOR_DONE, 6f, 48000);
        give(player, new ItemStack(Items.EMERALD, 2 + random.nextInt(3)));
    }

    private static void give(Player player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, path);
    }
}
