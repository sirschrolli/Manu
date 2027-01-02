"""Schnürt das Server-Paket: der Ordner server/ und die Mod in einem Archiv, bereit zum Entpacken.

Aufruf: python3 tools/server_package.py kingdomsatwar-<Version>.jar ZIELORDNER
Heraus kommt ZIELORDNER/KingdomsAtWar-Server-<Version>.zip mit einem einzigen Ordner „KingdomsAtWar-Server“ darin.

Windows will in start.bat und den Textdateien Zeilenenden mit CR LF (Java liest beides), Linux in start.sh nur LF und das Recht zum
Ausführen – beides richtet das Skript, gleich wie die Dateien im Repository liegen.
"""
import re
import stat
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
FOLDER = "KingdomsAtWar-Server"
WINDOWS = {".bat", ".txt", ".properties"}


def add(archive: zipfile.ZipFile, name: str, data: bytes, mode: int, compress: int) -> None:
    info = zipfile.ZipInfo(f"{FOLDER}/{name}", date_time=(2026, 1, 1, 0, 0, 0))
    info.external_attr = (stat.S_IFREG | mode) << 16
    info.create_system = 3  # Unix: Nur so bleibt das Recht zum Ausführen erhalten
    info.compress_type = compress
    archive.writestr(info, data)


def main() -> None:
    jar, target = Path(sys.argv[1]), Path(sys.argv[2])
    version = re.fullmatch(r"kingdomsatwar-(.+)\.jar", jar.name).group(1)
    out = target / f"KingdomsAtWar-Server-{version}.zip"
    with zipfile.ZipFile(out, "x") as archive:
        for file in sorted((ROOT / "server").rglob("*")):
            if not file.is_file():
                continue
            text = file.read_text(encoding="utf-8").replace("\r\n", "\n")
            if file.suffix in WINDOWS:
                text = text.replace("\n", "\r\n")
            mode = 0o755 if file.suffix == ".sh" else 0o644
            add(archive, file.relative_to(ROOT / "server").as_posix(), text.encode("utf-8"), mode, zipfile.ZIP_DEFLATED)
        # die Mod ist schon gepackt
        add(archive, f"mods/{jar.name}", jar.read_bytes(), 0o644, zipfile.ZIP_STORED)
    print(f"{out} ({out.stat().st_size / 1e6:.1f} MB)")


if __name__ == "__main__":
    main()
