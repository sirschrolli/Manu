"""Alle Wesen: Aussehen (entity_looks) und Verhalten (entity_minds)."""
import ast
import copy
import hashlib
import json
import multiprocessing
import os
import pickle
import re
import shutil
import subprocess
import tempfile
import time
from collections import Counter
from pathlib import Path

from . import entity_minds
from .common import BEDROCK, MOD, ROOT
from .entity_looks import Look, Pictures
from .entity_meshes import MeshLook
from .entity_table import entry

VANILLA = json.loads((Path(__file__).parent / "vanilla_ids.json").read_text(encoding="utf-8"))
#: Geschosse, die der Gegenstands-Umwandler anlegt, und Dinge, die in Bedrock Scripts und Partikel übernehmen
ELSEWHERE = {"thrown_weapon", "crafted_arrow", "ice_chunk", "gladiator_net", "storm_trident", "star_arrow", "star_web_shot"}
#: Zeichen am Boden, Lichter, Filmbilder: in Bedrock Partikel
EFFECTS = {"missing_zone", "scanline", "afterimage", "sky_bolt", "spell_fx", "seal_break", "intro_vision", "festival", "ore_glow", "starfall", "meteorite", "seat"}


class Drawn:
    """Was das Verhalten vom Aussehen wissen muss."""

    def __init__(self, look_keys, poses):
        self.look_keys, self.poses = look_keys, poses


def draw(ctx, pictures, name):
    """Zeichnet ein Wesen (läuft in einem eigenen Prozess) und gibt nur das Nötige zurück."""
    before = len(ctx.warnings), set(ctx.item_textures)
    identifier = VANILLA.get(name, f"kingdomsatwar:{name}")
    look = Look(ctx, pictures, name, identifier, entry(name))
    ok = look.build()
    if not ok:                 # Geschosse und Lichter ohne Gliedermodell
        look = MeshLook(ctx, pictures, name, identifier)
        ok = look.build()
    if ok:
        look.write()
    return {"name": name, "ok": ok, "looks": look.look_keys, "poses": look.poses, "clips": look.gestures, "warnings": ctx.warnings[before[0]:] + [f"{name}: {w}" for w in look.warnings],
            "items": {k: v for k, v in ctx.item_textures.items() if k not in before[1]}}


# ---------------------------------------------------------------------------------------------- Vorrat an fertig Gezeichnetem


def _sources() -> dict:
    """Diese Umwandler und alle, die sie beim Zeichnen benutzen: Name -> Text."""
    here, seen, todo = Path(__file__).parent, {}, ["entities", "common", "entity_looks", "entity_meshes", "entity_table"]
    while todo:
        name = todo.pop()
        file = here / f"{name}.py"
        if name in seen or not file.exists():
            continue
        seen[name] = file.read_text(encoding="utf-8")
        if name in ("entities", "common"):                       # (deren übrige Helfer haben mit dem Zeichnen nichts zu tun)
            continue
        for node in ast.walk(ast.parse(seen[name])):
            if isinstance(node, ast.ImportFrom) and node.level == 1:
                todo += [node.module.split(".")[0]] if node.module else [a.name for a in node.names]
    return seen


def _shelf(ctx):
    """Alle Wesen zu zeichnen ist der längste Schritt eines Baus. Was schon einmal gezeichnet wurde, liegt darum bereit – in einem Ordner, dessen Name alles
    enthält, wovon das Bild abhängt: diese Umwandler, die aufgezeichneten Modelle, die Bilder. None: ohne Vorrat zeichnen (Auslieferung, kein Git)."""
    if os.environ.get("KAW_OHNE_VORRAT"):
        return None
    mark = hashlib.sha1()
    for name, text in sorted(_sources().items()):
        mark.update(f"{name}\n{text}".encode())
    for archive in ("bilder", "modelle"):
        mark.update((BEDROCK / f"export/{archive}.tar.xz").read_bytes())
    mark.update(str(ctx.bases[2]).encode())
    pictures = f"src/main/resources/assets/{MOD}/textures"
    git = lambda *call: subprocess.run(["git", "-c", "core.quotepath=off", *call], cwd=ROOT, capture_output=True, check=True).stdout  # noqa: E731
    try:
        mark.update(git("rev-parse", f"HEAD:{pictures}"))
        changed = git("status", "--porcelain", "-uall", "--", pictures)
        for line in changed.decode().splitlines():
            file = ROOT / line[3:].split(" -> ")[-1].strip('"')
            mark.update(line.encode() + (file.read_bytes() if file.is_file() else b""))
    except (OSError, subprocess.CalledProcessError):
        return None
    store = Path(os.environ.get("KAW_CACHE") or Path(tempfile.gettempdir()) / "kaw_cache")
    shelf = store / f"wesen_{mark.hexdigest()[:12]}"
    shelf.mkdir(parents=True, exist_ok=True)
    os.utime(shelf)
    for old in sorted(store.glob("wesen_*"), key=lambda f: -f.stat().st_mtime)[5:]:
        if time.time() - old.stat().st_mtime > 3600:
            shutil.rmtree(old, ignore_errors=True)
    return shelf


