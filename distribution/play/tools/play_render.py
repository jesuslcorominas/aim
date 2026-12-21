#!/usr/bin/env python3
"""Renders the Google Play listing images.

    pip install -r distribution/play/tools/requirements.txt
    python3 distribution/play/tools/play_render.py all
    python3 distribution/play/tools/play_render.py icon feature screenshots scan-sample

Commands:
  icon         512x512 RGBA store icon, drawn from the same geometry as the launcher icon.
  feature      1024x500 RGB feature graphic.
  screenshots  1080x1920 RGB phone screenshots: headline on top of each raw emulator capture,
               in the order of distribution/play/source/screenshots.json.
  scan-sample  Invented lottery slip used to demo scanning (written to distribution/play/build/).
  all          icon, feature and screenshots.
"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import play_icon  # noqa: E402

from PIL import Image, ImageDraw, ImageFont  # noqa: E402

ROOT = play_icon.ROOT
PLAY = os.path.join(ROOT, "distribution", "play")
LISTING_IMAGES = os.path.join(PLAY, "listing", "es-ES", "images")
SHOTS_DIR = os.path.join(LISTING_IMAGES, "phoneScreenshots")
SOURCE = os.path.join(PLAY, "source")
RAW_DIR = os.path.join(SOURCE, "screenshots", "raw")
FONT = os.path.join(SOURCE, "fonts", "Roboto-Regular.ttf")
BUILD = os.path.join(PLAY, "build")

BLUE = (0, 0x7A, 0xC0)
BLUE_LIGHT = (0xD6, 0xE8, 0xF5)
WHITE = (255, 255, 255)

ICON_SIZE = 512
FEATURE_SIZE = (1024, 500)
SHOT_SIZE = (1080, 1920)
SS = 2


def font(size, weight=400):
    f = ImageFont.truetype(FONT, size)
    f.set_variation_by_axes([weight, 100, 0])
    return f


def text_width(draw, text, f):
    return draw.textlength(text, font=f)


def wrap(draw, text, f, max_width):
    lines, line = [], ""
    for word in text.split():
        trial = (line + " " + word).strip()
        if line and text_width(draw, trial, f) > max_width:
            lines.append(line)
            line = word
        else:
            line = trial
    if line:
        lines.append(line)
    return lines


def balanced_wrap(draw, text, f, max_width):
    """Same number of lines as the greedy wrap, with the narrowest width that keeps it, so no word is left alone."""
    count = len(wrap(draw, text, f, max_width))
    lo, hi = 1, int(max_width)
    while lo < hi:
        mid = (lo + hi) // 2
        if len(wrap(draw, text, f, mid)) <= count:
            hi = mid
        else:
            lo = mid + 1
    return wrap(draw, text, f, hi)


def fit_font(draw, text, max_width, start, weight, floor=12):
    size = start
    while size > floor and text_width(draw, text, font(size, weight)) > max_width:
        size -= 2
    return font(size, weight)


def rounded_mask(size, radius):
    big = Image.new("L", (size[0] * SS, size[1] * SS), 0)
    ImageDraw.Draw(big).rounded_rectangle((0, 0, big.width - 1, big.height - 1),
                                          radius=radius * SS, fill=255)
    return big.resize(size, Image.LANCZOS)


def icon_image(size):
    colour, _mono, _k = play_icon.build()
    return play_icon.rasterize(colour, size)


def render_icon():
    os.makedirs(LISTING_IMAGES, exist_ok=True)
    image = icon_image(ICON_SIZE).convert("RGBA")
    path = os.path.join(LISTING_IMAGES, "icon.png")
    image.save(path, optimize=True)
    return path


def render_feature():
    os.makedirs(LISTING_IMAGES, exist_ok=True)
    w, h = FEATURE_SIZE
    canvas = Image.new("RGB", FEATURE_SIZE, BLUE)
    tile = 340
    x0, y0 = 70, (h - tile) // 2
    canvas.paste(WHITE, (x0, y0), rounded_mask((tile, tile), 64))
    inner = 300
    canvas.paste(icon_image(inner), (x0 + (tile - inner) // 2, y0 + (tile - inner) // 2))

    draw = ImageDraw.Draw(canvas)
    left = x0 + tile + 60
    width = w - left - 50
    title = "¿Ya soy millonario?"
    tf = fit_font(draw, title, width, 80, 700)
    sub = "Comprueba tus décimos de Navidad"
    sf = font(29, 400)
    sub_lines = wrap(draw, sub, sf, width)
    title_h = tf.size
    gap = 22
    sub_h = int(sf.size * 1.25) * len(sub_lines)
    top = (h - (title_h + gap + sub_h)) // 2
    draw.text((left, top), title, font=tf, fill=WHITE)
    y = top + title_h + gap
    for line in sub_lines:
        draw.text((left, y), line, font=sf, fill=BLUE_LIGHT)
        y += int(sf.size * 1.25)
    path = os.path.join(LISTING_IMAGES, "featureGraphic.png")
    canvas.save(path, optimize=True)
    return path


def read_shots():
    with open(os.path.join(SOURCE, "screenshots.json"), encoding="utf-8") as f:
        return json.load(f)


def render_screenshots():
    entries = read_shots()
    os.makedirs(SHOTS_DIR, exist_ok=True)
    for name in os.listdir(SHOTS_DIR):
        if name.lower().endswith(".png"):
            os.remove(os.path.join(SHOTS_DIR, name))
    w, h = SHOT_SIZE
    written = []
    for index, entry in enumerate(entries, start=1):
        canvas = Image.new("RGB", SHOT_SIZE, BLUE)
        draw = ImageDraw.Draw(canvas)
        hf = font(76, 700)
        lines = []
        for part in entry["headline"].split("\n"):
            lines += balanced_wrap(draw, part, hf, w - 140)
        line_h = int(hf.size * 1.15)
        y = 90
        for line in lines:
            draw.text(((w - text_width(draw, line, hf)) / 2, y), line, font=hf, fill=WHITE)
            y += line_h
        top = y + 50
        raw = Image.open(os.path.join(RAW_DIR, entry["raw"])).convert("RGB")
        box_w, box_h = w - 160, h - top - 80
        scale = min(box_w / raw.width, box_h / raw.height)
        shot = raw.resize((round(raw.width * scale), round(raw.height * scale)), Image.LANCZOS)
        canvas.paste(shot, ((w - shot.width) // 2, top), rounded_mask(shot.size, 56))
        stem = os.path.splitext(entry["raw"])[0]
        path = os.path.join(SHOTS_DIR, "%d_%s.png" % (index, stem))
        canvas.save(path, optimize=True)
        written.append(path)
    return written


def render_scan_sample():
    """An invented slip: made-up association, made-up number, no marks of any real operator."""
    os.makedirs(BUILD, exist_ok=True)
    w, h = 1400, 900
    paper = Image.new("RGB", (w, h), (0xFB, 0xF6, 0xE9))
    d = ImageDraw.Draw(paper)
    ink = (0x2E, 0x2E, 0x2E)
    d.rectangle((24, 24, w - 25, h - 25), outline=(0xC9, 0xB2, 0x7A), width=6)

    def centred(text, y, f, fill=ink):
        d.text(((w - text_width(d, text, f)) / 2, y), text, font=f, fill=fill)

    centred("ASOCIACIÓN CULTURAL LA ENCINA", 70, font(54, 700))
    centred("PAPELETA DE LOTERÍA DE NAVIDAD", 150, font(40, 500))
    centred("Nº 73856", 270, font(250, 700), (0x2F, 0x4C, 0x7A))
    centred("Juega 5 € en cada número", 600, font(60, 500))
    centred("Gracias por tu colaboración", 730, font(40, 400), (0x8E, 0x3B, 0x2E))
    path = os.path.join(BUILD, "papeleta-ejemplo.png")
    paper.save(path)
    return path


COMMANDS = {
    "icon": render_icon,
    "feature": render_feature,
    "screenshots": render_screenshots,
    "scan-sample": render_scan_sample,
}


def main(argv):
    if not argv or any(a not in COMMANDS and a != "all" for a in argv):
        sys.stderr.write(__doc__)
        return 2
    names = []
    for a in argv:
        names += ["icon", "feature", "screenshots"] if a == "all" else [a]
    for name in names:
        result = COMMANDS[name]()
        for path in result if isinstance(result, list) else [result]:
            print("wrote", os.path.relpath(path, ROOT))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
