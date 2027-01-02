"""
Schreibt die Wesen für das Spiel: je Art eine Datei {@code beast/<name>.beast} (Knochen, Vierecke in drei Feinheiten, Bewegungen) und ihre Bilder in
{@code textures/entity/beast}. Gelesen wird sie von client/beast/BeastShape.

    python3 ausgeben.py creeper [ART …]        (nur Einzelheiten und Bewegungen: Körper, Gesicht und Haut holt sich das Spiel beim Spieler, siehe client/beast/CreeperHide)
    python3 ausgeben.py felder [NAME …]
    python3 ausgeben.py spinne [ART …]
    python3 ausgeben.py echse [ART …]
    python3 ausgeben.py drache [ART …] [bewegung]
    python3 ausgeben.py wal [ART …]
    python3 ausgeben.py tiefsee [ART …]
    python3 ausgeben.py zeiten                 (CreeperClips.java)

Im Spiel steht das Modell auf dem Kopf: Aus (x, y, z) wird (x, 24 − y, −z), aus einer Drehung (x, y, z, w) also (x, −y, −z, w).
"""
from __future__ import annotations

import io
import struct
import sys
import time
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from bewegung import EINS, Federn, quat  # noqa: E402
from gestalt import SEITEN, netz  # noqa: E402

WURZEL = Path(__file__).resolve().parents[2] / "src/main/resources/assets/kingdomsatwar"
MAGIE = 0x4B425354
FASSUNG = 1
# Seite im Wesen -> Seite im Spiel (x, −y, −z): west, east, down, up, north, south
UMKEHR = (0, 1, 3, 2, 5, 4)
EINHEIT = 64.0


class Schreiber:
    def __init__(self):
        self.b = io.BytesIO()

    def byte(self, v): self.b.write(struct.pack(">B", int(v) & 255))
    def kurz(self, v): self.b.write(struct.pack(">h", int(round(v))))
    def ukurz(self, v): self.b.write(struct.pack(">H", int(round(v))))
    def ganz(self, v): self.b.write(struct.pack(">i", int(v)))
    def komma(self, v): self.b.write(struct.pack(">f", float(v)))

    def wort(self, s):
        d = s.encode()
        self.b.write(struct.pack(">H", len(d)) + d)

    def reihe(self, a, art=">i2"):
        self.b.write(np.asarray(a).astype(art).tobytes())


def _spiel(p):
    return (p[0], -p[1], -p[2])


def _spur(s: Schreiber, werte: np.ndarray, faktor: float, art: str) -> None:
    """Eine Spur: erst, ob sie sich bewegt, dann ein Eintrag oder alle."""
    v = np.rint(werte * faktor)
    grenze = 65535 if art == ">u2" else 32767
    v = np.clip(v, 0 if art == ">u2" else -32767, grenze)
    still = bool((np.abs(v - v[0]) <= 1).all())
    s.byte(0 if still else 1)
    s.reihe(v[:1] if still else v, art)


def _haeute(s: Schreiber, w, name: str, haeute, masse, bilder: Path) -> None:
    """Fassung 3 (Drachen): ihre Maße für die Beinrechnung und die Flughäute; beide Seiten teilen sich ein Bild."""
    nr = {n: i for i, n in enumerate(w.reihe())}
    s.byte(len(masse))
    for m in masse:
        s.komma(m)
    s.byte(len(haeute))
    for h in haeute:
        hh, b = h.bild.shape[:2]
        s.ukurz(b)
        s.ukurz(hh)
        s.ukurz(len(h.punkte))
        for teile, (u, v), bausch in zip(h.punkte, h.uv, h.bausch):
            s.komma(u / b)
            s.komma(v / hh)
            s.komma(bausch)
            teile = [(k, q, g) for k, q, g in teile if abs(g) > 1e-6 or np.abs(q).max() > 1e-6]
            s.byte(len(teile))
            for k, q, g in teile:
                s.byte(nr[k])
                for x in _spiel(np.asarray(q, float) - g * w.knochen[k].um.astype(float)):
                    s.komma(x)
                s.komma(g)
        s.ukurz(len(h.vierecke))
        for q in h.vierecke:
            for i in q[:4]:
                s.ukurz(i)
    if haeute:
        Image.fromarray(haeute[0].bild, "RGBA").save(bilder / f"{name}_haut.png", optimize=True)
        Image.fromarray(haeute[0].glut, "RGBA").save(bilder / f"{name}_haut_glow.png", optimize=True)


