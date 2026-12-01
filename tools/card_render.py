# -*- coding: utf-8 -*-
"""Drawing code of the role cards: the portrait card (front) and the "Fiche de rôle" sheet (back).

The design follows the reference artwork of the plugin:
  * front  - a portrait card: art, faction chip, faction badge, name, "OBJECTIF / DUO|SOLO", objective,
             "Retourner pour voir les pouvoirs".
  * back   - a landscape sheet: header, the card on the left and the "Pouvoirs de <role>" panel on the right
             (PHASE DE MINAGE columns, FINALE / LOVE FIGHT abilities with DURÉE / RECHARGE chips and condition boxes).

Everything is drawn with Pillow; the text is wrapped and the font is shrunk automatically when a panel overflows.
"""
import colorsys
import hashlib
import math
import os

from PIL import Image, ImageDraw, ImageFilter, ImageFont

from cards_data import FACTION_ICONS, FACTIONS

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PORTRAIT_DIR = os.path.join(ROOT, "tools", "portraits")

# ---------------------------------------------------------------------------------------- palette
BG_TOP = (44, 27, 72)
BG_BOTTOM = (22, 14, 38)
PANEL = (24, 16, 38)
PANEL_DARK = (18, 12, 30)
CREAM = (255, 232, 214)
WHITE = (246, 242, 250)
MUTED = (178, 168, 196)
PEACH = (240, 170, 140)        # PHASE DE MINAGE accent
VIOLET = (205, 160, 255)       # FINALE accent
GOLD = (231, 198, 107)
GOOD = (96, 214, 190)
BAD = (214, 120, 170)
WARN = (236, 196, 110)

FONTS = {
    "serif": ["/usr/share/fonts/truetype/liberation/LiberationSerif-Bold.ttf",
              "/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf",
              "/usr/share/fonts/liberation/LiberationSerif-Bold.ttf",
              "C:/Windows/Fonts/timesbd.ttf", "/Library/Fonts/Times New Roman Bold.ttf"],
    "bold": ["/usr/share/fonts/opentype/inter/Inter-Bold.otf",
             "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf",
             "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
             "C:/Windows/Fonts/arialbd.ttf", "/Library/Fonts/Arial Bold.ttf"],
    "regular": ["/usr/share/fonts/opentype/inter/Inter-Regular.otf",
                "/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf",
                "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
                "C:/Windows/Fonts/arial.ttf", "/Library/Fonts/Arial.ttf"],
}


class Fonts:
    """Font cache: serif (titles), bold and regular sans (texts)."""

    def __init__(self, custom=None):
        self.custom = custom
        self.paths = {}
        self.cache = {}

    def path(self, kind):
        """First existing file of a font family (custom font first)."""
        if kind not in self.paths:
            candidates = ([self.custom] if self.custom else []) + FONTS[kind]
            self.paths[kind] = next((p for p in candidates if p and os.path.exists(p)), None)
        return self.paths[kind]

    def get(self, kind, size):
        """Font of a family at a pixel size."""
        size = max(8, int(round(size)))
        key = (kind, size)
        if key not in self.cache:
            path = self.path(kind)
            self.cache[key] = ImageFont.truetype(path, size) if path else ImageFont.load_default(size)
        return self.cache[key]


# ---------------------------------------------------------------------------------------- helpers
def hex_to_rgb(value):
    """'#rrggbb' to an (r, g, b) tuple."""
    value = value.lstrip("#")
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4))


def shade(color, factor):
    """Multiply a colour by a factor (<1 darker, >1 lighter)."""
    return tuple(max(0, min(255, int(c * factor))) for c in color)


def mix(a, b, t):
    """Linear blend of two colours."""
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def faction_color(role):
    """Accent colour of the faction of a role."""
    return hex_to_rgb(FACTIONS[role["faction"]])


def wrap(text, font, max_width):
    """Split a text in lines that fit a pixel width."""
    lines, current = [], ""
    for word in text.split():
        candidate = (current + " " + word).strip()
        if font.getlength(candidate) <= max_width or not current:
            current = candidate
        else:
            lines.append(current)
            current = word
    if current:
        lines.append(current)
    return lines


def spaced_width(text, font, spacing):
    """Pixel width of a letter-spaced text."""
    return sum(font.getlength(ch) + spacing for ch in text) - spacing


