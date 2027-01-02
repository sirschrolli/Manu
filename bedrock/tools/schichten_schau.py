"""Zeichnet Wesen mit ALLEN ihren Schichten, so wie das Gerät: erst das Feste, dann das Durchscheinende – einmal in der Reihenfolge des Pakets, einmal umgekehrt (am Gerät steht sie nicht fest).

    schichten_schau.py PAKET[,PAKET …] wesen[@gestalt][,…] BILD.png [--groesse 220] [--sicht 1]
Je Wesen eine Zeile, je Paket zwei Bilder. Sehen die beiden verschieden aus, flackert das Wesen im Spiel (tools/kaw/schichten.py)."""
import argparse
import re
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).resolve().parent))
import vorschau  # noqa: E402
from kaw import schichten  # noqa: E402

GROUND = np.array([[92, 84, 110], [70, 64, 86]], float)


def pick(chosen: str | None, many: int, look: int) -> int:
    return int(vorschau.truth(chosen, look, 0, float)) % many if chosen and many > 1 else 0


def layers(pack, data, look: int, seen: float) -> list:
    """[(durchscheinend, Modell, Bild, leuchtet, Deckkraft, Verborgenes)] in der Reihenfolge des Pakets."""
    d, out = pack.look(data), []
    for c in d.get("render_controllers", []):
        name = pack.name(c)
        if name not in pack.rules or pack.when(c) and not vorschau.truth(pack.when(c), look, 0):
            continue
        rule = pack.rules[name][2]
        sheets = pack.pictures(d, rule)
        chosen, names = pack.listed(d, rule, rule.get("geometry", ""), "geometries")
        shape = pack.named(d, "geometry", names[pick(chosen, len(names), look)]) if names else None
        if sheets is None or shape not in pack.shapes:
            continue
        geometry, hidden = pack.shapes[shape][2], []
        for bone in (b["name"] for b in geometry.get("bones", [])):
            shown = True
            for row in rule.get("part_visibility", []):
                for pattern, condition in row.items():
                    if re.fullmatch(pattern.replace("*", ".*"), bone):
                        shown = vorschau.truth(condition, look, 0)
            if not shown:
                hidden.append(bone)
        alpha = rule.get("color", {}).get("a", 1)
        alpha = float(alpha) if re.fullmatch(r"[\d.]+", str(alpha)) else seen
        stuff = " ".join(pack.materials(d, rule))
        out.append(("blend" in stuff, geometry, sheets[1][pick(sheets[0], len(sheets[1]), look)], bool(rule.get("ignore_lighting")) or "emissive" in stuff, alpha, hidden))
    return out


