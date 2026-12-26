"""Die Leisten der Herrscher: In Java trägt der Herrscher eines Reichs nur den gewöhnlichen Balken des Spiels, hier bekommt er eine in der Machart der Bossleisten. Dafür
malt `template` ein Bild mit denselben Feldern wie die der Java-Mod (textures/gui/boss_bar/<name>.png), aus dem bossbars.py seinen Bogen schneidet: der Rahmen ein Kronreif
in Gold, daran ein Behang aus Wimpeln in den Farben des Reichs, im Medaillon sein Wappen (heraldry.py), darüber die Krone.

Die vier großen Reiche haben je einen festen Herrscher, sein Name ist gemalt wie bei jedem Boss. Die kleineren stehen in jeder Welt woanders und heißen anders: Sie teilen
sich sechzehn Wappen, und den Namen schreibt das Gerät auf ein leeres Band („frei“ in bossbars.json, `free` in bossbars.py). Woraus er besteht – Titel, Vorname, Beiname –,
steht für das Script in data/rulers.js (`words`)."""
import math

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

from . import heraldry

OUT, GOLD, SHADE, LIGHT = (18, 12, 10), (214, 158, 58), (128, 82, 28), (255, 226, 140)
W, H, BAR = 240, 44, (48, 18, 182, 9)
#: Titel und Beinamen, wie Java sie zusammensetzt (realm.kingdomsatwar.ruler_name: Titel, Vorname, Beiname)
KINDS = ("kingdom", "duchy", "principality", "county", "march", "barony")
EPITHETS = ("black", "bold", "cunning", "fair", "generous", "great", "grim", "iron", "just", "lame", "mild", "old", "pious", "proud", "quiet", "red", "splendid", "stern", "wise", "young")


def words(ctx) -> dict:
    """Sprache -> { "kingdom.m": "König", …, "bold.f": "die Kühne", … }."""
    out = {}
    for lang, code in (("d", "de_DE"), ("e", "en_US")):
        out[lang] = {f"{name}.{sex}": ctx.name(f"realm.kingdomsatwar.{what}.{name}.{sex}", code) or "" for what, names in (("title", KINDS), ("epithet", EPITHETS)) for name in names for sex in "mf"}
    return out


def mix(a, b, k) -> tuple:
    return tuple(round(x + (y - x) * k) for x, y in zip(a, b))


def tone(name) -> tuple:
    return tuple(int(v) for v in heraldry.rgb(name))


def _ring(image, middle, outer, inner, field) -> None:
    """Das Medaillon: ein Goldreif mit Licht von links oben, innen dunkel in der Farbe des Reichs."""
    n = 4                                                                 # viermal so groß gemalt und verkleinert, damit der Kreis rund wird
    size = 44 * n
    yy, xx = np.mgrid[0:size, 0:size]
    x, y = (xx + 0.5) / n - middle[0], (yy + 0.5) / n - middle[1]
    r, side = np.hypot(x, y), (-x - y) / np.maximum(np.hypot(x, y), 0.01) / math.sqrt(2)
    out = np.zeros((size, size, 4))
    glow = np.clip(1 - r / inner, 0, 1)[..., None]
    out[..., :3] = np.array(mix(field, (0, 0, 0), 0.78)) * (1 - glow) + np.array(mix(field, (0, 0, 0), 0.2)) * glow
    band = np.clip(1 - np.abs((r - (inner + outer) / 2) / ((outer - inner) / 2 - 0.6)), 0, 1)
    metal = np.where((side > 0)[..., None], np.array(GOLD) + (np.array(LIGHT) - np.array(GOLD)) * np.abs(side)[..., None], np.array(GOLD) + (np.array(SHADE) - np.array(GOLD)) * np.abs(side)[..., None])
    rim = (r > inner) & (r < outer)
    out[rim, :3] = (metal * (0.72 + 0.34 * band[..., None]))[rim]
    out[(np.abs(r - inner) < 0.6) | (np.abs(r - outer + 0.5) < 0.6), :3] = OUT
    out[..., 3] = np.where(r < outer, 255, 0)
    small = Image.fromarray(np.clip(out, 0, 255).astype(np.uint8), "RGBA").resize((44, 44), Image.Resampling.BOX)
    small.putalpha(small.getchannel("A").point(lambda a: 255 if a > 120 else 0))
    image.alpha_composite(small, (0, 0))
    pen = ImageDraw.Draw(image)
    for k in range(8):                                                    # acht Niete
        a = (k + 0.5) * math.pi / 4
        px, py = middle[0] + math.cos(a) * (inner + outer) / 2, middle[1] + math.sin(a) * (inner + outer) / 2
        pen.point((round(px - 0.5), round(py - 0.5)), fill=(*LIGHT, 255))


