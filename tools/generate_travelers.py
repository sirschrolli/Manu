#!/usr/bin/env python3
"""
Erzeugt die Texturen der Reisenden, die abends in den Herbergen einkehren (seit 3.2.6; 128x64, eigene Pixelkunst im Vanilla-Stil,
Modell der Bürger: client/model/CitizenModel.java, Zusatzteile je Art in client/renderer/TravelerRenderer.java). Je Art drei
Gesichter; das dritte ist eine Frau.

  * Pilger: breitkrempiger Pilgerhut mit der weißen Jakobsmuschel, langer Pilgermantel mit Schulterkragen, Strick als Gürtel,
    Kürbisflasche an der Seite, hinten die Pilgertasche mit Muschel (Teile: Krempe, Hut, Kutte, Tasche)
  * Kaufmann: Barett mit langer Feder, pelzverbrämte Schaube über dem Brokatwams, Goldkette, Ringe, praller Geldbeutel, der Mantel
    reicht bis zu den Knien (Teile: Barett, Feder, Kutte, Beutel)
  * Söldner: Eisenhut aus Stahl, darunter die Kettenhaube (die Söldnerin trägt das Haar offen), gesteppter Gambeson mit Kettenkragen,
    Schärpe, Lederarmschienen, Handschuhe, hohe Stiefel (Teile: Krempe, Hut, Beutel)

Aufruf (aus dem Projektordner):
    python3 tools/generate_travelers.py            # schreibt alle Texturen
    python3 tools/generate_travelers.py --preview  # zusätzlich eine Vorschau (Vorder- und Rückansicht)
"""
from __future__ import annotations

import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import generate_soldiers as gs  # noqa: E402
import generate_villagers as gv  # noqa: E402  (meldet die Zusatzteile der Dorfbewohner an)
from generate_citizens import BRASS, BURGUNDY, CHARCOAL, WHITE, arms, belt, cap, dress_legs, feather, legs, pouch, skirt_flaps, torso  # noqa: E402
from generate_soldiers import (  # noqa: E402
    CHAIN, DARK_LEATHER, GOLD, LEATHER, OLIVE, RED, RUSSET, STEEL, UMBER, WOOL, boots, chainmail, cloth, h01, leather, pal, quilted,
)
from pixelart import CLEAR, hexc, mix  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "textures" / "entity" / "traveler"
SCRATCH = Path("/tmp/claude-0/-home-claude/50786bb5-6cc3-5907-a25e-13bee43305bb/scratchpad")

SIDES = ("right", "front", "left", "back")
base = gv.base

# =============================================================================
# Stoffe
# =============================================================================

# Pilger: ungefärbte Wolle, Pilgerbraun, Taubengrau – dazu je ein dunklerer Schulterkragen und ein Filzhut
PILGRIM_ROBES = (
    pal("#4a4032", "#62574a", "#7c705e", "#968a74", "#ada28a"),
    pal("#2e2418", "#43352a", "#5a4838", "#725c48", "#8a7058"),
    pal("#2a3036", "#3a424a", "#4e5862", "#64707a", "#7c8892"),
)
PILGRIM_CAPES = (
    pal("#2e261c", "#40352a", "#54473a", "#685a4a", "#7e6e5c"),
    pal("#1e1812", "#2c231a", "#3c3024", "#4e3f30", "#62503e"),
    pal("#1c2228", "#283038", "#36404a", "#46525e", "#586674"),
)
PILGRIM_HATS = (
    pal("#1e1610", "#2e2218", "#3f3022", "#52402e", "#66513c"),
    pal("#0e0c0c", "#1a1716", "#272321", "#36302c", "#463e38"),
    pal("#161a20", "#20262e", "#2c343e", "#3a4450", "#4a5664"),
)
SHELL = pal("#8c8270", "#b8ae98", "#d8d0bc", "#ece6d6", "#faf7ee")
CORD = pal("#5a4c34", "#7c6a4a", "#a08c64", "#c0ac80", "#dccaa0")
GOURD = pal("#4a2a0c", "#7a4614", "#a8661e", "#cc8a30", "#e8ac50")
SANDAL = pal("#24170e", "#3c2617", "#583822", "#774d2f", "#94663f")

