"""Die Anzeigen am Bildschirm: der Briefkasten (rp/ui/kaw_post.json), die Karten der Geschichte, Meldungen, große Titel, der Gefallene, das Intro
(rp/ui/kaw_geschichte.json), Sanduhr und Schleier. Geschickt wird alles über scripts/core/screen.js; die Heldenleiste baut leiste.py aus denselben Bausteinen.

DER BRIEFKASTEN. Jedes Fach („kaw_post_NAME“) merkt sich die letzte Nachricht mit seinem Kennzeichen; `#p` ist ihr Inhalt. Gemerkt wird nur, solange die
Nachricht seine ist (`always_when_visible`): Mit `visibility_changed`, wie es überall empfohlen wird, übernähme das Fach im Augenblick des Wegsehens die
FREMDE nächste Nachricht (gemessen) – so gingen auf dem Realm die Herzen verloren. `kaw_post_z` ist der Zustand: eine Nachricht mit festen Stellen (STATE,
dieselbe Tabelle wie in screen.js), aus der die übrigen Fächer nur ihr Stück schneiden; ganz hinten steht ein Text.

RECHNEN AM BILDSCHIRM (alles gemessen, siehe jsonui.py): Was nach einer Rechnung mit einer Ziffer beginnt, wird zur Zahl – darum beginnt jeder Inhalt mit einem
Buchstaben oder einer Farbe. Hinter „))“ darf nichts mehr kommen, und davor geht nur EINE Rechnung: Aus „(not (0 < (… #p))))“ wird „0 < …“ ohne das „not“ –
darum `some` und `none` statt „nicht größer als null“, und Zahlen stehen vor dem Schnitt.

MEHRERE ZEILEN IN EINER NACHRICHT. Was zusammen erscheinen soll, kommt zusammen: Karten schicken alle Zeilen in einem Text. Jede Zeile hat trotzdem ihre eigene
Größe (`line`): Das Schriftfeld zeigt den ganzen Text, ein Rahmen schneidet alles außer seiner Zeile ab."""
from PIL import Image

STEP = 79          # nach Geschichte und Ereignissen: Der Vorrat kennt deren Bilder
STATE = [("kaw:held", 17), ("kaw:neu", 6), ("kaw:blut", 9), ("kaw:leben", 17), ("kaw:gold", 17), ("kaw:panzer", 17), ("kaw:weh", 6), ("kaw:magie", 48), ("kaw:zauber", 19), ("kaw:ritt", 13), ("kaw:evS", 8), ("kaw:evT", 12), ("kaw:dunV", 4), ("kaw:dunU", 6), ("kaw:dunZ", 10), ("kaw:szene", 4), ("kaw:tor", 2), ("kaw:stein", 5), ("kaw:vorrat", 2), ("kaw:wirk", 16)]
#: Fächer mit eigener Nachricht
BOXES = ["hudT", "karte", "titel", "toast", "wort", "intro", "boden", "gruppe", "hilfe", "kombo", "blick", "bald", "spielN", "spielZ", "stufe", "offen", "relikt"]
#: Stellen des Bildpfads vor dem Text einer Meldung (scripts/progress/toast.js) und der Talente eines Aufstiegs (scripts/hero/level.js)
ICON = 56
#: Vor allem, was kommt und geht, stehen zwei Zeichen (core/screen.js, `raise`): a^, b^, c^ oder d^. Eins allein genügte nicht: Abgezogen wird es überall im Text, nicht nur vorn
SIGN = 2
HEAD = sum(room for _, room in STATE)
#: Wo ein Stück des Zustands beginnt
START = {name: sum(room for _, room in STATE[:i]) for i, (name, _) in enumerate(STATE)}
BOXES += ["soldat", "warn", "leiste", "marken"]          # Soldat im Blick, Sonne, schlichte Leisten, Runen und Flüche an den Fächern (mitte.py)
GOLD, CREAM, WARM = [0.91, 0.76, 0.42], [0.97, 0.93, 0.83], [1.0, 0.9, 0.55]


# ------------------------------------------------------------------------------------------------------------ Rechnen
def cut(first: int, last: int) -> str:
    """Die Zeichen `first` bis `last` des Inhalts (#p). Nur als letztes in einem Ausdruck verwenden."""
    return f"(('%.{last}s' * #p) - ('%.{first}s' * #p))" if first else f"('%.{last}s' * #p)"


def rest(first: int) -> str:
    return f"(#p - ('%.{first}s' * #p))"


def some(first: int, last: int) -> str:
    """Steht dort eine Zahl über null?"""
    return f"(0 < {cut(first, last)})"


def none(first: int, last: int) -> str:
    return f"(1 > {cut(first, last)})"


def read(box: str, expression: str, target: str) -> dict:
    return {"binding_type": "view", "source_control_name": f"kaw_post_{box}", "source_property_name": expression, "target_property_name": target}


def own(expression: str, target: str) -> dict:
    return {"binding_type": "view", "source_property_name": expression, "target_property_name": target}


def filled(box: str, target: str = "#visible") -> dict:
    return read(box, "(not (#p = ''))", target)


# ------------------------------------------------------------------------------------------------------------ Bausteine
def at(corner: str, x=0, y=0) -> dict:
    return {"anchor_from": corner, "anchor_to": corner, "offset": [x, y]}


def picture(texture: str, size: list, layer: int, **more) -> dict:
    """Ein Bild, das sein Feld füllt (von Haus aus behielte es sein Seitenverhältnis und stünde klein in der Mitte)."""
    return {"type": "image", "texture": texture, "keep_ratio": False, "size": size, "layer": layer, **more}


def awake(part, blank: str = ""):
    """Für alles, was eine Fabrik erst im Spiel erzeugt: Seine Bindungen rechnen in jedem Bild. Sonst bekommt es seine Werte am Gerät erst mit der nächsten Nachricht, und bis
    dahin steht statt jedes Bildes ein magentafarbener Kasten da (Film des Nutzers vom 26.12.2026). `blank`: das leere Bild, das vor dem ersten Rechnen dasteht; ein Bild kann
    in seinem `property_bag` ein eigenes nennen."""
    if isinstance(part, list):
        return [awake(one, blank) for one in part]
    if not isinstance(part, dict):
        return part
    out = {key: one if key == "property_bag" else awake(one, blank) for key, one in part.items()}
    if "bindings" in out:
        out["bindings"] = [{"binding_condition": "always", **one} for one in out["bindings"]]
    if out.get("texture") == "#texture" and (empty := out.get("property_bag", {}).get("#texture", blank)):
        out["texture"] = empty
        out["property_bag"] = {**out.get("property_bag", {}), "#texture": empty}
    return out


def label(box: str, expression: str = "#p", scale: float = 1, **more) -> dict:
    return {"type": "label", "text": "#text", "localize": False, "shadow": True, "color": [1, 1, 1], "font_scale_factor": scale, "text_alignment": "center",
            "bindings": [read(box, expression, "#text")], **more}