def draw(parts: list, size: int, yaw=32, pitch=12, turned=False) -> Image.Image:
    a, b = np.radians(yaw), np.radians(pitch)
    view = np.array([[1, 0, 0], [0, np.cos(b), np.sin(b)], [0, -np.sin(b), np.cos(b)]]) @ np.array([[np.cos(a), 0, np.sin(a)], [0, 1, 0], [-np.sin(a), 0, np.cos(a)]])
    faces = [[(q @ view.T, uv) for q, uv in vorschau.quads(p[1], None, p[5])] for p in parts]
    points = np.concatenate([q for f in faces for q, _ in f] or [np.zeros((1, 3))])
    low, high = points.min(0), points.max(0)
    scale, middle = size * .92 / max(high[0] - low[0], high[1] - low[1], 1), (low + high) / 2
    yy, xx = np.mgrid[0:size, 0:size]
    image, depth = GROUND[(yy // 12 + xx // 12) % 2].copy(), np.full((size, size), 1e9)
    light = np.array([-.35, .8, -.5]) / np.linalg.norm([-.35, .8, -.5])
    solid = [i for i, p in enumerate(parts) if not p[0]]
    clear = [i for i, p in enumerate(parts) if p[0]]
    for i in solid + (clear[::-1] if turned else clear):
        blended, geometry, picture, bright, strength, _ = parts[i]
        look = geometry["description"]
        tw, th = look.get("texture_width", picture.shape[1]), look.get("texture_height", picture.shape[0])
        for q, uv in faces[i]:
            x, y, z = (q[:, 0] - middle[0]) * scale + size / 2, size / 2 - (q[:, 1] - middle[1]) * scale, q[:, 2]
            n = np.cross(q[1] - q[0], q[3] - q[0])
            long = np.linalg.norm(n)
            ax, ay, bx, by = x[1] - x[0], y[1] - y[0], x[3] - x[0], y[3] - y[0]
            det = ax * by - ay * bx
            if long < 1e-9 or abs(det) < 1e-6:
                continue
            x0, x1, y0, y1 = max(0, int(x.min())), min(size, int(x.max()) + 2), max(0, int(y.min())), min(size, int(y.max()) + 2)
            if x0 >= x1 or y0 >= y1:
                continue
            px, py = np.meshgrid(np.arange(x0, x1) + .5, np.arange(y0, y1) + .5)
            s, t = ((px - x[0]) * by - (py - y[0]) * bx) / det, ((py - y[0]) * ax - (px - x[0]) * ay) / det
            u, v = uv[0, 0] + s * (uv[1, 0] - uv[0, 0]) + t * (uv[3, 0] - uv[0, 0]), uv[0, 1] + s * (uv[1, 1] - uv[0, 1]) + t * (uv[3, 1] - uv[0, 1])
            c = picture[np.clip((v / th * picture.shape[0]).astype(int), 0, picture.shape[0] - 1), np.clip((u / tw * picture.shape[1]).astype(int), 0, picture.shape[1] - 1)].astype(float)
            alpha = c[..., 3] / 255 * strength
            deep = z[0] + s * (z[1] - z[0]) + t * (z[3] - z[0])
            ok = (s >= 0) & (s <= 1) & (t >= 0) & (t <= 1) & (deep < depth[y0:y1, x0:x1] - 1e-6)     # (gleich weit weg: Der Spätere fällt durch)
            if not blended:
                ok &= alpha >= .5
                alpha = np.ones_like(alpha)
            depth[y0:y1, x0:x1][ok] = deep[ok]                             # (auch das Durchscheinende merkt sich seinen Abstand – selbst, wo nichts ist)
            shade = 1 if bright else .62 + .38 * abs(float(n @ light) / long)
            part = image[y0:y1, x0:x1]
            part[ok] = part[ok] * (1 - alpha[ok, None]) + c[ok, :3] * shade * alpha[ok, None]
    return Image.fromarray(np.clip(image, 0, 255).astype(np.uint8), "RGB")


def main():
    p = argparse.ArgumentParser()
    p.add_argument("pakete"), p.add_argument("wesen"), p.add_argument("bild")
    p.add_argument("--groesse", type=int, default=220), p.add_argument("--sicht", type=float, default=1.0), p.add_argument("--yaw", type=float, default=32)
    a = p.parse_args()
    packs, rows, n = [schichten.Pack(Path(x) / "rp") for x in a.pakete.split(",")], [], a.groesse
    for entry in a.wesen.split(","):
        name, _, look = entry.partition("@")
        row = Image.new("RGB", (n * 2 * len(packs), n + 14), (30, 28, 36))
        notes = []
        for i, pack in enumerate(packs):
            data = next(d for d in pack.entities.values() if pack.look(d)["identifier"].split(":")[-1] == name)
            parts = layers(pack, data, int(look or 0), a.sicht)
            pair = [draw(parts, n, a.yaw, turned=turned) for turned in (False, True)]
            row.paste(pair[0], (n * 2 * i, 0)), row.paste(pair[1], (n * 2 * i + n, 0))
            notes.append(int((np.abs(np.asarray(pair[0], int) - np.asarray(pair[1], int)).max(-1) > 24).sum() * 1000 / n / n))
        ImageDraw.Draw(row).text((4, n), f"{entry}: je Paket Reihenfolge und umgekehrt; verschiedene Bildpunkte in Tausendsteln {notes}", fill=(230, 220, 190))
        rows.append(row)
        print(entry, notes)
    sheet = Image.new("RGB", (rows[0].width, sum(r.height for r in rows)))
    for i, r in enumerate(rows):
        sheet.paste(r, (0, i * r.height))
    sheet.save(a.bild)


if __name__ == "__main__":
    main()
