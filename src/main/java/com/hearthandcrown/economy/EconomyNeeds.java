package com.hearthandcrown.economy;

import com.hearthandcrown.production.Storage;
import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.IVillagerProfile;
import com.hearthandcrown.api.event.VillagerTierChangedEvent;
import com.hearthandcrown.api.model.CitizenTier;
import com.hearthandcrown.api.model.NeedEvaluation;
import com.hearthandcrown.api.model.NeedStatus;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.api.stub.StubEconomyService;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Evaluates live village needs and publishes tier changes through the shared villager event. */
@EventBusSubscriber(modid = "hearthandcrown")
public final class EconomyNeeds extends StubEconomyService {
    private static final long SAMPLE_TICKS = 20;
    private static final ResourceLocation NEEDS_MOOD = id("needs");
    private static final TagKey<Item> TAVERN_DRINK = tag("tavern_drink");
    private static final List<RoomType> HOUSING =
            List.of(RoomType.HOUSE_TIER_1, RoomType.HOUSE_TIER_2, RoomType.HOUSE_TIER_3, RoomType.MANOR);
    private static final double SERVICE_DISTANCE_SQUARED = 64 * 64;

    private final MinecraftServer server;
    private Map<UUID, CitizenNeeds.Streak> streaks = new HashMap<>();

    private EconomyNeeds(MinecraftServer server) {
        this.server = server;
    }

    @SubscribeEvent
    public static void register(ServerAboutToStartEvent event) {
        HearthServices.registerEconomyService(new EconomyNeeds(event.getServer()));
    }

