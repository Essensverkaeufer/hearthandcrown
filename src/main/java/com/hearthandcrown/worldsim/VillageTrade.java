package com.hearthandcrown.worldsim;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.event.TradeCaravanArrivedEvent;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.core.village.VillageSavedData;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Persistent trade routes between a local post and simulated neighbors. */
@EventBusSubscriber(modid = "hearthandcrown")
public final class VillageTrade {
    private static final long DAY = 24_000;
    private static final long RETRY = 1_200;
    private static final int PARTNERS = 3;
    private static final int MAX_ROUTES = 12;
    static final int AMBUSH_MIN_TREASURY = 64;
    static final int AMBUSH_CHANCE_PERCENT = 10;
    static final String VISUAL = "hearthandcrown_trade_caravan";
    /** Visual caravans despawn after this long (long enough to walk to the market). */
    static final int CARAVAN_TICKS = 1_200;
    private static final List<String> TOWNS =
            List.of("Alderwick", "Briarford", "Dalehaven", "Elmbridge", "Fernholt", "Oakmere", "Reedbank");

    private VillageTrade() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hctrade")
                .then(Commands.literal("neighbors").executes(context -> report(context.getSource(), true)))
                .then(Commands.literal("routes").executes(context -> report(context.getSource(), false)))
                .then(routeCommand("import", true, event))
                .then(routeCommand("export", false, event))
                .then(Commands.literal("cancel").then(Commands.argument("route", UuidArgument.uuid())
                        .executes(context -> cancel(context.getSource(), UuidArgument.getUuid(context, "route"))))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> routeCommand(String name, boolean importing,
                                                                           RegisterCommandsEvent event) {
        return Commands.literal(name).then(Commands.argument("partner", IntegerArgumentType.integer(1, PARTNERS))
                .then(Commands.argument("item", ItemArgument.item(event.getBuildContext()))
                        .then(Commands.argument("amount", IntegerArgumentType.integer(1, 64))
                                .executes(context -> configure(context.getSource(),
                                        IntegerArgumentType.getInteger(context, "partner"),
                                        BuiltInRegistries.ITEM.getKey(ItemArgument.getItem(context, "item").getItem()),
                                        IntegerArgumentType.getInteger(context, "amount"), importing)))));
    }

    private static int configure(CommandSourceStack source, int index, ResourceLocation item, int amount,
                                 boolean importing) {
        var town = memberVillage(source);
        if (town.isEmpty()) {
            return failure(source, "Stand in a village charter you belong to.");
        }
        ServerLevel level = source.getLevel();
        if (!TradeGoods.get(level.getServer()).containsKey(item) || item.equals(BuiltInRegistries.ITEM.getKey(Items.EMERALD))) {
            return failure(source, "That item is not available for caravan trade.");
        }
        UUID village = town.orElseThrow().villageId();
        var post = nearestPost(level, village, BlockPos.containing(source.getPosition()));
        if (post.isEmpty()) {
            return failure(source, "Stand near a barrel in a validated market to configure a caravan post.");
        }
        TradeLedger data = TradeLedger.get(level);
        if (data.routes(village).size() >= MAX_ROUTES) {
            return failure(source, "This village has reached the trade route limit.");
        }
        var route = new TradeLedger.Route(UUID.randomUUID(), village, index, post.orElseThrow(), item, amount,
                importing, level.getGameTime() + 20, 0);
        data.routes.put(route.id, route);
        data.setDirty();
        source.sendSuccess(() -> Component.literal("Trade route " + route.id + " configured with "
                + partnerName(level, village, index) + "."), false);
        return 1;
    }

    private static int cancel(CommandSourceStack source, UUID id) {
        var town = memberVillage(source);
        TradeLedger data = TradeLedger.get(source.getLevel());
        var route = data.routes.get(id);
        if (route == null || town.isEmpty() || !route.village.equals(town.orElseThrow().villageId())) {
            return failure(source, "No matching route in your village.");
        }
        data.routes.remove(id);
        data.setDirty();
        source.sendSuccess(() -> Component.literal("Trade route canceled."), false);
        return 1;
    }

    private static int report(CommandSourceStack source, boolean neighbors) {
        var town = memberVillage(source);
        if (town.isEmpty()) {
            return failure(source, "Stand in a village charter you belong to.");
        }
        ServerLevel level = source.getLevel();
        UUID village = town.orElseThrow().villageId();
        TradeLedger data = TradeLedger.get(level);
        if (neighbors) {
            for (int index = 1; index <= PARTNERS; index++) {
                var name = partnerName(level, village, index);
                int reputation = data.partner(village, index).reputation;
                var specialty = RegionalTrade.specialty(TradeGoods.get(level.getServer()).keySet(),
                        partnerSeed(level, village, index));
                var line = Component.translatable("hearthandcrown.trade.neighbor", index, name, reputation,
                        RegionalTrade.distance(index), specialty == null ? Component.literal("-")
                                : BuiltInRegistries.ITEM.get(specialty).getDescription());
                source.sendSuccess(() -> line, false);
            }
            return PARTNERS;
        }
        var routes = data.routes(village);
        source.sendSuccess(() -> Component.literal(routes.size() + " trade routes"), false);
        for (var route : routes) {
            var line = Component.literal(route.id + " · " + (route.importing ? "Import " : "Export ") + route.amount
                    + " × " + route.item + " · " + partnerName(level, village, route.partner)
                    + " · " + (route.price > 0 ? "Traveling" : "Scheduled"));
            source.sendSuccess(() -> line, false);
        }
        return routes.size();
    }

    private static Optional<VillageData> memberVillage(CommandSourceStack source) {
        var player = source.getPlayer();
        if (player == null || source.getLevel() != source.getServer().overworld()) {
            return Optional.empty();
        }
        var villages = HearthServices.villagesOrStub();
        return villages.getNearestVillage(source.getLevel(), player.blockPosition(), 256)
                .filter(village -> villages.isMember(source.getLevel(), player, village.villageId()));
    }

    private static Optional<BlockPos> nearestPost(ServerLevel level, UUID village, BlockPos from) {
        return HearthServices.buildingsOrStub().getRooms(village, RoomType.MARKET).stream()
                .filter(RoomInstance::valid).filter(room -> contains(room, from))
                .flatMap(room -> BlockPos.betweenClosedStream(from.offset(-6, -2, -6), from.offset(6, 2, 6))
                        .filter(pos -> contains(room, pos) && level.hasChunkAt(pos)
                                && level.getBlockEntity(pos) instanceof BarrelBlockEntity)
                        .map(BlockPos::immutable))
                .min(Comparator.<BlockPos>comparingDouble(from::distSqr).thenComparingLong(BlockPos::asLong));
    }

    private static boolean contains(RoomInstance room, BlockPos p) {
        var low = room.minCorner();
        var high = room.maxCorner();
        return p.getX() >= low.getX() && p.getX() <= high.getX()
                && p.getY() >= low.getY() && p.getY() <= high.getY()
                && p.getZ() >= low.getZ() && p.getZ() <= high.getZ();
    }

    private static int failure(CommandSourceStack source, String text) {
        source.sendFailure(Component.literal(text));
        return 0;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        long now = level.getGameTime();
        if (now % 20 != 0) {
            return;
        }
        TradeLedger ledger = TradeLedger.get(level);
        for (var route : List.copyOf(ledger.routes.values())) {
            if (now >= route.next && advance(level, ledger, route, now)) {
                ledger.setDirty();
            }
        }
    }

    static boolean advance(ServerLevel level, TradeLedger ledger, TradeLedger.Route route, long now) {
        var town = HearthServices.villagesOrStub().getVillage(level, route.village).orElse(null);
        var good = TradeGoods.get(level.getServer()).get(route.item);
        if (town == null || good == null || !level.hasChunkAt(route.post)) {
            return false;
        }
        var container = level.getBlockEntity(route.post);
        boolean valid = HearthServices.buildingsOrStub().getRooms(route.village, RoomType.MARKET).stream()
                .anyMatch(room -> room.valid() && contains(room, route.post));
        if (!(container instanceof BarrelBlockEntity barrel) || !valid) {
            route.price = 0;
            route.next = now + RETRY;
            return true;
        }

        var partner = ledger.partner(route.village, route.partner);
        long day = now / DAY;
        int target = good.stock() + Math.floorMod(partnerSeed(level, route.village, route.partner)
                ^ route.item.hashCode() ^ day, Math.max(1, good.stock() / 2));
        int stock = Math.clamp(target + partner.balance(route.item, day), 0, target * 2);
        int available = route.importing ? stock : target * 2 - stock;
        var specialty = RegionalTrade.specialty(TradeGoods.get(level.getServer()).keySet(),
                partnerSeed(level, route.village, route.partner));
        int price = route.price == 0 ? RegionalTrade.quote(good, stock, target, partner.reputation,
                route.distance, route.item.equals(specialty), route.importing) : route.price;
        var cargo = new ItemStack(BuiltInRegistries.ITEM.get(route.item));
        var emerald = Items.EMERALD.getDefaultInstance();
        boolean arriving = route.price > 0;
        int coins = price * route.amount;
        var payment = route.importing ? emerald : cargo;
        var goods = route.importing ? cargo : emerald;
        int cost = route.importing ? coins : route.amount;
        int quantity = route.importing ? route.amount : coins;
        int received = arriving ? arrivalQuantity(level, town, route, now, quantity) : quantity;
        boolean traded = !cargo.isEmpty() && route.amount <= available
                && TradeStock.exchange(barrel, payment, cost, goods, received, arriving);
        if (!traded && !cargo.isEmpty() && route.amount <= available && received > quantity) {
            // A full barrel must not block a delivery that already has room for the original cargo.
            received = quantity;
            traded = TradeStock.exchange(barrel, payment, cost, goods, quantity, true);
        }
        if (!traded) {
            route.price = 0;
            route.next = now + RETRY;
        } else if (arriving) {
            route.price = 0;
            route.next = now + RegionalTrade.restTicks(route.distance);
            partner.traded(route.item, day, route.importing ? -route.amount : route.amount);
            showCaravan(level, town, route.partner, true);
            notifyArrival(level, town, received - quantity);
            NeoForge.EVENT_BUS.post(new TradeCaravanArrivedEvent(route.village,
                    partnerName(level, route.village, route.partner), cargoStacks(goods, received)));
        } else {
            route.price = price;
            route.next = now + RegionalTrade.travelTicks(route.distance);
            showCaravan(level, town, route.partner, false);
        }
        return true;
    }

    private static int arrivalQuantity(ServerLevel level, VillageData town, TradeLedger.Route route, long now, int cargo) {
        long rollSeed = partnerSeed(level, town.villageId(), route.partner)
                ^ route.id.getLeastSignificantBits() ^ Long.rotateLeft(route.id.getMostSignificantBits(), 17)
                ^ now / DAY;
        int roll = RandomSource.create(rollSeed).nextInt(100);
        return receivedCargo(cargo, town.treasuryEmeralds(), hasActiveEscort(level, town), roll);
    }

    static int receivedCargo(int cargo, int treasury, boolean escorted, int roll) {
        if (escorted) {
            return cargo + cargo / 10;
        }
        if (treasury >= AMBUSH_MIN_TREASURY && roll < AMBUSH_CHANCE_PERCENT) {
            return Math.max(1, cargo - Math.max(1, cargo / 3));
        }
        return cargo;
    }

    static boolean hasActiveEscort(ServerLevel level, VillageData village) {
        var citizens = HearthServices.villagerRegistryOrStub();
        var defense = DefenseLedger.get(level);
        int radius = VillageSavedData.get(level).getRadius(village.villageId());
        return citizens.getVillagers(village.villageId()).stream().anyMatch(profile -> {
            UUID citizen = profile.getVillagerId();
            var assignment = defense.assignments.get(citizen);
            boolean defending = VillageDefense.isDefenseRole(profile.getProfession())
                    || (assignment != null && assignment.village().equals(village.villageId())
                    && VillageDefense.isDefenseRole(assignment.role()));
            return defending && !citizens.isAway(citizen)
                    && citizens.findLoadedEntity(level, citizen).orElse(null)
                    instanceof LivingEntity entity
                    && entity.isAlive() && !entity.isBaby()
                    && entity.blockPosition().distSqr(village.centerPos()) <= (double) radius * radius;
        });
    }

    private static void notifyArrival(ServerLevel level, VillageData village, int difference) {
        if (difference == 0) {
            return;
        }
        var message = Component.translatable(difference > 0 ? "hearthandcrown.caravan.escorted"
                : "hearthandcrown.caravan.ambushed", Math.abs(difference));
        for (var player : level.players()) {
            if (village.memberPlayerIds().contains(player.getUUID())) {
                player.displayClientMessage(message, false);
            }
        }
    }

    private static List<ItemStack> cargoStacks(ItemStack goods, int quantity) {
        List<ItemStack> stacks = new ArrayList<>();
        while (quantity > 0) {
            int amount = Math.min(quantity, goods.getMaxStackSize());
            stacks.add(goods.copyWithCount(amount));
            quantity -= amount;
        }
        return stacks;
    }

    private static long partnerSeed(ServerLevel level, UUID village, int index) {
        return level.getSeed() ^ village.getLeastSignificantBits() ^ (index * 0x9E3779B97F4A7C15L);
    }

    static String partnerName(ServerLevel level, UUID village, int index) {
        int offset = Math.floorMod(partnerSeed(level, village, 0), TOWNS.size());
        return TOWNS.get((offset + index - 1) % TOWNS.size());
    }

    private static void showCaravan(ServerLevel level, VillageData town, int partner, boolean arriving) {
        int radius = VillageSavedData.get(level).getRadius(town.villageId());
        double angle = Math.floorMod(partnerSeed(level, town.villageId(), partner), 360) * Math.PI / 180;
        int x = (int) Math.round(Math.cos(angle) * radius);
        int z = (int) Math.round(Math.sin(angle) * radius);
        var edge = town.centerPos().offset(x, 0, z);
        if (!level.hasChunkAt(edge)) {
            return;
        }
        var start = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, edge);
        // Arriving caravans walk to the market (or the village centre); departing ones walk out (#102).
        BlockPos end;
        if (arriving) {
            end = HearthServices.buildingsOrStub().getRooms(town.villageId(), RoomType.MARKET).stream()
                    .filter(room -> room.valid()).map(room -> room.signPos()).findFirst().orElse(town.centerPos());
        } else {
            end = start.offset((int) Math.round(Math.cos(angle) * 24), 0, (int) Math.round(Math.sin(angle) * 24));
        }
        spawnCaravan(level, start, end);
    }

