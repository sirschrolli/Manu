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

STEP = 71
STATE = [("kaw:held", 27), ("kaw:magie", 56), ("kaw:evS", 8), ("kaw:evT", 12), ("kaw:dunV", 4), ("kaw:dunU", 6), ("kaw:dunZ", 10)]
#: Fächer mit eigener Nachricht
BOXES = ["hudT", "karte", "titel", "toast", "intro", "boden", "gruppe", "hilfe", "kombo", "spielN", "bossE", "bossV", "bossP", "bossW"]
#: Stellen des Bildpfads vor dem Text einer Meldung (scripts/progress/toast.js)
ICON = 56
HEAD = sum(room for _, room in STATE)
#: Wo ein Stück des Zustands beginnt
START = {name: sum(room for _, room in STATE[:i]) for i, (name, _) in enumerate(STATE)}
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
        if name == "kaw:held":                                                  # liest gleich im Zustand
            continue
        whole = name == "kaw:magie"                                             # hat selbst feste Stellen: Die Punkte bleiben stehen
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
def chapter() -> dict:
    """Die Karte eines Kapitels: „Kapitel III“, der Titel, ein Zierstrich, das Ziel (story/narrator.js; auch der Warteraum, story/start.js)."""
    stroke = {"type": "panel", "size": ["100%", 11], "controls": [{"linie": picture("textures/kaw/gui/story_line", [220, 9], 2)}]}
    return shown("karte", size=["100%", "100%cm"], layer=20, **at("top_middle", 0, "11%"), controls=[
        {"band": picture("textures/kaw/gui/story_band", ["100%", "100%sm + 34px"], 1)},
        {"zeilen": {"type": "stack_panel", "orientation": "vertical", "size": ["100%", "100%c"], "layer": 2, "controls": [
            {"kapitel": line("karte", 0, 1, 1, color=GOLD)}, {"luft1": space(3)}, {"titel": line("karte", 1, 2, 1, color=CREAM)}, {"strich": stroke}, {"ziel": line("karte", 2, 1, 1, rows=2, color=WARM)}]}}])


def headline() -> dict:
    """Große Titel (core/text.js `title`): ein Boss, ein Aufstieg, eine Rettung. Steht über der Bildmitte, damit das Fadenkreuz frei bleibt."""
    return shown("titel", size=["100%", "100%cm"], layer=27, **at("center", 0, "-13%"), controls=[
        {"band": picture("textures/kaw/gui/title_band", ["100%", "100%sm + 30px"], 1)},
        {"zeilen": {"type": "stack_panel", "orientation": "vertical", "size": ["100%", "100%c"], "layer": 2, "controls": [
            {"oben": line("titel", 0, 2.5, 1, wide="100%")}, {"luft": space(2)}, {"unten": line("titel", 1, 1.25, 1, rows=2)}]}}])


def message() -> dict:
    """Das Kärtchen oben rechts (progress/toast.js): vorn der Bildpfad auf festen Stellen, dahinter zwei Zeilen."""
    return shown("toast", size=[160, 32], layer=34, **at("top_right", -34, 38), controls=[
        {"rahmen": picture("textures/kaw/gui/story_toast", [160, 32], 1)},
        {"bild": picture("#texture", [16, 16], 2, **at("left_middle", 8, 0), bindings=[read("toast", cut(0, ICON), "#roh"), own("(#roh - '.')", "#texture")])},
        {"text": label("toast", rest(ICON), layer=2, size=[124, 22], text_alignment="left", **at("left_middle", 31, 1))}])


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


def intro() -> dict:
    """Das Intro (story/intro): t0 oder t1 – steht der große Name da? –, dahinter eine Zeile Hinweis und darunter, was der Erzähler sagt."""
    bar = lambda high, edge, controls: {"type": "panel", "size": ["100%", high], **at(f"{edge}_middle"), "controls": [  # noqa: E731
        {"schwarz": picture("textures/ui/Black", ["100%", "100%"], 1)}, *controls]}
    named = shown("intro", layer=3, controls=[
        {"dunkel": picture("textures/ui/Black", ["100%", "100%"], 1, alpha=0.45)},
        {"name": picture("textures/kaw/gui/intro_title", ["72%", "19.4%x"], 2, **at("center", 0, "-12%"))},
        {"untertitel": picture("textures/kaw/gui/intro_dragon_warfare", ["50%", "9.1%x"], 2, **at("center", 0, "13%"))}])
    named["bindings"] = [read("intro", some(1, 2), "#visible")]
    return shown("intro", layer=40, controls=[
        {"oben": bar("10%", "top", [{"hinweis": line("intro", 0, 1, 2, rest(2), side="right", color=[0.72, 0.69, 0.62], **at("center"))}])},
        {"unten": bar("22%", "bottom", [{"worte": line("intro", 1, 1, 2, rest(2), rows=5, color=[0.93, 0.89, 0.8], **at("center"))}])},
        {"titelbild": named}])