def schreibe(w, clips, name: str, feinheiten, ziel: Path = WURZEL, blick=None, ohne_puppe=False, haeute=None, masse=()) -> dict:
    namen = w.reihe()
    nr = {n: i for i, n in enumerate(namen)}
    s = Schreiber()
    beine = w.info.get("spinne")
    s.ganz(MAGIE)
    s.byte(3 if haeute is not None else 2 if beine else FASSUNG)                     # Fassung 2: mit Beinen, die auf ihren Füßen stehen; 3: dazu Flughäute
    s.wort(name)
    fed = Federn(w)
    s.byte(len(namen))
    for n in namen:
        b = w.knochen[n]
        um = b.um.astype(float)
        s.wort(n)
        s.byte(255 if b.eltern is None else nr[b.eltern])
        if b.eltern is None:
            p = (um[0], 24.0 - um[1], -um[2])
        else:
            p = _spiel(um - w.knochen[b.eltern].um.astype(float))
        for v in p:
            s.komma(v)
        s.byte(1 if n in fed.spitze else 0)
        if n in fed.spitze:
            for v in (*b.schwingt, *_spiel(fed.spitze[n])):
                s.komma(v)
    blick = {"kopf": (0.75, 0.75)} if blick is None else blick
    s.byte(len(blick))
    for n, (gier, nick) in blick.items():
        s.byte(nr[n])
        s.komma(gier)
        s.komma(nick)
    if haeute is not None:
        s.byte(0)
    elif beine:
        fuehler = w.info.get("fuehler", ())
        s.byte(len(beine))
        for k, (_, lang, _, lehnt) in beine.items():
            for v in "omuf":
                s.byte(nr[f"{v}_{k}"])
            s.komma(lang[2])
            s.komma(lehnt)
            s.komma(w.info.get("pol", 1.0))
            s.byte(1 if k in fuehler else 0)
    # die Vierecke
    bilder = ziel / "textures/entity/beast"
    bilder.mkdir(parents=True, exist_ok=True)
    zahl = []
    s.byte(len(feinheiten))
    for stufe, fein in enumerate(feinheiten):
        nz = netz(w, fein, ohne_puppe=ohne_puppe)
        f = nz.flaechen
        leucht = np.asarray(nz.leuchten)[..., 3]
        s.ukurz(nz.textur.width)
        s.ukurz(nz.textur.height)
        for i, n in enumerate(namen):
            q = f[f[:, 0] == i]
            s.ukurz(len(q))
            um = w.knochen[n].um.astype(float)
            for r in q:
                seite = int(r[1])
                achse, ri = SEITEN[seite][1], SEITEN[seite][2]
                quer = [a for a in range(3) if a != achse]
                u0, v0, u1, v1 = (int(x) for x in r[7:11])
                gl = leucht[v0:v1, u0:u1].any()
                vz = (1.0, -1.0, -1.0)
                e = (r[2] - um[achse]) * vz[achse]
                a0, a1 = (r[3] - um[quer[0]]) * vz[quer[0]], (r[5] - um[quer[0]]) * vz[quer[0]]
                b0, b1 = (r[4] - um[quer[1]]) * vz[quer[1]], (r[6] - um[quer[1]]) * vz[quer[1]]
                s.byte(UMKEHR[seite] | (8 if gl else 0))
                for x in (e, a0, b0, a1, b1):
                    s.kurz(x * EINHEIT)
                for x in (u0, v0, u1, v1):
                    s.ukurz(x)
        zahl.append(len(f))
        nz.textur.save(bilder / f"{name}_{stufe}.png", optimize=True)
        nz.leuchten.save(bilder / f"{name}_{stufe}_glow.png", optimize=True)
    if haeute is not None:
        _haeute(s, w, name, haeute, masse, bilder)
    # die Bewegungen
    s.ukurz(len(clips))
    for c in clips:
        rate = getattr(c, "rate", None) or (1.0 if c.dauer > 64 or c.name in ("tarn",) else 2.0)
        if c.schritt and c.dauer <= 20:
            rate = 30.0 / c.dauer
        n = int(round(c.dauer * rate)) + (0 if c.schleife else 1)
        zeiten = [i / rate for i in range(n)]
        hs = [c.haltung(w, t) for t in zeiten]
        s.wort(c.name)
        s.komma(c.dauer)
        s.byte(1 if c.schleife else 0)
        s.komma(c.schritt / 16.0)
        s.ukurz(n)
        s.byte(len(c.marken))
        for k, v in c.marken.items():
            s.wort(k)
            s.komma(v)
        _spur(s, np.array([[h.glut] for h in hs]), 4096.0, ">u2")
        _spur(s, np.array([[h.straff] for h in hs]), 4096.0, ">u2")
        for k in namen:
            qs = np.array([quat(h.r[k]) if k in h.r else (0.0, 0.0, 0.0, 1.0) for h in hs])
            for i in range(1, n):
                if qs[i] @ qs[i - 1] < 0:
                    qs[i] = -qs[i]
            qs = qs * np.array([1.0, -1.0, -1.0, 1.0])
            os_ = np.array([h.o.get(k, np.zeros(3)) for h in hs]) * np.array([1.0, -1.0, -1.0])
            ss = np.array([h.s.get(k, np.ones(3)) for h in hs])
            m = (1 if np.abs(np.abs(qs[:, 3]) - 1).max() > 1e-6 else 0) | (2 if np.abs(os_).max() > 1e-3 else 0) | (4 if np.abs(ss - 1).max() > 1e-3 else 0)
            s.byte(m)
            if m & 1:
                _spur(s, qs, 32767.0, ">i2")
            if m & 2:
                _spur(s, os_, 256.0, ">i2")
            if m & 4:
                _spur(s, ss, 4096.0, ">u2")
    daten = s.b.getvalue()
    (ziel / "beast").mkdir(parents=True, exist_ok=True)
    (ziel / "beast" / f"{name}.beast").write_bytes(daten)
    return {"vierecke": zahl, "bytes": len(daten)}


