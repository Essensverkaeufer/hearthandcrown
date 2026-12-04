package com.hearthandcrown.api.model;

import java.util.UUID;

/** One expedition of a village, for the ledger (#189). {@code arrival} is a game time. */
public record ExpeditionSummary(UUID partyId, String destination, int partySize, long arrival,
                                boolean recruitChance, boolean returned) {
}
