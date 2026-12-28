"""Prüft Klänge, Stimmen, Musik, Umgebung, Teilchen, Nebel und Himmel eines gebauten Pakets, ohne dass ein Spiel läuft: pruefe_klaenge.py ZIEL [--ton] [--still]

Der Server nimmt jede Klang-, Teilchen- und Nebelkennung ohne Murren an, und das Spiel schweigt oder zeigt nichts, wenn es sie nicht gibt. Darum prüft dieses
Werkzeug selbst:
1. Klänge: jede Kennung, die Verzeichnis, Stimmen, Tabellen oder Scripts nennen, gibt es (Scripts mit Namen aus Java, wie core/sounds.js sie übersetzt); jede
   Tondatei liegt da und wird gebraucht; nichts doppelt; Größe
2. Teilchen: gegen Mojangs Schema, jede Formel wird wirklich gerechnet, jedes Bild liegt da
3. Nebel und Himmel: gegen Mojangs Schema, jede genannte Nebelkennung gibt es
4. mit --ton (braucht KAW_JAVA, dauert Minuten): jede umgerechnete Tondatei gegen ihr Original – Länge, Pegel nach dem Ohr, Spitzen, Nahtstelle der Schleifen
5. mit --still: welche eigenen Klänge noch niemand spielt (dort hört man in Java etwas und hier nichts)
Mojangs „bedrock-samples“ (BEDROCK_SAMPLES) werden nur gelesen: Verzeichnis der Klänge von Minecraft, Nebel, Schemata."""
import argparse
import json
import os
import re
import sys
from collections import Counter
from pathlib import Path

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
import check  # noqa: E402
import klangnamen  # noqa: E402
from klangnamen import exported, loose  # noqa: E402
from teilchen import cloud  # noqa: E402

SAMPLES = check.SAMPLES
MOD = "kingdomsatwar"
faults, hints = [], []


# ---------------------------------------------------------------------------------------------------------------------------------------------- Klänge


def check_sounds(bp, rp, with_files):
    file = rp / "sounds/sound_definitions.json"
    if not file.is_file():
        faults.append("sounds/sound_definitions.json fehlt")
        return set()
    own = json.loads(file.read_text(encoding="utf-8"))["sound_definitions"]
    theirs = set(loose(SAMPLES / "resource_pack/sounds/sound_definitions.json")["sound_definitions"]) if SAMPLES.exists() else set()
    vanilla_files = set()
    if SAMPLES.exists():
        for d in loose(SAMPLES / "resource_pack/sounds/sound_definitions.json")["sound_definitions"].values():
            vanilla_files |= {(s if isinstance(s, str) else s["name"]) for s in d.get("sounds", [])}
    known = set(own) | theirs
    for name in set(own) & theirs:
        faults.append(f"Klang {name}: überschreibt einen Klang von Minecraft")
    used_files = Counter()
    for name, d in own.items():
        if not d.get("sounds"):
            faults.append(f"Klang {name}: leer")
        if d.get("category") not in ("ambient", "block", "hostile", "music", "neutral", "player", "record", "ui", "weather", "bottle"):
            faults.append(f"Klang {name}: Kategorie {d.get('category')}")
        paths = [s if isinstance(s, str) else s["name"] for s in d.get("sounds", [])]
        for (path, _), n in Counter((path, isinstance(s, dict) and s.get("pitch")) for path, s in zip(paths, d.get("sounds", []))).items():
            if n > 1:                                                               # (dieselbe Datei in anderer Tonhöhe ist eine eigene Spielart: blows.py)
                faults.append(f"Klang {name}: {path} doppelt")
        for path in paths:
            if path.startswith("sounds/kaw/"):
                used_files[path] += 1
                if with_files and not (rp / f"{path}.ogg").is_file():
                    faults.append(f"Klang {name}: Datei {path}.ogg fehlt")
            elif vanilla_files and path not in vanilla_files:
                faults.append(f"Klang {name}: {path} gibt es in Minecraft nicht")
        if d.get("max_distance", 16) < d.get("min_distance", 0):
            faults.append(f"Klang {name}: max_distance < min_distance")
    if with_files:
        for f in (rp / "sounds").rglob("*.ogg"):
            if f.relative_to(rp).with_suffix("").as_posix() not in used_files:
                faults.append(f"Tondatei ohne Verwendung: {f.relative_to(rp)}")
    # Wesen ohne Stimme und Blöcke ohne Klang (ob es die genannten Klänge gibt, prüft klangnamen.py)
    voices, blocks = rp / "sounds.json", rp / "blocks.json"
    data = json.loads(voices.read_text(encoding="utf-8")).get("entity_sounds", {}).get("entities", {}) if voices.is_file() else {}
    ids = {json.loads(f.read_text(encoding="utf-8"))["minecraft:entity"]["description"]["identifier"] for f in (bp / "entities").rglob("*.json")} if (bp / "entities").is_dir() else set()
    if data and ids:
        hints.extend(f"sounds.json: Stimme für {entity}, das es im Paket nicht gibt" for entity in data if entity.startswith(MOD) and entity not in ids)
        hints.extend(f"Wesen ohne Stimme: {entity}" for entity in sorted(ids - set(data)))
    if blocks.is_file():
        hints.extend(f"blocks.json: Block ohne Klang: {name}" for name, d in json.loads(blocks.read_text(encoding="utf-8")).items() if isinstance(d, dict) and not d.get("sound"))
    table = bp / "scripts/data/sounds.js"
    if table.is_file():
        for java, bedrock in (exported(table, "VANILLA") or {}).items():
            if bedrock and bedrock not in known:
                faults.append(f"data/sounds.js: {java} -> {bedrock} gibt es nicht")
        listed = {f"kaw.{head}.{word}" for head, text in (exported(table, "OWN") or {}).items() for word in text.split()[::2]}
        # (Hiebe und Rufe spielt das Spiel selbst: blows.py, voices.py)
        for name in listed ^ {name for name in own if not re.match(r"kaw\.item\.(heavy|wide|quick)\.", name) and not (name.endswith(".ruf") and name[:-4] in own)}:
            faults.append(f"data/sounds.js und Verzeichnis nennen nicht dasselbe: {name}")
    return known


