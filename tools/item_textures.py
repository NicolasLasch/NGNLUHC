# -*- coding: utf-8 -*-
"""Item textures and models of the resource pack (rock-paper-scissors icons).

Minecraft 1.21.4 reads an *item definition* assets/<namespace>/items/<id>.json that points to a model;
the plugin sets the data component "item_model" = ngnl:<id> on the item (see RockPaperScissorsGame).
Players without the pack never get the component, so they see the vanilla fallback item.
"""
import json
import math
import os

from PIL import Image, ImageDraw, ImageFilter

OUTLINE = (43, 36, 51, 255)
SIZE = 128          # final texture size
SUPER = 4           # supersampling factor
S = SIZE * SUPER


def new_canvas():
    """Transparent supersampled canvas."""
    return Image.new("RGBA", (S, S), (0, 0, 0, 0))


def finish(image):
    """Downscale a supersampled canvas to the final texture."""
    return image.resize((SIZE, SIZE), Image.LANCZOS)


def with_shadow(image):
    """Soft drop shadow below the drawing."""
    shadow = Image.new("RGBA", image.size, (0, 0, 0, 0))
    alpha = image.getchannel("A").point(lambda v: 90 if v > 0 else 0)
    shadow.putalpha(alpha)
    shadow = shadow.filter(ImageFilter.GaussianBlur(S * 0.012))
    base = Image.new("RGBA", image.size, (0, 0, 0, 0))
    base.alpha_composite(shadow, (0, int(S * 0.025)))
    base.alpha_composite(image)
    return base


def draw_rock():
    """A grey boulder with a highlight and a few cracks."""
    image = new_canvas()
    draw = ImageDraw.Draw(image)
    points = [(0.18, 0.62), (0.22, 0.42), (0.36, 0.26), (0.55, 0.20), (0.74, 0.30), (0.84, 0.50), (0.80, 0.70),
              (0.64, 0.82), (0.36, 0.84), (0.22, 0.76)]
    polygon = [(x * S, y * S) for x, y in points]
    draw.polygon(polygon, fill=(128, 128, 140, 255))
    # light top-left facets and dark bottom-right facets
    draw.polygon([polygon[1], polygon[2], polygon[3], (0.50 * S, 0.45 * S), (0.30 * S, 0.55 * S)], fill=(170, 170, 182, 255))
    draw.polygon([polygon[3], polygon[4], polygon[5], (0.62 * S, 0.50 * S)], fill=(150, 150, 163, 255))
    draw.polygon([polygon[6], polygon[7], polygon[8], (0.52 * S, 0.62 * S), (0.70 * S, 0.58 * S)], fill=(92, 92, 104, 255))
    draw.polygon([polygon[8], polygon[9], polygon[0], (0.36 * S, 0.64 * S)], fill=(106, 106, 118, 255))
    for a, b in (((0.50, 0.45), (0.56, 0.58)), ((0.56, 0.58), (0.50, 0.70)), ((0.30, 0.55), (0.38, 0.62))):
        draw.line([(a[0] * S, a[1] * S), (b[0] * S, b[1] * S)], fill=(70, 70, 82, 255), width=int(S * 0.012))
    draw.ellipse([0.34 * S, 0.30 * S, 0.46 * S, 0.36 * S], fill=(215, 215, 228, 255))
    draw.line(polygon + [polygon[0]], fill=OUTLINE, width=int(S * 0.022), joint="curve")
    return finish(with_shadow(image))


def draw_paper():
    """A sheet of paper with a folded corner and lines of text."""
    image = new_canvas()
    draw = ImageDraw.Draw(image)
    left, top, right, bottom = 0.24 * S, 0.14 * S, 0.76 * S, 0.86 * S
    fold = 0.16 * S
    sheet = [(left, top), (right - fold, top), (right, top + fold), (right, bottom), (left, bottom)]
    draw.polygon(sheet, fill=(250, 248, 240, 255))
    draw.polygon([(right - fold, top), (right, top + fold), (right - fold, top + fold)], fill=(214, 208, 192, 255))
    for i in range(6):
        y = top + 0.22 * S + i * 0.085 * S
        end = right - 0.08 * S - (0.10 * S if i in (2, 5) else 0)
        draw.rounded_rectangle([left + 0.07 * S, y, end, y + 0.025 * S], radius=int(S * 0.01), fill=(120, 150, 210, 255))
    draw.rectangle([left + 0.07 * S, top + 0.07 * S, left + 0.32 * S, top + 0.11 * S], fill=(230, 110, 110, 255))
    draw.line(sheet + [sheet[0]], fill=OUTLINE, width=int(S * 0.022), joint="curve")
    draw.line([(right - fold, top), (right - fold, top + fold), (right, top + fold)], fill=OUTLINE, width=int(S * 0.016))
    return finish(with_shadow(image))