def line(box: str, number: int, scale: float, layer: int, expression: str = "#p", rows=1, wide="92%", side="middle", color=(1, 1, 1), **more) -> dict:
    """Die Zeile `number` (ab 0) und `rows - 1` weitere, in eigener Größe. Davor darf keine Zeile so lang sein, dass sie in dieser Größe umbricht."""
    high = 10 * scale                                      # die Buchstaben beginnen erst einen Punkt unter dem Rand ihrer Zeile: so viel Luft bleibt zur Zeile davor
    return {"type": "panel", "clips_children": True, "size": ["100%", rows * high], "layer": layer, "controls": [{"text": label(
        box, expression, scale, layer=1, size=[wide, "default"], text_alignment="center" if side == "middle" else side, color=list(color),
        **at(f"top_{side}", {"left": 10, "right": -10}.get(side, 0), -number * high - (0.75 * scale if number else 0)))}], **more}


def shown(box: str, **more) -> dict:
    """Ein Feld, das nur da ist, solange in seinem Fach etwas steht."""
    return {"type": "panel", "visible": False, "size": ["100%", "100%"], "bindings": [filled(box)], **more}


def space(high) -> dict:
    return {"type": "panel", "size": ["100%", high]}


# ------------------------------------------------------------------------------------------------------------ Der Briefkasten
def post() -> dict:
    latch = {
        "type": "panel", "size": [1, 1], "property_bag": {"#x": "", "#kept": "", "#p": ""}, "bindings": [
            {"binding_name": "#hud_title_text_string", "binding_name_override": "#x", "binding_type": "global"},
            {"binding_name": "#hud_title_text_string", "binding_name_override": "#kept", "binding_type": "global", "binding_condition": "always_when_visible"},
            own("(not ((#x - $mark) = #x))", "#visible"), own("(#kept - $mark)", "#p")]}
    controls = [{"kaw_post_z@kaw_post.fach": {"$mark": "kaw:z"}}]
    for name, room in STATE:
        first = START[name]
        whole = first < START["kaw:evS"] or name in ("kaw:szene", "kaw:tor", "kaw:stein", "kaw:vorrat", "kaw:wirk")        # haben selbst feste Stellen: Die Punkte bleiben stehen
        controls.append({f"kaw_post_{name[4:]}": {"type": "panel", "size": [1, 1], "property_bag": {"#roh": "", "#p": ""}, "bindings": [
            read("z", cut(first, first + room), "#p" if whole else "#roh"), *([] if whole else [own("(#roh - '.')", "#p")])]}})
    controls += [{f"kaw_post_{name}@kaw_post.fach": {"$mark": f"kaw:{name}"}} for name in BOXES]
    return {
        "namespace": "kaw_post", "fach": latch, "post": {"type": "panel", "size": [1, 1], "controls": controls},
        # für die Anzeigen anderer Themen: `$fach` nennt das Fach, `$path` den Anfang des Bildpfads
        "text": {"type": "label", "text": "#text", "localize": False, "shadow": True, "color": [1, 1, 1], "layer": 5, "bindings": [
            {"binding_type": "view", "source_control_name": "$fach", "source_property_name": "#p", "target_property_name": "#text"}]},
        "bild": {"type": "image", "visible": False, "keep_ratio": False, "texture": "#texture", "bindings": [
            {"binding_type": "view", "source_control_name": "$fach", "source_property_name": "($path + #p)", "target_property_name": "#texture"},
            {"binding_type": "view", "source_control_name": "$fach", "source_property_name": "(not (#p = ''))", "target_property_name": "#visible"}]}}


# ------------------------------------------------------------------------------------------------------------ Karten und Meldungen
def marked(box: str, sign: str, target: str = "#visible") -> dict:
    """Beginnt die Nachricht mit diesem Zeichen?"""
    return read(box, f"({cut(0, 1)} = '{sign}')", target)


def staged(box: str, build, come: dict, go: dict, big: float) -> tuple:
    """Eine Karte, die kommt und geht wie in Java und die es in zwei Größen gibt. Ihr erstes Zeichen sagt es (core/screen.js, `raise`): a kommt und steht, b ebenso, aber `big`-mal
    so groß (für Fernseher und große Fenster); c und d sind dieselben im Gehen. Das Gerät bewegt nur, was neu entsteht (ANI-37) – darum hat jeder der vier Zustände
    seine Fabrik; solange das Zeichen bleibt, darf sich der Text darin ändern. `build(scale)` baut sie, `come` und `go` sind die Bewegungen."""
    parts, stages = {}, []
    for sign, scale, way in (("a", 1, come), ("b", big, come), ("c", 1, go), ("d", big, go)):
        name, own_way = f"{box}_{sign}", {}
        for i, (key, move) in enumerate(way.items()):
            move = {"duration": 0.5, "easing": "linear", **move(scale)} if callable(move) else {"duration": 0.5, "easing": "linear", **move}
            parts[f"{name}_zug{i}"] = {"anim_type": key, **move}
            own_way |= {"alpha": f"@kaw_geschichte.{name}_zug{i}", "propagate_alpha": True} if key == "alpha" else {"anims": [f"@kaw_geschichte.{name}_zug{i}"]}
        parts[name] = {**awake(build(scale), "textures/kaw/gui/veil/aus"), **own_way}
        stages.append({sign: {"type": "collection_panel", "size": ["100%", "100%"], "property_bag": {"#collection_length": 0}, "factory": {"name": f"kaw_{name}", "control_name": f"kaw_geschichte.{name}"},
                              "bindings": [marked(box, sign, "#da"), {**own("(1 * #da)", "#collection_length"), "binding_condition": "always"}]}})
    return {"type": "panel", "size": ["100%", "100%"], "controls": stages}, parts


def flowing(box: str, before: int, scale: float, first: int = SIGN, wide=360, color=(1, 1, 1), **more) -> dict:
    """Alles hinter den ersten `before` Zeilen, so hoch, wie es eben ist: Der Rahmen ist um diese Zeilen niedriger als der ganze Text und schneidet sie oben ab."""
    gone_ = 10 * scale * before
    return {"type": "panel", "size": ["100%", "100%c"], "layer": 1, "controls": [{"feld": {
        "type": "panel", "clips_children": True, "size": ["92%", f"100%c - {gone_:g}px"], "max_size": [wide * scale, 1000], **at("top_middle"), "controls": [
            {"text": label(box, rest(first), scale, layer=1, size=["100%", "default"], color=list(color), **at("top_middle", 0, -gone_ - 0.75 * scale))}]}}], **more}