# -------------------------------------------------------------------------------------------------------------------------------------------- Teilchen


def against(area, limit, title, value, where):
    file = check.newest(area, title, check.version(limit))
    if file is None:
        hints.append(f"kein Schema für {title}")
        return
    for e in check.fits(value, check.schema(file), file, title):
        faults.append(f"{where}: {e}")


def check_particles(bp, rp):
    vanilla_images = set()
    if SAMPLES.exists():
        for f in (SAMPLES / "resource_pack/particles").glob("*.json"):
            vanilla_images |= set(re.findall(r'"texture"\s*:\s*"([^"]+)"', f.read_text(encoding="utf-8-sig")))
    ids = set()
    for f in sorted((rp / "particles").rglob("*.json")) if (rp / "particles").is_dir() else ():
        where = f.relative_to(rp).as_posix()
        data = json.loads(f.read_text(encoding="utf-8"))
        effect = data["particle_effect"]
        name = effect["description"]["identifier"]
        if name in ids:
            faults.append(f"{where}: {name} doppelt")
        ids.add(name)
        if not name.startswith(f"{MOD}:"):
            faults.append(f"{where}: {name} gehört nicht uns")
        if SAMPLES.exists():
            against("client/particles", "1.26.70", "Particle Effect Data", effect, where)
        check.formulas(where, effect)
        image = effect["description"]["basic_render_parameters"]["texture"]
        if image.startswith("textures/kaw/"):
            if not (rp / f"{image}.png").is_file():
                faults.append(f"{where}: Bild {image} fehlt")
        elif vanilla_images and image not in vanilla_images and not any((SAMPLES / f"resource_pack/{image}{kind}").is_file() for kind in (".png", ".tga")):
            faults.append(f"{where}: {image} gibt es bei Minecraft nicht")              # (Bilder von Gegenständen gehen auch: „slime“ und „cobweb“ nehmen selbst welche)
        if where.startswith("particles/kaw/"):
            try:
                cloud(data, {"count": 5, "spread": 0.3, "speed": 0.05, "motion": (0.01, 0.02, 0), "color": (1, 0.5, 0.2), "life": 1}, (0.1, 0.6))
            except Exception as e:                                                  # noqa: BLE001 – jeder Fehler ist hier ein Befund
                faults.append(f"{where}: Formel rechnet nicht: {e!r}")
    table = bp / "scripts/data/particles.js"
    if table.is_file():
        for java, bedrock in exported(table, "PARTICLES").items():
            if f"{MOD}:{bedrock}" not in ids:
                faults.append(f"data/particles.js: {java} -> {bedrock} gibt es nicht")
    return ids


