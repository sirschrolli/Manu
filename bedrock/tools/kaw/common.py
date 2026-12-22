"""Was alle Umwandler brauchen: Quellen, Ziel, Bilder, Texte, Schreiben von JSON."""
import io
import json
import os
import shutil
import tarfile
import zipfile
from functools import cached_property
from pathlib import Path

BEDROCK = Path(__file__).resolve().parents[2]
#: Wo die Java-Mod liegt (gewöhnlich im selben Repository; KAW_JAVA zeigt auf ein anderes, wenn hier nur der Ordner bedrock ausgecheckt ist)
ROOT = Path(os.environ.get("KAW_JAVA") or BEDROCK.parent)
MOD = "kingdomsatwar"
ENGINE = [1, 26, 70]


class Context:
    def __init__(self, out: Path, sound=True, tests=False):
        self.out, self.bp, self.rp = out, out / "bp", out / "rp"
        self.with_sound, self.tests = sound, tests
        self.bp.mkdir(parents=True, exist_ok=True)
        self.rp.mkdir(parents=True, exist_ok=True)
        self.item_textures, self.terrain_textures, self.flipbooks = {}, {}, []
        self.blocks_json, self.sound_definitions, self.catalog = {}, {}, []
        self.lang = {"de_DE": {}, "en_US": {}}
        self.warnings, self._report = [], []

    # ---------------------------------------------------------------- Quellen
    main = ROOT / "src/main/resources"
    generated = ROOT / "src/generated/resources"

    def source(self, path: str) -> Path | None:
        """Eine Datei der Java-Mod, etwa „assets/kingdomsatwar/textures/item/coin.png“ (erst von Hand, dann erzeugt)."""
        for base in (self.main, self.generated):
            if (base / path).is_file():
                return base / path
        return None

    def data(self, kind: str) -> dict:
        """Alle JSON-Dateien eines Ordners unter data/kingdomsatwar, Schlüssel ohne Endung: data("recipe")["steel_sword"]."""
        found = {}
        for base in (self.main, self.generated):
            folder = base / "data" / MOD / kind
            for file in sorted(folder.rglob("*.json")) if folder.is_dir() else ():
                found[file.relative_to(folder).with_suffix("").as_posix()] = json.loads(file.read_text(encoding="utf-8"))
        return found

    @cached_property
    def _values(self):
        with tarfile.open(BEDROCK / "export/werte.tar.xz") as tar:
            return {Path(m.name).stem: json.load(io.TextIOWrapper(tar.extractfile(m), "utf-8")) for m in tar if m.name.endswith(".json")}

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
    def models(self) -> dict:
        """Modelle und Bewegungen aller Wesen (Schlüssel ohne Namensraum)."""
        with tarfile.open(BEDROCK / "export/modelle.tar.xz") as tar:
            return {Path(m.name).stem: json.load(io.TextIOWrapper(tar.extractfile(m), "utf-8")) for m in tar
                    if m.name.endswith(".json") and not Path(m.name).name.startswith("_")}

    @cached_property
    def drawings(self) -> dict:
        """Was das Spiel je Wesen und Gestalt zeichnet, dazu die Bewegungen der Angriffe (Schlüssel ohne Namensraum)."""
        with tarfile.open(BEDROCK / "export/bilder.tar.xz") as tar:
            found = {Path(m.name).stem: json.load(io.TextIOWrapper(tar.extractfile(m), "utf-8")) for m in tar
                     if m.name.endswith(".json") and not Path(m.name).name.startswith("_")}
        return dict(sorted(found.items()))

    @cached_property
    def java_lang(self) -> dict:
        return {code: json.loads(self.source(f"assets/{MOD}/lang/{name}.json").read_text(encoding="utf-8"))
                for code, name in (("de_DE", "de_de"), ("en_US", "en_us"))}

    def name(self, key: str, code="de_DE") -> str | None:
        return self.java_lang[code].get(key)

    # ---------------------------------------------------------------- Ziel
    def write(self, pack: str, path: str, value) -> None:
        """Schreibt JSON (oder Text) nach bp/… oder rp/…; zweimal dieselbe Datei ist ein Fehler im Umwandler."""
        file = (self.bp if pack == "bp" else self.rp) / path
        if file.exists():
            raise FileExistsError(f"{pack}/{path} wird zweimal geschrieben")
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(value if isinstance(value, str) else json.dumps(value, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")

    def copy_texture(self, java: str, bedrock: str) -> str | None:
        """Kopiert ein Bild der Java-Mod („item/coin“) nach rp/textures/kaw/… und gibt den Pfad für Bedrock zurück (ohne Endung)."""
        source = self.source(f"assets/{MOD}/textures/{java}.png")
        if source is None:
            self.warn(f"Bild fehlt: {java}")
            return None
        path = f"textures/kaw/{bedrock}"
        target = self.rp / (path + ".png")
        if not target.exists():
            target.parent.mkdir(parents=True, exist_ok=True)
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
            self.write("bp", "item_catalog/crafting_item_catalog.json", {"format_version": "1.26.50", "minecraft:crafting_items_catalog": {"categories": self.catalog}})
        # von Hand Geschriebenes zuletzt; Sprachdateien werden ergänzt statt ersetzt
        for pack, target in (("bp", self.bp), ("rp", rp)):
            base = BEDROCK / pack
            for file in sorted(base.rglob("*")):
                relative = file.relative_to(base)
                if not file.is_file() or relative.parts[:2] == ("scripts", "tests") and not self.tests:
                    continue
                if file.suffix == ".lang":
                    for line in file.read_text(encoding="utf-8").splitlines():
                        if "=" in line and not line.startswith("#"):
                            key, value = line.split("=", 1)
                            self.lang[file.stem][key] = value
                    continue
                (target / relative).parent.mkdir(parents=True, exist_ok=True)
                shutil.copyfile(file, target / relative)
        for code, texts in self.lang.items():
            missing = [k for k in self.lang["de_DE" if code == "en_US" else "en_US"] if k not in texts]
            if missing:
                self.warn(f"{code}: {len(missing)} Texte fehlen, etwa {missing[:3]}")
            self.write("rp", f"texts/{code}.lang", "".join(f"{k}={v}\n" for k, v in sorted(texts.items())).replace("\r", ""))
        self.write("rp", "texts/languages.json", ["en_US", "de_DE"])
        (self.out / "hinweise.txt").write_text("\n".join(self.warnings) + "\n", encoding="utf-8")

    def summary(self) -> str:
        parts = []
        for pack in (self.bp, self.rp):
            files = [f for f in pack.rglob("*") if f.is_file()]
            parts.append(f"{pack.name} {len(files)} Dateien, {sum(f.stat().st_size for f in files) / 1e6:.1f} MB")
        return "; ".join(parts) + f"; {len(self.warnings)} Hinweise (hinweise.txt)"

    def pack(self, version: str) -> None:
        target = self.out / f"KingdomsAtWar-Bedrock-{version}.mcaddon"
        with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
            for pack, name in ((self.bp, "KingdomsAtWar_BP"), (self.rp, "KingdomsAtWar_RP")):
                for file in sorted(pack.rglob("*")):
                    if file.is_file():
                        stored = file.suffix in (".ogg", ".fsb")
                        archive.write(file, f"{name}/{file.relative_to(pack).as_posix()}", zipfile.ZIP_STORED if stored else zipfile.ZIP_DEFLATED)
        print(target, f"{target.stat().st_size / 1e6:.1f} MB")
