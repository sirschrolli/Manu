"""
Bringt die Bewegungen der Zombies in die Mod (seit 2.0): als kleine Datei (assets/kingdomsatwar/zombie/zombie.moves, gelesen von RulerMotion), ihre
Zeiten für den Server (ZombieClip.java, erzeugt) und das Bild der Stümpfe. Die Bilder und Modelle der Zombies selbst bleiben, wie sie sind.
"""
from __future__ import annotations

from pathlib import Path

import numpy as np
from PIL import Image

from ..rulers.export import Out, _f
from .clips import clips
from .rig import DRIVEN, MOVED, PIVOTS, quat


def moves(all_clips) -> bytes:
    """Dasselbe Format wie bei den Herrschern (rulers/export.py), ohne wechselnde Teile, Leuchtspuren und Ketten."""
    import struct
    o = Out()
    o.b += struct.pack(">i", 0x4B524C32)
    o.utf("zombie")
    index = {b: i for i, b in enumerate(DRIVEN)}
    o.byte(len(DRIVEN))
    for b in DRIVEN:
        parent, pivot = PIVOTS[b]
        o.utf(b)
        o.byte(-1 if parent is None else index[parent])
        o.flt(*pivot)
        o.byte(MOVED.index(b) if b in MOVED else -1)
    for _ in range(4):                       # ganz, zerbrochen, Leuchtspuren, Ketten: gibt es hier nicht
        o.byte(0)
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


def java(all_clips) -> str:
    """ZombieClip.java: jede Bewegung mit Dauer, Marken und Weg."""
    rows = []
    for c in all_clips:
        marks = ", ".join(f'"{k}", new float[] {{{", ".join(_f(x) for x in v)}}}' for k, v in sorted(c.marks.items()))
        adv = [] if c.loop else c.advance
        if adv and max(abs(a) for a in adv) < 1e-3:
            adv = []
        rows.append(f'    {c.name.upper()}({_f(c.t)}, {str(c.loop).lower()}, {_f(getattr(c, "stride", 0.0))}, Map.of({marks}), new float[] {{{", ".join(_f(a) for a in adv)}}})')
    body = ",\n".join(rows)
    return f"""package io.github.sirschrolli.kingdomsatwar.entity.creature.zombie;

import java.util.Map;

/**
 * Die Bewegungen der Zombies (seit 2.0), für den Server: wie lange jede dauert, wann darin etwas geschieht und wie weit sie ihn vorwärts trägt. Die
 * Bewegungen selbst (für das Bild) stehen in derselben Reihenfolge in assets/kingdomsatwar/zombie/zombie.moves; die Nummer geht übers Netz.
 *
 * <p>ERZEUGT von tools/generate_entities.py (tools/entitygen/zombies/export.py) – nicht von Hand ändern.
 */
public enum ZombieClip {{
{body};

    private static final float[] NONE = {{}};
    private static final ZombieClip[] ALL = values();

    /** Dauer in Ticks. */
    public final float ticks;
    /** Beginnt sie immer wieder von vorn? */
    public final boolean loop;
    /** Blöcke je Doppelschritt (Gangarten). */
    public final float stride;
    private final Map<String, float[]> marks;
    /** Weg nach vorn in Blöcken am Anfang jedes Ticks (leer: bleibt stehen). */
    private final float[] advance;

    ZombieClip(float ticks, boolean loop, float stride, Map<String, float[]> marks, float[] advance) {{
        this.ticks = ticks;
        this.loop = loop;
        this.stride = stride;
        this.marks = marks;
        this.advance = advance;
    }}

    public static ZombieClip byId(int id) {{
        return id >= 0 && id < ALL.length ? ALL[id] : null;
    }}

    public int length() {{
        return (int) Math.ceil(this.ticks);
    }}

    /** Die Augenblicke (Ticks), die in der Bewegung so heißen: „hit“ Treffer, „fall“ Aufschlag, „spit“, „rip“, „throw“, „ram“, „call“ … */
    public float[] at(String mark) {{
        return this.marks.getOrDefault(mark, NONE);
    }}

    /** Der erste davon, als ganzer Tick (gibt es keinen: das Ende). */
    public int first(String mark) {{
        float[] at = this.at(mark);
        return at.length == 0 ? this.length() : Math.round(at[0]);
    }}

    /** Weg nach vorn (Blöcke) in diesem Tick (0 = erster). */
    public float step(int tick) {{
        return tick >= 0 && tick + 1 < this.advance.length ? this.advance[tick + 1] - this.advance[tick] : 0.0F;
    }}

    /** Der Name in der Datei der Bewegungen. */
    public String id() {{
        return this.name().toLowerCase(java.util.Locale.ROOT);
    }}
}}
"""


