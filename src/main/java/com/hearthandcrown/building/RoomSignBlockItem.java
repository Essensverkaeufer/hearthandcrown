package com.hearthandcrown.building;

import com.hearthandcrown.api.model.RoomType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * BlockItem for Requirement Signs showing live data-driven room requirements and unlocks on hover.
 */
public class RoomSignBlockItem extends BlockItem {
    private final RoomType roomType;

    public RoomSignBlockItem(RoomSignBlock block, Properties properties) {
        super(block, properties);
        this.roomType = block.getRoomType();
    }

    public RoomType getRoomType() {
        return roomType;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.addAll(buildTooltipLines(roomType));
    }

    public static List<Component> buildTooltipLines(RoomType type) {
        RoomRequirements req = RoomRequirementsManager.get(type);
        String summary = "Tier " + req.baseTierScore()
                + " | Min Area: " + req.minFloorArea()
                + " | Cap: " + req.defaultCapacity()
                + (type.isOutdoor() ? " (Outdoor)" : " (Enclosed)");
        String needs = req.requiredBlocks().isEmpty()
                ? "Enclosed walls & roof"
                : req.requiredBlocks().stream()
                        .map(r -> r.count() + "x " + r.label())
                        .collect(Collectors.joining(", "));
        return List.of(
                Component.literal(summary).withStyle(ChatFormatting.GRAY),
                Component.literal("Needs: " + needs).withStyle(ChatFormatting.GOLD),
                Component.literal("Unlocks: " + unlocksFor(type)).withStyle(ChatFormatting.AQUA)
        );
    }

    public static String unlocksFor(RoomType type) {
        return switch (type) {
            case HOUSE_TIER_1 -> "Peasant housing & beds";
            case HOUSE_TIER_2 -> "Artisan housing & beds";
            case HOUSE_TIER_3 -> "Burgher housing & beds";
            case MANOR -> "Noble housing & prestige";
            case WAREHOUSE -> "Village storage & Hauler jobs";
            case MARKET -> "Merchant stalls & trade";
            case BAKERY -> "Baker jobs & bread";
            case MILL -> "Miller jobs & flour";
            case SMITHY -> "Blacksmith jobs & tools";
            case SAWMILL -> "Carpenter jobs & beams";
            case TAVERN -> "Innkeeper jobs & morale";
            case APOTHECARY -> "Apothecary jobs & remedies";
            case BARRACKS -> "Guard housing & training";
            case CHAPEL -> "Morale & Tier 3 promotion";
            case TOWN_HALL -> "Civic center & neighbor trade";
            case FARM -> "Farmer jobs & crops";
            case LUMBER_CAMP -> "Lumberjack jobs & logs";
            case MINE -> "Miner jobs & stone/ore";
            case KITCHEN -> "Cook jobs & stews";
            case BREWERY -> "Brewer jobs & ale";
            case BUILDERS_YARD -> "Builder jobs & blueprints";
            case GUARD_POST -> "Guard patrol anchor";
        };
    }

    public static List<RoomType> sortedRoomTypes() {
        return Arrays.stream(RoomType.values())
                .sorted(Comparator
                        .comparingInt(RoomSignBlockItem::categoryOrder)
                        .thenComparingInt(t -> RoomRequirementsManager.get(t).baseTierScore())
                        .thenComparingInt(Enum::ordinal))
                .toList();
    }

    private static int categoryOrder(RoomType type) {
        return switch (type) {
            case HOUSE_TIER_1, HOUSE_TIER_2, HOUSE_TIER_3, MANOR -> 0; // Houses first
            case TOWN_HALL, CHAPEL, BARRACKS, GUARD_POST -> 2; // Civic/defense last
            default -> 1; // Workshops & economy
        };
    }
}
