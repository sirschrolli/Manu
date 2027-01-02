"""Rechnet die Klangdateien der Java-Mod klein (Vorbis bleibt Vorbis): Aus rund 100 MB werden höchstens 45. Braucht ffmpeg mit libvorbis und numpy, kein Netz.

Musik: stereo, 32 kHz, rund 60 kbit/s – über 16 kHz haben die Stücke nichts Hörbares, und nach einem Gehörmodell (Störung gegen Mithörschwelle) misst es
sich wie 44,1 kHz bei gleicher Güte. Mono sparte gut zwei MB mehr, nähme den breit gemischten Stücken aber den Raum. Klangteppiche: stereo, 24 kHz, auf den
Abtastwert genau so lang wie eine ganze Runde (sie laufen als Schleife).
Geräusche: mono; 24 kHz reichen den meisten, nur wo über 11 kHz wirklich etwas zu hören ist, werden es 32. Stimmen der Bosse bekommen mehr Güte,
Schritte und andere Kleinigkeiten weniger. Was am Ende eines Geräuschs unter der Hörbarkeit liegt, fällt weg (jede Zehntelsekunde packt das Gerät beim ersten
Abspielen aus, siehe sounds.py). Zum Schluss packt vorbis.py jede Datei verlustlos enger.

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
VERSION = 2
#: Stille am Ende: leiser als die lauteste Stelle um so viele Dezibel; so lange (Hundertstel Sekunden) klingt es danach aus
QUIET, FADE = -46.0, 10
CUT = {"kind": "sound", "cut": (QUIET, FADE)}
#: Lauter darf keine Stelle sein, sonst übersteuert es beim Umrechnen in 16 Bit
PEAK = 0.985

BOSS_VOICES = ("entity/voice/", "entity/mage/", "entity/dragon/", "creator/", "star/", "mystik/", "anni/", "forge/", "entity/castle/", "entity/arena/", "entity/serpent/", "entity/deep/", "entity/end/",
               "entity/nether/", "entity/abyss/", "entity/void/", "sky/")
SMALL = ("step", "flap", "paddle", "gallop", "slither", "munch", "sniff", "eat", "tick", "ping")


def settings(path: str) -> dict:
    """Was mit einer Datei geschehen soll. dull/bright: (Abtastrate, Güte) für dumpfe und helle Klänge; bright gilt, wenn der Anteil über 11 kHz lauter ist als
    limit (Dezibel unter dem Ganzen, nach dem Ohr bewertet)."""
    name = path.rsplit("/", 1)[-1]
    if path.startswith(("music/", "intro/")):
        return {"kind": "music", "rate": 32000, "quality": 1.0}
    if path.startswith("ambient/bed/"):
        return {"kind": "loop", "rate": 24000, "quality": 1.0}
    if path.startswith("ambient/spot/"):
        return {**CUT, "dull": (24000, 1.0), "bright": (32000, 0.0), "limit": -22.0, "ahead": True}
    if any(word in name for word in SMALL):
        return {**CUT, "dull": (24000, 0.0), "bright": (32000, 0.0), "limit": -20.0}
    if path.startswith(BOSS_VOICES):
        return {**CUT, "dull": (24000, 2.0), "bright": (32000, 1.0), "limit": -30.0}
    return {**CUT, "dull": (24000, 1.0), "bright": (32000, 0.0), "limit": -22.0}


def ffmpeg(*options, data=None) -> bytes:
    done = subprocess.run(["ffmpeg", "-nostdin" if data is None else "-hide_banner", "-v", "error", *map(str, options)], input=data, capture_output=True)
    if done.returncode:
        raise RuntimeError(done.stderr.decode(errors="replace")[-400:])
    return done.stdout


def samples_of(data: bytes, rate: int, channels: int):
    """Die Abtastwerte einer Klangdatei: Feld (Länge, Kanäle), -1 bis 1."""
    import numpy as np
    raw = ffmpeg("-i", "-", "-f", "f32le", "-ac", channels, "-ar", rate, "-af", "aresample=resampler=swr:filter_size=64:cutoff=0.97", "-", data=data)
    return np.frombuffer(raw, dtype="<f4").reshape(-1, channels).copy()


def native_rate(data: bytes) -> int:
    """Abtastrate einer Vorbis-Datei (steht im ersten Paket)."""
    at = data.index(b"\x01vorbis")
    return int.from_bytes(data[at + 12:at + 16], "little")


def length(data: bytes) -> tuple:
    """(Sekunden, Kanäle) einer Vorbis-Datei, ohne sie auszupacken: Beides steht in ihrem ersten und letzten Stück."""
    head, last = data.index(b"\x01vorbis"), data.rindex(b"OggS")
    return int.from_bytes(data[last + 6:last + 14], "little") / native_rate(data), data[head + 11]


def brightness(samples, rate: int) -> float:
    """Wie laut der Teil über 11 kHz ist, gemessen am Ganzen (Dezibel, A-bewertet, nur die lauten Stellen)."""
    import numpy as np
    mono, n = samples.mean(axis=1), 1024
    if len(mono) < n:
        mono = np.pad(mono, (0, n - len(mono)))
    windows = np.lib.stride_tricks.sliding_window_view(mono, n)[::n // 2]
    power = np.abs(np.fft.rfft(windows * np.hanning(n), axis=1)) ** 2
    f = np.fft.rfftfreq(n, 1 / rate)
    ear = (12194 ** 2 * f ** 4 / ((f ** 2 + 20.6 ** 2) * np.sqrt((f ** 2 + 107.7 ** 2) * (f ** 2 + 737.9 ** 2)) * (f ** 2 + 12194 ** 2))) ** 2
    power = power * ear
    whole = power.sum(axis=1)
    loud = whole >= whole.max() * 0.01
    return float(10 * np.log10(power[loud][:, f >= 11000].sum() / max(whole[loud].sum(), 1e-30) + 1e-9))


def turn(samples, rate: int, wanted: int):
    """Rechnet eine Schleife auf eine andere Abtastrate um, als liefe sie endlos (über das Spektrum): Das Ende passt danach so genau an den Anfang wie vorher."""
    import numpy as np
    if rate == wanted:
        return samples
    length = round(len(samples) * wanted / rate)
    wave = np.fft.rfft(samples, axis=0)[:length // 2 + 1]
    keep = int(len(wave) * 0.985)                                      # kurz vor der Grenze sanft auslaufen, sonst klingelt es
    wave[keep:] *= (0.5 + 0.5 * np.cos(np.linspace(0, np.pi, len(wave) - keep)))[:, None]
    return (np.fft.irfft(wave, n=length, axis=0) * (length / len(samples))).astype("f4")


def trim(samples, rate: int, ahead=False):
    """Schneidet das unhörbare Ende ab und blendet es kurz aus; mit `ahead` auch die Stille davor (nicht, wo ein Laut auf eine Bewegung abgestimmt ist)."""
    import numpy as np
    step = rate // 100
    loud = np.abs(samples).max(axis=1)
    n = len(loud) // step
    if n < 6 or not loud.max():
        return samples
    level = np.sqrt((loud[:n * step].reshape(n, step) ** 2).mean(axis=1))
    heard = np.nonzero(level > loud.max() * 10 ** (QUIET / 20))[0]
    if not len(heard):
        return samples
    first = max(0, heard[0] - 2) * step if ahead else 0
    samples = samples[first:min(len(samples), (heard[-1] + FADE) * step)].copy()
    fade = min(len(samples) // 3, FADE * step)
    samples[-fade:] *= (0.5 + 0.5 * np.cos(np.linspace(0, np.pi, fade, dtype="f4")))[:, None]
    return samples


def encode(samples, rate: int, quality: float) -> bytes:
    channels = samples.shape[1]
    with tempfile.TemporaryDirectory(prefix="kaw_klang_") as folder:           # ogg braucht eine Datei, in die es zurückspringen kann
        target = Path(folder) / "klang.ogg"
        ffmpeg("-f", "f32le", "-ar", rate, "-ac", channels, "-i", "-", "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", "-c:a", "libvorbis",
               "-q:a", quality, target, data=samples.astype("<f4").tobytes())
        return target.read_bytes()


def convert_one(data: bytes, wish: dict) -> bytes:
    """Eine Klangdatei der Java-Mod -> dieselbe für Bedrock."""
    import numpy as np
    if wish["kind"] == "music":
        rate, quality, samples = wish["rate"], wish["quality"], samples_of(data, wish["rate"], 2)
    elif wish["kind"] == "loop":
        native = native_rate(data)
        rate, quality = min(wish["rate"], native), wish["quality"]
        samples = turn(samples_of(data, native, 2), native, rate)
    else:
        native = native_rate(data)
        rate, quality = wish["bright" if brightness(samples_of(data, native, 1), native) > wish["limit"] else "dull"]
        samples = trim(samples_of(data, rate, 1), rate, wish.get("ahead", False))
    peak = float(np.abs(samples).max())
    if peak > PEAK:
        samples *= PEAK / peak
    out = encode(samples, rate, quality)
    for _ in range(4):                                                 # die Umwandlung kann Spitzen über den Rand treiben: dann um ebenso viel leiser
        peak = float(np.abs(samples_of(out, rate, samples.shape[1])).max())
        if peak <= 1:
            break
        samples *= PEAK / peak
        out = encode(samples, rate, quality)
    return vorbis.squeeze(out)


def one(job):
    """Eine Datei umrechnen (läuft in einem eigenen Prozess)."""
    source, target, wish = job
    part = target.with_name(f"{target.name}.{os.getpid()}")
    part.write_bytes(convert_one(source.read_bytes(), wish))
    part.rename(target)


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