def creeper(arten) -> None:
    from creeper import ARTEN
    from creeper_clips import CLIPS, alle
    blicke = {"riese": {"brust": (0.2, 0.15), "kopf": (0.6, 0.65)}, "berg": {"brust": (0.1, 0.1), "kopf": (0.7, 0.7)}}
    for a in arten or list(CLIPS):
        t = time.time()
        w = ARTEN[a][0]()
        fein = w.info.get("fein", 0.5)
        r = schreibe(w, list(alle(a).values()), f"creeper_{a}", (fein, fein * 2, fein * 4), blick=blicke.get(a, {"brust": (0.2, 0.12), "kopf": (0.78, 0.8)}), ohne_puppe=True)
        print(f"{a:10s} {r['vierecke']} Vierecke, {r['bytes'] // 1024} KB, {time.time() - t:.1f} s", flush=True)


def spinne(arten) -> None:
    from spinne import ARTEN
    from spinne_clips import alle
    for a in [n for n in arten if n in ARTEN] if arten else list(ARTEN):
        t = time.time()
        w, clips = alle(a)
        fein = w.info.get("fein", 0.5)
        r = schreibe(w, list(clips.values()), w.name, (fein, fein * 2, fein * 4), blick={"leib": (0.08, 0.1), "rumpf": (0.25, 0.1), "haupt": (0.5, 0.7)} if a == "ritter" else {"leib": (0.22, 0.3)})
        print(f"{a:10s} {r['vierecke']} Vierecke, {r['bytes'] // 1024} KB, {len(w.knochen)} Knochen, {time.time() - t:.1f} s", flush=True)
    if not arten or "weberbein" in arten:
        from spinne import weberbein
        w, clips = weberbein()
        r = schreibe(w, clips, w.name, (0.5, 1.0), blick={"eins": (0.0, 0.0)})
        print(f"weberbein  {r['vierecke']} Vierecke")


def echse(arten) -> None:
    from echse import ARTEN, schwanzstueck
    from echse_clips import alle, pruefe
    assert pruefe()
    for a in [n for n in arten if n in ARTEN] if arten else list(ARTEN):
        t = time.time()
        w, clips = alle(a)
        fein = w.info.get("fein", 0.5)
        r = schreibe(w, list(clips.values()), w.name, (fein, fein * 2, fein * 4), blick={"leib": (0.10, 0.1), "kopf": (0.45, 0.6)})
        print(f"{a:10s} {r['vierecke']} Vierecke, {r['bytes'] // 1024} KB, {len(w.knochen)} Knochen, {time.time() - t:.1f} s", flush=True)
    if not arten or "schwanz" in arten:
        w, clips = schwanzstueck()
        r = schreibe(w, clips, w.name, (0.5, 1.0), blick={"glied1": (0.0, 0.0)})
        print(f"echsenschwanz  {r['vierecke']} Vierecke")