def draw_spaced(draw, xy, text, font, fill, spacing, anchor="l"):
    """Draw upper-case letter-spaced text. anchor: 'l' left, 'r' right, 'm' centre (vertical anchor = baseline-middle)."""
    x, y = xy
    width = spaced_width(text, font, spacing)
    if anchor == "r":
        x -= width
    elif anchor == "m":
        x -= width / 2
    for ch in text:
        draw.text((x, y), ch, font=font, fill=fill, anchor="lm")
        x += font.getlength(ch) + spacing
    return width


def text_block(draw, x, y, text, font, fill, max_width, line_height):
    """Draw a wrapped paragraph at the top-left (x, y); returns the y below the block."""
    for line in wrap(text, font, max_width):
        draw.text((x, y), line, font=font, fill=fill, anchor="la")
        y += line_height
    return y


def diamond(draw, cx, cy, r, fill=None, outline=None, width=1):
    """A rhombus centred on (cx, cy) with radius r."""
    draw.polygon([(cx, cy - r), (cx + r, cy), (cx, cy + r), (cx - r, cy)], fill=fill, outline=outline, width=width)


# ---------------------------------------------------------------------------------------- background
def vertical_gradient(width, height, top, bottom):
    """Image filled with a vertical gradient."""
    image = Image.new("RGB", (width, height))
    draw = ImageDraw.Draw(image)
    for y in range(height):
        draw.line([(0, y), (width, y)], fill=mix(top, bottom, y / max(1, height - 1)))
    return image


