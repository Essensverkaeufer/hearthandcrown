package com.hearthandcrown.client;

import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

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

    @Nullable
    public static Vec2 projectToGuiScreen(Vec3 worldPos) {
        Minecraft mc = Minecraft.getInstance();
        if (!matricesValid) {
            return null;
        }
        Vec3 rel = worldPos.subtract(lastCamPos);
        Vector4f clip = new Vector4f((float) rel.x, (float) rel.y, (float) rel.z, 1.0f)
                .mul(LAST_VIEW)
                .mul(LAST_PROJ);
        if (clip.w <= 0.01f) {
            return null;
        }
        float ndcX = clip.x / clip.w;
        float ndcY = clip.y / clip.w;
        float guiX = (ndcX + 1.0f) * 0.5f * mc.getWindow().getGuiScaledWidth();
        float guiY = (1.0f - ndcY) * 0.5f * mc.getWindow().getGuiScaledHeight();
        return new Vec2(guiX, guiY);
    }

    public static List<UUID> selectVillagersInScreenRect(double x1, double y1, double x2, double y2) {
        Minecraft mc = Minecraft.getInstance();
        if (!matricesValid || mc.level == null || mc.player == null) {
            return List.of();
        }
        double minX = Math.min(x1, x2);
        double maxX = Math.max(x1, x2);
        double minY = Math.min(y1, y2);
        double maxY = Math.max(y1, y2);

        List<UUID> result = new ArrayList<>();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity) || e == mc.player || !e.isPickable()) {
                continue;
            }
            var key = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
            if (!HearthAndCrownMod.MOD_ID.equals(key.getNamespace()) || !"town_villager".equals(key.getPath())) {
                continue;
            }
            Vec2 screen = projectToGuiScreen(e.position().add(0.0, e.getBbHeight() * 0.5, 0.0));
            if (screen != null && screen.x >= minX && screen.x <= maxX && screen.y >= minY && screen.y <= maxY) {
                result.add(e.getUUID());
            }
        }
        return result;
    }
}
