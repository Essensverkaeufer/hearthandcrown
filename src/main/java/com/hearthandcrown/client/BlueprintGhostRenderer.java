package com.hearthandcrown.client;

import com.hearthandcrown.building.BlueprintManager;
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

/**
 * Renders translucent ghost bounding-box previews for blueprint placement in-world and in RTS mode.
 */
@EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID, value = Dist.CLIENT)
public final class BlueprintGhostRenderer {
    private static BlueprintManager.BlueprintDefinition activeBlueprint;

    private BlueprintGhostRenderer() {
    }

    public static void setActiveBlueprint(BlueprintManager.BlueprintDefinition blueprint) {
        activeBlueprint = blueprint;
    }

    public static BlueprintManager.BlueprintDefinition getActiveBlueprint() {
        return activeBlueprint;
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (activeBlueprint == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        HitResult hit = RtsCommandMode.isActive() ? RtsRaycast.raycastCursor(128.0) : mc.hitResult;
        if (mc.player == null || hit == null || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }

        BlockPos origin = ((BlockHitResult) hit).getBlockPos().above();
        Vec3 cam = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);

        AABB box = new AABB(
                origin.getX(), origin.getY(), origin.getZ(),
                origin.getX() + activeBlueprint.width(),
                origin.getY() + activeBlueprint.height(),
                origin.getZ() + activeBlueprint.depth()
        );
        VertexConsumer consumer = mc.renderBuffers().bufferSource().getBuffer(RenderType.lines());
        LevelRenderer.renderLineBox(poseStack, consumer, box, 0.25f, 0.90f, 0.45f, 0.85f);
        mc.renderBuffers().bufferSource().endBatch(RenderType.lines());

        poseStack.popPose();
    }
}
