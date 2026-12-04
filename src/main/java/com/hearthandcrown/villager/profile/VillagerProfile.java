package com.hearthandcrown.villager.profile;

import com.hearthandcrown.api.IVillagerProfile;
import com.hearthandcrown.api.model.CitizenTier;
import com.hearthandcrown.api.model.NeedStatus;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.model.Trait;
import com.hearthandcrown.villager.bond.FavorQuest;
import com.hearthandcrown.villager.bond.PlayerOrder;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Persistent identity, skills and mood of one TownVillager. Stored in {@link VillagerRoster}
 * (not on the entity) so other modules can read villagers whose chunks are unloaded.
 */
public final class VillagerProfile implements IVillagerProfile {

    public static final float BASE_HAPPINESS = 60f;
    public static final int MAX_SKILL = 100;

    /** A timed mood effect; {@code expiresAt <= 0} means it never expires. */
    public record MoodModifier(float delta, long expiresAt) {
    }

    private final UUID villagerId;
    @Nullable
    private UUID villageId;
    private String givenName;
    private String surname;
    private CitizenTier tier = CitizenTier.PEASANT;
    private ProfessionType profession = ProfessionType.UNEMPLOYED;
    private final List<Trait> traits = new ArrayList<>();
    private final Map<ProfessionType, Integer> skillLevels = new EnumMap<>(ProfessionType.class);
    private final Map<ProfessionType, Integer> skillXp = new EnumMap<>(ProfessionType.class);
    private final Map<ResourceLocation, MoodModifier> moodModifiers = new LinkedHashMap<>();
    private List<NeedStatus> unmetNeeds = List.of();
    private int skinVariant;
    private int hairVariant;
    private boolean away;
    private boolean alive = true;

    // --- relationships (#22) ---
    private final Map<UUID, Integer> affinity = new LinkedHashMap<>();
    @Nullable
    private UUID partner;
    private boolean married;
    private final List<UUID> parents = new ArrayList<>();
    private final List<UUID> children = new ArrayList<>();

    // --- player bond (#23) ---
    /** Per-player bond, plus the day number of the last chat and gift (once per day each). */
    public record PlayerBondEntry(int bond, long lastChatDay, long lastGiftDay) {
        public static final PlayerBondEntry NONE = new PlayerBondEntry(0, -1, -1);
    }

    private final Map<UUID, PlayerBondEntry> playerBonds = new LinkedHashMap<>();
    @Nullable
    private FavorQuest quest;
    /** The player this villager married (#113), if any. */
    @Nullable
    private UUID playerSpouse;
    private PlayerOrder order = PlayerOrder.NONE;
    @Nullable
    private UUID orderPlayer;
    @Nullable
    private BlockPos guardPos;

    public VillagerProfile(UUID villagerId, String givenName, String surname) {
        this.villagerId = villagerId;
        this.givenName = givenName;
        this.surname = surname;
    }

    // --- IVillagerProfile ------------------------------------------------------------------

    @Override
    public UUID getVillagerId() {
        return villagerId;
    }

    @Override
    public String getFullName() {
        return surname.isEmpty() ? givenName : givenName + " " + surname;
    }

    @Override
    public CitizenTier getTier() {
        return tier;
    }

    @Override
    public ProfessionType getProfession() {
        return profession;
    }

    @Override
    public int getSkillLevel(ProfessionType job) {
        return skillLevels.getOrDefault(job, 1);
    }

    @Override
    public float getHappiness() {
        float value = BASE_HAPPINESS;
        for (Trait trait : traits) {
            value += TraitInfo.baseMood(trait);
        }
        for (MoodModifier modifier : moodModifiers.values()) {
            value += modifier.delta();
        }
        return Math.max(0f, Math.min(100f, value));
    }

    @Override
    public List<Trait> getTraits() {
        return Collections.unmodifiableList(traits);
    }

    @Override
    public List<NeedStatus> getUnmetNeeds() {
        return unmetNeeds;
    }

    // --- Mutators (villager/ only) ---------------------------------------------------------

