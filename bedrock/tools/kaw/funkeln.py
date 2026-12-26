"""Funkelnde Lichter sind in den Bildern der Java-Mod kleine Pluszeichen. Kreuze zeigt die Mod hier nirgends: Aus jedem wird ein runder Stern – die Winkel zwischen
seinen Strahlen füllen sich mit schwächerem Licht. Was auf festem Grund liegt oder keine vier gleichen Strahlen hat, bleibt, wie es ist."""
from __future__ import annotations

from PIL import Image

#: So lang darf ein Strahl höchstens sein (sonst ist es kein Funkeln, sondern ein Gitter oder ein Rahmen)
REACH = 6
#: Gegenstände, um die es glitzert (dazu alle Fische: Die legendären glänzen)
SPARKLING = {"fae_dust", "star_candy", "star_shard", "glitch_shard", "creator_spark", "fae_fish_blossom_butter"}


def rounded(image: Image.Image) -> Image.Image | None:
    """Das Bild mit runden Sternen – oder nichts, wenn darin nichts funkelt."""
    out = image.convert("RGBA")
    pixels, (wide, high) = out.load(), out.size
    solid = lambda x, y: 0 <= x < wide and 0 <= y < high and pixels[x, y][3] > 90  # noqa: E731
    stars = []
    for t in (2, 1):                                                       # so breit sind die Strahlen
        for y in range(high - t + 1):
            for x in range(wide - t + 1):
                if not all(solid(x + a, y + b) for a in range(t) for b in range(t)) or any(solid(x + a, y + b) for a in (-1, t) for b in (-1, t)):
                    continue
                rays = []
                for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    n, first = 0, t if a + b > 0 else 1
                    lane = lambda s, k: (x + (a * (first + k) if a > 0 else -(first + k) if a else s), y + (b * (first + k) if b > 0 else -(first + k) if b else s))  # noqa: B023, E731
                    while n <= REACH and all(solid(*lane(s, n)) for s in range(t)) and not solid(*lane(-1, n)) and not solid(*lane(t, n)):
                        n += 1
                    rays.append(n)
                # am Rand des Bilds darf ein Strahl abgeschnitten sein
                whole = [n for n, room in zip(rays, (wide - t - x, x, high - t - y, y)) if room >= max(rays)]
                if t <= max(rays) <= REACH and min(rays) >= 1 and len(whole) >= 2 and max(whole) == min(whole):
                    stars.append((x, y, t, max(rays)))
    for x, y, t, reach in stars:
        for a in range(1, max(2, reach)):
            for b in range(1, max(2, reach - a + 1)):
                for i, j in ((x + t - 1 + a, y + t - 1 + b), (x - a, y + t - 1 + b), (x + t - 1 + a, y - b), (x - a, y - b)):
                    if not (0 <= i < wide and 0 <= j < high) or solid(i, j):
                        continue
                    beside, above = (i, min(max(j, y), y + t - 1)), (min(max(i, x), x + t - 1), j)
                    near = [pixels[p] if solid(*p) else pixels[x, y] for p in (beside, above)]
                    pixels[i, j] = (*(sum(p[k] for p in near) // 2 for k in range(3)), max(96, 240 - 40 * (a + b - 1)) if reach > 1 else 110)
    return out if stars else None


def opened(source) -> Image.Image | None:
    """Dasselbe für eine Bilddatei."""
    with Image.open(source) as image:
        return rounded(image)