def blade(draw, pivot, angle, length, width, color):
    """One scissors blade: a long thin triangle-ish polygon from the pivot."""
    ca, sa = math.cos(angle), math.sin(angle)

    def pt(forward, side):
        return (pivot[0] + ca * forward - sa * side, pivot[1] + sa * forward + ca * side)

    polygon = [pt(-0.03 * S, -width), pt(length * 0.55, -width * 0.9), pt(length, 0), pt(length * 0.55, width * 0.35), pt(-0.03 * S, width * 0.6)]
    draw.polygon(polygon, fill=color)
    draw.line(polygon + [polygon[0]], fill=OUTLINE, width=int(S * 0.018), joint="curve")


def handle(draw, pivot, angle, color):
    """One handle ring behind the pivot."""
    ca, sa = math.cos(angle), math.sin(angle)
    cx, cy = pivot[0] - ca * 0.27 * S, pivot[1] - sa * 0.27 * S
    r = 0.13 * S
    draw.ellipse([cx - r, cy - r, cx + r, cy + r], outline=OUTLINE, width=int(S * 0.05))
    draw.ellipse([cx - r, cy - r, cx + r, cy + r], outline=color, width=int(S * 0.032))
    draw.line([(pivot[0], pivot[1]), (cx + ca * r, cy + sa * r)], fill=OUTLINE, width=int(S * 0.05))
    draw.line([(pivot[0], pivot[1]), (cx + ca * r, cy + sa * r)], fill=color, width=int(S * 0.03))


def draw_scissors():
    """Open scissors: two silver blades pointing to the top right, two red handles."""
    image = new_canvas()
    draw = ImageDraw.Draw(image)
    pivot = (0.52 * S, 0.50 * S)
    spread = math.radians(15)
    base = math.radians(-45)
    for sign in (-1, 1):
        handle(draw, pivot, base + sign * math.radians(26), (222, 70, 80, 255))
    for sign in (-1, 1):
        blade(draw, pivot, base + sign * spread, 0.52 * S, 0.075 * S, (205, 212, 224, 255) if sign < 0 else (178, 186, 202, 255))
    r = 0.035 * S
    draw.ellipse([pivot[0] - r, pivot[1] - r, pivot[0] + r, pivot[1] + r], fill=(240, 200, 90, 255), outline=OUTLINE, width=int(S * 0.012))
    return finish(with_shadow(image))


# ------------------------------------------------------------------ chess pieces (Mental Chess board)
PIECES = ["pawn", "rook", "knight", "bishop", "queen", "king"]


def _poly(draw, points, fill, outline, width):
    """Filled polygon (coordinates in 0..1) with an outline."""
    pts = [(x * S, y * S) for x, y in points]
    draw.polygon(pts, fill=fill)
    draw.line(pts + [pts[0]], fill=outline, width=width, joint="curve")


