"""
kroenung.py – was zur Großen Krönung gehört (seit 2.0, Vorschau 28): die Königskrone in 3D (auf dem Kopf, auf dem Kissen und wenn sie schwebt), ihr Samtkissen mit Quasten, der Himmel,
den vier Träger über dem König halten (oben roter Samt, unten ein Sternenhimmel), seine Stangen und der Hermelinkragen des Krönungsmantels. Vorn ist −z, 16 Punkte sind ein Block; Krone und Kissen sind größer gebaut und
werden im Spiel verkleinert, damit sie fein aussehen. Schreibt models/item/fair/*.json, textures/item/fair/*.png und items/fair/*.json.

    kroenung.py [--schau AUS.png] [--nur NAME,NAME]
"""
from __future__ import annotations

import json
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import numpy as np  # noqa: E402
import tafel  # noqa: E402

tafel.laden()
import voxel  # noqa: E402
from bloecke import ASSETS  # noqa: E402
from form import drehkoerper, ei, gedreht, geschoben, kapsel, kasten, kugel, ohne, ring, schnitt, strang, vereint, walze  # noqa: E402
from gruppen import Gruppe, zusammen  # noqa: E402
from szene import Szene, stoff  # noqa: E402

GOLD = stoff("#f2c244", dunkel=0.30, hell=1.0, glanz=0.9, korn=0.10, zelle=1.0, kuehl=22)
GOLDTIEF = stoff("#d59a2c", dunkel=0.22, hell=0.97, glanz=0.5, korn=0.12, zelle=1.0, kuehl=15)
SAMT = stoff("#a3182b", dunkel=0.18, hell=0.72, korn=0.22, zelle=1.2, kuehl=330)
SAMTDUNKEL = stoff("#7c1022", dunkel=0.14, hell=0.85, korn=0.22, zelle=1.2, kuehl=320)
NACHT = stoff("#26387c", dunkel=0.20, hell=0.9, korn=0.12, zelle=1.4, kuehl=265)
PELZ = stoff("#f2ede2", dunkel=0.55, hell=1.0, korn=0.30, zelle=0.8, kuehl=250)
PELZSCHWANZ = stoff("#2a2320", dunkel=0.3, hell=0.7, korn=0.2, zelle=0.8)
PERLE = stoff("#f7f2e6", dunkel=0.5, hell=1.0, glanz=1.0, kuehl=260)
RUBIN = stoff("#e0243c", dunkel=0.24, hell=1.0, glanz=1.0, kuehl=340)
SAPHIR = stoff("#2f62e0", dunkel=0.24, hell=1.0, glanz=1.0, kuehl=255)
SMARAGD = stoff("#1fae63", dunkel=0.24, hell=1.0, glanz=1.0, kuehl=170)
AMETHYST = stoff("#8a4fe0", dunkel=0.24, hell=1.0, glanz=1.0, kuehl=285)
STERN = stoff("#ffe08a", dunkel=0.8, hell=1.0, eigen=0.9)

X = Z = 8.0


def rund(f, grad):
    """Um die senkrechte Achse durch die Mitte gedreht."""
    return gedreht(f, (X, 0.0, Z), y=grad)