# Kaufmann: Samt in Weinrot, Tannengrün und Königsblau; Pelz (braun, beim dritten Hermelin mit schwarzen Schwänzchen)
MERCHANT_COATS = (
    pal("#2a0808", "#4a0f10", "#6c1818", "#8e2420", "#ac3a2c"),
    pal("#0a2420", "#10362f", "#184a40", "#225e52", "#327466"),
    pal("#0c1640", "#14246a", "#1d3592", "#2a4cb8", "#4268d2"),
)
MERCHANT_CAPS = (
    pal("#0c0b0e", "#16141a", "#211e26", "#2e2a34", "#3c3744"),
    pal("#2a0a14", "#45101f", "#62182c", "#80243a", "#9c3a4e"),
    pal("#4a0c22", "#6e1434", "#921e48", "#b02c5c", "#c84a76"),
)
MERCHANT_PLUMES = (
    pal("#8c887c", "#b4b0a4", "#d6d3ca", "#ebe9e2", "#fbfaf6"),
    pal("#3a0c0c", "#6e1a18", "#a02c24", "#c8483a", "#fbf6e6"),
    pal("#0c2a2a", "#14504a", "#1e7a6a", "#2ea08a", "#f0d060"),
)
FURS = (
    pal("#3a2818", "#5a4028", "#7c5c3c", "#9c7a54", "#bc9a72"),
    pal("#2a2018", "#40342a", "#5a4c3e", "#766652", "#928068"),
    pal("#8a8478", "#b0aa9c", "#d4cfc4", "#ebe8e0", "#f8f6f0"),
)
BROCADE = (GOLD, pal("#3a3008", "#5e4e10", "#8a7420", "#b49a34", "#d8c25a"), pal("#5a3c0c", "#8c5f16", "#bf8c24", "#e0b444", "#f7dc80"))
PURSE = pal("#3a2a08", "#5a4210", "#8a6a20", "#b48e30", "#d8b450")
SHOES = pal("#120e0c", "#1e1814", "#2c241e", "#3c3229", "#5a4a3c")

# Söldner: Gambeson in Rostbraun, Oliv und Grau, die Schärpe in Rot, Ocker und Weinrot
MERCENARY_GAMBESONS = (RUSSET, OLIVE, WOOL)
MERCENARY_SASHES = (RED, pal("#3a2a08", "#5a4210", "#8a6a20", "#b48e30", "#d8b450"), BURGUNDY)
BOOTS = pal("#160f0a", "#24180f", "#342418", "#463222", "#5a4430")
RUST = hexc("#7a4a2a")

# Wanderer (seit 3.7.9): verwitterter Reisemantel in Moosgrün, Erdbraun und Schieferblau, die Gugel je eine Spur dunkler; die Kartenrolle
WANDERER_CLOAKS = (
    pal("#262e1e", "#36412a", "#4a5638", "#5e6c48", "#768458"),
    pal("#36281a", "#4a3826", "#614a34", "#7a5e44", "#927256"),
    pal("#24283a", "#323a4c", "#444e64", "#58647a", "#6e7c92"),
)
WANDERER_HOODS = (
    pal("#181e12", "#232c1a", "#303c24", "#3e4c30", "#505e3e"),
    pal("#22180e", "#322416", "#443220", "#56422c", "#6a533a"),
    pal("#161a26", "#202636", "#2c3446", "#3a4458", "#4c566c"),
)
PARCHMENT = pal("#7a6a4a", "#a08c64", "#c4b088", "#dccaa2", "#efe2c0")


# =============================================================================
# Kopfbedeckungen
# =============================================================================

