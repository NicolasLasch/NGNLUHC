#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Generate the "role cards" resource pack of No Game No Life UHC.

What it produces
  * resourcepack/                        the unzipped pack (sources, committed in git)
  * src/main/resources/resourcepack/NGNL-ResourcePack.zip   the pack bundled in the plugin jar
  * src/main/resources/cards/glyphs.yml  the glyph layout read by the plugin (RoleCardManager)

How the cards are shown in game
  The plugin opens a chest inventory whose TITLE is made of custom font glyphs.  Every glyph is one
  tile of the card picture, drawn by the bitmap font assets/ngnl/font/card.json (no shader or mod needed).
  Each role has two pages:
    front - the portrait card, 2 x 2 tiles of 512 px (1024 x 1024 px);
    back  - the "Fiche de rôle" sheet with the powers, 4 x 2 tiles of 512 px (2048 x 1024 px).
  The drawing code is tools/card_render.py, the texts are in tools/cards_data.py.

Customising
  * Portraits: tools/portraits/<KEY>.png (see tools/slice_portrait_sheets.py to cut your sheets), then run this script.
  * Texts: edit tools/cards_data.py.

Usage:  python3 tools/generate_resourcepack.py [--font path.ttf]
Requires Pillow (pip install pillow).
"""
import argparse
import hashlib
import json
import os
import shutil
import sys
import zipfile

from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from card_render import BG_BOTTOM, GOLD, WHITE, Fonts, background, front_page, sheet_page  # noqa: E402
from cards_data import ROLES  # noqa: E402
from item_textures import write_item_assets  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PACK_DIR = os.path.join(ROOT, "resourcepack")
JAR_RESOURCES = os.path.join(ROOT, "src", "main", "resources")

# Private-use code points used by the plugin title (see RoleCardManager)
JOIN_CHAR = 0xE001
TILE_CHAR_BASE = 0xE100

DISPLAY_TILE = 100      # size in GUI pixels of one tile
ADVANCE = DISPLAY_TILE + 1
BASELINE = 13           # y of the baseline of a container title (top 6 + font ascent 7)
GUI_WIDTH, GUI_HEIGHT = 176, 222   # 6-row chest GUI
TILE_PX = 512

# page name -> (columns, rows, left-shift char, back-shift char, page renderer)
PAGES = {
    "front": dict(cols=2, rows=2, left_char=0xE000, back_char=0xE002),
    "back": dict(cols=4, rows=2, left_char=0xE003, back_char=0xE004),
}


def page_shifts(cols):
    """(left shift, line-back shift) in GUI pixels for a page of `cols` columns."""
    left = int((GUI_WIDTH - DISPLAY_TILE * cols) / 2) - 8
    back = -(ADVANCE * cols - (cols - 1))
    return left, back


def render_page(name, role, fonts):
    """The full-size image of a page."""
    return front_page(role, fonts, TILE_PX * PAGES[name]["cols"]) if name == "front" else sheet_page(role, fonts)


def save_tiles(image, key, name, tile_dir):
    """Cut a page in tiles (row-major), save them as small palette PNGs and return their file names."""
    spec = PAGES[name]
    names = []
    for row in range(spec["rows"]):
        for column in range(spec["cols"]):
            tile_name = "%s_%s_%d%d" % (key.lower(), name, row, column)
            crop = image.crop((column * TILE_PX, row * TILE_PX, (column + 1) * TILE_PX, (row + 1) * TILE_PX))
            crop = crop.quantize(colors=256, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.FLOYDSTEINBERG)
            crop.save(os.path.join(tile_dir, tile_name + ".png"), optimize=True)
            names.append(tile_name)
    return names


def write_font_json(font_path, entries):
    """Write assets/ngnl/font/card.json (space providers + one bitmap provider per tile)."""
    advances = {chr(JOIN_CHAR): -1}
    for spec in PAGES.values():
        left, back = page_shifts(spec["cols"])
        advances[chr(spec["left_char"])] = left
        advances[chr(spec["back_char"])] = back
    providers = [{"type": "space", "advances": advances}]
    for code, name, row, rows in entries:
        top_ascent = BASELINE - int((GUI_HEIGHT - DISPLAY_TILE * rows) / 2)
        providers.append({"type": "bitmap", "file": "ngnl:font/cards/%s.png" % name,
                          "ascent": top_ascent - row * DISPLAY_TILE, "height": DISPLAY_TILE,
                          "chars": [chr(code)]})
    with open(font_path, "w", encoding="utf-8") as handle:
        json.dump({"providers": providers}, handle, ensure_ascii=True, indent=1)


def write_card_texts(path):
    """Write cards/texts.yml: the texts of the cards, used by the plugin for players without the resource pack.

    The file is JSON (which is valid YAML) so the card wording lives in one place: tools/cards_data.py.
    """
    roles = {}
    for role in ROLES:
        roles[role["key"]] = {
            "name": role["name"],
            "faction": role["faction"],
            "duo": role.get("duo"),
            "objective": role["objective"],
            "mining": [{"title": title, "text": text} for title, text in role["mining"]],
            "finale": [{"title": a["title"], "text": a["text"], "chips": [list(chip) for chip in a["chips"]]}
                       for a in role["finale"]],
            "conditions": [{"title": c["title"],
                            "options": [{"label": label, "text": text, "kind": kind} for label, text, kind in c["options"]]}
                           for c in role.get("conditions", [])],
        }
    with open(path, "w", encoding="utf-8") as handle:
        handle.write("# Generated by tools/generate_resourcepack.py from tools/cards_data.py - do not edit by hand\n")
        json.dump({"roles": roles}, handle, ensure_ascii=False, indent=1)
        handle.write("\n")


def write_glyph_layout(path, layout):
    """Write the YAML file the plugin reads to build the inventory titles."""
    lines = ["# Generated by tools/generate_resourcepack.py - do not edit by hand",
             "join-char: %d   # -1 px" % JOIN_CHAR,
             "pages:"]
    for name, spec in PAGES.items():
        left, back = page_shifts(spec["cols"])
        lines += ["  %s:" % name,
                  "    cols: %d" % spec["cols"],
                  "    rows: %d" % spec["rows"],
                  "    left-char: %d   # %d px" % (spec["left_char"], left),
                  "    back-char: %d   # %d px" % (spec["back_char"], back)]
    lines.append("roles:")
    for key, pages in layout.items():
        lines.append("  %s:" % key)
        for name in PAGES:
            lines.append("    %s: [%s]" % (name, ", ".join(str(c) for c in pages[name])))
    with open(path, "w", encoding="utf-8") as handle:
        handle.write("\n".join(lines) + "\n")


def write_pack_meta(pack_dir):
    """pack.mcmeta (pack format 46 = Minecraft 1.21.4) and the pack icon."""
    meta = {"pack": {"pack_format": 46, "description": "§5No Game No Life UHC §7- cartes de rôles",
                     "supported_formats": {"min_inclusive": 34, "max_inclusive": 99}}}
    with open(os.path.join(pack_dir, "pack.mcmeta"), "w", encoding="utf-8") as handle:
        json.dump(meta, handle, ensure_ascii=False, indent=2)
    icon = background(64, 64)
    draw = ImageDraw.Draw(icon)
    draw.rectangle([0, 0, 63, 63], outline=GOLD, width=2)
    draw.text((32, 32), "NGNL", font=ImageFont.load_default(18), fill=WHITE, anchor="mm")
    icon.save(os.path.join(pack_dir, "pack.png"))


def zip_pack(pack_dir, zip_path):
    """Zip the pack deterministically (fixed timestamps, sorted entries)."""
    os.makedirs(os.path.dirname(zip_path), exist_ok=True)
    with zipfile.ZipFile(zip_path, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
        for folder, _, files in sorted(os.walk(pack_dir)):
            for filename in sorted(files):
                full = os.path.join(folder, filename)
                info = zipfile.ZipInfo(os.path.relpath(full, pack_dir).replace(os.sep, "/"), (2024, 1, 1, 0, 0, 0))
                info.external_attr = 0o644 << 16
                info.compress_type = zipfile.ZIP_DEFLATED
                with open(full, "rb") as handle:
                    archive.writestr(info, handle.read())
    with open(zip_path, "rb") as handle:
        return hashlib.sha1(handle.read()).hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--font", default=None, help="path of a TTF font to use for the texts")
    parser.add_argument("--only", default=None, help="comma separated role keys (quick preview, does not write the pack)")
    parser.add_argument("--preview", default=None, help="folder where the full-size pages are saved as PNG")
    args = parser.parse_args()

    fonts = Fonts(args.font)
    if args.only:
        wanted = set(args.only.upper().split(","))
        os.makedirs(args.preview or ".", exist_ok=True)
        for role in ROLES:
            if role["key"] in wanted:
                for name in PAGES:
                    render_page(name, role, fonts).save(os.path.join(args.preview or ".", "%s_%s.png" % (role["key"], name)))
        return

    shutil.rmtree(PACK_DIR, ignore_errors=True)
    tile_dir = os.path.join(PACK_DIR, "assets", "ngnl", "textures", "font", "cards")
    font_dir = os.path.join(PACK_DIR, "assets", "ngnl", "font")
    os.makedirs(tile_dir)
    os.makedirs(font_dir)
    if args.preview:
        os.makedirs(args.preview, exist_ok=True)

    entries, layout, next_code = [], {}, TILE_CHAR_BASE
    for role in ROLES:
        layout[role["key"]] = {}
        for name, spec in PAGES.items():
            image = render_page(name, role, fonts)
            if args.preview:
                image.save(os.path.join(args.preview, "%s_%s.png" % (role["key"], name)))
            names = save_tiles(image, role["key"], name, tile_dir)
            codes = list(range(next_code, next_code + len(names)))
            next_code += len(names)
            layout[role["key"]][name] = codes
            entries.extend((code, tile, i // spec["cols"], spec["rows"]) for i, (code, tile) in enumerate(zip(codes, names)))

    write_font_json(os.path.join(font_dir, "card.json"), entries)
    write_item_assets(PACK_DIR)
    write_pack_meta(PACK_DIR)

    os.makedirs(os.path.join(JAR_RESOURCES, "cards"), exist_ok=True)
    write_glyph_layout(os.path.join(JAR_RESOURCES, "cards", "glyphs.yml"), layout)
    write_card_texts(os.path.join(JAR_RESOURCES, "cards", "texts.yml"))
    digest = zip_pack(PACK_DIR, os.path.join(JAR_RESOURCES, "resourcepack", "NGNL-ResourcePack.zip"))
    print("Generated %d roles, %d tiles. Pack SHA-1: %s" % (len(ROLES), len(entries), digest))


if __name__ == "__main__":
    main()