def _crown(image, x, y, jewel) -> None:
    """Eine kleine Krone: Reif mit drei Steinen, fünf Zacken (17 × 11), oben auf dem Medaillon."""
    rows = ["..o.....o.....o..", ".ogo...ogo...ogo.", ".oro..ogjgo..oro.", ".ogo..oggo...ogo.", ".oggo.oggo.oggo..", ".ogggogggggoggo..", ".ogggggggggggggo.", ".odddddddddddddo.", ".ojjdjjjdjjjdjjo.",
            ".olllllllllllllo.", "..ooooooooooooo.."]
    colors = {"o": OUT, "g": GOLD, "d": SHADE, "l": LIGHT, "r": jewel, "j": jewel}
    for j, line in enumerate(rows):
        for i, c in enumerate(line):
            if c in colors:
                image.putpixel((x + i, y + j), (*colors[c], 255))


def _rail(image, coat, field, charge) -> None:
    """Der Rahmen des Balkens: goldene Leisten, oben ein Kronreif, unten der Behang, rechts eine Spitze."""
    pen = ImageDraw.Draw(image)
    x, y, w, h = BAR
    left, top, right, bottom = x - 3, y - 4, x + w + 2, y + h + 3
    # Behang: Wimpel im Wechsel der Farben, jeder mit goldenem Saum, zuerst, damit der Rahmen darüberliegt
    wide = 13
    for k, at in enumerate(range(left + 6, right - wide, wide)):
        color = (field, charge)[k % 2]
        deep = 9 if k % 2 == 0 else 7
        for i in range(wide - 1):
            low = bottom + max(2, round(deep * (1 - abs(i - (wide - 2) / 2) / (wide / 2) * 0.72)))
            shine = 1.12 if i < 4 else 0.86 if i > 8 else 1.0
            for yy in range(bottom, low + 1):
                edge = i in (0, wide - 2) or yy >= low - 1
                image.putpixel((at + i, min(H - 1, yy)), (*(OUT if i in (0, wide - 2) or yy == low else GOLD if edge else tuple(min(255, round(c * shine)) for c in color)), 255))
    # Kronreif: hohe Zacken mit einem Stein, dazwischen kleine
    for k, at in enumerate(range(left + 8, right - 5, 13)):
        jewel = (charge, field)[k % 2]
        pen.polygon([(at - 1, top), (at + 3, top - 5), (at + 7, top)], fill=(*GOLD, 255), outline=(*OUT, 255))
        pen.line([at + 1, top - 1, at + 3, top - 3], fill=(*LIGHT, 255))
        pen.polygon([(at + 2, top - 9), (at + 4, top - 9), (at + 5, top - 8), (at + 5, top - 6), (at + 4, top - 5), (at + 2, top - 5), (at + 1, top - 6), (at + 1, top - 8)], fill=(*OUT, 255))
        pen.rectangle([at + 2, top - 8, at + 4, top - 6], fill=(*jewel, 255))
        pen.point([(at + 2, top - 8), (at + 3, top - 8), (at + 2, top - 7)], fill=(*mix(jewel, (255, 255, 255), 0.6), 255))
        pen.point((at + 4, top - 6), fill=(*mix(jewel, (0, 0, 0), 0.35), 255))
        if at + 14 < right - 4:
            pen.rectangle([at + 8, top - 3, at + 10, top], fill=(*OUT, 255))
            pen.point([(at + 9, top - 2), (at + 9, top - 1)], fill=(*LIGHT, 255))
    # der Rahmen selbst (innen offen: dort strömt die Füllung)
    pen.rectangle([left, top, right, bottom], fill=(*OUT, 255))
    pen.rectangle([left + 1, top + 1, right - 1, bottom - 1], fill=(*GOLD, 255))
    pen.line([left + 1, top + 1, right - 1, top + 1], fill=(*LIGHT, 255))
    pen.line([left + 1, bottom - 1, right - 1, bottom - 1], fill=(*SHADE, 255))
    for at in range(left + 9, right - 4, 26):                             # Email in der Farbe des Reichs
        pen.rectangle([at, top + 1, at + 7, top + 2], fill=(*field, 255))
        pen.rectangle([at + 13, bottom - 2, at + 20, bottom - 1], fill=(*charge, 255))
    pen.rectangle([x - 1, y - 1, x + w, y + h], fill=(*OUT, 255))
    # rechts die Spitze einer Lanze
    middle = y + h // 2
    pen.polygon([(right, middle - 7), (right + 7, middle), (right, middle + 7)], fill=(*GOLD, 255), outline=(*OUT, 255))
    pen.line([right + 1, middle - 4, right + 5, middle], fill=(*LIGHT, 255))
    pen.rectangle([right - 2, middle - 2, right + 2, middle + 2], fill=(*OUT, 255))
    pen.rectangle([right - 1, middle - 1, right + 1, middle + 1], fill=(*charge, 255))
    # links der Steg zum Medaillon
    pen.rectangle([39, y - 2, left, y + h + 1], fill=(*OUT, 255))
    pen.rectangle([39, y - 1, left, y + h], fill=(*SHADE, 255))
    pen.line([39, y, left, y], fill=(*GOLD, 255))
    image.paste((0, 0, 0, 0), (x, y, x + w, y + h))


