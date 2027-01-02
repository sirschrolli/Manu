"""Was alle Umwandler brauchen: Quellen, Ziel, Bilder, Texte, Schreiben von JSON."""
import bisect
import hashlib
import io
import json
import os
import re
import shutil
import tarfile
import tempfile
import zipfile
from collections import Counter
from collections.abc import Mapping
from functools import cached_property, lru_cache
from pathlib import Path

from PIL import Image

from . import funkeln

BEDROCK = Path(__file__).resolve().parents[2]
#: Wo die Java-Mod liegt (gewöhnlich im selben Repository; KAW_JAVA zeigt auf ein anderes, wenn hier nur der Ordner bedrock ausgecheckt ist)
ROOT = Path(os.environ.get("KAW_JAVA") or BEDROCK.parent)
MOD = "kingdomsatwar"
ENGINE = [1, 26, 70]



@lru_cache(maxsize=None)
def vanilla_keys() -> frozenset:
    """Die Textschlüssel des Spiels selbst (aus Mojangs „bedrock-samples“, nur zum Nachsehen); ohne sie: leer."""
    file = Path(os.environ.get("BEDROCK_SAMPLES", "/home/claude/mojang/bedrock-samples")) / "resource_pack/texts/en_US.lang"
    if not file.exists():
        return frozenset()
    return frozenset(line.split("=", 1)[0].strip() for line in file.read_text(encoding="utf-8-sig").splitlines() if "=" in line and not line.startswith("#"))


class Unpacked(Mapping):
    """Ein Archiv voller JSON-Dateien, die erst beim Zugriff gelesen werden (alle auf einmal bräuchten mehrere Gigabyte). Ausgepackt liegt es
    in einem Zwischenspeicher neben anderen Bauten; der Name des Ordners hängt am Inhalt des Archivs."""

    def __init__(self, archive: Path):
        mark = hashlib.sha256(archive.read_bytes()).hexdigest()[:12]
        self.folder = Path(os.environ.get("KAW_CACHE") or Path(tempfile.gettempdir()) / "kaw_cache") / f"{archive.name.split('.')[0]}_{mark}"
        if not self.folder.is_dir():
            part = self.folder.with_name(self.folder.name + f"_{os.getpid()}")
            part.mkdir(parents=True)
            with tarfile.open(archive) as tar:
                for m in tar:
                    if m.isfile() and m.name.endswith(".json") and not Path(m.name).name.startswith("_"):
                        (part / Path(m.name).name).write_bytes(tar.extractfile(m).read())
            try:
                part.rename(self.folder)
            except OSError:          # ein anderer Bau war schneller
                shutil.rmtree(part)
        self.names = sorted(f.stem for f in self.folder.glob("*.json"))

    def __getitem__(self, name):
        file = self.folder / f"{name}.json"
        if not file.is_file():
            raise KeyError(name)
        return json.loads(file.read_text(encoding="utf-8"))

    def __contains__(self, name):
        return (self.folder / f"{name}.json").is_file()

    def __iter__(self):
        return iter(self.names)

    def __len__(self):
        return len(self.names)


def short(name: str, room: int) -> str:
    """Kürzt einen Dateinamen auf `room` Zeichen: Pfade über 80 Zeichen lädt eine Konsole womöglich nicht (check.py achtet darauf)."""
    return name if len(name) <= room else name[:room - 7] + "_" + hashlib.md5(name.encode()).hexdigest()[:6]


def merge_screen(into: dict, part: dict) -> None:
    """Mischt ein Stück Oberfläche hinein: Gruppen werden zusammengelegt, Listen (modifications, bindings, controls) aneinandergehängt."""
    for key, value in part.items():
        if isinstance(value, dict) and isinstance(into.get(key), dict):
            merge_screen(into[key], value)
        elif isinstance(value, list) and isinstance(into.get(key), list):
            into[key] = into[key] + value
        else:
            into[key] = value


#: Themen, die in der Probefassung zum Anschauen mitlaufen (build.py --schau): was man in der Hand hält, trägt, reitet und auf dem Bildschirm sieht
SHOWN = ("blocks", "companions", "gear", "hero", "items", "magic")


def _loosen(path, mode: str = "w") -> None:
    """Hängt eine Datei noch am Grundpaket (harter Verweis), wird sie vor dem Überschreiben davon gelöst."""
    try:
        if ("w" in mode or "x" in mode) and os.stat(path).st_nlink > 1:
            os.unlink(path)
    except (OSError, TypeError, ValueError):
        pass


def _keep_base_clean() -> None:
    """Auf einem Grundpaket schreibt kein Schritt durch einen harten Verweis hindurch, auch wenn er seine Bilder und Bauteile selbst speichert (Image.save, Path.write_bytes).
    Sonst änderte er das Grundpaket für alle mit: Am 25.12. waren so binnen zwanzig Minuten 1559 Dateien überschrieben, und Modell und Bild passten nicht mehr zusammen."""
    from PIL import Image
    if hasattr(Image.Image.save, "loosens"):
        return
    save, opened = Image.Image.save, Path.open

    def careful_save(self, target, *args, **more):
        _loosen(target)
        return save(self, target, *args, **more)

    def careful_open(self, mode="r", *args, **more):
        _loosen(self, mode)
        return opened(self, mode, *args, **more)

    careful_save.loosens = True
    Image.Image.save, Path.open = careful_save, careful_open


