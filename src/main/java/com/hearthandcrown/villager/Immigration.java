package com.hearthandcrown.villager;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.IVillagerProfile;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Newcomers move into happy villages with free beds (#110): one at most every 2 days (every day
 * when the village is very happy), arriving at the village edge.
 */
public final class Immigration {

    public static final float MIN_MOOD = 60f;
    public static final float GREAT_MOOD = 80f;
    private static final List<RoomType> HOMES = List.of(RoomType.HOUSE_TIER_1, RoomType.HOUSE_TIER_2,
            RoomType.HOUSE_TIER_3, RoomType.MANOR);

    private Immigration() {
    }

    /** Called once per in-game day from the registry tick. */
    static void dailyCheck(ServerLevel level, long day) {
        for (VillageData village : List.copyOf(VillageSavedData.get(level).allVillages())) {
            tryArrive(level, village, day);
        }
    }

    /** Pure rule, public for tests. */
    public static boolean shouldArrive(int freeBeds, float averageMood, long daysSinceLast) {
        if (freeBeds <= 0 || averageMood < MIN_MOOD) return false;
        return daysSinceLast >= (averageMood >= GREAT_MOOD ? 1 : 2);
    }

    /** One village's daily check. Returns the newcomer, or null. */
    @Nullable
    public static UUID tryArrive(ServerLevel level, VillageData village, long day) {
        List<IVillagerProfile> people = HearthServices.villagerRegistryOrStub().getVillagers(village.villageId());
        if (people.isEmpty()) return null; // a village needs at least one founder to attract anyone
        float mood = (float) people.stream().mapToDouble(IVillagerProfile::getHappiness).average().orElse(0);
        int beds = 0;
        for (RoomType type : HOMES) {
            for (var room : HearthServices.buildingsOrStub().getRooms(village.villageId(), type)) {
                if (room.valid()) beds += room.capacity();
            }
        }
        Ledger ledger = Ledger.get(level);
        long last = ledger.lastArrival.getOrDefault(village.villageId(), day - 365);
        if (!shouldArrive(beds - people.size(), mood, day - last)) return null;

        BlockPos edge = edgeSpot(level, village, level.getRandom());
        if (edge == null) return null; // village not loaded; try again tomorrow
        var id = HearthServices.villagerRegistryOrStub().spawnVillager(level, village.villageId(), edge, null);
        if (id.isEmpty()) return null;
        ledger.lastArrival.merge(village.villageId(), day, Math::max);
        ledger.setDirty();
        String name = VillagerModule.REGISTRY.profile(id.get()).map(p -> p.getFullName()).orElse("A traveller");
        Component msg = Component.translatable("message.hearthandcrown.immigrant", name, village.name());
        level.players().stream().filter(p -> village.memberPlayerIds().contains(p.getUUID()))
                .forEach(p -> p.displayClientMessage(msg, false));
        return id.get();
    }

    /** A loaded surface spot near the village edge (70 % of the radius out). */
    @Nullable
    private static BlockPos edgeSpot(ServerLevel level, VillageData village, RandomSource random) {
        int radius = Math.max(8, (int) (VillageSavedData.get(level).getRadius(village.villageId()) * 0.7));
        BlockPos center = village.centerPos();
        for (int tries = 0; tries < 8; tries++) {
            double angle = random.nextDouble() * Math.PI * 2;
            BlockPos column = center.offset((int) (Math.cos(angle) * radius), 0, (int) (Math.sin(angle) * radius));
            if (!level.hasChunkAt(column)) continue;
            return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
        }
        return level.hasChunkAt(center) ? center.above() : null;
    }

    /** Day of each village's last newcomer. */
    static final class Ledger extends SavedData {
        final Map<UUID, Long> lastArrival = new HashMap<>();

        static Ledger get(ServerLevel level) {
            return level.getServer().overworld().getDataStorage().computeIfAbsent(
                    new Factory<>(Ledger::new, Ledger::load), "hearthandcrown_immigration");
        }

        @Override
        public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
            CompoundTag all = new CompoundTag();
            lastArrival.forEach((id, day) -> all.putLong(id.toString(), day));
            root.put("LastArrival", all);
            return root;
        }

        private static Ledger load(CompoundTag root, HolderLookup.Provider registries) {
            Ledger l = new Ledger();
            CompoundTag all = root.getCompound("LastArrival");
            for (String k : all.getAllKeys()) {
                try {
                    l.lastArrival.put(UUID.fromString(k), all.getLong(k));
                } catch (IllegalArgumentException ignored) {
                    // skip
                }
            }
            return l;
        }
    }
}
