package com.hearthandcrown.api.model;

/**
 * Co-op membership role within a village.
 */
public enum VillageRole {
    NONE,
    MEMBER,
    OFFICER,
    OWNER;

    public boolean isAtLeast(VillageRole required) {
        return this.ordinal() >= required.ordinal();
    }
}
