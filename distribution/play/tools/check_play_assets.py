#!/usr/bin/env python3
"""Checks the Google Play listing resources against the store rules.

    python3 distribution/play/tools/check_play_assets.py [--root <repo root>]

Standard library only. Prints one line per failure, `<file>: <rule>: <detail>`,
and exits with 1 when there is any failure.
"""
import argparse
import json
import os
import re
import struct
import sys

PNG_SIGNATURE = b"\x89PNG\r\n\x1a\n"
JPEG_SOF = {0xC0, 0xC1, 0xC2, 0xC3, 0xC5, 0xC6, 0xC7, 0xC9, 0xCA, 0xCB, 0xCD, 0xCE, 0xCF}

LISTING = os.path.join("distribution", "play", "listing", "es-ES")
SOURCE = os.path.join("distribution", "play", "source")

TITLE_MAX = 30
SHORT_MAX = 80
FULL_MAX = 4000
SHOTS_MIN = 4
SHOTS_MAX = 8
SHOT_SIDE_MIN = 320
SHOT_SIDE_MAX = 3840
SHOT_SHORT_SIDE_MIN = 1080

NOTICE = "App no oficial, sin relación con Loterías y Apuestas del Estado"
BRAND = re.compile(r"Loterías y Apuestas del Estado|SELAE|\bLAE\b|loteriasyapuestas", re.IGNORECASE)


def read_image_info(path):
    """Returns (format, width, height, has_alpha, color_type, bit_depth) or raises ValueError."""
    with open(path, "rb") as f:
        data = f.read()
    if data.startswith(PNG_SIGNATURE):
        return _png_info(data)
    if data.startswith(b"\xff\xd8"):
        return _jpeg_info(data)
    raise ValueError("not a PNG or JPEG file")


def _png_info(data):
    pos = len(PNG_SIGNATURE)
    header = None
    has_trns = False
    while pos + 8 <= len(data):
        length, kind = struct.unpack(">I4s", data[pos:pos + 8])
        body = data[pos + 8:pos + 8 + length]
        if kind == b"IHDR":
            if len(body) < 13:
                raise ValueError("truncated IHDR")
            header = struct.unpack(">IIBBBBB", body[:13])
        elif kind == b"tRNS":
            has_trns = True
        elif kind == b"IDAT":
            break
        pos += 12 + length
    if header is None:
        raise ValueError("PNG without IHDR")
    width, height, depth, color_type = header[0], header[1], header[2], header[3]
    has_alpha = color_type in (4, 6) or has_trns
    return "png", width, height, has_alpha, color_type, depth


def _jpeg_info(data):
    pos = 2
    while pos + 4 <= len(data):
        if data[pos] != 0xFF:
            pos += 1
            continue
        marker = data[pos + 1]
        if marker == 0xFF:
            pos += 1
            continue
        if marker in (0xD8, 0x01) or 0xD0 <= marker <= 0xD7:
            pos += 2
            continue
        length = struct.unpack(">H", data[pos + 2:pos + 4])[0]
        if marker in JPEG_SOF:
            _, height, width = struct.unpack(">BHH", data[pos + 4:pos + 9])
            return "jpeg", width, height, False, None, None
        pos += 2 + length
    raise ValueError("JPEG without SOF")


def read_text(path):
    with open(path, encoding="utf-8") as f:
        text = f.read()
    return text[:-1] if text.endswith("\n") else text


class Report:
    def __init__(self, root):
        self.root = root
        self.failures = []

    def fail(self, path, rule, detail):
        self.failures.append("%s: %s: %s" % (os.path.relpath(path, self.root), rule, detail))


def load_image(report, path, rule):
    if not os.path.isfile(path):
        report.fail(path, rule, "file is missing")
        return None
    try:
        return read_image_info(path)
    except (ValueError, struct.error, OSError) as e:
        report.fail(path, rule, "cannot read image: %s" % e)
        return None


def check_icon(report, path):
    info = load_image(report, path, "icon-size")
    if info is None:
        return
    fmt, w, h, _, color_type, depth = info
    if (w, h) != (512, 512):
        report.fail(path, "icon-size", "expected 512x512, found %dx%d" % (w, h))
    if fmt != "png" or color_type != 6 or depth != 8:
        report.fail(path, "icon-format", "expected 32-bit RGBA PNG (8-bit, colour type 6)")


def check_feature(report, path):
    info = load_image(report, path, "feature-size")
    if info is None:
        return
    fmt, w, h, has_alpha, color_type, _ = info
    if (w, h) != (1024, 500):
        report.fail(path, "feature-size", "expected 1024x500, found %dx%d" % (w, h))
    if has_alpha or (fmt == "png" and color_type != 2):
        report.fail(path, "feature-alpha", "expected PNG colour type 2 without tRNS, or JPEG")


