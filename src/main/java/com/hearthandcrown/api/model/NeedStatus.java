package com.hearthandcrown.api.model;

/**
 * Represents a single citizen need (e.g., Food, Tavern, Shelter) and its fulfillment ratio.
 */
public record NeedStatus(
        String needId,
        float fulfillment,
        boolean critical
) {
    public boolean isSatisfied() {
        return fulfillment >= 0.8f;
    }
}
