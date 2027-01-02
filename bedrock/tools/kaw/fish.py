"""Die Fische. Java hat 8.369 Arten, jede ein eigener Gegenstand – zu viele für ein Handy. Hier gibt es dafür rund vierhundert Gegenstände:

* die 80 von Hand benannten Arten (fish_carp, fish_old_one …) behalten jede ihren Gegenstand mit der Kennung aus Java,
* alle anderen teilen sich Sammel-Gegenstände: je Gestalt (Forelle, Barsch, Qualle …) einige Farben (fish_trout_1 …), die Legenden der
  Biome eigene, die funkeln (fish_legend_1 …). Das Bild ist das der Art, die der Mitte der Gruppe am nächsten kommt.

Welche Art ein gefangener Fisch ist, steht in seiner Beschreibung (Script items/fish.js). Alle Arten mit ihren Werten schreibt dieses
Modul nach bp/scripts/fishing/species.js, ihre Namen in die Sprachdateien (fish.kingdomsatwar.<art>)."""
import ast
import csv
import json
import re
from collections import Counter, defaultdict
from functools import cached_property

import numpy as np
from PIL import Image

from .common import ROOT
from .wording import polish

FISHING = ROOT / "src/main/resources/data/kingdomsatwar/fishing"
JAVA = ROOT / "src/main/java/io/github/sirschrolli/kingdomsatwar/fishing/FishSpecies.java"
TOTAL, LEGENDS = 400, 36
RARITIES = ["COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY"]
BEHAVIORS = ["CALM", "STEADY", "FLOATER", "SINKER", "JITTER", "DARTER", "MIXED"]
TIMES, WEATHERS = ["ANY", "DAY", "NIGHT"], ["ANY", "RAIN", "RAIN_ONLY", "THUNDER_ONLY"]
SPECIALS = ["NONE", "TELEPORT_FAR", "TELEPORT_NEAR", "CLEANSE"]
CHAPTERS = ["RIVERS", "SEA", "DEEP", "CAVES", "NETHER", "END", "FAE", "SHADOW", "ABYSS", "LEGENDS"]
HABITATS = ["FRESH", "FRESH_COLD", "FRESH_WARM", "SWAMP", "MOUNTAIN", "DRY", "CAVE", "SCULK", "BLOSSOM", "DARK", "MUSHROOM", "SALT", "SALT_WARM", "SALT_COLD", "DEEP",
            "LAVA", "LAVA_CRIMSON", "LAVA_WARPED", "LAVA_SOUL", "LAVA_BASALT", "END", "VOID", "FAE", "SHADOW", "ABYSS"]
VANILLA = {"cod": "minecraft:cod", "salmon": "minecraft:salmon", "tropical_fish": "minecraft:tropical_fish", "pufferfish": "minecraft:pufferfish"}
#: Name der Sammel-Gegenstände, wo der erste Name der Gestalt nicht passt
NAMES = {"small": ("Kleinfisch", "Small Fish"), "round": ("Kugelfisch", "Blowfish"), "flat": ("Plattfisch", "Flatfish"), "sunfish": ("Scheibenfisch", "Discfish"),
         "armored": ("Panzerfisch", "Armorfish"), "skipper": ("Springer", "Skipper"), "coel": ("Urfisch", "Elderfish"), "legend": ("Legendärer Fisch", "Legendary Fish")}


class Species:
    __slots__ = ("id", "rarity", "low", "high", "difficulty", "behavior", "biome", "media", "habitats", "chapter", "time", "weather", "special", "bites", "form",
                 "group", "nutrition", "saturation", "de", "en")

    def __init__(self, ident, rarity, low, high, difficulty, behavior):
        self.id, self.rarity, self.low, self.high = ident, rarity, int(low), int(high)
        self.difficulty, self.behavior = float(difficulty), behavior
        self.biome, self.media, self.habitats, self.chapter = "", "", [], ""
        self.time = self.weather = "ANY"
        self.special, self.bites, self.form, self.group = "NONE", [], "", ""
        self.nutrition, self.saturation = 2 + RARITIES.index(rarity), 0.3


