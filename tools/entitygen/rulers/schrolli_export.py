"""
Bringt Schrolli den Schöpfer in die Mod (Vorschau 29):

    creator/schrolli.mesh     die Flächen, geordnet nach beweglichen Knochen (gelesen von CreatorShape)
    creator/schrolli.moves    die Bewegungen (gelesen von RulerMotion), dazu sieben gedachte Knochen für Schwingen und Weltkugel
    textures/entity/creator/  die Farben seiner drei Gestalten und was daran leuchtet

    python3 -B -m tools.entitygen.rulers.schrolli_export [netz] [farben] [bewegung]      (ohne Angabe: alles)

Was sich von selbst bewegt (Schwingenschlag, Strahlenkranz, Räder, Flammen, Weltkugel), rechnet :func:`lage` genau so wie das Spiel (CreatorPose).
"""
from __future__ import annotations

import math
import struct
import sys
import time
from pathlib import Path

import numpy as np
from PIL import Image

from ..geometry import Model
from ..paint import paint_model
from ..stage import Mesh, bake, euler, occlusion, world
from . import schrolli as S
from .cloth import Chain
from .export import Out
from .moves import RATE
from .rig import DRIVEN, MOVED, quat

ASSETS = Path(__file__).resolve().parents[3] / "src/main/resources/assets/kingdomsatwar"
TEX = ASSETS / "textures/entity/creator"
GESTALTEN = {1: "schrolli", 2: "schrolli_true", 3: "schrolli_almighty"}

#: was man in der Luft und am Boden nicht sieht (die Räder und Flammen kommen mit den späteren Gestalten dazu)
VERBORGEN = {"luft": S.WHEELS + ("flames", "sword", "fist_l"), "boden": S.WHEELS + ("flames", "spear", "open_l")}
#: Was weht: die beiden Bahnen des Umhangs
KETTEN = tuple(Chain("chest", tuple(f"cloak_{s}{i}" for i in (1, 2, 3, 4)), (7.3, 7.3, 7.3, 7.3), (-3, 46), (-16, 16), 0.035, 0.15, 1.05, wind=0.9) for s in "rl")
#: Leuchtspuren: die Klinge aus Licht (am Boden), das Blatt des Speers (in der Luft)
SPUREN = (("weapon_r", (0, -8.0, 0), (0, -41.0, 0), 2), ("weapon_r", (0, -29.0, 0), (0, -45.0, 0), 1))
#: die gedachten Knochen: je Schwinge Neigung, Drehung und Hebung (Versatz, in Vierteln) und wie weit sie gefaltet ist (Drehung um x, 1 = 90 Grad)
SCHWINGEN = tuple(f"f{k}_{s}" for k in (1, 2, 3) for s in "rl")
#: … und der letzte: wie stark sie schlagen, wie weit die Weltkugel zur Seite weicht
TAKT = "takt"
SCHLAG = 2 * math.pi * 0.52


# =============================================================================================
# Was das Spiel selbst bewegt
# =============================================================================================

