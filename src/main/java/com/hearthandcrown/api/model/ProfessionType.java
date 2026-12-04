package com.hearthandcrown.api.model;

import java.util.Optional;

/**
 * Professions available to TownVillagers, inspired by TekTopia and Anno.
 */
public enum ProfessionType {
    UNEMPLOYED,
    BUILDER,
    HAULER,
    FARMER,
    LUMBERJACK,
    MINER,
    MILLER,
    BAKER,
    BLACKSMITH,
    CHEF,
    BREWER,
    APOTHECARY,
    MERCHANT,
    GUARD,
    ARCHER,
    KNIGHT,
    NOBLE_STEWARD;

    /**
     * Single source of truth mapping each profession to its primary workplace {@link RoomType}.
     */
    public Optional<RoomType> workplace() {
        return switch (this) {
            case UNEMPLOYED -> Optional.empty();
            case BUILDER -> Optional.of(RoomType.BUILDERS_YARD);
            case HAULER -> Optional.of(RoomType.WAREHOUSE);
            case FARMER -> Optional.of(RoomType.FARM);
            case LUMBERJACK -> Optional.of(RoomType.LUMBER_CAMP);
            case MINER -> Optional.of(RoomType.MINE);
            case MILLER -> Optional.of(RoomType.MILL);
            case BAKER -> Optional.of(RoomType.BAKERY);
            case BLACKSMITH -> Optional.of(RoomType.SMITHY);
            case CHEF -> Optional.of(RoomType.KITCHEN);
            case BREWER -> Optional.of(RoomType.BREWERY);
            case APOTHECARY -> Optional.of(RoomType.APOTHECARY);
            case MERCHANT -> Optional.of(RoomType.MARKET);
            case GUARD, ARCHER -> Optional.of(RoomType.GUARD_POST);
            case KNIGHT -> Optional.of(RoomType.BARRACKS);
            case NOBLE_STEWARD -> Optional.of(RoomType.TOWN_HALL);
        };
    }
}
