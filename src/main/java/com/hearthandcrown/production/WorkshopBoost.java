package com.hearthandcrown.production;

import com.hearthandcrown.api.model.RoomType;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;

final class WorkshopBoost {
    private WorkshopBoost() {}

    static int boostedTicks(int ordinaryTicks) {
        return ordinaryTicks - ordinaryTicks / 10;
    }

    static int find(Storage input, RoomType station) {
        var tag = switch (station) {
            case BAKERY, KITCHEN, SMITHY -> ItemTags.COALS;
            case SAWMILL -> ItemTags.AXES;
            default -> null;
        };
        if (tag == null) {
            return -1;
        }
        for (int slot = 0; slot < input.getContainerSize(); slot++) {
            var stack = input.getItem(slot);
            if (stack.is(tag) && (station == RoomType.SAWMILL
                    ? stack.isDamageableItem() && input.canReplaceSlot() : !input.simulateExtraction(slot, 1).isEmpty())) {
                return slot;
            }
        }
        return -1;
    }

    static void spend(Container input, int slot) {
        var stack = input.getItem(slot);
        if (!stack.isDamageableItem() || stack.getDamageValue() + 1 >= stack.getMaxDamage()) {
            input.removeItem(slot, 1);
        } else {
            var worn = stack.copy();
            worn.setDamageValue(stack.getDamageValue() + 1);
            input.setItem(slot, worn);
        }
        input.setChanged();
    }
}