def lage(m: Model, pose: dict, flug: dict, schlag: float, kugel: float, t: float) -> dict:
    """Die ausgerechnete Haltung und alles, was von selbst geht. ``flug``: (Paar, Seite) → vier Zahlen; ``t`` in Sekunden."""
    p = {k: v for k, v in pose.items() if k != "_world"}
    for (k, s), (rx, ry, rz, fold) in flug.items():
        sx = 1 if s == "l" else -1
        ph = SCHLAG * t - 0.55 * (k - 1)
        a = schlag * (1 - 0.6 * fold)
        rz = rz + a * (13, 10, 7)[k - 1] * math.sin(ph)
        ry = ry - a * 7 * math.cos(ph)
        fo = min(1.0, max(0.0, fold + a * (0.03 + 0.07 * max(0.0, math.cos(ph + 0.5)))))
        p[f"w{k}_{s}"] = (euler(rx, ry * sx, rz * sx), None)
        for n, ang in S.wing_pose(k, sx, fo).items():
            lag = 0.0
            if n.endswith("_b"):
                lag = a * 6.0 * math.sin(ph - 0.35)
            elif n.endswith("_c"):
                lag = a * 9.0 * math.sin(ph - 0.7)
            else:
                lag = a * 5.0 * math.sin(ph - 0.9 - 0.10 * int(n[-1]))
            p[n] = (euler(ang[0], ang[1], ang[2] + lag * sx), None)
    p["halo_rays"] = (euler(0, 0, 9 * t), None)
    p["halo_in"] = (euler(0, 0, -14 * t), None)
    for j, (tx, tz, v) in enumerate(((78, 15, 34), (84, -17, -27), (3, 0, 21))):            # zwei kreisen flach um seine Mitte, das größte steht aufrecht hinter ihm
        w_ = 1.0 if j < 2 else 0.3
        p[f"wheel{j + 1}"] = (euler(tx + w_ * 7 * math.sin(t * 0.7 + j * 2), 0, tz + w_ * 9 * math.cos(t * 0.6 + j * 1.7)), np.array([0.0, 9.0, 0.0]) if j < 2 else np.array([0.0, -4.0, 11.0]))
        p[f"wheel{j + 1}t"] = (euler(0, 0, v * t), None)
    for i in range(18):
        h = 0.85 + 0.35 * math.sin(t * 11 + i * 2.1) * math.sin(t * 7.3 + i * 1.3)
        p[f"flame{i}b"] = (euler(9 + 5 * math.sin(t * 8 + i), 0, 6 * math.sin(t * 9 + i * 1.9)) @ np.diag([1.0, h, 1.0]), None)
    # die Weltkugel schwebt über der offenen Hand; braucht er die Hand, weicht sie hinter die Schulter aus
    w = world(m, p)
    q, at = w["weapon_l"]
    hand = at + np.array([0.0, -8.0 - 0.5 * math.sin(t * 2.2), 0.0])
    fern = w["chest"][1] + np.array([15.5, -12.5 - 0.7 * math.sin(t * 1.9), 3.0])
    ort = hand * (1 - kugel) + fern * kugel
    p["orb"] = (q.T @ euler(0, 24 * t, 0), q.T @ (ort - at))
    p["orb_ring"] = (euler(20 + 8 * math.sin(t), -24 * t, 14), None)
    p["moon"] = (euler(-14, 50 + 46 * t, 0), None)
    return p


# =============================================================================================
# Das Netz
# =============================================================================================

def beweglich(m: Model) -> list[str]:
    """Alle Knochen, die sich im Spiel einzeln bewegen, Eltern zuerst."""
    fest = set(DRIVEN)
    for k in S.WINGS:
        for s in "rl":
            fest |= {f"w{k}_{s}", *S.wing_pose(k, 1 if s == "l" else -1, 0.0)}
    fest |= {"halo", "halo_rays", "halo_in", "spear", "sword", "light", "fist_r", "fist_l", "open_l", "orb", "orb_ring", "moon", "flames"}
    fest |= {f"wheel{j}{t}" for j in (1, 2, 3) for t in ("", "t")} | {f"flame{i}b" for i in range(18)}
    fest |= {b for c in KETTEN for b in c.bones}
    assert fest <= set(m.bones), fest - set(m.bones)
    return [b for b in m.bones if b in fest]


