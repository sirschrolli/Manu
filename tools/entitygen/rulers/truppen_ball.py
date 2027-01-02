"""Was man auf dem Hofball trägt (seit Java 2.0 Vorschau 31): weite Kleider bis zum Boden mit Schleppe, Spitzhut und Hörnerhaube mit Schleier, Schapel und Grafenreif, lange
Hängeärmel, für die Herren die Houppelande mit Pelz – und was die Mundschenke tragen: Tablett, Kelch und Kanne. Die Stücke hängen am selben Gerüst wie alle anderen
(:mod:`truppen`); wer sie trägt, steht in :mod:`truppen_volk`."""
from __future__ import annotations

from . import paint as P
from .parts import box, mirror, sbox
from .truppen import Kit
from .waffen import octa


def _rund(m, b, y0, y1, r, mat):
    octa(m, b, y0, y1, r, mat)


def koepfe(k: Kit) -> None:
    m = k.m
    k.piece("h_hennin")                                                                         # der hohe Spitzhut, schräg nach hinten, von der Spitze weht ein Schleier
    b = k.on("head", pivot=(0, -6.3, 0.7), rotation=(-30, 0, 0))
    _rund(m, b, -1.3, 0.9, 4.15, "ballband")
    for y0, y1, r in ((-4.0, -1.1, 3.55), (-6.7, -3.8, 2.85), (-9.3, -6.5, 2.15), (-11.6, -9.1, 1.45), (-13.2, -11.4, 0.85)):
        _rund(m, b, y0, y1, r, "ballhaube")
    _rund(m, b, -7.1, -6.4, 2.75, "ballband")
    q = k.on("head", "_schleier", pivot=(0, -17.2, 7.4), rotation=(24, 0, 0))                   # (er hängt am Kopf selbst, nicht am schrägen Hut: So weht er im Spiel als Kette, truppen_export)
    box(m, q, -1.1, 1.1, -0.3, 5.2, -0.12, 0.12, "schleier")
    q = k.sub(q, "2", (0, 5.0, 0), (-9, 0, 0))
    box(m, q, -2.0, 2.0, -0.2, 6.4, -0.12, 0.12, "schleier")
    q = k.sub(q, "3", (0, 6.2, 0), (-7, 0, 0))
    box(m, q, -2.9, 2.9, -0.2, 6.9, -0.12, 0.12, "schleier_saum")
    f = k.sub(k.small(k.on("head", "_stirn")), "schmuck", (0, -5.6, -3.9), (0, 0, 45))                    # über der Stirn eine Schlaufe mit einem Stein
    box(m, f, -0.55, 0.55, -0.55, 0.55, -0.25, 0.2, "trim_plate")
    box(m, f, -0.28, 0.28, -0.28, 0.28, -0.45, 0.0, "gem")

    k.piece("h_escoffion")                                                                      # die Hörnerhaube: zwei Kegel zu den Seiten, darüber liegt ein Schleier
    b = k.on("head", pivot=(0, -6.2, 0.5), rotation=(-8, 0, 0))
    box(m, b, -3.95, 3.95, -1.3, 0.9, -3.9, 3.8, "ballband")
    box(m, b, -3.3, 3.3, -2.3, -1.1, -3.2, 3.2, "ballhaube")
    for sx in (-1, 1):
        q = k.sub(b, "r" if sx < 0 else "l", (2.3 * sx, -1.2, 0.2), (0, 0, 46 * sx))
        _rund(m, q, -2.6, 0.8, 2.5, "ballhaube")
        _rund(m, q, -5.0, -2.4, 1.95, "ballhaube")
        _rund(m, q, -5.6, -4.8, 1.55, "ballband")
        v = k.on("head", f"_schleier_{'r' if sx < 0 else 'l'}", pivot=(6.0 * sx, -10.9, 1.7))
        box(m, v, *sorted((-1.9 * sx, 0.9 * sx)), -0.3, 6.8, 0.1, 0.34, "schleier")
        v = k.sub(v, "2", (0, 6.6, 0.1), (9, 0, 0))
        box(m, v, *sorted((-2.1 * sx, 1.1 * sx)), 0.0, 5.6, 0.0, 0.24, "schleier_saum")
    box(m, b, -5.2, 5.2, -3.7, -3.45, -0.6, 3.2, "schleier")

    k.piece("h_circlet")                                                                        # ein Schapel: schmaler Reif mit Blüten aus Email, das Haar bleibt offen
    b = k.on("head", pivot=(0, -6.3, 0), rotation=(-7, 0, 0))
    for a in (0, 90):
        q = k.sub(b, f"r{a}", (0, 0, 0), (0, a, 0))
        for sx in (-1, 1):
            box(m, q, *sorted((3.72 * sx, 4.06 * sx)), -0.34, 0.34, -3.95, 3.95, "trim_plate")
    f = k.small(b)
    for i in range(9):
        q = k.sub(f, f"p{i}", (0, 0, 0), (0, -56 + 14 * i, 0))
        r = 0.52 if i % 2 == 0 else 0.34
        box(m, q, -r, r, -r, r, -4.5, -4.0, "gem" if i % 2 == 0 else "perle")

    k.piece("h_coronet")                                                                        # der Grafenreif: abwechselnd Blätter und Perlen, kein Bügel, kein Zeichen darauf
    b = k.on("head", pivot=(0, -6.5, 0), rotation=(-7, 0, 0))
    for a in (0, 90):
        q = k.sub(b, f"r{a}", (0, 0, 0), (0, a, 0))
        for sx in (-1, 1):
            box(m, q, *sorted((3.78 * sx, 4.26 * sx)), -0.9, 0.9, -4.1, 4.1, "trim_plate")
    for i in range(12):
        q = k.sub(b, f"z{i}", (0, 0, 0), (0, 30 * i, 0))
        if i % 2 == 0:                                                                          # eine Raute auf kurzem Stiel
            box(m, q, -0.5, 0.5, -1.5, -0.8, -4.45, -4.0, "trim_plate")
            r = k.sub(q, "raute", (0, -2.25, -4.25), (0, 0, 45))
            box(m, r, -0.72, 0.72, -0.72, 0.72, -0.28, 0.28, "trim_plate")
        else:
            box(m, q, -0.2, 0.2, -1.5, -0.8, -4.4, -4.05, "trim_plate")
            box(m, q, -0.42, 0.42, -2.2, -1.4, -4.6, -3.9, "perle")
    f = k.small(b)
    for i in range(7):
        q = k.sub(f, f"s{i}", (0, 0, 0), (0, -66 + 22 * i, 0))
        box(m, q, -0.45, 0.45, -0.45, 0.45, -4.55, -4.1, "gem" if i % 2 == 0 else "perle")


