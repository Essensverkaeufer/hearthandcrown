package com.hearthandcrown.api.model;

/**
 * Functional room types recognized by TekTopia-style Requirement Signs.
 */
public enum RoomType {
    HOUSE_TIER_1,
    HOUSE_TIER_2,
    HOUSE_TIER_3,
    MANOR,
    WAREHOUSE,
    MARKET,
    BAKERY,
    MILL,
    SMITHY,
    SAWMILL,
    TAVERN,
    APOTHECARY,
    BARRACKS,
    CHAPEL,
    TOWN_HALL,
    FARM,
    LUMBER_CAMP,
    MINE,
    KITCHEN,
    BREWERY,
    BUILDERS_YARD,
    GUARD_POST;

    /**
     * Outdoor zones validate by sign + area rather than enclosed walls and roof.
     */
    public boolean isOutdoor() {
        return switch (this) {
            case FARM, LUMBER_CAMP, MINE, GUARD_POST -> true;
            default -> false;
        };
    }
}
