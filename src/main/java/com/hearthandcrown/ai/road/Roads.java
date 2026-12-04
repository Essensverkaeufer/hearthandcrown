package com.hearthandcrown.ai.road;

import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Road tiers, defined by block tags so modpacks can add their own road blocks:
 * <ul>
 *   <li>{@code #hearthandcrown:roads/dirt} - dirt path, gravel (+15% speed)</li>
 *   <li>{@code #hearthandcrown:roads/cobble} - cobblestone family (+25%)</li>
 *   <li>{@code #hearthandcrown:roads/paved} - stone bricks, polished stone (+35%)</li>
 * </ul>
 */
public enum Roads {
    NONE(0.0),
    DIRT(0.15),
    COBBLE(0.25),
    PAVED(0.35);

    public static final TagKey<Block> DIRT_TAG = tag("roads/dirt");
    public static final TagKey<Block> COBBLE_TAG = tag("roads/cobble");
    public static final TagKey<Block> PAVED_TAG = tag("roads/paved");

    /**
     * Extra path cost per block walked off-road (off-road costs double). Vanilla's planner weights its
     * distance estimate by 1.5 (greedy), so the malus has to be large for roads to win; at 1.0 villagers
     * take a road detour about a third longer than the straight line (see RoadGameTests).
     */
    public static final float OFF_ROAD_MALUS = 1.0f;

    private final double speedBonus;

    Roads(double speedBonus) {
        this.speedBonus = speedBonus;
    }

    /** Fractional speed bonus, e.g. 0.35 for +35%. */
    public double speedBonus() {
        return speedBonus;
    }

    public static Roads of(BlockState state) {
        if (state.is(PAVED_TAG)) return PAVED;
        if (state.is(COBBLE_TAG)) return COBBLE;
        if (state.is(DIRT_TAG)) return DIRT;
        return NONE;
    }

    private static TagKey<Block> tag(String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, path));
    }
}
