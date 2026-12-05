package com.hearthandcrown.compat.jade;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.IVillagerProfile;
import com.hearthandcrown.villager.Thought;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.bond.PlayerBond;
import com.hearthandcrown.villager.profile.VillagerProfile;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Jade-independent helper for building server-synced villager NBT data and client tooltip lines (#229).
 * Keeps optional Jade classes isolated to {@link HearthJadePlugin}.
 */
public final class JadeVillagerData {

    private JadeVillagerData() {
    }

    public static void appendServerData(CompoundTag data, Entity entity, @Nullable Player viewer) {
        Optional<IVillagerProfile> profileOpt =
                HearthServices.villagerRegistryOrStub().getProfile(entity.getUUID());
        if (profileOpt.isEmpty()) {
            return;
        }
        IVillagerProfile profile = profileOpt.get();
        data.putString("FullName", profile.getFullName());
        data.putString("Profession", profile.getProfession().name());
        data.putString("Tier", profile.getTier().name());
        data.putInt("SkillLevel", profile.getSkillLevel(profile.getProfession()));
        data.putFloat("Happiness", profile.getHappiness());

        if (entity instanceof TownVillager tv) {
            Thought thought = tv.getThought();
            if (thought != null && thought != Thought.NONE) {
                data.putString("Thought", thought.textureName());
            }
        }

        if (HearthServices.worldSimOrStub().isSick(entity.getUUID())) {
            data.putBoolean("Sick", true);
        }

        if (profile instanceof VillagerProfile vp) {
            if (vp.getPlayerSpouse() != null) {
                data.putString("Spouse", resolvePlayerName(entity, vp.getPlayerSpouse()));
            } else if (vp.isMarried() && vp.getPartner() != null) {
                UUID partnerId = vp.getPartner();
                String spouseName = HearthServices.villagerRegistryOrStub()
                        .getProfile(partnerId)
                        .map(IVillagerProfile::getFullName)
                        .orElseGet(() -> resolvePlayerName(entity, partnerId));
                data.putString("Spouse", spouseName);
            }
            int childCount = vp.getChildren().size();
            if (childCount > 0) {
                data.putInt("ChildrenCount", childCount);
            }
        }

        if (viewer != null) {
            int bond = HearthServices.villagerRegistryOrStub()
                    .getPlayerBond(entity.getUUID(), viewer.getUUID());
            data.putInt("PlayerBond", bond);
            data.putString("BondTier", formatEnumName(PlayerBond.Tier.of(bond).name()));
        }

        if (entity.level() instanceof ServerLevel serverLevel) {
            HearthServices.villagesOrStub()
                    .getNearestVillage(serverLevel, entity.blockPosition(), 256)
                    .ifPresent(v -> data.putString("VillageName", v.name()));
        }
    }

    public static List<Component> buildTooltipLines(CompoundTag data) {
        if (!data.contains("FullName")) {
            return List.of();
        }
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(data.getString("FullName") + " [" + data.getString("Tier") + "]"));
        lines.add(Component.literal("Job: " + data.getString("Profession")
                + " (Lv." + data.getInt("SkillLevel") + ")"));

        int mood = Math.round(data.getFloat("Happiness"));
        ChatFormatting moodColor = mood >= 70 ? ChatFormatting.GREEN
                : (mood >= 40 ? ChatFormatting.YELLOW : ChatFormatting.RED);
        lines.add(Component.literal("Mood: " + mood + "%").withStyle(moodColor));

        if (data.getBoolean("Sick")) {
            lines.add(Component.literal("Status: SICK").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        }

        if (data.contains("Thought")) {
            lines.add(Component.literal("Thought: " + formatEnumName(data.getString("Thought")))
                    .withStyle(ChatFormatting.AQUA));
        }

        boolean hasSpouse = data.contains("Spouse") && !data.getString("Spouse").isEmpty();
        int children = data.getInt("ChildrenCount");
        if (hasSpouse || children > 0) {
            List<String> parts = new ArrayList<>();
            if (hasSpouse) {
                parts.add("Spouse: " + data.getString("Spouse"));
            }
            if (children > 0) {
                parts.add(children == 1 ? "1 child" : children + " children");
            }
            lines.add(Component.literal("Family: " + String.join(", ", parts))
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }

        if (data.contains("BondTier")) {
            lines.add(Component.literal("Bond: " + data.getString("BondTier")
                    + " (" + data.getInt("PlayerBond") + ")")
                    .withStyle(ChatFormatting.GOLD));
        }

        if (data.contains("VillageName")) {
            lines.add(Component.literal("Village: " + data.getString("VillageName"))
                    .withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    private static String resolvePlayerName(Entity entity, UUID playerId) {
        if (entity.level() instanceof ServerLevel sl && sl.getServer() != null) {
            ServerPlayer sp = sl.getServer().getPlayerList().getPlayer(playerId);
            if (sp != null) {
                return sp.getName().getString();
            }
        }
        return "Player";
    }

    private static String formatEnumName(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String[] words = raw.toLowerCase(Locale.ROOT).split("_");
        StringBuilder sb = new StringBuilder();
        for (String w : words) {
            if (w.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return sb.toString();
    }
}
