package com.hearthandcrown.api;

import java.util.Optional;

/**
 * Central service locator allowing decoupled modules (Antigravity, Claude, GPT)
 * to resolve registered implementations without hard compile-time coupling.
 */
public final class HearthServices {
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
}
