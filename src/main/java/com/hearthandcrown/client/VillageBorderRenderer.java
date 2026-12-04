package com.hearthandcrown.client;

import com.hearthandcrown.client.ui.ClientVillageSnapshot;
import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Renders a faint particle ring along the village radius when holding the Town Charter or in RTS mode.
 */
@EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID, value = Dist.CLIENT)
public final class VillageBorderRenderer {
    private static int tickCounter = 0;

    private VillageBorderRenderer() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (++tickCounter < 6) {
            return;
        }
        tickCounter = 0;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !ClientVillageSnapshot.isInVillage()) {
            return;
        }
        boolean holdingCharter = mc.player.getMainHandItem().is(HearthAndCrownMod.TOWN_CHARTER.get())
                || mc.player.getOffhandItem().is(HearthAndCrownMod.TOWN_CHARTER.get());
        if (!holdingCharter && !RtsCommandMode.isActive()) {
            return;
        }

        BlockPos center = ClientVillageSnapshot.getCenterPos();
        int r = ClientVillageSnapshot.getRadius();
        double y = mc.player.getY() + 0.35;
        int steps = 48;
        for (int i = 0; i < steps; i++) {
            double angle = (2.0 * Math.PI * i) / steps;
            double x = center.getX() + 0.5 + r * Math.cos(angle);
            double z = center.getZ() + 0.5 + r * Math.sin(angle);
            if (mc.player.distanceToSqr(x, y, z) <= 96.0 * 96.0) {
                mc.level.addParticle(ParticleTypes.END_ROD, x, y, z, 0.0, 0.01, 0.0);
            }
        }
    }
}
