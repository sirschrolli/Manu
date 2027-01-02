"""Das Zeichen für den Blütenduft (seit Vorschau 36): eine rosa Blüte, von der zwei Duftschwaden aufsteigen; 18 × 18 wie alle Zustände.    python3 tools/garten_zeichen.py"""
import math
from pathlib import Path

from PIL import Image, ImageDraw

Z = Path(__file__).resolve().parents[1] / "src/main/resources/assets/kingdomsatwar/textures/mob_effect/blossom_scent.png"
g = 16
b = Image.new("RGBA", (18 * g, 18 * g), (0, 0, 0, 0))
m = (7.4 * g, 11.6 * g)
for lage, r, farbe in ((0, 5.9, (122, 36, 78, 255)), (1, 5.1, (240, 140, 186, 255)), (2, 3.3, (255, 196, 222, 255))):
    for k in range(5):
        w = k * 2 * math.pi / 5 - math.pi / 2
        p = (m[0] + math.cos(w) * r * 0.52 * g, m[1] + math.sin(w) * r * 0.52 * g)
        q = r * 0.50 * g
        ImageDraw.Draw(b).ellipse((p[0] - q, p[1] - q, p[0] + q, p[1] + q), fill=farbe)
d = ImageDraw.Draw(b)
d.rectangle((6 * g, 10 * g, 9 * g - 1, 13 * g - 1), fill=(250, 206, 76, 255))
d.rectangle((6 * g, 12 * g, 9 * g - 1, 13 * g - 1), fill=(222, 160, 44, 255))
d.rectangle((7 * g, 10 * g, 8 * g - 1, 11 * g - 1), fill=(255, 236, 150, 255))
for x0, y0, h in ((9.5, 5.2, 4.6), (13.4, 7.0, 6.2)):
    weg = [((x0 + 0.95 * math.sin(t * 5.6)) * g, (y0 - t * h) * g) for t in [i / 30 for i in range(31)]]
    d.line(weg, fill=(108, 64, 128, 235), width=int(1.7 * g), joint="curve")
    d.line(weg, fill=(236, 212, 252, 255), width=int(0.9 * g), joint="curve")
klein = b.resize((18, 18), Image.LANCZOS)
klein.putalpha(klein.getchannel("A").point(lambda a: 0 if a < 70 else min(255, int(a * 1.25))))
klein.save(Z, optimize=True)
klein.resize((360, 360), 0).save("/tmp/vs/duft.png") if Path("/tmp/vs").is_dir() else None
