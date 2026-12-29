"""
Bringt die Herrscher in die Mod (seit 2.0): Geometrie (Java), Texturen beider Phasen (mit eingebackenen Fugenschatten), die
ausgerechneten Bewegungen als kleine Datei je Herrscher (assets/kingdomsatwar/ruler/<name>.moves, gelesen von RulerMotion) und die
Zeiten der Treffer für den Server (RulerTimes.java, erzeugt).
"""
from __future__ import annotations

import hashlib
import importlib
import json
import multiprocessing
import os
import struct
from pathlib import Path

import numpy as np

from ..geometry import Model
from ..paint import paint_model
from ..stage import bake, occlusion
from . import cloth, lords, mehr_moves, waffen
from .common_moves import captive
from .moves import RATE
from .rig import DRIVEN, MOVED, PIVOTS, quat

#: Name → (Klasse, Beschreibung)
RULERS = {
    "harald": ("HaraldGeometry", "Geometrie von König Harald dem Grauen (2.0): das Gerüst der Herrscher (siehe tools/entitygen/rulers), dazu Harnisch, "
               "Wolfspelz mit Kopf (pelt, wolf, paw), Zinnenkrone (crown), Bart und Haar, Umhang, Kriegshammer (hammer) und Turmschild (shield)."),
    "morwen": ("MorwenGeometry", "Geometrie der Herzogin Morwen (2.0): das Gerüst der Herrscher, dazu Mieder, geschlitztes Kleid, Federmantel (mantle, fan…), "
               "Umhang aus Schwungfedern, Reif mit Schwingen (crown) und die Rabensense (scythe, raven, blade0…6)."),
    "kasimir": ("KasimirGeometry", "Geometrie des Fürsten Kasimir (2.0): das Gerüst der Herrscher, dazu vergoldeter Harnisch mit Sonnengesicht, Puffärmel, halber "
                "Umhang, Strahlenkrone (crown, halo) und die Doppelklinge (blade_a, blade_b; in der zweiten Phase blade_c links)."),
    "ansgar": ("AnsgarGeometry", "Geometrie des Grafen Ansgar (2.0): das Gerüst der Herrscher, dazu Halbharnisch mit Schwan, Federkragen (ruff), Schwanenflügel an "
               "Reif und Schulter, Umhang aus Gefieder und zwei Silberklingen (sword_r, sword_l)."),
}
#: die vier Gestalten der kleineren Herrscher (siehe lords.py)
LESSER = {
    "knight": ("KnightGeometry", "Geometrie des Ritters unter den kleineren Herrschern (2.0): das Gerüst der Herrscher, dazu drei Rüstungsklassen, Gesichter, Haar, Bärte und "
               "Kronen zur Auswahl (LordTraits), Langschwert (sword) und Wappenschild (shield)."),
    "brute": ("BruteGeometry", "Geometrie des Haudegens unter den kleineren Herrschern (2.0): Pelz, bloße Arme oder schwere Schultern, Hörnerhelm, Streitaxt (axe) mit einem oder zwei Blättern."),
    "fencer": ("FencerGeometry", "Geometrie des Fechters unter den kleineren Herrschern (2.0): Wams mit Puffärmeln, Halskrause, Barett, Rapier (rapier) und Linkhand (dagger)."),
    "fox": ("FoxGeometry", "Geometrie des Fuchses unter den kleineren Herrschern (2.0): Kapuze, langer Mantel, Fuchspelz mit Schwanz, Falchion (falchion), kleine Armbrust (crossbow) und Messer (knife)."),
}
RULERS |= LESSER
#: Leuchtspuren der Waffen: (Knochen, Anfang, Spitze, Phasen als Bits)
TRAILS = {
    "harald": (("weapon_r", (0, -18.4, -5.2), (0, -24.2, -6.6), 3),),
    "morwen": (("weapon_r", (0, -22.2, -2.6), (0, -14.0, -18.0), 3),),
    "kasimir": (("weapon_r", (0, -6.5, 0), (0, -22.6, 0), 3), ("weapon_r", (0, 9.5, 0), (0, 25.6, 0), 1), ("weapon_l", (0, -6.5, 0), (0, -22.6, 0), 2)),
    "ansgar": (("weapon_r", (0, -5, 0), (0, -21.2, 2.4), 3), ("weapon_l", (0, -5, 0), (0, -19.2, 2.2), 3)),
    "knight": (("weapon_r", (0, -5, 0), (0, -27.6, 0), 3),),
    "brute": (("weapon_r", (0, -15.6, -5.6), (0, -24.6, -5.8), 3),),
    "fencer": (("weapon_r", (0, -8, 0), (0, -27.4, 0), 3), ("weapon_l", (0, -4.4, 0), (0, -14.2, 0), 3)),
    "fox": (("weapon_r", (0, -4.4, -0.6), (0, -21.6, 0.4), 3), ("weapon_l", (0, -3.4, 0), (0, -12.8, 0.6), 2)),
}
GROUPS = {"weapon_r": (2, 2), "weapon_l": (4, 4)} | waffen.BLANK
#: so tief darf die Waffe bei diesen Bewegungen in den Boden fahren (Einheiten; sonst gar nicht)
GROUND = {
    "harald": {"beben": 1.2, "dreischlag": 1.2, "sprung": 1.4, "erdspalter": 2.4, "pendel": 1.2, "fallbeil": 1.4, "bebenkette": 1.2, "geroell": 2.0, "schildbeben": 1.4, "schildkante": 0.8},
    "morwen": {"mondbogen": 4.0, "reigen": 4.0, "todesrad": 3.0, "sichelsprung": 4.0},
    "kasimir": {"stabsprung": 3.0, "wirbeldach": 1.0, "kniet_nieder": 3.0, "kniet": 3.0, "steht_auf": 3.0},
    "ansgar": {"sturzflug": 4.0, "schwanengesang": 1.0, "kniet_nieder": 3.0, "kniet": 3.0, "steht_auf": 3.0},
    "knight": {"scheitelhau": 1.4, "unterhau": 0.8, "faellt": 1.0},
    "brute": {"spalter": 2.4, "sprunghieb": 2.4, "wechselhieb": 2.4, "raserei": 0.8, "faellt": 1.0},
    "fencer": {"sprungstoss": 3.0, "kniet_nieder": 1.0, "kniet": 1.0, "steht_auf": 1.0},
    "fox": {"sprungschnitt": 2.0, "feger": 0.5},
}