def chapter() -> tuple:
    """Die Karte eines Kapitels wie in Java: „K A P I T E L  I“ zwischen zwei Zierlinien, der Titel, darunter schräg, was der Erzähler gerade sagt, und golden das Ziel
    (story/narrator.js; auch der Warteraum, story/start.js)."""
    def build(s):
        ornament = lambda side, x: {f"zier_{side}": picture(f"textures/kaw/gui/story_zier_{side}", [46 * s, 5 * s], 3, **at("center", x * s, 0))}  # noqa: E731
        label_ = {"type": "panel", "size": ["100%", 10 * s], "controls": [{"wort": line("karte", 0, s, 1, rest(SIGN), color=GOLD)}, ornament("links", -85), ornament("rechts", 85)]}
        return {"type": "panel", "size": ["100%", "100%cm"], "layer": 20, **at("top_middle", 0, "11%"), "controls": [
            {"band": picture("textures/kaw/gui/story_band", ["100%", f"100%sm + {34 * s:g}px"], 1)},
            {"zeilen": {"type": "stack_panel", "orientation": "vertical", "size": ["100%", "100%c"], "layer": 2, "controls": [
                {"kapitel": label_}, {"luft1": space(5 * s)}, {"titel": line("karte", 1, 2 * s, 1, rest(SIGN), color=CREAM)}, {"luft2": space(4 * s)}, {"worte": flowing("karte", 2, s, color=(0.85, 0.8, 0.72))}]}}]}
    return staged("karte", build, {"alpha": {"from": 0.0, "to": 1.0, "duration": 1.25}}, {"alpha": {"from": 1.0, "to": 0.0, "duration": 1.75}}, 2)


def subtitle() -> tuple:
    """Der Erzähler ohne Karte: schräg unten in der Mitte auf dunklem Grund, über allem, was sonst über der Schnellleiste steht (story/narrator.js)."""
    build = lambda s: {"type": "panel", "size": ["100%c", "100%c"], "layer": 13, **at("bottom_middle", 0, -128), "controls": [  # noqa: E731
        {"text": label("wort", rest(SIGN), s, layer=2, size=["default", "default"], color=[0.93, 0.89, 0.78], controls=[
            {"grund": picture("textures/ui/Black", [f"100% + {20 * s:g}px", f"100% + {10 * s:g}px"], -1, alpha=0.47)}])}]}
    return staged("wort", build, {"alpha": {"from": 0.0, "to": 1.0, "duration": 0.6}}, {"alpha": {"from": 1.0, "to": 0.0, "duration": 1.2}}, 2)


def headline() -> tuple:
    """Große Titel (core/text.js `title`): ein Boss, ein Aufstieg, eine Rettung. Steht über der Bildmitte, damit das Fadenkreuz frei bleibt."""
    build = lambda s: {"type": "panel", "size": ["100%", "100%cm"], "layer": 27, **at("center", 0, "-13%"), "controls": [  # noqa: E731
        {"band": picture("textures/kaw/gui/title_band", ["100%", f"100%sm + {30 * s:g}px"], 1)},
        {"zeilen": {"type": "stack_panel", "orientation": "vertical", "size": ["100%", "100%c"], "layer": 2, "controls": [
            {"oben": line("titel", 0, 2.5 * s, 1, rest(SIGN), wide="100%")}, {"luft": space(2 * s)}, {"unten": line("titel", 1, 1.25 * s, 1, rest(SIGN), rows=2)}]}}]}
    # (größer als 1,6-mal, und der längste Titel bräche auf dem Fernseher um)
    return staged("titel", build, {"alpha": {"from": 0.0, "to": 1.0, "duration": 0.35}}, {"alpha": {"from": 1.0, "to": 0.0, "duration": 0.5}}, 1.6)


#: Das Kärtchen für Fortschritte (storyart.py `card` malt es): breiter liefe es in den Balken eines Bosses, schmaler brauchten die längsten Titel eine vierte Zeile
CARD = [190, 36]


def message() -> tuple:
    """Das Kärtchen oben rechts (progress/toast.js): vorn der Bildpfad auf festen Stellen, dahinter zwei bis drei Zeilen. Es schiebt sich herein und hinaus wie in Java."""
    build = lambda s: {"type": "panel", "size": [CARD[0] * s, CARD[1] * s], "layer": 34, **at("top_right", -34, 38), "controls": [  # noqa: E731
        {"rahmen": picture("textures/kaw/gui/story_toast", ["100%", "100%"], 1)},
        {"bild": picture("#texture", [16 * s, 16 * s], 2, **at("left_middle", 8 * s, 0), bindings=[read("toast", cut(SIGN, SIGN + ICON), "#roh"), own("(#roh - '.')", "#texture")])},
        {"text": label("toast", rest(SIGN + ICON), s, layer=2, size=[(CARD[0] - 36) * s, "default"], text_alignment="left", **at("left_middle", 31 * s, 0))}]}
    slide = lambda out: lambda s: {"from": [CARD[0] * s + 8, 38] if not out else [-34, 38], "to": [-34, 38] if not out else [CARD[0] * s + 8, 38], "duration": 0.45, "easing": "out_cubic" if not out else "in_cubic"}  # noqa: E731
    return staged("toast", build, {"offset": slide(False)}, {"offset": slide(True)}, 1.5)


def fallen() -> dict:
    """Am Boden (story/downed.js): h1x0500 – hilft ihm jemand, und was daran noch fehlt (Tausendstel) –, dahinter Titel, Zeit, Rat."""
    seen = lambda yes: read("boden", some(1, 2) if yes else none(1, 2), "#visible")  # noqa: E731
    text = lambda number, scale, **more: line("boden", number, scale, 1, rest(7), **more)  # noqa: E731
    gauge = {"type": "panel", "visible": False, "size": [124, 10], **at("center"), "bindings": [seen(True)], "controls": [
        {"rahmen": picture("textures/kaw/gui/hero/hud/hilfe_rahmen", ["100%", "100%"], 1)},
        {"fuellung": picture("textures/kaw/gui/hero/hud/hilfe_fuellung", ["100% - 2px", 8], 2, clip_direction="left", clip_pixelperfect=False,
                             bindings=[read("boden", f"(.001 * {cut(3, 7)})", "#clip_ratio")])}]}
    return shown("boden", layer=14, controls=[
        {"zeilen": {"type": "stack_panel", "orientation": "vertical", "size": ["100%", "100%c"], "layer": 2, **at("top_middle", 0, "20%"), "controls": [
            {"titel": text(0, 2, color=[1.0, 0.55, 0.47])}, {"luft1": space(3)},
            {"mitte": {"type": "panel", "size": ["100%", 40], "controls": [{"zeit": text(1, 4, visible=False, bindings=[seen(False)])}, {"hilfe": gauge}]}},
            {"luft2": space(3)}, {"rat": text(2, 1, rows=3)}]}}])


def sized(box: str, small: list, large: list) -> list:
    """Dieselbe Anzeige in zwei Größen (core/screen.js, `large`): Beginnt die Nachricht mit k, ist die kleine zu sehen, bei g die große."""
    return [{name: {"type": "panel", "visible": False, "size": ["100%", "100%"], "layer": 2, "bindings": [marked(box, name[0])], "controls": controls}} for name, controls in (("klein", small), ("gross", large))]


