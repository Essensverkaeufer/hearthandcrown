package com.hearthandcrown.ai.schedule;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.profile.VillagerProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Morning: eat one food item from a container in the home, else the market or the warehouse.
 * A meal gives a day-long "well fed" mood; finding nothing gives "hungry".
 */
public class EatGoal extends ScheduledGoal {

    public static final ResourceLocation WELL_FED = id("well_fed");
    public static final ResourceLocation HUNGRY = id("hungry");
    private static final int SEARCH_RADIUS = 6;

    private long lastMealDay = -1;
    @Nullable
    private BlockPos pantry;
    private final List<BlockPos> candidates = new ArrayList<>();

    public EatGoal(TownVillager villager) {
        super(villager, Activity.WAKE);
    }

    @Override
    public boolean canUse() {
        // Breakfast lookups are not cheap; check twice a second, offset per villager (#116).
        if ((villager.tickCount / 2 + villager.getId()) % 5 != 0) return false; // goals run on even ticks only
        if (!inActivity() || lastMealDay == today()) return false;
        VillagerProfile p = profile().orElse(null);
        if (p == null || p.getVillageId() == null) return false;
        candidates.clear();
        var buildings = HearthServices.buildingsOrStub();
        buildings.getHome(p.getVillagerId()).ifPresent(home -> candidates.add(center(home)));
        buildings.getRooms(p.getVillageId(), RoomType.MARKET).stream().filter(RoomInstance::valid).findFirst()
                .ifPresent(m -> candidates.add(center(m)));
        buildings.findNearestWarehouse(p.getVillageId(), villager.blockPosition()).ifPresent(candidates::add);
        if (candidates.isEmpty()) {
            goHungry(p);
            return false;
        }
        pantry = candidates.remove(0);
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return inActivity() && pantry != null && lastMealDay != today();
    }

    @Override
    public void tick() {
        if (pantry == null) return;
        if (isStuck()) {
            nextPantryOrGiveUp();
            return;
        }
        if (!walkTo(pantry, 3.0, 0.55)) return;
        ItemStack food = takeFoodNear(pantry);
        if (food.isEmpty()) {
            nextPantryOrGiveUp();
            return;
        }
        villager.swing(InteractionHand.MAIN_HAND);
        villager.playSound(SoundEvents.GENERIC_EAT, 0.6f, 1f);
        profile().ifPresent(p -> {
            var registry = HearthServices.villagerRegistryOrStub();
            registry.clearHappinessModifier(p.getVillagerId(), HUNGRY);
            registry.setHappinessModifier(p.getVillagerId(), WELL_FED, 4f, 24000);
        });
        lastMealDay = today();
        pantry = null;
    }

    private void nextPantryOrGiveUp() {
        if (!candidates.isEmpty()) {
            pantry = candidates.remove(0);
            super.stop();
            return;
        }
        profile().ifPresent(this::goHungry);
        pantry = null;
    }

    private void goHungry(VillagerProfile p) {
        lastMealDay = today();
        HearthServices.villagerRegistryOrStub().setHappinessModifier(p.getVillagerId(), HUNGRY, -4f, 12000);
    }

    private ItemStack takeFoodNear(BlockPos around) {
        for (BlockPos pos : BlockPos.betweenClosed(around.offset(-SEARCH_RADIUS, -2, -SEARCH_RADIUS), around.offset(SEARCH_RADIUS, 2, SEARCH_RADIUS))) {
            IItemHandler h = Containers.at(level(), pos);
            if (h == null) continue;
            ItemStack food = Containers.extract(h, s -> s.getFoodProperties(villager) != null, 1);
            if (!food.isEmpty()) return food;
        }
        return ItemStack.EMPTY;
    }

    private long today() {
        return level().getDayTime() / 24000L;
    }

    private static BlockPos center(RoomInstance r) {
        return new BlockPos((r.minCorner().getX() + r.maxCorner().getX()) / 2, r.minCorner().getY() + 1,
                (r.minCorner().getZ() + r.maxCorner().getZ()) / 2);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, path);
    }
}