def _ribbon(field) -> tuple:
    """Das Namensband: Tuch in dunkler Farbe des Reichs zwischen Goldlinien; links und rechts ein Zipfel mit Schließe."""
    pale = max(0.0, (0.3 * field[0] + 0.59 * field[1] + 0.11 * field[2]) / 255 - 0.5)                       # (Weiß und Gelb brauchen mehr davon, damit man die Schrift liest)
    dark, deep = mix(field, (0, 0, 0), 0.62 + 0.4 * pale), mix(field, (0, 0, 0), 0.8 + 0.2 * pale)
    cloth = Image.new("RGBA", (16, 15), (*OUT, 255))
    pen = ImageDraw.Draw(cloth)
    for y in range(1, 14):
        pen.line([0, y, 15, y], fill=(*mix(dark, deep, abs(y - 6) / 8), 255))
    pen.line([0, 1, 15, 1], fill=(*GOLD, 255))
    pen.line([0, 12, 15, 12], fill=(*GOLD, 255))
    pen.line([0, 13, 15, 13], fill=(*SHADE, 255))
    end = Image.new("RGBA", (16, 18))
    pen = ImageDraw.Draw(end)
    pen.polygon([(9, 4), (0, 4), (4, 10), (0, 17), (9, 17)], fill=(*deep, 255), outline=(*OUT, 255))
    pen.line([3, 5, 8, 5], fill=(*SHADE, 255))
    pen.line([3, 16, 8, 16], fill=(*SHADE, 255))
    pen.rectangle([7, 0, 15, 14], fill=(*OUT, 255))
    pen.rectangle([8, 1, 15, 13], fill=(*GOLD, 255))
    pen.rectangle([9, 2, 15, 12], fill=(*dark, 255))
    pen.line([8, 1, 15, 1], fill=(*LIGHT, 255))
    pen.polygon([(12, 4), (15, 7), (12, 10), (9, 7)], fill=(*GOLD, 255))
    pen.point((12, 7), fill=(*LIGHT, 255))
    return cloth, end, end.transpose(Image.Transpose.FLIP_LEFT_RIGHT)


def _gem(color, lit: bool) -> Image.Image:
    image = Image.new("RGBA", (9, 9))
    pen = ImageDraw.Draw(image)
    body = color if lit else (58, 50, 56)
    pen.polygon([(4, 0), (8, 4), (4, 8), (0, 4)], fill=(*body, 255), outline=(*OUT, 255))
    pen.polygon([(4, 1), (4, 4), (1, 4)], fill=(*mix(body, (255, 255, 255), 0.6 if lit else 0.22), 255))
    pen.polygon([(5, 5), (7, 4), (4, 7)], fill=(*mix(body, (0, 0, 0), 0.35), 255))
    return image


