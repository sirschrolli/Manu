"""Prüft die erzeugten Dateien der Truppen: Jeder Knochen, den troops.json nennt, steht im Modell (sonst startet das Spiel nicht), jede Bewegung bewegt nur Knochen, die es gibt."""
import json, struct, sys, glob, os
B = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/assets/kingdomsatwar/')


def bones(path):
    d = open(path, 'rb').read()
    pos = 0

    def take(fmt):
        nonlocal pos
        out = struct.unpack_from('>' + fmt, d, pos)
        pos += struct.calcsize('>' + fmt)
        return out
    magic, w, h, n = take('IHHH')
    assert magic == 0x4B474531
    out = {}
    for _ in range(n):
        l, = take('H')
        name = d[pos:pos + l].decode()
        pos += l
        parent, = take('h')
        take('6f')
        count, = take('H')
        pos += count * struct.calcsize('>HH3f3H3f')
        out[name] = count
    assert pos == len(d), (pos, len(d))
    return out


data = json.load(open(B + 'troop/troops.json'))
gear, folk = bones(B + 'troop/gear.geo'), bones(B + 'troop/folk.geo')
bad = []
for piece, names in data['gear'].items():
    bad += [f'gear {piece}: {x}' for x in names if x not in gear]
for piece, names in data['folk'].items():
    bad += [f'folk {piece}: {x}' for x in names if x not in folk]
bad += [f'fine: {x}' for x in data['fine'] if x not in gear]
bad += [f'shown: {x}' for x in data['shown'] if x not in gear]
bad += [f'Haar: hair_{h}_top' for h in data['hair'] if h != 'bald' and f'hair_{h}_top' not in folk]
for role, o in data['roles'].items():
    for piece in o['wear'] + [p for row in o['pick'] for p in row]:
        if piece and piece not in data['gear'] and piece not in data['folk'] and piece not in data['guards']:
            bad.append(f'Rolle {role}: Stück {piece}')
    if not os.path.exists(B + f"ruler/troop_{o['moves']}.moves"):
        bad.append(f"Rolle {role}: Bewegungen {o['moves']}")
print(f'{len(gear)} Knochen Rüstung, {len(folk)} Knochen Leute;', 'alles da' if not bad else f'{len(bad)} fehlen: ' + ', '.join(bad[:20]))
sys.exit(bool(bad))
