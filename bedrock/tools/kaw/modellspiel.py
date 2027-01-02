"""Lässt `setupAnim` eines Java-Modells laufen und tastet seine Bewegungen ab, ohne dass Java nötig ist.

    series = play(ctx, "client/model/creature/WarHoundModel", parts, {"springt": [{"leap": 0.1, …}, …]})

Die Klassen unter client/model/creature rechnen nur mit Kommazahlen: Sie werden Wort für Wort zu JavaScript (Typen fort, `for` über Felder, Felder in geschweiften Klammern) und laufen
in Node gegen nachgebaute Modellteile. Heraus kommt je Bewegung dieselbe Reihe wie aus dem Export: { Teil: { rx, ry, rz, x, y, z, sx, sy, sz: [je Bild ein Wert], v } }, gemessen ab der
Ruhehaltung (rig.tracks). Was der Übersetzer nicht kennt, scheitert in Node – beim Bauen, nicht im Spiel."""
import json
import re
import shutil
import subprocess

TYPES = r"(?:float|int|boolean|double|long|String|ModelPart|var)"
STAGE = """
const Mth = { PI: Math.PI, TWO_PI: Math.PI * 2, HALF_PI: Math.PI / 2, DEG_TO_RAD: Math.PI / 180, RAD_TO_DEG: 180 / Math.PI, sin: Math.sin, cos: Math.cos, sqrt: Math.sqrt, abs: Math.abs, atan2: Math.atan2, floor: Math.floor,
  clamp: (v, a, b) => Math.max(a, Math.min(b, v)), lerp: (k, a, b) => a + (b - a) * k, wrapDegrees: a => ((a + 180) % 360 + 360) % 360 - 180 };
const Anim = { DEG: Math.PI / 180, TAU: Math.PI * 2 };
const CHANNELS = [["rx", "xRot"], ["ry", "yRot"], ["rz", "zRot"], ["x", "x"], ["y", "y"], ["z", "z"], ["sx", "xScale"], ["sy", "yScale"], ["sz", "zScale"], ["v", "visible"]];
class ModelPart {
  constructor(def, all) { this.def = def; this.all = all; this.reset(); }
  getChild(name) { const found = this.all.get(name); if (!found) throw new Error(`Teil ${name} fehlt`); return found; }
  reset() { const [x, y, z] = this.def.at, [xRot, yRot, zRot] = this.def.rot; Object.assign(this, { x, y, z, xRot, yRot, zRot, xScale: 1, yScale: 1, zScale: 1, visible: 1 }); }
}
let current;
class EntityModel { constructor(root) { this.root = root; } setupAnim() { for (const part of current.values()) part.reset(); } }
"""


def body_of(text: str, at: int) -> int:
    """Wo die Klammer, die an oder nach `at` aufgeht, wieder zugeht."""
    depth = 0
    for i in range(text.index("{", at), len(text)):
        depth += {"{": 1, "}": -1}.get(text[i], 0)
        if not depth:
            return i
    raise ValueError("Klammer geht nicht zu")


def translate(text: str, numbers: dict) -> str:
    text = re.sub(r"/\*.*?\*/|//[^\n]*", "", text, flags=re.S)
    text = re.sub(r"^(package|import) .*?;\n", "", text, flags=re.M)
    text = re.sub(r"@\w+(\([^)]*\))?\s*", "", text)
    text = re.sub(r"(?<![\w.])(?:[a-z]\w*\.)+([A-Z]\w*)", r"\1", text)                         # volle Namen
    for name, value in numbers.items():
        text = re.sub(rf"\b{re.escape(name)}\b", str(value), text)
    # innere Klassen kommen nach vorn
    inner = []
    while found := re.search(r"(?:private |public |protected )?static (?:final )?class (\w+)[^{]*\{", text):
        end = body_of(text, found.start())
        inner.append(text[found.start():end + 1])
        text = text[:found.start()] + text[end + 1:]
    return "\n".join([*(plain(one) for one in inner), plain(text)])


