"""Was es nur in der Bedrock-Fassung gibt: neue Erze, Hölzer, Landschaften, Ausrüstung.

Die Java-Mod kennt davon nichts. Damit alle Umwandler trotzdem damit umgehen wie mit allem anderen, macht dieses Modul daraus dieselben Dateien, die sonst die
Java-Mod liefert – Werte, Modelle, Rezepte, Beute, Merkmale, Texte, Bilder, Erfolge – und legt sie in einen Zwischenspeicher. common.Context hängt den Ordner als
dritte Quelle an (`ctx.bases`), darum stimmen ctx.items, ctx.blocks, ctx.tabs, ctx.source, ctx.data und ctx.java_lang von selbst.

Die Tabellen stehen je Thema in einer Datei dazu_<thema>.py mit einer Funktion `fill(d)`:

    d.copy("mithril_ore", "tin_ore", "Zinnerz", "Tin Ore", swap={"mithril": "tin"}, block={"hardness": 3.0})
        ein Ding wie ein altes: Werte, Modelle, Beute, Merkmale, Erfolge, Platz im Reiter. Der Name wird überall ersetzt, dazu alles in `swap`.
        `block`/`item` ändern einzelne Werte (Baum aus Dictionarys, None löscht), `lore` = [(deutsch, englisch), …] die Beschreibung, `tags` = {Merkmal: ja/nein}.
        Ändert `item` die minecraft:attribute_modifiers, schreibt sich der Tooltip mit neuen Zahlen; `tooltip` setzt ihn ganz.
    d.new("ruby_ring", "Rubinring", "Ruby Ring", {…}, kind=["kaw.accessory.AccessoryItem"], tab="equipment")       ein Gegenstand ohne Vorbild
    d.change(pfad, lambda wert: …)                          ergänzt eine vorhandene Datei der Java-Mod (etwa eine Beutetabelle)
    d.recipes({"mithril_ingot": "tin_ingot", …}, swap)      alle Rezepte der Java-Mod, in denen nur diese Dinge vorkommen, noch einmal für die neuen
    d.recipe(name, {…}, unlock=[Kennungen])                 ein Rezept im Format von Java
    d.loot("rune_ore", […])     d.tag("c:ingots/bronze", "bronze_ingot")     d.text(schlüssel, deutsch, englisch)
    d.shape("bone_sand", {Modell}, item="flat")             eigene Gestalt; vor d.copy aufrufen, dann übernimmt die Kopie sie
    d.image("block/tin_ore_overlay", bild)                  ein PIL-Bild; d.json(pfad, wert) für alles Übrige (assets/…, data/…)

Fehlt ein Bild, das ein kopiertes Modell braucht, bricht der Bau ab und nennt es."""
from __future__ import annotations

import copy
import hashlib
import importlib
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
from functools import cached_property
from pathlib import Path

HERE = Path(__file__).resolve().parent
MOD = "kingdomsatwar"
REF = re.compile(rf'"{MOD}:((?:block|item)/[\w/]+)"')


def folder(values, main: Path, generated: Path) -> Path:
    """Der fertige Ordner; gebaut wird er nur, wenn sich an den Tabellen etwas geändert hat."""
    mark = hashlib.sha256()
    for file in [*sorted(HERE.glob("dazu*.py")), *sorted((HERE.parents[1] / "export/musik").glob("*.ogg"))]:
        mark.update(file.read_bytes())
    # … oder an der Java-Mod: der Stand ihres Ordners src laut git
    state = subprocess.run(["git", "-C", str(main), "rev-parse", "HEAD:src"], capture_output=True, text=True).stdout
    mark.update(f"{main} {state}".encode())
    target = Path(os.environ.get("KAW_CACHE") or Path(tempfile.gettempdir()) / "kaw_cache") / f"dazu_{mark.hexdigest()[:12]}"
    if not target.is_dir():
        part = target.with_name(f"{target.name}_{os.getpid()}")
        shutil.rmtree(part, ignore_errors=True)
        d = Dazu(values(), main, generated, part)
        for file in sorted(HERE.glob("dazu_*.py")):
            module = importlib.import_module(f"{__package__}.{file.stem}")
            if hasattr(module, "fill"):
                d.theme = file.stem
                module.fill(d)
        d.finish()
        try:
            part.rename(target)
        except OSError:          # ein anderer Bau war schneller
            shutil.rmtree(part)
    return target


