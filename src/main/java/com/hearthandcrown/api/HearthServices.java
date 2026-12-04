package com.hearthandcrown.api;

import com.hearthandcrown.api.stub.StubBuildingRegistry;
import com.hearthandcrown.api.stub.StubEconomyService;
import com.hearthandcrown.api.stub.StubVillageService;
import com.hearthandcrown.api.stub.StubHearthConfig;
import com.hearthandcrown.api.stub.StubVillagerRegistry;
import com.hearthandcrown.api.stub.StubWorldSimService;
import com.hearthandcrown.api.task.IVillagerGoalProvider;
import com.hearthandcrown.api.task.IWorkTaskSource;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Central service locator allowing decoupled modules (Antigravity, Claude, GPT)
 * to resolve registered implementations without hard compile-time coupling.
 * <p>
 * Use {@code *OrStub()} methods when callers want a safe no-op fallback instead of {@link Optional}.
 */
public final class HearthServices {
    private static final IVillageService STUB_VILLAGE = new StubVillageService();
    private static final IBuildingRegistry STUB_BUILDING = new StubBuildingRegistry();
    private static final IEconomyService STUB_ECONOMY = new StubEconomyService();

    private static IVillageService villageService;
    private static IBuildingRegistry buildingRegistry;
    private static IEconomyService economyService;

    private HearthServices() {
    }

    public static void registerVillageService(IVillageService service) {
        villageService = service;
    }

    public static void registerBuildingRegistry(IBuildingRegistry registry) {
        buildingRegistry = registry;
    }

    public static void registerEconomyService(IEconomyService service) {
        economyService = service;
    }

    public static Optional<IVillageService> villages() {
        return Optional.ofNullable(villageService);
    }

    public static Optional<IBuildingRegistry> buildings() {
        return Optional.ofNullable(buildingRegistry);
    }

    public static Optional<IEconomyService> economy() {
        return Optional.ofNullable(economyService);
    }

    public static IVillageService villagesOrStub() {
        return villageService != null ? villageService : STUB_VILLAGE;
    }

    public static IBuildingRegistry buildingsOrStub() {
        return buildingRegistry != null ? buildingRegistry : STUB_BUILDING;
    }

    public static IEconomyService economyOrStub() {
        return economyService != null ? economyService : STUB_ECONOMY;
    }

    // --- Villagers & physical work (#7, #8) ------------------------------------------------

    private static final IVillagerRegistry STUB_VILLAGERS = new StubVillagerRegistry();
    private static final List<IWorkTaskSource> WORK_TASK_SOURCES = new CopyOnWriteArrayList<>();
    private static final List<IVillagerGoalProvider> GOAL_PROVIDERS = new CopyOnWriteArrayList<>();

    private static IVillagerRegistry villagerRegistry;

    public static void registerVillagerRegistry(IVillagerRegistry registry) {
        villagerRegistry = registry;
    }

    public static Optional<IVillagerRegistry> villagerRegistry() {
        return Optional.ofNullable(villagerRegistry);
    }

    public static IVillagerRegistry villagerRegistryOrStub() {
        return villagerRegistry != null ? villagerRegistry : STUB_VILLAGERS;
    }

    /** Adds a task source; villager AI asks all sources, highest task priority wins. */
    public static void registerWorkTaskSource(IWorkTaskSource source) {
        WORK_TASK_SOURCES.add(source);
    }

    /** Read-only view of all registered task sources (empty means no tasks anywhere). */
    public static List<IWorkTaskSource> workTaskSources() {
        return Collections.unmodifiableList(WORK_TASK_SOURCES);
    }

    private static final IHearthConfig STUB_CONFIG = new StubHearthConfig();
    private static IHearthConfig configService;

    public static void registerConfig(IHearthConfig config) {
        configService = config;
    }

    public static IHearthConfig config() {
        return configService != null ? configService : STUB_CONFIG;
    }

    public static void registerGoalProvider(IVillagerGoalProvider provider) {
        GOAL_PROVIDERS.add(provider);
    }

    public static List<IVillagerGoalProvider> goalProviders() {
        return Collections.unmodifiableList(GOAL_PROVIDERS);
    }

    private static final IWorldSimService STUB_WORLDSIM = new StubWorldSimService();
    private static IWorldSimService worldSimService;

    public static void registerWorldSim(IWorldSimService service) {
        worldSimService = service;
    }

    /** Illness and fire state (#99); a no-op stub when worldsim/ is absent. */
    public static IWorldSimService worldSimOrStub() {
        return worldSimService != null ? worldSimService : STUB_WORLDSIM;
    }
}
