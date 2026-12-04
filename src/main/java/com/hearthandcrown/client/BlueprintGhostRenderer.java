package com.hearthandcrown.client;

import com.hearthandcrown.building.BlueprintManager;
import com.hearthandcrown.client.ui.ClientVillageSnapshot;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Renders green/red ghost bounding-box previews for blueprint placement in-world and in RTS mode.
 */
@EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID, value = Dist.CLIENT)
public final class BlueprintGhostRenderer {
    private static BlueprintManager.BlueprintDefinition activeBlueprint;
    private static int rotationSteps = 0;
    private static BlockPos lastOrigin;
    private static boolean lastValid = true;

    private BlueprintGhostRenderer() {
    }

    public static void setActiveBlueprint(@Nullable BlueprintManager.BlueprintDefinition blueprint) {
        activeBlueprint = blueprint;
        if (blueprint == null) {
            rotationSteps = 0;
            lastOrigin = null;
        }
    }

    @Nullable
    public static BlueprintManager.BlueprintDefinition getActiveBlueprint() {
        return activeBlueprint;
    }

    public static int getRotationSteps() {
        return rotationSteps;
    }

    public static void rotate() {
        rotationSteps = (rotationSteps + 1) % 4;
    }

    @Nullable
    public static BlockPos getLastOrigin() {
        return lastOrigin;
    }

    public static boolean isLastValid() {
        return lastValid;
    }

    public static int rotatedWidth(BlueprintManager.BlueprintDefinition def) {
        return (rotationSteps % 2 == 1) ? def.depth() : def.width();
    }

    public static int rotatedDepth(BlueprintManager.BlueprintDefinition def) {
        return (rotationSteps % 2 == 1) ? def.width() : def.depth();
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (activeBlueprint == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        HitResult hit = RtsCommandMode.isActive() ? RtsRaycast.raycastCursor(128.0) : mc.hitResult;
        if (mc.player == null || mc.level == null || hit == null || hit.getType() != HitResult.Type.BLOCK) {
            lastOrigin = null;
            return;
        }

        BlockPos origin = ((BlockHitResult) hit).getBlockPos().above();
        lastOrigin = origin;

        int w = rotatedWidth(activeBlueprint);
        int h = activeBlueprint.height();
        int d = rotatedDepth(activeBlueprint);
        lastValid = isPlacementValid(mc, origin, w, d);

        Vec3 cam = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);

        AABB box = new AABB(
                origin.getX(), origin.getY(), origin.getZ(),
                origin.getX() + w,
                origin.getY() + h,
                origin.getZ() + d
        );
        VertexConsumer consumer = mc.renderBuffers().bufferSource().getBuffer(RenderType.lines());
        if (lastValid) {
            LevelRenderer.renderLineBox(poseStack, consumer, box, 0.25f, 0.90f, 0.45f, 0.85f);
        } else {
            LevelRenderer.renderLineBox(poseStack, consumer, box, 0.95f, 0.22f, 0.22f, 0.90f);
        }
        mc.renderBuffers().bufferSource().endBatch(RenderType.lines());

        poseStack.popPose();
    }

    private static boolean isPlacementValid(Minecraft mc, BlockPos origin, int w, int d) {
        for (int x = 0; x < w; x += Math.max(1, w / 4)) {
            for (int z = 0; z < d; z += Math.max(1, d / 4)) {
                BlockPos check = origin.offset(x, 1, z);
                if (mc.level.getBlockState(check).blocksMotion()) {
                    return false;
                }
            }
        }
        return true;
    }
}
