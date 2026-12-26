#!/usr/bin/env python3
"""Was ein Gerät in einer Minute zu tun bekommt: last.py PROTOKOLL PAKET [ZEILEN]

Liest die Summen der Proben „stille“, „last_dorf“ und „last_kampf“ (tests/lib/zaehler.js) und rechnet dazu, wie viele Klangdateien das Gerät dabei NEU
auspackt: Was nicht gestreamt wird, packt es beim ersten Abspielen ganz aus und behält es. Welche Spielart eines Lauts erklingt, würfelt das Gerät –
darum hundertmal gewürfelt und gemittelt. Längen stehen in den Dateien des Pakets (mit --ohne-ton gebaut: in denen der Java-Mod, KAW_JAVA)."""
import json
import os
import random
import re
import sys
from collections import Counter
from pathlib import Path

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
from kaw import audio  # noqa: E402


def main():
    log, rp = Path(sys.argv[1]).read_text(encoding="utf-8", errors="replace"), Path(sys.argv[2]) / "rp"
    most = int(sys.argv[3]) if len(sys.argv) > 3 else 24
    sounds = json.loads((rp / "sounds/sound_definitions.json").read_text(encoding="utf-8"))["sound_definitions"]
    java = Path(os.environ.get("KAW_JAVA", "/home/claude/manu")) / "src/main/resources/assets/kingdomsatwar/sounds"
    known = {}

    def length(name):
        if name not in known:
            file = next((f for f in (rp / f"{name}.ogg", java / f"{name.removeprefix('sounds/kaw/')}.ogg") if f.is_file()), None)
            known[name] = audio.length(file.read_bytes()) if file else (0, 1)
        return known[name]

    phases = {}                                              # je Abschnitt mehrere Zeilen: Sehr lange schreibt der Server nicht heil ins Protokoll
    for label, seconds, text in re.findall(r"\[KAW\] SUMME (\S+) (\d+) (\{.*\})", log):
        phases.setdefault((label, int(seconds)), {}).update(json.loads(text))
    for (label, seconds), sums in phases.items():
        kinds = Counter()
        for key, n in sums.items():
            kinds[key.split(" ")[0]] += n
        minute = 60 / seconds
        print(f"== {label} ({seconds} s), je Minute: " + ", ".join(f"{k} {n * minute:.0f}" for k, n in kinds.most_common(18)))
        for key, n in list(sums.items())[:most]:
            print(f"   {n * minute:7.1f}  {key[:100]}")
        played = [(int(at), name, int(n or 1)) for at, name, n in re.findall(r"(\d+):([^\s*]+)(?:\*(\d+))?", " ".join(re.findall(rf"\[KAW\] KLÄNGE {label} {seconds} (.*)", log)))]
        files = unpacked = streams = longest = 0
        for _ in range(100):
            have = set()
            for _, name, times in played:
                for _ in range(times):
                    entries = [{"name": s} if isinstance(s, str) else s for s in sounds.get(name, {}).get("sounds", [])]
                    if not entries:
                        continue
                    pick = random.choices(entries, [e.get("weight", 1) for e in entries])[0]
                    if pick.get("stream"):
                        streams += 1
                    elif pick["name"] not in have:
                        have.add(pick["name"])
                        files += 1
                        whole, channels = length(pick["name"])
                        unpacked += whole * channels
                        longest = max(longest, whole * channels)
        own = sum(n for _, name, n in played if name in sounds)
        print(f"   KLÄNGE: {own * minute:.0f} eigene je Minute, dabei neu ausgepackt {files / 100 * minute:.1f} Dateien je Minute, {unpacked / 100 * minute:.1f} s Klang (Stereo zählt doppelt), "
              f"der längste {longest:.1f} s; gestreamt {streams / 100 * minute:.1f} je Minute")


if __name__ == "__main__":
    main()