# --------------------------------------------------------------------------------------------------------------------------------------- Nebel und Himmel


def check_fogs(bp, rp):
    ids = set()
    if SAMPLES.exists():
        for f in (SAMPLES / "resource_pack/fogs").glob("*.json"):
            ids |= {loose(f)["minecraft:fog_settings"]["description"]["identifier"]}
    for f in sorted((rp / "fogs").rglob("*.json")) if (rp / "fogs").is_dir() else ():
        where = f.relative_to(rp).as_posix()
        settings = json.loads(f.read_text(encoding="utf-8"))["minecraft:fog_settings"]
        name = settings["description"]["identifier"]
        if name in ids:
            faults.append(f"{where}: {name} doppelt")
        ids.add(name)
        for medium, d in settings.get("distance", {}).items():
            if not {"fog_start", "fog_end", "fog_color", "render_distance_type"} <= set(d):
                faults.append(f"{where}: {medium} unvollständig")
            elif d["fog_start"] >= d["fog_end"]:
                faults.append(f"{where}: {medium} beginnt nach dem Ende")
            elif not re.fullmatch(r"#[0-9A-Fa-f]{6}", d["fog_color"]):
                faults.append(f"{where}: Farbe {d['fog_color']}")
            elif d["render_distance_type"] not in ("fixed", "render"):
                faults.append(f"{where}: {d['render_distance_type']}")
    for f in sorted((rp / "biomes").rglob("*.json")) if (rp / "biomes").is_dir() else ():
        where = f.relative_to(rp).as_posix()
        data = json.loads(f.read_text(encoding="utf-8"))
        if SAMPLES.exists():
            for name, value in data["minecraft:client_biome"]["components"].items():
                file = check.newest("client/biome", name.replace(":", "_"), check.version(data["format_version"]))
                if file is None:
                    faults.append(f"{where}: {name} kennt das Schema nicht")
                    continue
                for e in check.fits(value, check.schema(file), file, name):
                    faults.append(f"{where}: {e}")
        fog = data["minecraft:client_biome"]["components"].get("minecraft:fog_appearance", {}).get("fog_identifier")
        if fog and fog not in ids:
            faults.append(f"{where}: Nebel {fog} gibt es nicht")
    for f in sorted((bp / "scripts").rglob("*.js")):
        for name in re.findall(r'"(kingdomsatwar:fog_[a-z_0-9]+)"', f.read_text(encoding="utf-8")):
            if name not in ids:
                faults.append(f"{f.relative_to(bp)}: Nebel {name} gibt es nicht")
    return ids


# ------------------------------------------------------------------------------------------------------------------------------------------------ Ton


def heard(samples, rate):
    """Pegel nach dem Ohr (Dezibel, A-bewertet) und der Anteil unter 9 kHz davon."""
    import numpy as np
    power = (np.abs(np.fft.rfft(samples, axis=0)) ** 2).mean(axis=1)
    f = np.fft.rfftfreq(len(samples), 1 / rate)
    ear = (12194 ** 2 * f ** 4 / ((f ** 2 + 20.6 ** 2) * np.sqrt((f ** 2 + 107.7 ** 2) * (f ** 2 + 737.9 ** 2)) * (f ** 2 + 12194 ** 2))) ** 2
    power = power * ear / len(samples) ** 2
    return 10 * np.log10(power.sum() + 1e-20), 10 * np.log10(power[f < 9000].sum() + 1e-20)


def compare(job):
    import numpy as np
    from kaw import audio
    path, new, old = job
    a, b = old.read_bytes(), new.read_bytes()
    ra, rb = audio.native_rate(a), audio.native_rate(b)
    kind = audio.settings(path)["kind"]
    channels = 1 if kind == "sound" else 2
    x, y = audio.samples_of(a, ra, channels), audio.samples_of(b, rb, channels)
    seconds = len(x) / ra, len(y) / rb
    scale = ra / len(x) * len(y) / rb                                     # am gekürzten Ende fehlt nur Stille: die Energie je Sekunde angleichen
    (_, low_x), (_, low_y) = heard(x, ra), heard(y, rb)
    seam = 0.0
    if kind == "loop":
        steps = np.abs(np.diff(y, axis=0)).max(axis=1)
        seam = float(np.abs(y[0] - y[-1]).max() / max(np.percentile(steps, 99.9), 1e-6))
    return path, kind, seconds, low_y - low_x + 10 * np.log10(scale), float(np.abs(x).max()), float(np.abs(y).max()), seam


