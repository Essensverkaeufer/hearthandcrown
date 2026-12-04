package com.hearthandcrown.villager.bond;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * A personal favor a villager asked one player for: bring items ({@link Kind#FETCH}) or carry an
 * apology to a rival ({@link Kind#RECONCILE}).
 */
public record FavorQuest(Kind kind, UUID player, @Nullable ResourceLocation item, int count,
                         @Nullable UUID target, String targetName, long expiresAt) {

    public enum Kind { FETCH, RECONCILE }

    public static FavorQuest fetch(UUID player, Item item, int count, long expiresAt) {
        return new FavorQuest(Kind.FETCH, player, BuiltInRegistries.ITEM.getKey(item), count, null, "", expiresAt);
    }

    public static FavorQuest reconcile(UUID player, UUID target, String targetName, long expiresAt) {
        return new FavorQuest(Kind.RECONCILE, player, null, 0, target, targetName, expiresAt);
    }

    public Item itemOrAir() {
        return item == null ? net.minecraft.world.item.Items.AIR : BuiltInRegistries.ITEM.get(item);
    }

    public boolean expired(long gameTime) {
        return gameTime >= expiresAt;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Kind", kind.name());
        tag.putUUID("Player", player);
        if (item != null) tag.putString("Item", item.toString());
        tag.putInt("Count", count);
        if (target != null) tag.putUUID("Target", target);
        tag.putString("TargetName", targetName);
        tag.putLong("Expires", expiresAt);
        return tag;
    }

    @Nullable
    public static FavorQuest load(CompoundTag tag) {
        if (!tag.hasUUID("Player")) return null;
        Kind kind;
        try {
            kind = Kind.valueOf(tag.getString("Kind"));
        } catch (IllegalArgumentException e) {
            return null;
        }
        ResourceLocation item = tag.contains("Item") ? ResourceLocation.tryParse(tag.getString("Item")) : null;
        UUID target = tag.hasUUID("Target") ? tag.getUUID("Target") : null;
        return new FavorQuest(kind, tag.getUUID("Player"), item, tag.getInt("Count"), target,
                tag.getString("TargetName"), tag.getLong("Expires"));
    }
}
