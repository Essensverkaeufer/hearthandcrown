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
    public static final int MAX_OUTLINES_PER_FRAME = 64;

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
        double maxDist = mc.options.renderDistance().get() * 16.0;
        List<VillageSnapshotPayload.RoomSummary> visible = filterVisibleRooms(
                rooms, cam.x, cam.y, cam.z, maxDist, MAX_OUTLINES_PER_FRAME);
        if (visible.isEmpty()) {
            return;
        }

        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);

        VertexConsumer consumer = mc.renderBuffers().bufferSource().getBuffer(RenderType.lines());
        for (VillageSnapshotPayload.RoomSummary r : visible) {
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

    public static List<VillageSnapshotPayload.RoomSummary> filterVisibleRooms(
            List<VillageSnapshotPayload.RoomSummary> rooms,
            double camX, double camY, double camZ,
            double maxDistBlocks, int maxRooms) {
        double maxDistSq = maxDistBlocks * maxDistBlocks;
        List<VillageSnapshotPayload.RoomSummary> result = new java.util.ArrayList<>(Math.min(rooms.size(), maxRooms));
        for (VillageSnapshotPayload.RoomSummary r : rooms) {
            if (result.size() >= maxRooms) {
                break;
            }
            double cx = (r.min().getX() + r.max().getX() + 1) * 0.5;
            double cy = (r.min().getY() + r.max().getY() + 1) * 0.5;
            double cz = (r.min().getZ() + r.max().getZ() + 1) * 0.5;
            double dx = cx - camX;
            double dy = cy - camY;
            double dz = cz - camZ;
            if (dx * dx + dy * dy + dz * dz <= maxDistSq) {
                result.add(r);
            }
        }
        return result;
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
