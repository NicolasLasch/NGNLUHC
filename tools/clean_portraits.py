#!/usr/bin/env python3
"""Remove the faction chip (top-left) and the faction badge (bottom-right) baked into low-resolution portraits.

The cards draw their own chip and badge, so portraits cut out of a finished card (see tools/portraits/) would
otherwise show them twice.  Each corner is replaced by a blurred, mirrored copy of the pixels next to it.
Usage: python3 tools/clean_portraits.py [KEY ...]   (default: every portrait)   - run it only ONCE per picture.
Clean artwork (no chip, no badge) does not need this script.
"""
import os
import sys

from PIL import Image, ImageFilter

PORTRAITS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "portraits")


def fill_region(image, box, source_box, flip):
    """Paste a (flipped, blurred) copy of source_box over box, with feathered edges."""
    patch = image.crop(source_box).transpose(flip).resize((box[2] - box[0], box[3] - box[1]), Image.LANCZOS)
    patch = patch.filter(ImageFilter.GaussianBlur(2))
    mask = Image.new("L", patch.size, 255).filter(ImageFilter.GaussianBlur(3))
    image.paste(patch, box[:2], mask)


def clean(path):
    """Clean one portrait in place."""
    image = Image.open(path).convert("RGB")
    w, h = image.size
    chip = (0, 0, int(w * 0.36), int(h * 0.095))
    fill_region(image, chip, (0, int(h * 0.095), chip[2], int(h * 0.19)), Image.FLIP_TOP_BOTTOM)
    badge = (int(w * 0.83), int(h * 0.84), w, h)
    fill_region(image, badge, (int(w * 0.66), int(h * 0.84), int(w * 0.83), h), Image.FLIP_LEFT_RIGHT)
    image.save(path, optimize=True)


if __name__ == "__main__":
    keys = sys.argv[1:] or [f[:-4] for f in sorted(os.listdir(PORTRAITS)) if f.endswith(".png")]
    for key in keys:
        clean(os.path.join(PORTRAITS, key + ".png"))
        print("cleaned", key)
