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
    public static final int MAX_PARTICLES_PER_TICK = 24;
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
        double maxDist = Math.min(96.0, mc.options.renderDistance().get() * 16.0);
        double y = mc.player.getY() + 0.35;
        for (double[] pt : computeVisibleBorderPoints(
                center, r, mc.player.getX(), mc.player.getZ(), maxDist, MAX_PARTICLES_PER_TICK)) {
            mc.level.addParticle(ParticleTypes.END_ROD, pt[0], y, pt[1], 0.0, 0.01, 0.0);
        }
    }

    public static java.util.List<double[]> computeVisibleBorderPoints(
            BlockPos center, int radius, double playerX, double playerZ,
            double maxDistBlocks, int maxParticles) {
        double dxCenter = playerX - (center.getX() + 0.5);
        double dzCenter = playerZ - (center.getZ() + 0.5);
        double distToCenter = Math.sqrt(dxCenter * dxCenter + dzCenter * dzCenter);
        if (distToCenter > radius + maxDistBlocks || distToCenter + maxDistBlocks < radius) {
            return java.util.List.of();
        }
        int steps = 48;
        double maxDistSq = maxDistBlocks * maxDistBlocks;
        java.util.List<double[]> points = new java.util.ArrayList<>(Math.min(steps, maxParticles));
        for (int i = 0; i < steps && points.size() < maxParticles; i++) {
            double angle = (2.0 * Math.PI * i) / steps;
            double x = center.getX() + 0.5 + radius * Math.cos(angle);
            double z = center.getZ() + 0.5 + radius * Math.sin(angle);
            double dx = playerX - x;
            double dz = playerZ - z;
            if (dx * dx + dz * dz <= maxDistSq) {
                points.add(new double[]{x, z});
            }
        }
        return points;
    }
}
