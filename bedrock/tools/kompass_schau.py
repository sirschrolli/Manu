#!/usr/bin/env python3
"""Der Wegkompass in der Hand: zeichnet, was der Spieler sieht, und prüft, dass jede Nummer des Scripts das richtige Bild zeigt.

    kompass_schau.py PAKET BILD.png      Ich-Sicht (16:9), beide Hände: links Java, daneben Bedrock mit der Nadel nach vorn, rechts, hinten, links
    kompass_schau.py PAKET --pruefen     alle 32 Nummern vom Anfang bis kurz vor dem Ende ihrer Spanne: das Bild wie in Java? Ohne Wartezeit das ruhende?

Gerechnet wird mit dem gebauten Paket: den Formeln des Attachables (pre_animation), der Bildregel (render_controllers) und seiner Haltung (kaw/needle.py)."""
import argparse
import json
import re
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
import haltung  # noqa: E402
from kaw import itemrender as render, needle  # noqa: E402
from kaw.common import MOD  # noqa: E402

WAYS = {0: "vorn", 8: "rechts", 16: "hinten", 24: "links"}


class Hand:
    """Das Attachable des Wegkompasses, gelesen wie vom Spiel."""

    def __init__(self, package: Path):
        self.rp, self.bedrock = package / "rp", haltung.Bedrock(package)
        self.about = json.loads((self.rp / f"attachables/{needle.NAME}.json").read_text(encoding="utf-8"))["minecraft:attachable"]["description"]
        self.rule = self.bedrock.controllers[self.about["render_controllers"][0]]
        script = (package / "bp/scripts/data/windows.js").read_text(encoding="utf-8")
        self.said = json.loads(re.search(r"export const NEEDLE = (\{.*?\});", script)[1])

    def picture(self, ticks: float) -> str:
        """Welches Bild gilt, wenn so viele Ticks Wartezeit übrig sind."""
        env = {f"cooldown_time_remaining({self.said['sign']})": ticks / 20}
        for line in self.about["scripts"]["pre_animation"]:
            haltung.molang(line + "0", env)
        array, index = re.fullmatch(r"(Array\.\w+)\[(.+)\]", self.rule["textures"][0]).groups()
        pictures = self.rule["arrays"]["textures"][array]
        return self.about["textures"][pictures[int(haltung.molang(index, env)) % len(pictures)].removeprefix("Texture.")]

    def wait(self, number: int, gone: int = 0) -> int:
        """Die Wartezeit, die das Script für ein Bild setzt (story/waystones.js `show`), `gone` Ticks später."""
        return self.said["base"] + (number + 1) * self.said["step"] - 20 - gone


def java(number: int) -> str:
    return f"item/{needle.NAME}_{(needle.AHEAD + number) % 32:02d}"


def check(hand: Hand) -> list:
    wrong, count = [], hand.said["count"]
    # aufgefrischt wird nach einer halben Spanne; bis das ankommt, darf noch eine Sekunde vergehen
    for number in range(count):
        for gone in range(0, hand.said["step"] // 2 + 21):
            path = hand.picture(hand.wait(number, gone))
            if not path.endswith(java(number)):
                wrong.append(f"Nummer {number} nach {gone} Ticks: {path}")
                break
    if not hand.picture(0).endswith(java(0)):
        wrong.append(f"ohne Wartezeit: {hand.picture(0)}")
    for number in range(count):
        mine, theirs = (np.asarray(Image.open(f).convert("RGBA")) for f in (hand.rp / (hand.picture(hand.wait(number)) + ".png"), haltung.CTX.source(f"assets/{MOD}/textures/{java(number)}.png")))
        if not np.array_equal(mine, theirs):
            wrong.append(f"Bild {number} ist nicht das von Java")
    return wrong


def board(hand: Hand, size=(426, 240)) -> Image.Image:
    sheet = Image.new("RGB", (5 * (size[0] + 4), 2 * (size[1] + 16)), (24, 26, 34))
    pen = ImageDraw.Draw(sheet)

    def tile(column, row, faces, image, title):
        picture = haltung.picture_first([(face[0], face[1], image, face[3]) for face in faces], size).convert("RGB")
        middle = ImageDraw.Draw(picture)
        middle.line((size[0] // 2 - 5, size[1] // 2, size[0] // 2 + 5, size[1] // 2), fill=(255, 255, 255))
        middle.line((size[0] // 2, size[1] // 2 - 5, size[0] // 2, size[1] // 2 + 5), fill=(255, 255, 255))
        sheet.paste(picture, (column * (size[0] + 4), row * (size[1] + 16) + 14))
        pen.text((column * (size[0] + 4) + 3, row * (size[1] + 16) + 1), title, fill=(230, 220, 190))

    ref = haltung.MODELS.model(f"{MOD}:item/{needle.NAME}_{needle.AHEAD:02d}")
    model = ref | {"elements": render.flat(haltung.MODELS.texture(ref["textures"]["layer0"]))}
    for row, side in enumerate(("right", "left")):
        s, shown = 1 if side == "right" else -1, haltung.display(model, True, side)
        plain = render.quads(haltung.MODELS, model, render.move(0.56 * s, -0.52, -0.72) @ render.display_matrix(shown, side == "left"))
        tile(0, row, plain, haltung.MODELS.texture(ref["textures"]["layer0"]), f"Java, {'rechte' if s > 0 else 'linke'} Hand")
        faces = hand.bedrock.faces(needle.NAME, True, side, {"held": -1.0})
        for column, (number, way) in enumerate(WAYS.items(), 1):
            tile(column, row, faces, Image.open(hand.rp / (hand.picture(hand.wait(number)) + ".png")).convert("RGBA"), f"Bedrock, Nadel nach {way}")
    return sheet


def main() -> None:
    p = argparse.ArgumentParser()
    p.add_argument("paket", type=Path)
    p.add_argument("bild", nargs="?")
    p.add_argument("--pruefen", action="store_true")
    a = p.parse_args()
    hand = Hand(a.paket)
    if a.bild:
        board(hand).save(a.bild)
        print(a.bild)
    if a.pruefen:
        wrong = check(hand)
        print(f"Kompassnadel: {hand.said['count']} Nummern, " + ("alle wie in Java" if not wrong else "FALSCH: " + "; ".join(wrong[:6])))
        sys.exit(bool(wrong))


if __name__ == "__main__":
    main()
