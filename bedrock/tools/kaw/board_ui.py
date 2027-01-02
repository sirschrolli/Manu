"""Fenster mit eigenem Aufbau, so wie sie in Java aussehen (client/**/…Screen.java) – das Werkzeug dafür; die Fenster selbst stehen in boards.py.

Die übrigen gezeichneten Fenster sind alle gleich gebaut: links Reihen, rechts Text (window_ui.py, paper_ui.py). Wer Java kennt, sieht dort Reiter, Karten, Balken, Gesichter und Münzen.
Ein `Board` ist eine solche Seite: ein gemalter Grund und darauf Plätze mit Namen. Jeder Platz ist ein Knopf des Formulars, bringt also einen Text und ein Bild mit; was fest dasteht, ist
gemalt oder ein fester Text. Vorn im Text steht, was man damit kann: §a drücken, §c nur ansehen, dahinter eine Ziffer für das Aussehen (§0 gewöhnlich, §1 hier steht der Controller, §3 gewählt).

    b = Board("stadt", "§w§0", parchment(ctx))
    b.words("stufe", 67, 58, 120, bold=…)              ein Text
    b.picture("gesicht", 14, 70, 24, 24)               ein Bild
    b.bar("fortschritt", 15, 70, 170, 7)               ein Balken: das Bild sagt die Farbe, der Text („k450“), wie viele Tausendstel fehlen
    b.knob("heuern", 150, 78, 52, 16, key="…")         ein Knopf aus Holz mit festem Wort; sein eigener Text ist dann der Hinweis unter der Maus
    b.zone("tipp", 14, 70, 178, 30)                    eine Fläche: unter der Maus ein Hinweis, auf Wunsch ein Klick

Das Script füllt die Plätze nach Namen (core/board.js); die Nummern dazu stehen in data/boards.js. Platz 0 ist nie zu sehen: Zeigt ein Gerät die Zeichnung nicht, stellt er auf die Listen um.
Java misst seine Fenster kleiner (320 x 210) und schreibt lange Wörter notfalls kleiner; unsere sind 400 x 246 groß, dafür passt dieselbe Schrift ohne Verkleinern hinein."""
import json

from PIL import Image, ImageDraw

from . import paper_ui
from .common import MOD
from .hero_ui import WINDOW, golden, mix, save

SPACE, HOME, ICONS = "kaw_brett", "textures/kaw/gui/brett", "textures/kaw/item"
#: Farben aus TownScreen.java: Schrift, Nebensächliches, gut, schlecht, warnend, Titel auf dem Tuch, Schrift daneben, Schrift auf Holz und auf stumpfem Holz
INK, MUTED, GOOD, BAD, WARN, GOLD, RIBBON, CREAM, DULL = (59, 38, 17), (122, 100, 72), (46, 107, 46), (168, 50, 36), (138, 106, 16), (242, 206, 107), (233, 221, 191), (243, 230, 196), (213, 204, 182)
CARD_BORDER, CARD_LIT, LINE = (194, 164, 114), (174, 138, 82), (188, 162, 116)
#: Farben der Balken (das Bild trägt den Glanz oben schon)
BARS = {"gruen": (94, 140, 58), "gold": (200, 154, 46), "kupfer": (176, 128, 42), "rot": (176, 69, 58), "braun": (150, 112, 62), "orange": (200, 112, 42), "gelb": (176, 144, 42), "blau": (70, 110, 180)}
CORNER = {"anchor_from": "top_left", "anchor_to": "top_left"}
WORD = {"binding_name": "#form_button_text", "binding_type": "collection", "binding_collection_name": "form_buttons", "binding_condition": "always"}
#: So breit ist ein Hinweis unter der Maus höchstens und wenigstens; kleiner wird keine Schrift (vom Sofa aus liest man sie sonst nicht mehr)
HINT, NARROW, SMALLEST = 176, 116, .8


def share(color) -> list:
    return [round(c / 255, 3) for c in color]


def when(rule: str) -> list:
    """Bindungen eines Bausteins, der nur unter einer Bedingung an den Text seines Knopfs zu sehen ist."""
    return [WORD, {"binding_type": "view", "binding_condition": "always", "source_property_name": rule, "target_property_name": "#visible"}]


FILLED = "(not (#form_button_text = ''))"
LIVE, STILL, PLAIN, CHOSEN = "(('%.3s' * #form_button_text) = '§a')", "(('%.3s' * #form_button_text) = '§c')", "(('%.6s' * #form_button_text) = '§c§0')", "(('%.6s' * #form_button_text) = '§c§3')"
UNCHOSEN = "(not (('%.6s' * #form_button_text) = '§c§3'))"
#: Ein Hinweis zeigt sich nur, wenn hinter den drei Zeichen vorn (neun Bytes) noch etwas steht
TOLD = "(not (('%.9s' * #form_button_text) = #form_button_text))"


