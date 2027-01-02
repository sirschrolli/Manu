"""
Bringt die Truppen in die Mod (seit 2.0): beide Modelle als kleine Datei (assets/kingdomsatwar/troop/gear.geo und folk.geo, gelesen von
TroopGeometry), die kodierten Texturen, je Kampfart die Bewegungen (assets/kingdomsatwar/ruler/troop_<art>.moves, wie bei den
Herrschern), die Zeiten der Treffer für den Server (troop/times.json) und wer was trägt (troop/troops.json).
"""
from __future__ import annotations

import json
import math
import multiprocessing
import os
import struct
from pathlib import Path

import numpy as np

from ..geometry import Model
from . import export, lords, truppen, truppen_farben, truppen_moves, truppen_raeuber
from .cloth import Chain
from .moves import RATE
from .rig import DRIVEN, MOVED, PIVOTS, quat

#: Leuchtspuren (Knochen, Anfang, Spitze, Phasen) und zugleich, wie weit die Waffe reicht; die letzte Zahl: leuchtet sie?
TIPS = {
    "alltag": (("weapon_r", (0, -4, 0), (0, -15, 0), False),),
    "dieb": (("weapon_r", (0, -3.4, 0), (0, -12.4, 0), True), ("weapon_l", (0, -3.4, 0), (0, -12.4, 0), True)),
    "sword": (("weapon_r", (0, -5, 0), (0, -21.4, 0), True),), "long": (("weapon_r", (0, -5, 0), (0, -27.6, 0), True),), "great": (("weapon_r", (0, -12, 0), (0, -36.8, 0), True),),
    "halberd": (("weapon_r", (0, -17.0, -5.4), (0, -31.6, -1.0), True),), "pike": (("weapon_r", (0, -45, 0), (0, -51.2, 0), False),),
    "axes": (("weapon_r", (0, -9.0, -4.4), (0, -15.6, -4.6), True), ("weapon_l", (0, -9.0, -4.4), (0, -15.6, -4.6), True)), "bow": (("weapon_l", (0, 0, 0), (0, -14, 0), False),),
    "xbow": (("weapon_r", (0, 0, 0), (0, 8.4, 0), False),), "pot": (("weapon_l", (0, 0, 0), (0, -2, 0), False),), "heal": (("weapon_r", (0, 0, 0), (0, -5, 0), False),), "drum": (("weapon_r", (0, 0, 0), (0, -9, 0), False),),
    "banner": (("weapon_r", (0, -38, 0), (0, -43.4, 0), False),), "staff": (("weapon_r", (0, -18, 0), (0, -24.6, 0), False),), "knives": (("weapon_r", (0, -3.4, 0), (0, -12.4, 0), True), ("weapon_l", (0, -3.4, 0), (0, -12.4, 0), True)),
    "reins": (("weapon_r", (0, 0, 0), (0, -5, 0), False),), "court": (("weapon_r", (0, 0, 0), (0, -4, 0), False),), "scout": (("weapon_r", (0, -4, 0), (0, -15.8, 0), True),), "raub": (("weapon_r", (0, -6, -2.6), (0, -17.6, -2.2), True),), "rider": (("weapon_r", (0, -40, 0), (0, -48, 0), False),), "riderbow": (("weapon_l", (0, 0, 0), (0, -10, 0), False),),
}
#: was weht (nur was eine Rolle trägt, wird gerechnet)
CHAINS = (
    Chain("chest", ("c_cape1", "c_cape2", "c_cape3"), (6.9, 6.9, 6.2), (-2, 48), (-16, 16), 0.05, 0.19, 1.2),
    Chain("chest", ("c_half_chest", "c_half_chest_2"), (6.2, 5.2), (-2, 50), (-18, 18), 0.05, 0.18, 1.1),
    Chain("hair_long", ("long1", "long2"), (4.2, 4.0), (-4, 55), (-18, 18), 0.14, 0.14),
    Chain("hair_tail", ("tail1", "tail2"), (4.8, 4.2), (-10, 60), (-26, 26), 0.12, 0.12),
    Chain("hair_wild", ("mane1", "mane2"), (3.7, 3.8), (-4, 50), (-16, 16), 0.18, 0.14),
    Chain("beard_long", ("beard_long1", "beard_long2"), (3.4, 3.0), (-60, 6), (-22, 22), 0.24, 0.14),
)
#: das Banner und der Wimpel hängen an der Waffe
FLAGS = {
    "banner": (Chain("weapon_r", ("flag1", "flag2", "flag3"), (6.9, 6.9, 6.2), (-70, 70), (-24, 24), 0.015, 0.16, 0.8, wind=1.6),),
    "rider": (Chain("weapon_r", ("pennon1", "pennon2"), (4.3, 5.4), (-80, 80), (-40, 40), 0.02, 0.14, 0.5, wind=1.4),),
    "court": (Chain("head", ("h_chaperon_head_band1", "h_chaperon_head_band1_2"), (4.8, 4.8), (-30, 40), (-4, 34), 0.05, 0.16, 1.1),),
    # der Zipfel der Gugel (truppen_diebe)
    "dieb": (Chain("head", ("h_gugel_head_zipfel", "h_gugel_head_zipfel_2", "h_gugel_head_zipfel_2_3"), (2.4, 3.4, 3.2), (-52, 60), (-34, 34), 0.03, 0.15, 1.1, wind=0.5),),
    # auf dem Hofball (truppen_ball): die langen Hängeärmel, die Schleier – und das Tablett des Mundschenks, ein Pendel auf seiner Hand, das immer gerade bleibt
    "alltag": (Chain("arm_r", ("a_bell_arm_r_haengt", "a_bell_arm_r_haengt_2"), (5.4, 4.6), (-150, 150), (-150, 150), 0.015, 0.17, 1.2, wind=0.25),
               Chain("arm_l", ("a_bell_arm_l_haengt", "a_bell_arm_l_haengt_2"), (5.4, 4.6), (-150, 150), (-150, 150), 0.015, 0.17, 1.2, wind=0.25),
               Chain("head", ("h_hennin_head_schleier", "h_hennin_head_schleier_2", "h_hennin_head_schleier_2_3"), (5.0, 6.2, 6.4), (-34, 60), (-34, 34), 0.03, 0.20, 0.8, wind=0.4),
               Chain("head", ("h_escoffion_head_schleier_r", "h_escoffion_head_schleier_r_2"), (6.6, 5.4), (-22, 55), (-34, 12), 0.04, 0.18, 0.9, wind=0.3),
               Chain("head", ("h_escoffion_head_schleier_l", "h_escoffion_head_schleier_l_2"), (6.6, 5.4), (-22, 55), (-12, 34), 0.04, 0.18, 0.9, wind=0.3),
               Chain("hand_l", ("k_tray_hand_l",), (3.4,), (-180, 180), (-180, 180), 0.0, 0.34, 2.0, wind=0.0)),
}
#: was sich an ihm bewegt und deshalb beim Prüfen der Waffen nicht zählt
LOOSE = ("h_chaperon_head_band1", "c_cape1", "c_half_chest", "hair_", "beard_", "x_plume", "x_feather", "flag1", "pennon1", "k_quiver", "k_pack", "k_pots", "k_pavise", "k_horn", "k_sheath", "k_hilt", "k_bag", "k_net", "k_bolts", "k_knives")
SOLVER = 1
CACHE = Path.home() / ".cache/kingdomsatwar/truppen"


