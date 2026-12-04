package com.hearthandcrown.client;

import com.hearthandcrown.building.RoomSignBlock;
import com.hearthandcrown.building.RoomSignBlockEntity;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Renders the room type and validity badge (✔/✘) onto the face of each {@link RoomSignBlockEntity}.
 */
public class RoomSignRenderer implements BlockEntityRenderer<RoomSignBlockEntity> {
    private final Font font;

    public RoomSignRenderer(BlockEntityRendererProvider.Context ctx) {
        this.font = ctx.getFont();
    }

    @Override
    public void render(RoomSignBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        Direction facing = be.getBlockState().getValue(RoomSignBlock.FACING);
        poseStack.pushPose();
        poseStack.translate(0.5, 0.56, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        poseStack.translate(0.0, 0.0, 0.13);
        float scale = 0.011f;
        poseStack.scale(scale, -scale, scale);

        String label = be.getRoomType().name().replace('_', ' ');
        if (label.length() > 14) {
            label = label.substring(0, 14);
        }
        String status = be.isLastValid() ? "\u2714" : "\u2718";
        int statusColor = be.isLastValid() ? 0xFF3FD05B : 0xFFE04848;

        font.drawInBatch(label, -font.width(label) / 2.0f, -8, 0xFF2B1C10, false,
                poseStack.last().pose(), buffer, Font.DisplayMode.POLYGON_OFFSET, 0, packedLight);
        font.drawInBatch(status, -font.width(status) / 2.0f, 4, statusColor, false,
                poseStack.last().pose(), buffer, Font.DisplayMode.POLYGON_OFFSET, 0, packedLight);

        poseStack.popPose();
    }

    @EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID, value = Dist.CLIENT)
    public static final class ClientSetup {
        @SubscribeEvent
        public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(HearthAndCrownMod.ROOM_SIGN_BE.get(), RoomSignRenderer::new);
        }
    }
}
