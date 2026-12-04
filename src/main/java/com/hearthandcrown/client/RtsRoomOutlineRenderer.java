package com.hearthandcrown.client;

import com.hearthandcrown.client.ui.ClientVillageSnapshot;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.net.VillageSnapshotPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Draws colored bounding-box outlines for registered village rooms while in RTS Command Mode.
 */
@EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID, value = Dist.CLIENT)
public final class RtsRoomOutlineRenderer {

    private RtsRoomOutlineRenderer() {
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS
                || !RtsCommandMode.isActive()
                || !ClientVillageSnapshot.isInVillage()) {
            return;
        }
        List<VillageSnapshotPayload.RoomSummary> rooms = ClientVillageSnapshot.getRooms();
        if (rooms.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }

        Vec3 cam = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);

        VertexConsumer consumer = mc.renderBuffers().bufferSource().getBuffer(RenderType.lines());
        for (VillageSnapshotPayload.RoomSummary r : rooms) {
            AABB box = new AABB(
                    r.min().getX(), r.min().getY(), r.min().getZ(),
                    r.max().getX() + 1, r.max().getY() + 1, r.max().getZ() + 1
            );
            float[] rgba = colorFor(r);
            LevelRenderer.renderLineBox(poseStack, consumer, box, rgba[0], rgba[1], rgba[2], rgba[3]);
        }
        mc.renderBuffers().bufferSource().endBatch(RenderType.lines());
        poseStack.popPose();
    }

    @Nullable
    public static VillageSnapshotPayload.RoomSummary findRoomAt(BlockPos pos,
                                                                 List<VillageSnapshotPayload.RoomSummary> rooms) {
        for (VillageSnapshotPayload.RoomSummary r : rooms) {
            if (isInside(pos, r.min(), r.max())) {
                return r;
            }
        }
        return null;
    }

    private static boolean isInside(BlockPos p, BlockPos min, BlockPos max) {
        return p.getX() >= min.getX() && p.getX() <= max.getX()
                && p.getY() >= min.getY() && p.getY() <= max.getY()
                && p.getZ() >= min.getZ() && p.getZ() <= max.getZ();
    }

    private static float[] colorFor(VillageSnapshotPayload.RoomSummary room) {
        if (!room.valid()) {
            return new float[]{0.95f, 0.22f, 0.22f, 0.80f}; // Red = invalid
        }
        String type = room.roomType();
        if (type.startsWith("HOUSE_") || "MANOR".equals(type)) {
            return new float[]{0.25f, 0.55f, 0.98f, 0.80f}; // Blue = house
        }
        if ("MARKET".equals(type)) {
            return new float[]{0.98f, 0.80f, 0.22f, 0.80f}; // Gold = market
        }
        return new float[]{0.95f, 0.55f, 0.18f, 0.80f}; // Orange = workshop / other
    }
}