def clips(kind: str) -> list:
    out = truppen_moves.SETS[kind]()
    names = [c.name for c in out]
    assert len(set(names)) == len(names), sorted(n for n in names if names.count(n) > 1)
    low = 9.0 if kind in truppen_moves.MOUNTED else 0.0
    for c in out:
        c.ground = low + truppen_moves.GROUND.get(kind, {}).get(c.name, 0.15)
    return out


def roles_of(kind: str) -> list[str]:
    if kind in ("raub", "dieb"):
        return [r for r, d in truppen_raeuber.ROLES.items() if d.get("moves", "raub") == kind]
    return list(truppen.DRIVERS) if kind == "reins" else [r for r, d in truppen.ROLES.items() if d["moves"] == kind]


def probe(kind: str):
    """Prüft mit allem, was die Rollen dieser Kampfart tragen können."""
    from .durchdringung import Probe
    m, k = truppen.build_all()
    if kind in ("raub", "dieb"):
        truppen_raeuber.hang(k, cloak=False)
    wear = {"n_neck", "face_m2"}
    for r in roles_of(kind):
        d = (truppen_raeuber if kind in ("raub", "dieb") else truppen).ROLES[r]
        wear |= set(d["wear"]) | {p for row in d["pick"] for group in row for p in group.split("+") if p}
        if r == "guard":
            wear |= {p for x in truppen.GUARDS.values() for p in x}
    if kind == "reins":
        wear = {p for p in wear if not p.startswith("wp_")}
    seen = {b for p in wear for b in k.pieces.get(p, ())}
    hid = [b for b in truppen_farben.option_bones(k) if b not in seen]
    hid += [b for b in m.bones if b[-3:] in ("_d1", "_d2", "_d3", "_d4") or b.startswith("wp_horn")]
    loose = [b for b in m.bones if b.startswith(LOOSE) or b.endswith(("_so", "_sn", "_sr", "_sl"))]
    return Probe(m, hid, coarse=True, loose=loose)


