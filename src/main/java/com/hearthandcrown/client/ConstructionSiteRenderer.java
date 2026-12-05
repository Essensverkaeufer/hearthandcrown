package com.hearthandcrown.client;

import com.hearthandcrown.client.ui.ClientVillageSnapshot;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.net.VillageSnapshotPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.List;

/**
 * Renders floating progress labels ("Bakery: 42%") above active blueprint construction sites.
 */
@EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID, value = Dist.CLIENT)
public final class ConstructionSiteRenderer {

    private ConstructionSiteRenderer() {
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS
                || !ClientVillageSnapshot.isInVillage()) {
            return;
        }
        List<VillageSnapshotPayload.ConstructionSiteSummary> sites = ClientVillageSnapshot.getConstructionSites();
        if (sites.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        Vec3 cam = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        var buffer = mc.renderBuffers().bufferSource();

        for (VillageSnapshotPayload.ConstructionSiteSummary site : sites) {
            double x = site.origin().getX() + 0.5;
            double y = site.origin().getY() + 5.5;
            double z = site.origin().getZ() + 0.5;
            if (mc.player.distanceToSqr(x, y, z) > 96.0 * 96.0) {
                continue;
            }
            poseStack.pushPose();
            poseStack.translate(x - cam.x, y - cam.y, z - cam.z);
            poseStack.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
            poseStack.scale(0.025f, -0.025f, 0.025f);

            String label = site.name() + ": " + site.percent() + "%";
            float w = -mc.font.width(label) / 2.0f;
            mc.font.drawInBatch(label, w, 0, 0xFFFFE49A, false,
                    poseStack.last().pose(), buffer, Font.DisplayMode.NORMAL, 0x60000000, 0x00F000F0);
            poseStack.popPose();
        }
        buffer.endBatch();
    }
}
