# Plan: GPT — Anno Economy, Logistics, Trade, Combat & World Sim

**Owned Packages:** `economy/`, `production/`, `worldsim/`

---

## Phase 1: Citizen Tiers, Needs & Taxes (`economy/`)
1. **Tiered Need Evaluator**
   - Implement `IEconomyService.evaluateVillagerNeeds()`.
   - **Peasant → Artisan → Burgher → Noble** progression:
     - Checks Housing Tier (Room Sign score), Food Variety (via `hearthandcrown:needs/tierX_food` tags), Drink/Tavern access, Safety, and Luxury goods.
     - **Auto-Promotion:** When all current-tier needs stay ≥80% for 1 full in-game day, villager promotes automatically (firing `VillagerTierChangedEvent`).
2. **Emeralds, Barter & Taxes**
   - Happiness (`0–100`) drives **Emerald Tax** collection every morning/week per household, scaled by Citizen Tier.
   - Market Stall block supports both **Emerald purchases** and **Item-for-Item Bartering**.

---

## Phase 2: Deep Production Chains & Hauler Logistics (`production/` & `economy/`)
1. **Data-Driven Production Recipes**
   - Multi-step chains:
     - *Grain → Flour (Mill) → Dough → Bread / Pastries*
     - *Raw Ore + Coal → Ingots / Steel (Smeltery) → Tools & Armor (Smithy)*
     - *Logs → Planks / Beams (Sawmill)*
     - *Herbs + Glass → Remedies / Potions (Apothecary)*
   - Skill level from `IVillagerProfile` scales crafting speed and chance for bonus yield.
2. **Hybrid Storage & Hauler Task Queue**
   - Workshops read inputs from local chests and deposit outputs into local output chests.
   - **Hauler Logistics:** Central `HaulTaskManager` matches surplus outputs and low-stock workshops, dispatching Hauler villagers (with vanilla-style handcart model/pack) to physically carry stacks between workshops and the Central Warehouse.

---

## Phase 3: Simulated Trade, Expeditions & Combat/Disasters (`worldsim/`)
1. **Inter-Village Trade Routes (Simulated)**
   - Generate/discover friendly neighboring NPC villages ("homies") in the world ledger.
   - Players configure **Export/Import Trade Routes** at the Market/Caravan Post.
   - Visual caravan villagers/llamas spawn at your town border to depart/arrive, while the partner village's supply/demand and reputation are simulated off-screen.
2. **Expeditions**
   - Dispatch parties of 2–5 villagers/guards from the Town Charter on timed expeditions (*Ancient Ruins, Deep Caverns, Coast*).
   - Returns loot, rare modpack seeds/artifacts, and occasional new recruits.
3. **Guards, Scaling Pillager Raids & Rare Disasters**
   - **Defense:** Train Guards/Archers/Knights at the Barracks; support RTS patrol waypoints; **Town Bell** triggers Civilian Shelter AI + Guard Rally.
   - **Pillager Opps:** Periodic raids scale with Village Wealth/Tier (integrating nicely if *Illager Invasion* is installed).
   - **Rare Disasters:** Low-frequency, high-impact events:
     - *Fire:* Ignites a building roof; villagers form a water-bucket response.
     - *Illness:* Villagers catch a mild/moderate sickness requiring **Apothecary** herbs/remedies to cure.