def krone():
    """Acht Zacken: vier Lilien und vier Spitzen mit Perlen, vier Bügel darüber, innen roter Samt, unten ein Rand aus Hermelin."""
    sz = Szene()
    r = 12.6
    falten = lambda p: 0.5 * np.sin(np.arctan2(p[..., 2] - Z, p[..., 0] - X) * 8.0)  # noqa: E731
    haube = lambda p: ei((X, 6.0, Z), (r - 1.6, 9.6, r - 1.6))(p) + falten(p)  # noqa: E731
    sz(schnitt(haube, lambda p: 3.0 - p[..., 1]), SAMT)
    # der Reif
    sz(ohne(walze((X, 5.4, Z), r, 2.9), walze((X, 5.4, Z), r - 1.3, 4.0)), GOLD)
    for y in (2.7, 8.1):
        sz(ring((X, y, Z), r, 0.62), GOLDTIEF, wichtig=1)
    # Hermelin
    schwanz = lambda p, n: (np.cos(np.arctan2(p[..., 2] - Z, p[..., 0] - X) * 14.0) > 0.86) & (np.abs(p[..., 1] - 0.6) < 1.1)  # noqa: E731
    sz(ring((X, 0.9, Z), r + 0.1, 1.55, 0.95), PELZ.mit(flecken=((schwanz, PELZSCHWANZ),)))
    steine = (RUBIN, SAPHIR, SMARAGD, AMETHYST)
    for i in range(8):
        g = i * 45.0
        vorn = Z - r
        if i % 2 == 0:
            # eine Lilie
            lilie = vereint(ei((X, 12.6, vorn), (1.75, 4.9, 0.95)), strang([(X - 0.6, 9.2, vorn), (X - 2.6, 11.0, vorn), (X - 3.9, 12.6, vorn), (X - 4.2, 11.1, vorn)], 0.85, 0.6),
                            strang([(X + 0.6, 9.2, vorn), (X + 2.6, 11.0, vorn), (X + 3.9, 12.6, vorn), (X + 4.2, 11.1, vorn)], 0.85, 0.6), kasten((X, 9.3, vorn), (2.7, 0.75, 0.9), 0.3))
            sz(rund(lilie, g), GOLD, wichtig=1)
            sz(rund(kugel((X, 17.9, vorn), 0.95), g), PERLE, wichtig=2)
            sz(rund(ei((X, 12.2, vorn - 0.7), (0.85, 1.5, 0.6)), g), steine[i // 2], wichtig=2)
        else:
            sz(rund(vereint(kapsel((X, 8.0, vorn), (X, 11.4, vorn), 1.25, 0.6)), g), GOLD, wichtig=1)
            sz(rund(kugel((X, 12.6, vorn), 1.05), g), PERLE, wichtig=2)
        # die Steine im Reif, in Gold gefasst
        sz(rund(ei((X, 5.4, vorn - 0.35), (2.0, 1.9, 0.75)), g), GOLDTIEF, wichtig=1)
        sz(rund(ei((X, 5.4, vorn - 0.95), (1.35, 1.25, 0.65)), g), steine[(i + 1) % 4], wichtig=2)
        sz(rund(kugel((X, 5.4, vorn - 0.35), 0.62), g + 22.5), PERLE, wichtig=2)
    # vier Bügel, oben eine goldene Kugel mit einem Rubin
    for i in range(4):
        b = [(X, 15.0, Z - r + 0.5), (X, 18.4, Z - r + 2.2), (X, 20.6, Z - r + 5.4), (X, 21.0, Z - r + 8.6), (X, 19.8, Z - 1.0)]
        sz(rund(strang(b, 0.72), i * 90.0), GOLD, wichtig=1)
        for p in b[1:4]:
            sz(rund(kugel((p[0], p[1] + 0.85, p[2] - 0.2), 0.52), i * 90.0), PERLE, wichtig=2)
    sz(kugel((X, 21.4, Z), 2.1), GOLD, wichtig=1)
    sz(ring((X, 21.4, Z), 2.1, 0.35), GOLDTIEF, wichtig=1)
    sz(ei((X, 24.3, Z), (1.15, 1.6, 1.15)), RUBIN, wichtig=2)
    return [Gruppe(sz, fein=0.8)]


def kissen():
    """Roter Samt mit goldener Kordel und vier Quasten; in der Mitte ist es eingedrückt, dort liegt die Krone."""
    sz = Szene()
    hx, hz = 16.0, 14.0
    def form(p):
        x, z = (p[..., 0] - X) / hx, (p[..., 2] - Z) / hz
        rand = np.maximum(np.abs(x) ** 2.0 * (1.0 - 0.16 * (1.0 - np.abs(z) ** 2)), np.abs(z) ** 2.0 * (1.0 - 0.16 * (1.0 - np.abs(x) ** 2)))
        dick = 5.0 * np.clip(1.0 - rand, 0.0, 1.0) ** 0.72 - 1.5 * np.exp(-(x * x + z * z) * 2.6)
        return np.maximum(np.abs(p[..., 1] - 4.4) - dick, (np.maximum(np.abs(x), np.abs(z)) - 1.0) * hz)
    raute = lambda p, n: (np.abs(((p[..., 0] - X) + (p[..., 2] - Z) + 60.0) % 7.0 - 3.5) < 0.42) | (np.abs(((p[..., 0] - X) - (p[..., 2] - Z) + 60.0) % 7.0 - 3.5) < 0.42)  # noqa: E731
    sz(form, SAMT.mit(flecken=((raute, GOLDTIEF),)))
    ecken = [(-1, -1), (1, -1), (1, 1), (-1, 1)]
    for i in range(4):
        (ax, az), (bx, bz) = ecken[i], ecken[(i + 1) % 4]
        pkt = []
        for k in range(7):
            t = k / 6.0
            x, z = ax + (bx - ax) * t, az + (bz - az) * t
            ein = 1.0 - 0.075 * 4.0 * t * (1.0 - t)
            pkt.append((X + x * hx * (ein if ax == bx else 1.0) * 0.985, 4.4, Z + z * hz * (ein if az == bz else 1.0) * 0.985))
        sz(strang(pkt, 0.72), GOLD, wichtig=1)
        # die Quaste
        qx, qz = X + ax * hx * 1.0, Z + az * hz * 1.0
        sz(kugel((qx, 4.2, qz), 1.5), GOLD, wichtig=1)
        sz(kapsel((qx + ax * 0.7, 3.0, qz + az * 0.7), (qx + ax * 1.2, -0.6, qz + az * 1.2), 0.8, 1.5), GOLDTIEF.mit(flecken=((lambda p, n: np.sin(np.arctan2(p[..., 2] - Z, p[..., 0] - X) * 90.0) > 0.2, GOLD),)), wichtig=1)
    return [Gruppe(sz, fein=0.8)]


def himmel():
    """Der Himmel: außen roter Samt mit goldenen Ranken, am Rand ein Behang mit Bögen und Fransen, innen Nachtblau mit Sternen; an den Ecken goldene Knäufe (Unterkante bei y = 2)."""
    sz = Szene()
    h = 21.6
    oben = 13.0
    def dach(p, dicke=0.0):
        x, z = np.abs(p[..., 0] - X) / h, np.abs(p[..., 2] - Z) / h
        m = np.maximum(x, z)
        y = oben + 5.2 * (1.0 - m ** 2.2)
        return np.maximum(np.abs(p[..., 1] - y + dicke) * 0.82 - 0.5, (m - 1.0) * h)
    karo = lambda p, n: (np.abs(((p[..., 0] - X) + (p[..., 2] - Z) + 90.0) % 9.0 - 4.5) < 0.5) | (np.abs(((p[..., 0] - X) - (p[..., 2] - Z) + 90.0) % 9.0 - 4.5) < 0.5)  # noqa: E731
    punkt = lambda p, n: ((((p[..., 0] - X) + (p[..., 2] - Z) + 90.0) % 9.0 < 1.4) | (((p[..., 0] - X) + (p[..., 2] - Z) + 90.0) % 9.0 > 7.6)) & ((((p[..., 0] - X) - (p[..., 2] - Z) + 90.0) % 9.0 < 1.4) | (((p[..., 0] - X) - (p[..., 2] - Z) + 90.0) % 9.0 > 7.6))  # noqa: E731
    sz(dach, SAMT.mit(flecken=((karo, GOLDTIEF), (punkt, GOLD))))

    def sterne(p, n):
        gx, gz = np.floor((p[..., 0] + 64.0) / 5.5), np.floor((p[..., 2] + 64.0) / 5.5)
        zufall = np.sin(gx * 12.9898 + gz * 78.233) * 43758.5453
        f = zufall - np.floor(zufall)
        q = np.sin(gx * 39.346 + gz * 11.135) * 24634.6345
        g = q - np.floor(q)
        sx, sz_ = (gx + 0.25 + 0.5 * f) * 5.5 - 64.0, (gz + 0.25 + 0.5 * g) * 5.5 - 64.0
        dx, dz = np.abs(p[..., 0] - sx), np.abs(p[..., 2] - sz_)
        return (f > 0.18) & (dx + dz < 0.9 + 1.1 * g * g)
    sz(lambda p: dach(p, 1.0), NACHT.mit(eigen=0.75, hell=1.2, flecken=((sterne, STERN),)))
    # der Behang
    for achse in (0, 2):
        quer = 2 - achse
        for s in (-1, 1):
            m = X if achse == 0 else Z
            def bahn(p, achse=achse, quer=quer, s=s):
                a, b = p[..., quer] - 8.0, p[..., achse] - 8.0
                welle = 0.35 * np.sin(a * 0.9)
                unten = 5.2 - 2.4 * np.abs(np.sin(a * math.pi / 7.2))
                return np.maximum(np.maximum(np.abs(b - s * (h - 0.1) - welle) - 0.5, np.abs(a) - h - 0.3), np.maximum(p[..., 1] - oben - 0.4, unten - p[..., 1]))
            feld = lambda p, n, quer=quer: (np.floor((p[..., quer] - 8.0 + 72.0) / 7.2) % 2) == 0  # noqa: E731
            saum = lambda p, n, quer=quer: p[..., 1] < 6.5 - 2.4 * np.abs(np.sin((p[..., quer] - 8.0) * math.pi / 7.2))  # noqa: E731
            zier = lambda p, n, quer=quer: np.hypot((p[..., quer] - 8.0 + 72.0) % 7.2 - 3.6, (p[..., 1] - 9.3) * 0.8) < 1.25  # noqa: E731
            sz(bahn, SAMT.mit(flecken=((feld, NACHT), (zier, GOLD), (saum, GOLD))))
            # Fransen
            for k in range(6):
                a = -18.0 + 7.2 * k
                mitte = [0.0, 3.4, 0.0]
                mitte[quer], mitte[achse] = 8.0 + a, 8.0 + s * (h - 0.1)
                spitze = list(mitte); spitze[1] = 0.4
                sz(kapsel(tuple(mitte), tuple(spitze), 0.45, 0.85), GOLDTIEF, wichtig=1)
    # die goldene Leiste oben und die Knäufe
    for achse in (0, 2):
        quer = 2 - achse
        for s in (-1, 1):
            m, l = [0.0, oben + 0.3, 0.0], [0.0, 0.75, 0.0]
            m[achse], m[quer], l[achse], l[quer] = 8.0 + s * h, 8.0, 0.75, h + 0.7
            sz(kasten(tuple(m), tuple(l), 0.2), GOLD)
    for a in (-1, 1):
        for b in (-1, 1):
            c = (X + a * h, Z + b * h)
            sz(drehkoerper((c[0], oben - 1.0, c[1]), [(0, 0), (1.9, 0), (1.9, 1.6), (1.1, 2.6), (1.0, 3.6), (2.0, 5.2), (1.9, 6.6), (0.7, 8.0), (0, 9.6)], 0.1), GOLD, wichtig=1)
    sz(drehkoerper((X, oben + 4.6, Z), [(0, 0), (2.6, 0), (2.2, 1.2), (1.2, 2.0), (2.1, 3.6), (1.9, 5.0), (0.6, 6.4), (0, 7.6)], 0.1), GOLD, wichtig=1)
    teile = []
    for x0, x1 in ((-15.9, 8.0), (8.0, 31.9)):
        for z0, z1 in ((-15.9, 8.0), (8.0, 31.9)):
            t = Szene()
            for q in sz.teile:
                t(schnitt(q.form, lambda p, x0=x0: x0 - p[..., 0], lambda p, x1=x1: p[..., 0] - x1, lambda p, z0=z0: z0 - p[..., 2], lambda p, z1=z1: p[..., 2] - z1), q.stoff, q.wichtig, q.kontur)
            dx, dz = (12.0 if x0 < 0 else -12.0), (12.0 if z0 < 0 else -12.0)
            v = Szene()
            for q in t.teile:
                v(geschoben(q.form, (dx, 0.0, dz)), _verschoben(q.stoff, dx, dz), q.wichtig, q.kontur)
            teile.append(Gruppe(v, schieb=(-dx, 0.0, -dz), fein=0.8))
    return teile


def _verschoben(st, dx, dz):
    """Die Muster eines Stoffs wandern mit, wenn ein Stück zum Abtasten in die Mitte geschoben wird."""
    weg = np.array([dx, 0.0, dz], np.float32)
    return st.mit(flecken=tuple((lambda p, n, f=f: f(p - weg, n), s) for f, s in st.flecken)) if st.flecken else st


def stange():
    """Eine Stange des Himmels: weiß und rot gewunden, goldene Ringe, unten eine Spitze."""
    sz = Szene()
    wind = lambda p, n: np.sin(np.arctan2(p[..., 2] - Z, p[..., 0] - X) + p[..., 1] * 0.55) > 0.15  # noqa: E731
    sz(walze((X, 15.5, Z), 1.35, 15.8, 0.2), stoff("#f1e8d4", dunkel=0.4, hell=1.0, korn=0.14, zelle=1.2, kuehl=250).mit(flecken=((wind, SAMT),)))
    for y in (0.6, 11.0, 21.0, 30.4):
        sz(drehkoerper((X, y - 0.9, Z), [(0, 0), (1.7, 0), (2.1, 0.9), (1.7, 1.8), (0, 1.8)], 0.1), GOLD, wichtig=1)
    return [Gruppe(sz)]


def kragen():
    """Der Hermelinkragen des Krönungsmantels, doppelt so groß gebaut: liegt auf den Schultern (oben bei y = 10), vorn eine goldene Kette mit einem Rubin."""
    sz = Szene()
    def schwaenze(p, n):
        w = np.arctan2((p[..., 2] - Z) * 1.9, p[..., 0] - X)
        ring = np.floor((p[..., 1] + 2.0) / 3.1)
        return (np.cos(w * 13.0 + ring * math.pi) > 0.83) & (np.abs((p[..., 1] + 2.0) % 3.1 - 1.5) < 0.85)
    haut = lambda p: ei((X, -1.6, Z), (16.4, 11.8, 9.6))(p) + 0.35 * np.sin(np.arctan2((p[..., 2] - Z) * 1.8, p[..., 0] - X) * 11.0)  # noqa: E731
    hals = lambda p: (np.hypot((p[..., 0] - X) / 6.1, (p[..., 2] - Z) / 4.9) - 1.0) * 4.9  # noqa: E731
    innen = ei((X, -3.4, Z), (14.6, 10.6, 7.4))
    sz(schnitt(ohne(haut, vereint(hals, innen)), lambda p: -p[..., 1]), PELZ.mit(flecken=((schwaenze, PELZSCHWANZ),)))
    # goldener Saum, Kette und Spangen
    pkt = lambda w, y: (X + math.cos(w) * 16.0, y, Z + math.sin(w) * 9.2)
    sz(strang([pkt(k / 28 * 2 * math.pi, 0.5) for k in range(29)], 0.55), GOLD, wichtig=1)
    for s in (-1, 1):
        sz(walze((X + s * 5.4, 4.0, Z - 7.9), 1.0, 0.2), GOLD)
        sz(ei((X + s * 5.4, 4.6, Z - 8.6), (1.9, 1.9, 0.9)), GOLD, wichtig=1)
        sz(ei((X + s * 5.4, 4.6, Z - 9.3), (1.0, 1.0, 0.6)), SAPHIR, wichtig=2)
    sz(strang([(X + 5.4 * k / 6.0, 4.0 - 2.4 * (1 - (k / 6.0) ** 2), Z - 9.0 - 0.5 * (1 - (k / 6.0) ** 2)) for k in range(-6, 7)], 0.5), GOLD, wichtig=1)
    sz(ei((X, 0.9, Z - 9.9), (1.9, 2.1, 0.8)), GOLDTIEF, wichtig=1)
    sz(ei((X, 0.9, Z - 10.5), (1.25, 1.45, 0.7)), RUBIN, wichtig=2)
    return [Gruppe(sz, fein=0.8)]


TEILE = {"mantle_collar": kragen, "crown": krone, "crown_cushion": kissen, "canopy": himmel, "canopy_pole": stange}


def main() -> None:
    nur = sys.argv[sys.argv.index("--nur") + 1].split(",") if "--nur" in sys.argv else None
    a = ASSETS / "kingdomsatwar"
    if "--schau" in sys.argv:
        import schau
        from PIL import Image
        bilder = []
        for n in nur or list(TEILE):
            m = zusammen(TEILE[n]())
            print(n, len(m.elemente), "Quader", m.textur.size, flush=True)
            gross = n == "canopy"
            for neig in ((18, -32) if gross else (22,)):
                bilder.append(schau.zeige(m.elemente, m.textur, groesse=(640, 520), drehung=200, neigung=neig, mass=10.0 if gross else 15.0 if n == "canopy_pole" else 16.0, mitte=(8, 9, 8) if gross else (8, 16, 8) if n == "canopy_pole" else (8, 9, 8)))
        b = Image.new("RGB", (max(x.width for x in bilder) * 3 + 8, sum(0 for _ in bilder) + (-(-len(bilder) // 3)) * 524))
        for i, x in enumerate(bilder):
            b.paste(x, (i % 3 * (x.width + 4), i // 3 * 524))
        b.save(sys.argv[sys.argv.index("--schau") + 1])
        return
    for n in nur or list(TEILE):
        m = zusammen(TEILE[n]())
        voxel.schreibe(m, a / f"models/item/fair/{n}.json", a / f"textures/item/fair/{n}.png", f"kingdomsatwar:item/fair/{n}", "minecraft:block/block", {"ambientocclusion": False})
        z = a / f"items/fair/{n}.json"
        z.parent.mkdir(parents=True, exist_ok=True)
        z.write_text(json.dumps({"model": {"type": "minecraft:model", "model": f"kingdomsatwar:item/fair/{n}"}}) + "\n", encoding="utf8")
        print(n, len(m.elemente), "Quader", m.textur.size, flush=True)


if __name__ == "__main__":
    main()
