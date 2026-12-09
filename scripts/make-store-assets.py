#!/usr/bin/env python3
"""Genera los recursos gráficos de la ficha de Google Play.

Salida (en store/):
    icon-512.png                    icono 512x512, sin transparencia
    feature-graphic-1024x500.png    gráfico destacado 1024x500

No requiere dependencias del proyecto Android: solo Pillow.

Uso:
    python3 scripts/make-store-assets.py
"""

from __future__ import annotations

import math
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "store"
FONT_DIR = Path("/usr/share/fonts/truetype/dejavu")

START = (4, 6, 13)       # #04060D
END = (10, 0, 24)        # #0A0018
CYAN = (0, 240, 255)     # #00F0FF
MAGENTA = (255, 43, 214) # #FF2BD6
GREEN = (57, 255, 20)    # #39FF14
WHITE = (235, 245, 255)

SUPERSAMPLE = 4


def gradient(size: tuple[int, int], start: tuple[int, int, int], end: tuple[int, int, int]) -> Image.Image:
    """Gradiente diagonal suave de start (arriba-izquierda) a end (abajo-derecha)."""
    base = Image.new("RGB", (2, 2))
    base.putpixel((0, 0), start)
    base.putpixel((1, 0), start)
    base.putpixel((0, 1), end)
    base.putpixel((1, 1), end)
    return base.resize(size, Image.BICUBIC)


def bezier(p0, p1, p2, p3, steps: int = 40) -> list[tuple[float, float]]:
    puntos = []
    for i in range(steps + 1):
        t = i / steps
        u = 1 - t
        x = u**3 * p0[0] + 3 * u**2 * t * p1[0] + 3 * u * t**2 * p2[0] + t**3 * p3[0]
        y = u**3 * p0[1] + 3 * u**2 * t * p1[1] + 3 * u * t**2 * p2[1] + t**3 * p3[1]
        puntos.append((x, y))
    return puntos


def draw_glow(layer: Image.Image, puntos, color, ancho, radio) -> None:
    ImageDraw.Draw(layer).line(puntos, fill=color + (150,), width=ancho, joint="curve")
    capa = layer.filter(ImageFilter.GaussianBlur(radio))
    layer.alpha_composite(capa)


def draw_icon(size: int) -> Image.Image:
    s = size * SUPERSAMPLE
    escala = s / 108.0
    img = gradient((s, s), START, END).convert("RGBA")

    def p(x: float, y: float) -> tuple[float, float]:
        return (x * escala, y * escala)

    def ancho(v: float) -> int:
        return max(1, int(round(v * escala)))

    glow = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(glow)
    r = 30 * escala
    cx, cy = p(54, 54)
    # Halo del globo.
    d.ellipse((cx - r, cy - r, cx + r, cy + r), outline=CYAN + (160,), width=ancho(4.5))
    meridianos = [
        bezier(p(54, 24), p(42, 40), p(42, 68), p(54, 84)),
        bezier(p(54, 24), p(66, 40), p(66, 68), p(54, 84)),
    ]
    for m in meridianos:
        d.line(m, fill=CYAN + (160,), width=ancho(3), joint="curve")
    for y, x0, x1, w in [(54, 24, 84, 3), (40, 28, 80, 2.5), (68, 28, 80, 2.5)]:
        d.line([p(x0, y), p(x1, y)], fill=CYAN + (160,), width=ancho(w))
    d.line([p(38, 88), p(64, 88), p(58, 82)], fill=MAGENTA + (160,), width=ancho(4), joint="curve")
    d.line([p(70, 20), p(44, 20), p(50, 26)], fill=GREEN + (160,), width=ancho(4), joint="curve")
    img.alpha_composite(glow.filter(ImageFilter.GaussianBlur(ancho(2))))

    # Trazo nítido encima.
    d = ImageDraw.Draw(img)
    d.ellipse((cx - r, cy - r, cx + r, cy + r), outline=CYAN + (255,), width=ancho(4.5))
    for m in meridianos:
        d.line(m, fill=CYAN + (255,), width=ancho(3), joint="curve")
    for y, x0, x1, w in [(54, 24, 84, 3), (40, 28, 80, 2.5), (68, 28, 80, 2.5)]:
        d.line([p(x0, y), p(x1, y)], fill=CYAN + (255,), width=ancho(w))
    d.line([p(38, 88), p(64, 88), p(58, 82)], fill=MAGENTA + (255,), width=ancho(4), joint="curve")
    d.line([p(70, 20), p(44, 20), p(50, 26)], fill=GREEN + (255,), width=ancho(4), joint="curve")

    return img.resize((size, size), Image.LANCZOS).convert("RGB")


