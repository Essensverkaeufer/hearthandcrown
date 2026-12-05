package com.hearthandcrown.villager.social;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.IVillagerProfile;
import com.hearthandcrown.api.IVillagerRegistry;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.Trait;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import com.hearthandcrown.villager.profile.NameGenerator;
import com.hearthandcrown.villager.profile.TraitInfo;
import com.hearthandcrown.villager.profile.VillagerProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Villager-to-villager relationships: affinity from evening chats, rivalries, courting,
 * marriage (moving into one house), children who inherit a trait from each parent and grow
 * up over a few days, and grief when someone dies.
 */
public final class SocialGraph {

    public static final int FRIEND = 50;
    public static final int RIVAL = -50;
    public static final int COURT = 60;
    public static final int COURT_ROMANTIC = 45;
    public static final int MARRY = 85;
    public static final int MAX_CHILDREN = 3;
    public static final int CHILDHOOD_TICKS = 3 * 24000;
    public static final float CHILD_CHANCE_PER_NIGHT = 0.35f;

    public static final ResourceLocation SOCIALIZED = id("socialized");
    public static final ResourceLocation ARGUED = id("argued");
    public static final ResourceLocation IN_LOVE = id("in_love");
    public static final ResourceLocation NEWLYWED = id("newlywed");
    public static final ResourceLocation NEW_CHILD = id("new_child");
    public static final ResourceLocation GRIEF = id("grief");
    public static final ResourceLocation MOURNING = id("mourning");

    public enum ChatOutcome { FRIENDLY, ARGUMENT, COURTING, MARRIED }

    private SocialGraph() {
    }

    /** One evening chat between two adults. Changes affinity both ways and may start romance. */
    public static ChatOutcome chat(ServerLevel level, VillagerProfile a, VillagerProfile b, RandomSource random) {
        IVillagerRegistry registry = HearthServices.villagerRegistryOrStub();
        int delta = TraitInfo.chatAffinity(a.getTraits(), b.getTraits()) + random.nextInt(3) - 1;
        a.setAffinity(b.getVillagerId(), a.getAffinity(b.getVillagerId()) + delta);
        b.setAffinity(a.getVillagerId(), b.getAffinity(a.getVillagerId()) + delta);
        VillagerModule.REGISTRY.markDirty();

        if (a.getAffinity(b.getVillagerId()) <= RIVAL || delta < 0) {
            registry.setHappinessModifier(a.getVillagerId(), ARGUED, -3f, 12000);
            registry.setHappinessModifier(b.getVillagerId(), ARGUED, -3f, 12000);
            return ChatOutcome.ARGUMENT;
        }
        registry.setHappinessModifier(a.getVillagerId(), SOCIALIZED, 3f, 12000);
        registry.setHappinessModifier(b.getVillagerId(), SOCIALIZED, 3f, 12000);
        gossip(a, b);

        if (canMarry(a, b)) {
            marry(level, a, b);
            return ChatOutcome.MARRIED;
        }
        if (canCourt(a, b)) {
            a.setPartner(b.getVillagerId(), false);
            b.setPartner(a.getVillagerId(), false);
            registry.setHappinessModifier(a.getVillagerId(), IN_LOVE, 5f, 48000);
            registry.setHappinessModifier(b.getVillagerId(), IN_LOVE, 5f, 48000);
            return ChatOutcome.COURTING;
        }
        return ChatOutcome.FRIENDLY;
    }

    /** Friends share opinions of players (#239): each bond moves 10 % toward the other's, at most 3 per chat. */
    public static final int GOSSIP_MAX = 3;

    public static void gossip(VillagerProfile a, VillagerProfile b) {
        if (a.getAffinity(b.getVillagerId()) < FRIEND || b.getAffinity(a.getVillagerId()) < FRIEND) return;
        java.util.Set<UUID> players = new java.util.HashSet<>(a.getPlayerBonds().keySet());
        players.addAll(b.getPlayerBonds().keySet());
        for (UUID player : players) {
            int ba = a.getPlayerBond(player);
            int bb = b.getPlayerBond(player);
            int toB = Math.max(-GOSSIP_MAX, Math.min(GOSSIP_MAX, Math.round((ba - bb) * 0.1f)));
            int toA = Math.max(-GOSSIP_MAX, Math.min(GOSSIP_MAX, Math.round((bb - ba) * 0.1f)));
            if (toB != 0) com.hearthandcrown.villager.bond.PlayerBond.addBond(b, player, toB);
            if (toA != 0) com.hearthandcrown.villager.bond.PlayerBond.addBond(a, player, toA);
        }
    }

