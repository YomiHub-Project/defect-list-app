"""Logo cho Yomi-Defect List App. Dùng: python tools/make_logo.py <logo 2048 px>"""
import io, os, struct, sys
from PIL import Image
root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
src = Image.open(sys.argv[1]).convert("RGBA"); src = src.crop(src.getbbox())
def art(w, h, frac, bg=None):
    im = Image.new("RGBA", (w, h), bg or (0, 0, 0, 0)); s = max(1, round(min(w, h) * frac))
    im.alpha_composite(src.resize((s, s), Image.LANCZOS), ((w - s) // 2, (h - s) // 2)); return im
def save(im, *p):
    p = os.path.join(root, *p); os.makedirs(os.path.dirname(p), exist_ok=True); im.save(p, optimize=True)
for n in (1024, 512, 192, 128, 48): save(art(n, n, 1), "assets", f"icon-{n}.png")
save(art(192, 192, 1), "icon.png")
for d, n in dict(mdpi=48, hdpi=72, xhdpi=96, xxhdpi=144, xxxhdpi=192).items():
    save(art(n, n, .92), "android", "res", f"mipmap-{d}", "ic_launcher.png")
    f = n * 108 // 48; save(art(f, f, 60 / 108), "android", "res", f"mipmap-{d}", "ic_launcher_foreground.png")
A = ("packaging", "appx", "Assets"); navy = (0x0E, 0x14, 0x28, 255)
for name, w, h, fr, bg, scales in (("Square44x44Logo", 44, 44, .95, None, (100, 125, 150, 200, 400)), ("StoreLogo", 50, 50, .96, None, (100, 125, 150, 200, 400)), ("Square71x71Logo", 71, 71, .76, None, (100, 125, 150, 200)), ("Square150x150Logo", 150, 150, .76, None, (100, 125, 150, 200)), ("Square310x310Logo", 310, 310, .76, None, (100, 200)), ("Wide310x150Logo", 310, 150, .76, navy, (100, 125, 150, 200)), ("SplashScreen", 620, 300, .6, navy, (100, 125, 150, 200))):
    for s in scales: save(art(round(w * s / 100), round(h * s / 100), fr, bg), *A, f"{name}.scale-{s}.png")
for n in (16, 24, 32, 48, 256):
    for suf in ("", "_altform-unplated"): save(art(n, n, 1), *A, f"Square44x44Logo.targetsize-{n}{suf}.png")
ims = []                                              # ICO: nhỏ = BMP 32 bit (Windows 7), từ 40 = PNG
for n in (16, 20, 24, 32, 40, 48, 64, 96, 128, 256):
    im = art(n, n, 1)
    if n < 40:
        px = im.load(); d = struct.pack("<IiiHHIIiiII", 40, n, n * 2, 1, 32, 0, 0, 0, 0, 0, 0)
        for y in range(n - 1, -1, -1):
            for x in range(n): r, g, b, a = px[x, y]; d += bytes((b, g, r, a))
        d += bytes(((n + 31) // 32 * 4) * n)
    else: b = io.BytesIO(); im.save(b, "PNG", optimize=True); d = b.getvalue()
    ims.append((n, d))
off = 6 + 16 * len(ims); out = struct.pack("<HHH", 0, 1, len(ims))
for n, d in ims: out += struct.pack("<BBBBHHII", n % 256, n % 256, 0, 0, 1, 32, len(d), off); off += len(d)
open(os.path.join(root, "windows", "res", "app.ico"), "wb").write(out + b"".join(d for _, d in ims))