def pilgrim_hat(s, ramp):
    """Pilgerhut: breite, flache Filzkrempe, niedrige runde Glocke mit dunklem Band, vorn die weiße Jakobsmuschel."""
    def felt(x, y, w, h):
        return ramp[3] if h01("phat", x, y) > 0.16 else ramp[2]
    def brim_top(x, y, w, h):
        edge = min(x, y, w - 1 - x, h - 1 - y)
        if edge == 0:
            return ramp[2]
        if edge == 1:
            return ramp[4] if h01("phatring", x, y) > 0.7 else ramp[3]
        return felt(x, y, w, h)
    gs.Skin.fill(s, "brim", "top", brim_top)
    s.fill("brim", "bottom", ramp[1])
    for f in SIDES:
        s.fill("brim", f, ramp[2])
    s.fill("crown", "top", lambda x, y, w, h: ramp[4] if 3 <= x <= 4 and 3 <= y <= 4 else felt(x, y, w, h))
    for f in SIDES:
        s.fill("crown", f, lambda x, y, w, h: ramp[1] if y == 3 else felt(x, y, w, h))
    s.clear("crown", ("bottom",))
    # die Muschel: ein kleiner weißer Fächer mit Rippen, unten das Scharnier
    x0, y0, w, h = gs.face_rect("crown", "front")
    s.set(x0 + 3, y0, SHELL[4])
    s.set(x0 + 4, y0, SHELL[4])
    for x, c in ((2, SHELL[3]), (3, SHELL[4]), (4, SHELL[2]), (5, SHELL[3])):
        s.set(x0 + x, y0 + 1, c)
    s.set(x0 + 3, y0 + 2, SHELL[2])
    s.set(x0 + 4, y0 + 2, SHELL[1])


def kettle_hat(s):
    """Eisenhut: breite Stahlkrempe mit glänzendem Ring und Nieten, runde Glocke mit Grat, ein paar Dellen und Rostflecken."""
    def brim_top(x, y, w, h):
        edge = min(x, y, w - 1 - x, h - 1 - y)
        if edge == 0:
            return STEEL[2]
        if edge == 1:
            return STEEL[5] if (x * 7 + y * 3) % 9 == 0 else STEEL[4]
        if edge == 2 and (x + y) % 4 == 0:
            return STEEL[5]                                              # Nieten
        c = STEEL[3]
        return mix(c, RUST, 0.35) if h01("kbrim", x, y) < 0.05 else c
    s.fill("brim", "top", brim_top)
    s.fill("brim", "bottom", STEEL[1])
    for f in SIDES:
        s.fill("brim", f, lambda x, y, w, h: STEEL[3] if x % 4 else STEEL[2])
    def bell(x, y, w, h):
        if y == 3:
            return STEEL[2]                                              # Rand der Glocke
        i = 4 if y == 0 else 3
        if x == 3:
            i += 1                                                       # Glanz
        if h01("kbell", x, y) < 0.07:
            i -= 1                                                       # Delle
        c = STEEL[max(0, min(6, i))]
        return mix(c, RUST, 0.3) if h01("krust", x, y) < 0.05 else c
    for f in SIDES:
        s.fill("crown", f, bell)
    def top(x, y, w, h):
        if x in (3, 4):
            return STEEL[5] if 1 <= y <= 6 else STEEL[4]                 # der Grat von vorn nach hinten
        edge = min(x, y, w - 1 - x, h - 1 - y)
        return STEEL[3] if edge == 0 else STEEL[4]
    s.fill("crown", "top", top)
    s.clear("crown", ("bottom",))


def mail_coif(s):
    """Kettenhaube auf der zweiten Kopfschicht: Seiten und Hinterkopf, vorn umrahmt sie das Gesicht (Wangen und Stirnsaum)."""
    m = chainmail(False)
    for f in ("right", "left", "back"):
        s.fill("hat", f, lambda x, y, w, h: m(x, y, w, h) if y >= 1 else CLEAR)
    x0, y0, w, h = gs.face_rect("hat", "front")
    for y in range(1, 8):
        for x in range(8):
            if y == 1 or x in (0, 7) or (y == 7 and x in (1, 6)):
                s.set(x0 + x, y0 + y, m(x, y, 8, 8))
    s.fill("hat", "top", m)
    s.clear("hat", ("bottom",))