def netz(m: Model, leuchtet: dict, knochen: list[str] | None = None) -> tuple[bytes, dict]:
    """Die Flächen je beweglichem Knochen: was fest daran sitzt, ist eingerechnet; was ganz in anderen Teilen steckt, fällt weg."""
    knochen = knochen or beweglich(m)
    nr = {b: i for i, b in enumerate(knochen)}
    # zu jedem Knochen sein nächster beweglicher und die feste Lage darin
    halt: dict[str, tuple[int, np.ndarray, np.ndarray]] = {}
    eltern: dict[str, tuple[int, np.ndarray, np.ndarray]] = {}

    def walk(b, traeger, r, p):
        q = p + r @ np.array(b.pivot, dtype=float)
        rest = euler(*b.rotation)
        if b.name in nr:
            eltern[b.name] = (traeger, q, r @ rest)
            traeger, r, p = nr[b.name], np.eye(3), np.zeros(3)
        else:
            r, p = r @ rest, q
        halt[b.name] = (traeger, r, p)
        for ch in b.children:
            walk(ch, traeger, r, p)

    walk(m.root, -1, np.eye(3), np.zeros(3))
    mesh = Mesh(m)
    n = len(mesh.corners)
    namen = np.array(mesh.bones)
    traeger = np.array([halt[b][0] for b in mesh.bones])[mesh.bone]
    rot = np.stack([halt[b][1] for b in mesh.bones])[mesh.bone]
    pos = np.stack([halt[b][2] for b in mesh.bones])[mesh.bone]
    assert traeger.min() >= 0, set(namen[mesh.bone[traeger < 0]])
    ecken = np.einsum("nij,nkj->nki", rot, mesh.corners) + pos[:, None]
    normal = np.einsum("nij,nj->ni", rot, mesh.normals)
    # verborgene Flächen: liegt jeder Prüfpunkt knapp über ihr in einem anderen Quader desselben Knochens, sieht sie niemand
    wuerfel = m.all_cubes()
    mitte, halb, dreh, zu = [], [], [], []
    for c in wuerfel:
        g = [c.inflate + v for v in c.nudge]
        lo = np.array([c.origin[i] - g[i] for i in range(3)])
        hi = np.array([c.origin[i] + c.size[i] + g[i] for i in range(3)])
        t, r, p = halt[c.bone.name]
        mitte.append(p + r @ ((lo + hi) / 2))
        halb.append((hi - lo) / 2)
        dreh.append(r)
        zu.append(t)
    mitte, halb, dreh, zu = np.array(mitte), np.array(halb), np.array(dreh), np.array(zu)
    u = np.array([(a, b) for a in (0.02, 0.26, 0.5, 0.74, 0.98) for b in (0.02, 0.26, 0.5, 0.74, 0.98)])
    weg = np.zeros(n, dtype=bool)
    for b in range(len(knochen)):
        f = np.flatnonzero(traeger == b)
        k = np.flatnonzero(zu == b)
        if not len(f) or not len(k):
            continue
        e = ecken[f]
        pts = e[:, None, 0] + u[None, :, 0, None] * (e[:, None, 1] - e[:, None, 0]) + u[None, :, 1, None] * (e[:, None, 3] - e[:, None, 0]) + 0.012 * normal[f][:, None]
        drin = np.zeros(pts.shape[:2], dtype=bool)
        for i in k:
            q = (pts - mitte[i]) @ dreh[i]
            drin |= np.all(np.abs(q) < halb[i] + 1e-4, axis=-1)
        weg[f] = drin.all(axis=1)
    bleibt = np.flatnonzero(~weg)
    seite1 = np.linalg.norm(ecken[:, 1] - ecken[:, 0], axis=-1)
    seite2 = np.linalg.norm(ecken[:, 3] - ecken[:, 0], axis=-1)
    gross = np.sqrt(seite1 * seite2)
    res = m.tex_res
    uv = np.round(mesh.uv * res).astype(int)
    glanz = np.zeros(n, dtype=int)
    for form, g in leuchtet.items():
        a = np.asarray(g.convert("RGBA"))[..., 3]
        for i in bleibt:
            (u0, v0), (u1, v1) = uv[i, 0], uv[i, 2]
            teil = a[min(v0, v1):max(v0, v1), min(u0, u1):max(u0, u1)]
            if teil.size and teil.max() > 40 and teil.mean() > 10:
                glanz[i] |= 1 << (form - 1)
    o = Out()
    o.b += struct.pack(">i", 0x4B534348)
    o.short(len(knochen))
    liste = []
    for b in knochen:
        i = bleibt[traeger[bleibt] == nr[b]]
        i = i[np.argsort(-gross[i], kind="stable")]
        liste.append(i)
    anfang = 0
    for b, i in zip(knochen, liste):
        t, p, r = eltern[b]
        o.utf(b)
        o.short(t)
        o.flt(*p, *quat(r))
        o.b += struct.pack(">ii", anfang, len(i))
        anfang += len(i)
    hoch = max(v for i in bleibt for v in uv[i, :, 1])
    o.short(m.tex_w * res, hoch)
    o.b += struct.pack(">i", anfang)
    alle = np.concatenate(liste)
    assert np.abs(ecken[alle]).max() < 127, np.abs(ecken[alle]).max()
    a, b, p = ecken[:, 1] - ecken[:, 0], ecken[:, 3] - ecken[:, 0], ecken[:, 0].copy()
    # alle Flächen laufen gleich herum (die Unterseiten liefen andersherum): Das Spiel zeichnet sie in der Reihenfolge p, p + b, p + a + b, p + a
    um = np.einsum("ni,ni->n", np.cross(a, b), normal) > 0
    p[um] += b[um]
    b[um] *= -1
    assert (np.einsum("ni,ni->n", np.cross(a, b), normal)[alle] < 0).all(), "falsch herum"
    for i in alle:
        o.short(*(p[i] * 256), *(a[i] * 256), *(b[i] * 256), *(normal[i] * 32767))
        (u0, v0), (u1, v1) = uv[i, 0], uv[i, 2]
        if um[i]:
            v0, v1 = v1, v0
        o.short(u0, v0, u1, v1)
        o.short(gross[i] * 256)
        o.byte(int(glanz[i]))
    zahlen = {"Knochen": len(knochen), "Flächen": n, "sichtbar": len(alle), "Leuchten": [int(((glanz[alle] >> f) & 1).sum()) for f in range(3)], "über 0,5": int((gross[alle] > 0.5).sum()), "über 1": int((gross[alle] > 1.0).sum()),
              "über 2": int((gross[alle] > 2.0).sum()), "Höhe": hoch}
    return bytes(o.b), zahlen


