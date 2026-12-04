package com.hearthandcrown.api.model;

/**
 * Anno-inspired social tiers for village citizens.
 */
public enum CitizenTier {
    PEASANT(1, 0),
    ARTISAN(2, 5),
    BURGHER(3, 15),
    NOBLE(4, 35);

    private final int level;
    private final int baseDailyTax;

    CitizenTier(int level, int baseDailyTax) {
        this.level = level;
        this.baseDailyTax = baseDailyTax;
    }

    public int getLevel() {
        return level;
    }

    public int getBaseDailyTax() {
        return baseDailyTax;
    }

    public CitizenTier next() {
        return switch (this) {
            case PEASANT -> ARTISAN;
            case ARTISAN -> BURGHER;
            case BURGHER, NOBLE -> NOBLE;
        };
    }
}
