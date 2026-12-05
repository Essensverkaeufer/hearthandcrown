package com.hearthandcrown.production;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

/**
 * A storage block the economy can use (#98): a vanilla single chest or barrel, or any modded block
 * that exposes {@link Capabilities.ItemHandler#BLOCK} (Sophisticated Storage, Create vaults, ...).
 * Presented as a plain {@link Container} so the workshop, hauling and disaster code stays the same.
 * Furnaces, hoppers and other vanilla machines are deliberately not storage.
 */
public final class Storage implements Container {

    private final BlockPos pos;
    @Nullable
    private final Container container;
    @Nullable
    private final IItemHandler handler;

    private Storage(BlockPos pos, @Nullable Container container, @Nullable IItemHandler handler) {
        this.pos = pos.immutable();
        this.container = container;
        this.handler = handler;
    }

    /** The storage at {@code pos}, or null if that block is not one. */
    @Nullable
    public static Storage at(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) return null;
        return of(level, pos, level.getBlockEntity(pos));
    }

    @Nullable
    public static Storage of(ServerLevel level, BlockPos pos, @Nullable BlockEntity entity) {
        if (entity == null) return null;
        if (entity instanceof ChestBlockEntity chest) {
            // Double chests stay excluded: each half would be counted separately.
            return chest.getBlockState().getOptionalValue(ChestBlock.TYPE).orElse(ChestType.SINGLE) == ChestType.SINGLE
                    ? new Storage(pos, chest, null) : null;
        }
        if (entity instanceof BarrelBlockEntity barrel) return new Storage(pos, barrel, null);
        var type = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(entity.getType());
        if (type == null || "minecraft".equals(type.getNamespace())) return null;
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, entity.getBlockState(), entity, null);
        return handler == null || handler.getSlots() == 0 ? null : new Storage(pos, null, handler);
    }

    /** Wraps a bare item handler, as modded storage exposes it. For GameTests. */
    static Storage ofHandler(BlockPos pos, IItemHandler handler) {
        return new Storage(pos, null, handler);
    }

    public BlockPos getBlockPos() {
        return pos;
    }

    public boolean isModded() {
        return handler != null;
    }

    // --- Container ---------------------------------------------------------------------

    @Override
    public int getContainerSize() {
        return container != null ? container.getContainerSize() : handler.getSlots();
    }

    @Override
    public boolean isEmpty() {
        for (int i = 0; i < getContainerSize(); i++) {
            if (!getItem(i).isEmpty()) return false;
        }
        return true;
    }

    /** For modded storage this is the handler's own stack: read it, don't modify it. */
    @Override
    public ItemStack getItem(int slot) {
        return container != null ? container.getItem(slot) : handler.getStackInSlot(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        return container != null ? container.removeItem(slot, amount) : handler.extractItem(slot, amount, false);
    }

    public ItemStack simulateExtraction(int slot, int amount) {
        if (container != null) {
            var stack = container.getItem(slot);
            return stack.copyWithCount(Math.min(stack.getCount(), amount));
        }
        return handler.extractItem(slot, amount, true);
    }

    boolean canReplaceSlot() {
        return container != null || handler instanceof IItemHandlerModifiable;
    }

    /** Returns what could not be restored to the slot. */
    public ItemStack restoreExtraction(int slot, ItemStack stack) {
        if (handler != null) {
            return handler.insertItem(slot, stack, false);
        }
        var present = container.getItem(slot);
        if (!present.isEmpty() && !ItemStack.isSameItemSameComponents(present, stack)) {
            return stack;
        }
        int limit = Math.min(container.getMaxStackSize(), stack.getMaxStackSize());
        int added = Math.min(stack.getCount(), Math.max(0, limit - present.getCount()));
        container.setItem(slot, stack.copyWithCount(present.getCount() + added));
        container.setChanged();
        return stack.copyWithCount(stack.getCount() - added);
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (container != null) return container.removeItemNoUpdate(slot);
        ItemStack in = handler.getStackInSlot(slot);
        return in.isEmpty() ? ItemStack.EMPTY : handler.extractItem(slot, in.getCount(), false);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (container != null) {
            container.setItem(slot, stack);
        } else if (handler instanceof IItemHandlerModifiable modifiable) {
            modifiable.setStackInSlot(slot, stack);
        } else {
            removeItemNoUpdate(slot);
            if (!stack.isEmpty()) handler.insertItem(slot, stack, false);
        }
    }

    @Override
    public int getMaxStackSize() {
        return container != null ? container.getMaxStackSize() : Math.min(99, handler.getSlotLimit(0));
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return container != null ? container.canPlaceItem(slot, stack) : handler.isItemValid(slot, stack);
    }

    @Override
    public void setChanged() {
        if (container != null) container.setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void clearContent() {
        for (int i = 0; i < getContainerSize(); i++) removeItemNoUpdate(i);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Storage s && s.pos.equals(pos);
    }

    @Override
    public int hashCode() {
        return pos.hashCode();
    }
}