def gaze() -> dict:
    """Was einer gerade ansieht (k10x0450, dahinter drei Zeilen; g statt k: für den Fernseher). Erste Ziffer: ein Sternbild im Fernrohr (events/stars.js) – Name,
    Segen, ein Faden, der sich füllt, Rat; bei einer 2 kennt er es schon, dann stehen Sterne am Faden. Zweite Ziffer: der Gefährte, dem ein Gefallener zusieht
    (dungeon/watch.js) – Name, seine zehn Herzen, die Tasten. Die Zahl sagt, was noch fehlt."""
    kind = lambda first, **more: {"type": "panel", "visible": False, "bindings": [read("blick", some(first, first + 1), "#visible")], **more}  # noqa: E731
    text = lambda number, scale, **more: line("blick", number, scale, 2, rest(8), **more)  # noqa: E731
    left_out = lambda texture, size, layer, **more: picture(texture, size, layer, clip_direction="left", clip_pixelperfect=False,  # noqa: E731
                                                            bindings=[read("blick", f"(.001 * {cut(4, 8)})", "#clip_ratio")], **more)

    def stars(s: float) -> dict:
        known = lambda x: picture("textures/kaw/gui/szene/funke", [13 * s, 13 * s], 1, visible=False, color=[1, 0.86, 0.45], **at("center", x * s, 0), bindings=[  # noqa: E731
            read("blick", cut(1, 2), "#n"), own("(#n = 2)", "#visible")])
        thread = {"type": "panel", "size": ["100%", 5 * s], "controls": [{"stern_links": known(-56)}, {"stern_rechts": known(56)}, {"faden": {
            "type": "panel", "visible": False, "size": [92 * s, 5 * s], "bindings": [read("blick", f"(1000 > {cut(4, 8)})", "#visible")], "controls": [
                {"rahmen": picture("textures/ui/Black", ["100%", "100%"], 1, alpha=0.55)}, {"fuellung": left_out("textures/kaw/gui/szene/weiss", [f"100% - {2 * s:g}px", 3 * s], 2, color=[0.82, 0.88, 1])}]}}]}
        return kind(1, size=["100%", "100%c"], **at("top_middle", 0, 22 * s), controls=[{"zeilen": {"type": "stack_panel", "orientation": "vertical", "size": ["100%", "100%c"], "controls": [
            {"name": {"type": "panel", "size": ["100%", 18 * s], "controls": [
                {"schein": picture("textures/kaw/gui/szene/licht", [300 * s, 86 * s], 1, bilinear=True, alpha=0.4, color=[0.5, 0.58, 0.95])}, {"text": text(0, 1.6 * s)}]}},
            {"segen": text(1, 0.85 * s)}, {"luft": space(4 * s)}, {"faden": thread}, {"luft2": space(3 * s)}, {"rat": text(2, 0.75 * s)}]}}])

    def friend(s: float) -> dict:
        hearts = {"type": "panel", "size": ["100%", 13 * s], "controls": [{"leer": picture("textures/kaw/gui/hero/hud/reihe_x", [81 * s, 9 * s], 2)}, {"voll": left_out("textures/kaw/gui/hero/hud/reihe_a", [81 * s, 9 * s], 3)}]}
        return kind(2, size=[230 * s, 46 * s], **at("bottom_middle", 0, -10), controls=[
            {"grund": picture("textures/kaw/gui/title_band", ["100%", "100%"], 1)},
            {"zeilen": {"type": "stack_panel", "orientation": "vertical", "size": ["100%", "100%c"], "controls": [
                {"name": text(0, s, color=GOLD)}, {"luft": space(2 * s)}, {"herzen": hearts}, {"tasten": text(2, 0.75 * s)}]}}])

    return {"type": "panel", "size": ["100%", "100%"], "layer": 12, "controls": sized("blick", [{"sterne": stars(1)}, {"gefaehrte": friend(1)}], [{"sterne": stars(2)}, {"gefaehrte": friend(1.5)}])}


def intro() -> dict:
    """Das Intro (story/intro): k0 oder k1 – steht der große Name da? –, dahinter eine Zeile Hinweis und darunter, was der Erzähler sagt (g statt k: doppelt so groß, wie
    in Java am Fernseher)."""
    bar = lambda high, edge, controls: {"type": "panel", "size": ["100%", high], **at(f"{edge}_middle"), "controls": [  # noqa: E731
        {"schwarz": picture("textures/ui/Black", ["100%", "100%"], 1)}, *controls]}
    hint = lambda s: [{"hinweis": line("intro", 0, s, 2, rest(2), side="right", color=[0.72, 0.69, 0.62], **at("center"))}]  # noqa: E731
    words = lambda s: [{"worte": line("intro", 1, s, 2, rest(2), rows=5, color=[0.93, 0.89, 0.8], **at("center"))}]  # noqa: E731
    named = shown("intro", layer=3, controls=[
        {"dunkel": picture("textures/ui/Black", ["100%", "100%"], 1, alpha=0.45)},
        {"name": picture("textures/kaw/gui/intro_title", ["72%", "22.4%x"], 2, **at("center", 0, "-10%"))},
        {"untertitel": picture("textures/kaw/gui/intro_dragon_warfare", ["50%", "9.1%x"], 2, **at("center", 0, "13%"))}])
    named["bindings"] = [read("intro", some(1, 2), "#visible")]
    return shown("intro", layer=40, controls=[
        {"oben": bar("10%", "top", sized("intro", hint(1), hint(1.5)))},
        {"unten": bar("22%", "bottom", sized("intro", words(1), words(2)))},
        {"titelbild": named}])


def story() -> dict:
    pulse = lambda a, b, then: {"anim_type": "alpha", "easing": "in_out_sine", "from": a, "to": b, "duration": 0.7, "next": f"@kaw_geschichte.{then}"}  # noqa: E731
    # (eine Bewegung läuft auch auf dem, was niemand sieht: Der pulsende Rand entsteht erst, wenn einer am Boden liegt)
    edge = {"type": "collection_panel", "size": ["100%", "100%"], "layer": -15, "property_bag": {"#collection_length": 0}, "factory": {"name": "kaw_rand", "control_name": "kaw_geschichte.rand_bild"},
            "bindings": [filled("boden", "#da"), {**own("(1 * #da)", "#collection_length"), "binding_condition": "always"}]}
    cards = {"karte": chapter(), "titel": headline(), "meldung": message(), "wort": subtitle()}
    parts = {"rand": edge, **{name: stages for name, (stages, _) in cards.items()}, "boden": fallen(), "intro": intro(), "blick": gaze()}
    return {"namespace": "kaw_geschichte", "puls_an": pulse(0.6, 1.0, "puls_ab"), "puls_ab": pulse(1.0, 0.6, "puls_an"),
            "rand_bild": picture("textures/kaw/gui/story_downed", ["100%", "100%"], 1, bilinear=True, anims=["@kaw_geschichte.puls_an"]), **{key: one for _, made in cards.values() for key, one in made.items()}, **parts,
            "alles": {"type": "panel", "size": ["100%", "100%"], "controls": [{f"{name}@kaw_geschichte.{name}": {}} for name in parts]}}


# ------------------------------------------------------------------------------------------------------------ Sanduhr und Schleier
def veil(box: str, path: str) -> dict:
    return shown(box, layer=-20, controls=[{"bild@kaw_post.bild": {"size": ["100%", "100%"], "layer": 0, "bilinear": True, "$fach": f"kaw_post_{box}", "$path": path}}])


