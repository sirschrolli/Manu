"""Die Bossleisten: aus den Bildern der Java-Mod (textures/gui/boss_bar/<name>.png) werden Bögen für die Oberfläche von Bedrock, dazu die Oberfläche selbst
(rp/ui/kaw_bosse.json) und die Tabelle für das Script (scripts/data/bars.js). Welche Leisten es gibt: bossbars.json.

Bedrock zeigt je Boss den Namen des Wesens und den Anteil seines Lebens. boss/core/bar.js setzt vor den Namen ein unsichtbares Kennzeichen aus
Farbzeichen (§); die Oberfläche erkennt daran die Leiste (ihre Nummer in zwei Ziffern) und Schild, Zorn und letztes Aufbäumen. Fehlt das Kennzeichen
(der Wither, der Enderdrache), bleibt die Leiste von Minecraft."""
import json
from pathlib import Path

from PIL import Image, ImageDraw

from . import barlife, skyward
from .common import MOD

BARS = {k: v for k, v in json.loads((Path(__file__).parent / "bossbars.json").read_text(encoding="utf-8")).items() if not k.startswith("_")}
#: Kennzeichen wie in boss/core/bar.js
MARK, SHIELD, RAGE, LAST = "§1§e§5", "§9§b", "§9§c", "§9§e"
#: Kurze Zeichen (flashBar): ein Treffer, Heilung, eine neue Phase – und welcher Edelstein dabei zersprang
HIT, HEAL, PHASE, GEMS = "§9§4", "§9§a", "§9§5", ("§9§1", "§9§2", "§9§3")
W, H, BAR = 240, 44, (48, 18, 182, 9)
#: So groß erscheint ein Pixel des Bogens auf dem Bildschirm (drei Viertel: passt über die Knöpfe am Handy und bleibt scharf)
SCALE = 0.75
#: Aufbau des neuen Bogens (256×256): vier Bilder in Größe des Rahmens, darunter die kleinen Teile (Ecke, Größe)
EMPTY, FILL, FRAME, AURA = (0, 0), (0, 44), (0, 88), (0, 132)
FACE, GEM, LEFT, CLOTH, RIGHT, ICON_SHIELD, ICON_RAGE = (0, 176, 64, 64), (64, 176, 9, 9), (80, 176, 16, 18), (96, 176, 16, 15), (112, 176, 16, 18), (130, 176, 13, 14), (146, 176, 13, 14)
#: Rahmen, Edelstein und Füllung noch einmal, ins Weiße gehoben: Glanz und Aufblitzen
LIGHT, GEM_LIGHT, FILL_LIGHT = (0, 244), (164, 176, 9, 9), (0, 290, 182, 9)
FOLDER = "textures/kaw/gui/boss"


def names(ctx, bar) -> list:
    """Der Name auf Deutsch und Englisch; Mini-Bosse haben in der Java-Mod nur den ihres Wesens."""
    out = []
    for code in ("de_DE", "en_US"):
        text = ctx.name(f"boss.kingdomsatwar.{bar}", code) or ctx.name(f"entity.kingdomsatwar.{bar}", code)
        if not text:
            ctx.warn(f"Leiste {bar}: kein Name")
            text = bar
        out.append(text)
    return out


def text_key(ctx, bar) -> str:
    return f"boss.kingdomsatwar.{bar}" if ctx.name(f"boss.kingdomsatwar.{bar}") else f"entity.kingdomsatwar:{bar}.name"


