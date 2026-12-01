#!/usr/bin/env python3
"""Cut the 3 x 2 character sheets into one portrait per role (tools/portraits/<KEY>.png).

Put the five sheets in tools/portrait_sheets/ named sheet1 ... sheet5 (.png, .jpg or .webp), each one a
3 columns x 2 rows grid read left to right, top to bottom, in this order:

    sheet1: EINZIG  JIBRIL   AZRIEL  / IZUNA   INO     PLUM
    sheet2: HOLOU   IVAN     NONNA   / MIKO    GHOST   (chess board scene)
    sheet3: SCHWI   SHI      KU      / KURAMI  FEEL    FIEL
    sheet4: SORA    SHIRO    STEPHANIE / MAKOTO RIKU    CORONE
    sheet5: CHLAMMY THINK    ARTOSH  / OKEIN   KAINAS  TETO

Then run tools/generate_resourcepack.py again: the cards use the new, clean artwork.
Usage: python3 tools/slice_portrait_sheets.py [sheet_dir]
"""
import os
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SHEETS = {
    "sheet1": ["EINZIG", "JIBRIL", "AZRIEL", "IZUNA", "INO", "PLUM"],
    "sheet2": ["HOLOU", "IVAN", "NONNA", "MIKO", "GHOST", "_CHESS_BOARD"],
    "sheet3": ["SCHWI", "SHI", "KU", "KURAMI", "FEEL", "FIEL"],
    "sheet4": ["SORA", "SHIRO", "STEPHANIE", "MAKOTO", "RIKU", "CORONE"],
    "sheet5": ["CHLAMMY", "THINK", "ARTOSH", "OKEIN", "KAINAS", "TETO"],
}


def find_sheet(folder, name):
    """Path of sheetN.(png|jpg|jpeg|webp) or None."""
    for extension in ("png", "jpg", "jpeg", "webp"):
        path = os.path.join(folder, "%s.%s" % (name, extension))
        if os.path.exists(path):
            return path
    return None


def slice_sheet(path, keys, out_dir):
    """Cut one 3 x 2 sheet and save a PNG per cell."""
    sheet = Image.open(path).convert("RGB")
    cell_w, cell_h = sheet.width // 3, sheet.height // 2
    for index, key in enumerate(keys):
        column, row = index % 3, index // 3
        cell = sheet.crop((column * cell_w, row * cell_h, (column + 1) * cell_w, (row + 1) * cell_h))
        cell.save(os.path.join(out_dir, key + ".png"), optimize=True)
        print("  %-14s %dx%d" % (key, cell.width, cell.height))


def main():
    folder = sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, "tools", "portrait_sheets")
    out_dir = os.path.join(ROOT, "tools", "portraits")
    os.makedirs(out_dir, exist_ok=True)
    found = 0
    for name, keys in SHEETS.items():
        path = find_sheet(folder, name)
        if path:
            print("%s -> %s" % (os.path.basename(path), ", ".join(keys)))
            slice_sheet(path, keys, out_dir)
            found += 1
        else:
            print("%s: not found in %s (skipped)" % (name, folder))
    if not found:
        sys.exit("No sheet found. See the docstring of this script.")


if __name__ == "__main__":
    main()
