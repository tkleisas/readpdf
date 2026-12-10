#!/usr/bin/env python3
"""Generate ReadPDF Play Store icon, feature graphic, screenshots and site art."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import math

ROOT = Path(__file__).resolve().parents[1]
PLAY = ROOT / "playstore"
DOCS = ROOT / "docs" / "assets"
PLAY.mkdir(parents=True, exist_ok=True)

TEAL_DARK = (16, 48, 42)
TEAL_ICON = (18, 60, 54)
PAGE = (255, 247, 242)
FOLD = (184, 216, 208)
TEAL = (6, 91, 76)
TEAL_LIGHT = (155, 213, 197)
SAND = (232, 214, 181)
CREAM = (250, 247, 239)
INK = (20, 27, 24)
ORANGE = (196, 101, 69)
FONT_BOLD = "/usr/share/fonts/truetype/noto/NotoSans-Bold.ttf"
FONT_REG = "/usr/share/fonts/truetype/noto/NotoSans-Regular.ttf"
FONT_ITAL = "/usr/share/fonts/truetype/noto/NotoSans-Italic.ttf"


def font(path, size):
    return ImageFont.truetype(path, size)


def rounded(draw, box, radius, fill, outline=None, width=0):
    draw.rounded_rectangle(box, radius=radius, fill=fill, outline=outline, width=width)


def vertical_gradient(size, top, bottom):
    im = Image.new("RGB", size, top)
    d = ImageDraw.Draw(im)
    w, h = size
    for y in range(h):
        t = y / max(1, h - 1)
        c = tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3))
        d.line([(0, y), (w, y)], fill=c)
    return im


def icon_master(size=2048):
    """Render the ReadPDF launcher mark at store resolution.

    Mirrors app/src/main/res/drawable/ic_launcher_foreground.xml:
    cream page, folded corner, three dark teal text lines on the teal field.
    """
    im = Image.new("RGBA", (size, size), TEAL_ICON + (255,))
    # A very soft light from the upper left keeps the flat launcher mark from
    # looking dead on large store surfaces.
    glow = Image.new("L", (size, size), 0)
    gd = ImageDraw.Draw(glow)
    gd.ellipse((-size // 4, -size // 3, size, size), fill=55)
    glow = glow.filter(ImageFilter.GaussianBlur(size // 8))
    glow_col = Image.new("RGBA", (size, size), (26, 74, 67, 255))
    im = Image.composite(glow_col, im, glow.point(lambda v: int(v * 0.45)))

    page_w, page_h = int(size * 0.47), int(size * 0.60)
    left = (size - page_w) // 2
    top = (size - page_h) // 2
    radius = max(6, size // 38)

    shadow = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    sd = ImageDraw.Draw(shadow)
    rounded(
        sd,
        (
            left + size // 90,
            top + size // 70,
            left + page_w + size // 90,
            top + page_h + size // 70,
        ),
        radius,
        (0, 0, 0, 135),
    )
    shadow = shadow.filter(ImageFilter.GaussianBlur(size // 90))
    im = Image.alpha_composite(im, shadow)

    d = ImageDraw.Draw(im)
    page_box = (left, top, left + page_w, top + page_h)
    rounded(d, page_box, radius, PAGE + (255,))
    fold = int(page_w * 0.28)
    d.polygon(
        [
            (left + page_w - fold, top),
            (left + page_w, top + fold),
            (left + page_w - fold, top + fold),
        ],
        fill=FOLD + (255,),
    )
    d.line(
        [
            (left + page_w - fold, top),
            (left + page_w - fold, top + fold),
            (left + page_w, top + fold),
        ],
        fill=(166, 203, 194),
        width=max(2, size // 900),
    )

    line_left = left + int(page_w * 0.20)
    line_right = left + int(page_w * 0.84)
    line_h = max(4, int(page_h * 0.055))
    widths = [1.0, 1.0, 0.68]
    y = top + int(page_h * 0.38)
    for wf in widths:
        right = line_left + int((line_right - line_left) * wf)
        rounded(d, (line_left, y, right, y + line_h), line_h // 2, TEAL_ICON + (255,))
        y += int(page_h * 0.148)
    return im


def feature_graphic_base(width=1024, height=500):
    im = vertical_gradient((width, height), (12, 42, 37), (26, 78, 67)).convert("RGBA")
    d = ImageDraw.Draw(im)
    # Faint concentric rings anchored off the right edge. They stay clear of
    # the wordmark and tagline on the left.
    cx, cy = width + 40, height // 2
    for r, alpha in [(300, 24), (240, 24), (180, 26)]:
        d.ellipse((cx - r, cy - r, cx + r, cy + r), outline=(155, 213, 197, alpha), width=2)
    return im


def make_icon():
    master = icon_master()
    master.resize((1024, 1024), Image.LANCZOS).save(PLAY / "icon" / "readpdf-icon-1024.png")
    master.resize((512, 512), Image.LANCZOS).save(PLAY / "icon" / "readpdf-icon-512.png")
    master.resize((512, 512), Image.LANCZOS).save(DOCS / "readpdf-icon-512.png")
    master.resize((192, 192), Image.LANCZOS).save(DOCS / "readpdf-icon-192.png")
    master.resize((64, 64), Image.LANCZOS).save(DOCS / "favicon.png")


def make_feature_graphic(screenshot_path=None):
    im = feature_graphic_base(1024, 500)
    icon = icon_master().resize((260, 260), Image.LANCZOS)
    mask = Image.new("L", (260, 260), 0)
    md = ImageDraw.Draw(mask)
    md.rounded_rectangle((0, 0, 260, 260), radius=46, fill=255)
    im.paste(icon, (64, 120), mask)
    d = ImageDraw.Draw(im)
    d.text((350, 98), "ReadPDF", font=font(FONT_BOLD, 72), fill=CREAM)
    d.text((352, 184), "A quiet, local PDF reader.", font=font(FONT_REG, 27), fill=SAND)
    d.text((352, 232), "Fast. Private. Yours.", font=font(FONT_BOLD, 24), fill=TEAL_LIGHT)
    ticks = ["TABLETS + PHONES", "OFFLINE", "NO TRACKING"]
    x = 352
    for tick in ticks:
        bbox = d.textbbox((0, 0), tick, font=font(FONT_BOLD, 13))
        w = bbox[2] - bbox[0] + 26
        rounded(d, (x, 290, x + w, 318), 14, (40, 95, 82, 255))
        d.text((x + 13, 296), tick, font=font(FONT_BOLD, 13), fill=TEAL_LIGHT)
        x += w + 10
    im.convert("RGB").save(PLAY / "feature-graphic" / "readpdf-feature-graphic-1024x500.png", quality=95)
    im.convert("RGB").save(DOCS / "feature-graphic.png", quality=95)


if __name__ == "__main__":
    make_icon()
    make_feature_graphic()
    print("icon and feature graphic generated")
