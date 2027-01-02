"""Umzugsprobe: vergleicht zwei Stände desselben Weltordners – wie ihn die alte Fassung gespeichert hat und wie er nach einem Besuch mit der neuen aussieht.

    python3 -I vergleich.py ALT NEU

Gemeldet wird, was der Mod gehört und fehlt oder anders ist: Blöcke, Fässer und Truhen mit ihrem Inhalt, Wesen (nach ihrem Namen), die Daten der Welt und des Spielers.
"""
import collections
import gzip
import struct
import sys
import zlib
from pathlib import Path

MOD = 'kingdomsatwar'


class Leser:
    def __init__(self, daten):
        self.d, self.i = daten, 0

    def zahl(self, art, n):
        w = struct.unpack_from('>' + art, self.d, self.i)[0]
        self.i += n
        return w

    def text(self):
        n = self.zahl('H', 2)
        s = self.d[self.i:self.i + n].decode('utf-8', 'replace')
        self.i += n
        return s

    def wert(self, t):
        if t == 1: return self.zahl('b', 1)
        if t == 2: return self.zahl('h', 2)
        if t == 3: return self.zahl('i', 4)
        if t == 4: return self.zahl('q', 8)
        if t == 5: return self.zahl('f', 4)
        if t == 6: return self.zahl('d', 8)
        if t in (7, 11, 12):
            n = self.zahl('i', 4)
            art, b = {7: ('b', 1), 11: ('i', 4), 12: ('q', 8)}[t]
            w = struct.unpack_from(f'>{n}{art}', self.d, self.i)
            self.i += n * b
            return w
        if t == 8: return self.text()
        if t == 9:
            e, n = self.zahl('b', 1), self.zahl('i', 4)
            return [self.wert(e) for _ in range(n)]
        if t == 10:
            aus = {}
            while (e := self.zahl('b', 1)) != 0:
                k = self.text()
                aus[k] = self.wert(e)
            return aus
        raise ValueError(t)


def nbt(daten):
    if daten[:2] == b'\x1f\x8b':
        daten = gzip.decompress(daten)
    l = Leser(daten)
    t = l.zahl('b', 1)
    l.text()
    return l.wert(t)


def chunks(datei):
    roh = datei.read_bytes()
    for i in range(1024):
        if len(roh) < 8192:
            return
        ort = struct.unpack_from('>I', roh, i * 4)[0]
        if not ort:
            continue
        a = (ort >> 8) * 4096
        n, art = struct.unpack_from('>IB', roh, a)
        daten = roh[a + 5:a + 4 + n]
        if art & 128:
            continue
        yield nbt(zlib.decompress(daten) if art == 2 else gzip.decompress(daten) if art == 1 else daten)


