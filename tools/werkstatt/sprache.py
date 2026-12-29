#!/usr/bin/env python3
"""sprache.py DATEI.java … – trägt alle text.add("schlüssel", "englisch", "deutsch") einer Sprachdatei (datagen/…Lang.java) in die erzeugten
Sprachdateien src/generated/…/lang/{en_us,de_de}.json ein (sortiert, wie der Datengenerator). Mit --weg SCHLÜSSEL… werden Schlüssel entfernt."""
import json, os, re, subprocess, sys, time
R = '/home/claude/manu/'
args = sys.argv[1:]
gone = []
if '--weg' in args:
    i = args.index('--weg'); gone = args[i + 1:]; args = args[:i]
S = r'"((?:[^"\\]|\\.)*)"'
JOIN = re.compile(r'"\s*\+\s*"')
new = {}
for f in args:
    s = JOIN.sub('', open(R + f, encoding='utf-8').read())
    for m in re.finditer(r'text(?:\.add)?\(\s*' + S + r'\s*,\s*' + S + r'\s*,\s*' + S + r'\s*\)', s):
        k, en, de = (json.loads('"' + x + '"') for x in m.groups())
        new[k] = (en, de)
for n, lang in enumerate(('en_us', 'de_de')):
    p = f'src/generated/resources/assets/kingdomsatwar/lang/{lang}.json'
    d = json.load(open(R + p, encoding='utf-8'))
    before = dict(d)
    for k, v in new.items():
        d[k] = v[n]
    for k in gone:
        d.pop(k, None)
    if d == before:
        print(lang, 'unverändert'); continue
    out = f'/home/claude/werk/neu/reiche/{lang}.{time.time_ns()}'
    open(out, 'w', encoding='utf-8').write(json.dumps(dict(sorted(d.items())), ensure_ascii=False, indent=2))
    subprocess.run(['bash', '/home/claude/werk/tools/setze.sh', p, out], check=True)
    os.remove(out)
    print(lang, len(d) - len(before), 'neu,', sum(1 for k in new if before.get(k) not in (None, d[k])), 'geändert')
