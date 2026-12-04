package com.hearthandcrown.economy;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.api.task.IWorkTaskSource;
import com.hearthandcrown.api.task.TaskKind;
import com.hearthandcrown.api.task.TaskResult;
import com.hearthandcrown.api.task.WorkTask;
import com.hearthandcrown.production.WorkshopRecipe;
import com.hearthandcrown.production.WorkshopRecipes;
import com.hearthandcrown.production.WorkshopStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Publishes chest-to-chest jobs. Physical movement and item transfer belong to the worker. */
@EventBusSubscriber(modid = "hearthandcrown")
public final class HaulTaskManager implements IWorkTaskSource {
    private static final long CLAIM_TICKS = 2_000;
    private static final long RETRY_TICKS = 200;
    private static final long RESCAN_TICKS = 20;
    private static final HaulTaskManager INSTANCE = new HaulTaskManager();

    private final Map<UUID, Claim> claims = new HashMap<>();
    private final Map<Route, Long> failedUntil = new HashMap<>();
    private final Map<UUID, Long> rescanAfter = new HashMap<>();

    @SubscribeEvent
    public static void register(FMLCommonSetupEvent event) {
        HearthServices.registerWorkTaskSource(INSTANCE);
    }

    @SubscribeEvent
    public static void reset(ServerStoppedEvent event) {
        INSTANCE.claims.clear();
        INSTANCE.failedUntil.clear();
        INSTANCE.rescanAfter.clear();
    }

    @Override
    public Optional<WorkTask> claimNext(ServerLevel level, UUID villageId, UUID villagerId, ProfessionType job,
                                        BlockPos near) {
        if (job != ProfessionType.HAULER || HearthServices.villagerRegistryOrStub().isAway(villagerId)) {
            return Optional.empty();
        }
        long now = level.getGameTime();
        claims.values().removeIf(claim -> claim.route().level().getGameTime() >= claim.expires());
        failedUntil.entrySet().removeIf(entry -> entry.getKey().level().getGameTime() >= entry.getValue());
        rescanAfter.values().removeIf(tick -> now >= tick);
        if (rescanAfter.containsKey(villagerId) || claims.values().stream().anyMatch(c -> c.villager().equals(villagerId))) {
            return Optional.empty();
        }
        rescanAfter.put(villagerId, now + RESCAN_TICKS);
        return routes(level, villageId).stream()
                .filter(move -> available(move.route()))
                .min(Comparator.comparingInt(Move::priority).reversed()
                        .thenComparingDouble(move -> near.distSqr(move.route().from())
                                + move.route().from().distSqr(move.route().to()))
                        .thenComparingLong(move -> move.route().from().asLong())
                        .thenComparingLong(move -> move.route().to().asLong()))
                .map(move -> {
                    UUID id = UUID.randomUUID();
                    Route route = move.route();
                    claims.put(id, new Claim(villagerId, route, now + CLAIM_TICKS));
                    return new WorkTask(id, villageId, TaskKind.HAUL, route.from(), route.to(), move.stack(),
                            null, null, move.priority());
                });
    }

    @Override
    public void complete(UUID taskId, UUID villagerId, TaskResult result) {
        Claim claim = claims.get(taskId);
        if (claim == null || !claim.villager().equals(villagerId)) {
            return;
        }
        claims.remove(taskId);
        if (result == TaskResult.FAILED && claim.route().level().getGameTime() < claim.expires()) {
            failedUntil.put(claim.route(), claim.route().level().getGameTime() + RETRY_TICKS);
        }
    }

    private boolean available(Route route) {
        return !failedUntil.containsKey(route) && claims.values().stream().noneMatch(claim ->
                claim.route().level() == route.level()
                        && (claim.route().touches(route.from()) || claim.route().touches(route.to())));
    }

    private static List<Move> routes(ServerLevel level, UUID villageId) {
        var buildings = HearthServices.buildingsOrStub();
        List<Shop> shops = new ArrayList<>();
        for (RoomType station : RoomType.values()) {
            Collection<WorkshopRecipe> recipes = WorkshopRecipes.atStation(level.getServer(), station).values();
            if (!recipes.isEmpty()) {
                for (var room : buildings.getRooms(villageId, station)) {
                    WorkshopStorage.ports(level, room).ifPresent(ports -> shops.add(new Shop(ports, recipes)));
                }
            }
        }
        var warehouses = buildings.getRooms(villageId, RoomType.WAREHOUSE).stream()
                .flatMap(room -> WorkshopStorage.chests(level, room).stream())
                .distinct().toList();
        List<Move> moves = new ArrayList<>();
        for (Shop target : shops) {
            for (Shop source : shops) {
                if (source != target) {
                    addMoves(level, moves, source.ports().output(), target.ports().input(), target.recipes(), 30);
                }
            }
            for (ChestBlockEntity warehouse : warehouses) {
                addMoves(level, moves, warehouse, target.ports().input(), target.recipes(), 20);
                addMoves(level, moves, target.ports().output(), warehouse, List.of(), 10);
            }
        }
        return moves;
    }

    private static void addMoves(ServerLevel level, List<Move> moves, ChestBlockEntity from, ChestBlockEntity to,
                                 Collection<WorkshopRecipe> demand, int priority) {
        if (from.getBlockPos().equals(to.getBlockPos())) {
            return;
        }
        for (int slot = 0; slot < from.getContainerSize(); slot++) {
            ItemStack stack = from.getItem(slot);
            if (!stack.isEmpty()) {
                int wanted = demand.isEmpty() ? stack.getCount() : demand.stream()
                        .flatMap(recipe -> recipe.ingredients().stream())
                        .filter(ingredient -> ingredient.ingredient().test(stack))
                        .mapToInt(ingredient -> shortage(to, ingredient)).max().orElse(0);
                int quantity = Math.min(stack.getCount(), Math.min(wanted, capacity(to, stack)));
                if (quantity > 0) {
                    moves.add(new Move(new Route(level, from.getBlockPos(), to.getBlockPos()),
                            stack.copyWithCount(quantity), priority));
                }
            }
        }
    }

    private static int shortage(Container inventory, SizedIngredient ingredient) {
        int stocked = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && ingredient.ingredient().test(stack)) {
                stocked += stack.getCount();
            }
        }
        return (int) Math.clamp(2L * ingredient.count() - stocked, 0, Integer.MAX_VALUE);
    }

    private static int capacity(Container inventory, ItemStack stack) {
        int limit = Math.min(inventory.getMaxStackSize(), stack.getMaxStackSize());
        int free = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack current = inventory.getItem(slot);
            if ((current.isEmpty() || ItemStack.isSameItemSameComponents(current, stack))
                    && inventory.canPlaceItem(slot, stack)) {
                free += Math.max(0, limit - current.getCount());
            }
        }
        return free;
    }

    private record Shop(WorkshopStorage.Ports ports, Collection<WorkshopRecipe> recipes) {}
    private record Move(Route route, ItemStack stack, int priority) {}
    private record Claim(UUID villager, Route route, long expires) {}
    private record Route(ServerLevel level, BlockPos from, BlockPos to) {
        boolean touches(BlockPos pos) {
            return from.equals(pos) || to.equals(pos);
        }
    }
}