class Context:
    def __init__(self, out: Path, sound=True, tests=False, show=False):
        self.out, self.bp, self.rp = out, out / "bp", out / "rp"
        self.with_sound, self.tests, self.show = sound, tests, show
        self.bp.mkdir(parents=True, exist_ok=True)
        self.rp.mkdir(parents=True, exist_ok=True)
        self.item_textures, self.terrain_textures, self.flipbooks = {}, {}, []
        self.blocks_json, self.sound_definitions, self.catalog = {}, {}, []
        self.lang = {"de_DE": {}, "en_US": {}}
        self.warnings, self._report = [], []
        self.from_base = set()
        # Welcher Schritt eine Datei schrieb, und wie oft ein späterer sie ergänzte: (erster, späterer) -> Anzahl
        self.step, self._author, self.amended = "", {}, Counter()

    # ---------------------------------------------------------------- Auf einem fertigen Paket weiterbauen
    def start_from(self, base: Path) -> None:
        """Übernimmt ein fertig gebautes Paket (harte Verweise, kostet weder Zeit noch Platz). Einzelne Schritte und alles von Hand Geschriebene
        kommen danach darüber – so prüft man Scripts in Sekunden, ohne jedes Mal alle Wesen neu zu zeichnen."""
        _keep_base_clean()
        for pack, target in (("bp", self.bp), ("rp", self.rp)):
            root = str(base / pack)
            for folder, folders, names in os.walk(root):               # (als Text statt mit Path: dreißigtausend Dateien in einer statt in zwanzig Sekunden)
                inside = os.path.relpath(folder, root)
                if inside == "scripts":
                    folders[:] = [f for f in folders if f not in ("tests", "schau")]
                there = str(target) if inside == "." else os.path.join(str(target), inside)
                if names:
                    os.makedirs(there, exist_ok=True)
                for name in names:
                    os.link(os.path.join(folder, name), os.path.join(there, name))
                    self.from_base.add(Path(there, name))
        load = lambda path: json.loads((self.rp / path).read_text(encoding="utf-8")) if (self.rp / path).exists() else {}
        self.item_textures.update(load("textures/item_texture.json").get("texture_data", {}))
        self.terrain_textures.update(load("textures/terrain_texture.json").get("texture_data", {}))
        self.flipbooks += load("textures/flipbook_textures.json") or []
        self.blocks_json.update({k: v for k, v in load("blocks.json").items() if k != "format_version"})
        self.sound_definitions.update(load("sounds/sound_definitions.json").get("sound_definitions", {}))
        catalog = self.bp / "item_catalog/crafting_item_catalog.json"
        if catalog.exists():
            self.catalog += json.loads(catalog.read_text(encoding="utf-8"))["minecraft:crafting_items_catalog"]["categories"]
        for code, texts in self.lang.items():
            file = self.rp / f"texts/{code}.lang"
            if file.exists():
                # (Die Texte für genau eins, für Maus und Controller leitet der Abschluss jedes Mal neu ab: tools/kaw/wording.py, devices.py)
                texts.update(line.split("=", 1) for line in file.read_text(encoding="utf-8").splitlines() if "=" in line and not line.split("=", 1)[0].endswith((".maus", ".pad", ".one")))

    def _make_room(self, file: Path) -> None:
        """Eine Datei aus dem Grundpaket darf ersetzt werden (erst lösen, dann schreiben – sonst änderte sich das Grundpaket mit)."""
        if file in self.from_base:
            file.unlink()
            self.from_base.discard(file)

    # ---------------------------------------------------------------- Quellen
    main = ROOT / "src/main/resources"
    generated = ROOT / "src/generated/resources"

    @cached_property
    def bases(self) -> tuple:
        """Alle Quellen im Format der Java-Mod, die letzte gewinnt: erst sie selbst, dann was es nur in Bedrock gibt (dazu.py)."""
        from . import dazu
        return self.main, self.generated, dazu.folder(lambda: self._java_values, self.main, self.generated)

    def source(self, path: str) -> Path | None:
        """Eine Datei der Java-Mod, etwa „assets/kingdomsatwar/textures/item/coin.png“ (erst unsere eigenen, dann von Hand, dann erzeugt)."""
        for base in (self.bases[2], self.main, self.generated):
            if (base / path).is_file():
                return base / path
        return None

    def data(self, kind: str) -> dict:
        """Alle JSON-Dateien eines Ordners unter data/kingdomsatwar, Schlüssel ohne Endung: data("recipe")["steel_sword"]."""
        found = {}
        for base in self.bases:
            folder = base / "data" / MOD / kind
            for file in sorted(folder.rglob("*.json")) if folder.is_dir() else ():
                found[file.relative_to(folder).with_suffix("").as_posix()] = json.loads(file.read_text(encoding="utf-8"))
        return found

    @cached_property
    def _java_values(self):
        with tarfile.open(BEDROCK / "export/werte.tar.xz") as tar:
            return {Path(m.name).stem: json.load(io.TextIOWrapper(tar.extractfile(m), "utf-8")) for m in tar if m.name.endswith(".json")}

    @cached_property
    def _values(self):
        """Die Werte der Java-Mod und, dahinter, die der Dinge, die es nur in Bedrock gibt."""
        values, more = dict(self._java_values), {k: json.loads((self.bases[2] / f"werte/{k}.json").read_text(encoding="utf-8")) for k in ("items", "blocks", "tabs")}
        values["items"], values["blocks"] = {**values["items"], **more["items"]}, {**values["blocks"], **more["blocks"]}
        tabs = [{**tab, "items": list(tab["items"])} for tab in values["tabs"]]
        for tab in tabs:
            last = {}
            for after, new in more["tabs"].get(tab["id"], ()):
                near = last.get(after, after)
                tab["items"].insert(tab["items"].index(near) + 1 if near in tab["items"] else len(tab["items"]), new)
                last[after] = new
        values["tabs"] = tabs
        return values

    @property
    def items(self) -> dict:
        """Alle Gegenstände der Java-Mod: class, name (Schlüssel des Namens), components, tooltip, block."""
        return self._values["items"]

    @property
    def blocks(self) -> dict:
        return self._values["blocks"]

    @property
    def entities(self) -> dict:
        return self._values["entities"]

    @property
    def tabs(self) -> list:
        return self._values["tabs"]

    @cached_property
    def models(self) -> Mapping:
        """Modelle und Bewegungen aller Wesen (Schlüssel ohne Namensraum); jeder Zugriff liest die Datei neu."""
        return Unpacked(BEDROCK / "export/modelle.tar.xz")

    @cached_property
    def drawings(self) -> Mapping:
        """Was das Spiel je Wesen und Gestalt zeichnet, dazu die Bewegungen der Angriffe (Schlüssel ohne Namensraum)."""
        return Unpacked(BEDROCK / "export/bilder.tar.xz")

    @cached_property
    def java_lang(self) -> dict:
        return {code: {k: v for base in self.bases if (base / f"assets/{MOD}/lang/{name}.json").is_file()
                       for k, v in json.loads((base / f"assets/{MOD}/lang/{name}.json").read_text(encoding="utf-8")).items()}
                for code, name in (("de_DE", "de_de"), ("en_US", "en_us"))}

    def name(self, key: str, code="de_DE") -> str | None:
        return self.java_lang[code].get(key)

    def sort_catalog(self) -> None:
        """Jeder Gegenstand steht nur einmal im Kreativ-Inventar: Wer einen Schritt über einem fertigen Paket neu baut, meldet seine Gruppen ein
        zweites Mal an – dann gilt die neue."""
        seen = set()
        for category in reversed(self.catalog):
            for group in reversed(category["groups"]):
                items = [i for i in group["items"] if (i if isinstance(i, str) else i.get("name") or str(i)) not in seen]
                seen |= {i if isinstance(i, str) else i.get("name") or str(i) for i in items}
                group["items"] = items
            category["groups"] = [g for g in category["groups"] if g["items"]]
        self.catalog = [c for c in self.catalog if c["groups"]]

    # ---------------------------------------------------------------- Ziel
    def write(self, pack: str, path: str, value) -> None:
        """Schreibt JSON (oder Text) nach bp/… oder rp/…. Ein späterer Schritt darf ergänzen, was ein früherer schrieb (er liest es, ändert es und
        schreibt es neu); schreibt derselbe Schritt eine Datei zweimal, ist das ein Fehler im Umwandler."""
        file = (self.bp if pack == "bp" else self.rp) / path
        self._make_room(file)
        if file.exists():
            first = self._author.get(file)
            if first == self.step:
                raise FileExistsError(f"{pack}/{path} wird zweimal geschrieben")
            self.amended[first, self.step] += 1
            file.unlink()
        self._author[file] = self.step
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(value if isinstance(value, str) else json.dumps(value, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")

    def rewrite(self, pack: str, path: str, value) -> None:
        """Wie `write`, aber auch der eigene Schritt darf seine Datei noch einmal schreiben."""
        file = (self.bp if pack == "bp" else self.rp) / path
        self._author.pop(file, None)
        self.write(pack, path, value)

    def _keep_shots_apart(self) -> None:
        """Geschosse, die im selben Tick am selben Ort starten (ein Fächer, eine Salve), treffen sonst einander und verschwinden, ehe jemand sie sieht:
        Ihr Trefferkasten liegt darum tief unter ihnen. Treffen können sie selbst wie zuvor (Probe tests/faecher.js)."""
        for file in sorted((self.bp / "entities").glob("*.json")):
            text = file.read_text(encoding="utf-8")
            if '"minecraft:projectile"' not in text or "minecraft:custom_hit_test" in text:
                continue
            data = json.loads(text)
            entity = data["minecraft:entity"]
            if entity["description"]["identifier"].startswith(MOD + ":") and "minecraft:projectile" in entity.get("components", {}):
                entity["components"]["minecraft:custom_hit_test"] = {"hitboxes": [{"pivot": [0, -80, 0], "width": 0.01, "height": 0.01}]}
                self.rewrite("bp", f"entities/{file.name}", data)

    def copy_texture(self, java: str, bedrock: str) -> str | None:
        """Kopiert ein Bild der Java-Mod („item/coin“) nach rp/textures/kaw/… und gibt den Pfad für Bedrock zurück (ohne Endung)."""
        source = self.source(f"assets/{MOD}/textures/{java}.png")
        if source is None:
            self.warn(f"Bild fehlt: {java}")
            return None
        path = f"textures/kaw/{bedrock}"
        target = self.rp / (path + ".png")
        self._make_room(target)
        if not target.exists():
            target.parent.mkdir(parents=True, exist_ok=True)
            stars = funkeln.opened(source) if bedrock.startswith("item/fish/") or bedrock.removeprefix("item/") in funkeln.SPARKLING else None
            if stars:
                stars.save(target, optimize=True)
            else:
                shutil.copyfile(source, target)
        return path

    def item_texture(self, key: str, path: str) -> str:
        self.item_textures["kaw." + key] = {"textures": path}
        return "kaw." + key

    def terrain_texture(self, key: str, path) -> str:
        self.terrain_textures["kaw." + key] = {"textures": path}
        return "kaw." + key

    def text(self, key: str, de: str, en: str) -> None:
        self.lang["de_DE"][key], self.lang["en_US"][key] = de, en

    def text_from(self, key: str, java_key: str) -> bool:
        """Übernimmt einen Text der Java-Mod unter einem neuen Schlüssel."""
        de, en = self.name(java_key), self.name(java_key, "en_US")
        if de is None or en is None:
            self.warn(f"Text fehlt: {java_key}")
            return False
        self.text(key, de, en)
        return True

    def warn(self, message: str) -> None:
        self.warnings.append(message)

    def report(self, message: str) -> None:
        self._report.append(message)

    def take_report(self) -> str:
        text, self._report = ", ".join(self._report), []
        return text

    # ---------------------------------------------------------------- Abschluss
    def finish(self) -> None:
        rp = self.rp
        if self.item_textures:
            self.write("rp", "textures/item_texture.json", {"resource_pack_name": MOD, "texture_name": "atlas.items", "texture_data": self.item_textures})
        if self.terrain_textures:
            self.write("rp", "textures/terrain_texture.json", {"resource_pack_name": MOD, "texture_name": "atlas.terrain", "padding": 8, "num_mip_levels": 4,
                                                               "texture_data": self.terrain_textures})
        if self.flipbooks:
            self.write("rp", "textures/flipbook_textures.json", self.flipbooks)
        if self.blocks_json:
            self.write("rp", "blocks.json", {"format_version": "1.26.50", **self.blocks_json})
        if self.sound_definitions:
            self.write("rp", "sounds/sound_definitions.json", {"format_version": "1.26.50", "sound_definitions": self.sound_definitions})
        if self.catalog:
            self.sort_catalog()
            self.write("bp", "item_catalog/crafting_item_catalog.json", {"format_version": "1.26.50", "minecraft:crafting_items_catalog": {"categories": self.catalog}})
        # von Hand Geschriebenes zuletzt; Sprachdateien werden ergänzt statt ersetzt
        patches = []
        screens = {}
        for pack, target in (("bp", self.bp), ("rp", rp)):
            base = BEDROCK / pack
            # Übernommene Texte zuerst: Ein von Hand geschriebener mit demselben Schlüssel gewinnt
            for file in sorted(base.rglob("*"), key=lambda f: (f.suffix != ".keys", f)):
                relative = file.relative_to(base)
                if not file.is_file() or relative.parts[:2] == ("scripts", "tests") and not self.tests or relative.parts[:2] == ("scripts", "schau") and not self.show:
                    continue
                if relative.parts == ("scripts", "themes.js"):      # die Liste schreibt der Bau selbst (unten)
                    continue
                if file.suffix == ".lang":          # „de_DE.lang“ oder je Thema „held.de_DE.lang“
                    for line in file.read_text(encoding="utf-8").splitlines():
                        if "=" in line and not line.startswith("#"):
                            key, value = line.split("=", 1)
                            self.lang[file.stem.split(".")[-1]][key.strip()] = value.replace("\\n", "\n")          # split_lines teilt sie auf
                    continue
                if file.suffix == ".keys":
                    self.borrow_texts(file)
                    continue
                if file.name.endswith(".patch.json"):
                    patches.append((target / relative.parent, file))
                    continue
                if file.name.endswith(".part.json"):       # „ui/hud_screen.held.part.json“: mehrere Themen bauen an derselben Oberfläche
                    screens.setdefault(relative.parent / (file.name.split(".")[0] + ".json"), []).append(json.loads(file.read_text(encoding="utf-8")))
                    continue
                height = self.picture_height(file, target / relative)
                self._make_room(target / relative)
                (target / relative).parent.mkdir(parents=True, exist_ok=True)
                shutil.copyfile(file, target / relative)
                if height:
                    with Image.open(file) as image:
                        full = Image.new("RGBA", (image.width, height))
                        full.paste(image.convert("RGBA"), (0, 0))
                    full.save(target / relative)
        for folder, file in patches:
            self.patch(folder, file)
        # Alles Aussehen steht: Formeln der Wesen vereinfachen, die der Client je Bild rechnet, leere Fläche von ihren Bildern schneiden, nichts ungesetzt lassen
        from . import layers, schichten, secure, sheets, slim, weld
        step, self.step = self.step, "schlank"
        slim.run(self)
        sheets.run(self)
        self.step = "sicher"
        secure.run(self)
        self.step = "schichten"
        schichten.run(self)
        self.step = "staffeln"
        layers.run(self)
        self.step = "schweißen"
        weld.run(self)
        self.step = step
        # Jeder Ordner mit index.js ist ein Thema und lädt sich von selbst
        themes = sorted(f.parent.name for f in (self.bp / "scripts").glob("*/index.js") if f.parent.name not in ("schau", "tests", "core", "data"))
        (self.bp / "scripts/themes.js").unlink(missing_ok=True)       # (im Repository liegt nur ein Hinweis)
        self.from_base.discard(self.bp / "scripts/themes.js")
        if self.show:                                  # die Probefassung zeigt nur, wie alles aussieht: keine Geschichte, kein Krieg, keine Gegner
            themes = [name for name in themes if name in SHOWN]
            self.stubs(themes)
        self.write("bp", "scripts/themes.js", "// Erzeugt: alle Themen (Ordner mit index.js).\n" + "".join(f'import "./{name}/index.js";\n' for name in themes))
        for path, parts in screens.items():
            screen = {}
            for part in parts:
                merge_screen(screen, part)
            self.write("rp", str(path), screen)
        own = sorted(f"ui/{f.name}" for f in (self.rp / "ui").glob("kaw_*.json"))
        if own:
            self.write("rp", "ui/_ui_defs.json", {"ui_defs": own})
        if self.show:
            main = self.bp / "scripts/main.js"
            text = main.read_text(encoding="utf-8") + 'import "./schau/index.js";\n' + ('import "./schau/probe.js";\n' if self.tests else "")
            main.unlink()
            main.write_text(text, encoding="utf-8")
        if self.tests:
            # Proben laden sich nach dem Spiel; das fertige Paket kennt sie nicht
            main = self.bp / "scripts/main.js"
            # Nur einzelne: --proben ambience,core oder KAW_PROBEN=ambience,core
            chosen = self.tests if isinstance(self.tests, str) and self.tests != "*" else os.environ.get("KAW_PROBEN", "")
            wanted = [n for n in chosen.split(",") if n]
            names = sorted(f.name for f in (BEDROCK / "bp/scripts/tests").glob("*.js") if not wanted or f.stem in wanted)
            # Lange Proben (tests/lang/, mehrere Minuten) laufen nur, wenn man sie nennt
            names += sorted(f"lang/{f.name}" for f in (BEDROCK / "bp/scripts/tests/lang").glob("*.js") if f.stem in wanted)
            # (wieder.js zuerst: Kommt ein Probenspieler zurück, muss er alles bei sich haben, ehe ihn sonst jemand begrüßt)
            text = 'import "./tests/lib/wieder.js";\n' + main.read_text(encoding="utf-8") + "".join(f'import "./tests/{n}";\n' for n in names)
            main.unlink()
            main.write_text(text, encoding="utf-8")
            # Braucht eine genannte Probe eine Beta-Schnittstelle (Zeile „// braucht: @minecraft/debug-utilities 1.0.0-beta“), kommt sie ins Manifest – nur in diesen Bau
            needs = {m[1]: m[2] for n in names for m in re.finditer(r"^// braucht: (\S+) (\S+)$", (BEDROCK / "bp/scripts/tests" / n).read_text(encoding="utf-8"), re.M)}
            if needs:
                file = self.bp / "manifest.json"
                manifest = json.loads(file.read_text(encoding="utf-8"))
                manifest["dependencies"] += [{"module_name": name, "version": version} for name, version in needs.items()]
                file.unlink()
                file.write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        self.borrow_used_texts()
        self.fill_gaps()
        self.split_lines()
        from . import devices, wording
        ones = wording.singles(self)
        self.write("bp", "scripts/data/wording.js", "// Erzeugt: Diese Texte gibt es eigens für genau eins („….one“, tools/kaw/wording.py), für die Maus („….maus“) und den Controller („….pad“, tools/kaw/devices.py).\n"
                   + "".join(f"export const {name} = new Set({json.dumps(keys, separators=(',', ':'))});\n" for name, keys in (("ONES", ones), ("DEVICES", devices.run(self)))))
        if self.tests:
            self.list_keys()
            self.list_names()
        # „%%“ kennt nur Java: Bedrock setzt Texte ein, ohne ein Zeichen daraus zu machen, und Chat, Anzeigen und unsere Fenster zeigten dann beide. Mojangs graue
        # Formulare dagegen verschluckten ein einzelnes „%“ – dort schaltet rp/ui/server_form.held.part.json das zweite Übersetzen ab.
        for texts in self.lang.values():
            texts.update({k: v.replace("%%", "%") for k, v in texts.items() if "%%" in v})
        wording.run(self)
        self.basic_letters()
        for code, texts in self.lang.items():
            missing = [k for k in self.lang["de_DE" if code == "en_US" else "en_US"] if k not in texts]
            if missing:
                self.warn(f"{code}: {len(missing)} Texte fehlen, etwa {missing[:3]}")
            self.write("rp", f"texts/{code}.lang", "".join(f"{k}={v}\n" for k, v in sorted(texts.items())).replace("\r", ""))
        self.write("rp", "texts/languages.json", ["en_US", "de_DE"])
        self._keep_shots_apart()
        # Verzeichnis aller Bilder: So muss das Spiel sie beim Laden nicht durch alle Pakete suchen
        self.rewrite("rp", "textures/textures_list.json", sorted({str(f.relative_to(rp).with_suffix("")) for f in (rp / "textures").rglob("*") if f.suffix in (".png", ".tga")}))
        (self.out / "hinweise.txt").write_text("\n".join(self.warnings) + "\n", encoding="utf-8")

    def picture_height(self, file: Path, there: Path) -> int:
        """Ersetzt ein von Hand gemaltes Bild ein umgewandeltes, stammt es meist aus einem fertigen Paket – dort ist unten schon abgeschnitten, was leer ist (sheets.py).
        Das Modell rechnet aber noch mit der ganzen Höhe, und seine Ausschnitte säßen alle falsch. Gibt die Höhe, auf die es aufzufüllen ist (0: es passt)."""
        if file.suffix != ".png" or not there.is_file():
            return 0
        with Image.open(file) as own, Image.open(there) as old:
            return old.height if own.width == old.width and own.height < old.height else 0

    def patch(self, folder: Path, file: Path) -> None:
        """Ergänzt umgewandelte Dateien, ohne sie zu ersetzen: „bp/blocks/handwerk.patch.json“ enthält {"smokehouse still": {…}} – je Eintrag die
        Namen der Dateien im selben Ordner (mit Leerzeichen getrennt) und was hineingemischt wird. Objekte werden vereint, `null` löscht, alles
        andere ersetzt."""
        def merge(into: dict, more: dict) -> None:
            for key, value in more.items():
                if value is None:
                    into.pop(key, None)
                elif isinstance(value, dict) and isinstance(into.get(key), dict):
                    merge(into[key], value)
                else:
                    into[key] = value

        for names, more in json.loads(file.read_text(encoding="utf-8")).items():
            for name in names.split():
                target = folder / f"{name}.json"
                if not target.is_file():
                    self.warn(f"{file.name}: {folder.name}/{name}.json gibt es nicht")
                    continue
                value = json.loads(target.read_text(encoding="utf-8"))
                merge(value, more)
                self._make_room(target)
                target.write_text(json.dumps(value, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")

    def fill_gaps(self) -> None:
        """Wer nur einzelne Themen baut (--nur), dem fehlen die Tabellen der anderen: Sie sind dann leer, damit die Scripts trotzdem laden."""
        missing = {}
        for file in (self.bp / "scripts").rglob("*.js"):
            for names, path in re.findall(r'import\s*\{([^}]*)\}\s*from\s*"(\.[^"]+)"', file.read_text(encoding="utf-8")):
                target = (file.parent / path).resolve()
                if not target.exists() and target.name not in ("lines.js", "wording.js", "keys.js", "names.js"):         # (diese vier schreibt der Abschluss selbst)
                    missing.setdefault(target, set()).update(n.split(" as ")[0].strip() for n in names.split(",") if n.strip())
        for target, names in missing.items():
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text("// Leer: dieses Thema wurde nicht mitgebaut.\n" + "".join(f"export const {n} = [];\n" for n in sorted(names)), encoding="utf-8")
            self.warn(f"nicht mitgebaut: {target.name}")

    def stubs(self, themes) -> None:
        """Für die Probefassung: Bausteine an Gegenständen und Blöcken, deren Script nicht dabei ist, meldet der Schaukasten leer an."""
        code = "".join(f.read_text(encoding="utf-8") for name in themes for f in (self.bp / "scripts" / name).rglob("*.js"))
        found = {}
        for kind, folder in (("item", "items"), ("block", "blocks")):
            ids = set()
            for file in (self.bp / folder).rglob("*.json"):
                ids.update(re.findall(r'"(kingdomsatwar:[a-z_]+)":(?=[{\[])', file.read_text(encoding="utf-8")))
            found[kind] = sorted(i for i in ids if f'{kind}("{i}"' not in code)
        self.write("bp", "scripts/data/stubs.js", f"// Erzeugt (nur Probefassung).\nexport const STUBS = {json.dumps(found)};\n")

    @cached_property
    def _java_keys(self) -> list:
        return sorted(self.java_lang["de_DE"])

    def java_keys(self, start: str) -> list:
        """Alle Schlüssel der Java-Mod, die so beginnen (dreißigtausend stehen in Reihe: nachschlagen statt durchgehen)."""
        keys, at, found = self._java_keys, bisect.bisect_left(self._java_keys, start), []
        while at < len(keys) and keys[at].startswith(start):
            found.append(keys[at])
            at += 1
        return found

    def borrow_texts(self, file: Path) -> None:
        """Übernimmt Texte der Java-Mod: je Zeile „präfix.*“, ein einzelner Schlüssel oder „neuer.name = java.schlüssel“ (auch mit * am Ende)."""
        for line in file.read_text(encoding="utf-8").splitlines():
            line = line.split("#", 1)[0].strip()
            if not line:
                continue
            new, _, old = (x.strip() for x in line.partition("="))
            old = old or new
            if old.endswith("*"):
                found = self.java_keys(old[:-1])
                if not found:
                    self.warn(f"{file.name}: nichts beginnt mit {old}")
                for key in found:
                    self.text_from(new[:-1] + key[len(old) - 1:], key)
            else:
                self.text_from(new, old)

    def borrow_used_texts(self) -> None:
        """Was die Scripts sagen (`t("schlüssel")`, `translate: "schlüssel"`, auch `t(`teil.${x}`)`), muss es geben: Fehlt es, kommt es aus der Java-Mod;
        kennt auch sie es nicht, steht es in den Hinweisen (und auf dem Prüfserver im Protokoll, siehe `list_keys`)."""
        ours, java, vanilla = self.lang["de_DE"], self.java_lang["de_DE"], vanilla_keys()
        borrowed = 0
        for file in sorted((self.bp / "scripts").rglob("*.js")):
            where = file.relative_to(self.bp / "scripts")
            if where.parts[0] in ("tests", "schau", "data"):
                continue
            code = re.sub(r"^\s*(//|\*|/\*).*$", "", file.read_text(encoding="utf-8"), flags=re.M)
            for key in dict.fromkeys(re.findall(r'(?:(?<![\w.$])(?:t|para)\(\s*|translate:\s*)"([^"\\\s]*\.[^"\\\s]*)"', code)):
                key = key.lstrip("%")
                if key in ours or key in vanilla or f"{key}.1" in ours:
                    continue
                if key in java:
                    borrowed += self.text_from(key, key)
                else:
                    self.warn(f"Text gibt es nirgends: {key} ({where})")
            for key in dict.fromkeys(re.findall(r'"([a-z_]+\.[^"\\\s]*\.[^"\\\s]*)"', code)):          # auch Schlüssel, die erst eine Hilfsfunktion sagt
                if key in java and key not in ours:
                    borrowed += self.text_from(key, key)
            said = set(re.findall(r"(?<![\w.$])(?:t|para)\(\s*`([^`\\]+)`", code))
            for pattern in dict.fromkeys(re.findall(r"`([a-z_]+\.[^`\\]+)`", code)):
                pieces = re.split(r"\$\{(?:[^{}]|\{[^{}]*\})*\}", pattern)
                # was nicht unmittelbar in t(…) steht, muss eindeutig genug sein („item.kingdomsatwar.${key}.no_space“, nicht „item.kingdomsatwar.${id}“)
                if len(pieces) < 2 or len(pieces[0]) < 10 or pattern not in said and len(pieces[0]) < 24 and len(pieces[-1]) < 3:
                    continue
                fits = re.compile(".+".join(map(re.escape, pieces)))
                for key in self.java_keys(pieces[0]):
                    if key not in ours and fits.fullmatch(key):
                        borrowed += self.text_from(key, key)
        if borrowed:
            print(f"Texte nachgeholt, die ein Script sagt: {borrowed}")

    def list_keys(self) -> None:
        """Nur für Proben: alle Schlüssel, die es gibt. tests/lib/probe.js meldet damit jeden Text, den ein Spieler als Rohschlüssel sähe."""
        keys = sorted(set(self.lang["de_DE"]) | vanilla_keys())
        self.write("bp", "scripts/data/keys.js", f"// Erzeugt (nur Proben): alle Textschlüssel, eigene und die des Spiels.\nexport const KEYS = new Set({json.dumps(chr(10).join(keys), ensure_ascii=False)}.split(\"\\n\"));\n")

    def list_names(self) -> None:
        """Nur für Proben: alle Klänge und Teilchen, die es gibt. tests/lib/names.js meldet damit jeden Namen, den ein Script vergeblich spielt. Dazu die Tabellen aller
        Truhen: tests/geborgt.js füllt jede einmal und misst, wie lange das Spiel dafür braucht."""
        import klangnamen
        tables = self.bp / "loot_tables"
        chests = sorted(f.relative_to(tables).with_suffix("").as_posix() for f in (tables / "chests").rglob("*.json"))
        self.write("bp", "scripts/data/names.js", klangnamen.names_module(self.bp, self.rp) + f"export const CHESTS = {json.dumps(chests)};\n")

    def basic_letters(self) -> None:
        """Zeichen, die der Grundschrift fehlen, werden zu eigenen Bildzeichen: Sonst stünde der ganze Text in der dünnen Ersatzschrift (Liste und Grund: core/text.js)."""
        table = re.search(r"^const LETTERS = (\{.*?\});", (BEDROCK / "bp/scripts/core/text.js").read_text(encoding="utf-8"), re.S | re.M)[1]
        swap = str.maketrans(json.loads(table))
        for texts in self.lang.values():
            texts.update({key: value.translate(swap) for key, value in texts.items()})

    def split_lines(self) -> None:
        """Sprachdateien kennen keinen Zeilenumbruch: Mehrzeilige Texte werden zu schlüssel.1, schlüssel.2 …; core/text.js setzt sie mit
        para(schlüssel) wieder zusammen (die Anzahl steht in scripts/data/lines.js)."""
        counts = {}
        for texts in self.lang.values():
            for key, value in texts.items():
                if "\n" in value:
                    counts[key] = max(counts.get(key, 1), value.count("\n") + 1)
        for texts in self.lang.values():
            for key, n in counts.items():
                if key in texts:
                    parts = texts[key].split("\n") + [""] * n
                    for i in range(n):
                        texts[f"{key}.{i + 1}"] = parts[i]
                    texts[key] = " ".join(p.strip() for p in parts if p.strip())
        old = self.bp / "scripts/data/lines.js"
        if old in self.from_base:
            counts = {**json.loads(old.read_text(encoding="utf-8").split("=", 1)[1].rstrip().rstrip(";")), **counts}
        self.write("bp", "scripts/data/lines.js", "// Erzeugt: so viele Zeilen haben mehrzeilige Texte.\nexport const LINES = " + json.dumps(counts, separators=(",", ":"), ensure_ascii=False) + ";\n")

    def summary(self) -> str:
        parts = []
        for pack in (self.bp, self.rp):
            files = [f for f in pack.rglob("*") if f.is_file()]
            parts.append(f"{pack.name} {len(files)} Dateien, {sum(f.stat().st_size for f in files) / 1e6:.1f} MB")
        return "; ".join(parts) + f"; {len(self.warnings)} Hinweise (hinweise.txt)"

    def number(self, version: str) -> None:
        """Trägt die Fassung in beide Manifeste ein (Minecraft ersetzt ein Paket nur durch eines mit höherer Nummer)."""
        digits = [int(x) for x in version.split("-")[0].split(".")]
        digits += [0] * (3 - len(digits))
        for pack in (self.bp, self.rp):
            file = pack / "manifest.json"
            manifest = json.loads(file.read_text(encoding="utf-8"))
            manifest["header"]["version"] = digits
            if self.show:
                manifest["header"]["name"] += " (Probefassung)"
            for part in manifest["modules"] + [d for d in manifest["dependencies"] if "uuid" in d]:
                part["version"] = digits
            self._make_room(file)
            file.write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    def pack(self, version: str) -> None:
        self.number(version)
        # Inhaltsverzeichnis je Paket: So findet das Spiel jede Datei (Klang, Bild, Modell) sofort, statt mitten im Spiel auf der Platte zu suchen
        for pack in (self.bp, self.rp):
            (pack / "contents.json").unlink(missing_ok=True)
            names = sorted(f.relative_to(pack).as_posix() for f in pack.rglob("*") if f.is_file() and f.suffix != ".md")
            (pack / "contents.json").write_text(json.dumps({"content": [{"path": name} for name in names]}, separators=(",", ":")), encoding="utf-8")
        target = self.out / f"KingdomsAtWar-Bedrock-Addon-{version}.mcaddon"
        with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
            for pack, name in ((self.bp, "KingdomsAtWar_BP"), (self.rp, "KingdomsAtWar_RP")):
                for file in sorted(pack.rglob("*")):
                    if file.is_file() and file.suffix != ".md":
                        stored = file.suffix in (".ogg", ".fsb")
                        archive.write(file, f"{name}/{file.relative_to(pack).as_posix()}", zipfile.ZIP_STORED if stored else zipfile.ZIP_DEFLATED)
        print(target, f"{target.stat().st_size / 1e6:.1f} MB")