def module(name: str):
    return importlib.import_module(f"entitygen.rulers.{name}")


#: Bewegungen der zweiten Phase, deren Name es nicht schon sagt (die "2" am Ende)
SECOND = {
    "harald": ("dreischlag", "wirbel", "sprung", "erdspalter", "pendel", "hammerstoss", "fallbeil", "drehschritt", "bebenkette", "geroell"),
    "morwen": ("reigen", "federsturm", "sensenwurf", "rueckschnitt", "todesrad", "sichelsprung", "krallen", "rabenzug", "aufspiessen", "rueckwirbel"),
    "kasimir": ("zwilling", "kreuzsprung", "sonnenrad", "scherenlauf", "fontaene", "trommelfeuer", "doppelstoss", "kreisel", "klingenkreuz"),
    "ansgar": ("klingentanz", "pfeilschritt", "sturzflug", "acht", "windmuehle", "rueckkehr", "federschritt", "schwanengesang"),
    "knight": ("zornhau", "halbschwert", "scheitelhau", "windmuehle", "unterhau", "wirbelhau"),
    "brute": ("raserei", "wirbelwind", "sprunghieb", "baumfaeller", "gebruell", "wechselhieb"),
    "fencer": ("stichregen", "kreuzschnitt", "sprungstoss", "rueckzugsstich", "schattenschritt", "wirbelstoss"),
    "fox": ("doppelzahn", "genickstich", "messerwurf", "wirbelklinge", "sprungschnitt"),
}
#: was jeder erst nach dem Bruch der Rüstung tut (oder erleidet)
LATE = ("taumelt", "kniet_nieder", "kniet", "steht_auf", "faellt", "siegt", "verneigt", "gebunden", "gebunden_geht", "gebunden_sitzt")


def second(name: str, clip: str) -> bool:
    return clip.endswith("2") or clip in SECOND[name] or clip in LATE