def plain(text: str) -> str:
    name = re.search(r"class (\w+)", text)[1]
    base = re.search(r"class \w+(?:<[^{]*?>)? extends (\w+)", text)
    types = rf"(?:{TYPES[3:-1]}|[A-Z]\w*)"
    head = text.index("{", text.index("class "))
    constants, fields, rest = [], [], text[head + 1:text.rindex("}")]

    def field(found):
        flags, kind, dims, label, value = found[1] or "", found[2], found[3] or "", found[4], found[5]
        if value is None:
            return ""
        value = value.strip()
        if "static" in flags:
            constants.append(f"const {label} = {value};")
        else:
            fields.append(f"  {label} = {value};")
        return ""
    # Felder stehen in der ersten Ebene der Klasse
    out, depth, line = [], 0, []
    for piece in re.split(r"([{};])", rest):
        line.append(piece)
        depth += {"{": 1, "}": -1}.get(piece, 0)
        if depth == 0 and piece in (";", "}"):
            whole = "".join(line)
            found = re.fullmatch(rf"\s*((?:private |public |protected |static |final )*)({types}(?:<[^=;]*>)?)((?:\[\])*) (\w+)(?: = (.*?))?;", whole, re.S)
            if piece == ";" and found:
                field(found)
            elif piece == "}" and "=" in whole.split("(")[0]:
                continue                                                                       # „= {1, 2};“ geht mit dem Strichpunkt weiter
            else:
                out.append(whole)
            line = []
    methods = "".join(out)
    names = lambda args: ", ".join(re.sub(r".*[\s\]](\w+)$", r"\1", a.strip()) for a in re.sub(r"<[^>]*>", "", args).split(",") if a.strip())  # noqa: E731
    methods = re.sub(rf"(?:public |private |protected )?{name}\(([^)]*)\) \{{", lambda m: f"constructor({names(m[1])}) {{", methods)
    methods = re.sub(rf"(?:public |private |protected )?(?:static )?(?:final )?(?:void|{types})(?:\[\])* (\w+)\(([^)]*)\) \{{", lambda m: f"{m[1]}({names(m[2])}) {{", methods)
    code = "\n".join([*constants, f"class {name}{f' extends {base[1]}' if base else ''} {{", *fields, methods, "}"])
    code = re.sub(rf"new {types}((?:\[\w*\])+)(?!\s*\{{)", lambda m: f"new Array({re.match(r'.(\w+)', m[1])[1]})", code)
    code = re.sub(rf"new {types}(?:\[\])+\s*\{{([^{{}}]*)\}}", r"[\1]", code)
    code = re.sub(rf"\bfor \({types}(?:\[\])* (\w+) : ", r"for (const \1 of ", code)
    code = re.sub(rf"\bfor \({types} (\w+) =", r"for (let \1 =", code)
    code = re.sub(rf"(?m)^(\s*)(?:final )?{types}(?:\[\])* (\w+) = \{{([^{{}}]*)\}};", r"\1let \2 = [\3];", code)
    code = re.sub(rf"(?m)^(\s*)(?:final )?{types}(?:\[\])* (\w+)( =|;)", r"\1let \2\3", code)
    code = re.sub(r"\b(\d+(?:\.\d+)?(?:E-?\d+)?)[fFdD]\b", r"\1", code)
    code = re.sub(r"\(int\) ((?:\w+\.)*\w+)", r"Math.trunc(\1)", code)
    code = re.sub(r"\((?:float|double)\) ", "", code)
    return re.sub(r"\[(\w+) / (\d+)\]", r"[Math.trunc(\1 / \2)]", code)


def play(ctx, path: str, parts: list, clips: dict, numbers: dict | None = None) -> dict:
    """`clips`: { Bewegung: [Zustand je Bild] } – was ein Zustand nicht nennt, ist 0 (`act`: −1)."""
    node = shutil.which("node")
    if not node:
        raise RuntimeError("node fehlt (für setupAnim der Java-Modelle)")
    text = next((ctx.main.parent / "java").glob(f"**/{path}.java")).read_text(encoding="utf-8")
    kind = path.split("/")[-1]
    data = json.dumps({"parts": [{"name": p["name"], "at": p["at"], "rot": p["rot"]} for p in parts], "clips": clips})
    code = f"""{STAGE}
{translate(text, numbers or {})}
const DATA = {data};
current = new Map(); for (const def of DATA.parts) current.set(def.name, new ModelPart(def, current));
const model = new {kind}(current.get("root")), out = {{}};
for (const [clip, states] of Object.entries(DATA.clips)) {{
  const series = out[clip] = {{}};
  for (const state of states) {{
    model.setupAnim(new Proxy({{ act: -1, ...state }}, {{ get: (o, k) => (k in o ? o[k] : 0) }}));
    for (const [name, part] of current) {{
      const [x, y, z] = part.def.at, [xRot, yRot, zRot] = part.def.rot, rest = {{ x, y, z, xRot, yRot, zRot }};
      for (const [short, long] of CHANNELS) {{
        const value = Number(part[long]) - (rest[long] ?? 0);
        if (!Number.isFinite(value)) throw new Error(`${{clip}}: ${{name}}.${{long}} = ${{part[long]}}`);
        ((series[name] ??= {{}})[short] ??= []).push(value);
      }}
    }}
  }}
  for (const channels of Object.values(series)) for (const [short] of CHANNELS) {{ const still = /^(s|v)/.test(short) ? 1 : 0; if (channels[short].every(v => Math.abs(v - still) < 1e-6)) delete channels[short]; }}
}}
console.log(JSON.stringify(out));"""
    done = subprocess.run([node, "--input-type=module", "-"], input=code, capture_output=True, text=True, timeout=60)
    if done.returncode:
        raise RuntimeError(f"{kind}: {done.stderr[:1500]}")
    return json.loads(done.stdout)
