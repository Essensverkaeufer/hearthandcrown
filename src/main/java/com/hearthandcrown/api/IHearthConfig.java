package com.hearthandcrown.api;

/**
 * Server-side gameplay configuration values exposed safely to all modules.
 */
public interface IHearthConfig {

    int defaultVillageRadius();

    int maxVillagesPerPlayer();

    int starterVillagerCount();

    boolean disastersEnabled();

    boolean raidsEnabled();
}
