"""Was die Künste der Bosse zeigen, aus den Augen eines Spielers – ohne Spiel: kunst_schau.py BILD.png [--grund schnee,stein] [--zeit 0.5,1.2] [--dunkel] SZENE …

SZENE ist eine Zeile Script; `fx` ist bp/scripts/boss/core/fx.js, `d` die Welt, `at(x, z)` ein Punkt am Boden (z: Blöcke vor dem Spieler), `nach(ticks, () => …)` ein
späterer Augenblick. Beispiel:

    kunst_schau.py /tmp/a.png --grund schnee,sculk "fx.circle(d, at(0, 7), 3, 30, { color: 0x9fe8ff })" "fx.beam(d, {x: 0, y: 3, z: 14}, at(1, 2), { color: 0xff5030 })"

Node führt fx.js wirklich aus (nur die Teile des Spiels sind ersetzt) und schreibt jeden Aufruf mit; die Teilchen kommen frisch aus kaw/bossart.py und kaw/hueter.py,
ihre Formeln rechnet kaw/molang.py. Lage der Bilder wie in der Vorschau von Snowstorm. Je Grund eine Zeile, je Augenblick eine Spalte."""
import argparse
import json
import random
import subprocess
import sys
import tempfile
from pathlib import Path

import numpy as np
from PIL import Image

sys.dont_write_bytecode = True
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from kaw import blick  # noqa: E402

STUB = """
const calls = [];
let now = 0;
const queue = [], later = (ticks, fn) => queue.push([now + ticks, fn]);
class MolangVariableMap {
  constructor() { this.v = {}; }
  setFloat(k, x) { this.v[k.replace("variable.", "")] = x; }
  setVector3(k, p) { k = k.replace("variable.", ""); this.v[k + ".x"] = p.x; this.v[k + ".y"] = p.y; this.v[k + ".z"] = p.z; }
  setColorRGB(k, c) { k = k.replace("variable.", ""); this.v[k + ".r"] = c.red; this.v[k + ".g"] = c.green; this.v[k + ".b"] = c.blue; }
}
const CameraShakeType = {}, system = { get currentTick() { return now; } };
const everyoneIn = () => EYE;
const particleRoom = (d, at, n) => n;
const playSound = () => undefined, particle = (d, name, at) => d.spawnParticle(`kingdomsatwar:${name}`, at);
const dist = (a, b) => Math.hypot(a.x - b.x, a.y - b.y, a.z - b.z);
const single = () => false, hoop = single, crack = single, hole = single, rays = single, sickle = single;      // Gestalten (core/shapes.js) zeigt diese Vorschau nicht: Es kommen die Bilder und Funken, die sie ersetzen
"""


def recorded(scenes, dark=False, eye=None):
    """Alle Aufrufe der Szenen: [(Tick, Teilchen, Ort, Werte)]. `eye`: Dort steht der Spieler (freie Sicht für ihn)."""
    text = (HERE.parent / "bp/scripts/boss/core/fx.js").read_text(encoding="utf-8")
    text = "\n".join(line for line in text.splitlines() if not line.startswith("import ")).replace("export ", "")
    names = [w for w in ("burst", "spray", "ring", "disc", "sector", "column", "helix", "line", "beam", "fan", "lane", "flat", "circle", "castCircle", "wave", "stand", "pillar", "bolt", "arc", "lance", "blast", "fissure", "vortex", "wheel", "ray", "streak", "laser") if f" {w} =" in text or f"function {w}(" in text]
    seen = f"[{{ location: {{ x: {eye[0]}, y: {eye[1] - 1.6}, z: {eye[2]} }}, spawnParticle: () => undefined }}]" if eye else "[]"
    script = f"const EYE = {seen};" + STUB + text + f"""
const fx = {{ {", ".join(names)} }};
const d = {{ spawnParticle: (id, at, map) => calls.push([now, id, at, {{ ...(map?.v ?? {{}}) }}]), getPlayers: () => [], getSkyLightLevel: () => {0 if dark else 15} }};
const at = (x, z, y = 0) => ({{ x, y, z }});
const nach = (ticks, fn) => queue.push([ticks, fn]);
{chr(10).join(s + ";" for s in scenes)}
while (queue.length) {{ queue.sort((a, b) => a[0] - b[0]); const [t, fn] = queue.shift(); now = t; fn(); }}
console.log(JSON.stringify(calls));
"""
    with tempfile.TemporaryDirectory() as folder:
        file = Path(folder) / "szene.mjs"
        file.write_text(script, encoding="utf-8")
        done = subprocess.run(["node", str(file)], capture_output=True, text=True, timeout=60)
    if done.returncode:
        raise SystemExit(done.stderr[-1500:])
    return json.loads(done.stdout)


def main():
    a = argparse.ArgumentParser()
    a.add_argument("bild")
    a.add_argument("szene", nargs="+")
    a.add_argument("--grund", default="stein")
    a.add_argument("--zeit", default="0.6")
    a.add_argument("--auge", default="0,2.2,-1", help="Ort der Kamera (x,y,z); sie blickt nach +z")
    a.add_argument("--neigung", type=float, default=16)
    a.add_argument("--fern", action="store_true", help="niemand steht dort: ohne die freie Sicht für den Getroffenen")
    a.add_argument("--dunkel", action="store_true", help="Nacht: Dann leuchtet, was leuchten kann")
    a = a.parse_args()
    effects, sheets = blick.fresh()
    eye = [*map(float, a.auge.split(","))]
    calls = recorded(a.szene, a.dunkel, None if a.fern else eye)
    grounds, times = a.grund.split(","), [float(t) for t in a.zeit.split(",")]
    view = blick.View(blick.vec(*eye), a.neigung)
    out = Image.new("RGB", (view.wide * len(times), view.high * len(grounds)))
    for i, name in enumerate(grounds):
        for k, second in enumerate(times):
            random.seed(4)
            np.random.seed(4)
            image, depth = view.ground(blick.GROUNDS[name])
            blick.paint(view, image, depth, calls, effects, sheets, second)
            out.paste(Image.fromarray(image.astype(np.uint8)), (k * view.wide, i * view.high))
    out.save(a.bild)
    unknown = {c[1] for c in calls} - set(effects)
    print(f"{len(calls)} Aufrufe" + (f", unbekannt: {', '.join(sorted(unknown))}" if unknown else ""))


if __name__ == "__main__":
    main()