# =============================================================================================
# Farben
# =============================================================================================

GRUPPEN = {"weapon_r": (2, 2), "weapon_l": (4, 4), "halo": (8, 8), "wheel1": (16, 16), "wheel2": (16, 16), "wheel3": (16, 16), "flames": (32, 32), "nose": (64, 1), "lashes": (64, 1), "brow_r": (64, 1), "brow_l": (64, 1)}
WEICH = {"face": 0.45, "skin": 0.75, "hair": 0.66, "beard": 0.70, "feather": 0.72, "covert": 0.72, "covert2": 0.72}


def farben(m: Model, rays: int = 32) -> dict:
    """Je Gestalt Farbe (mit eingebackenen Schatten) und Leuchten."""
    ao = occlusion(m, None, groups=GRUPPEN, reach=4.0, rays=rays, hidden=())
    for c in m.all_cubes():
        (u, v), (w, h) = c.uv, c.uv_size
        ao[v * m.tex_res:(v + h) * m.tex_res, u * m.tex_res:(u + w) * m.tex_res] *= WEICH.get(c.material, 1.0)
    out = {}
    for form, v in GESTALTEN.items():
        img, glow = paint_model(m, S.materials(v), S.PALETTES[v], seed=100, params=S.params(m, v))
        out[form] = bake(img, ao, 0.66).convert("RGBA"), glow.convert("RGBA")
    return out


# =============================================================================================
# Bewegungen
# =============================================================================================

