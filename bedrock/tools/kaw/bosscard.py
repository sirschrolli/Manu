"""Die große Karte eines Bosses: Erwacht er oder zeigt er eine neue Gestalt, steht sein Name in Zierschrift über der Bildmitte, darunter sein Beiname, dazwischen ein Zierstrich
mit einem Edelstein in seiner Farbe. In Java ist das ein gewöhnlicher Titel. Was zu sehen ist, reist auf eigenen Stellen mit den Bossleisten (FIELDS; geschrieben von
boss/core/card.js). Auftritt und Abgang sind Bewegungen, die eine Fabrik neu erzeugt; dazwischen steht dieselbe Karte ohne Bewegung da (wie bei den Leisten, siehe bossbars.py)."""
from PIL import Image, ImageDraw

from . import lettering
from .anzeigen import awake

FOLDER = "textures/kaw/gui/boss"
#: Stellen: Nummer der Karte, und ob das Gerät ihr Bild erst laden soll (v), ob sie kommt (i), steht (s) oder geht (x)
FIELDS = (("karte", 4, "b000"), ("schritt", 1, "o"))
NONE = "".join(none for *_, none in FIELDS)
#: Das Bild einer Karte: oben der Name, darunter der Beiname. Ein Bildpunkt darauf sind zwei eines Fernsehers; so viel füllt sie von der Breite des Bildschirms
WIDE, NAME, SUB = 640, 56, 28
SHARE = 100 * 2 * WIDE / 1920
#: Der Zierstrich liegt auf dem Bogen der Leiste, wo neben den Namen noch Platz ist
ORNAMENT, LINE = (256, 184, 256, 21), 21
WHITE = (255, 255, 255)


def row(text: str, fine: int, color: tuple) -> Image.Image:
    """Eine Zeile Zierschrift, `fine`-mal verdoppelt und geglättet; was zu breit wäre, wird schmaler."""
    mask = lettering.line(text, fine)
    if mask.width > WIDE - 8:
        mask = mask.resize((WIDE - 8, mask.height), Image.Resampling.LANCZOS)
    return lettering.shaded(mask, color, edge=fine)


