package com.hearthandcrown.compat.jei;

import com.hearthandcrown.core.HearthAndCrownMod;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/**
 * JEI plugin exposing Hearth & Crown workshop production chains.
 */
@JeiPlugin
public class HearthJeiPlugin implements IModPlugin {
    public static final ResourceLocation PLUGIN_UID =
            ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "jei_plugin");
    public static final RecipeType<ProductionChainEntry> PRODUCTION_TYPE =
            RecipeType.create(HearthAndCrownMod.MOD_ID, "village_production", ProductionChainEntry.class);

    public record ProductionChainEntry(String station, ItemStack input, ItemStack output) {
    }

    @Override
    public ResourceLocation getPluginUid() {
        return PLUGIN_UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new ProductionCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        List<ProductionChainEntry> entries = List.of(
                new ProductionChainEntry("Mill -> Bakery", new ItemStack(Items.WHEAT, 2), new ItemStack(Items.BREAD, 2)),
                new ProductionChainEntry("Smithy", new ItemStack(Items.RAW_IRON, 2), new ItemStack(Items.IRON_PICKAXE, 1)),
                new ProductionChainEntry("Sawmill", new ItemStack(Items.OAK_LOG, 1), new ItemStack(Items.OAK_PLANKS, 4)),
                new ProductionChainEntry("Apothecary", new ItemStack(Items.SWEET_BERRIES, 2), new ItemStack(Items.POTION, 1))
        );
        registration.addRecipes(PRODUCTION_TYPE, entries);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(HearthAndCrownMod.TOWN_CHARTER.get()), PRODUCTION_TYPE);
    }

    private static final class ProductionCategory implements IRecipeCategory<ProductionChainEntry> {
        private final IDrawable background;
        private final IDrawable icon;

        ProductionCategory(IGuiHelper guiHelper) {
            this.background = guiHelper.createBlankDrawable(150, 44);
            this.icon = guiHelper.createDrawableIngredient(VanillaTypes.ITEM_STACK, new ItemStack(HearthAndCrownMod.TOWN_CHARTER.get()));
        }

        @Override
        public RecipeType<ProductionChainEntry> getRecipeType() {
            return PRODUCTION_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.literal("Village Production");
        }

        @Override
        public IDrawable getBackground() {
            return background;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, ProductionChainEntry recipe, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 12, 18).addItemStack(recipe.input());
            builder.addSlot(RecipeIngredientRole.OUTPUT, 118, 18).addItemStack(recipe.output());
        }

        @Override
        public void draw(ProductionChainEntry recipe, IRecipeSlotsView slotsView, GuiGraphics gfx, double mouseX, double mouseY) {
            gfx.drawString(Minecraft.getInstance().font, recipe.station(), 8, 4, 0xFF404040, false);
            gfx.drawString(Minecraft.getInstance().font, "->", 68, 22, 0xFF606060, false);
        }
    }
}