def _aside(ctx, name, stage):
    """Zeichnet ein Wesen in einen eigenen Ordner statt ins Paket."""
    shutil.rmtree(stage, ignore_errors=True)
    own = copy.copy(ctx)
    own.out, own.bp, own.rp = stage, stage / "bp", stage / "rp"
    own.from_base, own._author, own.amended, own.warnings, own.item_textures = set(), {}, Counter(), [], {}
    own.bp.mkdir(parents=True)
    own.rp.mkdir()
    (stage / "ergebnis").write_bytes(pickle.dumps(draw(own, Pictures(own), name)))


_worker = {}


def _start(ctx, shelf):
    _worker["ctx"], _worker["pictures"], _worker["shelf"] = ctx, Pictures(ctx), shelf


def _draw(name):
    ctx, shelf = _worker["ctx"], _worker["shelf"]
    if shelf is None:
        return draw(ctx, _worker["pictures"], name)
    place = shelf / name
    if not (place / "ergebnis").is_file():
        stage = shelf / f".{name}-{os.getpid()}"
        _aside(ctx, name, stage)
        try:
            stage.rename(place)
        except OSError:                                          # ein anderer Bau war schneller
            shutil.rmtree(stage, ignore_errors=True)
    for pack, target in (("bp", ctx.bp), ("rp", ctx.rp)):
        for file in (place / pack).rglob("*"):
            if file.is_file():
                goal = target / file.relative_to(place / pack)
                goal.parent.mkdir(parents=True, exist_ok=True)
                goal.unlink(missing_ok=True)
                shutil.copyfile(file, goal)
    return pickle.loads((place / "ergebnis").read_bytes())


def known(ctx):
    """Gestalten, Gesten und Haltungen, die schon im Grundpaket stehen."""
    file = ctx.bp / "scripts/data/looks.js"
    text = file.read_text(encoding="utf-8") if file.exists() else ""
    return [json.loads(m.group(1)) if (m := re.search(rf"^export const {name} = (.*);$", text, re.M)) else {} for name in ("LOOKS", "CLIPS", "POSES")]


def run(ctx):
    #: KAW_WESEN=fox,mimic baut nur diese neu (über einem Grundpaket, zum schnellen Ausprobieren)
    only = set(filter(None, os.environ.get("KAW_WESEN", "").split(",")))
    names = [n for n in ctx.drawings if n not in ELSEWHERE and n not in EFFECTS and (not only or n in only)]
    ctx.models            # einmal auspacken, bevor sich die Arbeit teilt
    shelf = _shelf(ctx)
    ready = sum((shelf / n / "ergebnis").is_file() for n in names) if shelf else 0
    workers = int(os.environ.get("KAW_WORKERS", "2"))
    if workers > 1 and ready < len(names):
        with multiprocessing.get_context("fork").Pool(workers, _start, (ctx, shelf), maxtasksperchild=60) as pool:
            results = list(pool.imap(_draw, names, 4))
    else:
        _start(ctx, shelf)
        results = [_draw(n) for n in names]
    # Geschrieben haben Kindprozesse und der Vorrat: Was nicht mehr mit dem Grundpaket verknüpft ist, ist neu – sonst ließen Schweißen und Staffeln es liegen
    ctx.from_base -= {f for f in ctx.from_base if f.is_file() and f.stat().st_nlink < 2}
    looks, clips, poses = known(ctx) if only else ({}, {}, {})
    done, without = 0, []
    drawn = {}
    for r in results:
        name = r["name"]
        ctx.warnings += r["warnings"]
        ctx.item_textures.update(r["items"])
        if not r["ok"]:
            without.append(name)
            continue
        drawn[name] = Drawn(r["looks"], r["poses"])
        done += 1
        if name not in VANILLA or name in entity_minds.OWN_MIND:
            if len(r["looks"]) > 1:
                looks[name] = r["looks"]
            if r["poses"]:
                poses[name] = r["poses"]
        if r["clips"]:
            clips[name] = r["clips"]
    ctx.write("bp", "scripts/data/looks.js", "// Erzeugt von tools/kaw/entities.py: Gestalten (Nummer = Eigenschaft kingdomsatwar:look), Haltungen (Bit in kingdomsatwar:poses)\n"
              "// und Gesten (Dauer in Ticks) der Wesen.\n"
              f"export const LOOKS = {json.dumps(looks, separators=(',', ':'))};\nexport const POSES = {json.dumps(poses, separators=(',', ':'))};\n"
              f"export const CLIPS = {json.dumps(clips, separators=(',', ':'))};\n")
    if without:
        ctx.warn("ohne aufgezeichnetes Modell: " + ", ".join(without))
    entity_minds.run(ctx, VANILLA, drawn, ELSEWHERE | EFFECTS | ({n.split(":")[1] for n in ctx.entities} - only if only else set()))
    kinds = sorted(json.loads(f.read_text(encoding="utf-8"))["minecraft:entity"]["description"]["identifier"] for f in (ctx.bp / "entities").glob("*.json"))
    ctx.write("bp", "scripts/data/kinds.js", f"// Erzeugt: Kennungen aller Wesen, deren Verhalten im Paket steht.\nexport const KINDS = {json.dumps(kinds, separators=(',', ':'))};\n")
    ctx.report(f"{done} Wesen gezeichnet ({ready} lagen bereit), {len(without)} ohne Modell")
