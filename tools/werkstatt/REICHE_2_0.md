# Version 2.0, Teil 1: Die Reiche

Angefangen am 29.12.2026, 1:50. Java zuerst, Bedrock danach. Alles, was fertig ist, kommt sofort in den Hauptzweig und wird hochgeladen.

## Sein Auftrag (wörtlich, 29.12., 1:50)
„Wir machen erstmal mit Version 2.0 weiter ich möchte das die Fürstentümer deutlich stärker sind. Zudem sollen diese auch mehr zusammenarbeiten wenn diese merken das der Spieler stärker wird. Es soll Hauptmänner geben die ihre Armeen deutlich klüger
nutzen und auch geplante Kriege führen mit einer deutlich höheren Anzahl an Truppen. Zudem soll es viele neue verschiedene Truppen geben. Die grafen etc. sollen alle deutlich besser werden eine eigene bessere Bossbar und die stärksten mobs der oberwelt
selbst stärker als manche Bosse so ca 2000 leben. Die Ai der Truppen soll stärker und klüger sein. Zudem sollen auch die Grafen etc deutlich bessere und schöner aussehende Attacken haben. Jeder Graf etc. Soll anders aussehen und deutlich hochwertiger
aussehen zudem richtige Kampf Animation haben für das führen ihrer Waffen. Auch eigene Lauf Animationen etc.“

## Seine Wahl (Karten, 29.12., gegen 2:00)
**Herrscher**
- König Harald der Graue (Königreich Eisenmark, Turm auf Purpur): **Kriegshammer und Turmschild** (schwer und langsam, der Boden bebt).
- Herzogin Morwen (Herzogtum Rabenstein, schwarzer Rabe auf Rot): **Rabensense** (weite Bögen, Raben fliegen mit).
- Fürst Kasimir (Fürstentum Dornfels, goldene Sonne): **Doppelklinge** (dreht sich wie ein Rad).
- Graf Ansgar (Grafschaft Silberau, weißer Schwan auf Grün): **Zwei Silberklingen** (elegant, viele Paraden).
- Die kleineren Herrscher unterscheiden sich in allem: **Rüstung nach Rang** (vom Kettenhemd des Barons bis zur Prunkrüstung des Königs), **eigene Waffe und Kampfart** (brutal, flink, listig, ritterlich), **Gesicht, Bart, Haare, Alter**, **Wappen auf Umhang und Schild**.
- Leben **nach Rang**: Baron 1200, Graf 1600, Fürst 2000, Herzog 2400, König 3000. (Markgraf: zwischen Graf und Fürst, 1800 – von mir ergänzt.)
- Attacken: **Echte Waffenkunst** (Wirbel, Sprungschläge, Paraden, Schlagfolgen), **Befehle an ihre Truppen** (Pfeilregen, Reitersturm, Schildwall), **Zweite Phase** (die Rüstung bricht, neue Attacken, neue Musik). **Nicht gewählt: „Kraft ihres Wappens“** (Sonnenlicht, Schwanenflügel, fallende Türme) – also keine Magie; Morwens Raben sind echte Vögel.
- Nach dem Sieg **alles vier**: er kniet vor dir (begnadigen oder absetzen), gefangen nehmen (Kerker, Lösegeld), er kehrt stärker zurück, ein Erbe übernimmt und will sich rächen.

**Truppen**
- Fuß: Pikeniere, Doppelsöldner, Hellebardiere, Berserker.
- Schützen und Helfer: Langbogenschützen (auf Befehl Brandpfeile), Armbrust mit Setzschild, Feuertopfwerfer, Feldheiler und Trommler.
- Reiter und Elite: Lanzenreiter (im Keil), berittene Bogenschützen, Leibgarde des Herrschers (je Reich eigene Rüstung), Drachenjäger (Netze und schwere Bolzen).
- Schon früher gewählt (R3): Fahnenträger, Kampfmagier, Meuchler, Kriegshunde, Wachhunde, Streitwagen.
- KI, **alles vier**: Formationen (Schildwall, Keil, Pikenwall, je nach Gegner), blocken und kontern, umzingeln, aus Kämpfen lernen (oft Bogen: sie bringen Schilde mit).

**Krieg**
- Heeresgröße: **über 150, in Wellen** (60 bis 80 zugleich, Nachschub rückt nach).
- Zusammenarbeit, **alles vier**: Bündnis gegen dich, Truppen leihen, Rat der Herrscher (belauschen oder stören), Sperre und Kopfgeld.
- Hauptmänner, **alles vier**: Späher zuerst, Heerlager vor der Stadt (überfallbar), Angriff von mehreren Seiten, kluger Rückzug mit neuem Plan.
- Auslieferung: **Die Reiche zuerst**, als Java 2.0 Vorschau, sobald dieser Teil fertig ist.

**3D-Skins** (29.12., 2:10): „Arbeite auch mit 3D skins!“ – so mit ihm verabredet: Die Herrscher werden ganz räumlich gebaut (Haare, Bart, Krone, Pelz, Kanten und Wappen stehen ab, nichts ist nur aufgemalt), und alle Truppen
bekommen echte 3D-Skins (die äußere Schicht des Skins steht Pixel für Pixel ab: Haare, Helme, Gürtel, Schulterstücke).

## Bauplan (Technik)
1. **Gestalten:** `tools/entitygen/rulers/` – ein gemeinsames Gerüst für alle Herrscher (`rig.py`: Gelenke und die Rechnung, die aus „wo ist die Waffe, wohin zeigt sie“ Arme und Beine macht), Maler (`paint.py`), je Herrscher eine Datei. Vorschau mit
   Tiefenpuffer, Boden und Schatten: `tools/entitygen/stage.py` (rechnet in C, `native/render.c`), dort auch das Einbacken der Fugenschatten.