_LOADED: dict = {}


def _free_one(job: tuple) -> tuple:
    from . import durchdringung as d
    kind, index = job
    if kind not in _LOADED:
        _LOADED[kind] = (clips(kind), probe(kind))
    cs, pr = _LOADED[kind]
    c = cs[index]
    states = c.states()
    hides = [h for h in c.hide if not h[2].startswith("+") and not h[2].endswith("_d0")]
    file = CACHE / f"{SOLVER}_{export._key(states, pr, c.ground, hides, c.loop)}.npz"

    def solve(start, rounds, out):
        new, rest = d.clear(c, start, lambda s: {k: v for k, v in c.pose(s, False).items() if k != "_world"}, pr, ground=c.ground, hides=hides, rounds=rounds)
        CACHE.mkdir(parents=True, exist_ok=True)
        part = out.with_suffix(f".{os.getpid()}.npz")
        np.savez_compressed(part, rest=rest, **{k: np.array([s[k] for s in new]) for k in ("rh", "rq", "lh", "lq")})
        os.replace(part, out)
    if not file.exists():
        solve(states, 30, file)
    # hängt noch etwas fest, geht es von dort aus noch einmal weiter, mit mehr Geduld
    first = np.load(file)
    if float(first["rest"]) > 0.4 and not os.environ.get("NUR_EINMAL"):
        again = file.with_name(file.stem + "_b.npz")
        if not again.exists():
            start = [s.copy() for s in states]
            for f, s in enumerate(start):
                for k in ("rh", "rq", "lh", "lq"):
                    s[k] = first[k][f]
            solve(start, 90, again)
        if float(np.load(again)["rest"]) < float(first["rest"]):
            file = again
    return kind, index, str(file)


def free(all_moves: dict) -> None:
    jobs = [(n, i) for n in all_moves if n != "alltag" for i in range(len(all_moves[n]))]      # (im Alltag fuchtelt niemand mit Klingen: da gibt es nichts freizustellen)
    with multiprocessing.get_context("fork").Pool(os.cpu_count()) as pool:
        for kind, index, file in pool.imap_unordered(_free_one, jobs, chunksize=1):
            c = all_moves[kind][index]
            data = np.load(file)
            states = c.states()
            for f, s in enumerate(states):
                for k in ("rh", "rq", "lh", "lq"):
                    s[k] = data[k][f]
            c.cleared, c.rest = states, float(data["rest"])
    for c in all_moves.get("alltag", ()):
        c.cleared, c.rest = c.states(), 0.0
    for n, cs in all_moves.items():
        rest = sorted(((c.rest, c.name) for c in cs), reverse=True)
        print(f"{n}: frei in {sum(r <= 0.35 for r, _ in rest)} von {len(rest)}; Reste " + ", ".join(f"{b} {r:.2f}" for r, b in rest[:5] if r > 0.35))


# =============================================================================================
# Dateien
# =============================================================================================

def geometry(m: Model) -> bytes:
    """Ein Modell als Datei: Knochen (Eltern zuerst) mit Drehpunkt und Drehung, je Knochen seine Quader – Maße und Verformung wie in Model.java_body."""
    o = export.Out()
    o.b += struct.pack(">i", 0x4B474531)
    o.short(m.tex_w, m.tex_h)
    order = []

    def walk(b, parent):
        order.append((b, parent))
        i = len(order) - 1
        for ch in b.children:
            walk(ch, i)
    for ch in m.root.children:
        walk(ch, -1)
    o.short(len(order))
    for b, parent in order:
        o.utf(b.name)
        o.short(parent)
        o.flt(*b.pivot, *(math.radians(a) for a in b.rotation))
        o.short(len(b.cubes))
        for c in b.cubes:
            n = c.int_size()
            g = tuple((s - k) / 2 for s, k in zip(c.size, n))
            o.short(*c.uv)
            o.flt(*(p + q for p, q in zip(c.origin, g)))
            o.short(*n)
            o.flt(*(c.inflate + gi + ni for gi, ni in zip(g, c.nudge)))
    return bytes(o.b)


