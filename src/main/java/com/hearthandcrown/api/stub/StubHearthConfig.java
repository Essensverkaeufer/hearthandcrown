package com.hearthandcrown.api.stub;

import com.hearthandcrown.api.IHearthConfig;

/**
 * Safe default configuration returned before {@code ModConfig} is loaded.
 */
public class StubHearthConfig implements IHearthConfig {

    @Override
    public int defaultVillageRadius() {
        return 128;
    }

    @Override
    public int maxVillagesPerPlayer() {
        return 3;
    }

    @Override
    public int starterVillagerCount() {
        return 3;
    }

    @Override
    public boolean disastersEnabled() {
        return true;
    }

    @Override
    public boolean raidsEnabled() {
        return true;
    }
}
