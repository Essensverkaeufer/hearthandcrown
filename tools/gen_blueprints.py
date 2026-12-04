#!/usr/bin/env python3
"""Generates vanilla-style Minecraft 1.21.1 structure NBT blueprints for Hearth & Crown."""
import gzip
import os
import struct

DATA_VERSION = 3955  # Minecraft 1.21.1
OUT_DIR = os.path.join(
    os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
    "src", "main", "resources", "data", "hearthandcrown", "structure", "blueprints"
)

# Minimal big-endian NBT writer
TAG_END = 0
TAG_BYTE = 1
TAG_SHORT = 2
TAG_INT = 3
TAG_LONG = 4
TAG_FLOAT = 5
TAG_DOUBLE = 6
TAG_BYTE_ARRAY = 7
TAG_STRING = 8
TAG_LIST = 9
TAG_COMPOUND = 10
TAG_INT_ARRAY = 11

def enc_str(s):
    b = s.encode("utf-8")
    return struct.pack(">H", len(b)) + b

def enc_named(tag_type, name, payload):
    return bytes([tag_type]) + enc_str(name) + payload

def enc_int(v):
    return struct.pack(">i", v)

def enc_list(elem_type, items):
    out = bytearray([elem_type]) + struct.pack(">i", len(items))
    for it in items:
        out.extend(it)
    return bytes(out)

def enc_compound(fields):
    out = bytearray()
    for t, k, v in fields:
        out.extend(enc_named(t, k, v))
    out.append(TAG_END)
    return bytes(out)

def write_structure_nbt(path, size_xyz, blocks_dict):
    # blocks_dict: {(x,y,z): (block_name, {prop: val})}
    palette = []
    palette_idx = {}
    block_entries = []

    for (x, y, z), (name, props) in sorted(blocks_dict.items()):
        key = (name, tuple(sorted(props.items())))
        if key not in palette_idx:
            palette_idx[key] = len(palette)
            p_fields = [(TAG_STRING, "Name", enc_str(name))]
            if props:
                prop_fields = [(TAG_STRING, pk, enc_str(pv)) for pk, pv in sorted(props.items())]
                p_fields.append((TAG_COMPOUND, "Properties", enc_compound(prop_fields)))
            palette.append(enc_compound(p_fields))

        pos_list = enc_list(TAG_INT, [enc_int(x), enc_int(y), enc_int(z)])
        block_entries.append(enc_compound([
            (TAG_LIST, "pos", pos_list),
            (TAG_INT, "state", enc_int(palette_idx[key]))
        ]))

    root = enc_compound([
        (TAG_INT, "DataVersion", enc_int(DATA_VERSION)),
        (TAG_LIST, "size", enc_list(TAG_INT, [enc_int(size_xyz[0]), enc_int(size_xyz[1]), enc_int(size_xyz[2])])),
        (TAG_LIST, "palette", enc_list(TAG_COMPOUND, palette)),
        (TAG_LIST, "blocks", enc_list(TAG_COMPOUND, block_entries)),
        (TAG_LIST, "entities", enc_list(TAG_COMPOUND, []))
    ])
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with gzip.open(path, "wb") as f:
        f.write(bytes([TAG_COMPOUND]) + enc_str("") + root)

def blk(name, **props):
    return (name, props)

