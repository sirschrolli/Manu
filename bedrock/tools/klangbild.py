#!/usr/bin/env python3
"""Was klingt zugleich, und wie laut wird es? Mischt aus dem Protokoll der Proben klangbild und klangbild2, was ein Spieler dort hört, und misst es.

    python3 tools/klangbild.py PAKET --ton RP_MIT_TON [--alt PAKET_ALT] [--bild ZIEL.png] PROTOKOLL …

PAKET      der gebaute Ordner (bp und rp), auch ohne Tondateien
--ton      ein rp mit den Tondateien (die ausgelieferte Fassung genügt)
--alt      zum Vergleich eine frühere Fassung: dieselben Augenblicke mit deren Stimmen und Reichweiten
--bild     zeichnet Lautheit und Zahl der Klänge über die Zeit

Je Ort oder Boss: Lautheit in LUFS (die Hälfte der Zeit leiser als …, in fünf von hundert Augenblicken lauter als …, höchstens), wie viele Klänge und Stimmen zugleich,
und Klänge, die mehrmals im selben Augenblick in derselben Stimmlage beginnen: Sie klingen wie ein einziger, viel zu lauter Schlag.
Klänge von Minecraft liegen uns nicht vor: An ihrer Stelle steht ein Rauschstoß, so laut und lang wie ihre Art ungefähr. Schritte fehlen ganz."""
from __future__ import annotations

import argparse
import collections
import json
import math
import random
import re
import subprocess
from pathlib import Path

import numpy as np

RATE = 22050
TRACKS = {"Musik": "#3b6fb6", "Teppich": "#7fb069", "Klänge": "#d9a441", "Stimmen": "#c0392b"}


class Pack:
    def __init__(self, root: Path):
        rp = root / "rp" if (root / "rp").is_dir() else root
        self.sounds = json.loads((rp / "sounds/sound_definitions.json").read_text(encoding="utf-8"))["sound_definitions"]
        voices = json.loads((rp / "sounds.json").read_text(encoding="utf-8"))["entity_sounds"]["entities"]
        self.voices = {k.split(":")[-1]: v for k, v in voices.items()}

    def voice(self, kind: str, look: int, event: str):
        """Was das Gerät zu diesem Ereignis spielt: (Klang, Lautstärke, [tief, hoch])"""
        entry = self.voices.get(kind, {})
        if "variants" in entry:
            woman = re.search(r"look'\), (\d+)\) (>=|==) (\d+)", entry["variants"]["key"])
            if woman:
                rest = look % int(woman[1])
                entry = entry["variants"]["map"]["woman" if (rest >= int(woman[3]) if woman[2] == ">=" else rest == int(woman[3])) else "man"]
        found = entry.get("events", {}).get(event)
        if not found or not isinstance(found, dict):
            return (found, 1, [1, 1]) if found else None
        pitch = found.get("pitch", 1)
        return found["sound"], found.get("volume", 1), pitch if isinstance(pitch, list) else [pitch, pitch]


def calls(root: Path) -> dict:
    """Wesen -> [Pause, wie viel länger höchstens] (Sekunden)"""
    out = {}
    for file in (root / "bp/entities").glob("*.json"):
        data = json.loads(file.read_text(encoding="utf-8"))["minecraft:entity"]
        found = data.get("components", {}).get("minecraft:ambient_sound_interval")
        if found:
            out[data["description"]["identifier"].split(":")[1]] = [found["value"], found["range"]]
    return out


