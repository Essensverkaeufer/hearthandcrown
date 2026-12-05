package com.hearthandcrown.production;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.IVillagerProfile;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.economy.WarehouseStock;
import com.hearthandcrown.worldsim.VillageSeasons;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Server-thread callback for the villager's work loop, called after working at the station. */
public final class WorkshopCrafting {
    private WorkshopCrafting() {}

    public enum Result { CRAFTED, STILL_WORKING, UNAVAILABLE, MISSING_INPUTS, OUTPUT_FULL }

    public static int requiredWorkTicks(WorkshopRecipe recipe, IVillagerProfile worker) {
        return (int) Math.ceil(recipe.workTicks() / (1.0 + skill(worker) / 100.0));
    }

    public static Result craftBatch(ServerLevel level, UUID villageId, RoomInstance station, IVillagerProfile worker,
                                    ResourceLocation recipeId, int workedTicks) {
        return WorkshopStorage.ports(level, station).map(ports -> craftBatch(level, villageId, station, worker,
                recipeId, ports.input().getBlockPos(), ports.output().getBlockPos(), workedTicks))
                .orElse(Result.UNAVAILABLE);
    }

    public static Result craftBatch(ServerLevel level, UUID villageId, RoomInstance station, IVillagerProfile worker,
                                    ResourceLocation recipeId, BlockPos inputPos, BlockPos outputPos,
                                    int workedTicks) {
        WorkshopRecipe recipe = WorkshopRecipes.atStation(level.getServer(), station.type()).get(recipeId);
        if (recipe == null || inputPos.equals(outputPos) || !station.villageId().equals(villageId)
                || !within(station, inputPos) || !within(station, outputPos)
                || !HearthServices.buildingsOrStub().getRooms(villageId, station.type()).stream()
                .anyMatch(room -> room.valid() && room.equals(station))
                || !level.hasChunkAt(inputPos) || !level.hasChunkAt(outputPos)
                || !(Storage.at(level, inputPos) instanceof Storage input)
                || !(Storage.at(level, outputPos) instanceof Storage output)) {
            return Result.UNAVAILABLE;
        }
        int requiredTicks = requiredWorkTicks(recipe, worker);
        var lowStock = WarehouseStock.lowStock(level, villageId);
        var outputStack = recipe.result();
        if (lowStock.contains(outputStack.getItem()) || (PreservedFoods.isPreserved(outputStack)
                && PreservedFoods.expedited(VillageSeasons.current(level), lowStock))) {
            requiredTicks -= requiredTicks / 4;
        }
        int boostedTicks = WorkshopBoost.boostedTicks(requiredTicks);
        if (workedTicks < boostedTicks) {
            return Result.STILL_WORKING;
        }

        // Reserve one matching tool or fuel item separately from the recipe's ingredients.
        int boostSlot = WorkshopBoost.find(input, station.type());
        if (boostSlot >= 0) {
            int[] used = allocateInputs(input, recipe.ingredients(), boostSlot);
            if (used != null) {
                Result result = craft(input, output, recipe, skillBonus(level, worker), used);
                if (result == Result.CRAFTED) {
                    WorkshopBoost.spend(input, boostSlot);
                }
                return result;
            }
        }
        return workedTicks < requiredTicks ? Result.STILL_WORKING : craft(input, output, recipe, skillBonus(level, worker));
    }

    private static boolean skillBonus(ServerLevel level, IVillagerProfile worker) {
        return level.getRandom().nextFloat() < skill(worker) / 400f;
    }

    static Result craft(Container input, Container output, WorkshopRecipe recipe, boolean bonus) {
        int[] used = allocateInputs(input, recipe.ingredients(), -1);
        return used == null ? Result.MISSING_INPUTS : craft(input, output, recipe, bonus, used);
    }