def texto_con_glow(layer: Image.Image, xy, texto, font, color, radio) -> None:
    d = ImageDraw.Draw(layer)
    d.text(xy, texto, font=font, fill=color + (255,))
    layer.alpha_composite(layer.filter(ImageFilter.GaussianBlur(radio)))


def draw_feature() -> Image.Image:
    w, h = 1024, 500
    s = 2
    W, H = w * s, h * s
    img = gradient((W, H), START, END).convert("RGBA")

    # Rejilla tenue.
    grid = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    gd = ImageDraw.Draw(grid)
    paso = 64 * s
    for x in range(0, W, paso):
        gd.line([(x, 0), (x, H)], fill=CYAN + (18,), width=1)
    for y in range(0, H, paso):
        gd.line([(0, y), (W, y)], fill=CYAN + (18,), width=1)
    img.alpha_composite(grid)

    # Globo a la izquierda.
    cx, cy, r = 180 * s, 250 * s, 120 * s
    glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(glow)
    d.ellipse((cx - r, cy - r, cx + r, cy + r), outline=CYAN + (170,), width=10 * s)
    d.line(bezier((cx, cy - r), (cx - r * 0.45, cy - r * 0.35), (cx - r * 0.45, cy + r * 0.35), (cx, cy + r)), fill=CYAN + (170,), width=6 * s, joint="curve")
    d.line(bezier((cx, cy - r), (cx + r * 0.45, cy - r * 0.35), (cx + r * 0.45, cy + r * 0.35), (cx, cy + r)), fill=CYAN + (170,), width=6 * s, joint="curve")
    for dy in (-r * 0.45, 0, r * 0.45):
        ancho = math.sqrt(max(0.0, r * r - dy * dy))
        d.line([(cx - ancho, cy + dy), (cx + ancho, cy + dy)], fill=CYAN + (170,), width=6 * s)
    img.alpha_composite(glow.filter(ImageFilter.GaussianBlur(18 * s)))
    d = ImageDraw.Draw(img)
    d.ellipse((cx - r, cy - r, cx + r, cy + r), outline=CYAN + (255,), width=10 * s)
    d.line(bezier((cx, cy - r), (cx - r * 0.45, cy - r * 0.35), (cx - r * 0.45, cy + r * 0.35), (cx, cy + r)), fill=CYAN + (255,), width=6 * s, joint="curve")
    d.line(bezier((cx, cy - r), (cx + r * 0.45, cy - r * 0.35), (cx + r * 0.45, cy + r * 0.35), (cx, cy + r)), fill=CYAN + (255,), width=6 * s, joint="curve")
    for dy in (-r * 0.45, 0, r * 0.45):
        ancho = math.sqrt(max(0.0, r * r - dy * dy))
        d.line([(cx - ancho, cy + dy), (cx + ancho, cy + dy)], fill=CYAN + (255,), width=6 * s)

    # Texto.
    bold = ImageFont.truetype(str(FONT_DIR / "DejaVuSans-Bold.ttf"), 72 * s)
    regular = ImageFont.truetype(str(FONT_DIR / "DejaVuSans.ttf"), 28 * s)
    glow_text = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(glow_text).text((350 * s, 140 * s), "NeonTranslate", font=bold, fill=CYAN + (255,))
    glow_text.alpha_composite(glow_text.filter(ImageFilter.GaussianBlur(14 * s)))
    img.alpha_composite(glow_text)
    d = ImageDraw.Draw(img)
    d.text((350 * s, 140 * s), "NeonTranslate", font=bold, fill=WHITE + (255,))
    d.text(
        (356 * s, 250 * s),
        "Traducción con IA local · Offline · Voz · OCR",
        font=regular,
        fill=CYAN + (235,),
    )
    # Línea de acento.
    d.line([(356 * s, 320 * s), (620 * s, 320 * s)], fill=MAGENTA + (255,), width=5 * s)

    return img.resize((w, h), Image.LANCZOS).convert("RGB")


def main() -> int:
    OUT.mkdir(parents=True, exist_ok=True)
    icono = draw_icon(512)
    icono.save(OUT / "icon-512.png", "PNG", optimize=True)
    feature = draw_feature()
    feature.save(OUT / "feature-graphic-1024x500.png", "PNG", optimize=True)
    print("store/icon-512.png")
    print("store/feature-graphic-1024x500.png")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