# =============================================================================
# Die Reisenden
# =============================================================================

def pilgrim(look, feminine: bool) -> gs.Skin:
    """Pilger: Pilgerhut mit Muschel, Mantel mit Schulterkragen (zweite Schicht), Strick, Kürbisflasche, Pilgertasche."""
    s, skin, hair = base(look, feminine)
    v = look[4]
    robe, cape, hat = PILGRIM_ROBES[v], PILGRIM_CAPES[v], PILGRIM_HATS[v]
    pilgrim_hat(s, hat)
    torso(s, cloth(robe, 3, f"probe{v}", folds=(1, 6)), cloth(robe, 3, f"probeb{v}", folds=(2, 5)), cloth(robe, 3, f"probes{v}"),
          top=robe[3])
    # der Riemen der Tasche läuft unter dem Kragen quer über die Brust
    gv.strap(s, LEATHER, front_part="body", rising=False)
    # Strick als Gürtel, vorn ein Knoten mit herabhängenden Enden
    s.band("body", 8, lambda x, y, w, h: CORD[3] if (x + y) % 2 else CORD[2])
    x0, y0, w, h = gs.face_rect("body", "front")
    s.set(x0 + 2, y0 + 8, CORD[4])
    s.set(x0 + 2, y0 + 9, CORD[2])
    s.set(x0 + 2, y0 + 10, CORD[3])
    s.set(x0 + 1, y0 + 9, CORD[1])
    # der Schulterkragen (Pelerine): oben auf der zweiten Schicht, mit dunklem Saum; vorn die Muschel
    def collar(x, y, w, h):
        if y > 3:
            return CLEAR
        if y == 3:
            return cape[1] if x % 2 else cape[2]
        return cloth(cape, 3, f"pcape{v}")(x, y, w, h)
    for f in SIDES:
        s.fill("jacket", f, collar)
    s.fill("jacket", "top", cloth(cape, 3, f"pcapet{v}"))
    s.clear("jacket", ("bottom",))
    x0, y0, w, h = gs.face_rect("jacket", "front")
    s.set(x0 + 3, y0 + 1, SHELL[4])
    s.set(x0 + 4, y0 + 1, SHELL[3])
    s.set(x0 + 3, y0 + 2, SHELL[2])
    s.set(x0 + 4, y0 + 2, SHELL[2])
    # die Kürbisflasche hängt an der linken Seite (zweite Schicht, damit sie absteht)
    x0, y0, w, h = gs.face_rect("jacket", "left")
    s.set(x0 + 1, y0 + 7, CORD[2])
    s.set(x0 + 1, y0 + 8, GOURD[2])
    s.set(x0 + 2, y0 + 8, GOURD[3])
    s.set(x0 + 1, y0 + 9, GOURD[3])
    s.set(x0 + 2, y0 + 9, GOURD[4])
    s.set(x0 + 1, y0 + 10, GOURD[1])
    s.set(x0 + 2, y0 + 10, GOURD[2])
    # Ärmel bis zum Handgelenk, darüber auf den Schultern der Kragen
    arms(s, cloth(robe, 3, f"psleeve{v}", folds=(1,)), 11, skin, cuff=robe[1])
    for sleeve in ("rsleeve", "lsleeve"):
        s.clear(sleeve)
        s.rows(sleeve, 0, 2, cloth(cape, 3, f"pshoulder{v}"))
        s.band(sleeve, 2, lambda x, y, w, h: cape[1] if x % 2 else cape[2])
        s.fill(sleeve, "top", cloth(cape, 3, f"pshtop{v}"))
    # die Kutte reicht bis zu den Knöcheln, darunter Sandalen
    skirt_flaps(s, robe, f"pskirt{v}", hem=robe[1])
    dress_legs(s, robe, SANDAL, f"pdress{v}")
    # die Pilgertasche hinten an der Hüfte, auf der Klappe die Muschel
    gv.satchel(s, LEATHER, flap=pal("#2a1a0e", "#3e2818", "#563a22", "#6e4c2e", "#86603c"), buckle=BRASS)
    x0, y0, w, h = gs.face_rect("satchel", "back")
    s.set(x0 + 1, y0 + 2, SHELL[4])
    s.set(x0 + 2, y0 + 2, SHELL[3])
    s.set(x0 + 1, y0 + 3, SHELL[2])
    s.set(x0 + 2, y0 + 3, SHELL[2])
    return s


