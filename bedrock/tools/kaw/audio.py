"""Rechnet die Klangdateien der Java-Mod klein (ogg Vorbis bleibt ogg Vorbis): 99 MB werden höchstens 45. Braucht ffmpeg mit libvorbis und numpy, kein Netz.

Geräusche: mono, 24 kHz, kleinste Güte – die Stimmen der Bosse 32 kHz und besser; Klangteppiche: stereo, 32 kHz, auf den Abtastwert gleich lang (sie laufen als
Schleife); Musik: stereo, 44,1 kHz, rund 70 kbit/s. Was am Ende eines Geräuschs unter der Hörbarkeit liegt, fällt weg.

Jedes Ergebnis bleibt im Zwischenspeicher (KAW_CACHE/klang, der Name hängt am Inhalt und an den Einstellungen): Ein zweiter Bau kostet Sekunden."""
import hashlib
import multiprocessing
import os
import shutil
import subprocess
import tempfile
from pathlib import Path

from . import vorbis
from .common import MOD

#: Bei jeder Änderung am Ablauf hochzählen, sonst gelten die alten Ergebnisse weiter
VERSION = 1
#: Stille am Ende: leiser als die lauteste Stelle um so viele Dezibel
QUIET = -55.0

BOSS_VOICES = ("entity/voice/", "entity/mage/", "entity/dragon/", "creator/", "star/", "mystik/", "anni/", "forge/", "entity/castle/", "entity/arena/", "entity/serpent/", "entity/deep/", "entity/end/",
               "entity/nether/", "entity/abyss/", "entity/void/", "sky/")
SMALL = ("step", "flap", "paddle", "gallop", "slither", "munch", "sniff", "eat", "tick", "ping")


def settings(path: str) -> dict:
    """rate, channels, quality (Güte von libvorbis), trim (Stille kürzen)."""
    name = path.rsplit("/", 1)[-1]
    if path.startswith(("music/", "intro/")):
        return {"rate": 44100, "channels": 2, "quality": 0.6, "trim": False}
    if path.startswith("ambient/bed/"):
        return {"rate": 32000, "channels": 2, "quality": 0.0, "trim": False}
    if any(word in name for word in SMALL):
        return {"rate": 24000, "channels": 1, "quality": 0.0, "trim": True}
    if path.startswith(BOSS_VOICES):
        return {"rate": 32000, "channels": 1, "quality": 1.0, "trim": True}
    return {"rate": 24000, "channels": 1, "quality": 1.0, "trim": True}


def ffmpeg(*options, data=None) -> bytes:
    done = subprocess.run(["ffmpeg", "-nostdin" if data is None else "-hide_banner", "-v", "error", *map(str, options)], input=data, capture_output=True)
    if done.returncode:
        raise RuntimeError(done.stderr.decode(errors="replace")[-400:])
    return done.stdout


def decode(source: Path, rate: int, channels: int):
    """Die Abtastwerte einer Klangdatei: Feld (Länge, Kanäle), -1 bis 1."""
    import numpy as np
    raw = ffmpeg("-i", source, "-f", "f32le", "-ac", channels, "-ar", rate, "-af", "aresample=resampler=swr:filter_size=64:cutoff=0.97", "-")
    return np.frombuffer(raw, dtype="<f4").reshape(-1, channels).copy()


def trim(samples, rate: int):
    """Schneidet das unhörbare Ende ab (mit kurzem Ausblenden)."""
    import numpy as np
    step = rate // 100
    loud = np.abs(samples).max(axis=1)
    n = len(loud) // step
    if n < 6 or not loud.max():
        return samples
    level = np.sqrt((loud[:n * step].reshape(n, step) ** 2).mean(axis=1))
    last = np.nonzero(level > loud.max() * 10 ** (QUIET / 20))[0]
    end = min(len(samples), (last[-1] + 4) * step) if len(last) else len(samples)
    samples = samples[:end]
    fade = min(end, 3 * step)
    samples[-fade:] *= np.linspace(1, 0, fade, dtype="f4")[:, None]
    return samples


def encode(samples, rate: int, quality: float) -> bytes:
    channels = samples.shape[1]
    with tempfile.TemporaryDirectory(prefix="kaw_klang_") as folder:           # ogg braucht eine Datei, in die es zurückspringen kann
        target = Path(folder) / "klang.ogg"
        ffmpeg("-f", "f32le", "-ar", rate, "-ac", channels, "-i", "-", "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", "-c:a", "libvorbis",
               "-q:a", quality, target, data=samples.astype("<f4").tobytes())
        return target.read_bytes()


def one(job):
    """Eine Datei umrechnen (läuft in einem eigenen Prozess)."""
    source, target, wish = job
    samples = decode(source, wish["rate"], wish["channels"])
    if wish["trim"]:
        samples = trim(samples, wish["rate"])
    data = vorbis.squeeze(encode(samples, wish["rate"], wish["quality"]))
    part = target.with_name(f"{target.name}.{os.getpid()}")
    part.write_bytes(data)
    part.rename(target)
    return len(data)


def cache() -> Path:
    folder = Path(os.environ.get("KAW_CACHE") or Path(tempfile.gettempdir()) / "kaw_cache") / "klang"
    folder.mkdir(parents=True, exist_ok=True)
    return folder


def convert(ctx, paths) -> int:
    """Legt alle Klangdateien nach rp/sounds/kaw/…; gibt die Größe zurück."""
    store, jobs, places = cache(), {}, []
    for path in dict.fromkeys(paths):
        source = ctx.source(f"assets/{MOD}/sounds/{path}.ogg")
        if source is None:
            ctx.warn(f"Klangdatei fehlt: {path}")
            continue
        wish = settings(path)
        mark = hashlib.sha256(source.read_bytes() + repr((VERSION, vorbis.VERSION, sorted(wish.items()))).encode()).hexdigest()[:24]
        kept = store / f"{mark}.ogg"
        places.append((path, kept))
        if not kept.is_file():
            jobs[kept] = (source, kept, wish)
    if jobs:
        with multiprocessing.get_context("fork").Pool(int(os.environ.get("KAW_WORKERS", "2"))) as pool:
            for _ in pool.imap_unordered(one, jobs.values(), 8):
                pass
    size = 0
    for path, kept in places:
        target = ctx.rp / f"sounds/kaw/{path}.ogg"
        ctx._make_room(target)
        target.parent.mkdir(parents=True, exist_ok=True)
        try:
            os.link(kept, target)
        except OSError:                       # anderes Dateisystem
            shutil.copyfile(kept, target)
        size += kept.stat().st_size
    return size
