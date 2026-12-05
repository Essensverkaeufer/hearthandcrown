package com.hearthandcrown.core;

import com.hearthandcrown.api.IHearthConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Server and client configuration specs for Hearth & Crown.
 */
public final class HearthConfig implements IHearthConfig {
    public static final ModConfigSpec SERVER_SPEC;
    public static final Server SERVER;

    public static final ModConfigSpec CLIENT_SPEC;
    public static final Client CLIENT;

    static {
        ModConfigSpec.Builder sb = new ModConfigSpec.Builder();
        SERVER = new Server(sb);
        SERVER_SPEC = sb.build();

        ModConfigSpec.Builder cb = new ModConfigSpec.Builder();
        CLIENT = new Client(cb);
        CLIENT_SPEC = cb.build();
    }

    @Override
    public int defaultVillageRadius() {
        return SERVER_SPEC.isLoaded() ? SERVER.defaultVillageRadius.get() : 128;
    }

    @Override
    public int maxVillagesPerPlayer() {
        return SERVER_SPEC.isLoaded() ? SERVER.maxVillagesPerPlayer.get() : 3;
    }

    @Override
    public int starterVillagerCount() {
        return SERVER_SPEC.isLoaded() ? SERVER.starterVillagerCount.get() : 3;
    }

    @Override
    public boolean disastersEnabled() {
        return !SERVER_SPEC.isLoaded() || SERVER.disastersEnabled.get();
    }

    @Override
    public boolean raidsEnabled() {
        return !SERVER_SPEC.isLoaded() || SERVER.raidsEnabled.get();
    }

    public static int radiusUpgradeStep() {
        return SERVER_SPEC.isLoaded() ? SERVER.radiusUpgradeStep.get() : 32;
    }

    public static int maxVillageRadius() {
        return SERVER_SPEC.isLoaded() ? SERVER.maxVillageRadius.get() : 192;
    }

    public static int radiusUpgradeCost() {
        return SERVER_SPEC.isLoaded() ? SERVER.radiusUpgradeCost.get() : 32;
    }

    public static boolean protectVillages() {
        return !SERVER_SPEC.isLoaded() || SERVER.protectVillages.get();
    }

    public static int createScanRadius() {
        return SERVER_SPEC.isLoaded() ? SERVER.createScanRadius.get() : 4;
    }

    public static float createMaxSpeedBonus() {
        return SERVER_SPEC.isLoaded() ? SERVER.createMaxSpeedBonus.get().floatValue() : 1.0f;
    }

    public static final class Server {
        public final ModConfigSpec.IntValue defaultVillageRadius;
        public final ModConfigSpec.IntValue maxVillagesPerPlayer;
        public final ModConfigSpec.IntValue starterVillagerCount;
        public final ModConfigSpec.IntValue radiusUpgradeStep;
        public final ModConfigSpec.IntValue maxVillageRadius;
        public final ModConfigSpec.IntValue radiusUpgradeCost;
        public final ModConfigSpec.BooleanValue protectVillages;
        public final ModConfigSpec.BooleanValue disastersEnabled;
        public final ModConfigSpec.BooleanValue raidsEnabled;
        public final ModConfigSpec.IntValue createScanRadius;
        public final ModConfigSpec.DoubleValue createMaxSpeedBonus;

        Server(ModConfigSpec.Builder b) {
            b.push("village");
            defaultVillageRadius = b.comment("Default radius (in blocks) of a newly founded settlement.")
                    .defineInRange("defaultVillageRadius", 128, 32, 512);
            maxVillagesPerPlayer = b.comment("Maximum number of settlements a player can co-own.")
                    .defineInRange("maxVillagesPerPlayer", 3, 1, 32);
            starterVillagerCount = b.comment("Number of starter villagers spawned when founding a settlement.")
                    .defineInRange("starterVillagerCount", 3, 0, 12);
            radiusUpgradeStep = b.comment("Blocks added to village radius per charter upgrade.")
                    .defineInRange("radiusUpgradeStep", 32, 16, 128);
            maxVillageRadius = b.comment("Maximum village radius reachable via charter upgrades.")
                    .defineInRange("maxVillageRadius", 192, 64, 512);
            radiusUpgradeCost = b.comment("Treasury emerald cost per charter radius upgrade.")
                    .defineInRange("radiusUpgradeCost", 32, 1, 512);
            protectVillages = b.comment("Prevent non-members from breaking/placing blocks or opening containers inside a village radius.")
                    .define("protectVillages", true);
            b.pop();

            b.push("worldsim");
            disastersEnabled = b.comment("Enable rare village fires and illness events.")
                    .define("disastersEnabled", true);
            raidsEnabled = b.comment("Enable scaling Pillager & Bandit raids.")
                    .define("raidsEnabled", true);
            b.pop();

            b.push("compat");
            createScanRadius = b.comment("Radius in blocks around a Mill or Smithy to scan for running Create kinetics.")
                    .defineInRange("createScanRadius", 4, 1, 16);
            createMaxSpeedBonus = b.comment("Maximum production speed bonus (+1.0 = +100% speed) from Create kinetics.")
                    .defineInRange("createMaxSpeedBonus", 1.0, 0.0, 4.0);
            b.pop();
        }
    }

    public static final class Client {
        public final ModConfigSpec.BooleanValue enableRtsMode;
        public final ModConfigSpec.IntValue hudX;
        public final ModConfigSpec.IntValue hudY;
        public final ModConfigSpec.DoubleValue hudScale;

        Client(ModConfigSpec.Builder b) {
            b.push("rts");
            enableRtsMode = b.comment("Allow toggling RTS Command Mode with the V keybind.")
                    .define("enableRtsMode", true);
            b.pop();

            b.push("hud");
            hudX = b.comment("Horizontal offset of the village HUD banner.")
                    .defineInRange("hudX", 10, 0, 1000);
            hudY = b.comment("Vertical offset of the village HUD banner.")
                    .defineInRange("hudY", 10, 0, 1000);
            hudScale = b.comment("Scale factor for the village HUD banner.")
                    .defineInRange("hudScale", 1.0, 0.5, 2.0);
            b.pop();
        }
    }
}
