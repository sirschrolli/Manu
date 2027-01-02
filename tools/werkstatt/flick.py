#!/usr/bin/env python3
"""flick.py REPO-PFAD < Ersetzungen – jede Ersetzung:  <<<<\nalt\n====\nneu\n>>>>  (alt muss genau einmal vorkommen; '<<<<*' = alle).
Schreibt die neue Fassung nach /home/claude/werk/neu/reiche und setzt sie mit setze.sh ein."""
import os, re, subprocess, sys, time
rel = sys.argv[1]
s = open('/home/claude/manu/' + rel, encoding='utf-8').read()
t = sys.stdin.read()
n = 0
for m in re.finditer(r'^<<<<(\*?)\n(.*?)^====\n(.*?)^>>>>\n?', t, re.S | re.M):
    al, a, b = m.group(1), m.group(2), m.group(3)
    a, b = a[:-1] if a.endswith('\n') else a, b[:-1] if b.endswith('\n') else b
    c = s.count(a)
    if c == 0 or (c > 1 and not al):
        sys.exit(f'!! {c}x gefunden:\n{a[:400]}')
    s = s.replace(a, b)
    n += 1
if not n:
    sys.exit('keine Ersetzung erkannt')
out = '/home/claude/werk/neu/reiche/' + rel.replace('/', '__') + '.' + str(time.time_ns())
open(out, 'w', encoding='utf-8').write(s)
r = subprocess.run(['bash', '/home/claude/werk/tools/setze.sh', rel, out])
os.remove(out)
print(n, 'Ersetzungen')
sys.exit(r.returncode)