def wal(arten) -> None:
    from wal import ARTEN
    from wal_clips import BLICK, alle
    for a in [n for n in arten if n in ARTEN] if arten else list(ARTEN):
        t = time.time()
        w, clips = alle(a)
        r = schreibe(w, list(clips.values()), f"wal_{a}", (1.0, 2.0, 4.0), blick=BLICK)
        print(f"{a:10s} {r['vierecke']} Vierecke, {r['bytes'] // 1024} KB, {len(w.knochen)} Knochen, {time.time() - t:.1f} s", flush=True)


def tiefsee(arten) -> None:
    from tiefsee import ARTEN
    from tiefsee_clips import BLICK, alle
    for a in [n for n in arten if n in ARTEN] if arten else list(ARTEN):
        t = time.time()
        w, clips = alle(a)
        r = schreibe(w, list(clips.values()), a, (1.0, 2.0, 4.0) if a == "schlinger" else (0.5, 1.0, 2.0), blick=BLICK[a])
        print(f"{a:10s} {r['vierecke']} Vierecke, {r['bytes'] // 1024} KB, {len(w.knochen)} Knochen, {time.time() - t:.1f} s", flush=True)


def _eins(auftrag) -> str:
    """Ein Drache in einem Alter: Körper in drei Feinheiten, Flughaut, Maße."""
    import drache as dr
    art, alter = auftrag
    t = time.time()
    d = dr.Drache(art, alter)
    v, h, f = d.vorn, d.hint, d.a["fein"]
    masse = (d.bf, v["l1"], v["l2"], v["hoch"], v["x"], v["y"], v["z"], h["l1"], h["l2"], h["l3"], h["hoch"], h["x"], h["y"], h["z"], float(d.sitz[1]), float(d.sitz[2]), -1.5 * d.kq, float(d.zz(24.0)) * d.kq)
    haeute = [dr.hautbild(d, dr.haut(d, s, n)) for s, n in dr.SEITEN]
    r = schreibe(d.w, [], f"drache_{art}_{alter}", (f, f * 2, f * 4), blick={}, haeute=haeute, masse=masse)
    return f"drache_{art}_{alter}: {r['vierecke']} Vierecke, {r['bytes'] // 1024} KB, {time.time() - t:.1f} s"


def _boss(art) -> str:
    """Ein Boss-Drache (drachen_bosse.py): wie {@link _eins}, dazu die Maße seiner Flügel (er kann sich darauf stützen)."""
    import drache as dr
    t = time.time()
    d = dr.Drache(art, 3)
    v, h, f = d.vorn, d.hint, d.a["fein"]
    sitz = getattr(d, "sitz", (0.0, 0.0, 0.0))
    masse = (d.bf, v["l1"], v["l2"], v["hoch"], v["x"], v["y"], v["z"], h["l1"], h["l2"], h["l3"], h["hoch"], h["x"], h["y"], h["z"], float(sitz[1]), float(sitz[2]), -1.5 * d.kq, float(d.zz(24.0)) * d.kq)
    masse += (*d.fl["um"], d.fl["l1"], d.fl["l2"]) if d.fl else (0.0,) * 5
    haeute = [dr.hautbild(d, dr.haut(d, s, n)) for s, n in dr.SEITEN] if d.fl else []
    r = schreibe(d.w, [], f"boss_{art}", (f, f * 2, f * 4), blick={}, haeute=haeute, masse=tuple(float(m) for m in masse))
    return f"boss_{art}: {r['vierecke']} Vierecke, {r['bytes'] // 1024} KB, {len(d.w.knochen)} Knochen, {time.time() - t:.1f} s"


def bosse(arten) -> None:
    """{@code python3 ausgeben.py bosse [ART …]}: die Boss-Drachen."""
    from concurrent.futures import ProcessPoolExecutor

    import drachen_bosse
    with ProcessPoolExecutor(2) as p:
        for zeile in p.map(_boss, arten or drachen_bosse.BOSSE):
            print(zeile, flush=True)


def _stueck(auftrag) -> str:
    """Ein Panzer oder Sattelzeug für einen Drachen (drachenzeug.py)."""
    import drachenzeug as dz
    art, alter, teil = auftrag
    t = time.time()
    z = dz.Zeug(art, alter, teil)
    r = schreibe(z.w, [], f"drache_{art}_{alter}_{teil}", (z.fein, z.fein * 2, z.fein * 4), blick={}, haeute=[], masse=())
    return f"drache_{art}_{alter}_{teil}: {r['vierecke']} Vierecke, {r['bytes'] // 1024} KB, {time.time() - t:.1f} s"