def dungeon() -> dict:
    # Die Sanduhr wächst mit dem Bildschirm (am Fernseher einer Konsole 66 Punkte hoch, in einem kleinen Fenster 44 wie in Java); sie steht links neben Minecrafts Zeichen der
    # Zustände: Ab acht reichen sie bis hierher
    glass = {"glas": picture("#texture", ["56.5%y", "100% - 16px"], 1, **at("top_middle"), bindings=[read("dunU", "('textures/kaw/gui/dungeon/uhr_' + #p)", "#texture")])}
    # In der letzten Minute (dann ist die Zeit rot) zittert sie: Dafür entsteht eine zweite, denn was sich endlos bewegt, gehört in eine Fabrik
    late = [read("dunZ", "(not ((#p - '§c') = #p))", "#rot"), read("dunZ", "(not ((#p - '§v') = #p))", "#dunkelrot"), own("(#rot or #dunkelrot)", "#knapp")]
    whole = {"type": "panel", "size": ["100%", "100%"]}
    clock = shown("dunU", size=[60, "8% + 38px"], layer=20, **at("right_middle", -22, -8), controls=[
        {"ruhig": {**whole, "bindings": [*late, own("(not #knapp)", "#visible")], "controls": [glass]}},
        {"knapp": {**whole, "type": "collection_panel", "property_bag": {"#collection_length": 0}, "factory": {"name": "kaw_uhr_zittert", "control_name": "kaw_dungeon.zittert"}, "bindings": [
            *late, {**own("(1 * #knapp)", "#collection_length"), "binding_condition": "always"}]}},
        {"zeit": label("dunZ", scale=1.25, layer=2, size=["100%", "default"], **at("bottom_middle"))}])
    sway = lambda a, b, then: {"anim_type": "offset", "easing": "in_out_sine", "from": [a, 0], "to": [b, 0], "duration": 0.14, "next": f"@kaw_dungeon.{then}"}  # noqa: E731
    return {"namespace": "kaw_dungeon", "schleier": veil("dunV", "textures/kaw/gui/dungeon/grau_"), "uhr": clock, "hin": sway(-1.5, 1.5, "her"), "her": sway(1.5, -1.5, "hin"),
            "zittert": awake({**whole, "anims": ["@kaw_dungeon.hin"], "controls": [glass]}, "textures/kaw/gui/dungeon/uhr_sand1")}


def events() -> dict:
    card = shown("evT", layer=30, controls=[{"bild@kaw_post.bild": {"size": [80, 130], "layer": 1, **at("center", 0, -14), "$fach": "kaw_post_evT", "$path": "textures/kaw/gui/tarot/"}}])
    return {"namespace": "kaw_ereignisse", "schleier": veil("evS", "textures/kaw/gui/veil/"), "karte": card}