def clips(name: str) -> list:
    """Alle Bewegungen eines Herrschers (noch ohne das Ausweichen der Waffen, siehe :func:`free`)."""
    mod = importlib.import_module(f"entitygen.rulers.{name}_moves")
    heavy = name == "harald"
    if name in LESSER:
        out = mod.clips() + mehr_moves.lesser_gestures(name, mod.S, mod.T, name == "knight")
        out += mehr_moves.reactions(mod.S, mod.T, name == "knight", {"knight": 1.2, "brute": 1.5}.get(name, 1.0), {"brute": 0.0, "knight": 28.0}.get(name, 38.0))
    else:
        out = mod.clips() + getattr(mehr_moves, name)(mod.S, mod.T) + mehr_moves.gestures(name, mod.S, mod.T, heavy)
        out += mehr_moves.reactions(mod.S, mod.T, heavy, 1.6 if heavy else 1.0, 0.0 if heavy else 34.0)
    out += captive(name, mod.T)
    for c in out:
        c.ground = 8.0 if c.name in ("sitzt", "erhebt", "gebunden_sitzt") else GROUND.get(name, {}).get(c.name, 0.15)      # auf dem Thron liegt der Boden tiefer
    return out


#: bei jeder Änderung an der Rechnung in durchdringung.py hochzählen
SOLVER = 3
CACHE = Path.home() / ".cache/kingdomsatwar/herrscher"


def _key(states: list, probe, ground: float, hides, loop: bool) -> str:
    h = hashlib.sha256(f"{SOLVER} {ground} {hides} {loop}".encode())
    for a in (probe.boxes.mid, probe.boxes.half):
        h.update(np.round(a, 4).tobytes())
    h.update(" ".join(probe.boxes.bone).encode())
    for s in states:
        for k in sorted(s):
            h.update(np.round(s[k], 5).tobytes())
    return h.hexdigest()[:32]


def _free_one(job: tuple) -> tuple:
    """Räumt die Waffen einer Bewegung aus dem Körper (siehe durchdringung.clear); Ergebnis: die vier Kanäle beider Fäuste je Bild."""
    from . import durchdringung as d
    name, index = job
    if name not in _LOADED:
        m = model(name)
        _LOADED[name] = (clips(name), {b: d.of(name, m, b) for b in (False, True)})
    all_clips, probes = _LOADED[name]
    c = all_clips[index]
    probe = probes[second(name, c.name)]
    states = c.states()
    file = CACHE / f"{_key(states, probe, c.ground, c.hide, c.loop)}.npz"
    if not file.exists():
        new, rest = d.clear(c, states, lambda s: {k: v for k, v in c.pose(s, False).items() if k != "_world"}, probe, ground=c.ground, hides=c.hide)
        CACHE.mkdir(parents=True, exist_ok=True)
        part = file.with_suffix(f".{os.getpid()}.npz")
        np.savez_compressed(part, rest=rest, **{k: np.array([s[k] for s in new]) for k in ("rh", "rq", "lh", "lq")})
        os.replace(part, file)
    return name, index, str(file)


_LOADED: dict = {}


def free(names: list[str], all_moves: dict) -> None:
    """Setzt in allen Bewegungen die freigeräumten Haltungen ein (gerechnet auf allen Kernen, was sich nicht geändert hat, kommt aus dem Zwischenspeicher)."""
    jobs = [(n, i) for n in names for i in range(len(all_moves[n]))]
    with multiprocessing.get_context("fork").Pool(os.cpu_count()) as pool:
        for name, index, file in pool.imap_unordered(_free_one, jobs, chunksize=1):
            c = all_moves[name][index]
            data = np.load(file)
            states = c.states()
            for f, s in enumerate(states):
                for k in ("rh", "rq", "lh", "lq"):
                    s[k] = data[k][f]
            c.cleared, c.rest = states, float(data["rest"])
    for n in names:
        rest = sorted(((c.rest, c.name) for c in all_moves[n]), reverse=True)
        print(f"{n}: Waffen frei in {sum(r <= 0.35 for r, _ in rest)} von {len(rest)} Bewegungen; schlimmste Reste " + ", ".join(f"{b} {r:.2f}" for r, b in rest[:5]))