def draw_chess_piece(kind, white):
    """Silhouette of a chess piece: ivory with a dark outline for white, ink with a light outline for black."""
    fill = (247, 241, 226, 255) if white else (52, 48, 70, 255)
    shade_color = (205, 196, 176, 255) if white else (30, 27, 44, 255)
    outline = (36, 30, 46, 255) if white else (214, 206, 255, 255)
    width = int(S * 0.02)
    image = new_canvas()
    draw = ImageDraw.Draw(image)

    # common base
    _poly(draw, [(0.22, 0.90), (0.78, 0.90), (0.78, 0.80), (0.22, 0.80)], shade_color, outline, width)
    if kind == "pawn":
        _poly(draw, [(0.42, 0.42), (0.58, 0.42), (0.66, 0.80), (0.34, 0.80)], fill, outline, width)
        draw.ellipse([0.37 * S, 0.17 * S, 0.63 * S, 0.43 * S], fill=fill, outline=outline, width=width)
        _poly(draw, [(0.32, 0.50), (0.68, 0.50), (0.64, 0.58), (0.36, 0.58)], fill, outline, width)
    elif kind == "rook":
        _poly(draw, [(0.34, 0.36), (0.66, 0.36), (0.72, 0.80), (0.28, 0.80)], fill, outline, width)
        _poly(draw, [(0.28, 0.14), (0.40, 0.14), (0.40, 0.22), (0.46, 0.22), (0.46, 0.14), (0.54, 0.14), (0.54, 0.22),
                     (0.60, 0.22), (0.60, 0.14), (0.72, 0.14), (0.72, 0.38), (0.28, 0.38)], fill, outline, width)
    elif kind == "knight":
        _poly(draw, [(0.28, 0.80), (0.34, 0.56), (0.26, 0.46), (0.40, 0.30), (0.46, 0.14), (0.54, 0.22), (0.66, 0.26),
                     (0.74, 0.42), (0.70, 0.62), (0.72, 0.80)], fill, outline, width)
        draw.ellipse([0.50 * S, 0.30 * S, 0.57 * S, 0.37 * S], fill=outline)
        draw.line([(0.56 * S, 0.46 * S), (0.64 * S, 0.54 * S)], fill=outline, width=width)
        draw.line([(0.46 * S, 0.34 * S), (0.40 * S, 0.62 * S)], fill=shade_color, width=int(width * 1.5))
    elif kind == "bishop":
        _poly(draw, [(0.42, 0.50), (0.58, 0.50), (0.66, 0.80), (0.34, 0.80)], fill, outline, width)
        draw.ellipse([0.36 * S, 0.20 * S, 0.64 * S, 0.56 * S], fill=fill, outline=outline, width=width)
        draw.ellipse([0.45 * S, 0.10 * S, 0.55 * S, 0.20 * S], fill=fill, outline=outline, width=width)
        draw.line([(0.50 * S, 0.30 * S), (0.60 * S, 0.40 * S)], fill=outline, width=int(width * 1.4))
    elif kind == "queen":
        _poly(draw, [(0.36, 0.40), (0.64, 0.40), (0.72, 0.80), (0.28, 0.80)], fill, outline, width)
        _poly(draw, [(0.26, 0.40), (0.26, 0.20), (0.38, 0.32), (0.50, 0.16), (0.62, 0.32), (0.74, 0.20), (0.74, 0.40)], fill, outline, width)
        for x in (0.26, 0.38, 0.50, 0.62, 0.74):
            y = 0.18 if x in (0.26, 0.74) else (0.13 if x == 0.50 else 0.28)
            draw.ellipse([(x - 0.035) * S, (y - 0.035) * S, (x + 0.035) * S, (y + 0.035) * S], fill=fill, outline=outline, width=width)
    else:   # king
        _poly(draw, [(0.34, 0.38), (0.66, 0.38), (0.74, 0.80), (0.26, 0.80)], fill, outline, width)
        draw.ellipse([0.36 * S, 0.30 * S, 0.64 * S, 0.50 * S], fill=fill, outline=outline, width=width)
        _poly(draw, [(0.46, 0.06), (0.54, 0.06), (0.54, 0.14), (0.62, 0.14), (0.62, 0.22), (0.54, 0.22), (0.54, 0.32),
                     (0.46, 0.32), (0.46, 0.22), (0.38, 0.22), (0.38, 0.14), (0.46, 0.14)], fill, outline, width)
    return finish(with_shadow(image))


ICONS = {"rps_rock": draw_rock, "rps_paper": draw_paper, "rps_scissors": draw_scissors}
for _color in ("white", "black"):
    for _kind in PIECES:
        ICONS["chess_%s_%s" % (_color, _kind)] = (lambda k=_kind, c=_color: draw_chess_piece(k, c == "white"))


def write_item_assets(pack_dir):
    """Write textures, models and item definitions of every icon into the unzipped pack."""
    texture_dir = os.path.join(pack_dir, "assets", "ngnl", "textures", "item")
    model_dir = os.path.join(pack_dir, "assets", "ngnl", "models", "item")
    item_dir = os.path.join(pack_dir, "assets", "ngnl", "items")
    for folder in (texture_dir, model_dir, item_dir):
        os.makedirs(folder, exist_ok=True)
    for name, painter in ICONS.items():
        painter().save(os.path.join(texture_dir, name + ".png"), optimize=True)
        with open(os.path.join(model_dir, name + ".json"), "w", encoding="utf-8") as handle_:
            json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "ngnl:item/" + name}}, handle_, indent=2)
        with open(os.path.join(item_dir, name + ".json"), "w", encoding="utf-8") as handle_:
            json.dump({"model": {"type": "minecraft:model", "model": "ngnl:item/" + name}}, handle_, indent=2)