def moves(kind: str, models: tuple, all_clips) -> bytes:
    """Wie export.moves, nur ohne Phasen; Ketten auch aus dem Modell der Leute."""
    o = export.Out()
    o.b += struct.pack(">i", 0x4B524C32)
    o.utf("troop_" + kind)
    index = {b: i for i, b in enumerate(DRIVEN)}
    o.byte(len(DRIVEN))
    for b in DRIVEN:
        parent, pivot = PIVOTS[b]
        o.utf(b)
        o.byte(-1 if parent is None else index[parent])
        o.flt(*pivot)
        o.byte(MOVED.index(b) if b in MOVED else -1)
    o.byte(0)
    o.byte(0)
    trails = [t for t in TIPS[kind] if t[3]]
    o.byte(len(trails))
    for bone, a, t, _ in trails:
        o.byte(index[bone])
        o.flt(*a, *t)
        o.byte(3)
    chains = CHAINS + FLAGS.get(kind, ())
    o.byte(len(chains))
    for c in chains:
        m = next(x for x in models if c.bones[0] in x.bones)
        first = m.bones[c.bones[0]]
        parent, extra = first.parent.name, np.zeros(3)
        while parent not in index:
            extra = extra + np.array(m.bones[parent].pivot)
            parent = m.bones[parent].parent.name
        o.byte(index[parent])
        o.byte(3)
        o.byte(len(c.bones))
        for i, (b, ln) in enumerate(zip(c.bones, c.lengths)):
            bone = m.bones[b]
            o.utf(b)
            o.flt(*(np.array(bone.pivot) + (extra if i == 0 else 0)), *bone.rotation, ln)
        o.flt(*c.pitch, *c.roll, c.stiff, c.drag, c.gravity, c.wind)
    o.short(len(all_clips))
    for c in all_clips:
        poses = c.poses()
        o.utf(c.name)
        o.flt(c.t)
        o.byte(1 if c.loop else 0)
        o.flt(getattr(c, "stride", 0.0))
        o.short(len(poses))
        o.byte(len(c.hide))
        for t0, t1, bone in c.hide:
            o.utf(bone)
            o.flt(t0, t1)
        for b in DRIVEN:
            q = np.array([quat(p[b][0]) for p in poses])
            for i in range(1, len(q)):
                if q[i] @ q[i - 1] < 0:
                    q[i] = -q[i]
            still = bool(np.all(np.abs(q - q[0]) < 6e-4))
            o.byte(0 if still else 1)
            o.short(*((q[:1] if still else q) * 32767).reshape(-1))
        for b in MOVED:
            v = np.array([np.zeros(3) if p[b][1] is None else np.asarray(p[b][1], dtype=float) for p in poses])
            still = bool(np.all(np.abs(v - v[0]) < 6e-3))
            o.byte(0 if still else 1)
            o.short(*((v[:1] if still else v) * 512).reshape(-1))
    return bytes(o.b)


def reach(kind: str, c) -> list[float]:
    marks = c.marks.get("hit") or c.marks.get("hook") or []
    if not marks:
        return []
    poses = c.poses()
    out = []
    for h in marks:
        best = 0.0
        for i in range(int(h * RATE) - 2 * RATE, int(h * RATE) + 2 * RATE + 1):
            if 0 <= i < len(poses):
                for bone, _, tip, _ in TIPS[kind]:
                    r, p = poses[i]["_world"][bone]
                    q = p + r @ np.array(tip, dtype=float)
                    best = max(best, float(np.hypot(q[0], q[2])) / 16.0)
        out.append(round(best, 3))
    return out


def times(all_moves: dict) -> dict:
    out = {}
    for kind, cs in all_moves.items():
        rows = {}
        for c in cs:
            marks = {k: [round(x, 2) for x in v] for k, v in sorted(c.marks.items())}
            r = reach(kind, c)
            if r:
                marks["reach"] = r
            adv = [] if c.loop else [round(a, 3) for a in c.advance]
            if adv and max(abs(a) for a in adv) < 1e-3:
                adv = []
            rows[c.name] = dict(t=round(c.t, 3), loop=c.loop, stride=round(getattr(c, "stride", 0.0), 3), marks=marks, adv=adv)
        out[kind] = rows
    return out