    @Nullable
    public UUID getVillageId() {
        return villageId;
    }

    public void setVillageId(@Nullable UUID villageId) {
        this.villageId = villageId;
    }

    public String getGivenName() {
        return givenName;
    }

    public String getSurname() {
        return surname;
    }

    public void setName(String givenName, String surname) {
        this.givenName = givenName;
        this.surname = surname;
    }

    public void setTier(CitizenTier tier) {
        this.tier = tier;
    }

    public void setProfession(ProfessionType profession) {
        this.profession = profession;
    }

    public void setTraits(List<Trait> newTraits) {
        traits.clear();
        traits.addAll(newTraits);
    }

    public void setSkillLevel(ProfessionType job, int level) {
        skillLevels.put(job, Math.max(1, Math.min(MAX_SKILL, level)));
    }

    public int getSkillXp(ProfessionType job) {
        return skillXp.getOrDefault(job, 0);
    }

    public void setSkillXp(ProfessionType job, int xp) {
        skillXp.put(job, Math.max(0, xp));
    }

    public void setUnmetNeeds(List<NeedStatus> needs) {
        this.unmetNeeds = List.copyOf(needs);
    }

    public void putMoodModifier(ResourceLocation source, MoodModifier modifier) {
        moodModifiers.put(source, modifier);
    }

    public void removeMoodModifier(ResourceLocation source) {
        moodModifiers.remove(source);
    }

    public Map<ResourceLocation, MoodModifier> getMoodModifiers() {
        return Collections.unmodifiableMap(moodModifiers);
    }

    /** Drops expired modifiers. Returns true if anything changed. */
    public boolean pruneMoodModifiers(long gameTime) {
        return moodModifiers.values().removeIf(m -> m.expiresAt() > 0 && m.expiresAt() <= gameTime);
    }

    public int getSkinVariant() {
        return skinVariant;
    }

    public void setSkinVariant(int skinVariant) {
        this.skinVariant = skinVariant;
    }

    public int getHairVariant() {
        return hairVariant;
    }

    public void setHairVariant(int hairVariant) {
        this.hairVariant = hairVariant;
    }

    public boolean isAway() {
        return away;
    }

    public void setAway(boolean away) {
        this.away = away;
    }

    public boolean isAlive() {
        return alive;
    }

    public void setAlive(boolean alive) {
        this.alive = alive;
    }

    // --- relationships (#22) ---------------------------------------------------------------

    public static final int MIN_AFFINITY = -100;
    public static final int MAX_AFFINITY = 100;

    public int getAffinity(UUID other) {
        return affinity.getOrDefault(other, 0);
    }

    public void setAffinity(UUID other, int value) {
        affinity.put(other, Math.max(MIN_AFFINITY, Math.min(MAX_AFFINITY, value)));
    }

    public Map<UUID, Integer> getAffinities() {
        return Collections.unmodifiableMap(affinity);
    }

    /** Courting partner or spouse, if any. */
    @Nullable
    public UUID getPartner() {
        return partner;
    }

    public boolean isMarried() {
        return married && partner != null;
    }

    public void setPartner(@Nullable UUID partner, boolean married) {
        this.partner = partner;
        this.married = partner != null && married;
    }

    public List<UUID> getParents() {
        return Collections.unmodifiableList(parents);
    }

    public void setParents(List<UUID> newParents) {
        parents.clear();
        parents.addAll(newParents);
    }

    public List<UUID> getChildren() {
        return Collections.unmodifiableList(children);
    }

    public void addChild(UUID child) {
        if (!children.contains(child)) children.add(child);
    }

    /** Spouse, parents and children. */
    public boolean isFamily(UUID other) {
        return (married && other.equals(partner)) || parents.contains(other) || children.contains(other);
    }

    // --- player bond (#23) -----------------------------------------------------------------

    public static final int MIN_BOND = -50;
    public static final int MAX_BOND = 100;

    public PlayerBondEntry getBondEntry(UUID player) {
        return playerBonds.getOrDefault(player, PlayerBondEntry.NONE);
    }

