#!/usr/bin/env python3
"""paketvergleich.py ALT.mcaddon NEU.mcaddon – was sich von einer ausgelieferten Fassung zur nächsten wirklich ändert.

Der Bau legt gleiche Bilder zusammen und sortiert nicht immer gleich: Hunderte Dateien sehen dann „anders“ aus, obwohl im Spiel alles bleibt. Das Werkzeug trennt
beides: Es nennt neue und fehlende Dateien, was sich nur in der Reihenfolge unterscheidet, und folgt jedem Verweis auf ein Bild bis zum Bild selbst. Am Ende steht,
was ein Spieler merken könnte. Prüft nebenbei Fassung und Kennungen der Pakete und dass weder Proben noch Schlüssel darin liegen. Liest nur."""
import io
import json
import sys
import zipfile
from collections import Counter

PICTURES = (".png", ".tga", ".jpg")


def read(path):
    files = {}

    def walk(archive, prefix):
        for entry in archive.infolist():
            if entry.is_dir():
                continue
            data = archive.read(entry)
            if entry.filename.endswith((".mcpack", ".zip")):
                walk(zipfile.ZipFile(io.BytesIO(data)), prefix + entry.filename + "!")
            else:
                files[prefix + entry.filename] = data

    walk(zipfile.ZipFile(path), "")
    return files


def pairs(x, y, path=""):
    """Alle Stellen, an denen sich zwei JSON-Werte unterscheiden."""
    if isinstance(x, dict) and isinstance(y, dict):
        for key in sorted(x.keys() | y.keys()):
            yield from pairs(x.get(key), y.get(key), f"{path}/{key}")
    elif isinstance(x, list) and isinstance(y, list) and len(x) == len(y):
        for i, (p, q) in enumerate(zip(x, y)):
            yield from pairs(p, q, f"{path}[{i}]")
    elif x != y:
        yield path, x, y


def main():
    old, new = read(sys.argv[1]), read(sys.argv[2])
    gone, fresh = sorted(old.keys() - new.keys()), sorted(new.keys() - old.keys())
    changed = [name for name in sorted(old.keys() & new.keys()) if old[name] != new[name]]
    contents = {side: {} for side in ("old", "new")}
    for side, files in (("old", old), ("new", new)):
        for name, data in files.items():
            if name.endswith(PICTURES):
                contents[side].setdefault(data, []).append(name)

    def picture(files, name):
        """Das Bild hinter einem Verweis; bei Minecrafts eigenen der Pfad."""
        for root in {file.split("/")[0] for file in files}:
            for end in PICTURES:
                if f"{root}/{name}{end}" in files:
                    return files[f"{root}/{name}{end}"]
        return name

    print(f"{len(old)} -> {len(new)} Dateien; {len(gone)} fort, {len(fresh)} neu, {len(changed)} anders")
    # Ein Bild, das es unter anderem Namen gibt, ist weder neu noch fort
    really = {"fort": [n for n in gone if not (n.endswith(PICTURES) and old[n] in contents["new"])], "neu": [n for n in fresh if not (n.endswith(PICTURES) and new[n] in contents["old"])]}
    order, same, felt = 0, 0, []
    roots = {files_name.split("/")[0] for files_name in new}
    for name in changed:
        if name.endswith(("manifest.json", "contents.json", "textures_list.json")):
            continue
        if name.endswith(".json"):
            spots = list(pairs(json.loads(old[name]), json.loads(new[name])))
            if not spots:
                order += 1
                continue
            other = [spot for spot in spots if not (isinstance(spot[1], str) and isinstance(spot[2], str) and picture(old, spot[1]) == picture(new, spot[2]))]
            if not other:
                same += 1
                continue
            felt.append(f"{name}: " + "; ".join(f"{path[-70:]}: {str(x)[:60]} -> {str(y)[:60]}" for path, x, y in other[:3]))
            continue
        try:
            before, after = old[name].decode("utf-8").splitlines(), new[name].decode("utf-8").splitlines()
        except UnicodeDecodeError:
            felt.append(f"{name}: anderer Inhalt")
            continue
        less, more = Counter(before) - Counter(after), Counter(after) - Counter(before)
        if not less and not more:
            order += 1
        elif sorted(old[name]) == sorted(new[name]):
            order += 1
        else:
            felt.append(f"{name}: {sum(less.values())} Zeilen fort, {sum(more.values())} neu, z. B. {next(iter(more or less)).strip()[:100]}")
    print(f"nur andere Reihenfolge: {order}; nur ein anderer Name für dasselbe Bild: {same}")
    for word, names in really.items():
        for name in names[:40]:
            print(f"  {word}: {name}")
    for line in felt[:80]:
        print(f"  geändert: {line}")
    bad = [name for name in new if "/tests/" in name or name.endswith((".key", ".pem"))]
    for root in sorted(roots):
        if f"{root}/manifest.json" in new and f"{root}/manifest.json" in old:
            x, y = json.loads(old[f"{root}/manifest.json"]), json.loads(new[f"{root}/manifest.json"])
            equal = x["header"]["uuid"] == y["header"]["uuid"] and [m["uuid"] for m in x["modules"]] == [m["uuid"] for m in y["modules"]]
            print(f"{root}: {'.'.join(map(str, x['header']['version']))} -> {'.'.join(map(str, y['header']['version']))}, Kennungen {'gleich' if equal else 'VERSCHIEDEN'}")
            if not equal:
                bad.append(f"{root}/manifest.json")
    print("nichts drin, was nicht hineingehört" if not bad else f"GEHÖRT NICHT HINEIN: {bad[:5]}")
    return 1 if bad or really["fort"] else 0


if __name__ == "__main__":
    sys.exit(main())
