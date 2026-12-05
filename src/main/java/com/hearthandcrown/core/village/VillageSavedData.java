package com.hearthandcrown.core.village;

import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.api.model.VillageRole;
import com.hearthandcrown.core.SavedDataMigration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * World-persisted storage for all Hearth & Crown villages and co-op charters.
 */
public class VillageSavedData extends SavedData {
    private static final String DATA_NAME = "hearthandcrown_villages";

    public static final int DEFAULT_RADIUS = 128;
    public static final int DATA_VERSION = 1;
    public static final long JOIN_REQUEST_TTL_TICKS = 24000L;
    public static final int HISTORY_MAX_DAYS = 30;

    public record JoinRequest(UUID playerId, String playerName, long expiresAtTick) {
    }

    public record DailyHistoryEntry(long day, int population, int avgMood, int treasury) {
    }

    private final Map<UUID, MutableVillage> villages = new HashMap<>();

    public static VillageSavedData get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(
                new Factory<>(VillageSavedData::new, VillageSavedData::load),
                DATA_NAME
        );
    }

    public VillageData createVillage(String name, BlockPos centerPos, UUID founderId) {
        UUID id = UUID.randomUUID();
        Set<UUID> members = new HashSet<>();
        members.add(founderId);
        MutableVillage village = new MutableVillage(id, founderId, name, centerPos.immutable(), DEFAULT_RADIUS, members, 0, 0);
        villages.put(id, village);
        setDirty();
        return village.toSnapshot();
    }

    public boolean isOwner(UUID villageId, UUID playerId) {
        MutableVillage v = villages.get(villageId);
        return v != null && playerId.equals(v.ownerId);
    }

    public VillageRole getRole(UUID villageId, UUID playerId) {
        MutableVillage v = villages.get(villageId);
        if (v == null || playerId == null) {
            return VillageRole.NONE;
        }
        if (playerId.equals(v.ownerId)) {
            return VillageRole.OWNER;
        }
        if (v.memberPlayerIds.contains(playerId)) {
            return v.officerPlayerIds.contains(playerId) ? VillageRole.OFFICER : VillageRole.MEMBER;
        }
        return VillageRole.NONE;
    }

    public boolean setOfficer(UUID villageId, UUID actorId, UUID targetId, boolean promote) {
        MutableVillage v = villages.get(villageId);
        if (v == null || actorId == null || targetId == null || !actorId.equals(v.ownerId)) {
            return false;
        }
        if (targetId.equals(v.ownerId) || !v.memberPlayerIds.contains(targetId)) {
            return false;
        }
        boolean changed = promote ? v.officerPlayerIds.add(targetId) : v.officerPlayerIds.remove(targetId);
        if (changed) {
            setDirty();
        }
        return changed;
    }

    public boolean canInvite(UUID villageId, UUID playerId) {
        return getRole(villageId, playerId).isAtLeast(VillageRole.OFFICER);
    }

    public boolean canAcceptJoinRequests(UUID villageId, UUID playerId) {
        return getRole(villageId, playerId).isAtLeast(VillageRole.OFFICER);
    }

    public boolean canPlaceBlueprints(UUID villageId, UUID playerId) {
        return getRole(villageId, playerId).isAtLeast(VillageRole.OFFICER);
    }

    public boolean canSpendTreasury(UUID villageId, UUID playerId) {
        return getRole(villageId, playerId).isAtLeast(VillageRole.OFFICER);
    }

    public boolean canDepositTreasury(UUID villageId, UUID playerId) {
        return getRole(villageId, playerId).isAtLeast(VillageRole.MEMBER);
    }

    public boolean renameVillage(UUID villageId, String newName) {
        if (newName == null || newName.isBlank()) {
            return false;
        }
        MutableVillage v = villages.get(villageId);
        if (v == null) {
            return false;
        }
        v.name = newName.trim().substring(0, Math.min(48, newName.trim().length()));
        setDirty();
        return true;
    }

    public int withdrawEmeralds(UUID villageId, int requested) {
        if (requested <= 0) {
            return 0;
        }
        MutableVillage v = villages.get(villageId);
        if (v == null || v.treasuryEmeralds <= 0) {
            return 0;
        }
        int taken = Math.min(requested, v.treasuryEmeralds);
        v.treasuryEmeralds -= taken;
        setDirty();
        return taken;
    }

    public boolean removeMember(UUID villageId, UUID playerId) {
        MutableVillage v = villages.get(villageId);
        if (v == null || playerId.equals(v.ownerId)) {
            return false;
        }
        if (v.memberPlayerIds.remove(playerId)) {
            v.officerPlayerIds.remove(playerId);
            setDirty();
            return true;
        }
        return false;
    }

    public int getRadius(UUID villageId) {
        MutableVillage v = villages.get(villageId);
        return v == null ? DEFAULT_RADIUS : v.radius;
    }

    public void setRadius(UUID villageId, int radius) {
        MutableVillage v = villages.get(villageId);
        if (v != null && v.radius != radius) {
            v.radius = Math.max(32, radius);
            setDirty();
        }
    }

    /**
     * Spends {@code cost} treasury emeralds to expand the village radius by {@code step} up to {@code maxRadius}.
     */
    public boolean tryExpandRadius(UUID villageId, int step, int maxRadius, int cost) {
        if (step <= 0 || cost < 0) {
            return false;
        }
        MutableVillage v = villages.get(villageId);
        if (v == null || v.radius >= maxRadius || v.treasuryEmeralds < cost) {
            return false;
        }
        v.treasuryEmeralds -= cost;
        v.radius = Math.min(maxRadius, v.radius + step);
        setDirty();
        return true;
    }

    public boolean depositEmeralds(UUID villageId, int amount) {
        if (amount <= 0) {
            return false;
        }
        MutableVillage v = villages.get(villageId);
        if (v == null) {
            return false;
        }
        v.treasuryEmeralds += amount;
        setDirty();
        return true;
    }

    public Optional<VillageData> getVillage(UUID villageId) {
        MutableVillage v = villages.get(villageId);
        return v == null ? Optional.empty() : Optional.of(v.toSnapshot());
    }

    public Optional<VillageData> findNearest(BlockPos pos, int maxRadiusBlocks) {
        double maxDistSq = (double) maxRadiusBlocks * maxRadiusBlocks;
        MutableVillage best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (MutableVillage v : villages.values()) {
            double d = v.centerPos.distSqr(pos);
            if (d <= maxDistSq && d < bestDistSq) {
                best = v;
                bestDistSq = d;
            }
        }
        return best == null ? Optional.empty() : Optional.of(best.toSnapshot());
    }

    public boolean addMember(UUID villageId, UUID playerId) {
        MutableVillage v = villages.get(villageId);
        if (v == null) {
            return false;
        }
        if (v.memberPlayerIds.add(playerId)) {
            v.pendingRequests.remove(playerId);
            setDirty();
            return true;
        }
        return false;
    }

    public boolean requestJoin(UUID villageId, UUID playerId, String playerName, long currentTick) {
        MutableVillage v = villages.get(villageId);
        if (v == null || v.memberPlayerIds.contains(playerId)) {
            return false;
        }
        pruneExpiredRequests(v, currentTick);
        if (v.pendingRequests.containsKey(playerId)) {
            return false;
        }
        String safeName = (playerName == null || playerName.isBlank()) ? playerId.toString().substring(0, 8) : playerName;
        v.pendingRequests.put(playerId, new JoinRequest(playerId, safeName, currentTick + JOIN_REQUEST_TTL_TICKS));
        setDirty();
        return true;
    }

    public List<JoinRequest> getPendingRequests(UUID villageId, long currentTick) {
        MutableVillage v = villages.get(villageId);
        if (v == null) {
            return List.of();
        }
        if (pruneExpiredRequests(v, currentTick)) {
            setDirty();
        }
        return List.copyOf(v.pendingRequests.values());
    }

    public boolean acceptJoinRequest(UUID villageId, UUID playerId, long currentTick) {
        MutableVillage v = villages.get(villageId);
        if (v == null) {
            return false;
        }
        pruneExpiredRequests(v, currentTick);
        if (v.pendingRequests.remove(playerId) == null) {
            return false;
        }
        v.memberPlayerIds.add(playerId);
        setDirty();
        return true;
    }

    public boolean denyJoinRequest(UUID villageId, UUID playerId) {
        MutableVillage v = villages.get(villageId);
        if (v == null || v.pendingRequests.remove(playerId) == null) {
            return false;
        }
        setDirty();
        return true;
    }

    private static boolean pruneExpiredRequests(MutableVillage v, long currentTick) {
        return v.pendingRequests.entrySet().removeIf(e -> e.getValue().expiresAtTick() <= currentTick);
    }

    public Optional<UUID> getOwnerId(UUID villageId) {
        MutableVillage v = villages.get(villageId);
        return v == null ? Optional.empty() : Optional.ofNullable(v.ownerId);
    }

    public void setBanner(UUID villageId, ItemStack banner) {
        MutableVillage v = villages.get(villageId);
        if (v == null) {
            return;
        }
        v.banner = (banner == null || banner.isEmpty()) ? ItemStack.EMPTY : banner.copyWithCount(1);
        setDirty();
    }

    public ItemStack getBanner(UUID villageId) {
        MutableVillage v = villages.get(villageId);
        return (v == null || v.banner.isEmpty()) ? ItemStack.EMPTY : v.banner.copy();
    }

    public long getLastHistoryDay(UUID villageId) {
        MutableVillage v = villages.get(villageId);
        return (v == null || v.history.isEmpty()) ? -1L : v.history.getLast().day();
    }

    public void recordDailySnapshot(UUID villageId, long day, int population, int avgMood, int treasury) {
        MutableVillage v = villages.get(villageId);
        if (v == null) {
            return;
        }
        DailyHistoryEntry entry = new DailyHistoryEntry(day, population, avgMood, treasury);
        if (!v.history.isEmpty() && v.history.getLast().day() == day) {
            v.history.set(v.history.size() - 1, entry);
        } else {
            v.history.add(entry);
            while (v.history.size() > HISTORY_MAX_DAYS) {
                v.history.removeFirst();
            }
        }
        setDirty();
    }

    public List<DailyHistoryEntry> getHistory(UUID villageId) {
        MutableVillage v = villages.get(villageId);
        return v == null ? List.of() : List.copyOf(v.history);
    }

    public Collection<VillageData> allVillages() {
        return villages.values().stream().map(MutableVillage::toSnapshot).toList();
    }

    public Optional<VillageData> findContaining(BlockPos pos) {
        MutableVillage best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (MutableVillage v : villages.values()) {
            double dx = pos.getX() - v.centerPos.getX();
            double dz = pos.getZ() - v.centerPos.getZ();
            double distSq = dx * dx + dz * dz;
            double maxSq = (double) v.radius * v.radius;
            if (distSq <= maxSq && distSq < bestDistSq) {
                bestDistSq = distSq;
                best = v;
            }
        }
        return best == null ? Optional.empty() : Optional.of(best.toSnapshot());
    }

    public boolean isVisitorAccessAllowed(UUID villageId) {
        MutableVillage v = villages.get(villageId);
        return v != null && v.allowVisitorAccess;
    }

    public boolean setVisitorAccessAllowed(UUID villageId, UUID actorId, boolean allowed) {
        MutableVillage v = villages.get(villageId);
        if (v == null || !canSpendTreasury(villageId, actorId)) {
            return false;
        }
        if (v.allowVisitorAccess != allowed) {
            v.allowVisitorAccess = allowed;
            setDirty();
        }
        return true;
    }

    public void addPrestige(UUID villageId, int delta) {
        MutableVillage v = villages.get(villageId);
        if (v != null && delta != 0) {
            v.prestige = Math.max(0, v.prestige + delta);
            setDirty();
        }
    }

    /**
     * Atomically awards treasury emeralds and prestige delta to a village (for contracts/milestones).
     */
    public boolean grantReward(UUID villageId, int emeralds, int prestigeDelta) {
        MutableVillage v = villages.get(villageId);
        if (v == null) {
            return false;
        }
        boolean changed = false;
        if (emeralds > 0) {
            v.treasuryEmeralds += emeralds;
            changed = true;
        }
        if (prestigeDelta != 0) {
            v.prestige = Math.max(0, v.prestige + prestigeDelta);
            changed = true;
        }
        if (changed) {
            setDirty();
        }
        return true;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        SavedDataMigration.writeVersion(tag, DATA_VERSION);
        ListTag list = new ListTag();
        for (MutableVillage v : villages.values()) {
            CompoundTag vt = new CompoundTag();
            vt.putUUID("Id", v.villageId);
            if (v.ownerId != null) {
                vt.putUUID("OwnerId", v.ownerId);
            }
            vt.putString("Name", v.name);
            vt.put("Center", NbtUtils.writeBlockPos(v.centerPos));
            vt.putInt("Radius", v.radius);
            vt.putInt("Treasury", v.treasuryEmeralds);
            vt.putInt("Prestige", v.prestige);
            vt.putBoolean("AllowVisitors", v.allowVisitorAccess);

            ListTag membersTag = new ListTag();
            for (UUID member : v.memberPlayerIds) {
                membersTag.add(StringTag.valueOf(member.toString()));
            }
            vt.put("Members", membersTag);

            ListTag officersTag = new ListTag();
            for (UUID officer : v.officerPlayerIds) {
                officersTag.add(StringTag.valueOf(officer.toString()));
            }
            vt.put("Officers", officersTag);

            ListTag reqsTag = new ListTag();
            for (JoinRequest req : v.pendingRequests.values()) {
                CompoundTag rt = new CompoundTag();
                rt.putUUID("PlayerId", req.playerId());
                rt.putString("Name", req.playerName());
                rt.putLong("ExpiresAt", req.expiresAtTick());
                reqsTag.add(rt);
            }
            vt.put("JoinRequests", reqsTag);

            if (!v.banner.isEmpty()) {
                vt.put("Banner", v.banner.save(registries));
            }

            ListTag historyTag = new ListTag();
            for (DailyHistoryEntry h : v.history) {
                CompoundTag ht = new CompoundTag();
                ht.putLong("Day", h.day());
                ht.putInt("Pop", h.population());
                ht.putInt("Mood", h.avgMood());
                ht.putInt("Treasury", h.treasury());
                historyTag.add(ht);
            }
            vt.put("History", historyTag);

            list.add(vt);
        }
        tag.put("Villages", list);
        return tag;
    }

    private static void migrateV0ToV1(CompoundTag tag) {
        ListTag list = tag.getList("Villages", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag vt = list.getCompound(i);
            if (!vt.contains("Radius")) {
                vt.putInt("Radius", DEFAULT_RADIUS);
            }
        }
    }

    private static VillageSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        SavedDataMigration.migrate(tag, DATA_VERSION, Map.of(0, VillageSavedData::migrateV0ToV1));
        VillageSavedData data = new VillageSavedData();
        ListTag list = tag.getList("Villages", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag vt = list.getCompound(i);
            UUID id = vt.getUUID("Id");
            String name = vt.getString("Name");
            BlockPos center = NbtUtils.readBlockPos(vt, "Center").orElse(BlockPos.ZERO);
            int radius = vt.contains("Radius") ? vt.getInt("Radius") : DEFAULT_RADIUS;
            int treasury = vt.getInt("Treasury");
            int prestige = vt.getInt("Prestige");

            Set<UUID> members = new HashSet<>();
            ListTag membersTag = vt.getList("Members", Tag.TAG_STRING);
            for (int j = 0; j < membersTag.size(); j++) {
                members.add(UUID.fromString(membersTag.getString(j)));
            }
            UUID ownerId = vt.hasUUID("OwnerId") ? vt.getUUID("OwnerId")
                    : members.stream().findFirst().orElse(null);
            MutableVillage mv = new MutableVillage(id, ownerId, name, center, radius, members, treasury, prestige);
            mv.allowVisitorAccess = vt.getBoolean("AllowVisitors");
            ListTag officersTag = vt.getList("Officers", Tag.TAG_STRING);
            for (int j = 0; j < officersTag.size(); j++) {
                UUID officerId = UUID.fromString(officersTag.getString(j));
                if (members.contains(officerId) && !officerId.equals(ownerId)) {
                    mv.officerPlayerIds.add(officerId);
                }
            }
            ListTag reqsTag = vt.getList("JoinRequests", Tag.TAG_COMPOUND);
            for (int j = 0; j < reqsTag.size(); j++) {
                CompoundTag rt = reqsTag.getCompound(j);
                UUID pid = rt.getUUID("PlayerId");
                mv.pendingRequests.put(pid, new JoinRequest(pid, rt.getString("Name"), rt.getLong("ExpiresAt")));
            }
            if (vt.contains("Banner", Tag.TAG_COMPOUND)) {
                mv.banner = ItemStack.parse(registries, vt.getCompound("Banner")).orElse(ItemStack.EMPTY);
            }
            ListTag historyTag = vt.getList("History", Tag.TAG_COMPOUND);
            for (int j = 0; j < historyTag.size(); j++) {
                CompoundTag ht = historyTag.getCompound(j);
                mv.history.add(new DailyHistoryEntry(
                        ht.getLong("Day"), ht.getInt("Pop"), ht.getInt("Mood"), ht.getInt("Treasury")));
            }
            data.villages.put(id, mv);
        }
        return data;
    }

    public static VillageSavedData fromNbt(CompoundTag tag, HolderLookup.Provider registries) {
        return load(tag, registries);
    }

    private static final class MutableVillage {
        final UUID villageId;
        UUID ownerId;
        String name;
        BlockPos centerPos;
        int radius;
        final Set<UUID> memberPlayerIds;
        final Set<UUID> officerPlayerIds = new HashSet<>();
        final Map<UUID, JoinRequest> pendingRequests = new LinkedHashMap<>();
        final List<DailyHistoryEntry> history = new ArrayList<>();
        ItemStack banner = ItemStack.EMPTY;
        boolean allowVisitorAccess = false;
        int treasuryEmeralds;
        int prestige;

        MutableVillage(UUID villageId, UUID ownerId, String name, BlockPos centerPos, int radius,
                       Set<UUID> memberPlayerIds, int treasuryEmeralds, int prestige) {
            this.villageId = villageId;
            this.ownerId = ownerId;
            this.name = name;
            this.centerPos = centerPos;
            this.radius = radius;
            this.memberPlayerIds = memberPlayerIds;
            this.treasuryEmeralds = treasuryEmeralds;
            this.prestige = prestige;
        }

        VillageData toSnapshot() {
            return new VillageData(villageId, name, centerPos, Set.copyOf(memberPlayerIds), treasuryEmeralds, prestige);
        }
    }
}
