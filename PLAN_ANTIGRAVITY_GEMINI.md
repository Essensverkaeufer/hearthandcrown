# Plan: Antigravity (Gemini) — Core, Buildings, RTS UI & Modpack Unification

**Owned Packages:** `core/`, `building/`, `client/`, `compat/`, and `api/` scaffolding.

---

## Phase 1: Project Scaffolding & Core Charter (Week 1)
1. **NeoForge 1.21.1 Gradle Setup**
   - Initialize MDK (`hearthandcrown`, Java 21, NeoForge 1.21.1).
   - Configure `mods.toml` with optional dependencies for Jade, JEI, Farmer's Delight, Patchouli, GeckoLib.
2. **API Contracts (`api/`)**
   - Implement all interfaces, enums (`CitizenTier`, `ProfessionType`, `RoomType`, `Trait`, `DisasterType`), and Events from `02_ARCHITECTURE_AND_SHARED_CONTRACTS.md`.
3. **Co-op Village Charter (`core/`)**
   - `VillageSavedData` (world-level `SavedData`) storing village ID, name, center, member UUIDs (co-op players), treasury (emeralds), and prestige.
   - `TownCharterItem` + `TownHallLecternBlock` to found a village or invite co-op friends.

---

## Phase 2: TekTopia-Style Room Signs & Blueprint System (`building/`)
1. **Profession & Room Signs**
   - Custom wall/standing sign blocks (`BakerySign`, `SmithySign`, `HouseSign`, `TavernSign`, `BarracksSign`, `WarehouseSign`, `ApothecarySign`, `MarketSign`).
   - Flood-fill / bounding-box **Room Scanner** that validates enclosed walls, roof, door, and required blocks (e.g., Furnace + Crafting Table + Flour Barrel for Bakery).
   - Emit `RoomValidatedEvent` and render subtle green/red particle outlines when inspected.
2. **Blueprint Library & Ghost Builder**
   - NBT/Structure-based blueprint loader (`data/hearthandcrown/structures/blueprints/`).
   - Categorized medieval blueprints (Tier 1–4 Houses, Workshops, Walls, Watchtowers, Grand Monuments).
   - **Ghost Preview System:** Player places a blueprint ghost in-world or in RTS mode; Builders automatically fetch materials from the Warehouse and place blocks physically!
   - Players can freely modify any built structure or build 100% custom and just slap a Sign on it.

---

## Phase 3: RTS Command Mode & Minimal Vanilla UI (`client/`)
1. **RTS Command Camera**
   - Keybind (`V` or Town Charter) smoothly transitions camera to an isometric/top-down bird's-eye view over the village.
   - Left-click to select villagers/buildings; right-click to assign job, home, or guard patrol waypoint; toolbar to stamp blueprints.
2. **Minimal Vanilla-Style UI**
   - **In-World HUD:** Compact top-left parchment/stone banner when inside village borders (Population, Happiness %, Treasury Emeralds, Active Raid/Disaster alert).
   - **Town Ledger Screen:** Clean tabbed vanilla-textured GUI (Roster, Economy/Taxes, Trade Routes, Expeditions, Blueprints).

---

## Phase 4: Modpack Unification (`compat/`)
1. **Tag-Driven Food & Resource Bridge**
   - Generate datapack JSONs mapping *Farmer's Delight*, *Let's Do: Vinery/Bakery/Brewery/Meadow*, and *Aquaculture 2* items into Tier 1–4 food/drink tags.
2. **Jade & JEI Plugins**
   - **Jade:** Hovering a villager shows Name, Trait summary, Happiness, Job & Level; hovering a Room Sign shows validity & missing requirements.
   - **JEI:** Custom recipe category for Artisan/Burgher workshop production chains.
3. **Create Optional Hook:** Nearby Create rotational power gives Millstones/Smithies a configurable speed bonus.
