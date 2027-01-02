"""Macht aus einer Welt des Bedrock-Servers und einem gebauten Paket eine fertige Welt zum Antippen (.mcworld) – mit beiden Paketen darin.

    welt.py PROTOKOLL PAKET ZIEL.mcworld "Name der Welt" [--kreativ]

PROTOKOLL ist die Ausgabe von bds.sh mit FLACH=1 WELT_RAUS=1 (die Welt steht als base64 zwischen „WELT BEGINNT“ und „WELT ENDET“)."""
import argparse
import base64
import io
import json
import struct
import sys
import tarfile
import zipfile
from pathlib import Path

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
from leveldat import BYTE, COMPOUND, INT, STRING, Reader, write  # noqa: E402


def level(data: bytes, name: str, creative: bool) -> bytes:
    """Stellt die Welt ein: Name, Spielart, Befehle erlaubt, Tag, keine Monster von selbst."""
    version, _ = struct.unpack_from("<ii", data)
    reader = Reader(data[8:])
    kind, title = reader.take("b"), reader.text()
    root = reader.value(kind)
    put = lambda key, tag, value: root.__setitem__(key.encode(), (tag, value))
    put("LevelName", STRING, name.encode())
    put("commandsEnabled", BYTE, 1)
    put("cheatsEnabled", BYTE, 1)
    if creative:
        put("GameType", INT, 1)
        put("dodaylightcycle", BYTE, 0)
        put("domobspawning", BYTE, 0)
        put("doweathercycle", BYTE, 0)
        put("showcoordinates", BYTE, 0)
    experiments = root.get(b"experiments")
    if experiments:                       # die Welt einer Probe darf keine Beta-Schalter behalten
        experiments[1].clear()
        experiments[1].update({b"experiments_ever_used": (BYTE, 0), b"saved_with_toggled_experiments": (BYTE, 0)})
    body = struct.pack("<b", COMPOUND) + struct.pack("<H", len(title)) + title + write(COMPOUND, root)
    return struct.pack("<ii", version, len(body)) + body


def main():
    p = argparse.ArgumentParser()
    p.add_argument("protokoll"), p.add_argument("paket"), p.add_argument("ziel"), p.add_argument("name"), p.add_argument("--kreativ", action="store_true")
    a = p.parse_args()
    text = Path(a.protokoll).read_text(encoding="utf-8", errors="replace")
    raw = base64.b64decode("".join(text.split("WELT BEGINNT")[1].split("WELT ENDET")[0].split()))
    skip = ("world_behavior_packs.json", "world_resource_packs.json", "behavior_packs/", "resource_packs/", "level.dat_old", "levelname.txt", "db/LOCK", "db/LOG")
    with tarfile.open(fileobj=io.BytesIO(raw), mode="r:xz") as world, zipfile.ZipFile(a.ziel, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as out:
        for member in world:
            path = member.name.removeprefix("./")
            if not member.isfile() or path.startswith(skip):
                continue
            data = world.extractfile(member).read()
            out.writestr(path, level(data, a.name, a.kreativ) if path == "level.dat" else data)
        out.writestr("levelname.txt", a.name)
        for pack, folder, listing in (("bp", "behavior_packs/KingdomsAtWar_BP", "world_behavior_packs.json"), ("rp", "resource_packs/KingdomsAtWar_RP", "world_resource_packs.json")):
            base = Path(a.paket) / pack
            header = json.loads((base / "manifest.json").read_text(encoding="utf-8"))["header"]
            out.writestr(listing, json.dumps([{"pack_id": header["uuid"], "version": header["version"]}]))
            for file in sorted(base.rglob("*")):
                if file.is_file():
                    out.write(file, f"{folder}/{file.relative_to(base).as_posix()}", zipfile.ZIP_STORED if file.suffix == ".ogg" else zipfile.ZIP_DEFLATED)
        icon = Path(a.paket) / "rp/pack_icon.png"
        if icon.exists():
            out.write(icon, "world_icon.png")
    print(a.ziel, f"{Path(a.ziel).stat().st_size / 1e6:.1f} MB")


if __name__ == "__main__":
    main()
