package com.hearthandcrown.villager.bond;

import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import com.hearthandcrown.villager.profile.VillagerProfile;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TieredItem;

/**
 * Players customize villagers they're close to (#24): rename with a name tag, hand over armor,
 * tools and weapons to wear. Village members or Friend bond (30+) only.
 */
public final class Customization {

    public static final int MAX_NAME = 32;

    private Customization() {
    }

    public static boolean mayCustomize(ServerLevel level, VillagerProfile p, Player player) {
        return PlayerBond.canCommand(level, p, player.getUUID());
    }

    /** Which slot a held item would go to, or null if villagers don't wear it. */
    public static EquipmentSlot slotFor(ItemStack stack) {
        if (stack.getItem() instanceof ArmorItem armor) return armor.getEquipmentSlot();
        if (stack.getItem() instanceof ShieldItem) return EquipmentSlot.OFFHAND;
        if (stack.getItem() instanceof TieredItem) return EquipmentSlot.MAINHAND; // swords, axes, picks, hoes, shovels
        return null;
    }

    /** Renames the villager's profile from a name tag ("Given Surname"). Returns true if the tag was used. */
    public static boolean rename(ServerLevel level, TownVillager villager, Player player, ItemStack tag) {
        if (!tag.is(Items.NAME_TAG) || !tag.has(DataComponents.CUSTOM_NAME)) return false;
        VillagerProfile p = villager.profile().orElse(null);
        if (p == null) return false;
        if (!mayCustomize(level, p, player)) {
            player.displayClientMessage(Component.translatable("dialogue.hearthandcrown.customize.refuse"), true);
            return true; // swallow the click so vanilla doesn't rename the entity either
        }
        String raw = tag.getHoverName().getString().strip();
        if (raw.isEmpty()) return false;
        if (raw.length() > MAX_NAME) raw = raw.substring(0, MAX_NAME);
        int space = raw.indexOf(' ');
        String given = space < 0 ? raw : raw.substring(0, space);
        String surname = space < 0 ? p.getSurname() : raw.substring(space + 1).strip();
        p.setName(given, surname);
        VillagerModule.REGISTRY.markDirty();
        if (!player.getAbilities().instabuild) tag.shrink(1);
        player.displayClientMessage(Component.translatable("dialogue.hearthandcrown.customize.renamed", p.getFullName()), true);
        return true;
    }

    /** Puts the player's held armor/tool/weapon on the villager; gives back what it wore before. */
    public static PlayerBond.Reply equip(ServerLevel level, TownVillager villager, VillagerProfile p, Player player,
                                         ItemStack held) {
        EquipmentSlot slot = slotFor(held);
        if (slot == null) return PlayerBond.Reply.refuse("customize.not_wearable");
        if (!mayCustomize(level, p, player)) return PlayerBond.Reply.refuse("customize.refuse");
        ItemStack previous = villager.getItemBySlot(slot).copy();
        ItemStack given = held.copyWithCount(1);
        if (!player.getAbilities().instabuild) held.shrink(1);
        villager.setItemSlot(slot, given);
        villager.setDropChance(slot, 2.0f); // always drops intact on death
        if (!previous.isEmpty() && !player.getInventory().add(previous)) player.drop(previous, false);
        return PlayerBond.Reply.say("customize.equipped", given.getHoverName());
    }
}
