#!/usr/bin/env python3
# auslastung.py SEKUNDEN – misst alle fünf Sekunden, wie viel Rechenzeit jeder Faden des Bedrock-Servers braucht (aus /proc), und schreibt die größten.
# Der Hauptfaden rechnet die Welt: 100 % hieße, ein Tick dauert volle 50 ms – was auf einem Realm (langsamer als die Rechner hier) schon ruckelt.
import os, sys, time
TICK = os.sysconf("SC_CLK_TCK")
def threads(pid):
    out = {}
    for t in os.listdir(f"/proc/{pid}/task"):
        try:
            text = open(f"/proc/{pid}/task/{t}/stat").read()
        except OSError:
            continue
        name, rest = text[text.index("(") + 1:text.rindex(")")], text[text.rindex(")") + 2:].split()
        out[t] = (name, int(rest[11]) + int(rest[12]))
    return out
def server():
    for p in os.listdir("/proc"):
        if p.isdigit():
            try:
                if open(f"/proc/{p}/comm").read().strip() == "bedrock_server":
                    return p
            except OSError:
                pass
end, last, pid = time.time() + float(sys.argv[1]), None, None
while time.time() < end:
    now = server()
    if now != pid:
        pid, last = now, None
    if pid:
        try:
            seen = (time.time(), threads(pid))
            memory = next(int(l.split()[1]) // 1024 for l in open(f"/proc/{pid}/status") if l.startswith("VmRSS"))
        except (OSError, StopIteration):
            seen = None
        if seen and last:
            span = seen[0] - last[0]
            used = sorted(((n - last[1].get(t, (name, n))[1]) / TICK / span * 100, name) for t, (name, n) in seen[1].items())[::-1]
            print(time.strftime("AUSLASTUNG %H:%M:%S", time.gmtime()), f"{memory} MB |", " | ".join(f"{name} {share:.0f} %" for share, name in used[:6] if share >= 1), f"| zusammen {sum(s for s, _ in used):.0f} %", flush=True)
        last = seen
    time.sleep(5)
