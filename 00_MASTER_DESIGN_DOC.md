# Hearth & Crown — Master Design Document

> **Working Title:** **Hearth & Crown** (`hearthandcrown`)  
> **Target Platform:** Minecraft **1.21.1** · **NeoForge**  
> **Mode:** Co-op & Singleplayer (shared Village Charter)  
> **Core Pitch:** *TekTopia's living, physical villagers* + *Anno's tiered economy & logistics* + *personal Sims-like villager lives*, wrapped in a **100% vanilla-faithful medieval aesthetic** and backed by a curated Modrinth modpack.

---

## 1. Core Vision & Player Role
- **You are the Mayor / Lord:** You found a settlement (or claim an existing hamlet with a **Town Charter**) and lead it alongside co-op friends.
- **Dual Playstyle:**
  - **In-World (Primary):** Walk your streets, talk to villagers, give gifts, place requirement signs, build or customize homes, fight alongside guards during raids.
  - **RTS Command Mode (Planning Overlay):** Toggle a top-down tactical/planning camera to place blueprints, assign villagers to buildings/patrols, inspect supply lines, and view village status without breaking immersion.
- **Dual Endgame:**
  - **Sandbox:** Endless organic medieval town-building.
  - **Anno-Style Monument Goal:** Reach the top citizen tier (**Nobles**) and construct a multi-stage **Grand Monument** (e.g., *Grand Cathedral*, *Royal Citadel*, or *Guildhall*) requiring massive coordinated production chains.

---

## 2. Villagers: Personal, Living & Immortal
- **Visuals:** Vanilla villager silhouette/animations at the core, heavily expanded with **custom vanilla-style role textures/overlays** (aprons, blacksmith goggles, guard chainmail, noble cloaks, miner helmets).
- **Mortality:** **Immortal unless killed** (like vanilla Minecraft). If killed by raids/monsters, their family/friends mourn, and you can recruit or raise replacements.
- **Identity & Personality:**
  - Generated medieval names, **2–3 Personality Traits** (e.g., *Early Bird, Night Owl, Romantic, Workaholic, Glutton, Brave, Shy, Thrifty*).
  - **Thought Bubbles:** Minimal pixel-art icons above heads (hungry, missing tools, happy, chatting, sleepy, in love).
- **Daily Schedules (100% Physical):**
  - Morning wake-up → Breakfast/Market → Work shift (physically walking to fields/mines/workshops) → Evening Tavern/Square hangout → Sleep in assigned bed.
  - **Roads matter:** Dirt paths, cobblestone, and stone brick roads give progressive speed boosts and guide hauler pathfinding.
- **Relationships & Families:**
  - Villagers form **friendships, rivalries, romance, marriage, and have children** (who grow up into apprentices).
  - **Player Bond:** Give gifts, complete personal favors/small quests, or even marry a villager. High relationship = better work morale and special gifts/discounts.
- **Skill Leveling & Customization:**
  - Villagers level up in their profession (1–100), gaining speed, bonus yield, and unlocking advanced recipes.
  - Players can rename villagers, customize their gear/outfits, and decorate their personal homes.

---

## 3. Anno-Style Economy, Tiers & Production Chains
### Citizen Tiers (Auto-Promote when Needs Met)
Villagers automatically promote when their **Home Tier** and **Need Fulfillment** stay satisfied:
1. **Peasants** — Needs: *Simple Food, Water/Well, Bed, Campfire/Market access*.
2. **Artisans** — Needs: *Cooked Meals (Farmer's Delight / Hearth foods), Ale/Tavern, Basic Clothing, Tools*.
3. **Burghers** — Needs: *Varied Diet (Bread + Meat + Cheese/Sweets), Church/Chapel, Fine Goods, Guard Security*.
4. **Nobles** — Needs: *Luxury Feasts, Wine/Mead, Fine Jewelry/Tapestries, Manor Housing, High Town Prestige*.

### Deep Vanilla+ Production Chains (Physical + Automated)
- **Agriculture:** Wheat → Flour (Millstone) → Dough → Bread/Pastries; Orchards, Vineyards, Livestock (Milk → Cheese, Wool → Cloth).
- **Forestry & Mining:** Lumberjack → Logs → Sawmill (Planks/Beams); Miner → Coal/Iron/Copper/Gold → Smeltery/Blacksmith → Tools, Weapons, Armor.
- **Logistics & Haulers:**
  - Dedicated **Haulers / Porters** physically move goods between workshops, chests, and the **Central Warehouse** (with custom vanilla-style handcarts/wheelbarrows).
  - **Storage:** Hybrid system—workshops have local input/output chests, while excess flows to/from the Central Warehouse.
- **Currency, Taxes & Barter:**
  - **Emeralds** (primary currency) + **Bartering** at markets.
  - Happy citizens pay **Emerald Taxes** periodically; unhappy citizens withhold taxes or strike.

---

## 4. Buildings, Blueprints & Signs
- **Blueprint Library + Custom Builds:**
  - Massive built-in library of medieval blueprints (Cottages, Manor, Bakery, Smithy, Tavern, Barracks, Warehouse, Market Stall, Apothecary, Watchtower, Walls) that you can place as **ghost previews** for **Builders** to construct block-by-block—or edit/build completely custom!
- **TekTopia-Style Requirement Signs:**
  - Every functional room is recognized by placing a **Profession/Room Sign** and meeting block requirements (e.g., *Bakery* requires Oven/Furnace + Crafting Table + Flour Barrel + minimum floor space).
- **Range & Layout:**
  - Villagers can walk anywhere realistically, but efficiency drops if workplaces are too far from their house (forgiving range, improved by roads).

---

## 5. Trade, Expeditions, Combat & Disasters
- **Inter-Village Trade (Simulated):**
  - Neighboring NPC villages are **homies** (friendly/neutral factions). Set up **Trade Routes** via Market/Caravan Post—caravans visually depart/arrive at your borders while distant village economies are simulated.
- **Expeditions:**
  - Send skilled villagers/guards on timed expeditions (e.g., *Ruins, Deep Caves, Distant Ports*) to bring back rare artifacts, exotic seeds, or new recruits.
- **Defense & Pillager Opps:**
  - **Pillagers & Bandits** launch scaling raids based on village wealth.
  - Train **Guards, Archers, and Knights**, assign patrol routes in RTS mode, build walls/watchtowers, and ring the **Town Bell** to rally defenders and shelter civilians.
- **Rare Disasters:**
  - Occasional impactful events: **Building Fires** (villagers/bucket brigade can put out) or **Illness** (treated at the **Apothecary** with herbs/potions).

---

## 6. Aesthetic & UI Direction
- **100% Vanilla Minecraft Aesthetic:** Crisp pixel-art icons, parchment/stone UI frames, vanilla-style villager sounds + free ambient soundscape integration.
- **Minimalist HUD:** Clean status bar in-world; deeper ledger/supply/roster screens only when opening the **Town Ledger** or **RTS Command Mode**.
