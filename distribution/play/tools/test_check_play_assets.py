import json
import os
import shutil
import struct
import tempfile
import unittest
import zlib

import check_play_assets as check


def png(width, height, color_type=2, trns=False):
    channels = {0: 1, 2: 3, 4: 2, 6: 4}[color_type]
    row = b"\x00" + b"\x80" * (width * channels)
    idat = zlib.compress(row * height)

    def chunk(kind, body):
        return struct.pack(">I", len(body)) + kind + body + struct.pack(">I", zlib.crc32(kind + body))

    out = check.PNG_SIGNATURE
    out += chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, color_type, 0, 0, 0))
    if trns:
        out += chunk(b"tRNS", b"\x00\x00\x00\x00\x00\x00")
    return out + chunk(b"IDAT", idat) + chunk(b"IEND", b"")


def jpeg(width, height):
    sof = struct.pack(">BHHB", 8, height, width, 1) + b"\x01\x11\x00"
    return b"\xff\xd8" + b"\xff\xc0" + struct.pack(">H", len(sof) + 2) + sof + b"\xff\xd9"


VALID_FULL = "Comprueba tus números.\n\n" + check.NOTICE + ".\n"


class CheckPlayAssetsTest(unittest.TestCase):
    def setUp(self):
        self.root = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.root)
        self.listing = os.path.join(self.root, check.LISTING)
        self.images = os.path.join(self.listing, "images")
        self.shots = os.path.join(self.images, "phoneScreenshots")
        self.source = os.path.join(self.root, check.SOURCE)
        self.raw = os.path.join(self.source, "screenshots", "raw")
        for d in (self.shots, self.raw):
            os.makedirs(d)
        self.write(os.path.join(self.images, "icon.png"), png(512, 512, 6))
        self.write(os.path.join(self.images, "featureGraphic.png"), png(1024, 500, 2))
        entries = []
        for i in range(1, 5):
            self.write(os.path.join(self.shots, "%d_shot.png" % i), png(1080, 1920, 2))
            self.write(os.path.join(self.raw, "raw%d.png" % i), png(10, 10, 2))
            entries.append({"raw": "raw%d.png" % i, "headline": "h%d" % i})
        self.write(os.path.join(self.source, "screenshots.json"), json.dumps(entries).encode())
        self.text("title.txt", "¿Ya soy millonario?\n")
        self.text("short_description.txt", "Comprueba tus números de la Lotería de Navidad.\n")
        self.text("full_description.txt", VALID_FULL)

    def write(self, path, data):
        with open(path, "wb") as f:
            f.write(data)

    def text(self, name, content):
        self.write(os.path.join(self.listing, name), content.encode("utf-8"))

    def failures(self):
        return check.run(self.root)

    def assertRule(self, rule, filename):
        lines = [l for l in self.failures() if ": %s: " % rule in l and filename in l]
        self.assertTrue(lines, "no %s failure for %s in %r" % (rule, filename, self.failures()))

    def test_valid_fixture_passes(self):
        self.assertEqual([], self.failures())
        self.assertEqual(0, check.main(["--root", self.root]))

    def test_failure_exits_non_zero_and_names_file_and_rule(self):
        self.text("title.txt", "x" * 31)
        self.assertEqual(1, check.main(["--root", self.root]))
        self.assertRule("title-length", "title.txt")

    def test_short_description_too_long(self):
        self.text("short_description.txt", "x" * 81)
        self.assertRule("short-length", "short_description.txt")

    def test_full_description_too_long(self):
        self.text("full_description.txt", VALID_FULL + "x" * 4000)
        self.assertRule("full-length", "full_description.txt")

    def test_empty_text(self):
        self.text("title.txt", "\n")
        self.assertRule("title-length", "title.txt")

    def test_length_counts_characters_not_bytes(self):
        self.text("title.txt", "ñ" * 30)
        self.assertEqual([], self.failures())

    def test_missing_notice(self):
        self.text("full_description.txt", "Comprueba tus números.")
        self.assertRule("notice", "full_description.txt")

    def test_brand_outside_notice(self):
        self.text("full_description.txt", VALID_FULL + "Datos de SELAE.")
        self.assertRule("brand", "full_description.txt")

    def test_brand_in_title_and_short(self):
        self.text("title.txt", "Loterías y Apuestas\n")
        self.assertEqual([], self.failures())
        self.text("title.txt", "App LAE\n")
        self.assertRule("brand", "title.txt")
        self.text("short_description.txt", "Por loteriasyapuestas.es\n")
        self.assertRule("brand", "short_description.txt")

    def test_brand_inside_notice_is_allowed(self):
        self.assertEqual([], [l for l in self.failures() if ": brand: " in l])

    def test_icon_wrong_size(self):
        self.write(os.path.join(self.images, "icon.png"), png(256, 256, 6))
        self.assertRule("icon-size", "icon.png")

    def test_icon_not_rgba(self):
        self.write(os.path.join(self.images, "icon.png"), png(512, 512, 2))
        self.assertRule("icon-format", "icon.png")

    def test_icon_jpeg_is_rejected(self):
        self.write(os.path.join(self.images, "icon.png"), jpeg(512, 512))
        self.assertRule("icon-format", "icon.png")

    def test_feature_wrong_size(self):
        self.write(os.path.join(self.images, "featureGraphic.png"), png(1024, 501, 2))
        self.assertRule("feature-size", "featureGraphic.png")

    def test_feature_with_alpha(self):
        self.write(os.path.join(self.images, "featureGraphic.png"), png(1024, 500, 6))
        self.assertRule("feature-alpha", "featureGraphic.png")

    def test_feature_with_trns(self):
        self.write(os.path.join(self.images, "featureGraphic.png"), png(1024, 500, 2, trns=True))
        self.assertRule("feature-alpha", "featureGraphic.png")

    def test_feature_jpeg_is_valid(self):
        self.write(os.path.join(self.images, "featureGraphic.png"), jpeg(1024, 500))
        self.assertEqual([], self.failures())

    def test_shot_not_9_16(self):
        self.write(os.path.join(self.shots, "1_shot.png"), png(1080, 1800, 2))
        self.assertRule("shot-size", "1_shot.png")

    def test_shot_side_below_1080(self):
        self.write(os.path.join(self.shots, "1_shot.png"), png(720, 1280, 2))
        self.assertRule("shot-size", "1_shot.png")

    def test_shot_side_above_3840(self):
        self.write(os.path.join(self.shots, "1_shot.png"), png(2160, 3840 + 80, 2))
        self.assertRule("shot-size", "1_shot.png")

    def test_shot_with_alpha(self):
        self.write(os.path.join(self.shots, "1_shot.png"), png(1080, 1920, 6))
        self.assertRule("shot-alpha", "1_shot.png")

    def test_shot_jpeg_is_valid(self):
        self.write(os.path.join(self.shots, "1_shot.png"), jpeg(1080, 1920))
        self.assertEqual([], self.failures())

    def test_too_few_shots(self):
        os.remove(os.path.join(self.shots, "4_shot.png"))
        self.assertRule("shots-count", "phoneScreenshots")

    def test_too_many_shots(self):
        for i in range(5, 10):
            self.write(os.path.join(self.shots, "%d_shot.png" % i), png(1080, 1920, 2))
        self.assertRule("shots-count", "phoneScreenshots")

    def test_shot_without_entry(self):
        self.write(os.path.join(self.shots, "5_shot.png"), png(1080, 1920, 2))
        self.assertRule("shot-source", "5_shot.png")

    def test_shot_without_raw_file(self):
        os.remove(os.path.join(self.raw, "raw2.png"))
        self.assertRule("shot-source", "2_shot.png")

    def test_missing_resources_are_reported(self):
        empty = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, empty)
        failures = check.run(empty)
        for rule in ("icon-size", "feature-size", "shots-count", "title-length", "short-length", "full-length"):
            self.assertTrue([l for l in failures if ": %s: " % rule in l], rule)

    def test_corrupt_image(self):
        self.write(os.path.join(self.images, "icon.png"), b"not an image")
        self.assertRule("icon-size", "icon.png")


if __name__ == "__main__":
    unittest.main()