def kleider(k: Kit) -> None:
    m = k.m

    def both(name, fn):
        k.piece(name)
        mirror(fn)

    k.piece("t_gown")                                                                           # enges Mieder aus Samt, tiefer Ausschnitt mit Brokat, Pelzkragen, hoher Gürtel
    b = k.on("chest")
    box(m, b, -3.85, 3.85, -6.4, 0.15, -2.2, 2.25, "ballsamt")
    box(m, b, -1.9, 1.9, -6.5, -3.0, -2.38, -2.1, "brokat")
    box(m, b, -3.1, 3.1, -5.0, -2.5, -2.95, -2.1, "ballsamt")
    box(m, b, -1.2, 1.2, -5.1, -3.2, -3.04, -2.8, "brokat")
    box(m, b, -4.3, 4.3, -7.3, -5.9, 1.2, 2.9, "ballpelz")
    for sx in (-1, 1):
        q = k.sub(b, "r" if sx < 0 else "l", (3.3 * sx, -7.0, -2.35), (0, 0, 27 * sx))
        box(m, q, -0.85, 0.85, 0.0, 5.3, -0.95, 0.2, "ballpelz")
        box(m, q, -0.85, 0.85, -0.3, 0.9, -0.8, 4.2, "ballpelz")
    f = k.small(b)
    for i in range(7):                                                                          # eine Kette aus Perlen, in der Mitte ein Stein
        x = -1.8 + 0.6 * i
        y = -6.9 + 1.5 * (1 - (x / 1.8) ** 2)
        box(m, f, x - 0.22, x + 0.22, y - 0.22, y + 0.22, -2.62, -2.2, "perle")
    q = k.sub(f, "stein", (0, -4.9, -2.9), (0, 0, 45))
    box(m, q, -0.45, 0.45, -0.45, 0.45, -0.35, 0.1, "trim_plate")
    box(m, q, -0.26, 0.26, -0.26, 0.26, -0.5, 0.0, "gem")
    b = k.on("belly")
    box(m, b, -3.35, 3.35, -4.9, 0.7, -2.15, 2.15, "ballsamt")
    box(m, b, -3.6, 3.6, -4.9, -3.3, -2.45, 2.4, "ballband")
    box(m, k.small(b), -0.85, 0.85, -4.9, -3.3, -2.75, -2.3, "trim_plate")

    k.piece("s_gown")                                                                           # der Rock: eine Glocke aus vielen Bahnen bis zum Boden, unten ein breiter Saum
    b = k.on("hips")
    box(m, b, -4.0, 4.0, -1.5, 1.9, -2.6, 2.6, "ballsamt")
    for part, z in (("skirt_f", -1), ("skirt_b", 1)):
        box(m, k.on(part), -4.0, 4.0, -0.8, 5.8, -0.5, 0.5, "ballrock")
        q = k.on(part + "2", rotation=(-5 * -z, 0, 0))
        box(m, q, -4.9, 4.9, -0.5, 6.2, -0.55, 0.55, "ballrock")
        box(m, q, -5.2, 5.2, 5.1, 6.9, -0.72, 0.72, "ballsaum")
    for s, sx in (("r", -1), ("l", 1)):
        b = k.on(f"tasset_{s}")
        box(m, b, -0.5, 0.5, -0.9, 6.1, -3.5, 3.5, "ballrock")
        for z in (-1, 1):                                                                       # die Ecken: schräge Bahnen zwischen vorn und der Seite
            q = k.sub(b, "v" if z < 0 else "h", (-0.25 * sx, -0.6, 3.1 * z), (0, 42 * z * sx, 0))
            box(m, q, -0.45, 0.45, 0, 6.6, -1.9, 1.9, "ballrock")
        q = k.sub(b, "2", (0.1 * sx, 5.8, 0), (0, 0, -7 * sx))
        box(m, q, -0.55, 0.55, -0.2, 5.8, -4.3, 4.3, "ballrock")
        box(m, q, -0.72, 0.72, 4.6, 6.4, -4.6, 4.6, "ballsaum")
        for z in (-1, 1):
            p = k.sub(q, "v" if z < 0 else "h", (-0.5 * sx, 0.0, 3.9 * z), (0, 42 * z * sx, 0))
            box(m, p, -0.5, 0.5, -0.2, 5.8, -2.3, 2.3, "ballrock")
            box(m, p, -0.68, 0.68, 4.6, 6.4, -2.5, 2.5, "ballsaum")

    k.piece("p_train")                                                                          # die Schleppe: fällt von der Hüfte und liegt ein Stück auf dem Boden
    b = k.on("skirt_b", "_schleppe", pivot=(0, -0.4, 0.9), rotation=(6, 0, 0))
    box(m, b, -3.1, 3.1, 0.0, 6.2, 0.0, 0.5, "ballsamt")
    q = k.sub(b, "2", (0, 6.0, 0.1), (14, 0, 0))
    box(m, q, -3.7, 3.7, 0.0, 5.8, 0.0, 0.5, "ballsamt")
    q = k.sub(q, "3", (0, 5.7, 0.1), (62, 0, 0))
    box(m, q, -4.3, 4.3, 0.0, 6.4, 0.0, 0.42, "ballsamt")
    box(m, q, -4.6, 4.6, 5.6, 7.2, -0.06, 0.52, "ballpelz")

    def bell(s, sx):                                                                            # eng am Arm, am Ellenbogen öffnet sich ein langer Hängeärmel
        a = k.on(f"arm_{s}")
        m.cube(a, (-2, -1.6, -2), (4, 7, 4), "ballsamt", inflate=0.12)
        box(m, a, -2.35, 2.35, -2.0, -0.5, -2.35, 2.35, "ballband")
        box(m, a, -2.4, 2.4, 3.4, 5.2, -2.4, 2.4, "ballpelz")
        f = k.on(f"forearm_{s}")
        m.cube(f, (-2, -0.6, -2), (4, 5.4, 4), "brokat", inflate=-0.18)
        box(m, f, -1.95, 1.95, 3.9, 4.9, -1.95, 1.95, "ruesche")
        q = k.sub(a, "haengt", (0.6 * sx, 4.6, 0.4), (0, 0, -4 * sx))
        box(m, q, -1.5, 1.5, 0.0, 5.6, -2.0, 2.0, "haengeaermel")
        q = k.sub(q, "2", (0, 5.4, 0), (4, 0, -3 * sx))
        box(m, q, -1.2, 1.2, 0.0, 4.6, -2.3, 2.3, "haengeaermel_saum")
    both("a_bell", bell)

    k.piece("t_houppe")                                                                         # die Houppelande des Herrn: in Falten gelegt, stehender Kragen, Pelz vorn hinab
    b = k.on("chest")
    box(m, b, -4.2, 4.2, -7.1, 0.3, -2.6, 2.6, "houppe")
    box(m, b, -3.0, 3.0, -8.7, -6.9, -2.7, 2.7, "ballpelz")
    box(m, b, -0.9, 0.9, -7.0, 0.3, -2.95, -2.4, "ballpelz")
    for i, x in enumerate((-3.3, -2.0, 2.0, 3.3)):
        box(m, b, x - 0.42, x + 0.42, -6.2, 0.3, -2.9, 2.9, "houppe")
    b = k.on("belly")
    box(m, b, -3.9, 3.9, -4.9, 0.7, -2.45, 2.45, "houppe")
    box(m, b, -0.9, 0.9, -4.9, 0.7, -2.8, -2.3, "ballpelz")
    b = k.on("hips")
    box(m, b, -4.25, 4.25, -1.7, 0.1, -2.85, 2.85, "ballband")
    box(m, k.small(b), -1.05, 1.05, -1.9, 0.3, -3.2, -2.7, "trim_plate")
    box(m, b, -4.05, 4.05, 0.0, 1.9, -2.65, 2.65, "houppe")

    k.piece("s_houppe")
    for part in ("skirt_f", "skirt_b"):
        b = k.on(part)
        box(m, b, -3.8, 3.8, -0.5, 5.6, -0.46, 0.46, "houppe")
        if part == "skirt_f":
            box(m, b, -0.8, 0.8, -0.5, 5.6, -0.72, -0.2, "ballpelz")
        q = k.on(part + "2")
        box(m, q, -4.1, 4.1, -0.2, 3.9, -0.48, 0.48, "houppe")
        box(m, q, -4.25, 4.25, 3.4, 4.8, -0.64, 0.64, "ballpelz")
    for s, sx in (("r", -1), ("l", 1)):
        b = k.on(f"tasset_{s}")
        box(m, b, -0.48, 0.48, -0.7, 5.9, -3.2, 3.2, "houppe")
        q = k.sub(b, "2", (0.05 * sx, 5.7, 0), (0, 0, -3 * sx))
        box(m, q, -0.5, 0.5, 0.0, 3.7, -3.5, 3.5, "houppe")
        box(m, q, -0.66, 0.66, 3.2, 4.6, -3.7, 3.7, "ballpelz")

    def wide(s, sx):                                                                            # weite Ärmel, am Handgelenk Pelz, innen ein heller Unterärmel
        a = k.on(f"arm_{s}")
        m.cube(a, (-2, -1.6, -2), (4, 7, 4), "houppe", inflate=0.42)
        f = k.on(f"forearm_{s}")
        m.cube(f, (-2, -0.6, -2), (4, 5.6, 4), "ruesche", inflate=-0.2)
        box(m, f, -2.7, 2.7, -0.8, 3.4, -2.6, 3.1, "houppe")
        box(m, f, -2.9, 2.9, 2.6, 4.0, -2.8, 3.5, "ballpelz")
        box(m, f, -2.3, 2.3, 2.0, 5.6, 1.9, 3.3, "houppe")
    both("a_wide", wide)