def template(ctx, name: str, color: int) -> Image.Image:
    """Das Bild einer Leiste mit den Feldern, die `sheet` in bossbars.py herausschneidet."""
    known = getattr(ctx, "_lord_coats", None)
    if known is None:
        known = ctx._lord_coats = (heraldry.Emblems(ctx), heraldry.coats(ctx))
    emblems, coat = known[0], known[1][name]
    own = (color >> 16 & 255, color >> 8 & 255, color & 255)
    field = tone(coat["field"])
    charge = tone(next((c for _, c in coat["layers"]), coat["border"] or "gold"))
    if sum(abs(a - b) for a, b in zip(field, charge)) < 90:
        charge = tone("gold")
    out = Image.new("RGBA", (256, 256))
    frame = Image.new("RGBA", (W, H))
    _rail(frame, coat, field, charge)
    _ring(frame, (20.5, 23), 20, 15.6, field)
    _crown(frame, 12, 0, charge if sum(charge) > 180 else tone("red"))
    out.paste(frame, (0, 0))
    # die Füllung: Brokat in der Farbe des Reichs, alle sechzehn Punkte eine Raute; sie schließt an sich selbst an
    fill = Image.new("RGBA", (256, BAR[3]))
    for x in range(256):
        for y in range(BAR[3]):
            d = abs(x % 16 - 7.5) / 1.6 + abs(y - 4)
            k = (0.34, 0.2, 0.08, 0.0, -0.04, -0.1, -0.18, -0.28, -0.42)[y] + (0.2 if 2.6 < d < 3.7 else 0.1 if d < 1.4 else 0)
            fill.putpixel((x, y), (*(mix(own, (255, 255, 255), min(0.6, k)) if k >= 0 else mix(own, (0, 0, 0), -k)), 255))
    out.paste(fill, (0, 48))
    ImageDraw.Draw(out).rectangle([0, 58, BAR[2] - 1, 58 + BAR[3] - 1], fill=(*mix(own, (0, 0, 0), 0.9), 255))
    ImageDraw.Draw(out).rectangle([0, 68, BAR[2] - 1, 68 + BAR[3] - 1], fill=(*mix(own, (255, 255, 255), 0.72), 255))
    jewel = mix(own, (255, 255, 255), 0.12)
    out.paste(_gem(jewel, True), (204, 58))
    out.paste(_gem(jewel, False), (214, 58))
    # die Aura: ein heller Saum um den ganzen Umriss
    solid = frame.getchannel("A")
    ImageDraw.Draw(solid).rectangle([BAR[0], BAR[1], BAR[0] + BAR[2], BAR[1] + BAR[3]], fill=255)
    grown = solid.filter(ImageFilter.MaxFilter(3))
    halo = Image.new("RGBA", (W, H), (*mix(own, (255, 255, 255), 0.55), 0))
    soft, line = np.asarray(grown.filter(ImageFilter.GaussianBlur(2.2)), float), (np.asarray(grown) > 0) & (np.asarray(solid) == 0)
    alpha = np.where(np.asarray(solid) > 0, 0, np.maximum(soft * 0.55, line * 220.0))
    halo.putalpha(Image.fromarray(np.clip(alpha, 0, 255).astype(np.uint8)))
    out.paste(halo, (0, 80))
    # das Bildnis: der Schild des Reichs, so groß wie das Medaillon
    w, h = 44, 52
    coat_of_arms = Image.fromarray(heraldry.shield(emblems, coat, w, h, heraldry.outline(w, h, 0.42), 3, (w / 2, h * 0.41), (30, 28)), "RGBA")
    face = Image.new("RGBA", (64, 64))
    shape = Image.new("RGBA", (64, 64))
    shape.paste(coat_of_arms, (10, 10))
    dark = shape.getchannel("A").filter(ImageFilter.MaxFilter(5))
    face.paste((*OUT, 255), (0, 0, 64, 64), dark)
    face.alpha_composite(shape)
    out.paste(face, (0, 128))
    for part, at in zip(_ribbon(field), ((64, 128), (80, 128), (96, 128))):
        out.paste(part, at)
    return out