    /** One trader leading two llamas from {@code start} towards {@code end}; purely visual. Returns the entities. */
    static List<net.minecraft.world.entity.Entity> spawnCaravan(ServerLevel level, BlockPos start, BlockPos end) {
        List<net.minecraft.world.entity.Entity> spawned = new ArrayList<>();
        var trader = EntityType.WANDERING_TRADER.create(level);
        if (trader == null) {
            return spawned;
        }
        trader.addTag(VISUAL);
        trader.setInvulnerable(true);
        trader.setDespawnDelay(CARAVAN_TICKS);
        trader.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5);
        if (!level.addFreshEntity(trader)) {
            return spawned;
        }
        spawned.add(trader);
        trader.getNavigation().moveTo(end.getX() + 0.5, end.getY(), end.getZ() + 0.5, 0.6);
        for (int i = 0; i < 2; i++) {
            var llama = EntityType.TRADER_LLAMA.create(level);
            if (llama == null) {
                continue;
            }
            llama.addTag(VISUAL);
            llama.setInvulnerable(true);
            llama.setDespawnDelay(CARAVAN_TICKS);
            llama.moveTo(start.getX() + 0.5 - (i + 1) * 1.5, start.getY(), start.getZ() + 0.5);
            if (level.addFreshEntity(llama)) {
                llama.setLeashedTo(trader, true);
                spawned.add(llama);
            }
        }
        return spawned;
    }

    @SubscribeEvent
    public static void visualOnly(PlayerInteractEvent.EntityInteract event) {
        if (event.getTarget().getTags().contains(VISUAL)) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void visualOnlySpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getTarget().getTags().contains(VISUAL)) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
        }
    }
}
