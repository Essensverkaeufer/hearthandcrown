package com.hearthandcrown.api.model;

import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/** One trade route of a village, for the ledger (#189). {@code nextCaravan} is a game time. */
public record TradeRouteSummary(UUID routeId, String partnerName, ResourceLocation item, int amount,
                                boolean importing, int price, long nextCaravan) {
}
