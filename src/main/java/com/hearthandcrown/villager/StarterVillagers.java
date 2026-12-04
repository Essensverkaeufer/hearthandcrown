package com.hearthandcrown.villager;

import com.hearthandcrown.api.event.VillageFoundedEvent;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.villager.profile.VillagerProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Founding a village brings {@link #COUNT} settlers with it (#60). */
public final class StarterVillagers {

    public static final int COUNT = 3;
    private static final int RADIUS = 3;

    private StarterVillagers() {
    }

    static void onVillageFounded(VillageFoundedEvent event) {
        spawn(event.getLevel(), event.getVillageId(), event.getCenter());
    }

    /** Spawns the settlers on safe ground within 3 blocks of {@code center}. Public for tests. */
    public static List<TownVillager> spawn(ServerLevel level, UUID villageId, BlockPos center) {
        List<TownVillager> settlers = new ArrayList<>();
        for (int i = 0; i < COUNT; i++) {
            TownVillager v = spawnOne(level, villageId, center, null);
            if (v == null) break;
            settlers.add(v);
        }
        return settlers;
    }

    /** One new villager of {@code villageId} near {@code center}; backs {@code IVillagerRegistry.spawnVillager}. */
    @Nullable
    public static TownVillager spawnOne(ServerLevel level, UUID villageId, BlockPos center, @Nullable ProfessionType job) {
        RandomSource random = level.getRandom();
        TownVillager villager = VillagerModule.TOWN_VILLAGER.get().create(level);
        if (villager == null) return null;
        BlockPos at = groundNear(level, center, random);
        villager.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, random.nextFloat() * 360f, 0f);
        VillagerProfile profile = VillagerModule.REGISTRY.createProfile(villager.getUUID(), random);
        profile.setVillageId(villageId);
        if (job != null) profile.setProfession(job);
        VillagerModule.REGISTRY.markDirty();
        if (!level.addFreshEntity(villager)) return null;
        return villager;
    }

    /** A free two-block spot on the surface near {@code center}, or just above it. */
    private static BlockPos groundNear(ServerLevel level, BlockPos center, RandomSource random) {
        for (int tries = 0; tries < 12; tries++) {
            BlockPos column = center.offset(random.nextInt(RADIUS * 2 + 1) - RADIUS, 0, random.nextInt(RADIUS * 2 + 1) - RADIUS);
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (Math.abs(top.getY() - center.getY()) <= 3 && level.isEmptyBlock(top) && level.isEmptyBlock(top.above())
                    && !level.getBlockState(top.below()).getFluidState().isSource()) {
                return top;
            }
        }
        return center.above();
    }
}
