#!/usr/bin/env python3
# spur.py – reicht das Protokoll des Servers durch und behält die Zeilen des Fahrtenschreibers („[KAW]~“, tests/lib/spur.js) nur im Gedächtnis:
# Endet der Server unordentlich, stehen die letzten 1500 am Schluss.
import collections, sys
last, tidy, out = collections.deque(maxlen=1500), False, sys.stdout.buffer
for line in sys.stdin.buffer:
    if b"[KAW]~" in line:
        last.append(line)
    elif line.strip() or not last:
        tidy = tidy or b"Quit correctly" in line
        out.write(line)
        out.flush()
if last and not tidy:
    out.write(b"---- SPUR (was zuletzt geschah)\n")
    out.writelines(last)
    out.flush()
