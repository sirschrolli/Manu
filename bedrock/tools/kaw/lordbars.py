"""Die Leisten der Herrscher (seit 2.0), aus den Bildern der Java-Mod: Wappenschild und Krone, hinter dem Medaillon gekreuzte Waffen, unter dem Balken zwei schmale Fenster für
die Standfestigkeit (sie laufen zum Schild hin leer; sind sie leer, taumelt er), und in der zweiten Phase ein zweites Bildnis ohne die gebrochene Rüstung.

Die vier großen Reiche haben je ein fertiges Bild (textures/gui/boss_bar/ruler_<name>.png), auch ihr Name ist gemalt wie bei jedem Boss. Die der kleineren setzt Java beim Spielen
zusammen (LordBars.java): ein Rahmen je Kampfart, darin die Farben des Reichs, sein Wappen im Schild, die Krone seines Rangs und sein Kopf. Das Gerät kann nichts zusammensetzen,
also gibt es hier je Kampfart und Burgentwurf einen Bogen. Die Krone bleibt ein eigenes Bild (`krone_<Buchstabe>`), der Kopf kommt erst dazu, wenn die Gestalten fertig sind
(reichskampf.py, `heads`), und den Namen schreibt das Gerät auf ein leeres Band („frei“ in bossbars.py). Woraus er besteht – Titel, Vorname, Beiname –, steht für das Script in
data/rulers.js (`words`)."""
import json

import numpy as np
from PIL import Image

from . import heraldry

