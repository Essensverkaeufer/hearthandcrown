package com.hearthandcrown.worldsim;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

final class TradeStock {
    private TradeStock() {}

    /** Simulate a whole trade before committing any change. Amounts may span stacks. */
    static boolean exchange(Container container, ItemStack payment, int cost, ItemStack goods, int quantity,
                            boolean commit) {
        var slots = new ItemStack[container.getContainerSize()];
        for (int slot = 0; slot < slots.length; slot++) {
            slots[slot] = container.getItem(slot).copy();
            if (cost > 0 && ItemStack.isSameItemSameComponents(slots[slot], payment)) {
                int amount = Math.min(cost, slots[slot].getCount());
                slots[slot].shrink(amount);
                cost -= amount;
            }
        }
        if (cost > 0) {
            return false;
        }
        int limit = Math.min(goods.getMaxStackSize(), container.getMaxStackSize());
        for (int slot = 0; slot < slots.length && quantity > 0; slot++) {
            var present = slots[slot];
            if ((present.isEmpty() || ItemStack.isSameItemSameComponents(present, goods))
                    && container.canPlaceItem(slot, goods)) {
                int amount = Math.min(quantity, Math.max(0, limit - present.getCount()));
                if (amount > 0) {
                    slots[slot] = goods.copyWithCount(present.getCount() + amount);
                    quantity -= amount;
                }
            }
        }
        if (quantity > 0) {
            return false;
        }
        if (commit) {
            for (int slot = 0; slot < slots.length; slot++) {
                if (!ItemStack.matches(container.getItem(slot), slots[slot])) {
                    container.setItem(slot, slots[slot]);
                }
            }
            container.setChanged();
        }
        return true;
    }
}