def merchant(look, feminine: bool) -> gs.Skin:
    """Kaufmann: Barett mit Feder, offene pelzverbrämte Schaube über dem Brokatwams, Goldkette, Ringe, Geldbeutel."""
    s, skin, hair = base(look, feminine)
    v = look[4]
    coat, fur, brocade = MERCHANT_COATS[v], FURS[v], BROCADE[v]
    cap(s, MERCHANT_CAPS[v], band=GOLD[2], brooch=GOLD)
    feather(s, MERCHANT_PLUMES[v])
    velvet = cloth(coat, 3, f"mvelvet{v}", folds=(1,))
    def fur_paint(x, y):
        if v == 2 and (x * 3 + y * 5) % 7 == 0:
            return hexc("#141414")                                      # Hermelin: schwarze Schwänzchen
        return fur[3] if h01("mfur", v, x, y) > 0.3 else fur[2]
    def front(x, y, w, h):
        if x in (2, 5):
            return fur_paint(x, y)                                      # Pelzbesatz an der Öffnung
        if x in (3, 4):
            if y == 8:
                return LEATHER[2]
            return brocade[3] if (y + x) % 3 else brocade[2]             # Brokatwams
        return velvet(x, y, w, h)
    torso(s, front, cloth(coat, 3, f"mvelvetb{v}", folds=(2, 5)), cloth(coat, 3, f"mvelvets{v}"), top=coat[3])
    belt(s, 8, ramp=LEATHER, buckle=GOLD, parts=("body",))
    # zweite Schicht: der Pelzkragen rundum, vorn die Goldkette mit Anhänger
    for f in SIDES:
        s.fill("jacket", f, lambda x, y, w, h: fur_paint(x, y) if y <= 1 else CLEAR)
    s.fill("jacket", "top", lambda x, y, w, h: fur_paint(x, y))
    s.clear("jacket", ("bottom",))
    x0, y0, w, h = gs.face_rect("jacket", "front")
    for (x, y) in ((1, 2), (2, 3), (3, 4), (4, 4), (5, 3), (6, 2)):
        s.set(x0 + x, y0 + y, GOLD[4] if (x + y) % 2 else GOLD[3])
    s.set(x0 + 3, y0 + 5, GOLD[2])
    s.set(x0 + 4, y0 + 5, hexc("#b02030"))                               # ein Rubin im Anhänger
    # Ärmel aus Samt mit Pelzstulpen, an den Fingern Ringe
    arms(s, cloth(coat, 3, f"msleeve{v}", folds=(1,)), 11, skin)
    for arm in ("rarm", "larm"):
        s.rows(arm, 9, 10, lambda x, y, w, h: fur_paint(x, y))
    x0, y0, w, h = gs.face_rect("rarm", "front")
    s.set(x0 + 1, y0 + 11, GOLD[4])
    x0, y0, w, h = gs.face_rect("larm", "front")
    s.set(x0 + 2, y0 + 11, GOLD[3])
    # der Mantel reicht bis zu den Knien (Pelzsaum); darunter enge Beinlinge und spitze Schuhe – die Kauffrau trägt ein langes Kleid
    skirt_flaps(s, coat, f"mskirt{v}", hem=fur[2])
    if feminine:
        dress_legs(s, coat, SHOES, f"mdress{v}")
    else:
        legs(s, cloth(CHARCOAL, 3, f"mhose{v}", folds=(2,), shade_bottom=False), SHOES, 10, cuff=False)
    pouch(s, PURSE)
    return s


