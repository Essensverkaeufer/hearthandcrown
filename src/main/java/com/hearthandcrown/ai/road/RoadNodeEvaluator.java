package com.hearthandcrown.ai.road;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

/**
 * Walk evaluator that adds {@link Roads#OFF_ROAD_MALUS} to every node not on a road,
 * so A* prefers roads. Each node is adjusted once per pathfind.
 */
public class RoadNodeEvaluator extends WalkNodeEvaluator {

    private final IntSet adjusted = new IntOpenHashSet();
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

    @Override
    public void prepare(PathNavigationRegion level, Mob mob) {
        super.prepare(level, mob);
        adjusted.clear();
    }

    @Override
    public void done() {
        super.done();
        adjusted.clear();
    }

    @Override
    public int getNeighbors(Node[] outputArray, Node node) {
        int count = super.getNeighbors(outputArray, node);
        for (int i = 0; i < count; i++) {
            Node n = outputArray[i];
            if (adjusted.add(n.hashCode()) && !isRoad(n)) {
                n.costMalus += Roads.OFF_ROAD_MALUS;
            }
        }
        return count;
    }

    private boolean isRoad(Node node) {
        // Bottom slabs and dirt paths are walked "in" the node's own block; full blocks are the one below.
        cursor.set(node.x, node.y, node.z);
        if (Roads.of(currentContext.getBlockState(cursor)) != Roads.NONE) return true;
        cursor.move(0, -1, 0);
        return Roads.of(currentContext.getBlockState(cursor)) != Roads.NONE;
    }
}