def bloecke(chunk):
    """(x, y, z) -> Name, nur Blöcke der Mod."""
    cx, cz = chunk.get('xPos'), chunk.get('zPos')
    for s in chunk.get('sections', []):
        bs = s.get('block_states')
        if not bs:
            continue
        palette = [p if isinstance(p, str) else p.get('Name', p.get('', '?')) for p in bs['palette']]
        if not any(p.startswith(MOD) for p in palette):
            continue
        sy = s['Y'] * 16
        daten = bs.get('data')
        if daten is None:
            for i in range(4096):
                yield (cx * 16 + (i & 15), sy + (i >> 8), cz * 16 + (i >> 4 & 15)), palette[0]
            continue
        bits = max(4, (len(palette) - 1).bit_length())
        je = 64 // bits
        maske = (1 << bits) - 1
        for i in range(4096):
            w = daten[i // je] & 0xFFFFFFFFFFFFFFFF
            p = palette[w >> (i % je * bits) & maske]
            if p.startswith(MOD):
                yield (cx * 16 + (i & 15), sy + (i >> 8), cz * 16 + (i >> 4 & 15)), p


def alle_bloecke_bei(chunk, orte):
    """Was jetzt an diesen Stellen steht (auch fremde Blöcke)."""
    aus = {}
    je_sektion = collections.defaultdict(list)
    for (x, y, z) in orte:
        je_sektion[y >> 4].append((x, y, z))
    for s in chunk.get('sections', []):
        if s['Y'] not in je_sektion or not s.get('block_states'):
            continue
        bs = s['block_states']
        palette = [p if isinstance(p, str) else p.get('Name', p.get('', '?')) for p in bs['palette']]
        daten = bs.get('data')
        bits = max(4, (len(palette) - 1).bit_length())
        je = 64 // bits
        for (x, y, z) in je_sektion[s['Y']]:
            i = (y & 15) << 8 | (z & 15) << 4 | (x & 15)
            aus[x, y, z] = palette[0] if daten is None else palette[(daten[i // je] & 0xFFFFFFFFFFFFFFFF) >> (i % je * bits) & ((1 << bits) - 1)]
    return aus


def dimension(pfad, wurzel):
    t = pfad.parent.parent.relative_to(wurzel).as_posix()
    return t.replace('dimensions/', '') or 'overworld'


def marke(v, i):
    """Woran man einen Eintrag einer Liste wiedererkennt (sonst an seinem Platz)."""
    if isinstance(v, dict):
        for k in ('id', 'Slot', 'slot', 'uuid', 'UUID', 'type', 'name'):
            if isinstance(v.get(k), (str, int, tuple)):
                return f'{k}={v[k]}'
    return str(i)


def flach(w, vor=''):
    if isinstance(w, dict):
        for k, v in w.items():
            yield from flach(v, f'{vor}/{k}')
        if not w:
            yield vor, '{}'
    elif isinstance(w, list):
        gesehen = collections.Counter()
        for i, v in enumerate(w):
            m = marke(v, i)
            gesehen[m] += 1
            yield from flach(v, f'{vor}[{m}{"" if gesehen[m] == 1 else "#" + str(gesehen[m])}]')
        if not w:
            yield vor, '[]'
    else:
        yield vor, w


def welt(wurzel):
    aus = dict(chunks={}, wesen={}, dateien={})
    for f in sorted(wurzel.rglob('region/*.mca')):
        d = dimension(f, wurzel)
        for c in chunks(f):
            aus['chunks'][d, c.get('xPos'), c.get('zPos')] = c
    for f in sorted(wurzel.rglob('entities/*.mca')):
        d = dimension(f, wurzel)
        for c in chunks(f):
            for e in c.get('Entities', []):
                aus['wesen'].setdefault(d, []).append(e)
    for f in sorted(list(wurzel.rglob('*.dat'))):
        try:
            aus['dateien'][f.relative_to(wurzel).as_posix()] = nbt(f.read_bytes())
        except Exception as e:                                       # noqa: BLE001
            print('unlesbar:', f, e)
    return aus


def name(e):
    n = e.get('CustomName')
    if isinstance(n, dict):
        n = n.get('text', str(n))
    return n


def main():
    alt, neu = welt(Path(sys.argv[1])), welt(Path(sys.argv[2]))
    print(f"Chunks {len(alt['chunks'])} -> {len(neu['chunks'])}")
    # Blöcke
    weg = collections.Counter(); gleich = 0; fehlende = 0; beispiele = {}; halb = 0; lücken = []
    for k, c in alt['chunks'].items():
        if c.get('Status') != 'minecraft:full':
            halb += 1                                                  # (erst angefangen: Dort war noch niemand, das Spiel baut ihn beim nächsten Mal zu Ende)
            continue
        da = dict(bloecke(c))
        if not da:
            continue
        n = neu['chunks'].get(k)
        if n is None:
            fehlende += 1
            weg[k[0], '(Chunk fehlt)', ''] += len(da)
            continue
        jetzt = alle_bloecke_bei(n, da)
        if len(jetzt) < len(da):
            leer = [o for o in da if o not in jetzt]
            lücken.append((k, c.get('Status'), n.get('Status'), sorted({o[1] >> 4 for o in leer}), sorted(s['Y'] for s in n.get('sections', []) if s.get('block_states')), len(n.get('sections', []))))
        for ort, was in da.items():
            nun = jetzt.get(ort, '?')
            if nun == was:
                gleich += 1
            else:
                weg[k[0], was, nun] += 1
                beispiele.setdefault((k[0], was, nun), ort)
    print(f'Blöcke der Mod: {gleich} unverändert, {sum(weg.values())} anders, {fehlende} Chunks fehlen ({halb} waren noch gar nicht fertig)')
    print('Chunks, in denen Abschnitte fehlen:', len(lücken), collections.Counter((l[0][0], l[2]) for l in lücken).most_common(12))
    for l in lücken[:4] + lücken[-4:]:
        print('  LÜCKE', l)
    for (d, was, nun), n in weg.most_common(60):
        print(f'  BLOCK {d}: {was} -> {nun}: {n} (z. B. {beispiele.get((d, was, nun))})')
    # Blockwesen und Inhalte
    def inhalte(w):
        aus = {}
        for (d, _, _), c in w['chunks'].items():
            for b in c.get('block_entities', []):
                aus[d, b['x'], b['y'], b['z']] = b
        return aus
    a, n = inhalte(alt), inhalte(neu)
    print(f'Blockwesen {len(a)} -> {len(n)}')
    fort = collections.Counter(); stuecke = heil = 0; anders = collections.Counter(); bsp = {}
    for ort, b in a.items():
        m = n.get(ort)
        if b.get('id') == 'DUMMY':
            continue                                                   # (so merkt sich das Spiel Blockwesen, die es erst beim Betreten anlegt)
        if m is None:
            fort[ort[0], b.get('id')] += 1
            continue
        if b.get('id') != m.get('id'):
            fort[ort[0], f"{b.get('id')} -> {m.get('id')}"] += 1
        vorher = {i.get('Slot'): i for i in b.get('Items', []) if isinstance(i, dict)}
        nachher = {i.get('Slot'): i for i in m.get('Items', []) if isinstance(i, dict)}
        for s, i in vorher.items():
            stuecke += 1
            j = nachher.get(s)
            if j == i:
                heil += 1
            elif j is None:
                anders[f"{i.get('id')} ist weg"] += 1
                bsp.setdefault(f"{i.get('id')} ist weg", str(i)[:200])
            elif j.get('id') != i.get('id') or j.get('count') != i.get('count'):
                anders[f"{i.get('count')}x {i.get('id')} -> {j.get('count')}x {j.get('id')}"] += 1
            else:
                ka, kn = dict(flach(i.get('components', {}))), dict(flach(j.get('components', {})))
                u = sorted({k.split('/')[1] if '/' in k else k for k in set(ka) ^ set(kn)} | {k.split('/')[1] for k in set(ka) & set(kn) if ka[k] != kn[k] and '/' in k})
                anders['Eigenschaft ' + ', '.join(u)] += 1
                bsp.setdefault('Eigenschaft ' + ', '.join(u), f"{i.get('id')}: {str(i.get('components'))[:160]} => {str(j.get('components'))[:160]}")
    for (d, was), z in fort.most_common(40):
        print(f'  BLOCKWESEN {d}: {was}: {z}')
    print(f'Gegenstände in Behältern: {stuecke}, davon unverändert {heil}')
    for was, z in anders.most_common(80):
        print(f'  GEGENSTAND {was}: {z}   {bsp.get(was, "")}')
    # Wesen
    def benannt(w):
        return {name(e): (e.get('id'), d) for d, liste in w['wesen'].items() for e in liste if name(e) and str(name(e)).startswith('U ')}
    wa, wn = benannt(alt), benannt(neu)
    print(f'Benannte Wesen {len(wa)} -> {len(wn)}')
    for k, (i, d) in sorted(wa.items()):
        if k not in wn:
            print(f'  WESEN fort: {k} ({i}) in {d}')
        elif wn[k][0] != i:
            print(f'  WESEN anders: {k}: {i} -> {wn[k][0]}')
    za = collections.Counter((d, e.get('id')) for d, l in alt['wesen'].items() for e in l if str(e.get('id')).startswith(MOD))
    zn = collections.Counter((d, e.get('id')) for d, l in neu['wesen'].items() for e in l if str(e.get('id')).startswith(MOD))
    for k in sorted(set(za) | set(zn)):
        if zn.get(k, 0) != za.get(k, 0) and not any(v[0] == k[1] and v[1] == k[0] and za.get(k) == 1 for v in wa.values()):
            print(f'  WESEN {"weniger" if zn.get(k, 0) < za.get(k, 0) else "mehr"}: {k}: {za.get(k, 0)} -> {zn.get(k, 0)}')
    # Dateien der Welt und des Spielers
    for f, w in sorted(alt['dateien'].items()):
        m = neu['dateien'].get(f)
        if m is None:
            print('  DATEI fort:', f)
            continue
        if f.endswith('raids.dat') or f.endswith('chunk_tickets.dat'):
            continue
        fa, fn = dict(flach(w)), dict(flach(m))
        v = [k for k in fa if k not in fn and not (fa[k] in ('{}', '[]') and any(j.startswith(k) for j in fn))]
        g = [k for k in fa if k in fn and fa[k] != fn[k]]
        if v or g:
            print(f'  DATEI {f}: {len(fa)} Werte, {len(v)} fort, {len(g)} anders')
            oben = collections.Counter('/'.join(k.split('/')[:6])[:150] for k in v)
            for k, z in oben.most_common(40):
                print(f'      fort {k}: {z}   {str(next(fa[j] for j in v if j.startswith(k[:140])))[:60]}')
            for k in [k for k in g if MOD in k and 'army_roster' not in k][:60]:
                print(f'      anders {k[:150]}: {str(fa[k])[:50]} -> {str(fn[k])[:50]}')


if __name__ == '__main__':
    main()