def mercenary(look, feminine: bool) -> gs.Skin:
    """Söldner: Eisenhut, Kettenhaube, gesteppter Gambeson mit Kettenkragen, Schärpe, Armschienen, Handschuhe, hohe Stiefel."""
    s, skin, hair = base(look, feminine)
    v = look[4]
    gam, sash = MERCENARY_GAMBESONS[v], MERCENARY_SASHES[v]
    kettle_hat(s)
    if not feminine:
        mail_coif(s)
    torso(s, quilted(gam, 3, f"mgam{v}"), quilted(gam, 3, f"mgamb{v}"), quilted(gam, 3, f"mgams{v}"), top=gam[3])
    # die Schärpe quer über die Brust (von der rechten Schulter zur linken Hüfte), dazu der Gürtel
    for part, face in (("body", "front"), ("body", "back")):
        x0, y0, w, h = gs.face_rect(part, face)
        for i in range(8):
            x = i if face == "front" else 7 - i
            s.set(x0 + x, y0 + i, sash[3] if i % 3 else sash[4])
            if i + 1 < 8:
                s.set(x0 + x, y0 + i + 1, sash[2])
    belt(s, 8, ramp=DARK_LEATHER, buckle=pal("#3b4048", "#565c66", "#757c86", "#9aa1aa", "#c2c8d0"), parts=("body",))
    # zweite Schicht: der Kettenkragen über den Schultern
    m = chainmail(True)
    for f in SIDES:
        s.fill("jacket", f, lambda x, y, w, h: m(x, y, w, 3) if y <= 2 else CLEAR)
    s.fill("jacket", "top", m)
    s.clear("jacket", ("bottom",))
    # Arme: gesteppte Ärmel, Lederarmschienen, Handschuhe; auf den Schultern ebenfalls Kette
    arms(s, quilted(gam, 3, f"mslv{v}"), 12, skin)
    for arm in ("rarm", "larm"):
        s.rows(arm, 7, 9, leather(LEATHER, 3, arm))
        s.band(arm, 7, LEATHER[4])
        s.rows(arm, 10, 11, lambda x, y, w, h: DARK_LEATHER[3] if y == 10 else DARK_LEATHER[2])
        s.fill(arm, "bottom", DARK_LEATHER[1])
    for sleeve in ("rsleeve", "lsleeve"):
        s.clear(sleeve)
        s.rows(sleeve, 0, 1, m)
        s.fill(sleeve, "top", m)
    # Beine: dunkle Hose, hohe Stiefel; der Gambeson reicht über die Oberschenkel
    legs(s, cloth(UMBER, 2, f"mtrousers{v}", folds=(1,), shade_bottom=False), BOOTS, 6)
    for pants in ("rpants", "lpants"):
        s.clear(pants)
        s.rows(pants, 0, 1, quilted(gam, 3, pants + str(v)))
        s.band(pants, 2, gam[1])
    if feminine:
        # die Söldnerin: der Gambeson fällt vorn und hinten bis über die Knie
        def skirt(x, y, w, h):
            if y == h - 1:
                return gam[1]
            return quilted(gam, 3, f"mskirt{v}")(x, y, w, h)
        for part in ("flap_front", "flap_back"):
            s.fill_all(part, skirt)
            s.fill(part, "top", gam[2])
    pouch(s, LEATHER)
    return s