# ------------------------------------------------------------------------------------------------------------ Bilder
def flat(w: int, h: int, edge, body, top=None, low=None) -> Image.Image:
    """Eine Fläche wie in Java gezeichnet: Rand, Füllung, helle Kante oben, dunkle unten."""
    image = Image.new("RGB", (w, h), edge)
    pen = ImageDraw.Draw(image)
    pen.rectangle((1, 1, w - 2, h - 2), fill=body)
    if top:
        pen.line((1, 1, w - 2, 1), fill=top)
    if low:
        pen.line((1, h - 2, w - 2, h - 2), fill=low)
    return image


#: Holzknopf, unter der Maus, stumpf (geht gerade nicht), gewählt (golden)
WOOD = {"holz": ((46, 29, 16), (116, 73, 42), (164, 116, 74), (74, 46, 24)), "holz_an": ((224, 176, 74), (142, 96, 56), (192, 144, 96), (74, 46, 24)),
        "holz_zu": ((46, 29, 16), (140, 130, 110), (164, 154, 134), (110, 102, 86)), "holz_gold": ((140, 95, 22), (232, 189, 82), (247, 220, 128), (200, 147, 44))}
#: … und dieselben vier im Nachtblau der Heldenfenster (sprites/hero/button*.png)
NIGHT = {"nacht": ((14, 11, 22), (46, 37, 78), (92, 76, 140), (28, 22, 50)), "nacht_an": ((242, 193, 78), (72, 58, 112), (132, 110, 184), (44, 34, 74)),
         "nacht_zu": ((14, 11, 22), (34, 29, 50), (52, 45, 72), (24, 20, 36)), "nacht_gold": ((140, 95, 22), (232, 189, 82), (247, 220, 128), (200, 147, 44))}


def parchment(ctx, cloth=True, size=WINDOW) -> Image.Image:
    """Der Grund der Pergamentfenster: Holzrahmen mit goldenen Ecken, oben das blaue Tuch."""
    parts, (wide, high), edge = paper_ui.sheet(ctx), size, paper_ui.EDGE
    image = paper_ui.stretched(parts["frame"], size, 12)
    image.paste(paper_ui.parchment(parts["paper"], (wide - 2 * edge, high - 2 * edge)), (edge, edge))
    if cloth:
        image.paste(paper_ui.stretched(parts["cloth"], (wide - 2 * edge, paper_ui.CLOTH), 6), (edge, edge))
        ImageDraw.Draw(image).line((edge, edge + paper_ui.CLOTH, wide - edge - 1, edge + paper_ui.CLOTH), fill=(150, 122, 78))
    return image


def night(size=WINDOW) -> Image.Image:
    """Der Grund der Heldenfenster: nachtblau mit goldenem Rand."""
    base, pen = golden(*size)
    pen.rectangle((6, 6, base.width - 7, base.height - 7), fill=(22, 17, 35))
    from .hero_ui import corners
    corners(pen)
    return base.resize(size, Image.BOX)


def blend(image: Image.Image, box: tuple, color: tuple, alpha: float) -> None:
    """Ein durchscheinendes Rechteck (links, oben, breit, hoch)."""
    x, y, w, h = box
    piece = image.crop((x, y, x + w, y + h))
    image.paste(Image.blend(piece, Image.new(image.mode, piece.size, color), alpha), (x, y))