def model(name: str) -> Model:
    m = module(name).build()
    m.pack()
    m.resolve_coplanar()
    return m


def textures(name: str, m: Model, target: Path) -> None:
    mod = module(name)
    target.mkdir(parents=True, exist_ok=True)
    if name in LESSER:                                                  # kodiert: Die Farben setzt erst das Spiel ein
        for broken in (False, True):
            for part, img in zip("ab", lords.textures(mod, m, broken, {k: GROUPS[k] for k in ("weapon_r", "weapon_l")} | {b: (0, 0) for b in m.bones if "blade" in b or b in ("axe_single", "axe_double")})):
                img.save(target / f"{name}{'_broken' if broken else ''}_{part}.png", optimize=True)
        return
    for broken in (False, True):
        v = name + ("_broken" if broken else "")
        img, glow = paint_model(m, mod.materials(v), mod.PALETTES[v], seed=100, params={"variant": v, "res": m.tex_res, "broken": broken})
        ao = occlusion(m, None, groups=GROUPS, reach=5.0, hidden=mod.WHOLE if broken else mod.BROKEN)
        bake(img, ao).save(target / f"{v}.png", optimize=True)
        if glow.getbbox() is not None and not broken:
            glow.save(target / f"{name}_glow.png", optimize=True)


class Out:
    def __init__(self):
        self.b = bytearray()

    def utf(self, s: str):
        e = s.encode("utf-8")
        self.b += struct.pack(">H", len(e)) + e

    def byte(self, v: int):
        self.b += struct.pack(">b", v)

    def short(self, *v):
        self.b += struct.pack(f">{len(v)}h", *(max(-32768, min(32767, int(round(x)))) for x in v))

    def flt(self, *v):
        self.b += struct.pack(f">{len(v)}f", *(float(x) for x in v))


def moves(name: str, m: Model, all_clips) -> bytes:
    mod = module(name)
    o = Out()
    o.b += struct.pack(">i", 0x4B524C32)
    o.utf(name)
    index = {b: i for i, b in enumerate(DRIVEN)}
    o.byte(len(DRIVEN))
    for b in DRIVEN:
        parent, pivot = PIVOTS[b]
        o.utf(b)
        o.byte(-1 if parent is None else index[parent])
        o.flt(*pivot)
        o.byte(MOVED.index(b) if b in MOVED else -1)
    for names in (mod.WHOLE, mod.BROKEN):
        o.byte(len(names))
        for n in names:
            o.utf(n)
    o.byte(len(TRAILS[name]))
    for bone, a, t, mask in TRAILS[name]:
        o.byte(index[bone])
        o.flt(*a, *t)
        o.byte(mask)
    chains = cloth.CHAINS[name]
    o.byte(len(chains))
    for c in chains:
        # hängt sie an einem Knochen, der nicht gesteuert ist, zählt der nächste gesteuerte darüber (die Lage dazwischen ist fest)
        parent, extra = c.parent, np.zeros(3)
        while parent not in index:
            extra = extra + np.array(m.bones[parent].pivot)
            parent = m.bones[parent].parent.name
        o.byte(index[parent])
        gone, only = _under(m, c.bones[0], mod.WHOLE), _under(m, c.bones[0], mod.BROKEN)
        o.byte(1 if gone else 2 if only else 3)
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
            still = bool(np.all(np.abs(q - q[0]) < 2e-4))
            o.byte(0 if still else 1)
            o.short(*((q[:1] if still else q) * 32767).reshape(-1))
        for b in MOVED:
            v = np.array([np.zeros(3) if p[b][1] is None else np.asarray(p[b][1], dtype=float) for p in poses])
            still = bool(np.all(np.abs(v - v[0]) < 2e-3))
            o.byte(0 if still else 1)
            o.short(*((v[:1] if still else v) * 512).reshape(-1))
    return bytes(o.b)


def _under(m: Model, bone: str, names) -> bool:
    b = m.bones[bone]
    while b is not None:
        if b.name in names:
            return True
        b = b.parent
    return False