W, H, BAR = 240, 44, (48, 18, 182, 9)
#: Titel und Beinamen, wie Java sie zusammensetzt (realm.kingdomsatwar.ruler_name: Titel, Vorname, Beiname)
KINDS = ("kingdom", "duchy", "principality", "county", "march", "barony")
EPITHETS = ("black", "bold", "cunning", "fair", "generous", "great", "grim", "iron", "just", "lame", "mild", "old", "pious", "proud", "quiet", "red", "splendid", "stern", "wise", "young")
#: Reich -> sein Herrscher; die vier Kampfarten der übrigen, jede mit ihrem Metall (welcher Satz aus reiche.SETS); die Ränge in der Reihenfolge ihrer Kronen
GREAT = {"eisenmark": "harald", "rabenstein": "morwen", "dornfels": "kasimir", "silberau": "ansgar"}
STYLES = {"knight": 0, "brute": 1, "fencer": 3, "fox": 2}
RANKS = ("barony", "county", "march", "principality", "duchy", "kingdom")
BREAK = 0.5
#: Mitte des Medaillons; Krone, Wappenschild und Rückseite auf dem Rahmen (links, oben, breit, hoch)
MIDDLE = (21, 22)
CROWN_AT, SHIELD_AT, BACK_AT = (MIDDLE[0] - 10, 0, 19, 10), (BAR[0] + BAR[2] // 2 - 8, H - 15, 17, 15), (-15, -8, 274, 60)
#: Fenster der Standfestigkeit: links und rechts vom Schild
POISE_AT = [(BAR[0] + BAR[2] // 2 + x, BAR[1] + BAR[3] + 5, 46, 3) for x in (-11 - 46, 11)]
#: Was es auf dem Bogen eines Herrschers mehr gibt als auf dem eines Bosses (die Bogen sind dafür höher)
HIGH = 432
BACK, FACE, SHIELD, POISE, WEAK, DARK, WHITE = (0, 372, 274, 60), (350, 76, 96, 96), (450, 76, 51, 45), (280, 374, 92, 3), (280, 380, 92, 3), (280, 386, 46, 3), (280, 392, 46, 3)


def entries() -> dict:
    """Leiste -> { herrscher, entwurf, phases, frei } – die Farbe kommt mit `tinted` dazu, sie steht erst im Wappen."""
    from .reiche import DESIGNS
    out = {realm: {"herrscher": name, "phases": [BREAK]} for realm, name in GREAT.items()}
    out.update({f"{style}_{k}": {"herrscher": style, "entwurf": design, "phases": [BREAK], "frei": True} for style in STYLES for k, design in enumerate(DESIGNS)})
    return out


def words(ctx) -> dict:
    """Sprache -> { "kingdom.m": "König", …, "bold.f": "die Kühne", … }."""
    out = {}
    for lang, code in (("d", "de_DE"), ("e", "en_US")):
        out[lang] = {f"{name}.{sex}": ctx.name(f"realm.kingdomsatwar.{what}.{name}.{sex}", code) or "" for what, names in (("title", KINDS), ("epithet", EPITHETS)) for name in names for sex in "mf"}
    return out


class Paint:
    """Setzt die Leisten der kleineren Herrscher zusammen (LordBars.frame)."""

    def __init__(self, ctx):
        from .reiche import SETS, designs
        from .reichskleider import arms, dye, fine
        self.ctx, self.sets, self.info, self.dye, self.fine = ctx, SETS, designs(ctx), dye, fine
        self.data = json.loads(ctx.source("assets/kingdomsatwar/ruler/lords.json").read_text(encoding="utf-8"))
        emblems, coats = heraldry.Emblems(ctx), heraldry.coats(ctx)
        self.cloth = {design: arms(self.data, emblems, coats[design], own["field"]) for design, own in self.info.items() if design in coats}
        self.parts = {}

    def bright(self, design) -> str:
        """Die kräftigste Farbe des Wappens: lieber bunt als schwarz oder weiß (LordTraits.brightDye)."""
        own = [self.dye(self.data, self.info[design][k]) for k in ("field", "charge", "accent")]
        return next((c for c in own if c not in ("black", "white")), "black" if own[:2] == ["black", "black"] else "white")

    def tone(self, design, at) -> int:
        ramp = self.data["ramps"]["field"][self.bright(design)]
        return int(ramp[int(at * (len(ramp) - 1) + 0.5)][1:], 16)

    def ramps(self, style, design) -> np.ndarray:
        data, kit = self.data, self.sets[STYLES[style]]
        chosen = {**kit, **{k: self.dye(data, self.info[design][v]) for k, v in (("field", "field"), ("charge", "charge"), ("border", "accent"))}}
        out = []
        for key in data["keys"]:
            kind = data["choices"].get(key)
            out.append(data["ramps"][kind][chosen[key]] if kind else data["fixed"][key])
        bright = data["ramps"]["field"][self.bright(design)]
        return np.stack([self.fine(r) for r in [*out, bright, data["fixed"]["under"] if self.bright(design) == "white" else bright]])

    def template(self, style, design) -> Image.Image:
        """Das Bild in der Aufteilung der Java-Leisten, ohne Kopf und ohne Krone."""
        if style not in self.parts:
            self.parts[style] = [np.array(Image.open(self.ctx.source(f"assets/kingdomsatwar/textures/gui/boss_bar/lord_{style}_{x}.png")).convert("RGBA")).astype(int) for x in "abc"]
        (a, b, c), ramps = self.parts[style], self.ramps(style, design)
        last = len(ramps) - 1
        add = lambda base, layer: np.clip(base + np.floor(ramps[np.minimum(layer[..., 0], last), layer[..., 1]] * layer[..., 2:3] / 255 + 0.5), 0, 255)  # noqa: E731
        out = add(add(c[..., :3], a), b)
        crest, cloth = (a[..., 0] == self.data["crest"]) & (a[..., 3] > 0), self.cloth[design]
        h, w = cloth.shape[:2]
        out[crest] = cloth[np.minimum(h - 1, b[..., 0][crest] * h >> 8), np.minimum(w - 1, a[..., 1][crest] * w >> 8), b[..., 1][crest]]
        out = np.dstack([out, a[..., 3]])
        out[a[..., 3] == 0] = 0
        return Image.fromarray(out.astype(np.uint8), "RGBA")


#: Was die Leisten eines Durchgangs gemeinsam brauchen
_paint = {}


def painter(ctx) -> Paint:
    if _paint.get("ctx") is not ctx:
        _paint.update(ctx=ctx, made=Paint(ctx))
    return _paint["made"]


def tinted(ctx, bars: dict, known: dict) -> None:
    """Trägt die Farbe des Namens nach und was um die Leiste schwebt (BossBarRenderer.lordMotes); `known`: was es in Java um jede gibt."""
    for bar, entry in bars.items():
        if "herrscher" not in entry:
            continue
        style, design = entry["herrscher"], entry.get("entwurf")
        if not design:
            entry.update(color=f"{known['#colors'][f'ruler_{style}']:06X}", teilchen=known[f"ruler_{style}"])
            continue
        make = painter(ctx)
        name, light, middle = (make.tone(design, at) for at in (1.0, 0.95, 0.6))
        gems = make.data["ramps"]["gem"][make.sets[STYLES[style]]["gem"]]
        gem = int(gems[int(0.75 * (len(gems) - 1) + 0.5)][1:], 16)
        entry["color"] = "".join(f"{round((name >> s & 255) + (255 - (name >> s & 255)) * 0.4):02X}" for s in (16, 8, 0))
        entry["teilchen"] = {"knight": [("GLITTER", 2.4, [light, middle, 0xF2F4F7]), ("DUST", 1.0, [0xCBD1D8, 0x79828E])],
                             "brute": [("DUST", 2.6, [0x99714C, 0x583A20, 0xC9C2AF]), ("EMBER", 1.4, [light, middle])],
                             "fencer": [("LEAF", 2.2, [light, middle]), ("GLITTER", 1.2, [gem, 0xFFFFFF])],
                             "fox": [("LEAF", 2.2, [0x74AD58, 0xC8782C, 0x3F7A3C]), ("SMOKE", 1.0, [0x9CA3AB, 0x5B6068])]}[style]


def template(ctx, entry) -> Image.Image:
    """Das Bild der Leiste in der Aufteilung der Java-Mod."""
    if "entwurf" in entry:
        return painter(ctx).template(entry["herrscher"], entry["entwurf"])
    return Image.open(ctx.source(f"assets/kingdomsatwar/textures/gui/boss_bar/ruler_{entry['herrscher']}.png")).convert("RGBA")


def portrait(face: Image.Image, frame: Image.Image) -> Image.Image:
    """Ein Bildnis so fein wie auf dem Bogen, davor die Krone, soweit sie im Rahmen gemalt ist und über seinen Kopf reicht."""
    face, crown = face.copy(), frame.crop((CROWN_AT[0], MIDDLE[1] - 16, CROWN_AT[0] + CROWN_AT[2], CROWN_AT[3]))
    k = face.width // 32
    face.alpha_composite(crown.resize((crown.width * k, crown.height * k), Image.Resampling.NEAREST), ((CROWN_AT[0] - (MIDDLE[0] - 16)) * k, 0))
    return face


def furnish(out: Image.Image, java: Image.Image, entry: dict, fine) -> None:
    """Legt auf den Bogen `out`, was nur ein Herrscher hat; `fine(Ausschnitt)` rechnet ein Bildnis auf die Größe des Bogens."""
    cut = lambda x, y, w, h: java.crop((x, y, x + w, y + h))  # noqa: E731
    back = Image.new("RGBA", BACK[2:])
    back.alpha_composite(cut(64, 196, 72, 60), (MIDDLE[0] - 36 - BACK_AT[0], MIDDLE[1] - 30 - BACK_AT[1]))
    back.alpha_composite(cut(140, 196, 28, 32), (BAR[0] + BAR[2] + 1 - BACK_AT[0], MIDDLE[1] - 16 - BACK_AT[1]))
    for x, y, w, h in POISE_AT:
        back.paste((14, 12, 16, 235), (x - BACK_AT[0], y - BACK_AT[1], x - BACK_AT[0] + w, y - BACK_AT[1] + h))
    out.paste(back, BACK[:2])
    fill = cut(64, 192, *POISE[2:])
    out.paste(fill, POISE[:2])
    weak = np.array(fill).astype(float)
    weak[..., :3] *= np.array([255, 190, 150]) / 255
    out.paste(Image.fromarray(weak.round().astype(np.uint8), "RGBA"), WEAK[:2])
    out.paste((14, 12, 16, 255), (*DARK[:2], DARK[0] + DARK[2], DARK[1] + DARK[3]))
    out.paste((255, 255, 255, 255), (*WHITE[:2], WHITE[0] + WHITE[2], WHITE[1] + WHITE[3]))
    if "entwurf" in entry:
        out.paste(cut(116, 130, *SHIELD[2:]), SHIELD[:2])
        return                                                             # (die Köpfe malt reichskampf.py)
    frame = cut(0, 0, W, H)
    out.paste(portrait(fine(cut(0, 192, 64, 64)), frame), FACE[:2])


def crowns(ctx) -> dict:
    """Buchstabe -> Krone: je Kampfart sechs, vom Baron bis zum König; leer sind „z“ (die großen vier: gemalt im Rahmen) und „o“ (kein Herrscher; eine Null läse das Gerät als Zahl)."""
    from .reiche import DESIGNS
    out = {}
    for i, style in enumerate(STYLES):
        image = painter(ctx).template(style, DESIGNS[4])
        for rank in range(len(RANKS)):
            out[crown(i, rank)] = image.crop((176, 128 + 10 * rank, 195, 138 + 10 * rank))
    return out | {letter: Image.new("RGBA", CROWN_AT[2:]) for letter in "oz"}


def crown(style: int, rank: int) -> str:
    return "abcdefghijklmnpqrstuvwxyz"[style * len(RANKS) + rank]