def merge(into: dict, more: dict) -> None:
    for key, value in more.items():
        if value is None:
            into.pop(key, None)
        elif isinstance(value, dict) and isinstance(into.get(key), dict):
            merge(into[key], value)
        else:
            into[key] = value


class Dazu:
    def __init__(self, values: dict, main: Path, generated: Path, out: Path):
        self.java, self.bases, self.out, self.theme = values, (main, generated), out, ""
        self.items, self.blocks, self.tabs = {}, {}, {}
        self.lang = {"de_de": {}, "en_us": {}}
        self.tags, self.files, self.pictures, self.wanted, self.raw = {}, {}, {}, {}, {}

    # ------------------------------------------------------------------------------------------------ Lesen
    def read(self, path: str) -> str | None:
        """Text einer Datei der Java-Mod oder einer, die hier schon angelegt ist."""
        if path in self.files:
            return self.files[path]
        for base in self.bases:
            if (base / path).is_file():
                return (base / path).read_text(encoding="utf-8")
        return None

    def _all(self, folder: str) -> dict:
        found = {}
        for base in self.bases:
            for file in sorted((base / folder).rglob("*.json")):
                found[file.relative_to(base).as_posix()] = file.read_text(encoding="utf-8")
        return found

    @cached_property
    def java_recipes(self) -> dict:
        return self._all(f"data/{MOD}/recipe")

    @cached_property
    def java_unlocks(self) -> dict:
        return {Path(p).stem: (p, text) for p, text in self._all(f"data/{MOD}/advancement/recipes").items()}

    @cached_property
    def java_deeds(self) -> dict:
        return {p: text for p, text in self._all(f"data/{MOD}/advancement").items() if "/advancement/recipes/" not in p}

    @cached_property
    def java_tags(self) -> list:
        """[(Merkmal, Art, Mitglieder)] – alle Merkmale für Blöcke und Gegenstände."""
        found = []
        for base in self.bases:
            for space in sorted((base / "data").iterdir()):
                for kind in ("block", "item"):
                    folder = space / "tags" / kind
                    for file in sorted(folder.rglob("*.json")):
                        values = [v if isinstance(v, str) else v["id"] for v in json.loads(file.read_text(encoding="utf-8"))["values"]]
                        found.append((f"{space.name}:{file.relative_to(folder).with_suffix('').as_posix()}", kind, set(values)))
        return found

    # ------------------------------------------------------------------------------------------------ Schreiben
    def json(self, path: str, value) -> None:
        self.files[path] = value if isinstance(value, str) else json.dumps(value, ensure_ascii=False)

    def image(self, name: str, picture, frames=None) -> None:
        """`frames`: Angaben für bewegte Bilder (.mcmeta), etwa {"frametime": 4}."""
        self.pictures[name] = picture
        if frames:
            self.json(f"assets/{MOD}/textures/{name}.png.mcmeta", {"animation": frames})

    def file(self, path: str, data: bytes) -> None:
        """Eine Datei, wie sie ist (Klänge)."""
        self.raw[path] = data

    def text(self, key: str, de: str, en: str) -> None:
        self.lang["de_de"][key], self.lang["en_us"][key] = de, en

    def tag(self, name: str, *members, kind="item") -> None:
        """Hängt Dinge an ein Merkmal („c:ingots/bronze“, „minecraft:mineable/pickaxe“); Namen ohne Doppelpunkt gehören uns."""
        have = self.tags.setdefault((name, kind), [])
        have += [m for m in (m if ":" in m else f"{MOD}:{m}" for m in members) if m not in have]

    def loot(self, block: str, pools: list) -> None:
        self.json(f"data/{MOD}/loot_table/blocks/{block}.json", {"type": "minecraft:block", "pools": pools, "random_sequence": f"{MOD}:blocks/{block}"})

    def recipe(self, name: str, java: dict, unlock=()) -> None:
        self.json(f"data/{MOD}/recipe/{name}.json", java)
        if unlock:
            items = [i if ":" in i.lstrip("#") else f"{MOD}:{i}" for i in unlock]
            self.json(f"data/{MOD}/advancement/recipes/misc/{name}.json", {"parent": "minecraft:recipes/root", "criteria": {
                **{f"has_{n}": {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": i}]}} for n, i in enumerate(items)}},
                "rewards": {"recipes": [f"{MOD}:{name}"]}})

    def change(self, path: str, edit) -> None:
        """Ergänzt eine vorhandene Datei der Java-Mod: `edit(wert)` ändert den Inhalt (oder gibt einen neuen zurück). So kommt ein Fund in eine alte Truhe:
        d.change("data/kingdomsatwar/loot_table/chests/mine.json", lambda t: t["pools"][0]["entries"].append({…}))"""
        text = self.read(path)
        if text is None:
            raise SystemExit(f"dazu: {path} gibt es nicht")
        value = json.loads(text)
        done = edit(value)
        self.json(path, value if done is None or not isinstance(done, (dict, list)) else done)

    def new(self, name: str, de: str, en: str, components: dict | None = None, *, kind=(), tooltip=(), tab=None, after=None, model=None) -> None:
        """Ein Gegenstand ganz ohne Vorbild. `kind`: Klassen in Java, nach denen die Umwandler fragen; `tab`/`after`: Reiter und Nachbar im Kreativ-Inventar;
        `model`: die Datei assets/…/items/NAME.json (sonst ein flaches Bild item/NAME)."""
        self.items[f"{MOD}:{name}"] = {"class": list(kind), "name": f"item.{MOD}.{name}", "tooltip": list(tooltip), "components": {
            "minecraft:lore": [], "minecraft:item_model": f"{MOD}:{name}", "minecraft:item_name": {"translate": f"item.{MOD}.{name}"}, "minecraft:enchantments": {},
            "minecraft:rarity": "common", "minecraft:repair_cost": 0, "minecraft:attribute_modifiers": [], "minecraft:max_stack_size": 64, **(components or {})}}
        self.text(f"item.{MOD}.{name}", de, en)
        self.json(f"assets/{MOD}/items/{name}.json", model or {"model": {"type": "minecraft:model", "model": f"{MOD}:item/{name}"}})
        if not model:
            self.json(f"assets/{MOD}/models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{MOD}:item/{name}"}})
            self.wanted[f"item/{name}"] = name
        if tab:
            self.tabs.setdefault(f"{MOD}:{tab}", []).append([f"{MOD}:{after}" if after else None, f"{MOD}:{name}"])

    @staticmethod
    def numbers(value: dict) -> list:
        """Die Zeilen des Tooltips über Schaden, Tempo, Rüstung … – neu aus minecraft:attribute_modifiers, wie Java sie schreibt."""
        lines, slot = [], None
        for m in value["components"].get("minecraft:attribute_modifiers", []):
            if m["slot"] != slot:
                slot = m["slot"]
                lines += ["", {"translate": f"item.modifiers.{slot}", "color": "gray"}]
            percent = m["operation"] != "add_value"
            amount = round(m["amount"] * (100 if percent else 1), 2)
            shown = {"translate": "neoforge.value." + ("percent" if percent else "flat"), "with": [f"{abs(amount) if 'base_attack' not in m['id'] else amount:g}"]}
            name = {"translate": "attribute.name." + m["type"].split(":")[1]}
            if "base_attack" in m["id"]:
                lines.append({"text": " ", "extra": [{"translate": "attribute.modifier.equals.0", "with": [shown, name]}], "color": "dark_green"})
            else:
                lines.append({"translate": "neoforge.modifier." + ("plus" if amount > 0 else "take"), "with": [shown, name], "extra": [""], "color": "blue" if amount > 0 else "red"})
        return lines

    def shape(self, name: str, model: dict, *, item=None, states: dict | None = None) -> None:
        """Eigene Gestalt eines Blocks: das Modell, dazu die Zustände (sonst immer dieselbe) und der Gegenstand (sonst der Block selbst; „flat“: sein Bild)."""
        ours = f"{MOD}:block/{name}"
        self.json(f"assets/{MOD}/models/block/{name}.json", model)
        self.json(f"assets/{MOD}/blockstates/{name}.json", {"variants": {k: {"model": ours, **v} for k, v in (states or {"": {}}).items()}})
        if item == "flat":
            self.json(f"assets/{MOD}/models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": ours}})
        self.json(f"assets/{MOD}/items/{name}.json", {"model": {"type": "minecraft:model", "model": f"{MOD}:item/{name}" if item == "flat" else ours}})
        self.wanted.update({ref: name for ref in REF.findall(json.dumps(model.get("textures", {})))})

    # ------------------------------------------------------------------------------------------------ Wie ein altes
    @staticmethod
    def mover(swap: dict):
        """Ersetzt ganze Wörter: „mithril“ auch in „raw_mithril“, aber nie mitten im Wort. Längeres zuerst."""
        rules = [(re.compile(rf"(?<![a-z0-9]){re.escape(a)}(?![a-z0-9])"), b) for a, b in sorted(swap.items(), key=lambda p: -len(p[0]))]

        def move(text: str) -> str:
            marks = []
            for pattern, new in rules:
                def keep(_, new=new):
                    marks.append(new)
                    return f"\x00{len(marks) - 1}\x00"
                text = pattern.sub(keep, text)
            return re.sub(r"\x00(\d+)\x00", lambda m: marks[int(m[1])], text)
        return move

    def copy(self, old: str, new: str, de: str, en: str, *, swap=None, block=None, item=None, lore=None, tooltip=None, tags=None, after=None, tab=True, loot=True,
             deeds=True, models=True) -> None:
        full, fresh = f"{MOD}:{old}", f"{MOD}:{new}"
        move = self.mover({old: new, **(swap or {})})
        is_block = full in self.java["blocks"]
        if is_block:
            value = json.loads(move(json.dumps(self.java["blocks"][full])))
            value["name"] = f"block.{MOD}.{new}"
            value["like"] = full          # (sein Vorbild: Was dort nur in den Daten der Java-Mod steht, etwa wie gut es brennt, gilt auch hier)
            merge(value, copy.deepcopy(block or {}))
            self.blocks[fresh] = value
        if full in self.java["items"]:
            value = json.loads(move(json.dumps(self.java["items"][full])))
            value["name"] = f"{'block' if is_block else 'item'}.{MOD}.{new}"
            if lore is not None:
                lines = [{"translate": f"lore.{MOD}.{new}.{i + 1}", "color": "#A0A0A0", "italic": False} for i in range(len(lore))]
                value["components"]["minecraft:lore"] = lines
                rest = [t for t in value.get("tooltip", []) if not (isinstance(t, dict) and str(t.get("translate", "")).startswith("lore."))]
                value["tooltip"] = lines + rest          # (die Beschreibung im Spiel entsteht aus dem Tooltip)
                for i, (german, english) in enumerate(lore):
                    self.text(f"lore.{MOD}.{new}.{i + 1}", german, english)
            merge(value, copy.deepcopy(item or {}))
            if tooltip is not None:
                value["tooltip"] = list(tooltip)
            elif "minecraft:attribute_modifiers" in (item or {}).get("components", {}):
                old_lines = value.get("tooltip", [])
                cut = next((i for i, t in enumerate(old_lines) if isinstance(t, dict) and str(t.get("translate", "")).startswith("item.modifiers.")), len(old_lines))
                value["tooltip"] = old_lines[:cut - 1 if cut and cut < len(old_lines) and old_lines[cut - 1] == "" else cut] + self.numbers(value)
            self.items[fresh] = value
            if tab:
                self._shelve(after or old, new, old)
        self.text(f"{'block' if is_block else 'item'}.{MOD}.{new}", de, en)
        if models:
            for kind in ("blockstates", "items"):
                self._model(f"assets/{MOD}/{kind}/{old}.json", move, f"assets/{MOD}/{kind}/{new}.json")
        if loot and is_block:
            text = self.read(f"data/{MOD}/loot_table/blocks/{old}.json")
            if text:
                self.json(f"data/{MOD}/loot_table/blocks/{new}.json", move(text))
        chosen = tags or {}
        for name, kind, members in self.java_tags:
            if full in members and chosen.get(name, True):
                moved = move(name)
                self.tag(moved, new, kind=kind)
                if moved != name:        # „c:ores/zinn“ gehört wie „c:ores/mithril“ zu „c:ores“
                    for parent, other, inside in self.java_tags:
                        if other == kind and f"#{name}" in inside:
                            self.tag(parent, f"#{moved}", kind=kind)
        for name, wanted in chosen.items():
            if wanted:
                for kind in (("block", "item") if is_block and not name.startswith("minecraft:") else ("block",) if is_block else ("item",)):
                    self.tag(name, new, kind=kind)
        if deeds:
            for path, text in self.java_deeds.items():
                if re.fullmatch(rf"(mine|item|craft|find|get|own|smelt|place)_{re.escape(old)}", Path(path).stem):
                    self.json(move(path), move(text))

    def _model(self, path: str, move, target: str | None = None) -> None:
        text = self.read(path)
        if text is None:
            return
        target = target or move(path)
        if target in self.files:
            return
        # Gegenstände: Das Relief der Java-Mod (je Bildpunkt ein Klötzchen) braucht Bedrock nicht
        if path.startswith(f"assets/{MOD}/items/") and "/relief/" in text:
            flat = re.search(rf'"{MOD}:(item/(?!relief/)[\w/]+)"', text)
            text = json.dumps({"model": {"type": "minecraft:model", "model": f"{MOD}:{flat[1]}"}})
        moved = move(text)
        self.json(target, moved)
        for ref in set(REF.findall(text)):
            new = move(ref)
            if new == ref:
                continue
            if self.read(f"assets/{MOD}/models/{ref}.json") is not None:
                self._model(f"assets/{MOD}/models/{ref}.json", move, f"assets/{MOD}/models/{new}.json")
            if re.search(rf'"textures":\s*\{{[^}}]*"{MOD}:{re.escape(new)}"', moved):
                self.wanted[new] = target

    def recipes(self, names: dict, swap: dict) -> None:
        """Alle Rezepte, in denen nur diese (und Dinge von Minecraft) vorkommen und deren Ergebnis dazugehört."""
        move = self.mover({**swap, **names})
        for path, text in self.java_recipes.items():
            ours, tags = set(re.findall(rf"(?<!#){MOD}:([\w/]+)", text)), set(re.findall(rf"#{MOD}:([\w/]+)", text))
            if not ours or not ours <= set(names) or any(move(t) == t for t in tags):
                continue
            name = Path(path).stem
            self.json(move(path), move(text))
            if name in self.java_unlocks:
                where, unlock = self.java_unlocks[name]
                self.json(move(where), move(unlock))

    def _shelve(self, after: str, new: str, old: str) -> None:
        """Im Kreativ-Reiter gleich hinter dem Vorbild (oder dem genannten Nachbarn)."""
        for tab in self.java["tabs"]:
            if f"{MOD}:{old}" in tab["items"]:
                self.tabs.setdefault(tab["id"], []).append([f"{MOD}:{after}", f"{MOD}:{new}"])

    # ------------------------------------------------------------------------------------------------ Fertig
    def finish(self) -> None:
        missing = {n: t for n, t in self.wanted.items() if n not in self.pictures and not any((b / f"assets/{MOD}/textures/{n}.png").is_file() for b in self.bases)}
        if missing:
            raise SystemExit("dazu: diese Bilder fehlen:\n  " + "\n  ".join(f"{n} (für {t})" for n, t in sorted(missing.items())))
        for (name, kind), members in self.tags.items():
            # Die Datei verdeckt die der Java-Mod, darum steht alles darin: erst das Alte, dann das Neue
            space, path = name.split(":", 1)
            path = f"data/{space}/tags/{kind}/{path}.json"
            before = [v if isinstance(v, str) else v["id"] for base in self.bases if (base / path).is_file() for v in json.loads((base / path).read_text(encoding="utf-8"))["values"]]
            self.json(path, {"values": list(dict.fromkeys([*before, *members]))})
        for code, texts in self.lang.items():
            self.json(f"assets/{MOD}/lang/{code}.json", texts)
        self.json("werte/blocks.json", self.blocks)
        self.json("werte/items.json", self.items)
        self.json("werte/tabs.json", self.tabs)
        for path, text in self.files.items():
            file = self.out / path
            file.parent.mkdir(parents=True, exist_ok=True)
            file.write_text(text, encoding="utf-8")
        for path, data in self.raw.items():
            file = self.out / path
            file.parent.mkdir(parents=True, exist_ok=True)
            file.write_bytes(data)
        for name, picture in self.pictures.items():
            file = self.out / f"assets/{MOD}/textures/{name}.png"
            file.parent.mkdir(parents=True, exist_ok=True)
            picture.save(file)


def tools(root: Path) -> None:
    """Macht die Malwerkzeuge der Java-Mod (tools/*.py) benutzbar: item_style, ores_art, vanilla_style, sea_wood_textures …"""
    path = str(root / "tools")
    if path not in sys.path:
        sys.path.append(path)
