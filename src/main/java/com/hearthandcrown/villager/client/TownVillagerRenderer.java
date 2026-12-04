package com.hearthandcrown.villager.client;

import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.Thought;
import com.hearthandcrown.villager.TownVillager;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.resources.ResourceLocation;

/**
 * Renders a TownVillager with the vanilla villager model and animations, plus layered
 * skin / hair / role-outfit textures ({@link TownVillagerLayers}).
 */
public class TownVillagerRenderer extends MobRenderer<TownVillager, VillagerModel<TownVillager>> {

    private static final ResourceLocation BASE = ResourceLocation.withDefaultNamespace("textures/entity/villager/villager.png");

    public TownVillagerRenderer(EntityRendererProvider.Context context) {
        super(context, new VillagerModel<>(context.bakeLayer(ModelLayers.VILLAGER)), 0.5f);
        addLayer(new CustomHeadLayer<>(this, context.getModelSet(), context.getItemInHandRenderer()));
        addLayer(new TownVillagerLayers(this));
        addLayer(new CrossedArmsItemLayer<>(this, context.getItemInHandRenderer()));
    }

    @Override
    public ResourceLocation getTextureLocation(TownVillager villager) {
        return BASE;
    }

    @Override
    public void render(TownVillager villager, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        super.render(villager, entityYaw, partialTick, poseStack, buffer, packedLight);
        Thought thought = villager.getThought();
        if (thought != Thought.NONE && !villager.isInvisible()) {
            renderThought(villager, thought, poseStack, buffer, packedLight);
        }
    }

    /** Draws the 16x16 thought icon as a camera-facing quad above the head (above the name tag). */
    private void renderThought(TownVillager villager, Thought thought, PoseStack poseStack,
                               MultiBufferSource buffer, int packedLight) {
        ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID,
                "textures/entity/thought/" + thought.textureName() + ".png");
        poseStack.pushPose();
        poseStack.translate(0.0, villager.getBbHeight() + (villager.isBaby() ? 0.45 : 0.85), 0.0);
        poseStack.mulPose(entityRenderDispatcher.cameraOrientation());
        poseStack.scale(0.5f, 0.5f, 0.5f);
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(texture));
        PoseStack.Pose pose = poseStack.last();
        int light = LightTexture.FULL_BRIGHT;
        vertex(vc, pose, -0.5f, -0.5f, 1f, 1f, light);
        vertex(vc, pose, 0.5f, -0.5f, 0f, 1f, light);
        vertex(vc, pose, 0.5f, 0.5f, 0f, 0f, light);
        vertex(vc, pose, -0.5f, 0.5f, 1f, 0f, light);
        poseStack.popPose();
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float u, float v, int light) {
        vc.addVertex(pose, x, y, 0f)
                .setColor(-1)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, 0f, 1f, 0f);
    }

    @Override
    protected void scale(TownVillager villager, PoseStack poseStack, float partialTick) {
        float s = villager.isBaby() ? 0.5f : 0.9375f; // vanilla villager scale
        poseStack.scale(s, s, s);
        shadowRadius = villager.isBaby() ? 0.25f : 0.5f;
    }
}