def check_shots(report, shots_dir, config_path):
    files = []
    if os.path.isdir(shots_dir):
        files = sorted(
            n for n in os.listdir(shots_dir) if n.lower().endswith((".png", ".jpg", ".jpeg"))
        )
    if not SHOTS_MIN <= len(files) <= SHOTS_MAX:
        report.fail(
            shots_dir, "shots-count",
            "expected %d to %d screenshots, found %d" % (SHOTS_MIN, SHOTS_MAX, len(files)),
        )

    entries = None
    if os.path.isfile(config_path):
        try:
            with open(config_path, encoding="utf-8") as f:
                entries = json.load(f)
            if not isinstance(entries, list):
                raise ValueError("expected a JSON list")
        except (ValueError, OSError) as e:
            report.fail(config_path, "shot-source", "cannot read screenshot list: %s" % e)
            entries = None
    elif files:
        report.fail(config_path, "shot-source", "file is missing")

    # Screenshots and entries pair up by order: the render writes them sorted by their numeric prefix.
    for index, name in enumerate(files):
        path = os.path.join(shots_dir, name)
        info = load_image(report, path, "shot-size")
        if info is not None:
            _, w, h, has_alpha, _, _ = info
            if not (SHOT_SIDE_MIN <= w <= SHOT_SIDE_MAX and SHOT_SIDE_MIN <= h <= SHOT_SIDE_MAX):
                report.fail(
                    path, "shot-size",
                    "sides must be between %d and %d, found %dx%d"
                    % (SHOT_SIDE_MIN, SHOT_SIDE_MAX, w, h),
                )
            if min(w, h) < SHOT_SHORT_SIDE_MIN:
                report.fail(
                    path, "shot-size",
                    "shorter side must be at least %d, found %d" % (SHOT_SHORT_SIDE_MIN, min(w, h)),
                )
            if w * 16 != h * 9:
                report.fail(path, "shot-size", "expected 9:16 portrait, found %dx%d" % (w, h))
            if has_alpha:
                report.fail(path, "shot-alpha", "screenshot must not have an alpha channel")
        if entries is None:
            continue
        if index >= len(entries) or not isinstance(entries[index], dict):
            report.fail(path, "shot-source", "no entry number %d in screenshots.json" % (index + 1))
            continue
        raw = entries[index].get("raw")
        raw_path = os.path.join(os.path.dirname(config_path), "screenshots", "raw", str(raw))
        if not raw or not os.path.isfile(raw_path):
            report.fail(path, "shot-source", "raw capture %r is missing" % raw)


def check_texts(report, listing):
    texts = {}
    limits = (
        ("title.txt", "title-length", TITLE_MAX),
        ("short_description.txt", "short-length", SHORT_MAX),
        ("full_description.txt", "full-length", FULL_MAX),
    )
    for name, rule, limit in limits:
        path = os.path.join(listing, name)
        if not os.path.isfile(path):
            report.fail(path, rule, "file is missing")
            continue
        text = read_text(path)
        texts[name] = text
        if not text.strip():
            report.fail(path, rule, "text is empty")
        elif len(text) > limit:
            report.fail(path, rule, "%d characters, limit is %d" % (len(text), limit))

    full = texts.get("full_description.txt")
    if full is not None:
        path = os.path.join(listing, "full_description.txt")
        if NOTICE not in full:
            report.fail(path, "notice", "missing the phrase %r" % NOTICE)
        if BRAND.search(full.replace(NOTICE, "")):
            report.fail(path, "brand", "brand name outside the notice")
    for name in ("title.txt", "short_description.txt"):
        if name in texts and BRAND.search(texts[name]):
            report.fail(os.path.join(listing, name), "brand", "brand name is not allowed here")


def run(root):
    report = Report(root)
    listing = os.path.join(root, LISTING)
    images = os.path.join(listing, "images")
    check_icon(report, os.path.join(images, "icon.png"))
    check_feature(report, os.path.join(images, "featureGraphic.png"))
    check_shots(
        report,
        os.path.join(images, "phoneScreenshots"),
        os.path.join(root, SOURCE, "screenshots.json"),
    )
    check_texts(report, listing)
    return report.failures


def main(argv=None):
    default_root = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", ".."))
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--root", default=default_root, help="repository root")
    args = parser.parse_args(argv)
    failures = run(os.path.abspath(args.root))
    for line in failures:
        print(line)
    if failures:
        print("%d failure(s)" % len(failures), file=sys.stderr)
        return 1
    print("Play listing OK")
    return 0


if __name__ == "__main__":
    sys.exit(main())