    private static Result craft(Container input, Container output, WorkshopRecipe recipe, boolean bonus, int[] used) {
        ItemStack result = recipe.result();
        int[] additions = allocateOutput(output, result, result.getCount() + (bonus ? 1 : 0));
        if (additions == null && bonus) {
            additions = allocateOutput(output, result, result.getCount());
        }
        if (additions == null) {
            return Result.OUTPUT_FULL;
        }

        for (int slot = 0; slot < used.length; slot++) {
            if (used[slot] > 0) {
                input.removeItem(slot, used[slot]);
            }
        }
        for (int slot = 0; slot < additions.length; slot++) {
            if (additions[slot] > 0) {
                int count = output.getItem(slot).getCount() + additions[slot];
                output.setItem(slot, result.copyWithCount(count));
            }
        }
        input.setChanged();
        output.setChanged();
        return Result.CRAFTED;
    }

    // Residual capacities let a later ingredient reclaim a matching slot from a
    // broader ingredient. Neither chest is mutated while planning the batch.
    private static int[] allocateInputs(Container input, List<SizedIngredient> ingredients, int reservedSlot) {
        int slots = input.getContainerSize();
        int source = slots + ingredients.size();
        int sink = source + 1;
        int[][] remaining = new int[sink + 1][sink + 1];
        for (int slot = 0; slot < slots; slot++) {
            ItemStack stack = input.getItem(slot);
            int available = stack.getCount() - (slot == reservedSlot ? 1 : 0);
            remaining[source][slot] = Math.max(0, available);
            for (int ingredient = 0; ingredient < ingredients.size(); ingredient++) {
                if (!stack.isEmpty() && ingredients.get(ingredient).ingredient().test(stack)) {
                    remaining[slot][slots + ingredient] = remaining[source][slot];
                }
            }
        }

        long required = 0;
        for (int ingredient = 0; ingredient < ingredients.size(); ingredient++) {
            int count = ingredients.get(ingredient).count();
            required += count;
            remaining[slots + ingredient][sink] = count;
        }
        for (int moved = 0; moved < required;) {
            int added = augment(remaining, source, sink);
            if (added == 0) {
                return null;
            }
            moved += added;
        }
        return usedSlots(remaining, source, slots);
    }

    private static int[] usedSlots(int[][] remaining, int source, int slots) {
        int[] used = new int[slots];
        for (int slot = 0; slot < slots; slot++) {
            used[slot] = remaining[slot][source];
        }
        return used;
    }

    private static int augment(int[][] remaining, int source, int sink) {
        int[] previous = new int[remaining.length];
        Arrays.fill(previous, -1);
        previous[source] = source;
        var queue = new ArrayDeque<Integer>();
        queue.add(source);
        while (!queue.isEmpty() && previous[sink] == -1) {
            int from = queue.removeFirst();
            for (int to = 0; to < remaining.length; to++) {
                if (previous[to] == -1 && remaining[from][to] > 0) {
                    previous[to] = from;
                    queue.addLast(to);
                }
            }
        }
        if (previous[sink] == -1) {
            return 0;
        }

        int amount = Integer.MAX_VALUE;
        for (int to = sink; to != source; to = previous[to]) {
            amount = Math.min(amount, remaining[previous[to]][to]);
        }
        for (int to = sink; to != source; to = previous[to]) {
            int from = previous[to];
            remaining[from][to] -= amount;
            remaining[to][from] += amount;
        }
        return amount;
    }

    private static int[] allocateOutput(Container output, ItemStack result, int pending) {
        int[] additions = new int[output.getContainerSize()];
        int limit = Math.min(output.getMaxStackSize(), result.getMaxStackSize());
        for (int slot = 0; slot < additions.length && pending > 0; slot++) {
            ItemStack current = output.getItem(slot);
            if ((current.isEmpty() || ItemStack.isSameItemSameComponents(current, result))
                    && output.canPlaceItem(slot, result)) {
                additions[slot] = Math.min(pending, Math.max(0, limit - current.getCount()));
                pending -= additions[slot];
            }
        }
        return pending == 0 ? additions : null;
    }

    private static boolean within(RoomInstance station, BlockPos pos) {
        BlockPos min = station.minCorner();
        BlockPos max = station.maxCorner();
        return pos.getX() >= min.getX() && pos.getX() <= max.getX()
                && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }

    private static int skill(IVillagerProfile worker) {
        return Math.clamp(worker.getSkillLevel(worker.getProfession()), 0, 100);
    }
}