def geraet(k: Kit) -> None:
    m = k.m
    k.piece("k_tray")                                                                           # ein silbernes Tablett auf der erhobenen linken Hand: drei Kelche, dazu Gebäck; im Spiel
    b = k.on("hand_l", pivot=(0, 2.9, 0), rotation=(-153.3, 0, 21))                             # hängt es wie ein Pendel und bleibt deshalb immer gerade (truppen_export, FLAGS)
    octa(m, b, -0.35, 0.05, 4.9, "silberblech")
    octa(m, b, -0.75, -0.25, 5.25, "silberblech", False)
    for i, (x, z) in enumerate(((-2.0, -1.6), (1.9, -1.9), (0.2, 1.8))):
        q = k.sub(b, f"kelch{i}", (x, -0.5, z))
        octa(m, q, -0.25, 0.1, 0.8, "trim_plate")
        octa(m, q, -1.4, -0.2, 0.26, "trim_plate", False)
        octa(m, q, -3.1, -1.3, 0.85, "trim_plate")
        octa(m, q, -3.2, -2.9, 0.62, "traubenwein")
    f = k.small(b)
    for i, (x, z) in enumerate(((-2.9, 1.5), (-1.8, 2.5), (2.7, 1.2), (3.1, 0.1))):
        box(m, k.sub(f, f"g{i}", (x, -0.9, z), (0, 31 * i, 0)), -0.62, 0.62, -0.42, 0.4, -0.62, 0.62, "brot")

    k.piece("k_cup")                                                                            # ein Kelch in der rechten Hand: der Stiel in der Faust, der Becher oben
    b = k.on("hand_r", pivot=(0, 1.7, 0), rotation=(90, 0, 0))
    octa(m, b, 2.2, 2.6, 1.05, "trim_plate")
    octa(m, b, -2.5, 2.3, 0.32, "trim_plate", False)
    octa(m, b, -3.1, -2.3, 0.72, "trim_plate", False)
    octa(m, b, -5.2, -2.9, 1.2, "trim_plate")
    octa(m, b, -5.3, -4.9, 0.9, "traubenwein")

    k.piece("k_book")                                                                           # ein aufgeschlagenes Buch auf der linken Hand (Bewegung „liest_buch“)
    b = k.on("hand_l", pivot=(-1.32, 1.07, -3.01), rotation=(-27.1, -19.5, -44.7))
    for s in (-1, 1):
        q = k.sub(b, "r" if s < 0 else "l", (0, 0, 0), (0, 0, -9 * s))
        x = lambda a, c, s=s: (min(a * s, c * s), max(a * s, c * s))
        box(m, q, *x(0.0, 3.75), 0.0, 0.30, -2.75, 2.75, "buchdeckel")
        box(m, q, *x(0.05, 3.5), -0.62, 0.02, -2.5, 2.5, "papier")
    box(m, b, -0.28, 0.28, 0.02, 0.5, -2.75, 2.75, "buchdeckel")


