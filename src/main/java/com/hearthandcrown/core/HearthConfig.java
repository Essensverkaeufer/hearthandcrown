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

    public static final class Server {
        public final ModConfigSpec.IntValue defaultVillageRadius;
        public final ModConfigSpec.IntValue maxVillagesPerPlayer;
        public final ModConfigSpec.IntValue starterVillagerCount;
        public final ModConfigSpec.BooleanValue disastersEnabled;
        public final ModConfigSpec.BooleanValue raidsEnabled;

        Server(ModConfigSpec.Builder b) {
            b.push("village");
            defaultVillageRadius = b.comment("Default radius (in blocks) of a newly founded settlement.")
                    .defineInRange("defaultVillageRadius", 128, 32, 512);
            maxVillagesPerPlayer = b.comment("Maximum number of settlements a player can co-own.")
                    .defineInRange("maxVillagesPerPlayer", 3, 1, 32);
            starterVillagerCount = b.comment("Number of starter villagers spawned when founding a settlement.")
                    .defineInRange("starterVillagerCount", 3, 0, 12);
            b.pop();

            b.push("worldsim");
            disastersEnabled = b.comment("Enable rare village fires and illness events.")
                    .define("disastersEnabled", true);
            raidsEnabled = b.comment("Enable scaling Pillager & Bandit raids.")
                    .define("raidsEnabled", true);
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
