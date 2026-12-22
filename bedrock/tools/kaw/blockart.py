"""Eigene kleine Zeichnungen für Blöcke, die in Bedrock ein anderes Bild brauchen als in Java: Zeichenkarten, je Zeichen ein Pixel."""
from __future__ import annotations

import random

import numpy as np

# ==================================================================================================================== Buntglas
#: Drei Fenstermuster neu gezeichnet: Die Rosette ist hier eine Blüte, aus dem Kreuz wurde ein Turm, und der Wappenschild trägt einen goldenen
#: Schrägbalken. Zeichen wie im Werkzeug der Java-Mod: # Blei, . Grundglas, o Motivglas, y Goldglas, w Klarglas.
WINDOWS = {
    "rose": ["################",
             "#..............#",
             "#.....####.....#",
             "#...##oooo##...#",
             "#..#oo#ww#oo#..#",
             "#..#o#oooo#o#..#",
             "#.#o#oo##oo#o#.#",
             "#.#owo#yy#owo#.#",
             "#.#owo#yy#owo#.#",
             "#.#o#oo##oo#o#.#",
             "#..#o#oooo#o#..#",
             "#..#oo#ww#oo#..#",
             "#...##oooo##...#",
             "#.....####.....#",
             "#..............#",
             "################"],
    "cross": ["################",
              "#..##..##..##..#",
              "#.#oo##oo##oo#.#",
              "#.#oo##oo##oo#.#",
              "#.#oooooooooo#.#",
              "#..##########..#",
              "#...#oooooo#...#",
              "#...#oo##oo#...#",
              "#...#o#yy#o#...#",
              "#...#o#yy#o#...#",
              "#...#oo##oo#...#",
              "#...#oooooo#...#",
              "#..##o#ww#o##..#",
              "#.#ooo#ww#ooo#.#",
              "#.############.#",
              "################"],
    "shield": ["################",
               "#..............#",
               "#..##########..#",
               "#.#yy#ooooooo#.#",
               "#.#yyy#oooooo#.#",
               "#.##yyy#ooooo#.#",
               "#.#w#yyy#oooo#.#",
               "#.#ww#yyy#ooo#.#",
               "#.#www#yyy#oo#.#",
               "#.#wwww#yyy#o#.#",
               "#.#wwwww#yyy##.#",
               "#..#wwwww#yy#..#",
               "#...#wwwww##...#",
               "#....##ww##....#",
               "#......##......#",
               "################"],
}
_LEAD = {"hell": (0x66, 0x6B, 0x74, 255), "mitte": (0x47, 0x4C, 0x55, 255), "dunkel": (0x33, 0x37, 0x3E, 255)}
_GOLD = ((0xC8, 0x8E, 0x2C), (0xDE, 0xAE, 0x44), (0xF0, 0xCC, 0x68), (0xFA, 0xE4, 0x9A))
_CLEAR = ((0xD4, 0xDE, 0xE0), (0xE4, 0xEC, 0xEC), (0xF2, 0xF6, 0xF4), (0xFC, 0xFE, 0xFA))


def window(name: str) -> dict:
    """Die drei Schichten eines Musters: ground und figure (grau, noch zu färben), lead (Blei, Gold und Klarglas)."""
    grid, rnd = WINDOWS[name], random.Random("fenster:" + name)
    out = {k: np.zeros((16, 16, 4), np.uint8) for k in ("ground", "figure", "lead")}
    glass = lambda x, y: grid[y][x] != "#"  # noqa: E731
    for y in range(16):
        for x in range(16):
            c = grid[y][x]
            if c == "#":
                bright = y == 0 or x == 0 or (y < 15 and x < 15 and (glass(x, y - 1) or glass(x - 1, y)))
                dark = y == 15 or x == 15 or glass(x, y + 1) or glass(x + 1, y)
                out["lead"][y, x] = _LEAD["hell" if bright else "dunkel" if dark else "mitte"]
                continue
            near = sum(grid[y + b][x + a] != c for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            value = 1 - 0.06 * near + (0.06 if not glass(x, y - 1) and not glass(x - 1, y) else 0) + rnd.uniform(-0.035, 0.035)
            bubble = rnd.random() < 0.05
            if c in ".o":
                v = round(min(255, 226 * value + 22 * bubble))
                out["ground" if c == "." else "figure"][y, x] = (v, v, v, 172)
            else:
                ramp = _GOLD if c == "y" else _CLEAR
                out["lead"][y, x] = (*ramp[3 if bubble else 2 if value > 1 else 1 if value > 0.9 else 0], 200 if c == "y" else 150)
    return out


# ==================================================================================================================== Bunte Zeichenkarten
_SEA = {"a": 0x0B1D22, "b": 0x12303A, "c": 0x1B4652, "d": 0x2A6470, "e": 0x3F8B93, "r": 0x4A0F1E, "s": 0x7C1830, "t": 0xB52A45, "u": 0xE8586A, "v": 0xFFB3A8,
        "x": 0x140609}
#: Das Herz des Schlunds: Tiefseestein mit Saugnäpfen, in der Mitte ein rot glimmendes Auge mit schmaler Pupille
KRAKEN = ["abbbcbbbbbbcbbba",
          "bcddcbcddcbcddcb",
          "bdeadcbbbbcdaedb",
          "bdaadbrssrbdaadb",
          "bcddbrsttsrbddcb",
          "cbbbrstuutsrbbbc",
          "bcbrstuxxutsrbcb",
          "bdbstuvxxvutsbdb",
          "bdbstuuxxuutsbdb",
          "bcbrstuxxutsrbcb",
          "cbbbrstxxtsrbbbc",
          "bcddbrsttsrbddcb",
          "bdaadbrssrbdaadb",
          "bdeadcbbbbcdaedb",
          "bcddcbcddcbcddcb",
          "abbbcbbbbbbcbbba"]


def chart(rows: list, colors: dict) -> np.ndarray:
    out = np.zeros((len(rows), len(rows[0]), 4), np.uint8)
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != " ":
                v = colors[c]
                out[y, x] = (v >> 16 & 255, v >> 8 & 255, v & 255, 255)
    return out


def kraken_core() -> np.ndarray:
    return chart(KRAKEN, _SEA)