def stock(ctx) -> dict:
    """Der Vorrat: alle Bilder, deren Namen sich im Spiel ändern oder die plötzlich da sein müssen; dazu das eine, das ein Script ankündigt (`preload` in core/screen.js).
    Ein Bild wird geladen, wenn es zum ersten Mal gezeichnet wird – die PS5 zeigt es dann 183 ms lang gar nicht –, danach hält sein Steuerelement es fest. Darum steht hier
    nach dem Aufbau ein paar Sekunden lang jedes als fast durchsichtiger Punkt und verschwindet dann („kaw:vorrat“): Dauernd dazustehen kostete je Bild hundert Zeichenaufträge."""
    gui = ctx.rp / "textures/kaw/gui"
    names = [f"hero/{folder}/{f.stem}" for folder in ("hud", "ability") for f in sorted((gui / f"hero/{folder}").glob("*.png")) if not f.stem.endswith("_rest")]
    names += [f"{folder}/{f.stem}" for folder in ("szene", "veil", "tarot", "dungeon", "wirk") for f in sorted((gui / folder).glob("*.png")) if folder != "dungeon" or f.stem.startswith(("uhr_", "grau_"))]
    names += [f"magic/{name}" for name in ("aether_bolt", "earth", "fire", "ice", "lightning", "nature", "water")]
    names += ["story_band", "story_zier_links", "story_zier_rechts", "story_toast", "story_downed", "title_band"]
    from .window_ui import EVERYWHERE                                                  # was jedes gezeichnete Fenster braucht (Talentbaum und Zubehör lädt das Hauptmenü nach)
    names += [f"fenster/{name}" for name in EVERYWHERE]
    names = [f"gui/{name}" for name in names] + [f"item/{f.stem}" for f in sorted((ctx.rp / "textures/kaw/item").glob("*.png")) if f.stem.startswith("totem_") or f.stem == "immortal_apple"]
    dots = [{f"bild_{i}": picture(f"textures/kaw/{name}", [1, 1], 0, alpha=0.01, **at("bottom_left", i % 200, -(i // 200)))} for i, name in enumerate(names)]
    return {"namespace": "kaw_vorrat", "alles": {"type": "panel", "size": ["100%", "100%"], "layer": -30, "controls": [
        {"alle": {"type": "panel", "visible": False, "size": ["100%", "100%"], "bindings": [read("vorrat", some(1, 2), "#visible")], "controls": dots}},
        {"bald": picture("#texture", [1, 1], 0, visible=False, alpha=0.01, **at("bottom_right"), bindings=[read("bald", "#p", "#texture"), filled("bald")])}]}}


def band() -> Image.Image:
    """Das Band hinter einem großen Titel: dunkles Glas zwischen zwei Goldfäden, zu beiden Seiten hin verblassend."""
    wide, high = 256, 64
    image = Image.new("RGBA", (wide, high))
    for x in range(wide):
        side = min(1.0, min(x, wide - 1 - x) / 88)
        side = side * side * (3 - 2 * side)
        for y in range(high):
            edge = min(y, high - 1 - y)
            if edge == 2:
                color = (236, 198, 108, round(230 * side))
            elif edge in (1, 3):
                color = (120, 84, 30, round(150 * side))
            else:
                color = (10, 7, 16, round((0 if edge < 1 else 168) * side))
            image.putpixel((x, y), color)
    return image


def run(ctx) -> None:
    file = ctx.rp / "textures/kaw/gui/title_band.png"
    ctx._make_room(file)
    file.parent.mkdir(parents=True, exist_ok=True)
    band().save(file)
    from . import szenen
    szenen.run(ctx)
    for screen in (post(), story(), dungeon(), events(), stock(ctx)):
        ctx.write("rp", f"ui/{screen['namespace']}.json", screen)


# ------------------------------------------------------------------------------------------------------------ Prüfen
def pictures(bp, rp) -> list[str]:
    """Jeder Bildname, den ein Script zusammensetzt, muss es geben: Ein Name ohne Bild steht als rosa-schwarzes Quadrat im Bild."""
    import re
    said = lambda name: (bp / "scripts" / name).read_text(encoding="utf-8") if (bp / "scripts" / name).is_file() else ""  # noqa: E731
    skills, cards = re.search(r"const ABILITIES = \{(.*?)\n\}", said("data/hero.js"), re.S), re.search(r"const TAROT = (.*)", said("data/events.js"))
    hero, gui = "gui/hero", {f.relative_to(rp / "textures/kaw").with_suffix("").as_posix() for f in (rp / "textures/kaw/gui").rglob("*.png")}
    need = [f"{hero}/hud/{size}{n}" for size in ("gross", "mittel") for n in range(10)] + [f"{hero}/hud/{name}" for name in ("abzeichen", "tausend", "reihe_x", "panzer_x")]
    need += [f"{hero}/hud/pfeil_{letter}" for letter in "abcdefghijklmnopx"] + [f"{hero}/hud/gesicht_{letter}" for letter in "abcdefgh"]
    need += [f"{hero}/hud/schlicht_{part}_{letter}" for part in ("voll", "leer") for letter in "abcdefg"] + [f"{hero}/hud/marke_{letter}" for letter in "0abcdefgh"]
    need += [f"{hero}/hud/reihe_{letter}" for letter in "abcdefghvwykl"] + [f"{hero}/hud/panzer_{letter}" for letter in "abcd"]
    need += [f"gui/dungeon/uhr_{kind}{n}" for kind in ("sand", "won", "fall") for n in range(9)]
    need += [f"gui/magic/{name}" for name in ("aether_bolt", "earth", "fire", "ice", "lightning", "nature", "water")]
    need += ["gui/dungeon/grau_halb", "gui/dungeon/grau_ganz", "gui/tarot/back", f"{hero}/ability/mana"]
    need += [f"gui/wirk/{name}" for name in re.findall(r'"(\w+)"', said("data/effect_signs.js"))]
    need += [f"{hero}/ability/{name}" for name in re.findall(r'^"(\w+)": *\{', skills[1], re.M)] if skills else []
    need += [f"gui/tarot/{name}" for name in re.findall(r'"id": "(\w+)"', cards[1])] if cards else []
    for script in (bp / "scripts/events").rglob("*.js"):
        for call in re.findall(r"\bveil\(player, [^)]*\)", script.read_text(encoding="utf-8")):
            need += [f"gui/veil/{name}" for name in re.findall(r'"(\w+)"', call.replace("`dunkel${dark}`", '"dunkel1", "dunkel2", "dunkel3", "dunkel4"'))[1:] if name != "snow"]
    return [f"Bild textures/kaw/{name} fehlt" for name in need if name not in gui]


def too_long(bp, rp, vanilla=None) -> list[str]:
    """Passt jeder Fortschritt auf das Kärtchen? Überschrift und Titel zusammen höchstens drei Zeilen, deutsch und englisch (progress/toast.js, progress/catalogue.js)."""
    import json
    import re

    from . import jsonui
    from .progress import OLD
    source, out = bp / "scripts/data/progress.js", []
    if not source.is_file():
        return out
    jsonui.load_signs(rp)
    text = source.read_text(encoding="utf-8")
    tabs = json.JSONDecoder().raw_decode(text, text.index("{"))[0]["tabs"]
    entries = [(tab["id"], *row.split("|")) for tab in tabs for group in tab["rows"] for row in group.split("\n")]
    for code in ("de_DE", "en_US"):
        words = {}
        for file in (vanilla and vanilla.parent / f"texts/{code}.lang", rp / f"texts/{code}.lang"):
            if file and file.is_file():
                words |= dict(line.split("\t#")[0].split("=", 1) for line in file.read_text(encoding="utf-8-sig").splitlines() if "=" in line and not line.startswith("#"))

        def name(part: str) -> str:
            kind, value = part[:1], part[2:]
            if kind in "bwt":
                return words.get({"b": "kaw.a.biome.", "w": "kaw.a.where.", "t": ""}[kind] + value, value)
            own = not value.startswith("~")
            keys = [f"entity.{'kingdomsatwar:' if own else ''}{value.lstrip('~')}.name"] if kind == "e" else [f"item.kingdomsatwar:{value}"] if own else [f"{place}.{value[1:]}.name" for place in ("item", "tile")]
            return next((words[key] for key in keys if key in words), value.lstrip("~"))

        def title(tab: str, entry: str, said: str) -> str:
            pattern, *given = said.split(" ") if said else (f"{tab}/{entry}",)
            values = [name(part) if part[1:2] == ":" else part for part in given]
            queue = iter(values)
            return re.sub(r"%%|%(?:(\d)\$)?s", lambda m: "%" if m[0] == "%%" else values[int(m[1]) - 1] if m[1] else next(queue, ""), words.get(f"kaw.a.{pattern}", pattern))

        roots = {tab: title(tab, entry, said) for tab, entry, _, _, _, said, *_ in entries if entry == "root"}
        for tab, entry, flags, _, _, said, *_ in entries:
            kind = flags.replace("h", "")
            head = words.get({"": "kaw.progress.toast.task", "g": "kaw.progress.toast.goal", "c": "kaw.progress.toast.challenge"}[kind], "") if kind or tab in OLD else f"{roots.get(tab, '')} 3/10"
            if (lines := round(jsonui.spoken(f"{head}\n{title(tab, entry, said)}", CARD[0] - 36)[1] / jsonui.LINE)) > 3:
                out.append(f"Fortschritt {tab}/{entry} ({code}): {lines} Zeilen, auf das Kärtchen passen drei: {title(tab, entry, said)}")
    return out


def check(bp, rp, vanilla=None) -> list[str]:
    """Fächer, Felder, Bilder und Seitenverhältnisse unserer Anzeigen – und einmal der ganze Weg: Nachrichten hinein, sieht man, was man sehen soll?"""
    import json
    import re

    from . import jsonui
    out, plain = pictures(bp, rp) + too_long(bp, rp, vanilla), lambda name: (bp / "scripts" / name).read_text(encoding="utf-8")
    table = [(name, int(room)) for name, room in re.findall(r'\["(kaw:\w+)", (\d+)\]', plain("core/screen.js"))]
    if table != STATE:
        out.append(f"core/screen.js: Die Stellen des Zustands sind andere als in tools/kaw/anzeigen.py: {table}")
    out += [f"{name}: Der Bildpfad steht nicht auf {ICON} Stellen" for name in ("progress/toast.js", "hero/level.js") if not re.search(rf"const ICON = {ICON};", plain(name))]
    from . import szenen
    order = re.search(r"const SCENES = \[(.*?)\]", plain("core/screen.js"), re.S)
    if not order or re.findall(r'"(\w+)"', order[1]) != szenen.ORDER:
        out.append("core/screen.js: Die Szenen stehen in anderer Reihenfolge als in tools/kaw/szenen.py")
    boxes = {key.split("@")[0]: one.get("$mark") for entry in json.loads((rp / "ui/kaw_post.json").read_text(encoding="utf-8"))["post"]["controls"] for key, one in entry.items()}
    known = {f"kaw:{name.removeprefix('kaw_post_')}" for name in boxes} | {name for name, _ in STATE} | {"kaw:satz"}
    out += [f"ui/kaw_post.json: Fach {name} hört auf {mark}" for name, mark in boxes.items() if mark and mark != f"kaw:{name.removeprefix('kaw_post_')}"]
    for script in (bp / "scripts").rglob("*.js"):
        if "tests" not in script.parts:
            out += [f"{script.name}: schickt das Feld {name}, für das es kein Fach gibt" for name in set(re.findall(r"""\bmark\([^,()]+, ["'`](kaw:\w+)""", script.read_text(encoding="utf-8"))) - known]
    screens, sizes = jsonui.Screens(*[f for f in (vanilla, rp / "ui") if f]), {}

    def shape(texture: str):
        """Breite und Höhe eines unserer Bilder; None, wenn erst das Spiel sagt, welches es ist."""
        if texture not in sizes:
            file = rp / f"{texture}.png"
            sizes[texture] = Image.open(file).size if file.is_file() else None
        return sizes[texture]

    for ui in sorted((rp / "ui").glob("kaw_*.json")):
        text = ui.read_text(encoding="utf-8")
        out += [f"ui/{ui.name}: liest in {name}, das es in kaw_post.json nicht gibt" for name in sorted(set(re.findall(r'"(kaw_post_\w+)["@]', text)) - set(boxes))]
        space = json.loads(text)["namespace"]
        for key in screens.spaces.get(space, {}):
            own_key = screens.spaces[space][key][0]
            if "anim_type" in own_key or not own_key.get("type") and not screens.spaces[space][key][1]:
                continue
            try:
                root = jsonui.grow(screens, f"{key}@{space}.{key}", {}, {}, space)
            except (KeyError, ValueError, TypeError):
                continue                                                           # Bausteine, die erst mit den Angaben anderer vollständig sind
            for node in root.walk() if root else ():
                if node.space == space and node.get("type") == "image" and node.get("keep_ratio", True) is not False and not (node.get("nineslice_size") or node.get("tiled") or node.get("fill")):
                    size, part = node.get("size"), node.get("uv_size") or shape(str(node.get("texture", "")))
                    fixed = isinstance(size, list) and all(isinstance(v, (int, float)) and v > 0 for v in size)
                    if not fixed or not (size[0] == size[1] if part is None else abs(size[0] / size[1] - part[0] / part[1]) < 0.02):
                        out.append(f"ui/{ui.name}: {node.path} behielte sein Seitenverhältnis und stünde kleiner da (keep_ratio: false fehlt)")
    jsonui.trouble.clear()
    return sorted(set(out)) + (walk_through(rp, vanilla.parent) if vanilla else [])


def walk_through(rp, vanilla) -> list[str]:
    """Der ganze Weg am Bildschirm der PS5 – auch, was auf einer trägen Leitung geschieht: Zwei Nachrichten kommen in aufeinanderfolgenden Bildern an."""
    from . import jsonui, schirm
    out, one = [], schirm.Screen(rp, vanilla, world={"#survival_horse_hearts": True})
    full = schirm.state(schirm.rows(70, "3 Punkte frei", "+40", "noch 85"), held=schirm.hero(70, 654, 700), neu="n10000", leben=schirm.hearts(47), gold=schirm.hearts(8, "k"), panzer=schirm.layers(23, "abcd", "23"),
                        magie=schirm.magic(24, 60, "whirlwind", 0.4, 12, 6), zauber="z1s0500earth......3", evS="rot", dunU="sand5", dunZ="§e4:50")
    keys, corner = "kaw_held_tastatur/", "kaw_oben/held_gross/"

    def want(when: str, **expected):
        for path, seen in expected.pop("seen").items():
            if one.seen(path) is not seen:
                out.append(f"Bildschirm, {when}: {path} ist {'nicht ' if seen else ''}zu sehen")
        for path, (prop, value) in expected.get("bag", {}).items():
            node = one.find(path.strip())
            got = node.bag.get(prop) if node else "gar nicht da"
            if got != value and not (isinstance(value, float) and isinstance(got, (int, float)) and abs(got - value) < 1e-6):
                out.append(f"Bildschirm, {when}: {path} {prop} ist {got!r} statt {value!r}")

    # In Ruhe: Was niemand sieht, darf sich nicht bewegen, und der Vorrat steht nur kurz da (tools/anzeige_kosten.py)
    one.send(schirm.state(vorrat="v1"))
    want("beim Laden", seen={"kaw_vorrat/alle": True, "kaw_spiel_namen/sammlung": True})
    one.send(schirm.state())
    want("in Ruhe", seen={"kaw_vorrat/alle": False, "kaw_spiel_namen/sammlung": False})
    for node in one.root.walk():
        if "/kaw_" in node.path and not jsonui.seen(node) and (moves := jsonui.endless(node)):
            out.append(f"Bildschirm, in Ruhe: {node.path} bewegt sich endlos ({', '.join(moves)}), obwohl es niemand sieht: Das kostet jedes Bild. In eine Fabrik damit")
    one = schirm.Screen(rp, vanilla, world={"#survival_horse_hearts": True})

    panels = {"kaw_oben/held_gross": True, "kaw_oben/held_klein": False, "kaw_oben/vampir_gross": False, f"{corner}abzeichen/zwei": True, f"{corner}abzeichen/eine": False, f"{corner}abzeichen/drei": False, f"{corner}ziel": False,
              f"{keys}kunst": True, f"{keys}zauber": True, f"{keys}mana": True, f"{keys}mana/mana/kostet": True,f"{keys}reihen/leben": True, f"{keys}reihen/gold": True, f"{keys}reihen/panzer": True, "middle/heart_rend": False,
              "middle/armor_rend": False, "kaw_dungeonuhr": True, "kaw_schleier": True, "kaw_dungeonschleier": False, "kaw_tarotkarte": False, "/karte/a/karte_a": False, "/meldung/a/toast_a": False, "/intro": False,
              "kaw_tiefe/stein": False}
    right = {f"{corner}abzeichen/zwei/ziffer_0": ("#texture", "textures/kaw/gui/hero/hud/gross7"), f"{corner}abzeichen/zwei/ziffer_1": ("#texture", "textures/kaw/gui/hero/hud/gross0"),
             f"{keys}reihen/leben/unten": ("#texture", "textures/kaw/gui/hero/hud/reihe_b"), f"{keys}reihen/leben/oben": ("#texture", "textures/kaw/gui/hero/hud/reihe_c"),
             f"{keys}reihen/leben/zahl": ("#text", "§d23,5"), f"{keys}reihen/leben/oben ": ("#clip_ratio", 0.648), f"{keys}reihen/gold/unten": ("#texture", "textures/kaw/gui/hero/hud/reihe_x"),
             f"{keys}reihen/panzer/oben": ("#texture", "textures/kaw/gui/hero/hud/panzer_b"), f"{keys}reihen/panzer/zahl": ("#text", "§623"),
             f"{corner}erfahrung/fuellung": ("#clip_ratio", 0.654), f"{corner}plus/text": ("#text", schirm.rows(70, "3 Punkte frei", "+40", "noch 85")), f"{keys}mana/mana/kostet": ("#clip_ratio", 0.6), f"{keys}mana/mana/voll": ("#clip_ratio", 0.7),
             f"{keys}mana/mana/menge/zahl": ("#text", "§b24"), f"{keys}kunst/bild": ("#texture", "textures/kaw/gui/hero/ability/whirlwind"), f"{keys}kunst/schatten": ("#clip_ratio", 0.6), f"{keys}kunst/sekunden": ("#text", "§e12"),
             f"{keys}zauber/bild": ("#texture", "textures/kaw/gui/magic/earth"), f"{keys}zauber/stufe": ("#text", "§pIII"),
             "kaw_dungeonuhr/ruhig/glas": ("#texture", "textures/kaw/gui/dungeon/uhr_sand5"), "kaw_dungeonuhr/zeit": ("#text", "§e4:50"), "kaw_schleier/bild": ("#texture", "textures/kaw/gui/veil/rot")}
    nothing = {name: False for name in panels} | {"middle/heart_rend": True, "middle/armor_rend": True}
    want("ehe etwas ankam", seen=nothing)
    one.send(full)
    want("nach dem Zustand", seen=panels, bag=right)
    card = "§rK A P I T E L   I I I\n§rDas Banner\n§r§oa bis d: Alles davon bleibt stehen, auch das Dach.§r\n\n§pDein Ziel"
    one.send(f"kaw:toasta^{'textures/kaw/item/chronicle'.ljust(ICON, '.')}§6Siedlung\n§fHier bleiben wir", frames=1)
    one.send(f"kaw:kartea^{card}", frames=1)
    one.send("Ein Titel aus der Konsole")
    want("nach drei Nachrichten in drei Bildern", seen=panels | {"/karte/a/karte_a": True, "/meldung/a/toast_a": True, "hud_title_text_area": True}, bag=right | {
        "/toast_a/bild": ("#texture", "textures/kaw/item/chronicle"), "/toast_a/text": ("#text", "§6Siedlung\n§fHier bleiben wir"), "/karte_a/zeilen/titel/text": ("#text", card)})
    one.paint(Image.new("RGBA", (960, 540)))
    out += [f"Bildschirm: {line}" for line in one.problems if "kaw_" in line]
    # Die Karten in ihren vier Zuständen: klein und groß, stehend und gehend
    for sign in "bcd":
        one.send(f"kaw:karte{sign}^{card}")
        want(f"mit der Karte im Zustand {sign}", seen={f"/karte/{own_}/karte_{own_}": own_ == sign for own_ in "abcd"}, bag={f"/karte_{sign}/zeilen/worte/feld/text": ("#text", card)})
    for box, name in (("wort", "wort"), ("titel", "titel")):
        one.send(f"kaw:{box}b^§rEs wird Nacht\n§rBleibt beisammen")
        want(f"mit dem Fach {box}", seen={f"/{name}/{own_}/{box}_{own_}": own_ == "b" for own_ in "abcd"})
        one.send(f"kaw:{box}")
    for flags, low, high in (("10", True, False), ("01", False, True)):
        one.send(schirm.state(ritt=f"m{flags}x0340n0152"))
        want("auf einem Drachen", seen={f"{keys}ritt/tief": low, f"{keys}ritt/hoch": high, "middle/horse_heart_rend_1": False}, bag={
            f"{keys}ritt/tief/zahl": ("#text", "§r152"), f"{keys}ritt/hoch/leiste/fuellung": ("#clip_ratio", 0.34)})
    # Szenen und Tore: Fabriken bauen sie auf und wieder ab
    for scene, gate, right in (("a1b0", "t0", (1, 0, 0, 0, 0, 0)), ("a0b1", "t2", (0, 1, 1, 0, 0, 0)), ("a3b0", "t0", (0, 0, 0, 1, 0, 0)), ("a0b4", "t0", (0, 0, 0, 0, 1, 0)), ("a0bB", "t0", (0, 0, 0, 0, 0, 1)),
                               ("a0b0", "t0", (0, 0, 0, 0, 0, 0))):
        one.send(schirm.state(szene=scene, tor=gate))
        got = tuple(len(one.find(path).children) for path in ("kaw_szenen/aufstieg_a", "kaw_szenen/aufstieg_b", "kaw_tiefe/tor_tide_da", "kaw_szenen/firmament_a", "kaw_szenen/sun_heart_b",
                                                               "kaw_szenen/unsterblich_klein_b"))
        if got != right:
            out.append(f"Bildschirm: Szene {scene}, Tor {gate} baut {got} statt {right}")
    one.send(schirm.state(stein="s0600"))
    want("halb versteinert", seen={"kaw_tiefe/stein": True, "kaw_tiefe/stein/grau": False}, bag={"kaw_tiefe/stein/schicht": ("#size_binding_x", 1.38), "kaw_tiefe/stein/schicht ": ("#alpha", 0.72)})
    one.send(schirm.state(stein="s1000"))
    want("ganz versteinert", seen={"kaw_tiefe/stein": True, "kaw_tiefe/stein/grau": True}, bag={"kaw_tiefe/stein/schicht": ("#size_binding_y", 1.0)})
    # Eigene Wirkungen: die erste ist da, die letzte läuft aus
    one.send(schirm.state(wirk="w2" + "0" * 13 + "1"))
    want("ausgeruht und am Bluten", seen={f"{keys}wirkungen/well_rested": True, f"{keys}wirkungen/bleeding": True, f"{keys}wirkungen/stone_skin": False}, bag={
        f"{keys}wirkungen/well_rested": ("#alpha", 1.0), f"{keys}wirkungen/bleeding": ("#alpha", 0.5)})
    # Die Freunde am Rand: einer da, einer am Boden, der Rest der acht Plätze leer
    one.send("kaw:gruppeg1" + "1103500900cb" + "2004501000xd" + 5 * "0010001000xa" + "§r§623 §fAlina\n§r§734 m\n§r§642 §cBruno\n§r§c30 s")
    first, second = "gruppe_gross/bild/gruppe/freund_1/", "gruppe_gross/bild/gruppe/freund_2/"
    want("zu dritt", seen={f"{first}krone": True, f"{first}da": True, f"{first}am_boden": False, f"{second}rahmen": True, f"{second}am_boden/herz": True, "gruppe_gross/bild/gruppe/freund_3": False, "gruppe_klein/bild": False}, bag={
        f"{first}leiste/fuellung/leben": ("#clip_ratio", 0.35), f"{first}gesicht": ("#texture", "textures/kaw/gui/hero/hud/gesicht_b"), f"{first}da/pfeil": ("#texture", "textures/kaw/gui/hero/hud/pfeil_c"), f"{second}leiste/fuellung/zeit": ("#clip_ratio", 0.45)})
    one.send("kaw:gruppe")
    one.send("kaw:karte")
    one.send("kaw:toast")
    one.send(schirm.state())
    want("wenn alles leer ist", seen=nothing | {"gruppe_gross": False})
    return out
