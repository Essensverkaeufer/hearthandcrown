package com.hearthandcrown.villager.client;

import com.hearthandcrown.villager.TownVillager;
import com.mojang.blaze3d.vertex.PoseStack;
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
    protected void scale(TownVillager villager, PoseStack poseStack, float partialTick) {
        float s = villager.isBaby() ? 0.5f : 0.9375f; // vanilla villager scale
        poseStack.scale(s, s, s);
        shadowRadius = villager.isBaby() ? 0.25f : 0.5f;
    }
}