# ------------------------------------------------------------------------------------------------------------------ Bilder
def soften(image, inside=False) -> None:
    """Funkelnde Sterne und Ziersteine sind in Java kleine Pluszeichen – Kreuze gibt es in der Mod nicht, also werden Rauten daraus.
    `inside`: auch auf gefülltem Grund (die Enden des Namensbands): Dort zählt, was heller ist als seine Ecken."""
    p = image.load()
    solid = lambda x, y: 0 <= x < image.width and 0 <= y < image.height and p[x, y][3] > 60  # noqa: E731
    new = []
    if inside:
        light = lambda x, y: sum(p[x, y][:3])  # noqa: E731
        for x in range(1, image.width - 1):
            for y in range(1, image.height - 1):
                arms, corners = [(x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)], [(x + i, y + j) for i in (-1, 1) for j in (-1, 1)]
                if light(x, y) > 300 and min(light(*a) for a in arms) > max(light(*c) for c in corners) + 40 and min(light(*a) for a in arms) > 220:
                    new += [(c, tuple((u * 3 + v) // 4 for u, v in zip(p[arms[0]], p[c]))) for c in corners]
        for at, color in new:
            p[at] = color
        return
    for x in range(1, W - 1):
        for y in range(1, H - 1):
            if BAR[1] - 3 <= y <= BAR[1] + BAR[3] + 2 and x < 230:
                continue
            if solid(x, y) and all(solid(x + a, y + b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))) and not any(solid(x + a, y + b) for a in (-1, 1) for b in (-1, 1)):
                r, g, b, a = p[x + 1, y]
                new += [((x + i, y + j), (r, g, b, int(a * 0.75))) for i in (-1, 1) for j in (-1, 1)]
    for at, color in new:
        p[at] = color


def sundisc(image, glow=False) -> None:
    """Am Ende der Leisten des Sandgrabs hängt in Java ein Henkelkreuz; hier glänzt dort eine Sonnenscheibe."""
    d = ImageDraw.Draw(image)
    d.rectangle([231, 8, 239, 36], fill=(0, 0, 0, 0))
    if glow:
        d.ellipse([229, 16, 239, 28], outline=(255, 236, 170, 150))
        return
    d.ellipse([231, 18, 238, 25], fill=(238, 178, 52, 255), outline=(110, 66, 14, 255))
    d.ellipse([233, 20, 236, 23], fill=(255, 238, 150, 255))
    d.point([(234, 15), (235, 15), (234, 28), (235, 28), (239, 21), (239, 22)], fill=(255, 214, 96, 255))


def icons(sheet) -> None:
    """Schild (nichts dringt durch) und Flamme (Zorn) – kleine Zeichen am Medaillon."""
    d = ImageDraw.Draw(sheet)
    x, y = ICON_SHIELD[:2]
    d.polygon([(x + 1, y + 1), (x + 6, y), (x + 11, y + 1), (x + 11, y + 7), (x + 6, y + 13), (x + 1, y + 7)], fill=(70, 150, 215, 255), outline=(16, 30, 52, 255))
    d.polygon([(x + 3, y + 3), (x + 6, y + 2), (x + 6, y + 10), (x + 3, y + 6)], fill=(196, 240, 255, 255))
    x, y = ICON_RAGE[:2]
    d.polygon([(x + 6, y), (x + 10, y + 5), (x + 11, y + 9), (x + 8, y + 13), (x + 4, y + 13), (x + 1, y + 9), (x + 3, y + 5)], fill=(226, 60, 18, 255), outline=(70, 10, 4, 255))
    d.polygon([(x + 6, y + 4), (x + 8, y + 8), (x + 7, y + 11), (x + 5, y + 11), (x + 4, y + 8)], fill=(255, 220, 96, 255))


def sheet(ctx, bar, phases) -> Image.Image:
    java = Image.open(ctx.source(f"assets/{MOD}/textures/gui/boss_bar/{bar}.png")).convert("RGBA")
    cut = lambda x, y, w, h: java.crop((x, y, x + w, y + h))  # noqa: E731
    out = Image.new("RGBA", (256, 300))
    x, y, w, h = BAR
    out.paste(cut(0, 58, w, h), (EMPTY[0] + x, EMPTY[1] + y))
    fill = cut(0, 48, w, h)
    shine = Image.new("RGBA", (w, h))
    ImageDraw.Draw(shine).rectangle([0, 1, w - 1, 2], fill=(255, 255, 255, 46))
    fill.alpha_composite(shine)
    out.paste(fill, (FILL[0] + x, FILL[1] + y))
    frame, aura = cut(0, 0, W, H), cut(0, 80, W, H)
    soften(frame)
    if bar in ("sand_pharaoh", "jackal_warden"):
        sundisc(frame)
        sundisc(aura, glow=True)
    # Kerben, wo die nächste Phase beginnt, darüber der erloschene Edelstein
    marks = Image.new("RGBA", (W, H))
    d = ImageDraw.Draw(marks)
    for f in phases:
        m = x + round(w * f)
        d.line([m, y + 1, m, y + h - 2], fill=(0, 0, 0, 150))
        d.line([m + 1, y + 1, m + 1, y + h - 2], fill=(255, 255, 255, 45))
    marks.alpha_composite(frame)
    for f in phases:
        marks.alpha_composite(cut(214, 58, 9, 9), (x + round(w * f) - 4, y - 10))
    out.paste(marks, FRAME)
    out.paste(aura, AURA)
    ends = [cut(80, 128, 16, 18), cut(96, 128, 16, 18)]
    for end in ends:
        soften(end, inside=True)
    for (px, py, _, _), part in ((FACE, cut(0, 128, 64, 64)), (GEM, cut(204, 58, 9, 9)), (CLOTH, cut(64, 128, 16, 15)), (LEFT, ends[0]), (RIGHT, ends[1])):
        out.paste(part, (px, py))
    out.paste(barlife.bright(frame), LIGHT)
    out.paste(barlife.bright(fill), FILL_LIGHT[:2])
    out.paste(barlife.bright(cut(204, 58, 9, 9)), GEM_LIGHT[:2])
    icons(out)
    return out


# ------------------------------------------------------------------------------------------------------------------ Oberfläche
def px(*values) -> list:
    return [round(v * SCALE, 3) for v in values]


NAME = {"binding_name": "#bossName", "binding_type": "collection", "binding_collection_name": "boss_bars"}
LIFE = {"binding_name": "#progress_percentage", "binding_type": "collection", "binding_collection_name": "boss_bars"}
CORNER = {"anchor_from": "top_left", "anchor_to": "top_left"}


def when(expression: str, target="#visible") -> dict:
    return {"binding_type": "view", "source_property_name": expression, "target_property_name": target}


def has(code: str) -> str:
    return f"(not ((#bossName - '{code}') = #bossName))"


def picture(uv, layer, size=(W, H), offset=(0, 0), **more) -> dict:
    return {"type": "image", "texture": "$bild", "uv": list(uv[:2]), "uv_size": list(size), "size": px(*size), "offset": px(*offset), "layer": layer, **CORNER, **more}


def part(uv, layer, size, offset, **more) -> dict:
    """Ein kleines Teil des Bogens; `size`: Größe auf dem Rahmen."""
    return {"type": "image", "texture": "$bild", "uv": list(uv[:2]), "uv_size": list(uv[2:]), "size": px(*size), "offset": px(*offset), "layer": layer, **CORNER, **more}


def screen(ctx, motes) -> dict:
    x, y, w, h = BAR
    pulse = lambda a, b, t: ({"anim_type": "alpha", "easing": "in_out_sine", "duration": t, "from": a, "to": b}, {"anim_type": "alpha", "easing": "in_out_sine", "duration": t, "from": b, "to": a})  # noqa: E731
    ui = {"namespace": "kaw_bosse"}
    for name, (up, down) in {"puls": pulse(0.25, 1.0, 0.55), "schimmer": pulse(0.55, 0.9, 0.9)}.items():
        ui[name] = {**up, "next": f"@kaw_bosse.{name}_ab"}
        ui[f"{name}_ab"] = {**down, "next": f"@kaw_bosse.{name}"}
    marks = sorted({f for b in BARS.values() for f in b["phases"]})
    for f in marks:                                          # leuchtet, bis diese Phase erreicht ist
        ui[f"stein_{round(f * 100)}"] = part(GEM, 6, GEM[2:], (x + round(w * f) - 4, y - 10), bindings=[LIFE, when(f"(#progress_percentage > {f})")])
        ui[f"glut_{round(f * 100)}"] = picture(AURA, 7, alpha="@kaw_bosse.puls", bindings=[LIFE, when(f"(not (#progress_percentage > {f}))")])
        # kurz vorher pulsiert er
        ui[f"nah_{round(f * 100)}"] = part(GEM_LIGHT, 7, GEM[2:], (x + round(w * f) - 4, y - 10), alpha="@kaw_bosse.puls", bindings=[LIFE, when(f"((#progress_percentage > {f}) and (#progress_percentage < {round(f + 0.08, 3)}))")])
        ui[f"mehr_{round(f * 100)}"] = {"type": "panel", "size": ["100%", "100%"], "controls": [{"dazu@$dazu": {}}], "bindings": [LIFE, when(f"(not (#progress_percentage > {f}))")]}
        size, middle = barlife.BURST, (px(x + round(w * f) + 0.5)[0], px(y - 5.5)[0])
        ui[f"splitter_{round(f * 100)}"] = {"type": "panel", "size": [size, size], "offset": [round(m - size / 2, 3) for m in middle], "layer": 11, **CORNER, "controls": [
            {f"teil_{i}": {"type": "image", "texture": f"{FOLDER}/splitter", "uv": f"@kaw_bosse.zerspringt_{i}", "uv_size": [size, size], "size": ["100%", "100%"], **({"color": "$farbe"} if i else {})}} for i in range(2)],
            "bindings": [NAME, when(has("$zeichen").replace("'$zeichen'", "$zeichen"))]}
    # Glanz: Ein schmales Fenster zieht alle paar Sekunden über die Leiste; darin sieht man den hellen Rahmen, der dabei an seinem Platz bleibt
    # (zwei Fenster: ein weicher Streif und an seinem Rand eine helle Linie)
    across, wide = round(W * SCALE), 13
    for name, sign in (("fenster", 1), ("dahinter", -1)):
        ui[f"glanz_{name}"] = {"anim_type": "offset", "easing": "linear", "duration": 1.4, "from": [-wide * sign, 0], "to": [across * sign, 0], "next": f"@kaw_bosse.glanz_{name}_ruht"}
        ui[f"glanz_{name}_ruht"] = {"anim_type": "offset", "easing": "linear", "duration": 3.8, "from": [-wide * sign, 0], "to": [-wide * sign, 0], "next": f"@kaw_bosse.glanz_{name}"}
    for i in range(3):                                       # was um die Leiste schwebt (barlife.py)
        ui[f"flug_{i}"] = {"anim_type": "flip_book", "initial_uv": [barlife.CELL[0] * i, 0], "frame_count": barlife.FRAMES, "frame_step": barlife.CELL[1], "fps": barlife.FPS, "easing": "linear"}
        ui[f"schwebt_{i}"] = {"type": "image", "texture": "$schweben", "uv": f"@kaw_bosse.flug_{i}", "uv_size": list(barlife.CELL), "size": list(barlife.CELL), "offset": [0, -barlife.TOP * SCALE], "layer": 10, **CORNER}
    for i in range(2):                                       # Splitter eines Edelsteins: weiß, dazu ein Ring in der Farbe des Bosses
        ui[f"zerspringt_{i}"] = {"anim_type": "flip_book", "initial_uv": [barlife.BURST * i, 0], "frame_count": barlife.BURST_FRAMES, "frame_step": barlife.BURST, "fps": barlife.BURST_FPS, "easing": "linear"}
    filled = {"clip_direction": "left", "clip_pixelperfect": False, "bindings": [LIFE, when(f"({round(x / W, 4)} + (#progress_percentage * {round(w / W, 4)}))", "#clip_ratio")]}
    ui["leiste"] = {
        "type": "panel", "size": px(W, H), "offset": [0, 12], "anchor_from": "top_middle", "anchor_to": "top_middle",
        "controls": [
            {"leer": picture(EMPTY, 1)},
            {"voll": picture(FILL, 2, **filled)},
            {"schild": {"type": "panel", "size": ["100%", "100%"], "bindings": [NAME, when(has(SHIELD))], "controls": [
                {"glas": picture(FILL, 3, grayscale=True, color=[0.6, 0.88, 1.0], alpha="@kaw_bosse.schimmer", **filled)},
                {"zeichen": part(ICON_SHIELD, 9, (13, 14), (33, 28))}]}},
            {"rahmen": picture(FRAME, 4)},
            *[{f"glanz_{i}": {"type": "panel", "size": [width, "100%"], "clips_children": True, "offset": "@kaw_bosse.glanz_fenster", "layer": 5, **CORNER, "controls": [
                {"hell": {**picture(LIGHT, 0, alpha=alpha), "offset": "@kaw_bosse.glanz_dahinter"}}]}} for i, (width, alpha) in enumerate(((wide, 0.35), (5, 0.8)))],
            {"blitz": picture(LIGHT, 5, alpha="@kaw_bosse.schimmer", bindings=[NAME, when(has(PHASE))])},
            *[{name: part(FILL_LIGHT, 3, (w, h), (x, y), color=color, alpha=0.7, clip_direction="left", clip_pixelperfect=False, bindings=[NAME, LIFE, when(has(code)), when("(#progress_percentage * 1.0)", "#clip_ratio")])}
              for name, code, color in (("getroffen", HIT, [1.0, 0.96, 0.9]), ("heilt", HEAL, [0.75, 1.0, 0.78]))],
            {"bildnis": part(FACE, 6, (32, 32), (5, 6))},
            {"schmerz": part(FACE, 7, (32, 32), (5, 6), color=[1.0, 0.3, 0.24], alpha=0.7, bindings=[NAME, when(has(HIT))])},
            {"schweben@kaw_bosse.schwebt_0": {}},
            {"zorn": part(ICON_RAGE, 8, (13, 14), (-3, 28), bindings=[NAME, when(has(RAGE))])},
            {"steine@$steine": {}},
            {"band": {
                "type": "stack_panel", "orientation": "horizontal", "size": ["100%c", 14], "offset": [0, -12], "anchor_from": "top_middle", "anchor_to": "top_middle", "layer": 8,
                "controls": [
                    {"links": {"type": "image", "texture": "$bild", "uv": list(LEFT[:2]), "uv_size": list(LEFT[2:]), "size": px(*LEFT[2:])}},
                    {"tuch": {"type": "image", "texture": "$bild", "uv": list(CLOTH[:2]), "uv_size": list(CLOTH[2:]), "size": ["100%c + 6px", round(CLOTH[3] * SCALE, 3)], "controls": [
                        {"name": {"type": "label", "text": "$name", "color": "$farbe", "shadow": True, "font_scale_factor": 0.8, "layer": 2, "anchor_from": "center", "anchor_to": "center"}},
                        {"name_hell": {"type": "label", "text": "$name", "color": [1, 1, 1], "font_scale_factor": 0.8, "layer": 3, "alpha": "@kaw_bosse.puls", "anchor_from": "center", "anchor_to": "center", "bindings": [NAME, when(has(PHASE))]}}]}},
                    {"rechts": {"type": "image", "texture": "$bild", "uv": list(RIGHT[:2]), "uv_size": list(RIGHT[2:]), "size": px(*RIGHT[2:])}}]}},
        ],
        "bindings": [NAME, when("(not ((#bossName - $code) = #bossName))")],
    }
    sets, groups = {}, {}
    for i, (bar, entry) in enumerate(BARS.items()):
        phases = entry["phases"]
        key = "steine_" + "_".join(str(round(f * 100)) for f in phases)
        first, last = round(max(phases) * 100), round(min(phases) * 100)
        sets[key] = {"type": "panel", "size": ["100%", "100%"], "controls": [{f"stein_{k}@kaw_bosse.stein_{round(f * 100)}": {}} for k, f in enumerate(phases)] + [{f"nah_{k}@kaw_bosse.nah_{round(f * 100)}": {}} for k, f in enumerate(phases)]
                     + [{f"splitter_{k}@kaw_bosse.splitter_{round(f * 100)}": {"$zeichen": GEMS[k]}} for k, f in enumerate(phases)]
                     + [{f"glut@kaw_bosse.glut_{last}": {}}, {f"mehr@kaw_bosse.mehr_{first}": {"$dazu": "kaw_bosse.schwebt_1"}}, {f"sturm@kaw_bosse.mehr_{last}": {"$dazu": "kaw_bosse.schwebt_2"}}]}
        number, c = i + 1, int(entry["color"], 16)
        code = f"{MARK}§{number >> 4:x}"
        groups.setdefault(code, []).append({f"{bar}@kaw_bosse.leiste": {"$code": f"{code}§{number & 15:x}", "$bild": f"{FOLDER}/{bar}", "$schweben": motes[bar], "$steine": f"kaw_bosse.{key}", "$name": text_key(ctx, bar),
                                                                        "$farbe": [round((c >> s & 255) / 255, 3) for s in (16, 8, 0)]}})
    ui.update(sets)
    # In Reihen zu sechzehn: Was nicht gemeint ist, bleibt ganz verborgen und kostet nichts
    ui["feld"] = {
        "type": "panel", "size": [184, 47], "anchor_from": "top_middle", "anchor_to": "top_middle",
        "controls": [{f"reihe_{k}": {"type": "panel", "size": ["100%", "100%"], "controls": members, "bindings": [NAME, when(has(code))]}} for k, (code, members) in enumerate(groups.items())] + [
            {"andere": {"type": "panel", "size": ["100%", "100%"], "controls": [{"leiste@hud.boss_health_panel": {}}], "bindings": [NAME, when(f"((#bossName - '{MARK}') = #bossName)")]}}],
        "bindings": [{"binding_name": "#bar_visible", "binding_type": "collection", "binding_collection_name": "boss_bars", "binding_name_override": "#visible"}],
    }
    return ui


def run(ctx):
    rows = []
    for i, (bar, entry) in enumerate(BARS.items()):
        rows.append(f"  {bar}: " + json.dumps({"id": i + 1, "color": int(entry["color"], 16), "phases": entry["phases"], "names": names(ctx, bar)}, ensure_ascii=False, separators=(", ", ": ")) + ",\n")
        file = ctx.rp / FOLDER / f"{bar}.png"
        file.parent.mkdir(parents=True, exist_ok=True)
        ctx.from_base.discard(file)
        file.unlink(missing_ok=True)
        sheet(ctx, bar, entry["phases"]).save(file, optimize=True)
    ctx.write("bp", "scripts/data/bars.js", "// Erzeugt von tools/kaw/bossbars.py: die Bossleisten – Nummer im Kennzeichen, Farbe, Phasen, Namen.\nexport const BARS = {\n" + "".join(rows) + "};\n")
    ctx.write("rp", "ui/kaw_bosse.json", {**screen(ctx, barlife.run(ctx, FOLDER, BARS)), **skyward.run(ctx)})
    ctx.report(f"{len(rows)} Bossleisten")