class Fish:
    def __init__(self, ctx):
        self.ctx = ctx
        self.species = self._named() + self._biomes()
        self._forms()
        self.groups = self._groups()

    # ---------------------------------------------------------------- Arten
    def _named(self) -> list:
        """Die von Hand benannten Arten stehen in FishSpecies.java."""
        found = []
        text = JAVA.read_text(encoding="utf-8")
        for m in re.finditer(r'add\(b\("(\w+)", (\w+), (\d+), (\d+), ([\d.]+)f, (\w+)\)(.*?)\);', text, flags=re.S):
            s, rest = Species(*m.groups()[:6]), m[7]
            s.habitats = re.findall(r"Habitat\.(\w+)", rest)
            s.bites = [(e.lower(), int(sec), int(amp)) for e, sec, amp in re.findall(r"\.eat\(MobEffects\.(\w+), (\d+), (\d+)\)", rest)]
            for name, values in (("time", "Time"), ("weather", "Weather"), ("special", "Special")):
                if hit := re.search(rf"\.{name}\({values}\.(\w+)\)", rest):
                    setattr(s, name, hit[1])
            if hit := re.search(r"\.food\((\d+), ([\d.]+)f\)", rest):
                s.nutrition, s.saturation = int(hit[1]), float(hit[2])
            s.chapter = self._chapter(s)
            key = f"item.minecraft.{s.id}" if s.id in VANILLA else f"item.kingdomsatwar.fish_{s.id}"
            s.de = self.ctx.name(key) or {"cod": "Kabeljau", "salmon": "Lachs", "tropical_fish": "Tropenfisch", "pufferfish": "Kugelfisch"}[s.id]
            s.en = self.ctx.name(key, "en_US") or {"cod": "Cod", "salmon": "Salmon", "tropical_fish": "Tropical Fish", "pufferfish": "Pufferfish"}[s.id]
            found.append(s)
        return found

    @staticmethod
    def _chapter(s) -> str:
        """Wie FishSpecies.chapter()."""
        if s.rarity == "LEGENDARY":
            return "LEGENDS"
        for habitats, chapter in (("FAE", "FAE"), ("SHADOW", "SHADOW"), ("ABYSS", "ABYSS"), ("LAVA LAVA_CRIMSON LAVA_WARPED LAVA_SOUL LAVA_BASALT", "NETHER"),
                                  ("END VOID", "END"), ("FRESH", "RIVERS"), ("SALT SALT_WARM SALT_COLD", "SEA"), ("CAVE SCULK", "CAVES"), ("DEEP", "DEEP")):
            if set(habitats.split()) & set(s.habitats):
                return chapter
        return "RIVERS"

    def _biomes(self) -> list:
        with open(FISHING / "species_lang.tsv", encoding="utf-8") as file:
            names = {row[0]: row for row in csv.reader(file, delimiter="\t", quoting=csv.QUOTE_NONE) if not row[0].startswith("#")}
        found = []
        for line in (FISHING / "species.tsv").read_text(encoding="utf-8").splitlines():
            if not line or line.startswith("#"):
                continue
            f = line.split("\t")
            s = Species(*f[:6])
            s.biome, s.media, s.chapter, s.time, s.weather, s.special = f[6], f[7], f[8], f[9], f[10], f[11]
            s.bites = [(e, int(sec), int(amp)) for e, sec, amp in (part.split(":") for part in f[12].split(","))]
            s.en, s.de = names[s.id][1], names[s.id][2]
            found.append(s)
        return found

    # ---------------------------------------------------------------- Gestalten und Gruppen
    @cached_property
    def forms(self) -> dict:
        """Gestalt -> [(deutsch, englisch), …] aus tools/fish_gen.py der Java-Mod."""
        table = {}
        for node in ast.parse((ROOT / "tools/fish_gen.py").read_text(encoding="utf-8")).body:
            if isinstance(node, ast.Assign) and getattr(node.targets[0], "id", "") == "FORMS":
                table.update(ast.literal_eval(node.value))
            elif isinstance(node, ast.Expr) and isinstance(node.value, ast.Call) and ast.unparse(node.value.func) == "FORMS.update":
                table.update(ast.literal_eval(node.value.args[0]))
        return {form: [tuple(pair.replace("_", " ").split("/")) for pair in row[4].split()] for form, row in table.items()}

    def _forms(self) -> None:
        endings = sorted(((en.lower(), form) for form, pairs in self.forms.items() for _, en in pairs), key=lambda e: -len(e[0]))
        for s in self.species:
            name = s.en.lower()
            s.form = next((form for end, form in endings if name.endswith(end) and (len(name) == len(end) or name[-len(end) - 1] in " -")), "legend")

    def image(self, ident: str):
        return self.ctx.source(f"assets/kingdomsatwar/textures/item/fish/{ident}.png")

    def _look(self, ident: str) -> np.ndarray:
        """Farben eines Bilds als Zahlen: mittlere Farbe, hellste und dunkelste Bereiche, dazu grob, wo welche Farbe sitzt."""
        with Image.open(self.image(ident)) as image:
            a = np.asarray(image.convert("RGBA").resize((16, 16), Image.NEAREST), dtype=np.float32)
        solid = a[..., 3] > 40
        rgb = a[solid][:, :3]
        light = rgb @ (0.30, 0.59, 0.11)
        order = rgb[np.argsort(light)]
        n = max(1, len(order) // 4)
        parts = [rgb.mean(0) * 2, order[:n].mean(0) * 0.6, order[-n:].mean(0) * 0.8]
        for block in (a[4:8], a[8:12]):
            inside = block[..., 3] > 40
            parts.append((block[inside][:, :3].mean(0) if inside.any() else rgb.mean(0)) * 0.5)
        return np.concatenate(parts)

    @staticmethod
    def _cluster(points: np.ndarray, count: int) -> tuple:
        """Gruppen nach Ähnlichkeit (k-means, Anfang immer gleich: je der Punkt, der den bisherigen am fernsten liegt)."""
        centers = [points[np.argmin(((points - points.mean(0)) ** 2).sum(1))]]
        while len(centers) < count:
            far = np.min([((points - c) ** 2).sum(1) for c in centers], axis=0)
            centers.append(points[int(np.argmax(far))])
        centers = np.array(centers)
        for _ in range(25):
            label = ((points[:, None] - centers[None]) ** 2).sum(2).argmin(1)
            moved = np.array([points[label == i].mean(0) if (label == i).any() else centers[i] for i in range(len(centers))])
            if np.allclose(moved, centers):
                break
            centers = moved
        return label, centers

    def _groups(self) -> dict:
        """Gegenstand -> {form, art (deren Bild gezeigt wird), legendary, species}."""
        groups, rest = {}, {}
        for s in self.species:
            if s.id in VANILLA:
                s.group = VANILLA[s.id]
            elif not s.biome:
                s.group = f"kingdomsatwar:fish_{s.id}"
                groups[s.group] = {"form": s.form, "picture": s.id, "legendary": s.rarity == "LEGENDARY", "species": [s]}
            else:
                rest.setdefault("legend" if s.rarity == "LEGENDARY" else s.form, []).append(s)
        left = TOTAL - len(groups) - LEGENDS
        sizes = {form: len(members) for form, members in rest.items() if form != "legend"}
        # je Gestalt mindestens zwei Farben, der Rest nach Artenzahl
        share = (left - 2 * len(sizes)) / sum(sizes.values())
        counts = {form: 2 + int(size * share) for form, size in sizes.items()}
        for form in sorted(sizes, key=lambda f: (-(sizes[f] * share % 1), f))[:left - sum(counts.values())]:
            counts[form] += 1
        counts["legend"] = LEGENDS
        for form in sorted(rest):
            members = rest[form]
            points = np.array([self._look(s.id) for s in members])
            label, centers = self._cluster(points, min(counts[form], len(members)))
            clusters = sorted((np.flatnonzero(label == i) for i in range(len(centers))), key=lambda c: (-len(c), c[:1].tolist()))
            for number, chosen in enumerate((c for c in clusters if len(c)), 1):
                name = f"kingdomsatwar:fish_{form}_{number}"
                middle = points[chosen].mean(0)
                best = members[chosen[int(((points[chosen] - middle) ** 2).sum(1).argmin())]]
                groups[name] = {"form": form, "picture": best.id, "legendary": form == "legend", "species": [members[i] for i in chosen]}
                for i in chosen:
                    members[i].group = name
        return groups

    def names(self, group: dict) -> tuple:
        """Name des Gegenstands (deutsch, englisch): bei eigenen Arten der ihre, sonst der ihrer Gestalt."""
        if not group["species"][0].biome:
            return group["species"][0].de, group["species"][0].en
        return NAMES.get(group["form"]) or self.forms[group["form"]][0]

    # ---------------------------------------------------------------- Script-Tabelle
    def titles(self) -> str:
        """Wie jede Art heißt – für den Namen am Gegenstand, den Bedrock nicht übersetzt. Fast jeder deutsche Name ist aus Beiwort und Art zusammengesetzt (abyss_hammerhead: „Abgrund“ + „hammerhai“), und
        der englische steht schon in der Kennung: So werden aus 260.000 Zeichen 38.000. Zusammengesetzt wird in scripts/fishing/names.js genau wie hier (`made`); wo etwas anderes herauskäme, steht der
        Name ganz da."""
        names = {s.id: (polish(s.de, "de_DE"), polish(s.en, "en_US")) for s in self.species}
        splits = {key: [(key[:i], key[i + 1:]) for i, c in enumerate(key) if c == "_"] for key in names}      # die längste Art zuerst
        often = Counter(end for pairs in splits.values() for _, end in pairs)
        kinds, before = defaultdict(list), defaultdict(Counter)
        for key, pairs in splits.items():
            if pair := next((pair for pair in pairs if often[pair[1]] >= 6), None):
                kinds[pair[1]].append((pair[0], names[key][0]))
        ends = {}
        for end, found in kinds.items():
            tails = Counter(de.lower()[i:] for _, de in found for i in range(1, len(de)))
            if tail := max((tail for tail, n in tails.items() if n >= .9 * len(found)), key=len, default=""):
                ends[end] = tail
                before.update({start: before[start] + Counter([de[:-len(tail)]]) for start, de in found if de.lower().endswith(tail)})
        starts = {start: count.most_common(1)[0][0] for start, count in before.items()}

        def made(key):
            return next((starts[start] + ends[end] for start, end in splits[key] if start in starts and end in ends), None)
        tables = {"STARTS": starts, "ENDS": ends, "WHOLE": {key: de for key, (de, _) in names.items() if made(key) != de},
                  "ENGLISH": {key: en for key, (_, en) in names.items() if en != " ".join(word[:1].upper() + word[1:] for word in key.split("_"))}}
        return ("// Die Namen aller Fischarten – erzeugt von tools/kaw/fish.py, nicht von Hand ändern. Benutzt werden sie von fishing/names.js: STARTS (Beiwort) + ENDS (Art), sonst WHOLE; ENGLISH nur, wo die\n"
                "// Kennung es nicht schon sagt.\n"
                + "".join(f"export const {name} = {json.dumps(table, ensure_ascii=False, separators=(',', ':'))};\n" for name, table in tables.items()))

    def script(self) -> str:
        """Alle Arten als kompaktes Script-Modul: je Zeile eine Art, Aufzählungen als Zahlen."""
        biomes = sorted({s.biome for s in self.species if s.biome})
        groups = sorted({s.group for s in self.species})
        effects = sorted({b[0] for s in self.species for b in s.bites})
        rows = []
        for s in self.species:
            bites = " ".join(f"{effects.index(e)}:{sec}" + (f":{amp}" if amp else "") for e, sec, amp in s.bites)
            place = str(biomes.index(s.biome)) if s.biome else "+".join(str(HABITATS.index(h)) for h in s.habitats)
            rows.append(",".join([s.id, str(RARITIES.index(s.rarity)), str(s.low), str(s.high), str(round(s.difficulty * 100)), str(BEHAVIORS.index(s.behavior)),
                                  ("" if s.biome else "h") + place, s.media, str(CHAPTERS.index(s.chapter)), str(TIMES.index(s.time)), str(WEATHERS.index(s.weather)),
                                  str(SPECIALS.index(s.special)), bites, str(groups.index(s.group))]))

        def array(values):
            return "[" + ",".join(f'"{v}"' for v in values) + "]"
        return ("// Alle Fischarten der Java-Mod – erzeugt von tools/kaw/fish.py, nicht von Hand ändern. Benutzt wird es über items/fish.js.\n"
                "// Zeile: Kennung, Seltenheit, cm von, cm bis, Schwierigkeit (%), Verhalten, Biom (h: Lebensräume), Medien (W Wasser, L Lava, V Leere),\n"
                "// Kapitel, Zeit, Wetter, Besonderes, Wirkungen (Nummer:Sekunden:Stufe), Gegenstand\n"
                f"export const RARITIES = {array(r.lower() for r in RARITIES)};\n"
                f"export const BEHAVIORS = {array(b.lower() for b in BEHAVIORS)};\n"
                f"export const HABITATS = {array(h.lower() for h in HABITATS)};\n"
                f"export const CHAPTERS = {array(c.lower() for c in CHAPTERS)};\n"
                f"export const TIMES = {array(t.lower() for t in TIMES)};\n"
                f"export const WEATHERS = {array(w.lower() for w in WEATHERS)};\n"
                f"export const SPECIALS = {array(s.lower() for s in SPECIALS)};\n"
                f"export const EFFECTS = {array(effects)};\n"
                f"export const BIOMES = {array(biomes)};\n"
                f"export const ITEMS = {array(groups)};\n"
                "export const ROWS = `" + "\n".join(rows) + "`;\n")