def bewegungen(m: Model, alle) -> bytes:
    from .schrolli_moves import spuren
    o = Out()
    o.b += struct.pack(">i", 0x4B524C32)
    o.utf("schrolli")
    namen = DRIVEN + SCHWINGEN + (TAKT,)
    bewegt = MOVED + SCHWINGEN + (TAKT,)
    index = {b: i for i, b in enumerate(namen)}
    o.byte(len(namen))
    for b in namen:
        parent, pivot = S.PIVOTS.get(b, (None, (0.0, 0.0, 0.0)))
        o.utf(b)
        o.byte(-1 if parent is None else index[parent])
        o.flt(*pivot)
        o.byte(bewegt.index(b) if b in bewegt else -1)
    o.byte(0)
    o.byte(0)
    o.byte(len(SPUREN))
    for bone, a, t, mask in SPUREN:
        o.byte(index[bone])
        o.flt(*a, *t)
        o.byte(mask)
    o.byte(len(KETTEN))
    for c in KETTEN:
        o.byte(index[c.parent])
        o.byte(3)
        o.byte(len(c.bones))
        for b, ln in zip(c.bones, c.lengths):
            bone = m.bones[b]
            o.utf(b)
            o.flt(*bone.pivot, *bone.rotation, ln)
        o.flt(*c.pitch, *c.roll, c.stiff, c.drag, c.gravity, c.wind)
    o.short(len(alle))

    def spur(v, k, schwelle):
        still = bool(np.all(np.abs(v - v[0]) < schwelle))
        o.byte(0 if still else 1)
        o.short(*((v[:1] if still else v) * k).reshape(-1))

    for c in alle:
        poses = c.poses()
        flug, schlag, kugel = spuren(c)
        n = len(poses)
        o.utf(c.name)
        o.flt(c.t)
        o.byte(1 if c.loop else 0)
        o.flt(getattr(c, "stride", 0.0))
        o.short(n)
        o.byte(len(c.hide))
        for t0, t1, bone in c.hide:
            o.utf(bone)
            o.flt(t0, t1)
        for b in DRIVEN:
            q = np.array([quat(p[b][0]) for p in poses])
            for i in range(1, n):
                if q[i] @ q[i - 1] < 0:
                    q[i] = -q[i]
            spur(q, 32767, 2e-4)
        for b in SCHWINGEN:                                                                          # wie weit gefaltet, als Drehung um x
            w = flug[int(b[1]), b[3]][:, 3] * math.pi / 4
            spur(np.stack([np.sin(w), 0 * w, 0 * w, np.cos(w)], axis=1), 32767, 2e-4)
        spur(np.tile([0.0, 0.0, 0.0, 1.0], (n, 1)), 32767, 2e-4)
        for b in MOVED:
            spur(np.array([np.zeros(3) if p[b][1] is None else np.asarray(p[b][1], dtype=float) for p in poses]), 512, 2e-3)
        for b in SCHWINGEN:
            spur(flug[int(b[1]), b[3]][:, :3] / 4.0, 512, 2e-3)
        spur(np.stack([schlag, kugel, 0 * schlag], axis=1), 512, 2e-3)
    return bytes(o.b)


# =============================================================================================

def modell() -> Model:
    m = S.build()
    m.pack()
    m.resolve_coplanar()
    return m


def _write(path: Path, data: bytes) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    if not path.exists() or path.read_bytes() != data:
        path.write_bytes(data)
        print(f"{path.relative_to(ASSETS)}: {len(data) / 1024:.0f} KB")


def run(was=("netz", "farben", "bewegung")) -> None:
    t0 = time.time()
    m = modell()
    TEX.mkdir(parents=True, exist_ok=True)
    if "farben" in was:
        hoch = max(c.uv[1] + c.uv_size[1] for c in m.all_cubes()) * m.tex_res
        for form, (img, glow) in farben(m).items():
            for art, bild in (("", img), ("_glow", glow)):
                bild.crop((0, 0, m.tex_w * m.tex_res, hoch)).save(TEX / f"schrolli_{form}{art}.png", optimize=True)
        print("Farben", round(time.time() - t0), "s")
    if "netz" in was:
        data, zahlen = netz(m, {f: Image.open(TEX / f"schrolli_{f}_glow.png") for f in GESTALTEN})
        _write(ASSETS / "creator/schrolli.mesh", data)
        print(zahlen)
    if "bewegung" in was:
        from . import schrolli_moves
        with S.figure():
            alle = schrolli_moves.clips()
            _write(ASSETS / "creator/schrolli.moves", bewegungen(m, alle))
        print(len(alle), "Bewegungen,", round(sum(c.t for c in alle) / 20), "s Spielzeit")
    print("fertig nach", round(time.time() - t0), "s")


if __name__ == "__main__":
    run(tuple(sys.argv[1:]) or ("netz", "farben", "bewegung"))
