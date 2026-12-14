"""Generate two original 32 px inventory textures with opaque, stepped edges."""
from pathlib import Path
from PIL import Image, ImageDraw

ITEM = Path(__file__).resolve().parents[1] / "src/main/resources/assets/frieren_magic/textures/item"


def book(name, palette, emblem):
    im = Image.new("RGBA", (32, 32))
    draw = ImageDraw.Draw(im)
    colors = ["#" + c for c in palette.split()]
    ink, shadow, hide, light, edge, gold, shine, paper, jewel = colors

    def shape(points, fill, border=ink):
        draw.polygon(points, fill=fill, outline=border)

    # Offset covers, page block and bevelled spine.
    shape([(3, 24), (8, 5), (26, 3), (29, 6), (24, 28), (5, 30), (3, 28)], shadow)
    shape([(4, 25), (25, 4), (28, 5), (23, 26), (5, 28)], edge)
    draw.line([(5, 26), (22, 24), (26, 6)], paper, 2)
    draw.line([(6, 27), (21, 25)], shine)
    shape([(7, 5), (9, 3), (26, 1), (21, 23), (3, 25)], hide)
    draw.line([(9, 4), (25, 2), (21, 21)], light)
    draw.line([(5, 23), (20, 21)], shadow)
    shape([(7, 5), (11, 3), (6, 24), (3, 25)], shadow)
    draw.line([(8, 5), (4, 22)], light)
    for x, y in [(7, 7), (5, 18)]:
        draw.line([(x, y + 1), (x + 3, y + 1)], edge)
        draw.line([(x, y), (x + 3, y)], gold)
    for x, y, d in [(12, 6, 1), (20, 20, -1), (9, 21, 1), (23, 4, -1)]:
        draw.line([(x, y), (x + 2*d, y)], gold)
        draw.point((x, y), shine)
    shape([(8, 26), (12, 26), (11, 31), (9, 29), (7, 31)], jewel)
    for y, row in enumerate(emblem):
        for x, mark in enumerate(row):
            if mark != '.':
                draw.point((10 + x, y + 7), colors[int(mark)])
    im.save(ITEM / f"grimoire_{name}.png")


book("lost_accessories", "151323 123036 1b555c 368281 926035 e6a64e fff2b0 f8d399 72fff2", [
    ".......6.....", ".....6886....", "..6..5865....", ".686.05555...",
    "..6.65...55..", "...65.....54.", "...6......54.", "...54.....54.",
    "...55....65..", "....555555...", ".....4444....", ".8.........8."])
book("staff_repair", "201321 481e2a 853725 b9582c 93532b f7af44 fff1bd ffd7a6 a3ef9b", [
    ".........55..", "........564..", "..8....564...", ".868..554....",
    "..8...6...8..", "....66666....", ".....65......", "....54...6...",
    "...54...656..", "..54.....6...", ".54..........", ".4..........."])
