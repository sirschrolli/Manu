"""Wie flüssig läuft es auf dem Gerät? Zählt in einem Film (60 Bilder je Sekunde) die Bilder, die nur das vorige wiederholen.

    python3 tools/film_takt.py FILM [--von 0] [--dauer 60] [--blatt BILD.jpg]     Bilder je Sekunde für jede halbe Sekunde; das Blatt zeigt dazu, was gerade zu sehen war

Ein Film sagt nur etwas, wo sich das Bild bewegt. In einer Bewegung liegt zwischen „neu“ (Unterschied über 1,5) und „wiederholt“ (unter 0,8) eine klare Lücke; was
dazwischen übrig bleibt, ist das Rauschen des Films. Steht alles still, gleichen sich auch gezeichnete Bilder: Folgen von mehr als vier gleichen zählen darum nicht mit („·“).
(Wer stattdessen mit dem mittleren Unterschied vergleicht, liegt falsch, sobald mehr als die Hälfte der Bilder fehlt.)
Beim Deuten: nur dieselbe Stelle, dasselbe Tempo und denselben Blick vergleichen. Wer schneller läuft, verliert allein dadurch Bilder."""
import argparse
import subprocess

import numpy as np

WIDE, HIGH, STILL, NEW, LONGEST = 480, 176, 0.8, 1.5, 4


def differences(film: str, start: float, length: float) -> np.ndarray:
    """Mittlerer Unterschied jedes Bildes zum vorigen, ohne die Leiste unten."""
    crop = f"crop=iw:ih*0.65:0:ih*0.05,scale={WIDE}:{HIGH}:flags=area,format=gray"
    pipe = subprocess.Popen(["ffmpeg", "-v", "error", "-ss", str(start), "-t", str(length), "-i", film, "-vf", crop, "-fps_mode", "passthrough", "-f", "rawvideo", "-"], stdout=subprocess.PIPE)
    out, last = [], None
    while len(raw := pipe.stdout.read(WIDE * HIGH)) == WIDE * HIGH:
        now = np.frombuffer(raw, np.uint8).astype(np.int16)
        if last is not None:
            out.append(np.abs(now - last).mean())
        last = now
    return np.array(out)


def judge(d: np.ndarray) -> np.ndarray:
    """1 neu, 2 wiederholt, 0 nicht zu entscheiden."""
    kind, i = np.zeros(len(d), int), 0
    while i < len(d):
        if d[i] >= STILL:
            kind[i], i = 1, i + 1
            continue
        end = i
        while end < len(d) and d[end] < STILL:
            end += 1
        if end - i <= LONGEST and i > 0 and end < len(d) and d[i - 1] > NEW and d[end] > NEW:
            kind[i:end] = 2
        i = end
    return kind


def rate(kind: np.ndarray, least=15):
    new, same = int((kind == 1).sum()), int((kind == 2).sum())
    return round(60 * new / (new + same)) if new + same >= least else None


def sheet(film: str, start: float, rates: list, target: str, wide=320, across=6) -> None:
    from PIL import Image, ImageDraw
    high = wide * 9 // 16
    raw = subprocess.run(["ffmpeg", "-v", "error", "-ss", str(start), "-t", str(len(rates) / 2), "-i", film, "-vf", f"fps=2,scale={wide}:{high}", "-pix_fmt", "rgb24", "-f", "rawvideo", "-"],
                         capture_output=True, check=True).stdout
    shots = np.frombuffer(raw, np.uint8).reshape(-1, high, wide, 3)
    page = Image.new("RGB", (across * (wide + 3), -(-len(shots) // across) * (high + 3)))
    for i, (shot, value) in enumerate(zip(shots, rates)):
        image = Image.fromarray(shot)
        pen = ImageDraw.Draw(image)
        pen.rectangle((0, 0, 66, 11), fill=(0, 0, 0))
        pen.text((2, 0), f"{start + i / 2:.1f}  {value or '·'}", fill=(200, 200, 200) if value is None else (120, 255, 120) if value >= 56 else (255, 230, 90) if value >= 45 else (255, 110, 90))
        page.paste(image, (i % across * (wide + 3), i // across * (high + 3)))
    page.save(target, quality=85)


def main() -> None:
    p = argparse.ArgumentParser()
    p.add_argument("film")
    p.add_argument("--von", type=float, default=0)
    p.add_argument("--dauer", type=float, default=600)
    p.add_argument("--blatt")
    a = p.parse_args()
    kind = judge(differences(a.film, a.von, a.dauer))
    rates = [rate(kind[i:i + 30]) for i in range(0, len(kind) - 29, 30)]
    for row in range(0, len(rates), 20):
        print(f"{a.von + row / 2:6.1f}  " + " ".join(" ·" if v is None else f"{v:2d}" for v in rates[row:row + 20]))
    known = int((kind > 0).sum())
    print(f"in Bewegung {60 * (kind == 1).sum() / max(1, known):.1f} Bilder je Sekunde, gezählt an {known} von {len(kind)} Bildern")
    if a.blatt:
        sheet(a.film, a.von, rates, a.blatt)


if __name__ == "__main__":
    main()
