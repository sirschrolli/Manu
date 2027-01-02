#!/usr/bin/env python3
"""Zeichnet unsere Bossleisten, wie sie das Gerät zeigen soll: leisten_schau.py PAKET BILD.png [--alle ZUSTAND | LEISTE:LEBEN[:SEKUNDE[:ZUSTAND,ZUSTAND…]][+LEISTE:…] …]

Baut rp/ui/kaw_bosse.json mit dem Rechenmodell (tools/kaw/jsonui.py) auf, gibt ihm die Nachricht, die scripts/boss/core/gauge.js schickt, und malt den Bildschirm der PlayStation
(960 × 540 Punkte, zwei Bildpunkte je Punkt). Mit „+“ verbundene Leisten stehen zugleich da. Zustände: schild, zorn, treffer, heilt, phase, auf, ab, gleitet, en.
`--alle ZUSTAND` malt alle Leisten untereinander, nur den oberen Rand; `--visier 6:0.5 6:1:5:48` den ganzen Bildschirm mit der Warnanzeige der Himmelswacht (Farbe, wie weit
geladen, Richtung in Sechzehnteln, Entfernung), `--karte anni2 phasmor:i:0.2` den mit der großen Karte (i kommt, s steht, x geht; Sekunde). Am Ende steht, was dem Rechenmodell aufgefallen ist."""
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
from kaw import bosscard, bossbars, jsonui, lordbars, skyward  # noqa: E402

WIDE, HIGH, ZOOM = 960, 540, 2
SHOW = ["fire:0.8:0.4", "ice:0.5:0.7:zorn", "nature:0.28:0.1:treffer", "star:0.72:1.1:schild", "phasmor:0.5:0.12:phase", "world_eater:0.3:0.32:zorn", "anni2:0.63:0.55+mystic:0.7+earth:0.3",
        "schrolli_true:0.2:0.9:en"]


def message(bars: list, lang="d", sight=skyward.NONE, card=bosscard.NONE) -> str:
    """Die Nachricht: `bars` = [(Leiste, Leben, Zustände), …]."""
    out = f"{bossbars.HEAD}{lang}"
    blank = {name: none for name, _, none in bossbars.FIELDS}
    for bar, life, states in bars:
        phases, now = bossbars.BARS[bar]["phases"], dict(blank)
        number, passed = list(bossbars.BARS).index(bar) + 1, sum(life <= f for f in phases)
        trail = min(1.0, life + 0.09) if {"treffer", "gleitet"} & set(states) else life
        soon = life - 0.03 if "gleitet" in states else life
        now.update(id=f"b{number:03}", mehr=f"c{number if passed else 0:03}", sturm=f"d{number if passed == len(phases) else 0:03}")
        if own := bossbars.BARS[bar].get("herrscher"):                     # (Zustand „fest“ und eine Zahl: so viel Standfestigkeit, etwa fest20)
            hold = next((int(state[4:]) for state in states if state.startswith("fest")), 99)
            now.update(haltung=f"p{hold:02}", krone=lordbars.crown(list(lordbars.STYLES).index(own), list(bossbars.BARS).index(bar) % 6) if own in lordbars.STYLES else "z", taumelt="a" if "taumelt" in states else "o")
        for name, letter, value in (("deckt", "l", life), ("jetzt", "n", life), ("gleich", "s", soon), ("spur", "q", trail), ("spurjetzt", "t", trail), ("spurgleich", "u", trail - 0.04 if "gleitet" in states else trail)):
            now[name] = f"{letter}{round(value * 1000):04}"
        for i, f in enumerate(phases):
            now[f"stein{i + 1}"] = "x" if life > f else "o"
        near = next((i for i, f in enumerate(phases) if 0 < life - f < 0.08), None)
        now["nah"] = "o" if near is None else "abc"[near]
        for name in ("schild", "zorn"):
            now[name] = "x" if name in states else "o"
        for name in ("treffer", "heilt", "phase"):
            now[name] = "a" if name in states else "o"
        if "phase" in states and passed:
            now["bricht"] = bossbars.LETTERS[bossbars.marks().index(phases[passed - 1])]
        now["steht"] = "i" if "auf" in states else "x" if "ab" in states else "o"
        out += "".join(now[name] for name, _, _ in bossbars.FIELDS)
    free = any(bossbars.BARS[bar].get("frei") for bar, _, _ in bars)            # ein Herrscher, dessen Namen das Gerät schreibt (der längste, den es gibt)
    return out + "".join(none for *_, none in bossbars.FIELDS) * (bossbars.PLACES - len(bars)) + sight + card + (("Markgräfin Kunigunde die Freigebige" if lang == "d" else "Margravine Kunigunde the Generous") if free else "")


