# Modrinth Modpack & Unification Guide (MC 1.21.1 · NeoForge)

`Hearth & Crown` is designed to shine both standalone and as the **unifying core of a rich medieval modpack**. Install these mods on **Modrinth** (filter by **1.21.1** + **NeoForge**) and our mod will automatically bridge their items into villager diets, recipes, and village needs via **Item Tags & Datapacks**.

---

## 1. Core Libraries & Essentials (Required / Strongly Recommended)
| Mod | Purpose |
|---|---|
| **Architectury API** | Cross-mod compatibility layer |
| **GeckoLib** | Smooth vanilla-style animations for carts, banners, & custom props |
| **Patchouli** | In-game *Mayor's Almanac* guidebook |
| **JEI (Just Enough Items)** | Recipe & production chain lookup |
| **Jade** | Look-at-villager/building tooltip (shows mood, job, room validity) |
| **Curios API** | Extra equipment slots (Mayor's Signet, Villager trinkets) |

---

## 2. Food, Farming & Cooking (Deepens Villager Diets & Tavern!)
*Hearth & Crown maps all these foods into Tier 1–4 Nutrition & Luxury Tags:*
- **Farmer's Delight** *(Core cooking, cutting board, stove, rich meals)*
- **Let's Do: Vinery** *(Wine & vineyards — fuels Noble/Burgher luxury needs)*
- **Let's Do: Bakery** *(Deep bread/pastry chains)*
- **Let's Do: Brewery** *(Ale & beer — fuels the Tavern!)*
- **Let's Do: Meadow** *(Cheese, dairy, alpine herbs)*
- **Croptopia** or **Pam's HarvestCraft 2** *(Optional massive crop variety)*
- ** Aquaculture 2** *(Fisherman villager catch variety)*

---

## 3. Medieval Tech, Logistics & Storage
- **Create** *(Optional integration: rotational millstones, mechanical presses, waterwheels that boost nearby Mill/Smithy speed!)*
- **Sophisticated Storage** *(Barrels/chests with tiers for Warehouses)*
- **Carry On** *(Pick up chests, barrels, or even small animals)*
- **Waystones** *(Fast travel between future outposts)*
- **Small Ships** *(Optional coastal trade aesthetic)*

---

## 4. Worldgen, Structures & Atmosphere
- **Terralith** & **Tectonic** *(Epic landscapes for founding towns)*
- **Towns and Towers** / **YUNG'S Better Villages** *(Better friendly neighbor villages to trade with)*
- **YUNG'S Better Dungeons / Strongholds** *(Expedition & adventure targets)*
- **Illager Invasion** *(Makes the Pillager opps way cooler for raids!)*
- **Guard Villagers** *(Can be disabled/replaced by our Guard system, or used for wandering patrols)*

---

## 5. Audio, Visuals & QoL (Vanilla+ Polish)
- **AmbientSounds 6** *(Birds, wind, forest, town bustle)*
- **Sound Physics Remastered** *(Echoing smithies and taverns)*
- **Presence Footsteps** *(Immersion while walking your town)*
- **Iris Shaders** + **Complementary Reimagined** *(Optional vanilla+ lighting)*
- **Mouse Tweaks**, **AppleSkin**, **Xaero's World Map & Minimap** *(Great alongside RTS Command Mode)*

---

## How Unification Works in Code
Our mod defines clean NeoForge tags in `data/hearthandcrown/tags/item/`:
- `needs/tier1_food`, `needs/tier2_food`, `needs/tier3_food`, `needs/tier4_luxury_food`
- `needs/tavern_drink` (maps *Let's Do: Brewery*, *Vinery*, vanilla potions/milk)
- `workplace/smeltable_ore`, `workplace/lumber_log`, `workplace/apothecary_herb`
Any modpack item added to these tags is **automatically** recognized by haulers, cooks, markets, and villager cravings!