    static boolean canCourt(VillagerProfile a, VillagerProfile b) {
        if (a.getPartner() != null || b.getPartner() != null || related(a, b)) return false;
        return a.getAffinity(b.getVillagerId()) >= courtThreshold(a) && b.getAffinity(a.getVillagerId()) >= courtThreshold(b);
    }

    static boolean canMarry(VillagerProfile a, VillagerProfile b) {
        return b.getVillagerId().equals(a.getPartner()) && a.getVillagerId().equals(b.getPartner())
                && !a.isMarried() && !b.isMarried()
                && a.getAffinity(b.getVillagerId()) >= MARRY && b.getAffinity(a.getVillagerId()) >= MARRY;
    }

    private static int courtThreshold(VillagerProfile p) {
        return p.getTraits().contains(Trait.ROMANTIC) ? COURT_ROMANTIC : COURT;
    }

    /** Family members never court: parents, children and siblings. */
    static boolean related(VillagerProfile a, VillagerProfile b) {
        if (a.isFamily(b.getVillagerId()) || b.isFamily(a.getVillagerId())) return true;
        for (UUID parent : a.getParents()) {
            if (b.getParents().contains(parent)) return true;
        }
        return false;
    }

    public static void marry(ServerLevel level, VillagerProfile a, VillagerProfile b) {
        a.setPartner(b.getVillagerId(), true);
        b.setPartner(a.getVillagerId(), true);
        IVillagerRegistry registry = HearthServices.villagerRegistryOrStub();
        registry.clearHappinessModifier(a.getVillagerId(), IN_LOVE);
        registry.clearHappinessModifier(b.getVillagerId(), IN_LOVE);
        registry.setHappinessModifier(a.getVillagerId(), NEWLYWED, 10f, 3 * 24000);
        registry.setHappinessModifier(b.getVillagerId(), NEWLYWED, 10f, 3 * 24000);
        moveIn(a, b);
        VillagerModule.REGISTRY.markDirty();
        com.hearthandcrown.villager.VillageMilestones.awardMembers(level, a.getVillageId(), "first_marriage");
        announce(level, a, Component.literal(a.getFullName() + " and " + b.getFullName() + " got married!"));
        Festivals.start(level, a.getVillageId(), Festivals.Reason.WEDDING, a, a.getFullName() + " & " + b.getFullName());
    }

    /** The spouse moves into the other's house (shared house), if it has room. */
    private static void moveIn(VillagerProfile a, VillagerProfile b) {
        if (a.getVillageId() == null) return;
        var buildings = HearthServices.buildingsOrStub();
        RoomInstance home = buildings.getHome(a.getVillagerId())
                .or(() -> buildings.getHome(b.getVillagerId())).orElse(null);
        if (home == null) return;
        UUID mover = home.equals(buildings.getHome(a.getVillagerId()).orElse(null)) ? b.getVillagerId() : a.getVillagerId();
        buildings.claimBedInRoom(a.getVillageId(), mover, home.roomId());
    }

    /**
     * Nightly chance for a married couple living together to have a child. The child needs a free
     * bed in the family home. Returns the child, or null.
     */
    @Nullable
    public static TownVillager tryHaveChild(ServerLevel level, VillagerProfile a, VillagerProfile b, BlockPos near, RandomSource random) {
        if (!a.isMarried() || !b.getVillagerId().equals(a.getPartner()) || a.getVillageId() == null) return null;
        if (a.getChildren().size() >= MAX_CHILDREN || random.nextFloat() >= CHILD_CHANCE_PER_NIGHT) return null;
        var buildings = HearthServices.buildingsOrStub();
        RoomInstance home = buildings.getHome(a.getVillagerId()).orElse(null);
        UUID childId = UUID.randomUUID();
        if (home != null && buildings.claimBedInRoom(a.getVillageId(), childId, home.roomId()).isEmpty()) return null;
        return spawnChild(level, a, b, childId, near, random);
    }

