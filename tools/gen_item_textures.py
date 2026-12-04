"""Draws 16x16 vanilla-style item textures for Hearth & Crown production items.

Run from the repo root:  python tools/gen_item_textures.py
Each sprite is a 16-row grid; every character maps to a palette colour ('.' = transparent).
"""
import json
import os

from PIL import Image

OUT_TEX = "src/main/resources/assets/hearthandcrown/textures/item"
OUT_MODEL = "src/main/resources/assets/hearthandcrown/models/item"

SPRITES = {
    # Linen sack of flour, tied at the top, a little flour spilling out.
    "flour": ({
        "o": (74, 55, 36), "s": (196, 178, 140), "S": (226, 212, 180), "d": (156, 136, 100),
        "t": (120, 84, 50), "w": (246, 244, 236),
    }, [
        "................",
        "......tttt......",
        ".....otwwto.....",
        "......oSSo......",
        ".....oSSSSo.....",
        "....oSSSSSSo....",
        "...oSSSSSSSSo...",
        "...oSSsSSSsSo...",
        "..oSSSSSSSSSso..",
        "..oSSsSSSSSSso..",
        "..oSSSSSSsSSso..",
        "..osSSSSSSSsdo..",
        "..odsSSSSSSddo..",
        "...oddddddddo...",
        "....oooooooo....",
        "................",
    ]),
    # Round ball of dough with a floury top.
    "dough": ({
        "o": (138, 104, 62), "d": (214, 186, 136), "D": (236, 214, 170), "h": (250, 240, 214), "s": (190, 158, 110),
    }, [
        "................",
        "................",
        "................",
        "......oooo......",
        "....ooDhhDoo....",
        "...oDhhhhDDDo...",
        "..oDhhDDDDDDdo..",
        "..oDhDDDDDDDdo..",
        ".oDDDDDDDDDDdso.",
        ".oDDDDDDDDDddso.",
        ".odDDDDDDDdddso.",
        "..osddddddddso..",
        "...ossssssssso..",
        "....ooooooooo...",
        "................",
        "................",
    ]),
    # Squared oak beam, diagonal, end grain visible.
    "oak_beam": ({
        "o": (72, 52, 28), "p": (162, 130, 78), "P": (184, 148, 92), "g": (128, 98, 56), "e": (198, 166, 108),
    }, [
        "................",
        "...........ooo..",
        "..........oeeeo.",
        ".........oePgeo.",
        "........oPpgepo.",
        ".......oPpgPpo..",
        "......oPpgPpo...",
        ".....oPpgPpo....",
        "....oPpgPpo.....",
        "...oPpgPpo......",
        "..oPpgPpo.......",
        ".oPpgPpo........",
        ".oPgPpo.........",
        ".oggpo..........",
        "..ooo...........",
        "................",
    ]),
    # Small glass bottle of green herbal tincture with a cork and a leaf.
    "herbal_remedy": ({
        "o": (40, 52, 44), "c": (150, 110, 70), "C": (116, 82, 50), "g": (210, 232, 236), "G": (168, 196, 204),
        "l": (78, 160, 64), "L": (112, 196, 84), "d": (52, 112, 46), "w": (255, 255, 255),
    }, [
        "................",
        "......occo......",
        "......oCco.Ld...",
        "......oggo.Ld...",
        "......oggo..d...",
        ".....oggGGo.....",
        "....oGgwgGGo....",
        "...oGgwLLLLGo...",
        "...oGgLLLLLGo...",
        "...oGLLLlLLGo...",
        "...oGLLlLLLGo...",
        "...oGLlLLLdGo...",
        "...oGdLLLddGo...",
        "....oGdddddo....",
        ".....ooooooo....",
        "................",
    ]),
    # Gold signet ring set with a faceted emerald.
    "mayors_signet": ({
        "o": (92, 64, 16), "g": (218, 174, 42), "G": (250, 218, 94), "d": (164, 120, 22),
        "e": (42, 188, 92), "E": (124, 240, 152), "s": (18, 124, 56),
    }, [
        "................",
        "................",
        "......oooo......",
        "....ooGEEGo.....",
        "...oGeEEEEeo....",
        "...oGeEssEeo....",
        "..oGgoooooGgo...",
        "..oGgo...oGgo...",
        "..ogdo...odgo...",
        "..ogdo...odgo...",
        "...ogdo.odgo....",
        "...ooddddgoo....",
        "....ooodddo.....",
        "......oooo......",
        "................",
        "................",
    ]),
    # Gold band with a diamond on top.
    "promise_ring": ({
        "o": (92, 64, 10), "g": (232, 184, 48), "G": (255, 226, 120), "d": (40, 140, 160), "D": (120, 236, 240),
        "w": (255, 255, 255),
    }, [
        "................",
        "......oooo......",
        ".....oDwDdo.....",
        ".....odDDdo.....",
        "......oddo......",
        ".....ogGGgo.....",
        "....ogo..ogo....",
        "...ogo....ogo...",
        "...oGo....ogo...",
        "...oGo....ogo...",
        "...ogo....ogo...",
        "....ogo..ogo....",
        ".....oggggo.....",
        "......oooo......",
        "................",
        "................",
    ]),
}


def draw(name, palette, rows):
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), name
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x, y), palette[ch] + (255,))
    img.save(os.path.join(OUT_TEX, name + ".png"))
    with open(os.path.join(OUT_MODEL, name + ".json"), "w", encoding="utf-8") as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"hearthandcrown:item/{name}"}}, f, indent=2)
        f.write("\n")


if __name__ == "__main__":
    os.makedirs(OUT_TEX, exist_ok=True)
    os.makedirs(OUT_MODEL, exist_ok=True)
    for name, (palette, rows) in SPRITES.items():
        draw(name, palette, rows)
        print("drew", name)
