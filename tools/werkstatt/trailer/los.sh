#!/usr/bin/env bash
# los.sh KLEIN|GROSS NAME "SZENE -D…" – startet eine Trailer-Aufnahme in der Cloud (klein: Probe, groß: 1080p)
cd /home/claude/manu || exit 1
C=/home/claude/werk/trailer/java_cloud.neu.sh
if [ "$1" = KLEIN ]; then
  (FENSTER=${4:-854x480} BILDRATE=120 BREITE=640 GUETE=27 TEMPO=medium SEKUNDEN=3400 GEDULD=1500 nohup bash $C "$2" "$3 -Dkingdomsatwar.teile=1" "" > "/tmp/vs/$2.txt" 2>&1 &)
else
  (FENSTER=1920x1080 BILDRATE=120 BREITE=1920 GUETE=${4:-19} TEMPO=medium SEKUNDEN=4000 GEDULD=2000 nohup bash $C "$2" "$3" "" > "/tmp/vs/$2.txt" 2>&1 &)
fi
sleep 28; git reset -q; tail -1 "/tmp/vs/$2.txt" | cut -c1-90
