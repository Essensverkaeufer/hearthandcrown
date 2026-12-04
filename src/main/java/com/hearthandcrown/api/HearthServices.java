package com.hearthandcrown.api;

import com.hearthandcrown.api.stub.StubBuildingRegistry;
import com.hearthandcrown.api.stub.StubEconomyService;
import com.hearthandcrown.api.stub.StubVillageService;

import java.util.Optional;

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
}
