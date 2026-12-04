package com.hearthandcrown.ai.schedule;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/** Small helpers for moving items between block containers and a villager's inventory. */
public final class Containers {

    private Containers() {
    }

    @Nullable
    public static IItemHandler at(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) return null;
        return level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
    }

    /** Takes up to {@code max} items matching {@code filter} out of the handler. */
    public static ItemStack extract(IItemHandler handler, Predicate<ItemStack> filter, int max) {
        ItemStack taken = ItemStack.EMPTY;
        for (int slot = 0; slot < handler.getSlots() && taken.getCount() < max; slot++) {
            ItemStack inSlot = handler.getStackInSlot(slot);
            if (inSlot.isEmpty() || !filter.test(inSlot)) continue;
            if (!taken.isEmpty() && !ItemStack.isSameItemSameComponents(taken, inSlot)) continue;
            ItemStack got = handler.extractItem(slot, max - taken.getCount(), false);
            if (taken.isEmpty()) {
                taken = got;
            } else {
                taken.grow(got.getCount());
            }
        }
        return taken;
    }

    /** Inserts as much as fits; returns what is left over. */
    public static ItemStack insert(IItemHandler handler, ItemStack stack) {
        return ItemHandlerHelper.insertItemStacked(handler, stack, false);
    }

    /** Removes up to {@code count} items like {@code like} from the villager inventory. */
    public static ItemStack takeFromInventory(SimpleContainer inv, ItemStack like, int count) {
        ItemStack taken = ItemStack.EMPTY;
        for (int slot = 0; slot < inv.getContainerSize() && taken.getCount() < count; slot++) {
            ItemStack s = inv.getItem(slot);
            if (s.isEmpty() || !ItemStack.isSameItem(s, like)) continue;
            ItemStack got = s.split(count - taken.getCount());
            if (taken.isEmpty()) {
                taken = got;
            } else {
                taken.grow(got.getCount());
            }
        }
        inv.setChanged();
        return taken;
    }

    public static boolean inventoryHas(SimpleContainer inv, ItemStack like) {
        for (int slot = 0; slot < inv.getContainerSize(); slot++) {
            if (ItemStack.isSameItem(inv.getItem(slot), like)) return true;
        }
        return false;
    }
}