# ------------------------------------------------------------------------------------------------------------ Eine Seite
class Board:
    """`dark`: ein Heldenfenster (nachtblau) – Knöpfe, Hinweise und Karten sehen dann anders aus. `made`: Bilder, die unterwegs entstehen (für alle Seiten zusammen)."""
    made: dict = {}
    #: Bilder in neun Teilen: Name -> Breite der Ecken
    sliced: dict = {}

    def __init__(self, name: str, mark: str, ground: Image.Image, dark=False, size=WINDOW):
        self.name, self.mark, self.image, self.dark, self.size = name, mark, ground, dark, size
        self.pen, self.at, self.controls, self.parts, self.loose = ImageDraw.Draw(ground), {"": 0}, [], {}, []
        self.shut = None                                                           # um so viel verschoben sitzt das Kreuz (ein Fenster, das schmaler ist als die Seite)
        self.crossed = True                                                        # mit Kreuz zum Schließen (die Frage beim Start will eine Antwort)
        self.under: list = []                                                      # was noch hinter dem Grund liegt (das Rad schwebt vor der verdunkelten Welt)
        self.night = set()                                                         # Plätze, deren Schrift auf dunklem Grund steht (Hinweise, Tuch, Knöpfe)
        self.ink = CREAM if dark else INK

    # ---------------------------------------------------------------------------------------------- Plätze
    def slot(self, name: str, night=None) -> int:
        """Die Nummer des Knopfs mit diesem Namen."""
        if night or night is None and self.dark:
            self.night.add(name)
        return self.at.setdefault(name, len(self.at))

    def cell(self, name: str, x, y, w, h, *controls, rule=None, night=None, layer=2, **more) -> dict:
        """Alles hierin liest denselben Knopf."""
        return {f"platz_{name}": {"type": "panel", "size": [w, h], **CORNER, "offset": [x, y], "layer": layer, "collection_index": self.slot(name, night), **({"bindings": when(rule)} if rule else {}),
                                  "controls": list(controls), **more}}

    def put(self, *cells) -> None:
        self.controls.extend(cells)

    def stack(self, name: str, x, y, size: list, rows: list, layer=3, flat=False) -> None:
        """Bausteine unter- oder nebeneinander (`flat`), jeder liest seinen eigenen Knopf, und was keinen Text hat, fällt weg. Ein eigener Zweig der Seite: Eine Sammlung in einer Sammlung hat hier
        noch niemand am Gerät gemessen."""
        self.loose.append({name: {"type": "stack_panel", "orientation": "horizontal" if flat else "vertical", "size": size, **CORNER, "offset": [x, y], "layer": layer + 1,
                                  "collection_name": "form_buttons", "controls": rows}})

    # ---------------------------------------------------------------------------------------------- Bausteine
    def label(self, w, *, x=0, y=0, color=None, scale=1, align="left", lines=0, shadow=False, layer=2, key=None, name="wort", middle=False, more=0) -> dict:
        """Ein Schriftfeld: der Text des Knopfs oder (`key`) ein fester. `lines`: höchstens so viele Zeilen, `middle`: in der Höhe mittig, `more`: Luft zwischen den Zeilen."""
        scale = max(scale, SMALLEST)
        spec = {"size": [w, "default"], "offset": [x, y], "color": share(color or self.ink), "layer": layer, **CORNER}
        if middle:
            spec.update({"anchor_from": "left_middle", "anchor_to": "left_middle"})
        if scale != 1:
            spec["font_scale_factor"] = scale
        if align != "left":
            spec["text_alignment"] = align
        if shadow:
            spec["shadow"] = True
        if more:
            spec["line_padding"] = more
        if lines:
            spec["max_size"] = [w, round(lines * (10 * scale + more) + .49)]
        return {name: {"type": "label", "text": key, **spec}} if key else {f"{name}@kaw_gitter.knopftext": spec}

    @staticmethod
    def art(w, h, x=0, y=0, layer=2, name="bild", **more) -> dict:
        """Das Bild des Knopfs."""
        return {f"{name}@kaw_gitter.knopfbild": {"size": [w, h], "offset": [x, y], "layer": layer, **more}}

    @staticmethod
    def still(texture: str, w, h, x=0, y=0, layer=1, name="grund", rule=None, **more) -> dict:
        """Ein festes Bild."""
        return {f"{name}@kaw_gitter.bild": {"size": [w, h], "offset": [x, y], "texture": texture, "layer": layer, **({"bindings": when(rule)} if rule else {}), **more}}

    @staticmethod
    def fixed(name: str, texture: str, w, h, x, y, layer=2) -> dict:
        """Ein festes Bild als eigener Baustein auf der Seite."""
        return {name: {"type": "image", "keep_ratio": False, "texture": texture, "size": [w, h], "offset": [x, y], "layer": layer, **CORNER}}

    def drawn(self, look: str, w: int, h: int, image=None) -> str:
        """Der Pfad eines kleinen Bilds in genau dieser Größe; beim ersten Mal wird es gemalt."""
        name = f"{look}_{w}x{h}"
        if name not in self.made:
            self.made[name] = image() if image else flat(w, h, *{**WOOD, **NIGHT}[look])
        return f"{HOME}/{name}"

    def hint(self, x, y, w, h, wide=HINT) -> dict:
        """Der Hinweis zu einer Fläche: neben ihr, wo mehr Platz ist; in der unteren Hälfte wächst er nach oben."""
        across, high = self.size
        right, left = across - 3 - (x + w + 3), x - 3 - 3
        side = right >= min(wide, NARROW) and (right >= left or right >= wide)
        room = right if side else left
        wide = min(wide, max(room, NARROW))
        out = w + 3 if side else -3 - wide
        if x + out < 3:
            out = 3 - x
        if x + out + wide > across - 3:
            out = across - 3 - wide - x
        corner = "bottom" if y + h / 2 > high * .55 else "top"
        return {f"hinweis@{SPACE}.{'nachthinweis' if self.dark else 'hinweis'}": {"size": [wide, "100%c + 11px"], "offset": [out, 0], "anchor_from": f"{corner}_left", "anchor_to": f"{corner}_left"}}

    def key(self, *hover, default=None, more=(), **options) -> dict:
        """Was man drücken kann (nur zu sehen, wenn der Text mit §a beginnt)."""
        looks = [{"default": default}] if default else []
        return {"an@kaw_gitter.taste": {"layer": 3, **({"default_control": "default"} if default else {}), **options,
                                        "controls": [*looks, {"hover": {"type": "panel", "size": ["100%", "100%"], "controls": list(hover)}}, *more]}}

    @staticmethod
    def look(*hover, name="aus", rule=None) -> dict:
        """Was nur Auskunft gibt."""
        return {f"{name}@kaw_gitter.schautaste": {"layer": 3, "controls": [{"hover": {"type": "panel", "size": ["100%", "100%"], "controls": list(hover)}}]}}

    # ---------------------------------------------------------------------------------------------- Gemaltes
    def line(self, x, y, w, h=1) -> None:
        self.pen.rectangle((x, y, x + w - 1, y + h - 1), fill=(70, 56, 96) if self.dark else LINE)

    def card(self, x, y, w, h, border=True) -> None:
        """Ein leicht aufgehelltes Feld mit dünnem Rand."""
        blend(self.image, (x, y, w, h), (78, 64, 116) if self.dark else (255, 246, 220), .22 if self.dark else .3)
        if border:
            self.pen.rectangle((x, y, x + w - 1, y + h - 1), outline=(70, 58, 102) if self.dark else CARD_BORDER)

    def strip(self, x, y, w, h, strength=.18) -> None:
        """Ein Streifen, damit das Auge in seiner Zeile bleibt."""
        blend(self.image, (x, y, w, h), (90, 76, 130) if self.dark else (255, 246, 220), strength)

    def gutter(self, x, y, w, h) -> None:
        """Die leere Rinne eines Balkens."""
        edge, body = ((12, 9, 20), (38, 31, 58)) if self.dark else ((140, 118, 80), (201, 180, 138))
        self.pen.rectangle((x, y, x + w - 1, y + h - 1), fill=edge)
        self.pen.rectangle((x + 1, y + 1, x + w - 2, y + h - 2), fill=body)

    def pasted(self, image: Image.Image, x, y, size=None) -> None:
        image = image.convert("RGBA")
        if size and image.size != size:
            image = image.resize(size, Image.NEAREST if image.width <= size[0] else Image.LANCZOS)
        self.image.paste(image, (x, y), image)

    def backed(self) -> None:
        """Hinter das weiße Kreuz zum Schließen kommt ein kleiner Knopf aus Holz: Auf hellem Papier sähe man es kaum. (Erst aufrufen, wenn `shut` feststeht)"""
        across, down = self.shut or (0, 0)
        self.pasted(flat(15, 15, *WOOD["holz"]), self.size[0] - 21 + across, 6 + down)

    def said(self, key: str, x, y, w, name=None, layer=2, **style) -> None:
        """Ein fester Text."""
        self.put({f"{name or key.rsplit('.', 1)[-1]}_{len(self.controls)}": next(iter(self.label(w, x=x, y=y, key=key, layer=layer, **style).values()))})

    # ---------------------------------------------------------------------------------------------- Plätze mit einem Zweck
    def words(self, name, x, y, w, *, night=None, high=10, **style) -> None:
        self.put(self.cell(name, x, y, w, high, self.label("100%", **style), night=night))

    def picture(self, name, x, y, w, h, layer=2, **more) -> None:
        self.put(self.cell(name, x, y, w, h, self.art(w, h, layer=1, **more), layer=layer))

    def bar(self, name, x, y, w, h, gutter=True) -> None:
        if gutter:
            self.gutter(x, y, w, h)
        self.put(self.cell(name, x + 1, y + 1, w - 2, h - 2, {f"balken@{SPACE}.balken": {}}))

    def zone_parts(self, x, y, w, h, look="glanz", wide=HINT, press=True) -> list:
        """Was eine Fläche tut: unter der Maus ein Glanz, daneben ihr Hinweis."""
        lit = [self.still(self.drawn(look, w, h, lambda: gleam(w, h, look, self.dark)), "100%", "100%", layer=1, name="glanz")] if look else []
        tip = [self.hint(x, y, w, h, wide)] if wide else []
        return [*([self.key(*lit, *tip)] if press else []), self.look(*tip)]

    def zone(self, name, x, y, w, h, *, look="glanz", wide=HINT, press=True, layer=4) -> None:
        self.put(self.cell(name, x, y, w, h, *self.zone_parts(x, y, w, h, look, wide, press), night=True, layer=layer))

    def knob_parts(self, x, y, w, h, *, key=None, icon=None, picture=None, wide=0, gold=False, wood=None, scale=1, color=None, pad=2) -> list:
        """Ein Knopf: Holz (oder Nachtblau), unter der Maus mit goldenem Rand, stumpf, wenn es gerade nicht geht. `key`: festes Wort (dann ist sein Text der Hinweis), `icon`: festes Bild
        (Pfad, Größe), `picture`: Größe des Bilds vom Knopf selbst."""
        wood = wood or ("nacht" if self.dark else "holz")
        tip = [self.hint(x, y, w, h, wide)] if wide else []
        parts = [self.key(self.fixed("holz", self.drawn(f"{wood}_an", w, h), "100%", "100%", 0, 0, 1), *tip, default=self.fixed("", self.drawn(wood, w, h), "100%", "100%", 0, 0, 1)[""]),
                 self.still(self.drawn(f"{wood}_zu", w, h), "100%", "100%", layer=1, name="zu", rule=PLAIN)]
        if gold:
            parts.append(self.still(self.drawn(f"{wood}_gold", w, h), "100%", "100%", layer=1, name="gold", rule=CHOSEN))
        if tip:
            parts.append(self.look(*tip))
        left = 0
        if icon or picture:
            side = icon[1] if icon else picture
            alone = not key and (icon or wide)
            left = 0 if alone else side + 2
            spot = {"anchor_from": "center", "anchor_to": "center"} if alone else {"anchor_from": "left_middle", "anchor_to": "left_middle"}
            parts.append(self.still(icon[0], side, side, 0 if alone else 3, 0, 5, "zeichen", **spot) if icon else self.art(side, side, 0 if alone else 3, 0, 5, "zeichen", **spot))
        if key or not wide and not (icon and picture):
            word = lambda name, tone, **more: self.label(f"100% - {2 * pad + left}px", x=pad + left, key=key, color=tone, align="center", layer=6, middle=True, scale=scale, lines=1, name=name, **more)
            parts.append(word("wort", color or CREAM, shadow=True))
            if gold:                                                               # auf Gold steht dunkle Schrift
                for one, rule in ((parts.pop(), UNCHOSEN), (word("wahl", INK), CHOSEN)):
                    (name, spec), = one.items()
                    parts.append({name: {**spec, "bindings": when(rule)}})
        return parts

    def knob(self, name, x, y, w, h, *, layer=6, **style) -> None:
        self.put(self.cell(name, x, y, w, h, *self.knob_parts(x, y, w, h, **style), rule=FILLED, night=True, layer=layer))

    # ---------------------------------------------------------------------------------------------- Kopf und Reiter
    def head(self, icon=None, picture=False, right="rechts", extra=(), title=None) -> None:
        """Das Tuch: links ein Bild (fest oder vom Script), daneben der Titel und kleine Knöpfe dahinter, rechts eine Angabe, das Kreuz und davor ein Pfeil zurück (nur, wenn man woher kam)."""
        if icon:
            self.put(self.fixed("kopfbild", icon, 16, 16, 11, 8, 3))
        if picture:
            self.pen.rectangle((10, 7, 27, 24), fill=(13, 21, 51))
            self.put(self.cell("kopfbild", 11, 8, 16, 16, self.art(16, 16), layer=3))
        row = [{"titel": {"type": "panel", "size": ["100%c", 16], "controls": [{"wort": {
            "type": "label", "layer": 1, "text": "#title_text", "localize": False, "color": share(GOLD), "shadow": True, "size": ["default", 10], "anchor_from": "left_middle", "anchor_to": "left_middle",
            "bindings": [{"binding_name": "#title_text", "binding_condition": "always"}]}}]}}]
        for name, w, parts in extra:
            row.append({f"dazu_{name}": {"type": "panel", "size": [w, 16], "collection_index": self.slot(name, True), "bindings": when(FILLED), "controls": parts}})
        self.stack("titelzeile", 32, 8, ["100%c", 16], row, 5, flat=True)
        if right:
            self.words(right, 200, 11, 156 if self.size[0] == WINDOW[0] else self.size[0] - 244, color=RIBBON, align="right", shadow=True, night=True, lines=1)
        self.way(self.size[0] - 41, 7)

    def way(self, x, y) -> None:
        """Zurück, wenn dieses Fenster aus einem anderen kam (Q drückt es auch)."""
        self.put(self.cell("zurueck", x, y, 18, 18, self.key(
            self.still("textures/kaw/gui/fenster/papier_drauf", 18, 18, layer=1), **{"$kuerzel": "button.menu_inventory_drop", "$ohne_kuerzel": False}),
            self.still("textures/kaw/gui/fenster/zurueck", 14, 14, 2, 2, 2, "pfeil"), rule=LIVE, night=True, layer=6))

    def tabs(self, x, y, w, h, entries) -> None:
        """Reiter wie in Java: Der gewählte ist breit, mit Bild und Namen, die anderen zeigen nur ihr Bild (der Name erscheint unter der Maus). `entries`: (Name, Bild, Textschlüssel). Ein Reiter
        ohne Text fehlt, und die übrigen rücken zusammen."""
        row, small = [], 26
        for name, icon, key in entries:
            index = self.slot(f"reiter_{name}", True)
            tag = lambda look: self.fixed("", self.drawn(look, small, h, lambda: tab(small, h, look)), small, h, 0, 0, 1)[""]
            row.append({f"klein_{name}": {"type": "panel", "size": [small + 2, h], "collection_index": index, "bindings": when(LIVE), "controls": [
                {"taste": {"type": "panel", "size": [small, h], **CORNER, "controls": [
                    self.key({"glanz": tag("reiter_an")}, {f"name@{SPACE}.reitername": {"offset": [0, h + 2]}}, default=tag("reiter")),
                    self.still(icon, 14, 14, 0, 0, 5, "zeichen", anchor_from="center", anchor_to="center")]}}]}})
            row.append({f"gross_{name}": {"type": "panel", "size": ["fill", h], "collection_index": index, "bindings": when(STILL), "controls": [
                {"blatt": {"type": "panel", "size": ["100% - 2px", h], **CORNER, "controls": [
                    self.still(f"{HOME}/reiter_gewaehlt", "100%", "100%", layer=1),
                    {"mitte": {"type": "stack_panel", "orientation": "horizontal", "size": ["100%c", h], "layer": 2, "controls": [
                        {"zeichen": {"type": "panel", "size": [16, h], "controls": [self.still(icon, 13, 13, 0, 0, 1, "bild", anchor_from="left_middle", anchor_to="left_middle")]}},
                        {"name": {"type": "panel", "size": ["100%c", h], "controls": [{"wort": {
                            "type": "label", "text": key, "color": share(INK), "size": ["default", 10], "layer": 1, "anchor_from": "left_middle", "anchor_to": "left_middle"}}]}}]}}]}}]}})
        self.stack("reiter", x, y, [w + 2, h], row, 7, flat=True)

    # ---------------------------------------------------------------------------------------------- Rollen
    def scroll(self, name, x, y, w, h, rows: list, scale=None) -> None:
        """Ein Feld zum Rollen. `rows`: Bausteine untereinander (jeder ein Wörterbuch mit einem Namen); leere fallen zusammen."""
        self.parts[f"{self.name}_{name}"] = {"type": "stack_panel", "orientation": "vertical", "size": ["100% - 4px", "100%c"], **CORNER, "collection_name": "form_buttons", "controls": rows}
        # (dieselben Maße wie in window_ui.SCROLL: So läuft es auf seiner PS5)
        self.loose.append({f"rolle_{name}@common.scrolling_panel": {
            "$show_background": False, "$scroll_size": [5, "100% - 4px"], "$scrolling_pane_size": ["100% - 4px", "100% - 2px"], "$scrolling_pane_offset": [2, 0], "$scroll_bar_right_padding_size": [0, 0],
            **CORNER, "size": [w, h], "offset": [x, y], "layer": 4, "$scrolling_content": f"{SPACE}.{self.name}_{name}"}})

    def notice(self, y: int, x=20, w=0) -> None:
        """Unten im Fenster (oder rechts im Tuch), was eben geschah (grün) oder warum nicht (rot): eine Zeile, die wie in Java nach ein paar Sekunden verblasst."""
        fades = {"alpha": f"@{SPACE}.bleibt"}
        (word, text), = self.label("100% - 8px", x=4, color=CREAM, align="center", layer=2, middle=True, lines=1).items()
        self.loose.append({"meldung": {"type": "collection_panel", "size": [w or self.size[0] - 40, 15], **CORNER, "offset": [x, y], "layer": 30, "collection_name": "form_buttons", "controls": [
            {"zeile": {"type": "panel", "size": ["100%", "100%"], "collection_index": self.slot("meldung", True), "bindings": when(FILLED), "controls": [
                self.still(self.drawn("meldung_gut", 40, 15, lambda: flat(40, 15, (111, 163, 95), (30, 58, 30))), "100%", "100%", layer=1, name="gut", rule=PLAIN, **fades),
                self.still(self.drawn("meldung_schlecht", 40, 15, lambda: flat(40, 15, (208, 112, 79), (74, 22, 18))), "100%", "100%", layer=1, name="schlecht", rule="(('%.6s' * #form_button_text) = '§c§4')", **fades),
                {word: {**text, **fades}}]}}]}})
        self.sliced.update({"meldung_gut_40x15": 1, "meldung_schlecht_40x15": 1})

    def page(self) -> dict:
        return {"type": "panel", "size": list(self.size), "controls": [
            *self.under, {"grund@kaw_gitter.bild": {"size": ["100%", "100%"], "texture": f"{HOME}/{self.name}", "layer": 1 if self.under else 0}},
            *([{"schliessen@kaw_gitter.schliessen": {"layer": 24, **({"offset": self.shut} if self.shut else {})}}] if self.crossed else []), {"ruhe@kaw_gitter.ruhe": {"layer": 1}},
            {"plaetze": {"type": "collection_panel", "size": ["100%", "100%"], "collection_name": "form_buttons", "layer": 1, "controls": self.controls}}, *self.loose]}