def drachenzeug(arten) -> None:
    """
    {@code python3 ausgeben.py drachenzeug [ART …] [stahl|drakonium|sattel|zeichen]}: Panzer aus Stahl und Drakonium und das Sattelzeug, für alle Alter, in denen man auf ihm reiten
    kann; {@code zeichen}: nur seine Narben und Ringe (ab dem Halbwüchsigen, beim Zwergdrachen immer).
    """
    from concurrent.futures import ProcessPoolExecutor

    import drache as dr
    import drachen_bosse
    if "zeichen" in arten:
        arten = [a for a in arten if a != "zeichen"] or [a for a in dr.ARTEN if a not in drachen_bosse.BOSSE]
        with ProcessPoolExecutor(2) as p:
            for zeile in p.map(_stueck, [(a, i, "zeichen") for a in arten for i in (range(5) if a == "zwerg" else (2, 3, 4))]):
                print(zeile, flush=True)
        return
    alle = ("stahl", "drakonium", "sattel")
    teile = [t for t in alle if t in arten] or alle
    arten = [a for a in arten if a not in alle] or [a for a in dr.ARTEN if a != "zwerg" and a not in drachen_bosse.BOSSE]
    with ProcessPoolExecutor(2) as p:
        for zeile in p.map(_stueck, [(a, i, t) for a in arten for i in (3, 4) for t in teile]):
            print(zeile, flush=True)


