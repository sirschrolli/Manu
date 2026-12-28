"""Eigene kleine Zeichnungen für Blöcke, die in Bedrock ein anderes Bild brauchen als in Java: Zeichenkarten, je Zeichen ein Pixel."""
from __future__ import annotations

import numpy as np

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


def flames() -> np.ndarray:
    """Flammen für Kerzen (links, 5 × 8 Bildpunkte) und Fackeln (rechts, 7 × 10) in sechs Bildern: ein heller Kern, der sich im Zug wiegt."""
    core, yellow, orange, red = (255, 248, 196), (255, 214, 92), (255, 148, 36), (222, 84, 20)
    out = np.zeros((6, 16, 16, 4), np.uint8)
    for n in range(len(out)):
        phase = n * 2 * np.pi / len(out)
        for left, wide, high in ((0, 5, 8), (7, 7, 10)):
            tall = high - 1 + 0.9 * np.sin(phase * 2 + left)
            for row in range(high):
                up = high - row - 0.5                                  # Höhe über dem Docht
                if up > tall:
                    continue
                t = up / tall
                half = wide / 2 * (0.62 + 0.5 * np.sin(np.pi * min(1, t * 1.5)) ** 2 * (t < 0.67)) * (1 - max(0, t - 0.3) / 0.72) ** 0.8
                middle = left + wide / 2 + np.sin(phase + up * 0.75) * 0.75 * t
                for column in range(wide):
                    d = abs(left + column + 0.5 - middle) / max(half, 0.01)
                    if d > 1 and not (d * half < 0.5):
                        continue
                    heat = d * 0.75 + max(0, t - 0.35) * 0.9
                    out[n, row, left + column] = (*(core if heat < 0.34 else yellow if heat < 0.66 else orange if heat < 1.02 else red), 255)
    return out