def gleam(w: int, h: int, look: str, dark: bool) -> Image.Image:
    """Der Schein über einer Karte, auf der die Maus steht."""
    image = Image.new("RGBA", (w, h), (176, 150, 255, 46) if dark else (255, 243, 207, 84))
    ImageDraw.Draw(image).rectangle((0, 0, w - 1, h - 1), outline=(242, 193, 78, 255) if dark else (*CARD_LIT, 255))
    return image


def tab(w: int, h: int, look: str) -> Image.Image:
    fill, edge = ((227, 206, 158) if look == "reiter_an" else (214, 191, 140)), (156, 127, 82)
    image = Image.new("RGB", (w, h), fill)
    ImageDraw.Draw(image).rectangle((0, 0, w - 1, h - 1), outline=edge)
    return image


# ------------------------------------------------------------------------------------------------------------ Was alle brauchen
def shared(ctx) -> None:
    for style, name in (("parchment", "hinweis"), ("hero", "nachthinweis")):
        load = lambda part: Image.open(ctx.source(f"assets/{MOD}/textures/gui/sprites/tooltip/{style}_{part}.png")).convert("RGBA")
        image = load("background")
        image.alpha_composite(load("frame"))
        image = image.crop((8, 8, 92, 92))
        solid = Image.new("RGBA", image.size, (42, 27, 14, 255) if style == "parchment" else (20, 16, 32, 255))      # (in Java schimmert ein wenig durch; hier stünde dann fremde Schrift dahinter)
        solid.putalpha(image.getchannel("A").point(lambda a: 255 if a > 200 else a))
        solid.alpha_composite(image)
        save(ctx, name, solid, HOME)
        ctx.write("rp", f"{HOME}/{name}.json", {"nineslice_size": 5, "base_size": list(solid.size)})
    chosen = Image.new("RGB", (24, 19), (241, 226, 188))
    pen = ImageDraw.Draw(chosen)
    pen.rectangle((0, 0, 23, 18), outline=(138, 106, 62))
    pen.line((1, 1, 22, 1), fill=(255, 246, 218))
    pen.line((1, 18, 22, 18), fill=(241, 226, 188))
    save(ctx, "reiter_gewaehlt", chosen, HOME)
    ctx.write("rp", f"{HOME}/reiter_gewaehlt.json", {"nineslice_size": 3, "base_size": list(chosen.size)})
    for name, color in BARS.items():
        image = Image.new("RGB", (8, 6), color)
        ImageDraw.Draw(image).line((0, 0, 7, 0), fill=tuple(min(255, c + 50) for c in color))
        save(ctx, f"balken_{name}", image, HOME)


