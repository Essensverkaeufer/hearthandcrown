# Plan: Claude — Living Villagers, Personalities, AI & Relationships

**Owned Packages:** `villager/`, `ai/`

---

## Phase 1: Villager Entity & Visuals (`villager/`)
1. **`TownVillager` Entity**
   - Extend/adapt vanilla `AbstractVillager` / `PathfinderMob` so it preserves the **100% vanilla Minecraft villager silhouette and animations**.
   - **Dynamic Texture Layering:** Base skin + hair/eye variants + **role-specific vanilla-style outfits** (Baker apron, Guard chainmail/tabard, Hauler pack, Noble velvet, Miner helmet).
   - **Immortality Rule:** Villagers do not die of old age; they only die from combat/hazards (triggering mourning mood debuffs for family/friends).
2. **Identity, Traits & Customization**
   - Name generator + `VillagerProfile` data attachment.
   - **Trait System:** 15–20 impactful traits (e.g., *Early Bird* [+speed in morning], *Night Owl*, *Workaholic*, *Brave* [fights back instead of fleeing], *Romantic*, *Thrifty*, *Glutton*).
   - Player customization menu: rename villager, swap outfit style, gift/equip armor & tools.

---

## Phase 2: Physical AI & Daily Schedules (`ai/`)
1. **24-Hour Schedule Brain**
   - Dawn: Wake up → eat breakfast (from home chest or Market).
   - Work Hours: Walk to assigned `RoomInstance` (via `IBuildingRegistry`) → perform physical animations/tasks (chopping trees, mining veins, tending crops, hammering anvils).
   - Evening: Visit Tavern, Market square, or friends' houses to socialize.
   - Night: Return to assigned Bed.
2. **Road-Aware Pathfinding**
   - Custom pathing cost modifier: villagers strongly prefer `minecraft:dirt_path`, cobblestone, and stone brick roads, gaining a **15%–35% movement speed boost** on paved roads.
3. **Forgiving Range Logic**
   - Villagers can walk anywhere in the village, but track commute time from Home → Workplace; excessive commute gently lowers morale (nudging players to build logical neighborhoods without hard-locking them).

---

## Phase 3: Relationships, Families & Player Bond (`villager/` & `ai/`)
1. **Villager-to-Villager Social Graph**
   - Track affinity (`-100` to `+100`) between pairs.
   - Evening chats increase/decrease affinity based on compatible/clashing traits.
   - **Romance & Families:** High affinity → Courting → Marriage (shared house) → **Child Villagers** (grow into adult workers over several in-game days, inheriting 1 trait from parents).
2. **Player-Villager Personal Bond**
   - Dialogue GUI with vanilla parchment styling: Chat, Give Gift (favorites based on traits!), Assign/Follow/Guard quick-commands, Personal Favor Quests (lightweight, optional, e.g., *"Bring me 3 Honey Bottles"* or *"Resolve my argument with Hans"*).
3. **Skill Leveling & Thought Bubbles**
   - XP gain per completed work cycle (Levels 1–100) boosting speed & output quality.
   - Client-synced **Thought Bubble Renderer**: crisp 16×16 vanilla pixel icons above heads (Bread = hungry, Pickaxe = needs tool, Heart = socializing, Coin = happy, Exclamation = needs attention).