    @SubscribeEvent
    public static void reset(ServerStoppedEvent event) {
        if (HearthServices.economyOrStub() instanceof EconomyNeeds economy && economy.server == event.getServer()) {
            HearthServices.registerEconomyService(null);
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (HearthServices.economyOrStub() instanceof EconomyNeeds economy
                && economy.server == event.getServer()
                && event.getServer().overworld().getGameTime() % SAMPLE_TICKS == 0) {
            economy.observeVillages();
        }
    }

    @Override
    public NeedEvaluation evaluateVillagerNeeds(UUID villageId, IVillagerProfile villager) {
        var registry = HearthServices.villagerRegistryOrStub();
        if (!registry.isAway(villager.getVillagerId())) {
            for (ServerLevel level : server.getAllLevels()) {
                var entity = registry.findLoadedEntity(level, villager.getVillagerId());
                if (entity.orElse(null) instanceof LivingEntity citizen) {
                    var evaluation = inspect(level, villageId, citizen, villager.getTier())
                            .toEvaluation(villager.getTier());
                    if (WarehouseStock.lowStock(level, villageId).isEmpty()) {
                        return evaluation;
                    }
                    var needs = new ArrayList<>(evaluation.needs());
                    needs.add(new NeedStatus("warehouse_stock", 0, false));
                    return new NeedEvaluation(evaluation.overallHappiness(), evaluation.eligibleForPromotion(),
                            List.copyOf(needs));
                }
            }
        }
        return super.evaluateVillagerNeeds(villageId, villager);
    }

    @Override
    public int collectTaxes(UUID villageId) {
        return TownTaxes.collect(server.overworld(), villageId);
    }

    private void observeVillages() {
        var registry = HearthServices.villagerRegistryOrStub();
        long time = server.overworld().getGameTime();
        Map<UUID, CitizenNeeds.Streak> current = new HashMap<>();
        for (var village : VillageSavedData.get(server.overworld()).allVillages()) {
            for (IVillagerProfile profile : registry.getVillagers(village.villageId())) {
                if (registry.isAway(profile.getVillagerId())) {
                    continue;
                }
                for (ServerLevel level : server.getAllLevels()) {
                    if (registry.findLoadedEntity(level, profile.getVillagerId()).orElse(null)
                            instanceof LivingEntity citizen && citizen.isAlive()) {
                        observe(level, village.villageId(), citizen, profile, time).ifPresent(streak ->
                                current.put(profile.getVillagerId(), streak));
                        break;
                    }
                }
            }
        }
        streaks = current;
    }

    private Optional<CitizenNeeds.Streak> observe(ServerLevel level, UUID villageId, LivingEntity citizen,
                                                 IVillagerProfile profile, long time) {
        var registry = HearthServices.villagerRegistryOrStub();
        UUID villagerId = profile.getVillagerId();
        CitizenTier tier = profile.getTier();
        var assessment = inspect(level, villageId, citizen, tier);
        boolean grace = NeedsGrace.get(level).inGrace(villageId, level.getGameTime());
        registry.setHappinessModifier(villagerId, NEEDS_MOOD, NeedsGrace.mood(assessment.happiness(), tier, grace),
                SAMPLE_TICKS * 2);
        var transition = CitizenNeeds.track(tier, assessment, time, SAMPLE_TICKS,
                Optional.ofNullable(streaks.get(villagerId)));
        if (transition.newTier().isPresent()) {
            var next = transition.newTier().orElseThrow();
            NeoForge.EVENT_BUS.post(new VillagerTierChangedEvent(villageId, villagerId, tier, next));
            if (registry.getProfile(villagerId).map(IVillagerProfile::getTier).filter(next::equals).isPresent()) {
                return Optional.empty();
            }
        }
        return transition.streak();
    }

    private static CitizenNeeds.Assessment inspect(ServerLevel level, UUID villageId, LivingEntity citizen,
                                                   CitizenTier tier) {
        BlockPos at = citizen.blockPosition();
        var building = HearthServices.buildingsOrStub();
        var home = building.getHome(citizen.getUUID()).filter(room -> room.valid()
                && room.villageId().equals(villageId)).or(() -> homePosition(level, citizen).flatMap(bed -> HOUSING.stream()
                .flatMap(type -> building.getRooms(villageId, type).stream())
                .filter(room -> room.valid() && contains(room, bed))
                .max(java.util.Comparator.comparingInt(RoomInstance::tierScore))));

        List<ItemStack> household = home.map(room -> supplies(level, List.of(room))).orElseGet(List::of);
        List<ItemStack> market = supplies(level, nearbyRooms(villageId, RoomType.MARKET, at));
        List<ItemStack> tavern = supplies(level, nearbyRooms(villageId, RoomType.TAVERN, at));
        List<ItemStack> food = new ArrayList<>(household);
        food.addAll(market);
        food.addAll(tavern);

        boolean tavernDrink = tavern.stream().anyMatch(stack -> stack.is(TAVERN_DRINK));
        int drink = tavernDrink || (tier == CitizenTier.PEASANT && food.stream().anyMatch(EconomyNeeds::water))
                ? 100 : 0;
        TagKey<Item> luxuryTag = tag("tier" + tier.getLevel() + "_luxury");
        int luxury = food.stream().anyMatch(stack -> stack.is(luxuryTag)) ? 100 : 0;
        boolean hostile = !level.getEntitiesOfClass(Monster.class, citizen.getBoundingBox().inflate(16),
                Entity::isAlive).isEmpty();
        boolean hasBarracks = !nearbyRooms(villageId, RoomType.BARRACKS, at).isEmpty();
        int safety = hostile ? 0 : (tier.getLevel() < CitizenTier.BURGHER.getLevel() || hasBarracks ? 100 : 50);
        return CitizenNeeds.evaluate(tier, home.map(RoomInstance::tierScore).orElse(0),
                NeedFoodTags.countVarieties(tier, food), drink, safety, luxury);
    }

    private static Optional<BlockPos> homePosition(ServerLevel level, LivingEntity citizen) {
        var brain = citizen.getBrain();
        if (brain.checkMemory(MemoryModuleType.HOME, MemoryStatus.VALUE_PRESENT)) {
            return brain.getMemory(MemoryModuleType.HOME).filter(home -> home.dimension().equals(level.dimension()))
                    .map(home -> home.pos());
        }
        return citizen.getSleepingPos();
    }

    private static List<RoomInstance> nearbyRooms(UUID villageId, RoomType type, BlockPos at) {
        return HearthServices.buildingsOrStub().getRooms(villageId, type).stream()
                .filter(room -> room.valid() && room.signPos().distSqr(at) <= SERVICE_DISTANCE_SQUARED)
                .toList();
    }

    private static List<ItemStack> supplies(ServerLevel level, List<RoomInstance> rooms) {
        List<ItemStack> stacks = new ArrayList<>();
        for (RoomInstance room : rooms) {
            for (int x = SectionPos.blockToSectionCoord(room.minCorner().getX());
                 x <= SectionPos.blockToSectionCoord(room.maxCorner().getX()); x++) {
                for (int z = SectionPos.blockToSectionCoord(room.minCorner().getZ());
                     z <= SectionPos.blockToSectionCoord(room.maxCorner().getZ()); z++) {
                    var chunk = level.getChunkSource().getChunkNow(x, z);
                    if (chunk != null) {
                        chunk.getBlockEntities().forEach((pos, entity) -> {
                            Container container = !contains(room, pos) ? null
                                    : entity instanceof Container vanilla ? vanilla : Storage.of(level, pos, entity);
                            if (container != null) {
                                for (int slot = 0; slot < container.getContainerSize(); slot++) {
                                    ItemStack stack = container.getItem(slot);
                                    if (!stack.isEmpty()) {
                                        stacks.add(stack);
                                    }
                                }
                            }
                        });
                    }
                }
            }
        }
        return stacks;
    }

    private static boolean contains(RoomInstance room, BlockPos pos) {
        BlockPos min = room.minCorner();
        BlockPos max = room.maxCorner();
        return pos.getX() >= min.getX() && pos.getX() <= max.getX()
                && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }

    private static boolean water(ItemStack stack) {
        var potion = stack.get(DataComponents.POTION_CONTENTS);
        return stack.is(Items.WATER_BUCKET) || (stack.is(Items.POTION) && potion != null && potion.is(Potions.WATER));
    }

    private static TagKey<Item> tag(String name) {
        return TagKey.create(Registries.ITEM, id("needs/" + name));
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("hearthandcrown", path);
    }

    @Override
    public net.minecraft.world.item.trading.MerchantOffers getMarketOffers(ServerLevel level, UUID villageId,
            UUID merchantVillager, net.minecraft.world.entity.player.Player player) {
        return MerchantTrading.offers(level, villageId, merchantVillager, player);
    }

    @Override
    public void onMarketTrade(ServerLevel level, UUID villageId, UUID merchantVillager,
                              net.minecraft.world.entity.player.Player player,
                              net.minecraft.world.item.trading.MerchantOffer offer) {
        MerchantTrading.traded(level, villageId, merchantVillager, offer);
    }

    @Override
    public com.hearthandcrown.api.model.VillageEconomy getVillageEconomy(ServerLevel level, UUID villageId) {
        return VillageEconomyReport.build(level, villageId);
    }
}