def drache(arten) -> None:
    """{@code python3 ausgeben.py drache [ART …]}: alle Altersstufen dieser Arten; {@code bewegung} schreibt nur die gemeinsamen Bewegungen."""
    from concurrent.futures import ProcessPoolExecutor

    import drache as dr
    import drachen_bosse
    nur = "bewegung" in arten
    arten = [a for a in arten if a != "bewegung"] or ([] if nur else [a for a in dr.ARTEN if a not in drachen_bosse.BOSSE])
    with ProcessPoolExecutor(2) as p:
        for zeile in p.map(_eins, [(a, i) for a in arten for i in range(5)]):
            print(zeile, flush=True)
    import drache_clips as dc
    w = dr.Drache("feuer", 3).w
    for b in w.knochen.values():
        b.szene.teile.clear()
    for k in dc.FUSS:
        w.k("z_" + k, None, (0, 0, 0))
    w.info["verborgen"], w.info["spinne"] = [], None
    r = schreibe(w, [dc.Spur(c) for c in dc.CLIPS.values()], "drache_bewegung", (), blick={}, haeute=[], masse=())
    print("drache_bewegung:", len(dc.CLIPS), "Bewegungen,", r["bytes"] // 1024, "KB")


def _zeiten(paket: str, klasse: str, wer: str, datei: str, beispiel: str, alles) -> None:
    ziel = WURZEL.parents[2] / f"java/io/github/sirschrolli/kingdomsatwar/{paket.replace('.', '/')}/{klasse}.java"
    z = []
    for a, c in alles:
        m = ", ".join(f'"{k}", {int(v)}' for k, v in c.marken.items())
        m = f"Map.of({m})" if len(c.marken) <= 10 else "Map.ofEntries(" + ", ".join(f'Map.entry("{k}", {int(v)})' for k, v in c.marken.items()) + ")"
        z.append(f'            Map.entry("{a}/{c.name}", new Time({int(c.dauer)}, {m}))')
    ziel.parent.mkdir(parents=True, exist_ok=True)
    ziel.write_text(f'''package io.github.sirschrolli.kingdomsatwar.{paket};

import java.util.Map;

/**
 * Wie lange die Bewegungen der {wer} dauern (Ticks) und wann darin etwas geschieht, für den Server. Die Bewegungen selbst stehen in
 * {{@code assets/kingdomsatwar/beast/{datei}_<art>.beast}}.
 *
 * <p>ERZEUGT von tools/wesen/ausgeben.py – nicht von Hand ändern.
 */
public final class {klasse} {{
    /** Dauer und Marken einer Bewegung. */
    public record Time(int ticks, Map<String, Integer> marks) {{
        /** Wann (Tick) das geschieht. */
        public int at(String mark) {{
            return this.marks.getOrDefault(mark, this.ticks);
        }}
    }}

    private static final Time NONE = new Time(20, Map.of());

    private static final Map<String, Time> ALL = Map.ofEntries(
''' + ",\n".join(z) + f''');

    private {klasse}() {{}}

    /** Die Bewegung {{@code clip}} der Art {{@code kind}} ({beispiel}). */
    public static Time of(String kind, String clip) {{
        return ALL.getOrDefault(kind + "/" + clip, NONE);
    }}
}}
''')
    print(ziel, len(z))


def zeiten(_=None) -> None:
    """Die Dauer aller Bewegungen und wann darin etwas geschieht, für den Server."""
    from creeper_clips import CLIPS, alle
    ohne = ("ruhe", "umsehen", "gang", "lauf", "treffer", "zuenden", "schwimmen")
    _zeiten("entity.creature.creeper", "CreeperClips", "Kriecher", "creeper", "„wald“, „riese“ …", [(a, c) for a in CLIPS for c in alle(a).values() if c.name not in ohne])
    from spinne import ARTEN
    from spinne_clips import alle as spinnen
    nur = ("angriff", "tarnen", "getarnt", "hervor", "stoss", "halten")
    _zeiten("entity.creature.spider", "SpiderClips", "Spinnen", "spinne", "„wald“, „witwe“ …", [(a, c) for a in ARTEN for c in spinnen(a)[1].values() if c.name in nur])


IRIDIA = {"raupe": ((1.0, 2.0, 4.0), {"kopf": (0.35, 0.35), "k0": (0.20, 0.10)}), "puppe": ((1.0, 2.0, 4.0), {"auge": (0.0, 0.0)}), "falter": ((0.5, 1.0, 2.0), {"kopf": (0.55, 0.55)})}


def iridia(arten) -> None:
    """{@code python3 ausgeben.py iridia [raupe|puppe|falter …]}: der Schmetterlings-Boss in seinen drei Gestalten, dazu wann in seinen Bewegungen etwas geschieht (IridiaClips.java)."""
    from iridia_clips import alle
    fertig = []
    for a, (fein, blick) in IRIDIA.items():
        t = time.time()
        w, clips, haeute = alle(a)
        fertig += [(a, c) for c in clips.values()]
        if arten and a not in arten:
            continue
        name = f"iridia_{a}"
        r = schreibe(w, list(clips.values()), name, fein, blick=blick, haeute=haeute, masse=())
        if haeute:
            Image.fromarray(haeute[0].augen, "RGBA").save(WURZEL / f"textures/entity/beast/{name}_augen.png", optimize=True)
        print(f"{a:10s} {r['vierecke']} Vierecke, {r['bytes'] // 1024} KB, {len(w.knochen)} Knochen, {time.time() - t:.1f} s", flush=True)
    _zeiten("entity.boss.iridia", "IridiaClips", "drei Gestalten Iridias", "iridia", "„raupe“, „puppe“, „falter“", fertig)


def felder(namen) -> None:
    from felder import DINGE
    for n in namen or list(DINGE):
        t = time.time()
        w, clips = DINGE[n]()
        fein = w.info.get("fein", 0.5)
        r = schreibe(w, clips, n, (fein, fein * 2) if fein >= 1 else (fein, fein * 2, fein * 4), blick={w.reihe()[0]: (0.0, 0.0)})
        print(f"{n:14s} {r['vierecke']} Vierecke, {r['bytes'] // 1024} KB, {time.time() - t:.1f} s", flush=True)


def kanone(namen) -> None:
    """{@code python3 ausgeben.py kanone [NAME …]}: Kanone, Kanonenkugel, Pulverfass (Teil 10)."""
    from kanone import DINGE
    for n in namen or list(DINGE):
        w, clips = DINGE[n]()
        r = schreibe(w, clips, n, (0.5, 1.0, 2.0), blick={w.reihe()[0]: (0.0, 0.0)})
        print(f"{n:14s} {r['vierecke']} Vierecke, {r['bytes'] // 1024} KB", flush=True)


if __name__ == "__main__":
    {"wal": wal, "iridia": iridia, "tiefsee": tiefsee, "kanone": kanone, "creeper": creeper, "felder": felder, "spinne": spinne, "echse": echse, "drache": drache, "drachenzeug": drachenzeug, "bosse": bosse, "zeiten": zeiten}[sys.argv[1]](sys.argv[2:])