#: Haut, Haar und Augen, die zusammengehören; daraus wählt das Spiel (öfter genannt: häufiger)
PEOPLE = (("fair", "brown", "blue"), ("pale", "blond", "blue"), ("ruddy", "chestnut", "brown"), ("tan", "black", "brown"), ("fair", "red", "green"), ("dark", "black", "brown"), ("ruddy", "grey", "grey"), ("fair", "black", "grey"),
          ("tan", "brown", "amber"), ("pale", "red", "green"), ("fair", "blond", "grey"), ("dark", "grey", "brown"))


def data(gear, folk) -> dict:
    f = truppen_farben
    kinds = {}
    for key, table in {**f.CHOICES, **f.PEOPLE}.items():
        kinds.setdefault(id(table), (key, table))
    return {
        "keys": list(f.KEYS), "crest": lords.CREST,
        "choices": {key: kinds[id(table)][0] for key, table in {**f.CHOICES, **f.PEOPLE}.items()},
        "ramps": {key: {n: list(r) for n, r in table.items()} for key, table in kinds.values()},
        "fixed": {k: list(r) for k, r in f.FIXED.items()},
        "people": [list(p) for p in PEOPLE],
        "gear": gear.pieces, "folk": folk.pieces, "fine": gear.fine,
        "shown": sorted(b for b in gear.m.bones if b[-3:] in ("_d0", "_d1", "_d2", "_d3", "_d4") or b == "wp_horn_weapon_l"),
        "faces": {n: {"female": lords.FACES[n].female, "old": lords.FACES[n].old} for n in truppen.FACES},
        "hair": list(truppen.HAIR), "beard": list(truppen.BEARD),
        "roles": {r: {"wear": list(d["wear"]), "pick": [list(x) for x in d["pick"]], "moves": d["moves"]} for r, d in truppen.ROLES.items()},
        "guards": {k: list(v) for k, v in truppen.GUARDS.items()},
        "coversTop": list(truppen.COVERS_TOP), "coversHair": list(truppen.COVERS_HAIR), "coversFace": list(truppen.COVERS_FACE), "closed": list(truppen.CLOSED),
    }


def run(textures_dir: Path, resources: Path, only=(), draw: bool = True) -> None:
    kinds = [k for k in truppen_moves.SETS if not only or k in only]
    all_moves = {k: clips(k) for k in kinds}
    free(all_moves)
    gear, folk = truppen.build(), truppen.build_folk()
    for m, _ in (gear, folk):
        m.pack()
        m.resolve_coplanar()
    target = resources / "assets/kingdomsatwar/troop"
    target.mkdir(parents=True, exist_ok=True)
    total = 0
    from . import truppen_volk
    volk = truppen_volk.build()[0] if "alltag" in kinds else None
    diebe = truppen_raeuber.build()[0] if "dieb" in kinds else None
    for k in kinds:
        b = moves(k, (gear[0], folk[0]) + ((volk,) if k == "alltag" else (diebe,) if k == "dieb" else ()), all_moves[k])
        total += len(b)
        (resources / "assets/kingdomsatwar/ruler" / f"troop_{k}.moves").write_bytes(b)
    if not only:
        (target / "times.json").write_text(json.dumps(times(all_moves), ensure_ascii=False, separators=(",", ":")).replace('},"', '},\n"') + "\n", encoding="utf-8")
    (target / "gear.geo").write_bytes(geometry(gear[0]))
    (target / "folk.geo").write_bytes(geometry(folk[0]))
    (target / "troops.json").write_text(json.dumps(data(gear[1], folk[1]), ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    if draw:
        t = textures_dir / "troop"
        t.mkdir(parents=True, exist_ok=True)
        for name, pair in (("gear", truppen_farben.gear_pair(*gear)), ("folk", truppen_farben.folk_pair(*folk))):
            for part, img in zip("ab", pair):
                img.save(t / f"{name}_{part}.png", optimize=True)
    print(f"Truppen: {len(gear[0].all_cubes())} + {len(folk[0].all_cubes())} Quader, {sum(len(c) for c in all_moves.values())} Bewegungen, {total // 1024} kB")
