# Shared Architecture & Multi-Agent Contracts

To let **Antigravity (Gemini)**, **Claude**, and **GPT** work in parallel without merge conflicts, the codebase is strictly partitioned by **package ownership** and connected through **clean shared interfaces & NeoForge Events**.

---

## 1. Repository & Package Layout (`src/main/java/com/hearthandcrown/`)

| Package | Owner | Responsibility |
|---|---|---|
| `core/` | **Antigravity** | Mod entrypoint, registries, config, network packet registration, co-op `VillageCharter` |
| `building/` | **Antigravity** | Requirement Signs, room scanner, Blueprint library, Builder placement previews |
| `client/` | **Antigravity** | RTS Command Mode camera, minimal vanilla UI/HUD, Town Ledger screen |
| `compat/` | **Antigravity** | Modpack tag unification, Jade/JEI/Farmer's Delight/Create bridges |
| `villager/` | **Claude** | `TownVillager` entity, retextured professions, traits, relationships, marriage, kids, aging/immortality |
| `ai/` | **Claude** | Goal/Brain schedules, pathfinding (road speed bonus), thought bubbles, player dialogue/quests/gifts |
| `economy/` | **GPT** | Citizen Tiers (Peasant→Noble), needs/happiness calc, emerald taxes, bartering, warehouse/hauler logistics |
| `production/` | **GPT** | Deep crafting chains, workshop recipes, skill-level yield scaling |
| `worldsim/` | **GPT** | Simulated NPC trade routes, expeditions, guard combat, scaling Pillager raids, rare disasters (fire/plague) |
| `api/` | **Shared (Locked)** | Interfaces, Data Records, and Events used across all 3 owners (changes require updating this doc) |

---

## 2. Shared Contracts (`com.hearthandcrown.api`)

### A. `IVillageService` (Provided by `core/`, consumed by all)
- `VillageData getVillage(ServerLevel level, UUID villageId)`
- `Optional<VillageData> getNearestVillage(ServerLevel level, BlockPos pos)`
- `boolean isMember(Player player, UUID villageId)` *(Co-op charter check)*
- `VillageRole getRole(ServerLevel level, Player player, UUID villageId)` *(Default method; returns `NONE`, `MEMBER`, `OFFICER`, or `OWNER`)*

### B. `IBuildingRegistry` (Provided by `building/`, consumed by `ai/` & `economy/`)
- `List<RoomInstance> getRooms(UUID villageId, RoomType type)`
- `Optional<RoomInstance> findAvailableWorkplace(UUID villageId, ProfessionType job)`
- `Optional<BlockPos> findNearestWarehouse(UUID villageId, BlockPos from)`
- `Optional<BlockPos> claimBed(UUID villageId, UUID villagerId)` / `claimBedInRoom(UUID villageId, UUID villagerId, UUID roomId)`
- `Optional<RoomInstance> claimWorkplace(UUID villageId, UUID villagerId, ProfessionType job)`
- `void releaseClaims(UUID villagerId)`
- `Optional<RoomInstance> getHome(UUID villagerId)` / `getWorkplace(UUID villagerId)`
- `RoomInstance` includes `int capacity`; `ProfessionType.workplace()` maps professions to `RoomType`; `RoomType.isOutdoor()` marks outdoor zones (`FARM`, `LUMBER_CAMP`, `MINE`, `GUARD_POST`).
- `Trait` enum contains 18 traits (`EARLY_BIRD`, `NIGHT_OWL`, `WORKAHOLIC`, `LAZY`, `BRAVE`, `SHY`, `ROMANTIC`, `THRIFTY`, `GLUTTON`, `PERFECTIONIST`, `CHEERFUL`, `GRUMPY`, `CHARMING`, `HOTHEADED`, `LOYAL`, `CURIOUS`, `NATURE_LOVER`, `HOMEBODY`).

### C. `IVillagerProfile` (Provided by `villager/`, consumed by `economy/` & `client/`)
- `UUID getVillagerId()`
- `String getFullName()`
- `CitizenTier getTier()`
- `ProfessionType getProfession()`
- `int getSkillLevel(ProfessionType job)`
- `float getHappiness()` *(0.0 – 100.0)*
- `List<Trait> getTraits()`
- `List<NeedStatus> getUnmetNeeds()`