def plate(box: str, scale: float, layer: int, dark=0.4, **more) -> dict:
    """Ein Text auf einem dunklen Schildchen."""
    return shown(box, size=["100%c", "100%c"], layer=layer, **more, controls=[
        {"text": label(box, scale=scale, layer=2, size=["default", "default"], text_alignment="left" if "left" in more["anchor_from"] else "center", controls=[
            {"grund": picture("textures/ui/Black", ["100% + 10px", "100% + 6px"], -1, alpha=dark)}])}])


def story() -> dict:
    pulse = lambda a, b, then: {"anim_type": "alpha", "easing": "in_out_sine", "from": a, "to": b, "duration": 0.7, "next": f"@kaw_geschichte.{then}"}  # noqa: E731
    combo = label("kombo", scale=1.5, layer=13, size=["100%", "default"], **at("center", 0, 18))
    edge = shown("boden", layer=-15, controls=[{"bild": picture("textures/kaw/gui/story_downed", ["100%", "100%"], 1, bilinear=True, anims=["@kaw_geschichte.puls_an"])}])
    parts = {"rand": edge, "karte": chapter(), "titel": headline(), "meldung": message(), "boden": fallen(), "intro": intro(), "kombo": combo,
             "gruppe": plate("gruppe", 0.75, 12, **at("left_middle", 8, "-13%")), "hilfe": plate("hilfe", 1, 13, **at("center", 0, "-10%"))}
    return {"namespace": "kaw_geschichte", "puls_an": pulse(0.6, 1.0, "puls_ab"), "puls_ab": pulse(1.0, 0.6, "puls_an"), **parts,
            "alles": {"type": "panel", "size": ["100%", "100%"], "controls": [{f"{name}@kaw_geschichte.{name}": {}} for name in parts]}}


# ------------------------------------------------------------------------------------------------------------ Sanduhr und Schleier
def veil(box: str, path: str) -> dict:
    return shown(box, layer=-20, controls=[{"bild@kaw_post.bild": {"size": ["100%", "100%"], "layer": 0, "bilinear": True, "$fach": f"kaw_post_{box}", "$path": path}}])


def dungeon() -> dict:
    clock = shown("dunU", size=[36, 62], layer=20, **at("right_middle", -4, -8), controls=[
        {"glas@kaw_post.bild": {"size": [26, 46], "layer": 1, **at("top_middle"), "$fach": "kaw_post_dunU", "$path": "textures/kaw/gui/dungeon/uhr_"}},
        {"zeit": label("dunZ", layer=2, size=["100%", "default"], **at("bottom_middle"))}])
    return {"namespace": "kaw_dungeon", "schleier": veil("dunV", "textures/kaw/gui/dungeon/grau_"), "uhr": clock}


def events() -> dict:
    card = shown("evT", layer=30, controls=[{"bild@kaw_post.bild": {"size": [80, 130], "layer": 1, **at("center", 0, -14), "$fach": "kaw_post_evT", "$path": "textures/kaw/gui/tarot/"}}])
    return {"namespace": "kaw_ereignisse", "schleier": veil("evS", "textures/kaw/gui/veil/"), "karte": card}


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
    for screen in (post(), story(), dungeon(), events()):
        ctx.write("rp", f"ui/{screen['namespace']}.json", screen)


# ------------------------------------------------------------------------------------------------------------ Prüfen
def pictures(bp, rp) -> list[str]:
    """Jeder Bildname, den ein Script zusammensetzt, muss es geben: Ein Name ohne Bild steht als rosa-schwarzes Quadrat im Bild."""
    import re
    said = lambda name: (bp / "scripts" / name).read_text(encoding="utf-8") if (bp / "scripts" / name).is_file() else ""  # noqa: E731
    skills, cards = re.search(r"const ABILITIES = \{(.*?)\n\}", said("data/hero.js"), re.S), re.search(r"const TAROT = (.*)", said("data/events.js"))
    hero, gui = "gui/hero", {f.relative_to(rp / "textures/kaw").with_suffix("").as_posix() for f in (rp / "textures/kaw/gui").rglob("*.png")}
    need = [f"{hero}/stufe/l{n:04d}" for n in range(1001)] + [f"{hero}/hud/h{n:03d}" for n in range(1, 201)] + [f"{hero}/hud/{c}{n:03d}" for c in "gdf" for n in range(1, 101)]
    need += [f"{hero}/hud/k{n:02d}" for n in range(1, 41)] + [f"{hero}/hud/r{n:02d}" for n in range(1, 81)] + [f"gui/dungeon/uhr_{kind}{n}" for kind in ("sand", "won", "fall") for n in range(9)]
    need += ["gui/dungeon/grau_halb", "gui/dungeon/grau_ganz", "gui/tarot/back", f"{hero}/ability/mana"]
    need += [f"{hero}/ability/{name}" for name in re.findall(r'^"(\w+)": *\{', skills[1], re.M)] if skills else []
    need += [f"gui/tarot/{name}" for name in re.findall(r'"id": "(\w+)"', cards[1])] if cards else []
    for script in (bp / "scripts/events").rglob("*.js"):
        for call in re.findall(r"\bveil\(player, [^)]*\)", script.read_text(encoding="utf-8")):
            need += [f"gui/veil/{name}" for name in re.findall(r'"(\w+)"', call.replace("`dunkel${dark}`", '"dunkel1", "dunkel2", "dunkel3", "dunkel4"'))[1:] if name != "snow"]
    return [f"Bild textures/kaw/{name} fehlt" for name in need if name not in gui]


