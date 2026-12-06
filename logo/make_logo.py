"""Tạo logo OpenNetCon (PNG 1024 + 512). Chạy: python3 make_logo.py"""
import numpy as np
from PIL import Image, ImageDraw

OUT, SS = 1024, 4
N = OUT * SS
k = N / 108 * 1.25
c = N / 2

yy, xx = np.mgrid[0:N, 0:N].astype(np.float32)
t = ((xx + yy) / (2 * (N - 1)))[..., None]
a = np.array([0x12, 0x3A, 0x7A], np.float32)
b = np.array([0x07, 0x0F, 0x22], np.float32)
bg = Image.fromarray((a * (1 - t) + b * t).astype(np.uint8), "RGB").convert("RGBA")

layer = Image.new("RGBA", (N, N), (0, 0, 0, 0))
d = ImageDraw.Draw(layer)

def P(dx, dy):
    return (c + dx * k, c + dy * k)

def dot(at, r, fill):
    x, y = P(*at)
    d.ellipse([x - r * k, y - r * k, x + r * k, y + r * k], fill=fill)

def arc(center, r, start, end, width, fill, round_caps=False):
    x, y = P(*center)
    ro = (r + width / 2) * k
    d.arc([x - ro, y - ro, x + ro, y + ro], start=start, end=end, fill=fill, width=int(width * k))
    if round_caps:
        import math
        for ang in (start, end):
            ex = center[0] + r * math.cos(math.radians(ang))
            ey = center[1] + r * math.sin(math.radians(ang))
            dot((ex, ey), width / 2, fill)

CYAN = (0x22, 0xD3, 0xEE, 255)
SKY = (0x7D, 0xD3, 0xFC, 255)

arc((0, 0), 28, -23, 293, 5, CYAN)
for r in (8, 15, 22):
    arc((0, 7), r, -132, -48, 3.4, SKY, round_caps=True)
dot((0, 7), 3, (255, 255, 255, 255))
dot((10.94, -25.77), 5, (0x34, 0xD3, 0x99, 255))
dot((25.77, -10.94), 5, (0x60, 0xA5, 0xFA, 255))

img = Image.alpha_composite(bg, layer)
mask = Image.new("L", (N, N), 0)
ImageDraw.Draw(mask).rounded_rectangle([0, 0, N - 1, N - 1], radius=int(N * 0.22), fill=255)
img.putalpha(mask)
img = img.resize((OUT, OUT), Image.LANCZOS)
img.save("opennetcon_logo_1024.png")
img.resize((512, 512), Image.LANCZOS).save("opennetcon_logo_512.png")
print("ok")
