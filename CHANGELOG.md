# Changelog

All notable changes to **Hearth & Crown** (`hearthandcrown`) are documented in this file.

## [0.1.0] — Playtest Release (MC 1.21.1 · NeoForge)

### Core & Co-op Settlement
- **Town Charter & Town Hall Lectern:** Found a settlement, invite co-op friends, track settlement radius/prestige, and deposit Emeralds into the town treasury.
- **Starter Villagers:** Founding a village emits `VillageFoundedEvent`, spawning 3 starter villagers at the town center.

### Living Villagers & Social Simulation
- **TownVillager Entity:** Vanilla-silhouette villagers with profession overlays, 18 personality traits, skill leveling, and thought bubbles.
- **Daily Schedules & Roads:** Physical 24-hour routines (work, tavern/socialize, sleep) with speed bonuses on dirt paths, cobblestone, and stone brick roads.
- **Relationships & Families:** Villager affinity, romance, marriage (shared housing), children, and player gifts/dialogue/favors.

### Buildings, Blueprints & RTS UI
- **TekTopia-Style Room Signs:** 22 `RoomType`s including enclosed rooms (flood-fill validation) and outdoor zones (`FARM`, `LUMBER_CAMP`, `MINE`, `GUARD_POST`) with green/red inspection particles and persisted `IBuildingRegistry` claims.
- **Blueprints & Builders:** 15 medieval blueprint definitions with translucent ghost previews and `BUILD_FETCH` / `BUILD_PLACE` builder tasks.
- **RTS Command Mode & Town Ledger:** `[V]` smooth top-down planning camera, `[B]` 5-tab Town Ledger, and compact in-village parchment HUD.

### Economy, Production, Trade & Threats
- **Anno Citizen Tiers & Taxes:** `PEASANT` → `ARTISAN` → `BURGHER` → `NOBLE` need evaluation, auto-promotion, and happiness-driven Emerald taxes.
- **Production Chains & Haulers:** Data-driven workshop recipes and physical `HAUL` tasks between workshops and the Central Warehouse.
- **World Simulation:** Simulated neighbor trade routes, timed expeditions, guard patrols & Town Bell defense, scaling Pillager raids, and rare fire/illness disasters.

### Modpack Compatibility
- **Unified Tags:** `needs/tier1..4_food`, `needs/tavern_drink`, and `workplace/*` tags for Farmer's Delight, Let's Do (Vinery/Bakery/Brewery/Meadow), and Aquaculture 2.
- **Optional Integrations:** Jade tooltips, JEI `Village Production` category, Patchouli *Hearth & Crown Chronicle*, and Create rotational speed bonus for Mills & Smithies.