def parts() -> dict:
    """Bausteine, die alle Seiten teilen."""
    tip = lambda texture: {"type": "image", "keep_ratio": False, "texture": f"{HOME}/{texture}", "layer": 40, "bindings": when(TOLD), "controls": [
        {"text@kaw_gitter.knopftext": {"size": ["100% - 12px", "default"], "offset": [6, 5], "layer": 1, "color": [1, 1, 1], **CORNER}}]}
    return {
        # eine Meldung steht vier Sekunden da und verblasst dann
        "bleibt": {"anim_type": "alpha", "easing": "linear", "duration": 4, "from": 1.0, "to": 1.0, "next": f"@{SPACE}.verblasst"},
        "verblasst": {"anim_type": "alpha", "easing": "in_quad", "duration": 0.7, "from": 1.0, "to": 0.0},
        "hinweis": tip("hinweis"), "nachthinweis": tip("nachthinweis"),
        # der Name eines Reiters: so breit wie sein Text
        "reitername": {"type": "image", "keep_ratio": False, "texture": f"{HOME}/hinweis", "size": ["100%c + 12px", 18], "layer": 40, **CORNER, "controls": [
            {"text@kaw_gitter.knopftext": {"size": ["default", 10], "layer": 1, "color": [1, 1, 1], "anchor_from": "center", "anchor_to": "center"}}]},
        # ein Balken: Farbe aus dem Bild, der Text sagt in Tausendsteln, was fehlt („k450“)
        "balken": {"type": "image", "keep_ratio": False, "size": ["100%", "100%"], "layer": 1, "clip_direction": "left", "clip_pixelperfect": False, "bindings": [
            {"binding_name": "#form_button_texture", "binding_name_override": "#texture", "binding_type": "collection", "binding_collection_name": "form_buttons", "binding_condition": "always"},
            {"binding_name": "#form_button_texture_file_system", "binding_name_override": "#texture_file_system", "binding_type": "collection", "binding_collection_name": "form_buttons",
             "binding_condition": "always"},
            WORD, {"binding_type": "view", "binding_condition": "always", "source_property_name": "(.001 * (#form_button_text - 'k'))", "target_property_name": "#clip_ratio"},
            {"binding_type": "view", "binding_condition": "always", "source_property_name": "(not ((#texture = '') or (#texture = 'loading')))", "target_property_name": "#visible"}]},
    }