class Mixer:
    def __init__(self, ton: Path, interval: dict):
        self.ton, self.interval, self.waves = ton, interval, {}
        self.noise = np.random.default_rng(5).normal(0, 1, RATE * 3).astype(np.float32)

    def wave(self, path: str):
        if path not in self.waves:
            raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(self.ton / f"{path}.ogg"), "-ac", "1", "-ar", str(RATE), "-f", "f32le", "-"], capture_output=True, check=False).stdout
            self.waves[path] = np.frombuffer(raw, np.float32)
        return self.waves[path]

    def stand_in(self, name: str):
        seconds, level = (2.2, -15) if re.search("explode|thunder", name) else (1.2, -20) if re.search("bell|horn|roar|growl|portal|beacon|anvil", name) else (0.5, -23)
        n = int(seconds * RATE)
        x = self.noise[:n] * np.exp(-np.linspace(0, 4, n)).astype(np.float32)
        return x * (10 ** (level / 20) / math.sqrt(float(np.mean(x[: n // 3] ** 2))))

    def sound(self, pack: Pack, name: str, volume: float, pitch: float, away: float, dice):
        spec = pack.sounds.get(name)
        if spec is None:
            x, near, far = self.stand_in(name), 0, 16 * max(1, volume)
        else:
            take = dice.choice(spec["sounds"])
            take = {"name": take} if isinstance(take, str) else take
            x = (self.wave if take["name"].startswith("sounds/kaw/") else self.stand_in)(take["name"]) * take.get("volume", 1)
            pitch *= take.get("pitch", 1)
            near, far = spec.get("min_distance") or 0, spec.get("max_distance", 0)
            if take.get("is3D") is False or not far:
                near = far = math.inf
        gain = min(1, volume) * (1 if away <= near else max(0, 1 - (away - near) / max(1e-6, far - near)))
        if gain < 0.003 or not len(x):
            return None
        if abs(pitch - 1) > 0.01:
            x = np.interp(np.arange(0, len(x) - 1, pitch), np.arange(len(x)), x).astype(np.float32)
        return x * gain

    def mix(self, pack: Pack, notes: list):
        dice, end = random.Random(7), max(n[0] for n in notes) / 20 + 1
        size = int((end + 6) * RATE)
        tracks, spans, due = {name: np.zeros(size, np.float32) for name in TRACKS}, [], {}

        def lay(track, t, x):
            i = int(t * RATE)
            if x is None or i >= size:
                return
            x = x[: size - i]
            tracks[track][i:i + len(x)] += x
            loud = np.flatnonzero(np.abs(x) > 0.01)
            if len(loud):
                spans.append((t, t + loud[-1] / RATE, track))

        def speak(kind, look, event, t, away):
            found = pack.voice(kind, look, event)
            if found:
                lay("Stimmen", t, self.sound(pack, found[0], found[1], dice.uniform(*found[2]), away, dice))
        for tick, what, *rest in notes:
            t = tick / 20
            if what in ("s", "p"):
                name, away, volume, pitch, *loop = rest
                if name.startswith("kaw.ambient.bed"):                   # (die Schleifen blendet das Script erst auf: ungefähr so laut wie im Freien)
                    x = self.sound(pack, name, 0.3, 1, 0, dice)
                    lay("Teppich", t, None if x is None else np.resize(x, int(min(40, end - t) * RATE)))
                else:
                    lay("Stimmen" if name.startswith("kaw.entity.") else "Klänge", t, self.sound(pack, name, volume, pitch, away, dice))
            elif what in ("playMusic", "queueMusic"):
                x = self.sound(pack, rest[0], rest[2], 1, 0, dice)
                i = int(t * RATE)
                tracks["Musik"][i:] = 0 if x is None else np.resize(x, size - i)
            elif what in ("h", "d"):
                speak(rest[0], rest[1], "hurt" if what == "h" else "death", t, rest[2])
            elif what == "e" and rest[1] in self.interval:                # wer ringsum steht, ruft von selbst
                key, kind, look, away = rest
                pause, more = self.interval[kind]
                at = due.setdefault(key, t + dice.uniform(0, pause))
                while at < t + 3:
                    speak(kind, look, "ambient", max(t, at), away)
                    at += pause + dice.uniform(0, more)
                due[key] = at
        return tracks, spans, end


def loudness(x):
    """Momentane Lautheit (400 ms, ungefähr nach ITU-R BS.1770 gewichtet) alle 100 ms, in LUFS"""
    n = 1 << (len(x) + RATE).bit_length()
    f = np.fft.rfftfreq(n, 1 / RATE)
    weight = f ** 2 / (f ** 2 + 38 ** 2) * 10 ** (np.interp(f, [0, 1000, 2500], [0, 0.7, 4]) / 20)
    y = np.fft.irfft(np.fft.rfft(x, n) * weight, n)[: len(x)].astype(np.float64)
    total, window, starts = np.concatenate([[0], np.cumsum(y ** 2)]), int(0.4 * RATE), np.arange(0, len(x) - int(0.4 * RATE), int(0.1 * RATE))
    return -0.691 + 10 * np.log10((total[starts + window] - total[starts]) / window + 1e-7)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("paket", type=Path)
    parser.add_argument("protokoll", type=Path, nargs="+")
    parser.add_argument("--ton", type=Path, required=True)
    parser.add_argument("--alt", type=Path)
    parser.add_argument("--bild")
    args = parser.parse_args()
    scenes = {}
    for file in args.protokoll:
        for line in file.read_text(encoding="utf-8", errors="replace").splitlines():
            found = re.search(r"KLANGBILD (\w+) (\[\[.*\]\])\s*$", line)
            if found:
                scenes.setdefault(found[1], []).extend(json.loads(found[2]))
    mixer, packs, curves = Mixer(args.ton, calls(args.paket)), {"neu": Pack(args.paket)}, {}
    if args.alt:
        packs = {"alt": Pack(args.alt), **packs}
    print(f"{'':18s}      Lautheit: Mitte   95 %  höchstens | Stimmen: 95 %  höchstens | zugleich: 95 %  höchstens, davon Stimmen")
    for scene, notes in scenes.items():
        for label, pack in packs.items():
            tracks, spans, end = mixer.mix(pack, notes)
            steps = np.arange(int(end * 10)) / 10
            loud = {name: loudness(x)[: len(steps)] for name, x in {**tracks, "zusammen": sum(tracks.values())}.items()}
            count, voices = (np.array([sum(a <= t < b for a, b, track in spans if track in kinds) for t in steps]) for kinds in (("Klänge", "Stimmen"), ("Stimmen",)))
            curves[scene, label] = steps, loud, count, voices
            whole, spoken = loud["zusammen"], loud["Stimmen"]
            print(f"{scene:18s} {label:4s} {np.percentile(whole, 50):12.1f} {np.percentile(whole, 95):6.1f} {whole.max():8.1f}   | {np.percentile(spoken, 95):12.1f} {spoken.max():8.1f}   | "
                  f"{np.percentile(count, 95):12.0f} {count.max():6d} {voices.max():10d}")
        same = collections.Counter((n[0], n[2], n[5]) for n in notes if n[1] == "s")
        for (name, times), often in collections.Counter((name, k) for (_, name, _), k in same.items() if k > 2).items():
            print(f"      {name}: {times}-mal im selben Augenblick und in derselben Stimmlage ({often} Fälle)")
    if args.bild:
        import matplotlib
        matplotlib.use("Agg")
        import matplotlib.pyplot as plt
        fig, axes = plt.subplots(len(scenes), 2, figsize=(17, 2.6 * len(scenes)), squeeze=False, gridspec_kw={"width_ratios": [3, 2]})
        for (left, right), scene in zip(axes, scenes):
            if args.alt:
                steps, loud, count, _ = curves[scene, "alt"]
                left.plot(steps, loud["zusammen"], color="#b9b9b9", lw=0.9, label="zusammen, früher")
                right.step(steps, count, color="#b9b9b9", lw=0.9, label="früher")
            steps, loud, count, voices = curves[scene, "neu"]
            for name, color in TRACKS.items():
                left.plot(steps, loud[name], color=color, lw=0.8, label=name)
            left.plot(steps, loud["zusammen"], color="black", lw=1, label="zusammen")
            right.step(steps, count, color="black", lw=0.9, label="alle Klänge")
            right.step(steps, voices, color=TRACKS["Stimmen"], lw=0.9, label="Stimmen")
            left.set(ylim=(-60, 0), ylabel="LUFS")
            left.set_title(scene, loc="left", fontsize=10)
            right.set_ylabel("zugleich")
            for ax in (left, right):
                ax.grid(alpha=0.25)
        axes[0][0].legend(ncol=6, fontsize=7)
        axes[0][1].legend(ncol=3, fontsize=7)
        plt.tight_layout()
        plt.savefig(args.bild, dpi=80)


if __name__ == "__main__":
    main()