    /** Creates the child's profile and entity. Public for tests and future adoption features. */
    public static TownVillager spawnChild(ServerLevel level, VillagerProfile a, VillagerProfile b, UUID childId,
                                          BlockPos near, RandomSource random) {
        VillagerProfile child = new VillagerProfile(childId, NameGenerator.randomGiven(random), a.getSurname());
        child.setTraits(inheritTraits(a, b, random));
        child.setSkinVariant(random.nextBoolean() ? a.getSkinVariant() : b.getSkinVariant());
        child.setHairVariant(random.nextBoolean() ? a.getHairVariant() : b.getHairVariant());
        child.setVillageId(a.getVillageId());
        child.setParents(List.of(a.getVillagerId(), b.getVillagerId()));
        child.setAffinity(a.getVillagerId(), 80);
        child.setAffinity(b.getVillagerId(), 80);
        a.addChild(childId);
        b.addChild(childId);
        a.setAffinity(childId, 90);
        b.setAffinity(childId, 90);
        VillagerModule.REGISTRY.roster().add(child);

        TownVillager entity = VillagerModule.TOWN_VILLAGER.get().create(level);
        if (entity == null) throw new IllegalStateException("Could not create TownVillager");
        entity.setUUID(childId);
        entity.setAge(-CHILDHOOD_TICKS);
        entity.moveTo(near.getX() + 0.5, near.getY(), near.getZ() + 0.5, random.nextFloat() * 360f, 0f);
        level.addFreshEntity(entity);

        IVillagerRegistry registry = HearthServices.villagerRegistryOrStub();
        registry.setHappinessModifier(a.getVillagerId(), NEW_CHILD, 8f, 3 * 24000);
        registry.setHappinessModifier(b.getVillagerId(), NEW_CHILD, 8f, 3 * 24000);
        announce(level, a, Component.literal(a.getFullName() + " and " + b.getFullName() + " welcome little " + child.getGivenName() + "!"));
        Festivals.start(level, a.getVillageId(), Festivals.Reason.BIRTH, a, child.getGivenName());
        return entity;
    }

    /** One trait from each parent (if they don't clash), the rest random. */
    static List<Trait> inheritTraits(VillagerProfile a, VillagerProfile b, RandomSource random) {
        List<Trait> traits = new ArrayList<>();
        for (VillagerProfile parent : List.of(a, b)) {
            List<Trait> pool = parent.getTraits();
            if (pool.isEmpty()) continue;
            Trait t = pool.get(random.nextInt(pool.size()));
            if (traits.stream().noneMatch(x -> TraitInfo.conflicts(x, t))) traits.add(t);
        }
        return TraitInfo.rollInto(traits, random.nextFloat() < 0.35f ? 3 : 2, random);
    }

    /** Grief: family hit hardest, friends less, the rest of the village a little. Widows are freed. */
    public static void onDeath(VillagerProfile dead) {
        if (dead.getVillageId() == null) return;
        IVillagerRegistry registry = HearthServices.villagerRegistryOrStub();
        for (IVillagerProfile other : registry.getVillagers(dead.getVillageId())) {
            if (other.getVillagerId().equals(dead.getVillagerId())) continue;
            VillagerProfile o = (VillagerProfile) other;
            if (o.isFamily(dead.getVillagerId()) || dead.isFamily(o.getVillagerId())) {
                registry.setHappinessModifier(o.getVillagerId(), GRIEF, -20f, 5 * 24000);
            } else if (o.getAffinity(dead.getVillagerId()) >= FRIEND) {
                registry.setHappinessModifier(o.getVillagerId(), GRIEF, -10f, 3 * 24000);
            } else {
                registry.setHappinessModifier(o.getVillagerId(), MOURNING, -3f, 24000);
            }
            if (dead.getVillagerId().equals(o.getPartner())) {
                o.setPartner(null, false);
            }
        }
        VillagerModule.REGISTRY.markDirty();
    }

    /** Tells the village's member players. */
    public static void announceTo(ServerLevel level, VillagerProfile about, Component message) {
        announce(level, about, message);
    }

    private static void announce(ServerLevel level, VillagerProfile about, Component message) {
        if (about.getVillageId() == null) return;
        HearthServices.villagesOrStub().getVillage(level, about.getVillageId()).ifPresent(v ->
                level.players().stream()
                        .filter(p -> v.memberPlayerIds().contains(p.getUUID()))
                        .forEach(p -> p.displayClientMessage(message, false)));
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, path);
    }
}