2. **Bewegungen:** in Python als Folge von Haltungen beschrieben, je Bild fertig ausgerechnet und als kleine Datei in die Mod gelegt (Java spielt sie nur ab und mischt sie; Bedrock bekommt später dieselben Bewegungen als Animationen).
3. **Kampf:** `RealmLordEntity` (Kennung bleibt `realm_lord`) mit eigenen Attacken, zweiter Phase, Befehlen, eigener Bossleiste; Leben über 1024 rechnet `BossHealth`.
4. **Truppen:** neue Rollen, 3D-Skins (die äußere Schicht wird im Spiel aus dem Skin räumlich gebaut, in der Ferne flach), Trupps mit Formationen.
5. **Krieg:** Rat, Bündnis, Späher, Heerlager, Wellen, Rückzug.

## Grundsätze dabei
Schwer, aber nicht zu viel. Bestehende Welten laufen weiter (Kennungen `realm_lord` … bleiben). Keine Runen, Pentagramme, religiösen Zeichen; keine Wappen, die an solche erinnern. Truppen sprechen nicht. Lieber zu schön als achtmal hässlich. Waffen müssen in jeder Sicht
richtig in der Hand liegen. Keine Bosse in `c:bosses`. Herzkristalle nie sicher.

## Rückmeldung vom 29.12., 03:14 (zum Film „Herrscher_Bewegungen.mp4“)

„Okay die Bewegungen sind schon ganz gut aber die Waffen stecken teilweise in den mobs und sehen sehr klobig aus ich will eine 10/10 und das ist eine 6/10“

→ Waffen neu und fein (schlank, gerundet, scharfe Schneiden); **keine Waffe darf in irgendeinem Bild im Leib, in Armen, Beinen, Kopf oder Umhang stecken** – mit `tools/entitygen/rulers/durchdringung.py`
messen, für alle Bewegungen aller Herrscher (auch für die kleineren und die neuen Truppen). Erst das neue Waffenbild, dann den Film schicken.

29.12., 03:15: „Zudem sollen die viel mehr kampfaninationen haben sollen“ → zugesagt: rund 20 Attacken je Herrscher (vorher 9 bis 12), dazu Ausweichen, Abwehren, Getroffenwerden aus
jeder Richtung, Drohgesten, Siegerpose. Reihenfolge: neue Waffen → nichts steckt mehr im Körper → neue Animationen → Film.

## Stand (29.12., morgens)
1. **Vier große Herrscher:** fertig, vier Filme um 04:47 geschickt (noch keine Rückmeldung).
2. **Kleinere Herrscher** (vier Kampfarten, Rüstung nach Rang, Gesicht, Bart, Alter, Wappen): fertig (14a5b324). **Nach dem Sieg** (knien, begnadigen, absetzen, Kerker, Lösegeld, Rache, Erben): fertig (bc34599d, GitHub grün).
3. **Truppen:** 22 Rollen (`WarriorRole`), je eigene Rüstung und Waffe aus feinen Teilen, 464 Bewegungen mit derselben Rechnung gegen Waffen im Körper (`tools/entitygen/rulers/truppen*.py`; neu erzeugen:
   `python3 tools/generate_entities.py --only Truppen`, etwa 25 Minuten). Kampf: `entity/realm/troop/` (`TroopArts` Angriffe je Waffe, `TroopFighter` Kämpfer, `TroopWays` Schützen/Helfer/Reiter, `Engagement` Ring um den
   Gegner – höchstens zwei bis drei schlagen zugleich –, `TroopCommand` Plan des Hauptmanns: aufstellen, vorrücken, stürmen, zurück). Bild: `client/renderer/ruler/Troop*`. Vorführung: `truppen`, `truppen_kampf`, `truppen_schlacht`.
   Eigene Soldaten, Banditen, Piraten, Boten und Turnierritter: 3D-Haut aus der Nähe (`client/renderer/SkinRelief*`).
4. **Kriege:** `war/WarPlans` (Rat → Späher → Heerlager → Angriff in Kolonnen → Rückzug → zweiter Angriff), `WarCouncil`, `WarCamp`, `Threat`, `Muster` (welche Truppen ein Reich schickt), `WarLessons` (sie lernen, wie der Spieler tötet),
   `BountyHunters`. Tests: `WarPlanGameTests`, `RealmTroopGameTests`. Vorführung: `krieg`.
5. **Kriegshunde und Wachhunde** (`WarHoundEntity`), **Streitwagen** (`WarChariotEntity`: Lenker und Schütze steigen im ersten Tick auf, `Drive` fährt ohne Wegfindung nach der Höhenkarte; Modell `tools/entitygen/models/war_chariot.py`; der Lenker trägt die Bewegungen
   `reins`, sein Aussehen kommt aus `TroopLook.driver`), eigene **Klänge** (`tools/audio/truppen_sounds.py`: Trommel, vier Hornsignale, Klingen, Schilde, Wagen). Alles in Vorschau 1.
   **Ausprobieren ohne Macht:** `/kaw krieg rat|lager|angriff|weiter|stop` (`WarCommand`, nur mit Cheats). Bürger, Dorfbewohner und Reisende haben jetzt auch die 3D-Haut (`ReliefState`, `SkinReliefLayer.dress`; Vorführung `leute`).
6. **Noch offen:** danach alles für Bedrock. Nur eine Kampfart neu rechnen (Minuten statt einer halben Stunde): `truppen_export.run(TEX, RES, only=("reins",))`; `times.json` schreibt nur der volle Lauf.