def wanderer(look, feminine: bool) -> gs.Skin:
    """Wanderer (seit 3.7.9, erzählt am Lagerfeuer Sagen): Gugel mit zurückgeschlagener Kapuze, langer verwitterter Reisemantel mit
    Ledergürtel, Stiefel, die Umhängetasche mit einer Kartenrolle (Teile: Gugel, Kutte, Tasche)."""
    s, skin, hair = base(look, feminine)
    v = look[4]
    cloak, hood_ramp = WANDERER_CLOAKS[v], WANDERER_HOODS[v]
    gv.hood(s, hood_ramp, seed=f"whood{v}")
    torso(s, cloth(cloak, 3, f"wrobe{v}", folds=(1, 6)), cloth(cloak, 3, f"wrobeb{v}", folds=(2, 5)), cloth(cloak, 3, f"wrobes{v}"),
          top=cloak[3])
    # der Riemen der Tasche quer über die Brust, darunter der Gürtel
    gv.strap(s, LEATHER, front_part="body", rising=True)
    belt(s, 8, ramp=LEATHER, buckle=BRASS)
    arms(s, cloth(cloak, 3, f"wsleeve{v}", folds=(1,)), 11, skin, cuff=cloak[1])
    skirt_flaps(s, cloak, f"wskirt{v}", hem=cloak[1])
    dress_legs(s, cloak, BOOTS, f"wdress{v}")
    gv.satchel(s, LEATHER, flap=pal("#2a1a0e", "#3e2818", "#563a22", "#6e4c2e", "#86603c"), buckle=BRASS)
    # aus der Tasche schaut eine Kartenrolle
    x0, y0, w, h = gs.face_rect("satchel", "top")
    s.set(x0 + 1, y0, PARCHMENT[3])
    s.set(x0 + 2, y0, PARCHMENT[4])
    x0, y0, w, h = gs.face_rect("satchel", "back")
    s.set(x0 + 1, y0, PARCHMENT[2])
    s.set(x0 + 2, y0, PARCHMENT[3])
    return s


# Gesichter: (Hautton, Haare, Augen, Gesicht, Farbvariante)
KINDS = {
    "pilgrim": (pilgrim, [("light", "gray", "blue", "fullbeard", 0), ("tan", "brown", "brown", "stubble", 1),
                          ("medium", "chestnut", "green", "woman", 2)]),
    "merchant": (merchant, [("medium", "black", "brown", "mustache", 0), ("light", "blond", "gray", "beard", 1),
                            ("light", "red", "blue", "woman", 2)]),
    "mercenary": (mercenary, [("tan", "brown", "gray", "stubble", 0), ("light", "red", "green", "fullbeard", 1),
                              ("medium", "black", "brown", "woman", 2)]),
    "wanderer": (wanderer, [("light", "gray", "gray", "fullbeard", 0), ("tan", "black", "brown", "stubble", 1),
                            ("light", "blond", "blue", "woman", 2)]),
}


def all_skins() -> dict[str, Image.Image]:
    out: dict[str, Image.Image] = {}
    for name, (painter, looks) in KINDS.items():
        for i, look in enumerate(looks):
            out[f"{name}_{i + 1}"] = painter(look, i == len(looks) - 1).img
    return out


def main():
    skins = all_skins()
    TEX.mkdir(parents=True, exist_ok=True)
    for key, img in skins.items():
        img.save(TEX / f"{key}.png")
    print(f"{len(skins)} Texturen der Reisenden geschrieben")
    if "--preview" in sys.argv:
        scale = 6
        keys = list(skins)
        sheet = Image.new("RGBA", (len(keys) * 36 * scale, 34 * scale), (90, 110, 130, 255))
        for i, key in enumerate(keys):
            for j, back in enumerate((False, True)):
                view = gs.front_view(skins[key], back).resize((16 * scale, 32 * scale), Image.NEAREST)
                sheet.alpha_composite(view, (i * 36 * scale + j * 17 * scale, 4))
        sheet.save(SCRATCH / "traveler_preview.png")
        print("Vorschau:", SCRATCH / "traveler_preview.png")


if __name__ == "__main__":
    main()