def stumps() -> Image.Image:
    """Das Bild der Stümpfe, 32 mal 16: links faules Fleisch (dunkler Rand, helle Fasern), rechts Knochen mit dunklem Mark."""
    rng = np.random.default_rng(11)
    a = np.zeros((16, 32, 4), np.uint8)
    a[..., 3] = 255
    base = np.array([104.0, 34.0, 36.0])
    for y in range(16):
        for x in range(20):
            k = rng.random()
            c = base * (0.72 + 0.5 * k)
            if k > 0.86:
                c = np.array([158.0, 74.0, 66.0])
            elif k < 0.12:
                c = np.array([58.0, 22.0, 26.0])
            a[y, x, :3] = np.clip(c + rng.integers(-5, 5, 3), 0, 255)
        for x in range(20, 32):
            c = np.array([212.0, 202.0, 174.0]) * (0.86 + 0.18 * rng.random())
            a[y, x, :3] = np.clip(c, 0, 255)
    a[8:10, 24:26, :3] = (120, 84, 70)
    return Image.fromarray(a, "RGBA")


def bile() -> Image.Image:
    """Die Pfütze aus Galle, 64 mal 64, hell gemalt (die Farbe setzt das Spiel): ausgefranster Rand, dunkler Saum, Schlieren und Blasen."""
    n = 64
    rng = np.random.default_rng(23)
    y, x = np.mgrid[0:n, 0:n]
    cx, cy = (x + 0.5) / n - 0.5, (y + 0.5) / n - 0.5
    r, w = np.hypot(cx, cy) * 2.0, np.arctan2(cy, cx)
    edge = 0.80 + sum(a * np.sin(k * w + p) for k, a, p in ((2, 0.05, 0.4), (3, 0.06, 2.1), (5, 0.045, 1.0), (8, 0.03, 4.0), (13, 0.02, 0.7)))
    # ein paar Spritzer neben der Lache
    drops = np.zeros((n, n), bool)
    for _ in range(11):
        a, d, s = rng.random() * 2 * np.pi, 0.86 + rng.random() * 0.1, 0.018 + rng.random() * 0.024
        drops |= np.hypot(cx - np.cos(a) * d / 2, cy - np.sin(a) * d / 2) < s
    inside = r < edge
    depth = np.clip((edge - r) / 0.3, 0, 1)
    swirl = np.sin(r * 21 + 3 * np.sin(2 * w + r * 5)) * 0.5 + 0.5
    tone = 0.70 + 0.16 * swirl * depth + 0.10 * rng.random((n, n))
    tone = np.where(depth < 0.16, tone * 0.72, tone)                               # der Saum
    for _ in range(16):                                                           # Blasen: dunkler Ring, heller Punkt
        a, d, s = rng.random() * 2 * np.pi, np.sqrt(rng.random()) * 0.33, 0.016 + rng.random() * 0.03
        bx, by = np.cos(a) * d, np.sin(a) * d
        q = np.hypot(cx - bx, cy - by)
        tone = np.where(q < s, np.where(q > s * 0.62, tone * 0.76, tone * 1.12), tone)
        tone = np.where(np.hypot(cx - bx + s * 0.3, cy - by + s * 0.3) < s * 0.3, 1.0, tone)
    out = np.zeros((n, n, 4), np.uint8)
    out[..., :3] = np.clip(tone * 255, 0, 255).astype(np.uint8)[..., None]
    out[..., 3] = np.where(inside, np.where(depth < 0.16, 210, 255), np.where(drops, 230, 0))
    return Image.fromarray(out, "RGBA")


def run(only: set[str], textures_dir: Path, resources: Path, java_root: Path) -> None:
    if only and "ZombieClip" not in only and "Zombies" not in only:
        return
    all_clips = clips()
    target = resources / "assets/kingdomsatwar/zombie"
    target.mkdir(parents=True, exist_ok=True)
    data = moves(all_clips)
    (target / "zombie.moves").write_bytes(data)
    stumps().save(textures_dir / "undead" / "stumpf.png", optimize=True)
    bile().save(textures_dir / "undead" / "galle.png", optimize=True)
    out = java_root / "entity/creature/zombie"
    out.mkdir(parents=True, exist_ok=True)
    (out / "ZombieClip.java").write_text(java(all_clips), encoding="utf-8")
    print(f"ZombieClip: {len(all_clips)} Bewegungen, {len(data) // 1024} kB")
