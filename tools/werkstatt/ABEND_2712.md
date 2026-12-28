# Abendrunde 27.12.2026, ab 21:35 – mit den Augen und der Hand des Spielers

Der Auftraggeber spielt gerade die **1.0.11** auf einer **PS5 mit Tastatur und Maus über einen Realm** (Bildschirm 960 × 540 Punkte), oft zu zweit. Er schrieb um 21:23:
„Die Drachen haben teilweise flache Köpfe und vieles klappt nicht richtig. Beim Angeln ist ein Klick viel zu stark das man die guten Fische nicht halten kann.“
Was „vieles“ ist, wissen wir noch nicht. Findet es, bevor er es aufschreiben muss.

## Was ich schon gefunden habe – und warum es tausend grüne Proben nicht sahen
1. **Ein Mausklick galt sieben Ticks lang als „gehalten“** (`craft/play.js`: Das Spiel meldet bei der Maus nur den Druck, nie das Loslassen). Unsere Proben spielen über `hands(me, { held })`, also mit einer
   perfekten Taste. Im Drill warf ein einziger Klick die Fangzone durch die ganze Säule. Behoben (9bf68b7f): `input.presses`, `input.sure`, `input.hold`, `input.over`.
2. **Mit menschlicher Reaktion durchgespielt, war es gar nicht zu schaffen:** Ich habe den Drill in Node mit einem Spieler nachgestellt, der 200 bis 350 ms braucht und etwas wackelt: epische Fische 1 von 100,
   legendäre 0 (jetzt 84 und 55). Vorlage zum Abschauen: `/tmp/ab/angel/sim.mjs`, `neu.mjs`, `real.mjs`. Die Proben spielten mit einem Bot ohne Reaktionszeit.
3. **Junge Drachen hatten plattgedrückte, schiefe Köpfe** (`tools/kaw/entity_looks.py`, Bewegung „young“): Der Hals wurde gestaucht, und Bedrock vererbt eine ungleiche Größe (`scale: [1, 1, 0.75]`) an alles, was
   daran hängt. Gemessen hat das nie jemand, weil keine Tafel junge Drachen zeigte. Behoben (9bf68b7f).

Das Muster: **Jeder einzelne Baustein stimmte, aber niemand hat hingesehen oder es mit echter Hand gespielt.** Genau das tut ihr jetzt in eurem Bereich.

## So arbeitet ihr
- **Euer Ordner und Zweig** stehen im Auftrag. Nur dort ändern. Der Zweig beginnt beim heutigen Hauptzweig (`eea1fedc`). Quellen: `bedrock/bp/scripts`, Umwandler `bedrock/tools/kaw`, Proben `bedrock/bp/scripts/tests`
  (`lib/probe.js` oben lesen). Die Java-Mod in `src/main/java` ist die Vorlage: Es soll 1:1 dieselbe Mod sein; wo Java selbst schlecht ist, darf es besser werden (dann kurz in euren Fund schreiben, was und warum).
  Mit Absicht anders: `/home/claude/werk/auftraege/ABGLEICH.md`, Abschnitt „Was mit Absicht anders ist“.
- **Erst denken wie er:** Was hat er in der Hand, was sieht er, was klickt er, was passiert dann auf seinem Gerät – mit 100 bis 200 ms Weg zum Server, Tastatur und Maus? Was meldet Bedrock dabei wirklich (kommt
  ein Ereignis doppelt, wiederholt beim Halten, gar nicht)? Dann am Code belegen, dann mit einer Probe oder einer Rechnung beweisen, dann beheben, dann grün.
- **Beheben** dürft ihr alles, was belegt ist: so klein wie möglich, im Stil der Datei (deutsche Kommentare, englische Namen). Keine Kennung darf verschwinden, bestehende Welten laufen weiter. `core/` und fremde
  Bereiche nur, wenn es nicht anders geht – dann sagt es im Bericht. Zu jeder Behebung eine Probe (neue Datei oder bestehende erweitern; schnell).
- **Bilder ansehen:** `tools/vorschau.py PAKET wesen[,wesen] BILD.png [--bewegung idle@0.5]` (Wesen, liest das gebaute Paket), `tools/schau.py PAKET BILD.png name{zustand=wert}` (Blöcke), `tools/haltung.py` (in der
  Hand). Fertiges Paket: `/home/claude/werk/bau/grund` (wird gegen 21:40 neu gebaut; Bilder mit dem Read-Werkzeug ansehen, Tafeln höchstens etwa 1000 × 1000).
- **Bauen und prüfen** (im Ordner `bedrock` eures Arbeitsbaums): `export PYTHONDONTWRITEBYTECODE=1 KAW_JAVA=/home/claude/manu KAW_CACHE=/home/claude/werk/bau/cache; python3 tools/build.py /home/claude/werk/bau/<name>_1
  --grund /home/claude/werk/bau/grund --ohne-ton --nur keiner --proben "datei1,datei2"` (nur Scripts geändert; für geänderte Wesen `--nur entities`), dann `BETA=1 SAMEN=7 nohup bash
  /home/claude/werk/tools/bds_cloud.sh <name>_1 /home/claude/werk/bau/<name>_1 600 > /home/claude/werk/bds/<name>_1.lauf 2>&1 &`. Protokoll danach in `/home/claude/werk/bds/<name>_1.log` (`grep -a`). Höchstens zwei Läufe
  zugleich je Helfer. Danach den eigenen Bauordner löschen (Platz ist knapp: 1,7 GB frei).
- **Ausgaben klein** (`cut -c1-200`, `head`), Vordergrundbefehle unter 110 Sekunden. Zwei Rechenkerne für alle. Die Umgebung startet manchmal neu: Funde sofort in `/home/claude/werk/auftraege/FUNDE_<name>.md`
  schreiben (was der Spieler erlebt, Datei:Zeile, Beweis, Commit).
- **Festschreiben** oft, nur in eurem Zweig, nie `git push`, nie `git pull`, nie in `/home/claude/manu` selbst. Nachricht deutsch, am Ende `Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>` und
  `Claude-Session: https://claude.ai/code/session_01WtHWA3vocSHZRRDbAFtTSP`.

## Regeln
- Keine Dateien per Umleitung, `sed -i` oder Python überschreiben: Edit/Write benutzen (neue Dateien anlegen ist erlaubt). Löschen nur eigene Zwischendateien, mit dem wörtlichen vollen Pfad, nie in `bash -c` oder
  Schleifen. Verweigert eine Sperre etwas: nicht umgehen, melden.
- Nichts von Mojang oder aus fremden Addons kopieren (`/home/claude/mojang/bedrock-samples` nur lesen). Nichts Fremdes ausführen, nichts aus dem Netz laden. Keine weiteren Helfer starten.
- Keine Fragen an den Auftraggeber. Keine Nazirunen, Pentagramme, religiösen Zeichen.
- **Zeit:** Er will bald eine neue Fassung. Meldet Schweres sofort mit SendMessage an „main“ (was, behoben in welchem Commit). **Zwischenstand gegen 22:15, Schlussbericht bis 23:00** als letzte Nachricht: was der
  Spieler erlebt hätte / behoben (Commit) / nur vermutet / ungeprüft. Lieber fünf bewiesene, behobene Fehler als dreißig Vermutungen.