def card(name: str, epithet: str, color: int) -> Image.Image:
    out, tone = Image.new("RGBA", (WIDE, NAME + SUB)), lettering.rgb(color)
    big = row(name, 2, tone)
    out.alpha_composite(big, ((WIDE - big.width) // 2, (NAME - big.height) // 2))
    if epithet:
        small = row(epithet, 1, lettering.mix(tone, WHITE, 0.72))
        out.alpha_composite(small, ((WIDE - small.width) // 2, NAME + (SUB - small.height) // 2))
    return out


def ornament(color: int) -> Image.Image:
    """Der Zierstrich: zwei feine Linien, die nach außen vergehen, kleine Rauten darauf, in der Mitte ein Edelstein."""
    _, _, w, h = ORNAMENT
    tone, image = lettering.rgb(color), Image.new("RGBA", (w, h))
    middle, y = w // 2, h // 2
    for x in range(w):
        k = min(1.0, min(x, w - 1 - x) / 70)
        if abs(x - middle) > 12:
            image.putpixel((x, y), (*lettering.mix(tone, WHITE, 0.45), round(235 * k)))
            image.putpixel((x, y + 1), (*lettering.mix(tone, (0, 0, 0), 0.55), round(190 * k)))
    pen = ImageDraw.Draw(image)
    diamond = lambda x, r, fill, line: pen.polygon([(x, y - r), (x + r, y), (x, y + r), (x - r, y)], fill=fill, outline=line)  # noqa: E731
    dark = (*lettering.mix(tone, (0, 0, 0), 0.8), 255)
    for x in (middle - 30, middle + 30):
        diamond(x, 3, (*lettering.mix(tone, WHITE, 0.3), 255), dark)
    diamond(middle, 9, (*lettering.mix(tone, (0, 0, 0), 0.45), 255), dark)
    diamond(middle, 6, (*tone, 255), None)
    pen.polygon([(middle, y - 6), (middle, y), (middle - 6, y)], fill=(*lettering.mix(tone, WHITE, 0.7), 255))
    pen.polygon([(middle, y - 6), (middle + 6, y), (middle, y)], fill=(*lettering.mix(tone, WHITE, 0.3), 255))
    return image


def ground() -> Image.Image:
    """Der dunkle Grund: in der Mitte dicht, nach allen Seiten verlaufend."""
    w, h = 256, 64
    image = Image.new("RGBA", (w, h), (8, 6, 14, 0))
    mask = Image.new("L", (w, h))
    for x in range(w):
        a = min(1.0, min(x + 0.5, w - x - 0.5) / 92)
        for y in range(h):
            b = min(1.0, min(y + 0.5, h - y - 0.5) / 22)
            mask.putpixel((x, y), round(176 * a * a * (3 - 2 * a) * b * b * (3 - 2 * b)))
    image.putalpha(mask)
    return image


# ------------------------------------------------------------------------------------------------------------ Oberfläche
def view(expression: str, target: str, source=None) -> dict:
    return {"binding_type": "view", **({"source_control_name": source} if source else {}), "source_property_name": expression, "target_property_name": target}


def reader(cut, first: int) -> dict:
    """Das Lesepult der Karte (`cut` wie in bossbars.py)."""
    ahead = {"type": "image", "texture": "#texture", "keep_ratio": False, "size": [1, 1], "alpha": 0.01, "layer": 1, "visible": False,
             "bindings": [view("#bild", "#texture", "kaw_bosse_kartenpult"), view("#da", "#visible", "kaw_bosse_kartenpult")]}
    return {"type": "panel", "size": [1, 1], "controls": [{"vorab": ahead}], "property_bag": {"#nummer": "b000", "#schritt": "o", "#d": "d"}, "bindings": [
        view("#p", "#p", "kaw_bosse_fach"), view(cut(first, first + 4, "#p"), "#nummer"), view("(not ('b000' = #nummer))", "#da"), view(cut(first + 4, first + 5, "#p"), "#schritt"), view(cut(5, 6, "#p"), "#d"),
        view(f"('{FOLDER}/karte_' + #d + #nummer)", "#bild"), view(f"('{FOLDER}/' + #nummer)", "#bogen"),
        view("(#schritt = 'i')", "#kommt"), view("(#schritt = 's')", "#steht"), view("(#schritt = 'x')", "#geht")]}


def controls() -> dict:
    ui, full = {}, {"type": "panel", "size": ["100%", "100%"]}
    desk = lambda name, target: view(name, target, "kaw_bosse_kartenpult")  # noqa: E731
    top = NAME + LINE + SUB
    share = lambda part: f"{100 * part / top:.6f}%"  # noqa: E731
    image = lambda texture, uv, box, layer, **more: {"type": "image", "texture": "#texture", "keep_ratio": False, "uv": list(uv[:2]), "uv_size": list(uv[2:]), "layer": layer,  # noqa: E731
                                                     "size": [box[0], share(box[2])], "offset": [0, share(box[1])], "anchor_from": "top_middle", "anchor_to": "top_middle", "bindings": [desk(texture, "#texture")],
                                                     "property_bag": {"#texture": f"{FOLDER}/{'karte_db000' if texture == '#bild' else 'b000'}"}, **more}      # (beide leer)
    move = lambda name, kind, a, b, t, easing="linear", **more: ui.__setitem__(name, {"anim_type": kind, "easing": easing, "duration": t, "from": a, "to": b, **more}) or f"@kaw_bosse.{name}"  # noqa: E731

    def parts(mode: str) -> list:
        """Grund, Zierstrich, Name, Beiname; `mode`: „“ steht still, „auf“ kommt, „ab“ geht."""
        fade = {"": {}, "auf": {"alpha": move("karte_auf", "alpha", 0.0, 1.0, 0.4)}, "ab": {"alpha": move("karte_ab", "alpha", 1.0, 0.0, 0.5)}}[mode]
        late = {"": {}, "auf": {"alpha": move("karte_wartet", "alpha", 0.0, 0.0, 0.25, next="@kaw_bosse.karte_auf")}, "ab": fade}[mode]
        rise = {} if mode != "auf" else {"anims": [move("karte_hebt", "offset", [0, share(8)], [0, share(0)], 0.5, "out_cubic")]}
        open_ = {} if mode != "auf" else {"clip_direction": "center", "clip_pixelperfect": False, "clip_ratio": 1.0, "anims": [move("karte_oeffnet", "clip", 0.96, 0.0, 0.6, "out_cubic")]}
        ground_ = {"type": "image", "texture": f"{FOLDER}/karte_grund", "keep_ratio": False, "bilinear": True, "size": ["130%", "170%"], "layer": 0, **fade}
        return [{"grund": ground_}, {"strich": image("#bogen", ORNAMENT, ("44%", NAME, LINE), 1, **open_, **({} if mode == "auf" else fade))},
                {"name": {**image("#bild", (0, 0, WIDE, NAME), ("100%", 0, NAME), 2), **fade, **rise}}, {"beiname": {**image("#bild", (0, NAME, WIDE, SUB), ("100%", NAME + LINE, SUB), 3), **late}}]

    # (kommend und gehend entsteht sie neu: Ihre Bindungen rechnen darum jedes Bild, und bis zum ersten Mal steht ein leeres Bild da)
    ui["karte_kommt"] = {**full, "controls": awake(parts("auf"))}
    ui["karte_geht"] = {**full, "controls": awake(parts("ab"))}
    once = lambda control, flag: {"type": "stack_panel", "size": ["100%", "100%"], "collection_name": "kaw_bosse_karte", "factory": {"name": "kaw_bosse_karte", "control_name": f"kaw_bosse.{control}"},  # noqa: E731
                                  "bindings": [{**desk(f"({flag} * 1)", "#collection_length"), "binding_condition": "always"}]}
    # Sie steht unter der Leiste, wie breit oder hoch der Bildschirm auch ist (Höhe nach der Breite)
    ui["karte"] = {"type": "panel", "size": ["100%", f"{SHARE * top / WIDE:.6f}%x"], "layer": 13, "controls": [{"mitte": {"type": "panel", "size": [f"{SHARE:.6f}%", "100%"], "controls": [
        {"kommt": once("karte_kommt", "#kommt")}, {"geht": once("karte_geht", "#geht")},
        {"steht": {**full, "visible": False, "bindings": [desk("#steht", "#visible")], "controls": parts("")}}]}}]}
    return ui


def titles(ctx, bar: str, both: list) -> list:
    """[(Name, Beiname) deutsch, … englisch]: „Morvan, der Gruftkönig“ steht als „Morvan“ da, darunter „Der Gruftkönig“."""
    out = []
    for code, name in zip(("de_DE", "en_US"), both):
        epithet = ctx.name(f"boss.kingdomsatwar.{bar}.title", code) or ""
        main, _, rest = name.partition(", ")
        out.append((main, epithet or rest[:1].upper() + rest[1:]))
    return out


def run(ctx, bars: dict, full_names) -> None:
    folder = ctx.rp / FOLDER

    def save(name, image):
        ctx._make_room(folder / f"{name}.png")
        image.save(folder / f"{name}.png", optimize=True)

    save("karte_grund", ground())
    for i, (bar, entry) in enumerate(bars.items()):
        if "herrscher" in entry:                                                  # ein Herrscher tritt ohne Karte auf
            continue
        for lang, (name, epithet) in zip("de", titles(ctx, bar, full_names(ctx, bar))):
            save(f"karte_{lang}b{i + 1:03}", card(name, epithet, int(entry["color"], 16)))
    for lang in "de":
        save(f"karte_{lang}b000", Image.new("RGBA", (WIDE, NAME + SUB)))
