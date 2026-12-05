package com.hearthandcrown.worldsim;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.production.Storage;
import com.hearthandcrown.production.WorkshopStorage;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TieredItem;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Defenders take gear from their guard post / barracks storage (#241): the right weapon for their role
 * and the best armor per slot, only into empty slots or as a strict upgrade; the old piece goes back.
 */
@EventBusSubscriber(modid = "hearthandcrown")
public final class GuardOutfitter {

    static final int INTERVAL = 1_200;
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private GuardOutfitter() {
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level.getGameTime() % INTERVAL != 0) return;
        for (TownVillager v : level.getEntities(VillagerModule.TOWN_VILLAGER.get(), TownVillager::isAlive)) {
            outfit(level, v);
        }
    }

    /** Equips {@code villager} from its village's armouries. Returns how many items it took. */
    static int outfit(ServerLevel level, TownVillager villager) {
        var p = villager.profile().orElse(null);
        if (p == null || p.getVillageId() == null || villager.isBaby()
                || !VillageDefense.isDefenseRole(p.getProfession())) return 0;
        List<Storage> stores = armouries(level, p.getVillageId());
        if (stores.isEmpty()) return 0;
        int taken = 0;
        boolean archer = p.getProfession() == ProfessionType.ARCHER;
        taken += upgrade(villager, EquipmentSlot.MAINHAND, stores, s -> weaponScore(s, archer));
        for (EquipmentSlot slot : ARMOR) {
            taken += upgrade(villager, slot, stores, s -> s.getItem() instanceof ArmorItem a && a.getEquipmentSlot() == slot
                    ? a.getDefense() * 10 + a.getToughness() : -1);
        }
        return taken;
    }

    /** Higher is better; -1 = not usable for this role. */
    static float weaponScore(ItemStack s, boolean archer) {
        if (archer) return s.getItem() instanceof BowItem || s.getItem() instanceof CrossbowItem ? 1 : -1;
        if (s.getItem() instanceof SwordItem || s.getItem() instanceof AxeItem) {
            return ((TieredItem) s.getItem()).getTier().getAttackDamageBonus() + (s.getItem() instanceof SwordItem ? 0.5f : 0);
        }
        return -1;
    }

    private static int upgrade(TownVillager villager, EquipmentSlot slot, List<Storage> stores,
                               java.util.function.ToDoubleFunction<ItemStack> score) {
        ItemStack worn = villager.getItemBySlot(slot);
        double current = worn.isEmpty() ? -1 : score.applyAsDouble(worn);
        Storage bestStore = null;
        int bestSlot = -1;
        double best = current;
        for (Storage store : stores) {
            for (int i = 0; i < store.getContainerSize(); i++) {
                ItemStack s = store.getItem(i);
                if (s.isEmpty()) continue;
                double sc = score.applyAsDouble(s);
                if (sc > best) {
                    best = sc;
                    bestStore = store;
                    bestSlot = i;
                }
            }
        }
        if (bestStore == null) return 0;
        ItemStack taken = bestStore.removeItem(bestSlot, 1);
        if (!worn.isEmpty()) {
            ItemStack back = worn.copy();
            for (int i = 0; i < bestStore.getContainerSize() && !back.isEmpty(); i++) {
                if (bestStore.getItem(i).isEmpty()) {
                    bestStore.setItem(i, back);
                    back = ItemStack.EMPTY;
                }
            }
            if (!back.isEmpty()) villager.spawnAtLocation(back);
        }
        villager.setItemSlot(slot, taken);
        villager.setDropChance(slot, 2.0f);
        bestStore.setChanged();
        return 1;
    }

    private static List<Storage> armouries(ServerLevel level, UUID village) {
        List<Storage> out = new ArrayList<>();
        for (RoomType t : List.of(RoomType.GUARD_POST, RoomType.BARRACKS)) {
            for (var room : HearthServices.buildingsOrStub().getRooms(village, t)) {
                if (room.valid()) out.addAll(WorkshopStorage.chests(level, room));
            }
        }
        return out;
    }
}
