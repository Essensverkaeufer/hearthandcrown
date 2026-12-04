package com.hearthandcrown.api.model;

import java.util.List;

/**
 * Aggregate need evaluation returned by the Economy service for a villager.
 */
public record NeedEvaluation(
        float overallHappiness,
        boolean eligibleForPromotion,
        List<NeedStatus> needs
) {
}
