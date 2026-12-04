"""Draws extra thought-bubble icons on the existing bubble (attention.png minus its '!').

Run from the repo root:  python tools/gen_thought_icons.py
"""
from PIL import Image

DIR = "src/main/resources/assets/hearthandcrown/textures/entity/thought/"
CREAM = (250, 246, 234, 255)

GLYPHS = {
    # Green tonic bottle: the villager is ill.
    "sick": ({"o": (40, 64, 40), "c": (150, 110, 70), "g": (96, 176, 72), "G": (136, 210, 100), "w": (230, 250, 230)}, [
        "......cc......",
        "......oo......",
        ".....oGGo.....",
        "....oGwggo....",
        "....oGgggo....",
        "....oggggo....",
        ".....oooo.....",
    ]),
    # Flame: fire nearby.
    "alarm": ({"r": (210, 40, 24), "o": (240, 120, 24), "y": (255, 214, 64)}, [
        "......r.......",
        ".....rr...r...",
        "....rror.rr...",
        "...rrooorrr...",
        "...rooyyoor...",
        "...royyyyor...",
        "....ryyyyr....",
        ".....rrrr.....",
    ]),
    # Storm cloud with a red bolt: the villager is angry at someone.
    "angry": ({"k": (70, 70, 84), "K": (110, 110, 124), "r": (220, 36, 28)}, [
        "....KKKK......",
        "..KKkkkkKK....",
        ".KkkkkkkkkKK..",
        ".KkkkkkkkkkkK.",
        "..KKKrrKKKKK..",
        ".....rr.......",
        "....rr........",
        "....r.........",
    ]),
}


def main():
    base = Image.open(DIR + "attention.png").convert("RGBA")
    # Erase the red '!' glyph: anything strongly red inside the bubble becomes bubble cream.
    for y in range(16):
        for x in range(16):
            r, g, b, a = base.getpixel((x, y))
            if a and r > 180 and g < 80:
                base.putpixel((x, y), CREAM)
    for name, (palette, rows) in GLYPHS.items():
        img = base.copy()
        top = 2 + (8 - len(rows)) // 2
        for dy, row in enumerate(rows):
            for dx, ch in enumerate(row):
                if ch != ".":
                    img.putpixel((1 + dx, top + dy), palette[ch] + (255,))
        img.save(DIR + name + ".png")
        print("drew", name)


if __name__ == "__main__":
    main()