    public int getPlayerBond(UUID player) {
        return getBondEntry(player).bond();
    }

    public void setBondEntry(UUID player, PlayerBondEntry entry) {
        playerBonds.put(player, new PlayerBondEntry(Math.max(MIN_BOND, Math.min(MAX_BOND, entry.bond())),
                entry.lastChatDay(), entry.lastGiftDay()));
    }

    public Map<UUID, PlayerBondEntry> getPlayerBonds() {
        return Collections.unmodifiableMap(playerBonds);
    }

    @Nullable
    public UUID getPlayerSpouse() {
        return playerSpouse;
    }

    public void setPlayerSpouse(@Nullable UUID player) {
        this.playerSpouse = player;
    }

    @Nullable
    public FavorQuest getQuest() {
        return quest;
    }

    public void setQuest(@Nullable FavorQuest quest) {
        this.quest = quest;
    }

    public PlayerOrder getOrder() {
        return order;
    }

    @Nullable
    public UUID getOrderPlayer() {
        return orderPlayer;
    }

    @Nullable
    public BlockPos getGuardPos() {
        return guardPos;
    }

    public void setOrder(PlayerOrder order, @Nullable UUID player, @Nullable BlockPos guardPos) {
        this.order = order;
        this.orderPlayer = order == PlayerOrder.NONE ? null : player;
        this.guardPos = order == PlayerOrder.GUARD && guardPos != null ? guardPos.immutable() : null;
    }