def background(width, height):
    """Dark purple gradient with a faint chevron / diamond pattern, like the reference design."""
    image = vertical_gradient(width, height, BG_TOP, BG_BOTTOM).convert("RGBA")
    layer = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    draw = ImageDraw.Draw(layer)
    step = max(40, width // 16)
    for row in range(-1, height // step + 2):
        for col in range(-1, width // step + 2):
            cx = col * step + (step // 2 if row % 2 else 0)
            cy = row * (step // 2) * 1
            diamond(draw, cx, cy, step // 2 - 4, outline=(255, 255, 255, 10), width=1)
    image = Image.alpha_composite(image, layer)
    vignette = Image.new("L", (width, height), 0)
    ImageDraw.Draw(vignette).ellipse([-width * 0.15, -height * 0.25, width * 1.15, height * 1.25], fill=255)
    vignette = vignette.filter(ImageFilter.GaussianBlur(min(width, height) / 5))
    dark = Image.new("RGBA", (width, height), (8, 4, 16, 255))
    return Image.composite(image, dark, vignette.point(lambda v: 150 + v * 105 // 255)).convert("RGB")


# ---------------------------------------------------------------------------------------- portraits
def accent_for(key):
    """A stable accent colour per role (placeholder portrait)."""
    digest = hashlib.sha1(key.encode()).digest()
    r, g, b = colorsys.hsv_to_rgb(digest[0] / 255.0, 0.55, 0.95)
    return int(r * 255), int(g * 255), int(b * 255)


def placeholder_portrait(role, width, height):
    """Stylised placeholder used when tools/portraits/<KEY>.png is missing."""
    color = faction_color(role)
    accent = accent_for(role["key"])
    image = vertical_gradient(width, height, shade(color, 0.9), shade(color, 0.25)).convert("RGBA")
    draw = ImageDraw.Draw(image, "RGBA")
    cx = width // 2
    draw.ellipse([cx - width * 0.3, height * 0.78, cx + width * 0.3, height * 1.3], fill=shade(color, 0.35) + (255,))
    draw.ellipse([cx - width * 0.13, height * 0.3, cx + width * 0.13, height * 0.65], fill=shade(color, 0.28) + (255,))
    draw.ellipse([cx - width * 0.16, height * 0.22, cx + width * 0.16, height * 0.5], fill=shade(accent, 0.45) + (255,))
    return image.convert("RGB")


def load_portrait(role, width, height):
    """tools/portraits/<KEY>.png cover-fitted to the box, else a placeholder."""
    path = os.path.join(PORTRAIT_DIR, role["key"] + ".png")
    if not os.path.exists(path):
        return placeholder_portrait(role, width, height)
    art = Image.open(path).convert("RGB")
    scale = max(width / art.width, height / art.height)
    art = art.resize((int(art.width * scale) + 1, int(art.height * scale) + 1), Image.LANCZOS)
    if scale > 1.5:   # low-resolution art: soften the upscale artefacts a little
        art = art.filter(ImageFilter.UnsharpMask(radius=2, percent=60, threshold=2))
    left, top = (art.width - width) // 2, int((art.height - height) * 0.15)
    return art.crop((left, top, left + width, top + height))


# ---------------------------------------------------------------------------------------- faction badge
def draw_icon(draw, kind, cx, cy, r, color):
    """Tiny pictogram of a faction inside the badge."""
    if kind == "crown":
        pts = [(cx - r, cy + r * 0.6), (cx - r, cy - r * 0.4), (cx - r * 0.5, cy + r * 0.1), (cx, cy - r * 0.7),
               (cx + r * 0.5, cy + r * 0.1), (cx + r, cy - r * 0.4), (cx + r, cy + r * 0.6)]
        draw.polygon(pts, fill=color)
    elif kind == "wing":
        draw.polygon([(cx - r, cy + r * 0.7), (cx - r * 0.2, cy - r * 0.9), (cx + r * 0.4, cy - r * 0.2),
                      (cx + r, cy - r * 0.8), (cx + r * 0.3, cy + r * 0.8)], fill=color)
    elif kind == "ears":
        draw.polygon([(cx - r, cy + r * 0.7), (cx - r * 0.8, cy - r), (cx - r * 0.1, cy + r * 0.1)], fill=color)
        draw.polygon([(cx + r, cy + r * 0.7), (cx + r * 0.8, cy - r), (cx + r * 0.1, cy + r * 0.1)], fill=color)
        draw.ellipse([cx - r * 0.6, cy + r * 0.1, cx + r * 0.6, cy + r], fill=color)
    elif kind == "gear":
        for i in range(8):
            a = i * math.pi / 4
            draw.line([(cx, cy), (cx + math.cos(a) * r, cy + math.sin(a) * r)], fill=color, width=max(2, int(r * 0.45)))
        draw.ellipse([cx - r * 0.75, cy - r * 0.75, cx + r * 0.75, cy + r * 0.75], fill=color)
        draw.ellipse([cx - r * 0.3, cy - r * 0.3, cx + r * 0.3, cy + r * 0.3], fill=PANEL)
    elif kind == "leaf":
        draw.ellipse([cx - r * 0.55, cy - r, cx + r * 0.55, cy + r], fill=color)
        draw.line([(cx - r * 0.7, cy + r * 0.9), (cx + r * 0.5, cy - r * 0.6)], fill=PANEL, width=max(1, int(r * 0.15)))
    elif kind == "star":
        pts = []
        for i in range(8):
            a = i * math.pi / 4 - math.pi / 2
            rad = r if i % 2 == 0 else r * 0.38
            pts.append((cx + math.cos(a) * rad, cy + math.sin(a) * rad))
        draw.polygon(pts, fill=color)
    else:   # moon
        draw.ellipse([cx - r, cy - r, cx + r, cy + r], fill=color)
        draw.ellipse([cx - r * 0.35, cy - r * 1.05, cx + r * 1.25, cy + r * 0.85], fill=PANEL)


def draw_badge(draw, cx, cy, r, role):
    """Rotated square badge with the faction pictogram."""
    color = faction_color(role)
    diamond(draw, cx, cy, r, fill=PANEL_DARK, outline=color, width=max(2, r // 9))
    diamond(draw, cx, cy, int(r * 0.78), outline=shade(color, 0.6), width=1)
    draw_icon(draw, FACTION_ICONS[role["faction"]], cx, cy, r * 0.42, color)


# ---------------------------------------------------------------------------------------- card
def draw_card(role, fonts, width, height):
    """The portrait card (RGBA). Same design at any size: every measure is relative to the width."""
    u = min(width / 600.0, height / 860.0)   # design unit: the reference card is about 600 x 860 px
    color = faction_color(role)
    card = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    draw = ImageDraw.Draw(card)

    radius = int(26 * u)
    draw.rounded_rectangle([0, 0, width - 1, height - 1], radius=radius, fill=PANEL_DARK + (255,))
    border = max(3, int(5 * u))
    pad = int(14 * u)
    art_box = (pad, pad, width - pad, int(height * 0.70))
    art = load_portrait(role, art_box[2] - art_box[0], art_box[3] - art_box[1])
    mask = Image.new("L", art.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, art.width - 1, art.height - 1], radius=int(16 * u), fill=255)
    card.paste(art, (art_box[0], art_box[1]), mask)

    # darkening towards the bottom of the art so the badge and the name panel blend in
    fade = Image.new("RGBA", art.size, (0, 0, 0, 0))
    fdraw = ImageDraw.Draw(fade)
    for i in range(int(art.height * 0.18)):
        alpha = int(150 * i / (art.height * 0.18))
        fdraw.line([(0, art.height - 1 - (int(art.height * 0.18) - i)), (art.width, art.height - 1 - (int(art.height * 0.18) - i))],
                   fill=(14, 8, 24, alpha))
    card.alpha_composite(fade, (art_box[0], art_box[1]))
    draw = ImageDraw.Draw(card)
    draw.line([(art_box[0], art_box[3]), (art_box[2], art_box[3])], fill=shade(color, 0.85), width=max(2, int(3 * u)))

    # faction chip (covers the chip baked into the artwork)
    chip_font = fonts.get("bold", 19 * u)
    chip_text = role["faction"].upper()
    chip_w = int(spaced_width(chip_text, chip_font, 2.5 * u)) + int(34 * u)
    chip = [art_box[0] + int(10 * u), art_box[1] + int(10 * u), art_box[0] + int(10 * u) + chip_w, art_box[1] + int(46 * u)]
    draw.rounded_rectangle(chip, radius=int(10 * u), fill=(20, 12, 34, 235), outline=color, width=max(1, int(2 * u)))
    draw_spaced(draw, (chip[0] + 17 * u, (chip[1] + chip[3]) / 2), chip_text, chip_font, WHITE, 2.5 * u)

    # faction badge over the art/panel boundary
    draw_badge(draw, art_box[2] - int(38 * u), art_box[3] - int(8 * u), int(34 * u), role)

    # name
    name_font = fonts.get("serif", 60 * u)
    while name_font.getlength(role["name"]) > width - 60 * u and name_font.size > 24:
        name_font = fonts.get("serif", name_font.size - 2)
    y = art_box[3] + int(14 * u)
    draw.text((width / 2, y), role["name"], font=name_font, fill=WHITE, anchor="ma")
    y += int(name_font.size * 1.25)
    draw.line([(pad + 26 * u, y), (width - pad - 26 * u, y)], fill=(70, 52, 100), width=1)
    diamond(draw, width / 2, y, int(4 * u), fill=color)

    # objective
    y += int(26 * u)
    label = "OBJECTIF  /  " + ("DUO" if role.get("duo") else "SOLO")
    draw_spaced(draw, (pad + 22 * u, y + 9 * u), label, fonts.get("bold", 17 * u), color, 3 * u)
    y += int(32 * u)
    body_font = fonts.get("regular", 28 * u)
    for line in wrap(role["objective"], body_font, width - 2 * (pad + 22 * u))[:2]:
        draw.text((pad + 22 * u, y), line, font=body_font, fill=WHITE, anchor="la")
        y += int(34 * u)

    # footer
    footer_y = height - int(46 * u)
    draw.line([(pad + 22 * u, footer_y - 16 * u), (width - pad - 22 * u, footer_y - 16 * u)], fill=(58, 44, 84), width=1)
    draw.text((pad + 30 * u, footer_y + 6 * u), "Retourner pour voir les pouvoirs", font=fonts.get("regular", 20 * u),
              fill=MUTED, anchor="lm")
    draw.text((width - pad - 28 * u, footer_y + 6 * u), ">", font=fonts.get("bold", 22 * u), fill=color, anchor="rm")

    # frame
    draw.rounded_rectangle([0, 0, width - 1, height - 1], radius=radius, outline=color, width=border)
    draw.rounded_rectangle([border + 3, border + 3, width - 1 - border - 3, height - 1 - border - 3],
                           radius=radius - 6, outline=shade(color, 0.55), width=1)
    return card


def front_page(role, fonts, size=1024):
    """Front page of a role: the portrait card centred on the patterned background (size x size)."""
    image = background(size, size)
    card_h = size - int(size * 0.02)
    card_w = int(card_h * 0.72)
    card = draw_card(role, fonts, card_w, card_h)
    x, y = (size - card_w) // 2, (size - card_h) // 2
    shadow = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle([x - 6, y + 4, x + card_w + 6, y + card_h + 14], radius=34, fill=(0, 0, 0, 150))
    base = image.convert("RGBA")
    base = Image.alpha_composite(base, shadow.filter(ImageFilter.GaussianBlur(14)))
    base.alpha_composite(card, (x, y))
    return base.convert("RGB")


# ---------------------------------------------------------------------------------------- sheet panels
def kind_color(kind):
    """Colour of a condition box."""
    return {"good": GOOD, "bad": BAD}.get(kind, WARN)


def kind_symbol(kind):
    """Symbol shown in the round icon of a condition box."""
    return {"good": "+", "bad": "-"}.get(kind, "!")


def draw_chip(draw, x, y, w, h, label, value, fonts, fs):
    """A DURÉE / RECHARGE chip."""
    draw.rounded_rectangle([x, y, x + w, y + h], radius=int(10 * fs), fill=(36, 24, 58), outline=(92, 70, 134), width=1)
    draw.text((x + 14 * fs, y + h * 0.3), label, font=fonts.get("regular", 15 * fs), fill=MUTED, anchor="lm")
    draw.text((x + 14 * fs, y + h * 0.72), value, font=fonts.get("bold", 24 * fs), fill=WHITE, anchor="lm")


def chip_size(chips, fonts, fs):
    """(chip width, chip height) shared by the chips of one ability."""
    width = max([fonts.get("bold", 24 * fs).getlength(v) + 30 * fs for _, v in chips] +
                [fonts.get("regular", 15 * fs).getlength(k) + 30 * fs for k, _ in chips] + [110 * fs])
    return int(width), int(62 * fs)


def draw_box(draw, x, y, w, h, color):
    """Rounded panel with a coloured outline."""
    draw.rounded_rectangle([x, y, x + w, y + h], radius=20, fill=PANEL, outline=shade(color, 0.55), width=2)


def draw_box_header(draw, x, y, w, title, color, fonts, fs, icon):
    """Header of a panel: icon, letter-spaced title and a small diamond on the right. Returns its height."""
    h = int(54 * fs)
    cy = y + h // 2
    draw.ellipse([x + 20, cy - 17 * fs, x + 20 + 34 * fs, cy + 17 * fs], outline=color, width=2)
    draw_icon(draw, icon, x + 20 + 17 * fs, cy, 9 * fs, color)
    draw_spaced(draw, (x + 70 * fs, cy), title, fonts.get("bold", 27 * fs), color, 3.2 * fs)
    diamond(draw, x + w - 30, cy, int(7 * fs), fill=color)
    draw.line([(x + 18, y + h), (x + w - 18, y + h)], fill=shade(color, 0.4), width=1)
    return h


def draw_mining(draw, x, y, w, role, fonts, fs):
    """PHASE DE MINAGE panel: one column per ability. Returns the bottom y of the panel."""
    color = PEACH
    pad = 26
    items = role["mining"]
    gap = 40
    col_w = (w - 2 * pad - gap * (len(items) - 1)) / len(items)
    title_font, body_font = fonts.get("bold", 30 * fs), fonts.get("regular", 25 * fs)
    inner = y + int(54 * fs) + 18
    heights = []
    for title, text in items:
        lines = wrap(text, body_font, col_w)
        heights.append(int(title_font.size * 1.3) + len(lines) * int(body_font.size * 1.3))
    bottom = inner + max(heights) + 22
    draw_box(draw, x, y, w, bottom - y, color)
    draw_box_header(draw, x, y, w, "PHASE DE MINAGE", color, fonts, fs, "gear")
    for index, (title, text) in enumerate(items):
        cx = x + pad + index * (col_w + gap)
        if index:
            draw.line([(cx - gap / 2, inner + 4), (cx - gap / 2, bottom - 20)], fill=(70, 52, 96), width=1)
        draw.text((cx, inner), title, font=title_font, fill=WHITE, anchor="la")
        text_block(draw, cx, inner + int(title_font.size * 1.3), text, body_font, MUTED, col_w, int(body_font.size * 1.3))
    return bottom


def ability_height(ability, width, fonts, fs):
    """Height of an ability row (text on the left, chips on the right)."""
    chips_w = 0
    if ability["chips"]:
        cw, _ = chip_size(ability["chips"], fonts, fs)
        chips_w = len(ability["chips"]) * (cw + 12 * fs) + 20
    body_font = fonts.get("regular", 25 * fs)
    lines = wrap(ability["text"], body_font, width - chips_w)
    return int(fonts.get("bold", 31 * fs).size * 1.35) + len(lines) * int(body_font.size * 1.3) + int(10 * fs)


def draw_ability(draw, x, y, width, ability, fonts, fs):
    """Draw one ability row; returns its height."""
    title_font, body_font = fonts.get("bold", 31 * fs), fonts.get("regular", 25 * fs)
    chips_w = 0
    if ability["chips"]:
        cw, ch = chip_size(ability["chips"], fonts, fs)
        chips_w = len(ability["chips"]) * (cw + 12 * fs) + 20
        cx = x + width - len(ability["chips"]) * (cw + 12 * fs) + 12 * fs
        for label, value in ability["chips"]:
            draw_chip(draw, cx, y + 2, cw, ch, label, value, fonts, fs)
            cx += cw + 12 * fs
    draw.text((x, y), ability["title"], font=title_font, fill=WHITE, anchor="la")
    bottom = text_block(draw, x, y + int(title_font.size * 1.35), ability["text"], body_font, MUTED, width - chips_w,
                        int(body_font.size * 1.3))
    return int(bottom - y) + int(10 * fs)


def condition_layout(block, width, fonts, fs):
    """Heights of the boxes of a condition block: (title height, box height, box width)."""
    label_font, text_font = fonts.get("bold", 17 * fs), fonts.get("bold", 26 * fs)
    count = len(block["options"])
    gap = 16
    box_w = (width - gap * (count - 1)) / count
    inner_w = box_w - 86 * fs
    box_h = 0
    for label, text, _ in block["options"]:
        lines = wrap(text, text_font, inner_w) if text else []
        box_h = max(box_h, int(30 * fs) + int(label_font.size * 1.5) + len(lines) * int(text_font.size * 1.25) + int(14 * fs))
    return int(26 * fs), max(box_h, int(66 * fs)), box_w


def draw_condition(draw, x, y, width, block, fonts, fs):
    """Draw a condition block (small title + boxes); returns its height."""
    label_font, text_font = fonts.get("bold", 17 * fs), fonts.get("bold", 26 * fs)
    title_h, box_h, box_w = condition_layout(block, width, fonts, fs)
    draw_spaced(draw, (x, y + title_h * 0.4), block["title"], fonts.get("bold", 17 * fs), MUTED, 2.6 * fs)
    top = y + title_h
    for index, (label, text, kind) in enumerate(block["options"]):
        bx = x + index * (box_w + 16)
        color = kind_color(kind)
        draw.rounded_rectangle([bx, top, bx + box_w, top + box_h], radius=int(14 * fs), fill=mix(PANEL, color, 0.13),
                               outline=shade(color, 0.6), width=1)
        cy = top + box_h / 2
        r = 15 * fs
        draw.ellipse([bx + 20, cy - r, bx + 20 + 2 * r, cy + r], outline=color, width=2)
        draw.text((bx + 20 + r, cy), kind_symbol(kind), font=fonts.get("bold", 22 * fs), fill=color, anchor="mm")
        tx = bx + 20 + 2 * r + 18 * fs
        ty = top + int(16 * fs)
        draw_spaced(draw, (tx, ty + label_font.size * 0.5), label, label_font, color, 2 * fs)
        text_block(draw, tx, ty + int(label_font.size * 1.5), text, text_font, WHITE, box_w - (tx - bx) - 12, int(text_font.size * 1.25))
    return title_h + box_h + int(8 * fs)


def draw_finale(draw, x, y, w, role, fonts, fs):
    """FINALE / LOVE FIGHT panel. Returns the bottom y of the panel."""
    color = VIOLET
    pad = 26
    inner_w = w - 2 * pad
    top = y + int(54 * fs) + 18
    heights = [ability_height(a, inner_w, fonts, fs) for a in role["finale"]]
    cond = [sum(condition_layout(c, inner_w, fonts, fs)[:2]) + int(8 * fs) for c in role.get("conditions", [])]
    bottom = top + sum(heights) + (int(12 * fs) if cond else 0) + sum(cond) + 20
    draw_box(draw, x, y, w, bottom - y, color)
    draw_box_header(draw, x, y, w, "FINALE  /  LOVE FIGHT", color, fonts, fs, "crown")
    cy = top
    for ability in role["finale"]:
        cy += draw_ability(draw, x + pad, cy, inner_w, ability, fonts, fs)
    if cond:
        draw.line([(x + pad, cy + 2), (x + w - pad, cy + 2)], fill=(58, 44, 84), width=1)
        cy += int(14 * fs)
        for block in role.get("conditions", []):
            cy += draw_condition(draw, x + pad, cy, inner_w, block, fonts, fs)
    return bottom


# ---------------------------------------------------------------------------------------- sheet
SHEET_W, SHEET_H = 2048, 1024


def draw_frame(draw):
    """Outer frame, corner diamonds and header of the sheet."""
    draw.rounded_rectangle([26, 26, SHEET_W - 27, SHEET_H - 27], radius=26, outline=(120, 92, 150), width=2)
    draw.rounded_rectangle([40, 40, SHEET_W - 41, SHEET_H - 41], radius=20, outline=(70, 52, 100), width=1)
    for cx, cy in ((46, 52), (SHEET_W - 47, 52), (46, SHEET_H - 53), (SHEET_W - 47, SHEET_H - 53)):
        diamond(draw, cx, cy, 11, fill=GOLD)


def draw_header(draw, fonts):
    """NO GAME NO LIFE · UHC ... FICHE DE RÔLE."""
    title_font = fonts.get("serif", 66)
    draw.text((92, 104), "NO GAME NO LIFE", font=title_font, fill=CREAM, anchor="ls")
    draw_spaced(draw, (92 + title_font.getlength("NO GAME NO LIFE") + 40, 98), "UHC", fonts.get("bold", 22), PEACH, 5)
    draw_spaced(draw, (SHEET_W - 92, 98), "FICHE DE RÔLE", fonts.get("bold", 22), CREAM, 5, anchor="r")
    draw.line([(92, 128), (SHEET_W - 92, 128)], fill=(90, 66, 120), width=1)
    draw.line([(92, 128), (560, 128)], fill=GOLD, width=3)


def draw_power_panel(draw, role, fonts, fs, left, top, width, bottom_limit):
    """Panel 'Pouvoirs de X'. Returns the bottom y reached (to check that it fits)."""
    color = faction_color(role)
    title_font = fonts.get("serif", 66)
    draw.text((left + 34, top + 14), "Pouvoirs de " + role["name"], font=title_font, fill=WHITE, anchor="la")
    y = top + 14 + int(title_font.size * 1.2)
    objective_font = fonts.get("regular", 30)
    draw.text((left + 34, y), role["objective"], font=objective_font, fill=WHITE, anchor="la")
    ox = left + 34 + objective_font.getlength(role["objective"]) + 26
    diamond(draw, ox, y + 18, 6, fill=color)
    label = "OBJECTIF DU DUO" if role.get("duo") else "OBJECTIF EN SOLO"
    draw_spaced(draw, (ox + 22, y + 18), label, fonts.get("bold", 18), PEACH, 3)
    y += 56
    draw.line([(left + 34, y), (left + width - 34, y)], fill=(70, 52, 100), width=1)
    y += 18
    y = draw_mining(draw, left + 20, y, width - 40, role, fonts, fs) + 18
    return draw_finale(draw, left + 20, y, width - 40, role, fonts, fs)


def sheet_page(role, fonts):
    """Back page of a role: the 'Fiche de rôle' sheet (SHEET_W x SHEET_H)."""
    image = background(SHEET_W, SHEET_H)
    draw = ImageDraw.Draw(image)
    draw_frame(draw)
    draw_header(draw, fonts)

    card_h = 790
    card = draw_card(role, fonts, int(card_h * 0.7), card_h)
    base = image.convert("RGBA")
    base.alpha_composite(card, (92, 160))
    image = base.convert("RGB")

    left, top, width = 92 + card.width + 44, 150, SHEET_W - 92 - (92 + card.width + 44)
    limit = SHEET_H - 62
    fs = 1.0
    while fs >= 0.55:
        scratch = image.copy()
        bottom = draw_power_panel(ImageDraw.Draw(scratch), role, fonts, fs, left, top, width, limit)
        if bottom <= limit:
            return scratch
        fs -= 0.04
    return scratch