def reach(name: str, c) -> list[float]:
    """Wie weit (Blöcke, waagrecht, unvergrößert) die Klinge bei jedem Treffer reicht."""
    marks = c.marks.get("hit") or c.marks.get("hook") or []
    if not marks:
        return []
    poses = c.poses()
    out = []
    for h in marks:
        best = 0.0
        for i in range(int(h * RATE) - 2 * RATE, int(h * RATE) + 2 * RATE + 1):
            if 0 <= i < len(poses):
                for bone, _, tip, _ in TRAILS[name]:
                    r, p = poses[i]["_world"][bone]
                    q = p + r @ np.array(tip, dtype=float)
                    best = max(best, float(np.hypot(q[0], q[2])) / 16.0)
        out.append(best)
    return out


def _f(v: float) -> str:
    s = f"{v:.3f}".rstrip("0").rstrip(".")
    return ("0" if s in ("-0", "") else s) + "F"


def times(all_moves: dict) -> str:
    """RulerTimes.java: was der Server über die Bewegungen wissen muss."""
    body = []
    for name, cs in all_moves.items():
        rows = []
        for c in cs:
            all_marks = dict(c.marks)
            r = reach(name, c)
            if r:
                all_marks["reach"] = r
            marks = ", ".join(f'"{k}", new float[] {{{", ".join(_f(x) for x in v)}}}' for k, v in sorted(all_marks.items()))
            adv = [] if c.loop else c.advance
            if adv and max(abs(a) for a in adv) < 1e-3:
                adv = []
            stride = getattr(c, "stride", 0.0)
            rows.append(f'                new Move("{c.name}", {_f(c.t)}, {str(c.loop).lower()}, {_f(stride)}, Map.of({marks}), new float[] {{{", ".join(_f(a) for a in adv)}}})')
        body.append(f'    private static List<Move> {name}() {{\n        return List.of(\n' + ",\n".join(rows) + ");\n    }")
    puts = ",\n            ".join(f'Map.entry("{n}", index({n}()))' for n in all_moves)
    lists = "\n\n".join(body)
    return f"""package io.github.sirschrolli.kingdomsatwar.entity.realm.ruler;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Die Zeiten der Bewegungen der Herrscher (seit 2.0), für den Server: wie lange jede dauert, wann sie trifft und wie weit sie ihn dabei
 * vorwärts trägt. Die Bewegungen selbst (für das Bild) stehen in assets/kingdomsatwar/ruler.
 *
 * <p>ERZEUGT von tools/generate_entities.py (tools/entitygen/rulers/export.py) – nicht von Hand ändern.
 */
public final class RulerTimes {{
    /**
     * Eine Bewegung. {{@code marks}}: Augenblicke in Ticks ("hit" Treffer, "dash" Satz, "jump" Absprung, "order" Befehl, "break" die Rüstung
     * bricht …) und als "reach" je Treffer, wie weit die Klinge reicht (Blöcke, unvergrößert); {{@code advance}}: Weg nach vorn in Blöcken am
     * Ende jedes Ticks (leer: bleibt stehen); {{@code stride}}: Blöcke je Doppelschritt.
     */
    public record Move(String name, float ticks, boolean loop, float stride, Map<String, float[]> marks, float[] advance) {{
        private static final float[] NONE = {{}};

        public float[] at(String mark) {{
            return this.marks.getOrDefault(mark, NONE);
        }}

        public int length() {{
            return (int) Math.ceil(this.ticks);
        }}

        /** Weg nach vorn (Blöcke) in diesem Tick (0 = erster). */
        public float step(int tick) {{
            return tick >= 0 && tick + 1 < this.advance.length ? this.advance[tick + 1] - this.advance[tick] : 0.0F;
        }}
    }}

    /** Die Bewegungen eines Herrschers: nach Nummer (für die Übertragung) und nach Name. */
    public record Table(List<Move> moves, Map<String, Integer> index) {{
        public int number(String name) {{
            return this.index.getOrDefault(name, -1);
        }}

        public Move get(String name) {{
            int i = this.number(name);
            if (i < 0) {{
                throw new IllegalArgumentException("unbekannte Bewegung: " + name);
            }}
            return this.moves.get(i);
        }}

        public boolean has(String name) {{
            return this.index.containsKey(name);
        }}
    }}

    private static final Map<String, Table> ALL = Map.ofEntries(
            {puts});

    private RulerTimes() {{}}

    public static Table of(String ruler) {{
        return ALL.get(ruler);
    }}

    public static java.util.Set<String> rulers() {{
        return ALL.keySet();
    }}

    private static Table index(List<Move> moves) {{
        Map<String, Integer> index = new LinkedHashMap<>();
        for (int i = 0; i < moves.size(); i++) {{
            index.put(moves.get(i).name(), i);
        }}
        return new Table(moves, index);
    }}

{lists}
}}
"""