class Screen:
    """Der Bildschirm eines Spielers."""

    def __init__(self, rp: Path):
        self.rp, self.painter, self.size, self.touch = rp, jsonui.Painter(rp, ZOOM), (WIDE, HIGH), False
        self.screens = jsonui.Screens(rp / "ui")
        self.screens.spaces["kaw_bosse"]["schau"] = ({"type": "panel", "size": ["100%", "100%"], "controls": [{"kaw_post_vorrat": {"type": "panel", "size": [1, 1], "property_bag": {"#p": "v1"}}}, {"kaw_bosse_post@kaw_bosse.post": {}}, {"kaw_bosse_leisten@kaw_bosse.leisten": {}}, {"kaw_visier@kaw_bosse.visier": {}}]}, "")

    def draw(self, bars: list, t=0.5, lang="d", ground=(112, 128, 144), sight=skyward.NONE, card=bosscard.NONE) -> Image.Image:
        root, text = jsonui.grow(self.screens, "schau@kaw_bosse.schau", {}, {}, "kaw_bosse"), message(bars, lang, sight, card)
        world = {"#hud_subtitle_text_string": text, "#boss_hud_padding": False, "#boss_hud_touch_padding": self.touch}
        jsonui.settle(root, world | {"#hud_subtitle_text_string": ""}, frames=2)
        jsonui.announce(root, "hud_title_text_factory", "hud_title_text", {"$subtitle_text": text, "$title_text": "kaw:z"})
        jsonui.settle(root, world, frames=12)
        for node in root.walk():
            node.clock = t
        jsonui.measure(root, (0, 0, *self.size))
        image = Image.new("RGBA", tuple(v * ZOOM for v in self.size), (*ground, 255))
        self.painter.paint(image, root)
        return image


def main() -> None:
    pack, target, wanted = Path(sys.argv[1]), Path(sys.argv[2]), sys.argv[3:]
    screen = Screen(pack / "rp" if (pack / "rp").is_dir() else pack)
    strip = (290, 0, 1720, 196)                               # so weit reicht eine große Leiste
    if wanted[:1] == ["--visier"]:
        shots = []
        for i, one in enumerate(wanted[1:]):
            code, share, *hunt = one.split(":")
            step = bossbars.LETTERS[round(float(share) * (skyward.STEPS - 1))]
            shots.append(screen.draw([("fire", 0.7, [])], 0.3, "de"[i % 2], (96, 120, 168), f"f{code}{step}" + (f"{bossbars.LETTERS[int(hunt[0])]}m{int(hunt[1]):03}" if hunt else "om000")))
        across, wide, high = 2, WIDE * ZOOM, HIGH * ZOOM
    elif wanted[:1] == ["--karte"]:
        shots = []
        for i, one in enumerate(wanted[1:]):
            name, step, time = (*one.split(":"), "s", "0.5")[:3]
            shots.append(screen.draw([(name, 0.7, [])], float(time), "de"[i % 2], (96, 120, 168), card=f"b{list(bossbars.BARS).index(name) + 1:03}{step}"))
        across, wide, high = 2, WIDE * ZOOM, HIGH * ZOOM
    elif wanted[:1] == ["--alle"]:
        states = wanted[1].split(",") if len(wanted) > 1 else []
        life = {"voll": 1.0, "halb": 0.5, "letzte": 0.2}
        level = next((v for k, v in life.items() if k in states), 0.62)
        shots = [screen.draw([(bar, level, states)], 0.08 if "treffer" in states else 0.7, "e" if "en" in states else "d").crop(strip) for bar in bossbars.BARS]
        across, wide, high = 3, strip[2] - strip[0], strip[3] - strip[1]
    else:
        shots = []
        for one in wanted or SHOW:
            bars, time, lang = [], 0.5, "d"
            for part in one.split("+"):
                name, life, *rest = part.split(":")
                states = rest[1].split(",") if len(rest) > 1 else []
                time, lang = float(rest[0]) if rest else time, "e" if "en" in states else lang
                bars.append((name, float(life), states))
            shots.append(screen.draw(bars, time, lang).crop((*strip[:3], strip[3] if len(bars) == 1 else 330)))
        across, wide, high = 1, strip[2] - strip[0], max(s.height for s in shots)
    out = Image.new("RGB", (across * wide, -(-len(shots) // across) * high), (112, 128, 144))
    for i, shot in enumerate(shots):
        out.paste(shot.convert("RGB"), (i % across * wide, i // across * high))
    out.save(target)
    odd = [f"{path}: {why}: {text}" for path, text in jsonui.expressions(jsonui.read(screen.rp / "ui/kaw_bosse.json")) if (why := jsonui.misread(text))]
    for line in [*odd, *sorted(screen.painter.problems), *sorted(set(jsonui.trouble))]:
        print(line)


if __name__ == "__main__":
    main()
