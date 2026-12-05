package com.hearthandcrown.villager;

import com.hearthandcrown.ai.orders.OrderGoals;
import com.hearthandcrown.ai.road.RoadPathNavigation;
import com.hearthandcrown.ai.road.VillagerSpeed;
import com.hearthandcrown.ai.schedule.Activity;
import com.hearthandcrown.ai.schedule.CourageGoals;
import com.hearthandcrown.ai.schedule.DailySchedule;
import com.hearthandcrown.ai.schedule.EatGoal;
import com.hearthandcrown.ai.schedule.SleepGoal;
import com.hearthandcrown.ai.schedule.SocializeGoal;
import com.hearthandcrown.ai.schedule.WorkTaskGoal;
import com.hearthandcrown.ai.schedule.WorkplaceGoal;
import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.IVillagerProfile;
import com.hearthandcrown.api.model.CitizenTier;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.task.IVillagerGoalProvider;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.profile.VillagerProfile;
import com.hearthandcrown.villager.social.SocialGraph;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * A living town villager: vanilla villager body and animations, Hearth & Crown identity.
 * <p>
 * Identity lives in {@link VillagerProfile} (in the world roster, keyed by this entity's UUID);
 * the entity only mirrors what the client needs to render. Villagers never die of age,
 * only from combat and hazards.
 */
public class TownVillager extends AbstractVillager {

    private static final EntityDataAccessor<Integer> DATA_PROFESSION =
            SynchedEntityData.defineId(TownVillager.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_TIER =
            SynchedEntityData.defineId(TownVillager.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SKIN =
            SynchedEntityData.defineId(TownVillager.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_HAIR =
            SynchedEntityData.defineId(TownVillager.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_THOUGHT =
            SynchedEntityData.defineId(TownVillager.class, EntityDataSerializers.INT);

    private static final int VILLAGE_SEARCH_RADIUS = 160;

    private boolean profileReady;
    @Nullable
    private ProfessionType goalsBuiltFor;
    @Nullable
    private CitizenTier goalsBuiltForTier;
    private final List<Goal> providerGoals = new ArrayList<>();
    private final List<Goal> providerTargets = new ArrayList<>();
    private Activity activity = Activity.WAKE;
    private Thought thoughtOverride = Thought.NONE;
    private long thoughtOverrideUntil;
    private int lastCommuteSeconds = -1;
    @Nullable
    private net.minecraft.world.item.trading.MerchantOffers marketOffers;
    @Nullable
    private UUID talkPartner;
    private long talkUntil;
    private static final int TALK_TICKS = 200;

    public TownVillager(EntityType<? extends TownVillager> type, Level level) {
        super(type, level);
        setCanPickUpLoot(false);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new RoadPathNavigation(this, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.5)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.ATTACK_DAMAGE, 2.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PROFESSION, ProfessionType.UNEMPLOYED.ordinal());
        builder.define(DATA_TIER, CitizenTier.PEASANT.ordinal());
        builder.define(DATA_SKIN, 0);
        builder.define(DATA_HAIR, 0);
        builder.define(DATA_THOUGHT, Thought.NONE.ordinal());
    }

    @Override
    protected void registerGoals() {
        // Priorities 0-2: interrupts, 3-9: schedule (#14), 10+: idle. See IVillagerGoalProvider.
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new CourageGoals.Flee(this));
        goalSelector.addGoal(0, new com.hearthandcrown.ai.schedule.FleeFireGoal(this));
        goalSelector.addGoal(1, new CourageGoals.FightBack(this));
        goalSelector.addGoal(2, new OpenDoorGoal(this, true));
        goalSelector.addGoal(1, new OrderGoals.Talk(this));
        goalSelector.addGoal(OrderGoals.PRIORITY, new OrderGoals.Follow(this));
        goalSelector.addGoal(OrderGoals.PRIORITY, new OrderGoals.Guard(this));
        goalSelector.addGoal(3, new SleepGoal(this));
        goalSelector.addGoal(3, new com.hearthandcrown.ai.schedule.ShelterGoal(this));
        goalSelector.addGoal(4, new WorkTaskGoal(this));
        goalSelector.addGoal(5, new WorkplaceGoal(this));
        goalSelector.addGoal(6, new EatGoal(this));
        goalSelector.addGoal(6, new com.hearthandcrown.ai.schedule.FestivalGoal(this)); // replaces the evening chat during festivals (#251)
        goalSelector.addGoal(7, new SocializeGoal(this));
        goalSelector.addGoal(6, new com.hearthandcrown.ai.schedule.DecorateHomeGoal(this)); // preempts the evening chat briefly (#249)
        goalSelector.addGoal(8, new com.hearthandcrown.ai.schedule.MarketDayGoal(this));
        goalSelector.addGoal(10, new WaterAvoidingRandomStrollGoal(this, 0.45));
        targetSelector.addGoal(1, new CourageGoals.Retaliate(this));
        targetSelector.addGoal(2, new OrderGoals.GuardTarget(this));
        goalSelector.addGoal(11, new LookAtPlayerGoal(this, Player.class, 8.0f));
        goalSelector.addGoal(12, new RandomLookAroundGoal(this));
    }

    // --- profile link ----------------------------------------------------------------------

    @Override
    protected void customServerAiStep() {
        checkTradingPlayer();
        super.customServerAiStep();
        if (!profileReady) {
            ensureProfile();
        } else if (tickCount % 20 == 0) {
            profile().ifPresent(this::syncFromProfile);
        }
        if (tickCount % 20 == 0) {
            activity = DailySchedule.at(profile().map(VillagerProfile::getTraits).orElse(List.of()), level().getDayTime());
        }
        if (tickCount % 5 == 0) {
            VillagerSpeed.updateRoadBonus(this);
        }
        if (tickCount % 10 == 0) {
            updateThought();
        }
    }

    // --- thought bubbles (#21) -------------------------------------------------------------

    /** Shows {@code thought} for {@code ticks}, on top of the automatic need/mood bubbles. */
    public void showThought(Thought thought, int ticks) {
        thoughtOverride = thought;
        thoughtOverrideUntil = level().getGameTime() + ticks;
        entityData.set(DATA_THOUGHT, thought.ordinal());
    }

    private void updateThought() {
        Thought t;
        if (thoughtOverride != Thought.NONE && level().getGameTime() < thoughtOverrideUntil) {
            t = thoughtOverride;
        } else {
            thoughtOverride = Thought.NONE;
            t = profile().map(p -> Thought.pick(this, p)).orElse(Thought.NONE);
        }
        if (entityData.get(DATA_THOUGHT) != t.ordinal()) entityData.set(DATA_THOUGHT, t.ordinal());
    }

    public Thought getThought() {
        return Thought.byId(entityData.get(DATA_THOUGHT));
    }

    // --- commute (#20) ---------------------------------------------------------------------

    public int getLastCommuteSeconds() {
        return lastCommuteSeconds;
    }

    public void setLastCommuteSeconds(int seconds) {
        lastCommuteSeconds = seconds;
    }

    private void ensureProfile() {
        VillagerRegistryImpl registry = VillagerModule.REGISTRY;
        if (!registry.isRunning() || !(level() instanceof ServerLevel serverLevel)) return;
        VillagerProfile p = registry.profile(getUUID()).orElseGet(() -> registry.createProfile(getUUID(), getRandom()));
        p.setAlive(true);
        if (p.getVillageId() == null) {
            HearthServices.villagesOrStub()
                    .getNearestVillage(serverLevel, blockPosition(), VILLAGE_SEARCH_RADIUS)
                    .ifPresent(v -> p.setVillageId(v.villageId()));
        }
        registry.markDirty();
        profileReady = true;
        syncFromProfile(p);
    }

    public java.util.Optional<VillagerProfile> profile() {
        return VillagerModule.REGISTRY.profile(getUUID());
    }

    private void syncFromProfile(VillagerProfile p) {
        entityData.set(DATA_PROFESSION, p.getProfession().ordinal());
        entityData.set(DATA_TIER, p.getTier().ordinal());
        entityData.set(DATA_SKIN, p.getSkinVariant());
        entityData.set(DATA_HAIR, p.getHairVariant());
        Component name = Component.literal(p.getFullName());
        if (!Objects.equals(getCustomName(), name)) {
            setCustomName(name);
        }
        VillagerSpeed.updateTraitBonus(this, p.getTraits());
        if (goalsBuiltFor != p.getProfession() || goalsBuiltForTier != p.getTier()) {
            refreshProviderGoals(p);
        }
    }

    /** Re-applies goals from every {@link IVillagerGoalProvider}; called on load and on profession/tier change. */
    private void refreshProviderGoals(IVillagerProfile p) {
        providerGoals.forEach(goalSelector::removeGoal);
        providerTargets.forEach(targetSelector::removeGoal);
        providerGoals.clear();
        providerTargets.clear();
        Set<Goal> goalsBefore = goalsOf(goalSelector);
        Set<Goal> targetsBefore = goalsOf(targetSelector);
        for (IVillagerGoalProvider provider : HearthServices.goalProviders()) {
            try {
                provider.addGoals(this, goalSelector, targetSelector, p);
            } catch (RuntimeException e) {
                HearthAndCrownMod.LOGGER.error("Goal provider {} failed", provider.getClass().getName(), e);
            }
        }
        goalsOf(goalSelector).stream().filter(g -> !goalsBefore.contains(g)).forEach(providerGoals::add);
        goalsOf(targetSelector).stream().filter(g -> !targetsBefore.contains(g)).forEach(providerTargets::add);
        goalsBuiltFor = p.getProfession();
        goalsBuiltForTier = p.getTier();
    }

    private static Set<Goal> goalsOf(GoalSelector selector) {
        return selector.getAvailableGoals().stream().map(WrappedGoal::getGoal).collect(Collectors.toSet());
    }

    // --- client-visible state --------------------------------------------------------------

    /** Current slot of the daily routine (server side; updated every second). */
    public Activity getActivity() {
        return activity;
    }

    public ProfessionType getSyncedProfession() {
        ProfessionType[] values = ProfessionType.values();
        int i = entityData.get(DATA_PROFESSION);
        return i >= 0 && i < values.length ? values[i] : ProfessionType.UNEMPLOYED;
    }

    public CitizenTier getSyncedTier() {
        CitizenTier[] values = CitizenTier.values();
        int i = entityData.get(DATA_TIER);
        return i >= 0 && i < values.length ? values[i] : CitizenTier.PEASANT;
    }

    public int getSkinVariant() {
        return entityData.get(DATA_SKIN);
    }

    public int getHairVariant() {
        return entityData.get(DATA_HAIR);
    }

    // --- interaction (full dialogue GUI comes in #23) --------------------------------------

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || isBaby()) return super.mobInteract(player, hand);
        if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
            if (sp.level() instanceof ServerLevel sl
                    && com.hearthandcrown.villager.bond.Customization.rename(sl, this, sp, sp.getMainHandItem())) {
                return InteractionResult.SUCCESS; // name tags rename the profile (#24)
            }
            if (sp.isShiftKeyDown()) {
                profile().ifPresent(p -> sp.displayClientMessage(Component.literal(
                        p.getFullName() + " - " + p.getProfession().name().toLowerCase() + ", "
                                + p.getTier().name().toLowerCase() + " - mood " + Math.round(p.getHappiness()) + "%"), true));
            } else {
                com.hearthandcrown.villager.net.DialogueNetwork.open(sp, this);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    /** Names of running goals, for test diagnostics. */
    public String goalSelectorRunning() {
        return goalSelector.getAvailableGoals().stream().filter(WrappedGoal::isRunning)
                .map(g -> g.getGoal().getClass().getSimpleName()).toList().toString();
    }

    /** Children grow up into apprentices (#111). */
    @Override
    protected void ageBoundaryReached() {
        super.ageBoundaryReached();
        if (!isBaby() && level() instanceof ServerLevel serverLevel) {
            profile().ifPresent(p -> com.hearthandcrown.villager.social.Apprenticeship.onGrownUp(serverLevel, p, getRandom()));
        }
    }

    /** Keeps the villager facing {@code player} for a few seconds (refreshed by every dialogue action). */
    public void startTalking(Player player) {
        talkPartner = player.getUUID();
        talkUntil = level().getGameTime() + TALK_TICKS;
    }

    @Nullable
    public Player getTalkPartner() {
        if (getTradingPlayer() != null) return getTradingPlayer();
        if (talkPartner == null) return null;
        Player p = level().getPlayerByUUID(talkPartner);
        if (p == null || level().getGameTime() > talkUntil || distanceToSqr(p) > 8 * 8) {
            talkPartner = null;
            return null;
        }
        return p;
    }

    // --- death & mourning ------------------------------------------------------------------

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level().isClientSide || !VillagerModule.REGISTRY.isRunning()) return;
        UUID id = getUUID();
        HearthServices.buildingsOrStub().releaseClaims(id);
        profile().ifPresent(p -> {
            p.setAlive(false);
            SocialGraph.onDeath(p);
        });
    }

    @Override
    public boolean removeWhenFarAway(double distanceToPlayer) {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    // --- vanilla villager plumbing ---------------------------------------------------------

    @Override
    protected void rewardTradeXp(MerchantOffer offer) {
    }

    @Override
    protected void updateTrades() {
    }

    // --- market trading (#108) -------------------------------------------------------------

    /**
     * Opens the vanilla trading screen with the village market's offers for this merchant
     * ({@code IEconomyService.getMarketOffers}). Returns false if there is nothing to sell.
     */
    public boolean openMarket(net.minecraft.server.level.ServerPlayer player) {
        if (!(level() instanceof ServerLevel serverLevel) || isTrading() || isBaby()) return false;
        if (profile().map(p -> p.getProfession() != ProfessionType.MERCHANT).orElse(true)) return false;
        UUID village = profile().map(VillagerProfile::getVillageId).orElse(null);
        if (village == null) return false;
        var offers = HearthServices.economyOrStub().getMarketOffers(serverLevel, village, getUUID(), player);
        if (offers.isEmpty()) return false;
        marketOffers = offers;
        setTradingPlayer(player);
        openTradingScreen(player, getDisplayName(), 1);
        return true;
    }

    @Override
    public net.minecraft.world.item.trading.MerchantOffers getOffers() {
        return marketOffers != null ? marketOffers : super.getOffers();
    }

    @Override
    public void setTradingPlayer(@Nullable Player player) {
        super.setTradingPlayer(player);
        if (player == null) marketOffers = null;
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        super.notifyTrade(offer);
        if (level() instanceof ServerLevel serverLevel && getTradingPlayer() != null && marketOffers != null) {
            UUID village = profile().map(VillagerProfile::getVillageId).orElse(null);
            if (village != null) {
                HearthServices.economyOrStub().onMarketTrade(serverLevel, village, getUUID(), getTradingPlayer(), offer);
            }
        }
    }

    /** Ends trading when the customer walks off, dies or the villager is hurt (vanilla villagers do the same). */
    public void checkTradingPlayer() {
        Player customer = getTradingPlayer();
        if (customer != null && (!customer.isAlive() || distanceToSqr(customer) > 8 * 8)) {
            if (customer instanceof net.minecraft.server.level.ServerPlayer sp) sp.closeContainer();
            setTradingPlayer(null);
        }
    }

    @Nullable
    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
        return null; // children come from the family system (#22), not vanilla breeding
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.VILLAGER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.VILLAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.VILLAGER_DEATH;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.VILLAGER_YES;
    }

    @Override
    protected SoundEvent getTradeUpdatedSound(boolean positive) {
        return positive ? SoundEvents.VILLAGER_YES : SoundEvents.VILLAGER_NO;
    }
}
