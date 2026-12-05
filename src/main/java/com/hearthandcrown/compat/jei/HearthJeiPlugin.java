package com.hearthandcrown.compat.jei;

import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.RoomRequirements;
import com.hearthandcrown.building.RoomRequirementsManager;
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

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Optional JEI plugin exposing all data-driven {@link WorkshopRecipe}s and Room Sign info pages.
 */
@JeiPlugin
public class HearthJeiPlugin implements IModPlugin {
    public static final ResourceLocation PLUGIN_UID =
            ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "jei_plugin");
    public static final RecipeType<WorkshopRecipeJeiData.WorkshopRecipeEntry> PRODUCTION_TYPE =
            RecipeType.create(HearthAndCrownMod.MOD_ID, "village_production", WorkshopRecipeJeiData.WorkshopRecipeEntry.class);
    public static final RecipeType<MarketTradeJeiData.MarketTradeEntry> MARKET_TRADE_TYPE =
            RecipeType.create(HearthAndCrownMod.MOD_ID, "market_trades", MarketTradeJeiData.MarketTradeEntry.class);

    @Override
    public ResourceLocation getPluginUid() {
        return PLUGIN_UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        var guiHelper = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
                new ProductionCategory(guiHelper),
                new MarketTradeCategory(guiHelper));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            var registries = mc.level.registryAccess();
            var context = net.neoforged.neoforge.common.conditions.ICondition.IContext.EMPTY;
            registration.addRecipes(PRODUCTION_TYPE,
                    WorkshopRecipeJeiData.loadAll(mc.getResourceManager(), registries, context));
            registration.addRecipes(MARKET_TRADE_TYPE,
                    MarketTradeJeiData.loadAll(mc.getResourceManager(), registries, context));
        }

        for (RoomType type : RoomType.values()) {
            ItemStack signStack = new ItemStack(HearthAndCrownMod.ROOM_SIGNS.get(type).get());
            RoomRequirements reqs = RoomRequirementsManager.get(type);
            String reqList = reqs.requiredBlocks().isEmpty()
                    ? "None"
                    : reqs.requiredBlocks().stream()
                            .map(r -> r.count() + "x " + r.label())
                            .collect(Collectors.joining(", "));
            String jobs = Arrays.stream(ProfessionType.values())
                    .filter(p -> p.workplace().map(w -> w == type).orElse(false))
                    .map(Enum::name)
                    .collect(Collectors.joining(", "));
            if (jobs.isEmpty()) {
                jobs = type.name().startsWith("HOUSE") || type == RoomType.MANOR ? "Citizen Housing" : "Village Service";
            }

            registration.addIngredientInfo(
                    signStack,
                    VanillaTypes.ITEM_STACK,
                    Component.literal("Room Type: " + type.name() + (type.isOutdoor() ? " (Outdoor Zone)" : " (Enclosed)")),
                    Component.literal("Min Area: " + reqs.minFloorArea() + " blocks | Capacity: " + reqs.defaultCapacity() + " | Tier: " + reqs.baseTierScore()),
                    Component.literal("Required Blocks: " + reqList),
                    Component.literal("Unlocks / Professions: " + jobs)
            );
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(HearthAndCrownMod.TOWN_CHARTER.get()), PRODUCTION_TYPE);
        HearthAndCrownMod.ROOM_SIGNS.values().forEach(sign ->
                registration.addRecipeCatalyst(new ItemStack(sign.get()), PRODUCTION_TYPE));
        registration.addRecipeCatalyst(
                new ItemStack(HearthAndCrownMod.ROOM_SIGNS.get(RoomType.MARKET).get()), MARKET_TRADE_TYPE);
    }

    private static final class ProductionCategory implements IRecipeCategory<WorkshopRecipeJeiData.WorkshopRecipeEntry> {
        private final IDrawable background;
        private final IDrawable icon;

        ProductionCategory(IGuiHelper guiHelper) {
            this.background = guiHelper.createBlankDrawable(160, 48);
            this.icon = guiHelper.createDrawableIngredient(VanillaTypes.ITEM_STACK,
                    new ItemStack(HearthAndCrownMod.TOWN_CHARTER.get()));
        }

        @Override
        public RecipeType<WorkshopRecipeJeiData.WorkshopRecipeEntry> getRecipeType() {
            return PRODUCTION_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.literal("Village Production");
        }

        @Override
        public int getWidth() {
            return 160;
        }

        @Override
        public int getHeight() {
            return 48;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, WorkshopRecipeJeiData.WorkshopRecipeEntry recipe,
                              IFocusGroup focuses) {
            int count = Math.min(4, recipe.inputs().size());
            for (int i = 0; i < count; i++) {
                builder.addSlot(RecipeIngredientRole.INPUT, 8 + i * 20, 20).addItemStack(recipe.inputs().get(i));
            }
            builder.addSlot(RecipeIngredientRole.OUTPUT, 130, 20).addItemStack(recipe.output());
        }

        @Override
        public void draw(WorkshopRecipeJeiData.WorkshopRecipeEntry recipe, IRecipeSlotsView slotsView,
                         GuiGraphics gfx, double mouseX, double mouseY) {
            background.draw(gfx, 0, 0);
            gfx.drawString(Minecraft.getInstance().font,
                    WorkshopRecipeJeiData.formatStationHeader(recipe.station(), recipe.workTicks()),
                    8, 4, 0xFF404040, false);
            gfx.drawString(Minecraft.getInstance().font, "->", 102, 24, 0xFF606060, false);
        }
    }

    private static final class MarketTradeCategory implements IRecipeCategory<MarketTradeJeiData.MarketTradeEntry> {
        private final IDrawable background;
        private final IDrawable icon;

        MarketTradeCategory(IGuiHelper guiHelper) {
            this.background = guiHelper.createBlankDrawable(150, 44);
            this.icon = guiHelper.createDrawableIngredient(VanillaTypes.ITEM_STACK,
                    new ItemStack(HearthAndCrownMod.ROOM_SIGNS.get(RoomType.MARKET).get()));
        }

        @Override
        public RecipeType<MarketTradeJeiData.MarketTradeEntry> getRecipeType() {
            return MARKET_TRADE_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.literal("Village Market Trades");
        }

        @Override
        public int getWidth() {
            return 150;
        }

        @Override
        public int getHeight() {
            return 44;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, MarketTradeJeiData.MarketTradeEntry recipe, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 20, 18).addItemStack(recipe.payment());
            builder.addSlot(RecipeIngredientRole.OUTPUT, 114, 18).addItemStack(recipe.result());
        }

        @Override
        public void draw(MarketTradeJeiData.MarketTradeEntry recipe, IRecipeSlotsView slotsView, GuiGraphics gfx,
                         double mouseX, double mouseY) {
            background.draw(gfx, 0, 0);
            String header = "Daily Stock: " + recipe.dailyStock()
                    + recipe.season().map(s -> " (" + s + ")").orElse("");
            gfx.drawString(Minecraft.getInstance().font, header, 8, 4, 0xFF404040, false);
            gfx.drawString(Minecraft.getInstance().font, "->", 68, 22, 0xFF606060, false);
        }
    }
}
