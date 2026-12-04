"""Draws the 4 villager hair overlays (64x64, vanilla villager UV layout).

Run from the repo root:  python tools/gen_hair_textures.py
Head box: texOffs(0,0), 8 wide x 10 tall x 8 deep. Faces in the texture:
  top (8..15, 0..7), right (0..7, 8..17), front (8..15, 8..17), left (16..23, 8..17), back (24..31, 8..17).
Everything else stays transparent, so only the hair is drawn over the base skin.
"""
import os
import random

from PIL import Image

OUT = "src/main/resources/assets/hearthandcrown/textures/entity/villager/hair"

# (base, dark, light) colours, side rows, back rows, front fringe rows
STYLES = [
    ((92, 60, 34), (66, 42, 24), (118, 80, 48), 3, 4, 1),     # 0 short dark brown
    ((40, 34, 32), (24, 20, 20), (62, 54, 50), 4, 7, 2),      # 1 long black
    ((214, 176, 92), (176, 138, 64), (238, 210, 130), 3, 5, 1),  # 2 blond, medium
    ((176, 82, 40), (138, 60, 28), (206, 112, 62), 2, 3, 2),  # 3 ginger, short with fringe
]


def shade(rng, base, dark, light):
    r = rng.random()
    return (dark if r < 0.22 else light if r > 0.85 else base) + (255,)


def fill(img, rng, x0, y0, w, h, colors):
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            img.putpixel((x, y), shade(rng, *colors))


def main():
    os.makedirs(OUT, exist_ok=True)
    for n, (base, dark, light, side, back, fringe) in enumerate(STYLES):
        rng = random.Random(1000 + n)
        colors = (base, dark, light)
        img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
        fill(img, rng, 8, 0, 8, 8, colors)          # top
        fill(img, rng, 0, 8, 8, side, colors)       # right side
        fill(img, rng, 16, 8, 8, side, colors)      # left side
        fill(img, rng, 24, 8, 8, back, colors)      # back
        fill(img, rng, 8, 8, 8, fringe, colors)     # front fringe
        # leave the ear/temple area free on the front edge of the sides
        for y in range(8, 8 + side):
            img.putpixel((0, y), (0, 0, 0, 0)) if side > 3 else None
        img.save(os.path.join(OUT, f"{n}.png"))
        print("drew hair", n)


if __name__ == "__main__":
    main()