def check_audio(rp, source):
    import multiprocessing
    root, sounds = rp / "sounds/kaw", Path(source) / f"src/main/resources/assets/{MOD}/sounds"
    jobs = [(f.relative_to(root).with_suffix("").as_posix(), f, sounds / f.relative_to(root)) for f in sorted(root.rglob("*.ogg"))]
    with multiprocessing.get_context("fork").Pool(int(os.environ.get("KAW_WORKERS", "2"))) as pool:
        rows = pool.map(compare, jobs, 16)
    for path, kind, (old, new), level, peak_old, peak_new, seam in rows:
        if kind != "sound" and abs(old - new) > 0.001 or new > old + 0.05 or new < old * 0.25:
            faults.append(f"Ton {path}: {old:.3f} s -> {new:.3f} s")
        if abs(level) > (2 if kind == "sound" else 1):
            faults.append(f"Ton {path}: Pegel {level:+.1f} dB")
        if peak_new > 1.005 or peak_new < peak_old * 0.5:
            faults.append(f"Ton {path}: Spitze {peak_old:.2f} -> {peak_new:.2f}")
        if seam > 2.5:
            faults.append(f"Ton {path}: Sprung an der Nahtstelle ({seam:.1f}-mal so groß wie sonst)")
    levels = sorted(r[3] for r in rows)
    print(f"Ton: {len(rows)} Dateien verglichen, {sum(r[2][0] for r in rows):.0f} s -> {sum(r[2][1] for r in rows):.0f} s; Pegel unter 9 kHz im Mittel "
          f"{sum(levels) / len(levels):+.2f} dB, zwischen {levels[0]:+.2f} und {levels[-1]:+.2f}; lauteste Spitze {max(r[5] for r in rows):.2f}")


def main():
    a = argparse.ArgumentParser()
    a.add_argument("ziel")
    a.add_argument("--ton", action="store_true", help="Tondateien mit den Originalen vergleichen")
    a.add_argument("--quelle", default=os.environ.get("KAW_JAVA", ""))
    a.add_argument("--still", action="store_true", help="eigene Klänge nennen, die noch niemand spielt")
    a = a.parse_args()
    out = Path(a.ziel)
    bp, rp = out / "bp", out / "rp"
    files = list((rp / "sounds").rglob("*.ogg"))
    known = check_sounds(bp, rp, bool(files))
    particles = check_particles(bp, rp)
    faults.extend(klangnamen.faults(bp, rp))
    fogs = check_fogs(bp, rp)
    if a.ton:
        check_audio(rp, a.quelle)
    faults.extend(check.problems)
    size = sum(f.stat().st_size for f in files) / 1e6
    if size > 45:
        faults.append(f"Klänge zusammen {size:.1f} MB (höchstens 45)")
    print(f"{len(known)} Klangkennungen, {len(files)} Tondateien ({size:.1f} MB), {len(particles)} Teilchen, {len(fogs)} Nebel")
    print(f"{len(faults)} Fehler, {len(hints)} Hinweise")
    for text, n in Counter(faults).most_common(60):
        print(f"  {text}" + (f" ({n} ×)" if n > 1 else ""))
    for text in list(dict.fromkeys(hints))[:40]:
        print(f"      Hinweis: {text}")
    if a.still:
        groups = {}
        for name in klangnamen.silent(bp, rp):
            head, _, rest = name.partition(".")
            who, _, what = rest.partition(".")
            groups.setdefault(f"{head}.{who}", []).append(what or "(selbst)")
        print(f"Noch von niemandem gespielt: {sum(map(len, groups.values()))}")
        for who in sorted(groups):
            print(f"  {who}: {', '.join(groups[who])}")
    sys.exit(1 if faults else 0)


if __name__ == "__main__":
    main()