def choices() -> dict:
    """lords.json: die Tonleitern und woraus jede der vier Gestalten wählt (gelesen von LordTraits und LordTextures)."""
    kinds = {}
    for key, table in lords.CHOICES.items():
        kinds.setdefault(id(table), (key, table))
    return {
        "keys": list(lords.KEYS), "crest": lords.CREST,
        "choices": {key: kinds[id(table)][0] for key, table in lords.CHOICES.items()},
        "ramps": {key: {n: list(r) for n, r in table.items()} for key, table in kinds.values()},
        "fixed": {k: list(r) for k, r in lords.FIXED.items()},
        "ranks": lords.ARMOR,
        "faces": {n: {"female": f.female, "old": f.old} for n, f in lords.FACES.items()},
        "looks": {n: {"faces": list(module(n).FACES), "hair": list(module(n).HAIR), "beard": list(module(n).BEARD), "classes": {b: list(v) for b, v in module(n).CLASSES.items()},
                      "regal": list(module(n).REGAL), "helm": list(module(n).HELM)} for n in LESSER},
    }


def trail_texture(target: Path) -> None:
    """Der Weg einer Klinge durch die Luft: oben (Spitze) eine helle Schneide, zum Heft hin feine Schlieren, die sich verlieren."""
    from PIL import Image

    w, h = 64, 32
    rng = np.random.default_rng(7)
    streak = np.convolve(rng.random(h + 8), np.ones(3) / 3, "same")[4:4 + h]
    v = (np.arange(h) + 0.5) / h
    edge = np.exp(-((v - 0.10) / 0.055) ** 2)
    body = np.clip(1.0 - v, 0.0, 1.0) ** 1.7 * (0.45 + 0.55 * streak)
    tip = np.clip(v / 0.05, 0.0, 1.0)
    a = np.clip((0.95 * edge + 0.62 * body) * tip, 0.0, 1.0)
    u = (np.arange(w) + 0.5) / w
    img = np.zeros((h, w, 4), np.uint8)
    img[..., :3] = 255
    img[..., 3] = np.round(255 * a[:, None] * np.clip(1.05 - 0.45 * u[None, :], 0.0, 1.0)).astype(np.uint8)
    target.mkdir(parents=True, exist_ok=True)
    Image.fromarray(img, "RGBA").save(target / "trail.png")


def run(only: set[str], java_geom: Path, package: str, textures_dir: Path, resources: Path, java_root: Path) -> None:
    wanted = [n for n, (cls, _) in RULERS.items() if not only or cls in only or "Rulers" in only]
    if not wanted and "RulerTimes" not in only:
        return
    all_moves = {n: clips(n) for n in RULERS}
    free(list(RULERS), all_moves)
    for n in wanted:
        cls, doc = RULERS[n]
        m = model(n)
        (java_geom / f"{cls}.java").write_text(m.java_class(package, cls, doc), encoding="utf-8")
        textures(n, m, textures_dir / "ruler")
        target = resources / "assets/kingdomsatwar/ruler"
        target.mkdir(parents=True, exist_ok=True)
        data = moves(n, m, all_moves[n])
        (target / f"{n}.moves").write_bytes(data)
        print(f"{cls}: {len(m.all_cubes())} Quader, {len(all_moves[n])} Bewegungen, {len(data) // 1024} kB")
    trail_texture(textures_dir / "ruler")
    (resources / "assets/kingdomsatwar/ruler/lords.json").write_text(json.dumps(choices(), ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    t = java_root / "entity/realm/ruler"
    t.mkdir(parents=True, exist_ok=True)
    (t / "RulerTimes.java").write_text(times(all_moves), encoding="utf-8")
