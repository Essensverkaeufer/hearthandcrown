package com.hearthandcrown.villager.client;

import com.hearthandcrown.api.model.CitizenTier;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.TownVillager;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Draws the villager's texture layers on top of the vanilla base skin, in order:
 * <ol>
 *   <li><b>Skin</b> - one of the 7 vanilla biome looks (plains, desert, ...).</li>
 *   <li><b>Tier mark</b> - {@code textures/entity/villager/tier/<tier>.png} over the outfit (#114).</li>
 *   <li><b>Hair</b> - {@code hearthandcrown:textures/entity/villager/hair/<n>.png}, skipped if missing.</li>
 *   <li><b>Outfit</b> - {@code hearthandcrown:textures/entity/villager/outfit/<profession>.png}
 *       (or {@code <profession>_<tier>.png} for tier-specific looks, e.g. noble velvet); falls back
 *       to the closest vanilla profession overlay until our own art exists.</li>
 * </ol>
 * Drop a correctly named 64x64 PNG into the resources and it is picked up with no code change.
 */
public class TownVillagerLayers extends RenderLayer<TownVillager, VillagerModel<TownVillager>> {

    private static final String[] SKINS = {"plains", "desert", "jungle", "savanna", "snow", "swamp", "taiga"};
    private static final Map<ResourceLocation, Boolean> EXISTS = new ConcurrentHashMap<>();

    public TownVillagerLayers(RenderLayerParent<TownVillager, VillagerModel<TownVillager>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, TownVillager villager,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (villager.isInvisible()) return;
        VillagerModel<TownVillager> model = getParentModel();

        String skin = SKINS[Math.floorMod(villager.getSkinVariant(), SKINS.length)];
        renderColoredCutoutModel(model, ResourceLocation.withDefaultNamespace("textures/entity/villager/type/" + skin + ".png"),
                poseStack, buffer, packedLight, villager, -1);

        ResourceLocation hair = mod("textures/entity/villager/hair/" + villager.getHairVariant() + ".png");
        if (exists(hair)) {
            renderColoredCutoutModel(model, hair, poseStack, buffer, packedLight, villager, -1);
        }

        ResourceLocation outfit = outfitTexture(villager.getSyncedProfession(), villager.getSyncedTier());
        if (outfit != null && !villager.isBaby()) {
            renderColoredCutoutModel(model, outfit, poseStack, buffer, packedLight, villager, -1);
        }

        // Tier mark over the outfit (#114): artisan belt, burgher sash, noble cloak. Peasants wear none.
        if (!villager.isBaby() && villager.getSyncedTier() != CitizenTier.PEASANT) {
            ResourceLocation mark = mod("textures/entity/villager/tier/"
                    + villager.getSyncedTier().name().toLowerCase(Locale.ROOT) + ".png");
            if (exists(mark)) renderColoredCutoutModel(model, mark, poseStack, buffer, packedLight, villager, -1);
        }
    }

    @Nullable
    private static ResourceLocation outfitTexture(ProfessionType job, CitizenTier tier) {
        String name = job.name().toLowerCase(Locale.ROOT);
        ResourceLocation tiered = mod("textures/entity/villager/outfit/" + name + "_" + tier.name().toLowerCase(Locale.ROOT) + ".png");
        if (exists(tiered)) return tiered;
        ResourceLocation own = mod("textures/entity/villager/outfit/" + name + ".png");
        if (exists(own)) return own;
        String vanilla = vanillaFallback(job);
        return vanilla == null ? null : ResourceLocation.withDefaultNamespace("textures/entity/villager/profession/" + vanilla + ".png");
    }

    @Nullable
    private static String vanillaFallback(ProfessionType job) {
        return switch (job) {
            case UNEMPLOYED -> null;
            case BUILDER -> "mason";
            case HAULER -> "leatherworker";
            case FARMER, MILLER -> "farmer";
            case LUMBERJACK, ARCHER -> "fletcher";
            case MINER -> "toolsmith";
            case BAKER, CHEF -> "butcher";
            case BLACKSMITH, KNIGHT -> "armorer";
            case BREWER, APOTHECARY -> "cleric";
            case MERCHANT -> "cartographer";
            case GUARD -> "weaponsmith";
            case NOBLE_STEWARD -> "librarian";
        };
    }

    private static ResourceLocation mod(String path) {
        return ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, path);
    }

    private static boolean exists(ResourceLocation texture) {
        return EXISTS.computeIfAbsent(texture,
                t -> Minecraft.getInstance().getResourceManager().getResource(t).isPresent());
    }
}