BOARDS: list = []


def build(ctx) -> None:
    """Malt alle Seiten und schreibt rp/ui/kaw_brett.json und data/boards.js."""
    from . import boards
    Board.made.clear()
    shared(ctx)
    BOARDS[:] = boards.every(ctx)
    screen = {"namespace": SPACE, **parts()}
    for board in BOARDS:
        save(ctx, board.name, board.image, HOME)
        screen.update(board.parts)
        screen[board.name] = board.page()
    for name, image in Board.made.items():
        save(ctx, name, image, HOME)
        if name in Board.sliced:
            ctx.write("rp", f"{HOME}/{name}.json", {"nineslice_size": Board.sliced[name], "base_size": list(image.size)})
    ctx.write("rp", f"ui/{SPACE}.json", screen)
    table = {board.name: {"mark": board.mark, "at": {name: i for name, i in board.at.items() if name}, "night": sorted(board.at[name] for name in board.night), "count": len(board.at)} for board in BOARDS}
    ctx.write("bp", "scripts/data/boards.js", "// Die Plätze der Fenster mit eigenem Aufbau (rp/ui/kaw_brett.json) – erzeugt von tools/kaw/board_ui.py, nicht von Hand ändern.\n"
              "// `mark`: das Kennzeichen der Seite, `at`: Name des Platzes -> Nummer des Knopfs, `night`: Plätze mit Schrift auf dunklem Grund\n"
              f"export const BOARDS = {json.dumps(table, ensure_ascii=False)};\n" + boards.table(ctx))


def pages() -> dict:
    """Kennzeichen -> Baustein, für die Wurzel (window_ui.pages)."""
    return {board.mark: f"{SPACE}.{board.name}" for board in BOARDS}


def marks() -> dict:
    """Name -> Kennzeichen, für PAGES in data/windows.js."""
    return {f"board_{board.name}": board.mark for board in BOARDS}


__all__ = ["Board", "BARS", "CORNER", "GOLD", "MUTED", "INK", "GOOD", "BAD", "WARN", "RIBBON", "CREAM", "HOME", "ICONS", "FILLED", "LIVE", "STILL", "mix", "night", "parchment", "share", "when"]
