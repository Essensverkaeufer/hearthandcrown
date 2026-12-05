"""Draws the citizen tier marks worn over the profession outfit (64x64, vanilla villager UV).

Run from the repo root:  python tools/gen_tier_marks.py
Robe ("jacket") box: texOffs(0,38), 8 wide x 18 tall x 6 deep. Faces in the texture:
  top (6..13, 38..43), right (0..5, 44..61), front (6..13, 44..61), left (14..19, 44..61), back (20..27, 44..61).
"""
import os

from PIL import Image

OUT = "src/main/resources/assets/hearthandcrown/textures/entity/villager/tier"
BROWN, BROWN_D = (110, 70, 38, 255), (78, 48, 24, 255)
GOLD, GOLD_D = (236, 192, 64, 255), (182, 138, 30, 255)
BLUE, BLUE_D = (54, 92, 168, 255), (34, 62, 122, 255)
PURPLE, PURPLE_D = (106, 46, 132, 255), (74, 28, 96, 255)

FRONT = (6, 44)
BACK = (20, 44)
RIGHT = (0, 44)
LEFT = (14, 44)


def rect(img, x0, y0, w, h, c):
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            img.putpixel((x, y), c)


def belt(img, row=6):
    """A belt all around the waist (two rows) with a buckle in front."""
    for (x0, w) in ((FRONT[0], 8), (BACK[0], 8), (RIGHT[0], 6), (LEFT[0], 6)):
        rect(img, x0, 44 + row, w, 1, BROWN)
        rect(img, x0, 44 + row + 1, w, 1, BROWN_D)
    rect(img, FRONT[0] + 3, 44 + row, 2, 2, GOLD)


def artisan():
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    belt(img)
    return img


def burgher():
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    belt(img)
    # diagonal sash across the front, shoulder to hip
    for i in range(8):
        x = FRONT[0] + i
        rect(img, x, 44 + i, 1, 2, BLUE if i % 3 else BLUE_D)
    return img


def noble():
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    # cloak: back and both sides, gold hem
    for (x0, w) in ((BACK[0], 8), (RIGHT[0], 6), (LEFT[0], 6)):
        rect(img, x0, 44, w, 18, PURPLE)
        for y in range(44, 62, 3):
            rect(img, x0, y, w, 1, PURPLE_D)
        rect(img, x0, 60, w, 2, GOLD)
    # gold collar on the shoulders (top face) and the top of the front
    rect(img, 6, 38, 8, 2, GOLD)
    rect(img, FRONT[0], 44, 8, 1, GOLD_D)
    rect(img, FRONT[0] + 3, 45, 2, 1, GOLD)
    return img


def main():
    os.makedirs(OUT, exist_ok=True)
    for name, fn in (("artisan", artisan), ("burgher", burgher), ("noble", noble)):
        fn().save(os.path.join(OUT, name + ".png"))
        print("drew tier", name)


if __name__ == "__main__":
    main()
