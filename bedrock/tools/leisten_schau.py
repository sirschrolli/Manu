#!/usr/bin/env python3
"""Zeichnet unsere Bossleisten ohne Spiel: leisten_schau.py PAKET BILD.png [LEISTE:LEBEN[:SEKUNDE[:ZUSTAND,ZUSTAND…]] …]

Liest rp/ui/kaw_bosse.json (samt Bewegungen und Bilderstreifen) und malt, was zu diesem Zeitpunkt zu sehen wäre. Zustände: schild, zorn, treffer, heilt,
phase0 bis phase2 (dieser Edelstein zerspringt gerade). Ohne Angaben: eine Auswahl. Schrift ist nur ungefähr; geprüft werden Bilder, Lage und Bewegung."""
import json
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ZOOM, WIDE, HIGH = 4, 200, 58
LEFT, TOP, BAND = (WIDE - 180) // 2, 18, 6
SHOW = ["fire:0.8:0.4", "ice:0.5:0.7:zorn", "nature:0.28:1:treffer", "star:0.72:1.1:schild", "mage_lightning:0.66:0.12:phase0", "shadow:0.3:0.32:phase1,zorn", "water:0.63:0.55", "mystic:0.7:0.2:heilt",
        "earth:0.9:0.9", "forge:0.4:0.3:zorn", "anni:0.6:0.6", "schrolli_true:0.2:0.9"]


