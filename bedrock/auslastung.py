#!/usr/bin/env python3
# auslastung.py SEKUNDEN – misst alle fünf Sekunden, wie viel Rechenzeit jeder Faden des Bedrock-Servers braucht (aus /proc), und schreibt die größten.
# Der Hauptfaden rechnet die Welt: 100 % hieße, ein Tick dauert volle 50 ms – was auf einem Realm (langsamer als die Rechner hier) schon ruckelt.
# Nennt eine Probe ihre Lagen („[KAW] PHASE Name“ in ausgabe.txt), steht für jede da, wie viele Sekunden der Hauptfaden und die Chunk-Fäden gerechnet haben.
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
end, last, pid, phase, begun = time.time() + float(sys.argv[1]), None, None, None, None
def sums(seen):
    """(Hauptfaden, Chunk-Fäden, alles) in Sekunden"""
    main = sum(n for name, n in seen.values() if name.startswith("MC_SERVER")); work = sum(n for name, n in seen.values() if name == "bedrock_server")
    return main / TICK, work / TICK, sum(n for _, n in seen.values()) / TICK
def phases():
    try:
        return [l.split("[KAW] PHASE ", 1)[1].strip() for l in open("ausgabe.txt", encoding="utf-8", errors="replace") if "[KAW] PHASE " in l]
    except OSError:
        return []
beat = 0
while time.time() < end:
    now = server()
    if now != pid:
        pid, last, phase, begun = now, None, None, None
    if pid:
        try:
            seen = (time.time(), threads(pid))
            memory = next(int(l.split()[1]) // 1024 for l in open(f"/proc/{pid}/status") if l.startswith("VmRSS"))
        except (OSError, StopIteration):
            seen = None
        names = phases()
        if seen and names and names[-1] != phase:
            if begun:
                span, (m0, w0, a0), (m1, w1, a1) = seen[0] - begun[0], begun[1], sums(seen[1])
                print(f"RECHENZEIT {phase}: {span:.0f} s; Hauptfaden {m1 - m0:.1f} s ({(m1 - m0) / span * 100:.0f} %), Chunk-Fäden {w1 - w0:.1f} s ({(w1 - w0) / span * 100:.0f} %), zusammen {a1 - a0:.1f} s ({(a1 - a0) / span * 100:.0f} %), {memory} MB", flush=True)
            phase, begun = names[-1], (seen[0], sums(seen[1]))
        if seen and last and beat % 5 == 0:
            span = seen[0] - last[0]
            used = sorted(((n - last[1].get(t, (name, n))[1]) / TICK / span * 100, name) for t, (name, n) in seen[1].items())[::-1]
            print(time.strftime("AUSLASTUNG %H:%M:%S", time.gmtime()), f"{memory} MB |", " | ".join(f"{name} {share:.0f} %" for share, name in used[:6] if share >= 1), f"| zusammen {sum(s for s, _ in used):.0f} %", flush=True)
        if beat % 5 == 0:
            last = seen
    beat += 1
    time.sleep(1)