def materials(hem) -> dict:
    lea = P.leather
    return {
        "ballhaube": P.cloth("field", 0.50, 0.10, 1.6), "ballband": P.cloth("charge", 0.56, 0.08, 1.2, hem=hem("tb", 0.5, "charge", 0.70)),
        "schleier": P.cloth("white", 0.86, 0.12, 1.1), "schleier_saum": P.cloth("white", 0.84, 0.14, 1.1, hem=hem("t", 0.5, "charge", 0.62)),
        "perle": P.plate("bone", None, 0.86, rnd=0.5, worn=0.0), "ballsamt": P.cloth("field", 0.44, 0.15, 1.9), "brokat": P.cloth("charge", 0.58, 0.20, 0.8),
        "ballrock": P.cloth("field", 0.46, 0.26, 1.25), "ballsaum": P.cloth("charge", 0.54, 0.20, 1.1, hem=hem("tb", 0.5, "charge", 0.72)),
        "ballpelz": P.feathers("white", None, 0.72, row=1.1, width=0.8), "haengeaermel": P.cloth("field", 0.42, 0.20, 1.4, hem=hem("lr", 0.5, "charge", 0.58)),
        "haengeaermel_saum": P.cloth("field", 0.42, 0.20, 1.4, hem=hem("lrb", 0.5, "charge", 0.60)), "houppe": P.cloth("field", 0.42, 0.24, 1.5, hem=hem("b", 0.5, "field", 0.30)),
        "silberblech": P.plate("steel", None, 0.72, rnd=0.2, worn=0.05), "traubenwein": P.cloth("rot", 0.24, 0.05, 1.0),
        "buchdeckel": P.leather("leather", 0.34),
    }
