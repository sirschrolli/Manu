"""Holt Bilder, Filme und Töne aus dem Protokoll einer Java-Probe: probe_auspacken.py PROTOKOLL ORDNER"""
import base64
import re
import sys
from pathlib import Path

log, out = Path(sys.argv[1]), Path(sys.argv[2])
text = log.read_text(encoding="utf-8", errors="replace").replace("\r", "")
for art, endung in (("BILD", "jpg"), ("FILM", "mp4"), ("TON", "opus")):
    for name, data in re.findall(rf"^{art} BEGINNT (\S+)\n(.*?)^{art} ENDET", text, re.S | re.M):
        out.mkdir(parents=True, exist_ok=True)
        try:
            (out / f"{name}.{endung}").write_bytes(base64.b64decode(re.sub(r"(?m)^[0-9.]*Z |\s", "", data)))
            print(art, name)
        except ValueError as error:                       # (im Protokoll fehlt ein Stück: dieses noch einmal holen)
            print("unvollständig:", art, name, error)