def check(bp, rp, vanilla=None) -> list[str]:
    """Fächer, Felder, Bilder und Seitenverhältnisse unserer Anzeigen – und einmal der ganze Weg: Nachrichten hinein, sieht man, was man sehen soll?"""
    import json
    import re

    from . import jsonui
    out, plain = pictures(bp, rp), lambda name: (bp / "scripts" / name).read_text(encoding="utf-8")
    table = [(name, int(room)) for name, room in re.findall(r'\["(kaw:\w+)", (\d+)\]', plain("core/screen.js"))]
    if table != STATE:
        out.append(f"core/screen.js: Die Stellen des Zustands sind andere als in tools/kaw/anzeigen.py: {table}")
    if not re.search(rf"const ICON = {ICON};", plain("progress/toast.js")):
        out.append(f"progress/toast.js: Der Bildpfad steht nicht auf {ICON} Stellen")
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
    from PIL import Image

    from . import schirm
    out, one = [], schirm.Screen(rp, vanilla)
    full = schirm.state("§a3 Punkte frei", held="l0070a1x0654h020k08r23t0003", magie=schirm.magic(0.6, 0.4, "whirlwind", "§b37§7/60  §e12 s"), evS="rot", dunU="sand5", dunZ="§e4:50")
    keys = "kaw_held_tastatur/"

    def want(when: str, **expected):
        for path, seen in expected.pop("seen").items():
            if one.seen(path) is not seen:
                out.append(f"Bildschirm, {when}: {path} ist {'nicht ' if seen else ''}zu sehen")
        for path, (prop, value) in expected.get("bag", {}).items():
            got = one.find(path).bag.get(prop)
            if got != value and not (isinstance(value, float) and isinstance(got, (int, float)) and abs(got - value) < 1e-6):
                out.append(f"Bildschirm, {when}: {path} {prop} ist {got!r} statt {value!r}")

    panels = {f"{keys}links/held": True, f"{keys}rechts/magie": True, f"{keys}reihen/leben": True, f"{keys}reihen/gold": True, f"{keys}reihen/ruestung": True, "middle/heart_rend": False,
              "middle/armor_rend": False, "kaw_dungeonuhr": True, "kaw_schleier": True, "kaw_dungeonschleier": False, "kaw_tarotkarte": False, "/karte": False, "/meldung": False, "/intro": False}
    right = {f"{keys}links/held/medaille": ("#texture", "textures/kaw/gui/hero/stufe/l0070"), f"{keys}reihen/leben": ("#texture", "textures/kaw/gui/hero/hud/h020"),
             f"{keys}reihen/gold": ("#texture", "textures/kaw/gui/hero/hud/k08"), f"{keys}reihen/ruestung": ("#texture", "textures/kaw/gui/hero/hud/r23"),
             f"{keys}links/held/fuss/feld/leiste/fuellung": ("#clip_ratio", 0.654), f"{keys}rechts/magie/leiste/fuellung": ("#clip_ratio", 0.4), f"{keys}links/held/satz": ("#text", "§a3 Punkte frei"),
             f"{keys}rechts/magie/satz": ("#text", "§b37§7/60  §e12 s".ljust(25)), f"{keys}rechts/magie/kunst": ("#texture", "textures/kaw/gui/hero/ability/whirlwind"),
             "kaw_dungeonuhr/glas": ("#texture", "textures/kaw/gui/dungeon/uhr_sand5"), "kaw_dungeonuhr/zeit": ("#text", "§e4:50"), "kaw_schleier/bild": ("#texture", "textures/kaw/gui/veil/rot")}
    nothing = {name: False for name in panels} | {"middle/heart_rend": True, "middle/armor_rend": True}
    want("ehe etwas ankam", seen=nothing)
    one.send(full)
    want("nach dem Zustand", seen=panels, bag=right)
    one.send(f"kaw:toast{'textures/kaw/item/chronicle'.ljust(ICON, '.')}§6Siedlung\n§fHier bleiben wir", frames=1)
    one.send("kaw:karte§rKapitel III\n§rDas Banner\n§rZiel", frames=1)
    one.send("Ein Titel aus der Konsole")
    want("nach drei Nachrichten in drei Bildern", seen=panels | {"/karte": True, "/meldung": True, "hud_title_text_area": True}, bag=right | {
        "/meldung/bild": ("#texture", "textures/kaw/item/chronicle"), "/meldung/text": ("#text", "§6Siedlung\n§fHier bleiben wir")})
    one.paint(Image.new("RGBA", (960, 540)))
    out += [f"Bildschirm: {line}" for line in one.problems if "kaw_" in line]
    one.send("kaw:karte")
    one.send("kaw:toast")
    one.send(schirm.state())
    want("wenn alles leer ist", seen=nothing)
    return out
