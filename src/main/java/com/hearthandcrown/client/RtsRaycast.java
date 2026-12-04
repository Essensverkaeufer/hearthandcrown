package com.hearthandcrown.client;

import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.Optional;

/**
 * Unprojects the free mouse cursor into world space during RTS Command Mode
 * to pick entities (villagers) and blocks accurately.
 */
@EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID, value = Dist.CLIENT)
public final class RtsRaycast {
    private static final Matrix4f LAST_PROJ = new Matrix4f();
    private static final Matrix4f LAST_VIEW = new Matrix4f();
    private static Vec3 lastCamPos = Vec3.ZERO;
    private static boolean matricesValid = false;

    private RtsRaycast() {
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        LAST_PROJ.set(event.getProjectionMatrix());
        LAST_VIEW.set(event.getModelViewMatrix());
        lastCamPos = event.getCamera().getPosition();
        matricesValid = true;
    }

    @Nullable
    public static HitResult raycastCursor(double maxDistance) {
        Minecraft mc = Minecraft.getInstance();
        if (!matricesValid || mc.level == null || mc.player == null) {
            return mc.hitResult;
        }

        double winW = mc.getWindow().getScreenWidth();
        double winH = mc.getWindow().getScreenHeight();
        if (winW <= 0 || winH <= 0) {
            return mc.hitResult;
        }

        double ndcX = (2.0 * mc.mouseHandler.xpos()) / winW - 1.0;
        double ndcY = 1.0 - (2.0 * mc.mouseHandler.ypos()) / winH;

        Matrix4f inv = new Matrix4f(LAST_PROJ).mul(LAST_VIEW).invert();
        Vector4f near = new Vector4f((float) ndcX, (float) ndcY, -1.0f, 1.0f).mul(inv);
        Vector4f far = new Vector4f((float) ndcX, (float) ndcY, 1.0f, 1.0f).mul(inv);
        if (Math.abs(near.w) < 1e-6f || Math.abs(far.w) < 1e-6f) {
            return mc.hitResult;
        }
        near.div(near.w);
        far.div(far.w);

        Vec3 dir = new Vec3(far.x - near.x, far.y - near.y, far.z - near.z).normalize();
        Vec3 start = lastCamPos;
        Vec3 end = start.add(dir.scale(maxDistance));

        HitResult blockHit = mc.level.clip(new ClipContext(
                start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
        double bestDist = blockHit.getType() != HitResult.Type.MISS
                ? blockHit.getLocation().distanceTo(start)
                : maxDistance;

        Entity bestEntity = null;
        Vec3 bestEntityPos = null;
        AABB searchBox = new AABB(start, end).inflate(1.5);
        for (Entity candidate : mc.level.getEntities(mc.player, searchBox, e -> e instanceof LivingEntity && e.isPickable())) {
            AABB box = candidate.getBoundingBox().inflate(0.3);
            Optional<Vec3> hit = box.clip(start, end);
            if (hit.isPresent()) {
                double d = hit.get().distanceTo(start);
                if (d < bestDist) {
                    bestDist = d;
                    bestEntity = candidate;
                    bestEntityPos = hit.get();
                }
            }
        }

        if (bestEntity != null) {
            return new EntityHitResult(bestEntity, bestEntityPos);
        }
        return blockHit;
    }
}
