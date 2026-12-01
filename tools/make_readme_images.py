#!/usr/bin/env python3
"""Build the pictures used by README.md straight from the card renderer (tools/card_render.py)."""
import os
import sys

from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, "tools"))
from card_render import CREAM, Fonts, background, draw_card, front_page, sheet_page  # noqa: E402
from cards_data import ROLES  # noqa: E402

OUT = os.path.join(ROOT, "docs", "images")
FONTS = Fonts()


def role_by_key(key):
    """Role dictionary of a RoleType name."""
    return next(role for role in ROLES if role["key"] == key)


def gallery():
    """Every card in one picture (same look as the reference overview)."""
    cols, card_w, card_h, gap = 6, 210, 290, 14
    rows = (len(ROLES) + cols - 1) // cols
    width, height = cols * (card_w + gap) + gap, 110 + rows * (card_h + gap) + gap
    sheet = background(width, height)
    draw = ImageDraw.Draw(sheet)
    draw.text((width / 2, 56), "NO GAME NO LIFE", font=FONTS.get("serif", 64), fill=CREAM, anchor="mm")
    base = sheet.convert("RGBA")
    for index, role in enumerate(ROLES):
        row, col = divmod(index, cols)
        in_row = cols if (row + 1) * cols <= len(ROLES) else len(ROLES) - row * cols
        x0 = gap + (cols - in_row) * (card_w + gap) // 2 + col * (card_w + gap)
        base.alpha_composite(draw_card(role, FONTS, card_w * 2, card_h * 2).resize((card_w, card_h), Image.LANCZOS),
                             (x0, 110 + gap + row * (card_h + gap)))
    base.convert("RGB").save(os.path.join(OUT, "cards-gallery.png"), optimize=True)


def example(key):
    """The powers sheet of one role."""
    sheet_page(role_by_key(key), FONTS).resize((1600, 800), Image.LANCZOS).save(os.path.join(OUT, "card-example.png"), optimize=True)


def mockup(key):
    """Approximate look of the popup in game: a 6-row chest GUI with the sheet drawn over it (GUI scale 3)."""
    scale = 3
    gui = Image.new("RGB", (176 * scale, 222 * scale), (198, 198, 198))
    draw = ImageDraw.Draw(gui)
    draw.rectangle([0, 0, gui.width - 1, gui.height - 1], outline=(55, 55, 55), width=scale * 2)
    for row in range(6):
        for col in range(9):
            x, y = (7 + col * 18) * scale, (17 + row * 18) * scale
            draw.rectangle([x, y, x + 16 * scale, y + 16 * scale], fill=(139, 139, 139))
    shown = sheet_page(role_by_key(key), FONTS).resize((400 * scale, 200 * scale), Image.LANCZOS)
    canvas = Image.new("RGB", (shown.width + 40, gui.height + 40), (30, 30, 38))
    gui_x, gui_y = (canvas.width - gui.width) // 2, 20
    canvas.paste(gui, (gui_x, gui_y))
    canvas.paste(shown, (gui_x + (gui.width - shown.width) // 2, gui_y + 11 * scale))
    canvas.save(os.path.join(OUT, "popup-mockup.png"), optimize=True)


def front_example(key):
    """The front card of one role."""
    front_page(role_by_key(key), FONTS, 1024).resize((560, 560), Image.LANCZOS).save(os.path.join(OUT, "card-front.png"), optimize=True)


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    gallery()
    example("SORA")
    front_example("SORA")
    mockup("SORA")
    print("Images written to", OUT)
