package com.hearthandcrown.compat;

import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;
import java.util.Optional;

/**
 * Optional Curios integration for the Mayor's Signet trinket (falls back to offhand/mainhand).
 */
public final class CuriosCompat {
    private static final String CURIOS_MOD_ID = "curios";

    private CuriosCompat() {
    }

    public static boolean isCuriosLoaded() {
        return ModList.get().isLoaded(CURIOS_MOD_ID);
    }

    public static boolean hasMayorsSignet(Player player) {
        if (player == null) {
            return false;
        }
        Item signet = HearthAndCrownMod.MAYORS_SIGNET.get();
        if (player.getOffhandItem().is(signet) || player.getMainHandItem().is(signet)) {
            return true;
        }
        return isCuriosLoaded() && hasCurioEquipped(player, signet);
    }

    private static boolean hasCurioEquipped(LivingEntity entity, Item item) {
        try {
            Class<?> api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
            Method getInv = api.getMethod("getCuriosInventory", LivingEntity.class);
            Object invOpt = getInv.invoke(null, entity);
            if (invOpt instanceof Optional<?> opt && opt.isPresent()) {
                Object handler = opt.get();
                Method findFirst = handler.getClass().getMethod("findFirstCurio", Item.class);
                Object result = findFirst.invoke(handler, item);
                return result instanceof Optional<?> found && found.isPresent();
            }
        } catch (ReflectiveOperationException ignored) {
            // Curios API unavailable or signature changed
        }
        return false;
    }
}
