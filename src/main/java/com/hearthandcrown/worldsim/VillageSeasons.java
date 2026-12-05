package com.hearthandcrown.worldsim;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;

@EventBusSubscriber(modid = "hearthandcrown")
public final class VillageSeasons {
    private static final int SAMPLE_TICKS = 200;
    private static final ResourceLocation MOOD = ResourceLocation.fromNamespaceAndPath("hearthandcrown", "season");

    public enum Season {
        SPRING(1, 4), SUMMER(1, 0), AUTUMN(1.25, 0), WINTER(0.5, -5);

        private final double cropRate;
        private final float mood;

        Season(double cropRate, float mood) {
            this.cropRate = cropRate;
            this.mood = mood;
        }

        public double cropRate() { return cropRate; }
    }

    private VillageSeasons() {}

    public static boolean usesExternalCalendar() {
        return ModList.get().isLoaded("sereneseasons");
    }

    public static Season current(ServerLevel level) {
        if (usesExternalCalendar() && SereneBridge.API != null) {
            var bridged = SereneBridge.read(level);
            if (bridged.isPresent()) {
                return bridged.orElseThrow();
            }
        }
        var overworld = level.getServer().overworld();
        return SeasonCalendar.get(overworld).at(overworld.getGameTime());
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        var level = event.getServer().overworld();
        if (level.getGameTime() % SAMPLE_TICKS != 0) {
            return;
        }
        var season = current(level);
        var villagers = HearthServices.villagerRegistryOrStub();
        for (var village : VillageSavedData.get(level).allVillages()) {
            for (var resident : villagers.getVillagers(village.villageId())) {
                UUID id = resident.getVillagerId();
                if (!villagers.isAway(id)) {
                    villagers.findLoadedEntity(level, id).filter(Entity::isAlive)
                            .ifPresent(entity -> applyMood(id, season,
                                    season == Season.WINTER && sheltered(level, entity.blockPosition(), id)));
                }
            }
        }
    }

    static void applyMood(UUID villager, Season season, boolean sheltered) {
        var villagers = HearthServices.villagerRegistryOrStub();
        float delta = season == Season.WINTER && sheltered ? 0 : season.mood;
        if (delta == 0) {
            villagers.clearHappinessModifier(villager, MOOD);
        } else {
            villagers.setHappinessModifier(villager, MOOD, delta, SAMPLE_TICKS * 2);
        }
    }

    private static boolean sheltered(ServerLevel level, BlockPos pos, UUID id) {
        boolean atHome = HearthServices.buildingsOrStub().getHome(id).filter(home -> {
            var min = home.minCorner();
            var max = home.maxCorner();
            return home.valid() && pos.getX() >= min.getX() && pos.getX() <= max.getX()
                    && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                    && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
        }).isPresent();
        return (atHome && !level.canSeeSky(pos)) || BlockPos.betweenClosedStream(pos.offset(-3, -1, -3),
                pos.offset(3, 1, 3)).anyMatch(at -> level.hasChunkAt(at)
                        && CampfireBlock.isLitCampfire(level.getBlockState(at)));
    }

    private record SereneBridge(Method state, Method season) {
        private static final SereneBridge API = resolve();

        private static SereneBridge resolve() {
            try {
                var helper = Class.forName("sereneseasons.api.season.SeasonHelper");
                var state = helper.getMethod("getSeasonState", Level.class);
                return new SereneBridge(state, state.getReturnType().getMethod("getSeason"));
            } catch (ReflectiveOperationException | LinkageError unavailable) {
                return null;
            }
        }

        private static Optional<Season> read(ServerLevel level) {
            try {
                var state = API.state.invoke(null, level);
                return state != null && API.season.invoke(state) instanceof Enum<?> name
                        ? Optional.of(Season.valueOf(name.name())) : Optional.empty();
            } catch (ReflectiveOperationException | IllegalArgumentException | LinkageError unavailable) {
                return Optional.empty();
            }
        }
    }
}