    // --- NBT -------------------------------------------------------------------------------

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Id", villagerId);
        if (villageId != null) tag.putUUID("Village", villageId);
        tag.putString("Given", givenName);
        tag.putString("Surname", surname);
        tag.putString("Tier", tier.name());
        tag.putString("Profession", profession.name());
        ListTag traitList = new ListTag();
        traits.forEach(t -> traitList.add(StringTag.valueOf(t.name())));
        tag.put("Traits", traitList);
        CompoundTag skills = new CompoundTag();
        skillLevels.forEach((job, level) -> skills.putInt(job.name(), level));
        tag.put("Skills", skills);
        CompoundTag xp = new CompoundTag();
        skillXp.forEach((job, value) -> xp.putInt(job.name(), value));
        tag.put("SkillXp", xp);
        ListTag mods = new ListTag();
        moodModifiers.forEach((source, m) -> {
            CompoundTag mt = new CompoundTag();
            mt.putString("Source", source.toString());
            mt.putFloat("Delta", m.delta());
            mt.putLong("Expires", m.expiresAt());
            mods.add(mt);
        });
        tag.put("Mood", mods);
        tag.putInt("Skin", skinVariant);
        tag.putInt("Hair", hairVariant);
        tag.putBoolean("Away", away);
        tag.putBoolean("Alive", alive);
        ListTag rel = new ListTag();
        affinity.forEach((other, value) -> {
            CompoundTag rt = new CompoundTag();
            rt.putUUID("Id", other);
            rt.putInt("Affinity", value);
            rel.add(rt);
        });
        tag.put("Affinity", rel);
        if (partner != null) tag.putUUID("Partner", partner);
        tag.putBoolean("Married", married);
        tag.put("Parents", uuidList(parents));
        tag.put("Children", uuidList(children));
        ListTag bonds = new ListTag();
        playerBonds.forEach((player, e) -> {
            CompoundTag bt = new CompoundTag();
            bt.putUUID("Player", player);
            bt.putInt("Bond", e.bond());
            bt.putLong("Chat", e.lastChatDay());
            bt.putLong("Gift", e.lastGiftDay());
            bonds.add(bt);
        });
        tag.put("PlayerBonds", bonds);
        if (quest != null) tag.put("Quest", quest.save());
        if (playerSpouse != null) tag.putUUID("PlayerSpouse", playerSpouse);
        tag.putString("Order", order.name());
        if (orderPlayer != null) tag.putUUID("OrderPlayer", orderPlayer);
        if (guardPos != null) tag.putLong("GuardPos", guardPos.asLong());
        return tag;
    }

    public static VillagerProfile load(CompoundTag tag) {
        VillagerProfile p = new VillagerProfile(tag.getUUID("Id"), tag.getString("Given"), tag.getString("Surname"));
        if (tag.hasUUID("Village")) p.villageId = tag.getUUID("Village");
        p.tier = parseEnum(CitizenTier.class, tag.getString("Tier"), CitizenTier.PEASANT);
        p.profession = parseEnum(ProfessionType.class, tag.getString("Profession"), ProfessionType.UNEMPLOYED);
        for (Tag t : tag.getList("Traits", Tag.TAG_STRING)) {
            Trait trait = parseEnum(Trait.class, t.getAsString(), null);
            if (trait != null) p.traits.add(trait);
        }
        CompoundTag skills = tag.getCompound("Skills");
        for (String key : skills.getAllKeys()) {
            ProfessionType job = parseEnum(ProfessionType.class, key, null);
            if (job != null) p.skillLevels.put(job, skills.getInt(key));
        }
        CompoundTag xp = tag.getCompound("SkillXp");
        for (String key : xp.getAllKeys()) {
            ProfessionType job = parseEnum(ProfessionType.class, key, null);
            if (job != null) p.skillXp.put(job, xp.getInt(key));
        }
        for (Tag t : tag.getList("Mood", Tag.TAG_COMPOUND)) {
            CompoundTag mt = (CompoundTag) t;
            ResourceLocation source = ResourceLocation.tryParse(mt.getString("Source"));
            if (source != null) {
                p.moodModifiers.put(source, new MoodModifier(mt.getFloat("Delta"), mt.getLong("Expires")));
            }
        }
        p.skinVariant = tag.getInt("Skin");
        p.hairVariant = tag.getInt("Hair");
        p.away = tag.getBoolean("Away");
        p.alive = !tag.contains("Alive") || tag.getBoolean("Alive");
        for (Tag t : tag.getList("Affinity", Tag.TAG_COMPOUND)) {
            CompoundTag rt = (CompoundTag) t;
            if (rt.hasUUID("Id")) p.affinity.put(rt.getUUID("Id"), rt.getInt("Affinity"));
        }
        if (tag.hasUUID("Partner")) p.partner = tag.getUUID("Partner");
        p.married = tag.getBoolean("Married");
        readUuids(tag.getList("Parents", Tag.TAG_INT_ARRAY), p.parents);
        readUuids(tag.getList("Children", Tag.TAG_INT_ARRAY), p.children);
        for (Tag t : tag.getList("PlayerBonds", Tag.TAG_COMPOUND)) {
            CompoundTag bt = (CompoundTag) t;
            if (bt.hasUUID("Player")) {
                p.playerBonds.put(bt.getUUID("Player"),
                        new PlayerBondEntry(bt.getInt("Bond"), bt.getLong("Chat"), bt.getLong("Gift")));
            }
        }
        if (tag.contains("Quest", Tag.TAG_COMPOUND)) p.quest = FavorQuest.load(tag.getCompound("Quest"));
        if (tag.hasUUID("PlayerSpouse")) p.playerSpouse = tag.getUUID("PlayerSpouse");
        p.order = parseEnum(PlayerOrder.class, tag.getString("Order"), PlayerOrder.NONE);
        if (tag.hasUUID("OrderPlayer")) p.orderPlayer = tag.getUUID("OrderPlayer");
        if (tag.contains("GuardPos")) p.guardPos = BlockPos.of(tag.getLong("GuardPos"));
        if (p.order != PlayerOrder.NONE && p.orderPlayer == null) p.order = PlayerOrder.NONE;
        return p;
    }

    private static ListTag uuidList(List<UUID> ids) {
        ListTag list = new ListTag();
        ids.forEach(id -> list.add(NbtUtils.createUUID(id)));
        return list;
    }

    private static void readUuids(ListTag list, List<UUID> into) {
        for (Tag t : list) {
            into.add(NbtUtils.loadUUID(t));
        }
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> type, String name, @Nullable E fallback) {
        try {
            return Enum.valueOf(type, name);
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