def enclosed_shell(w, h, d, floor_blk, wall_blk, corner_blk, roof_blk, sign_type):
    b = {}
    for x in range(w):
        for z in range(d):
            b[(x, 0, z)] = floor_blk
            edge = (x == 0 or z == 0 or x == w - 1 or z == d - 1)
            corner = (x in (0, w - 1) and z in (0, d - 1))
            if edge:
                for y in range(1, h - 1):
                    # Door opening at south/north front (z == 0, center x)
                    if z == 0 and x == w // 2 and y in (1, 2):
                        continue
                    if corner:
                        b[(x, y, z)] = corner_blk
                    elif y == 1:
                        b[(x, y, z)] = blk("minecraft:cobblestone")
                    elif y == 2 and (x == w // 2 and z == d - 1 or z == d // 2 and x in (0, w - 1)):
                        b[(x, y, z)] = blk("minecraft:glass_pane")
                    else:
                        b[(x, y, z)] = wall_blk
            b[(x, h - 1, z)] = roof_blk
    # Door & torch
    b[(w // 2, 1, 0)] = blk("minecraft:oak_door", facing="south", half="lower", hinge="left")
    b[(w // 2, 2, 0)] = blk("minecraft:oak_door", facing="south", half="upper", hinge="left")
    b[(w // 2, 2, 1)] = blk("minecraft:torch")
    # Room sign inside at (1, 2, 1)
    b[(1, 2, 1)] = blk(f"hearthandcrown:room_sign_{sign_type}", facing="south")
    return b

def gen_all():
    # 1. Peasant Cottage (7x6x7, HOUSE_TIER_1, 2 beds)
    b = enclosed_shell(7, 6, 7, blk("minecraft:cobblestone"), blk("minecraft:oak_planks"),
                       blk("minecraft:oak_log"), blk("minecraft:spruce_planks"), "house_tier_1")
    b[(2, 1, 5)] = blk("minecraft:red_bed", facing="south", part="foot")
    b[(4, 1, 5)] = blk("minecraft:blue_bed", facing="south", part="foot")
    write_structure_nbt(os.path.join(OUT_DIR, "peasant_cottage.nbt"), (7, 6, 7), b)

    # 2. Artisan Townhouse (9x7x9, HOUSE_TIER_2, 2 beds + crafting table)
    b = enclosed_shell(9, 7, 9, blk("minecraft:stone_bricks"), blk("minecraft:oak_planks"),
                       blk("minecraft:spruce_log"), blk("minecraft:dark_oak_planks"), "house_tier_2")
    b[(2, 1, 7)] = blk("minecraft:red_bed", facing="south", part="foot")
    b[(6, 1, 7)] = blk("minecraft:white_bed", facing="south", part="foot")
    b[(7, 1, 2)] = blk("minecraft:crafting_table")
    write_structure_nbt(os.path.join(OUT_DIR, "artisan_townhouse.nbt"), (9, 7, 9), b)

    # 3. Stone Bakery (9x6x9, BAKERY: furnace + crafting_table + barrel)
    b = enclosed_shell(9, 6, 9, blk("minecraft:stone_bricks"), blk("minecraft:cobblestone"),
                       blk("minecraft:oak_log"), blk("minecraft:spruce_planks"), "bakery")
    b[(2, 1, 7)] = blk("minecraft:furnace", facing="north")
    b[(4, 1, 7)] = blk("minecraft:crafting_table")
    b[(6, 1, 7)] = blk("minecraft:barrel", facing="north")
    write_structure_nbt(os.path.join(OUT_DIR, "stone_bakery.nbt"), (9, 6, 9), b)

    # 4. Blacksmith Smithy (10x6x9, SMITHY: blast_furnace + anvil + grindstone)
    b = enclosed_shell(10, 6, 9, blk("minecraft:cobblestone"), blk("minecraft:stone_bricks"),
                       blk("minecraft:spruce_log"), blk("minecraft:deepslate_bricks"), "smithy")
    b[(2, 1, 7)] = blk("minecraft:blast_furnace", facing="north")
    b[(4, 1, 7)] = blk("minecraft:anvil", facing="north")
    b[(6, 1, 7)] = blk("minecraft:grindstone", face="floor", facing="north")
    write_structure_nbt(os.path.join(OUT_DIR, "blacksmith_smithy.nbt"), (10, 6, 9), b)

    # 5. Village Warehouse (11x6x11, WAREHOUSE: 2 barrels + 2 chests)
    b = enclosed_shell(11, 6, 11, blk("minecraft:cobblestone"), blk("minecraft:spruce_planks"),
                       blk("minecraft:oak_log"), blk("minecraft:oak_planks"), "warehouse")
    b[(2, 1, 9)] = blk("minecraft:barrel", facing="north")
    b[(3, 1, 9)] = blk("minecraft:barrel", facing="north")
    b[(7, 1, 9)] = blk("minecraft:chest", facing="north")
    b[(8, 1, 9)] = blk("minecraft:chest", facing="north")
    write_structure_nbt(os.path.join(OUT_DIR, "village_warehouse.nbt"), (11, 6, 11), b)

    # 6. Starter Farm Plot (9x4x9, FARM: composter + farmland + water + fence + room_sign_farm)
    b = {}
    for x in range(9):
        for z in range(9):
            if x in (0, 8) or z in (0, 8):
                if not (x == 4 and z == 0):
                    b[(x, 1, z)] = blk("minecraft:oak_fence")
                b[(x, 0, z)] = blk("minecraft:grass_block")
            elif x == 4 and z == 4:
                b[(x, 0, z)] = blk("minecraft:water")
            else:
                b[(x, 0, z)] = blk("minecraft:farmland", moisture="7")
    b[(2, 1, 1)] = blk("minecraft:composter")
    b[(4, 1, 1)] = blk("hearthandcrown:room_sign_farm", facing="south")
    write_structure_nbt(os.path.join(OUT_DIR, "farm_plot.nbt"), (9, 4, 9), b)

    # 7. Burgher Residence (11x8x11, HOUSE_TIER_3: 2 beds + 1 chest + 2 bookshelves)
    b = enclosed_shell(11, 8, 11, blk("minecraft:stone_bricks"), blk("minecraft:oak_planks"),
                       blk("minecraft:dark_oak_log"), blk("minecraft:dark_oak_planks"), "house_tier_3")
    b[(2, 1, 9)] = blk("minecraft:red_bed", facing="south", part="foot")
    b[(4, 1, 9)] = blk("minecraft:blue_bed", facing="south", part="foot")
    b[(8, 1, 9)] = blk("minecraft:chest", facing="north")
    b[(9, 1, 2)] = blk("minecraft:bookshelf")
    b[(9, 1, 3)] = blk("minecraft:bookshelf")
    write_structure_nbt(os.path.join(OUT_DIR, "burgher_residence.nbt"), (11, 8, 11), b)

    # 8. Noble Manor (17x9x15, MANOR: 3 beds + 4 bookshelves + 1 lectern, interior >= 48)
    b = enclosed_shell(17, 9, 15, blk("minecraft:polished_andesite"), blk("minecraft:stone_bricks"),
                       blk("minecraft:dark_oak_log"), blk("minecraft:dark_oak_planks"), "manor")
    b[(2, 1, 13)] = blk("minecraft:red_bed", facing="south", part="foot")
    b[(4, 1, 13)] = blk("minecraft:white_bed", facing="south", part="foot")
    b[(6, 1, 13)] = blk("minecraft:blue_bed", facing="south", part="foot")
    b[(14, 1, 2)] = blk("minecraft:bookshelf")
    b[(14, 1, 3)] = blk("minecraft:bookshelf")
    b[(14, 1, 4)] = blk("minecraft:bookshelf")
    b[(14, 1, 5)] = blk("minecraft:bookshelf")
    b[(14, 1, 13)] = blk("minecraft:lectern", facing="west")
    write_structure_nbt(os.path.join(OUT_DIR, "noble_manor.nbt"), (17, 9, 15), b)

    # 9. Market Stall (7x5x7, MARKET: 2 barrels + 4 wool canopy)
    b = enclosed_shell(7, 5, 7, blk("minecraft:cobblestone"), blk("minecraft:oak_planks"),
                       blk("minecraft:oak_log"), blk("minecraft:red_wool"), "market")
    b[(2, 1, 5)] = blk("minecraft:barrel", facing="north")
    b[(4, 1, 5)] = blk("minecraft:barrel", facing="north")
    b[(2, 4, 2)] = blk("minecraft:white_wool")
    b[(3, 4, 2)] = blk("minecraft:white_wool")
    write_structure_nbt(os.path.join(OUT_DIR, "market_square.nbt"), (7, 5, 7), b)

    # 10. Windmill (9x9x9, MILL: 1 grindstone + 2 hay bales)
    b = enclosed_shell(9, 9, 9, blk("minecraft:cobblestone"), blk("minecraft:oak_planks"),
                       blk("minecraft:spruce_log"), blk("minecraft:spruce_planks"), "mill")
    b[(2, 1, 7)] = blk("minecraft:grindstone", face="floor", facing="north")
    b[(6, 1, 7)] = blk("minecraft:hay_block", axis="y")
    b[(7, 1, 7)] = blk("minecraft:hay_block", axis="y")
    write_structure_nbt(os.path.join(OUT_DIR, "wind_mill.nbt"), (9, 9, 9), b)

    # 11. Riverside Sawmill (9x6x9, SAWMILL: 1 stonecutter + 1 chest)
    b = enclosed_shell(9, 6, 9, blk("minecraft:cobblestone"), blk("minecraft:spruce_planks"),
                       blk("minecraft:oak_log"), blk("minecraft:oak_planks"), "sawmill")
    b[(2, 1, 7)] = blk("minecraft:stonecutter", facing="north")
    b[(6, 1, 7)] = blk("minecraft:chest", facing="north")
    write_structure_nbt(os.path.join(OUT_DIR, "riverside_sawmill.nbt"), (9, 6, 9), b)

    # 12. Oak & Flagon Tavern (13x8x11, TAVERN: 3 barrels + 1 campfire)
    b = enclosed_shell(13, 8, 11, blk("minecraft:stone_bricks"), blk("minecraft:oak_planks"),
                       blk("minecraft:spruce_log"), blk("minecraft:dark_oak_planks"), "tavern")
    b[(2, 1, 9)] = blk("minecraft:barrel", facing="north")
    b[(3, 1, 9)] = blk("minecraft:barrel", facing="north")
    b[(4, 1, 9)] = blk("minecraft:barrel", facing="north")
    b[(9, 1, 9)] = blk("minecraft:campfire", lit="true")
    write_structure_nbt(os.path.join(OUT_DIR, "oak_tavern.nbt"), (13, 8, 11), b)

    # 13. Herbalist Apothecary (9x7x9, APOTHECARY: 1 brewing_stand + 1 cauldron)
    b = enclosed_shell(9, 7, 9, blk("minecraft:stone_bricks"), blk("minecraft:birch_planks"),
                       blk("minecraft:spruce_log"), blk("minecraft:dark_oak_planks"), "apothecary")
    b[(2, 1, 7)] = blk("minecraft:brewing_stand")
    b[(6, 1, 7)] = blk("minecraft:cauldron")
    write_structure_nbt(os.path.join(OUT_DIR, "herbalist_apothecary.nbt"), (9, 7, 9), b)

    # 14. Guard Barracks (13x8x11, BARRACKS: 2 beds + 1 grindstone)
    b = enclosed_shell(13, 8, 11, blk("minecraft:cobblestone"), blk("minecraft:stone_bricks"),
                       blk("minecraft:spruce_log"), blk("minecraft:deepslate_bricks"), "barracks")
    b[(2, 1, 9)] = blk("minecraft:red_bed", facing="south", part="foot")
    b[(4, 1, 9)] = blk("minecraft:red_bed", facing="south", part="foot")
    b[(10, 1, 9)] = blk("minecraft:grindstone", face="floor", facing="north")
    write_structure_nbt(os.path.join(OUT_DIR, "guard_barracks.nbt"), (13, 8, 11), b)

    # 15. Stone Chapel (11x9x15, CHAPEL: 1 lectern + 2 candles)
    b = enclosed_shell(11, 9, 15, blk("minecraft:polished_andesite"), blk("minecraft:stone_bricks"),
                       blk("minecraft:oak_log"), blk("minecraft:spruce_planks"), "chapel")
    b[(5, 1, 12)] = blk("minecraft:lectern", facing="south")
    b[(3, 1, 12)] = blk("minecraft:candle", candles="1", lit="true")
    b[(7, 1, 12)] = blk("minecraft:candle", candles="1", lit="true")
    write_structure_nbt(os.path.join(OUT_DIR, "stone_chapel.nbt"), (11, 9, 15), b)

    # 16. Town Hall (15x9x15, TOWN_HALL: 1 lectern + 1 bell)
    b = enclosed_shell(15, 9, 15, blk("minecraft:stone_bricks"), blk("minecraft:oak_planks"),
                       blk("minecraft:dark_oak_log"), blk("minecraft:dark_oak_planks"), "town_hall")
    b[(5, 1, 12)] = blk("minecraft:lectern", facing="south")
    b[(9, 2, 12)] = blk("minecraft:bell", attachment="floor", facing="south")
    write_structure_nbt(os.path.join(OUT_DIR, "town_hall.nbt"), (15, 9, 15), b)

    print(f"Generated 16 blueprint NBTs in {OUT_DIR}")

if __name__ == "__main__":
    gen_all()