class Painter:
    def __init__(self, pack: Path):
        self.rp = pack / "rp"
        self.ui = json.loads((self.rp / "ui/kaw_bosse.json").read_text(encoding="utf-8"))
        self.names = dict(line.split("=", 1) for line in (self.rp / "texts/de_DE.lang").read_text(encoding="utf-8").splitlines() if "=" in line)
        self.font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", round(5.9 * ZOOM))
        self.bars = {key.split("@")[0]: own for row in self.ui["feld"]["controls"] for control in next(iter(row.values()))["controls"] for key, own in control.items() if "$bild" in own}

    def at(self, name: str, t: float):
        """Wert einer Bewegung zur Zeit `t`; sie gehen über „next“ ineinander über."""
        move = self.ui[name.split(".")[1]]
        if move["anim_type"] == "flip_book":
            return [move["initial_uv"][0], move["initial_uv"][1] + int(t * move["fps"]) % move["frame_count"] * move["frame_step"]]
        while t > move["duration"]:
            t -= move["duration"]
            move = self.ui[move["next"].split(".")[1]]
        k, a, b = t / move["duration"], move["from"], move["to"]
        return [x + (y - x) * k for x, y in zip(a, b)] if isinstance(a, list) else a + (b - a) * k

    def bar(self, name: str, life: float, t=0.5, states=()) -> Image.Image:
        own, canvas = self.bars[name], Image.new("RGBA", (WIDE * ZOOM, HIGH * ZOOM))
        value = lambda v: self.at(v, t) if isinstance(v, str) and v.startswith("@") else v  # noqa: E731
        frame = {key.split("@")[0]: c for control in self.ui["leiste"]["controls"] for key, c in control.items()}

        def draw(c, shift=(0, 0), window=None, field=None):
            texture = own[c["texture"]] if c["texture"].startswith("$") else c["texture"]
            (u, v), (w, h) = field or value(c["uv"]), c["uv_size"]
            image = Image.open(self.rp / f"{texture}.png").convert("RGBA").crop((u, v, u + w, v + h))
            size = [w, h] if isinstance(c["size"][0], str) else c["size"]
            image = image.resize([round(s * ZOOM) for s in size], Image.Resampling.NEAREST)
            if c.get("clip_direction"):
                image.paste((0, 0, 0, 0), (round(image.width * (life if w == 182 else (48 + 182 * life) / 240)), 0, *image.size))
            r, g, b, a = image.split()
            if c.get("grayscale"):
                r = g = b = image.convert("L")
            tint = own["$farbe"] if c.get("color") == "$farbe" else c.get("color", (1, 1, 1))
            alpha = value(c.get("alpha", 1))
            image = Image.merge("RGBA", [band.point(lambda p, f=f: round(p * f)) for band, f in zip((r, g, b, a), (*tint, alpha))])
            x, y = value(c.get("offset", (0, 0)))
            layer = Image.new("RGBA", canvas.size)
            layer.paste(image, (round((LEFT + x + shift[0]) * ZOOM), round((TOP + y + shift[1]) * ZOOM)))
            if window:
                cut = Image.new("RGBA", canvas.size)
                left, top, wide, high = window
                area = (round((LEFT + left) * ZOOM), round((TOP + top) * ZOOM), round((LEFT + left + wide) * ZOOM), round((TOP + top + high) * ZOOM))
                cut.paste(layer.crop(area), area[:2])
                layer = cut
            canvas.alpha_composite(layer)

        def cloud(name, field, c=None, shift=(0, 0), window=None):
            """Was um die Leiste schwebt: ein Fenster, darin ziehen oder funkeln die Punktebilder."""
            c = c or self.ui[name.split(".")[1]]
            if c["type"] == "image":
                return draw(c, shift, window, field)
            x, y = value(c.get("offset", (0, 0)))
            shift = (shift[0] + x, shift[1] + y)
            if c.get("clips_children"):
                window = (*shift, *c["size"])
            for control in c.get("controls", ()):
                cloud(name, field, next(iter(control.values())), shift, window)

        draw(frame["leer"])
        draw(frame["voll"])
        for state, key in (("treffer", "getroffen"), ("heilt", "heilt")):
            if state in states:
                draw(frame[key])
        if "schild" in states:
            draw(frame["schild"]["controls"][0]["glas"])
        draw(frame["rahmen"])
        for i in range(2):
            glint = frame[f"glanz_{i}"]
            x = value(glint["offset"])[0]
            draw(glint["controls"][0]["hell"], (x, 0), (x, -TOP, glint["size"][0], HIGH))
        burst = next((int(s[5:]) for s in states if s.startswith("phase")), None)
        if burst is not None:
            draw(frame["blitz"])
        draw(frame["bildnis"])
        if "treffer" in states:
            draw(frame["schmerz"])
        for control in self.ui[own["$steine"].split(".")[1]]["controls"]:
            for key, more in control.items():
                part, ref = key.split("@")
                piece, mark = self.ui[ref.split(".")[1]], int(ref.rsplit("_", 1)[1]) / 100
                if part.startswith("stein") and life > mark or part.startswith("nah") and mark < life < mark + 0.08 or part == "glut" and life <= mark:
                    draw(piece)
                elif part in ("mehr", "sturm") and life <= mark:
                    cloud(own["$art"], more["$feld"])
                elif part == f"splitter_{burst}":
                    for half in piece["controls"]:
                        draw(next(iter(half.values())), piece["offset"])
        cloud(own["$art"], frame["schweben"]["$feld"])
        cloud(own["$art_auch"], frame["schweben_auch"]["$feld"])
        if "zorn" in states:
            draw(frame["zorn"])
        if "schild" in states:
            draw(frame["schild"]["controls"][1]["zeichen"])
        self.title(canvas, own, frame["band"], burst is not None)
        return canvas

    def title(self, canvas, own, band, white) -> None:
        text, pen = self.names.get(own["$name"], own["$name"]).split("\t")[0], ImageDraw.Draw(canvas)
        half = pen.textlength(text, font=self.font) / 2 / ZOOM + 3
        sheet, parts = Image.open(self.rp / f"{own['$bild']}.png").convert("RGBA"), {key: c for control in band["controls"] for key, c in control.items()}
        for key, x, wide in (("tuch", WIDE / 2 - half, 2 * half), ("links", WIDE / 2 - half - 12, None), ("rechts", WIDE / 2 + half, None)):
            (u, v), (w, h), size = parts[key]["uv"], parts[key]["uv_size"], parts[key]["size"]
            image = sheet.crop((u, v, u + w, v + h)).resize((round((wide or size[0]) * ZOOM), round(size[1] * ZOOM)), Image.Resampling.NEAREST)
            canvas.alpha_composite(image, (round(x * ZOOM), BAND * ZOOM))
        x, y = WIDE / 2 * ZOOM, (BAND + 5.6) * ZOOM
        pen.text((x + 2, y + 2), text, font=self.font, fill=(20, 20, 20), anchor="mm")
        pen.text((x, y), text, font=self.font, fill=(255, 255, 255) if white else tuple(round(c * 255) for c in own["$farbe"]), anchor="mm")


def main() -> None:
    painter, jobs = Painter(Path(sys.argv[1])), sys.argv[3:] or SHOW
    sheet = Image.new("RGBA", (2 * WIDE * ZOOM, (len(jobs) + 1) // 2 * HIGH * ZOOM), (96, 132, 168, 255))
    for i, job in enumerate(jobs):
        name, life, t, states = (job.split(":") + ["1", "0.5", ""][job.count(":"):])[:4]
        sheet.alpha_composite(painter.bar(name, float(life), float(t), [s for s in states.split(",") if s]), (i % 2 * WIDE * ZOOM, i // 2 * HIGH * ZOOM))
    sheet.convert("RGB").save(sys.argv[2])
    print(f"{len(jobs)} Leisten gezeichnet, {len(painter.bars)} gibt es")


main()