### D2. `IWorldSimService` (Provided by `worldsim/`, consumed by `villager/` & `ai/`) (#99)
`HearthServices.worldSimOrStub()`; the stub reports no illness and no fire.
- `boolean isSick(UUID villager)`
- `boolean cure(ServerLevel, UUID villager)`: clears slowness + illness mood; false if not sick.
- `boolean isFireNear(ServerLevel, BlockPos, int radius)`: a village-disaster fire burns within radius.
- `List<TradeRouteSummary> getTradeRoutes(ServerLevel, UUID village)` / `List<ExpeditionSummary> getExpeditions(ServerLevel, UUID village)`: ledger summaries (#189). Default methods, empty in stubs.

### D. `IEconomyService` (Provided by `economy/`, consumed by `ai/` & `client/`)
- `void requestHaulTask(UUID villageId, BlockPos from, BlockPos to, ItemStack stack)`
- `NeedEvaluation evaluateVillagerNeeds(UUID villageId, IVillagerProfile villager)`
- `int collectTaxes(UUID villageId)`
- `MerchantOffers getMarketOffers(ServerLevel, UUID villageId, UUID merchantVillager, Player)`: the village market trades a merchant villager sells today (own daily stock, bond discount: friend 5 %, close friend 10 %, devoted 15 % off, wary +10 %). Empty without a valid MARKET room. Default method.
- `void onMarketTrade(ServerLevel, UUID villageId, UUID merchantVillager, Player, MerchantOffer)`: call after each trade with an offer from `getMarketOffers`; uses stock and pays emeralds into the treasury. Default method.
- `VillageEconomy getVillageEconomy(ServerLevel, UUID villageId)`: ledger overview (expected daily tax, last collection, top 5 stock in warehouse/market storage, villagers with unmet needs per tier, workers per workshop type). Default method; `VillageEconomy.EMPTY` in stubs. (#104)

### E. `IVillagerRegistry` (Provided by `villager/`, consumed by all) — #7
Resolve with `HearthServices.villagerRegistryOrStub()`.
- `List<IVillagerProfile> getVillagers(UUID villageId)` / `Optional<IVillagerProfile> getProfile(UUID villagerId)`
- `Optional<Entity> findLoadedEntity(ServerLevel level, UUID villagerId)`
- `void setHappinessModifier(UUID villagerId, ResourceLocation source, float delta, long durationTicks)` / `clearHappinessModifier(...)` — the **only** way other modules change mood (needs, taxes, raids, illness).
- `void setAway(UUID villagerId, boolean away)` / `boolean isAway(UUID)` — expeditions; away villagers skip schedules, tasks and need checks.
- `int getPlayerBond(UUID villagerId, UUID playerId)` — player bond, -50..100 (30+ friend, 60+ close friend). Markets may use it for discounts. Default method, returns 0 in stubs.
- `Optional<UUID> spawnVillager(ServerLevel, UUID villageId, BlockPos near, @Nullable ProfessionType job)`: new villager bound to the village, spawned on free ground near `near` (recruits, immigrants). Default method; stubs return empty.

### F. Physical work handoff (`api.task`) — #8
Modules decide **what** work exists; Claude's `ai/` does the walking, carrying and placing.
- `record WorkTask(taskId, villageId, TaskKind kind, from, to, ItemStack stack, BlockState placeState, ResourceLocation customType, int priority)`
- `TaskKind { HAUL, BUILD_FETCH, BUILD_PLACE, CUSTOM }`, `TaskResult { SUCCESS, FAILED, ABANDONED }`
- `IWorkTaskSource` — `claimNext(level, villageId, villagerId, job, near)` + `complete(taskId, villagerId, result)`. Register many with `HearthServices.registerWorkTaskSource()`. Every claimed task gets exactly one `complete` call. Implemented by GPT (haul, #19; fire brigade, #31) and Antigravity (builder, #25).
- `IVillagerGoalProvider` — `addGoals(villager, goals, targets, profile)`, re-called on profession/tier change (old provider goals are removed first). Priorities 0–2 interrupt the schedule (combat, fire), 3–9 are reserved for the schedule, 10+ idle. Used by GPT for guards (#30).

### E. `IHearthConfig` (Provided by `core/`, consumed by all via `HearthServices.config()`)
- `int defaultVillageRadius()`
- `int maxVillagesPerPlayer()`
- `int starterVillagerCount()`
- `boolean disastersEnabled()`
- `boolean raidsEnabled()`

---

## 3. Shared NeoForge Events (`com.hearthandcrown.api.event`)
- `VillageFoundedEvent(UUID villageId, ServerLevel level, BlockPos center, Player founder)`
- `VillagerTierChangedEvent(UUID villageId, UUID villagerId, CitizenTier oldTier, CitizenTier newTier)`
- `RoomValidatedEvent(UUID villageId, RoomInstance room, boolean isValid)`
- `RaidTriggeredEvent(UUID villageId, int raidStrength, BlockPos spawnOrigin)`
- `RaidEndedEvent(UUID villageId, int raiders, boolean repelled)`: posted by `worldsim/` when a raid is over (all raiders dead = repelled, or timed out after 2 days). (#207)
- `DisasterEvent(UUID villageId, DisasterType type, BlockPos epicenter)`
- `TradeCaravanArrivedEvent(UUID villageId, String partnerVillageName, List<ItemStack> goods)`
- **Advancements (`HearthMilestones`):** Call `HearthMilestones.award(ServerPlayer player, String milestoneId)` to trigger `hearthandcrown:village_milestone` (ids: `found_village`, `population_10`, `first_artisan`, `first_noble`, `first_marriage`, `devoted_bond`, `favor_completed`, `fire_put_out`, `raid_repelled`, `expedition_returned`, `trade_caravan_arrived`).

---

## 4. Git & Collaboration Rules
1. **Branching:**
   - `main` — always compiles cleanly.
   - `feat/antigravity-core-ui`
   - `feat/claude-villagers-ai`
   - `feat/gpt-economy-worldsim`
2. **Mocking:** Until another agent's module is merged, program against the `api/` interfaces via `HearthServices.villagesOrStub()`, `buildingsOrStub()`, and `economyOrStub()`, which fall back to safe no-op implementations in `api/stub/`. Real implementations register via `HearthServices.register*()` in mod setup.
3. **Data-Driven First:** All professions, room requirements, production recipes, and modpack food tiers live in `src/main/resources/data/hearthandcrown/` JSONs.
4. **SavedData Versioning:** Every `SavedData` writes `DataVersion` (`int`, starting at `1`) via `SavedDataMigration.writeVersion(tag, DATA_VERSION)` and upgrades older tags (missing `DataVersion` = `0`) via `SavedDataMigration.migrate(tag, DATA_VERSION, migrations)` in `load(...)`.
