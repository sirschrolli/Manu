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

## Die eigenen Soldaten in 3D (1.1.2027, für Vorschau 19)
Anlass: Neben den neuen Truppen sahen die eigenen Soldaten alt aus („Arbeite auch mit 3D skins!“). Sie ziehen sich jetzt aus demselben Kleiderschrank an (Blau mit goldener Krone).
- **Drittes, kleines Modell** `tools/entitygen/rulers/truppen_eigen.py` (rechnet in Sekunden: `python3 -m tools.entitygen.rulers.truppen_eigen`): Flügelspieß, Streitkolben, Hammer, Werkzeug, Pläne und die **Rangzeichen**
  (Veteran: purpurne Schärpe, Armbinde; Elite: Goldsaum, Schulterstücke, Medaille; Meister: karmesinrot, zwei Orden; Legende: elfenbeinweiß, Stern, Lorbeerkranz, Umhang). Ausgabe `troop/own.geo`, `own.json` (auch wer was trägt), `own_a/b.png`.
- `client/renderer/ruler/OwnTroopRenderer` (statt `SoldierRenderer`), `TroopLook.soldier`, `TroopTextures.army/own`; gibt man einem Soldaten eine andere Waffe, liegt genau die in seiner Faust (`client/moves/HeldItems.hold`).
- `entity/soldier/SoldierMoves`: welche Kampfart zu seiner Waffe gehört und welche Hiebe; `SoldierEntity.StrikeGoal`: Er holt sichtbar aus, getroffen wird beim Treffer der Bewegung (Takt wie zuvor 20 Ticks). Gefallene bleiben 44 Ticks liegen.
- Neue Bewegung `gruesst` (Schwertgruß oder Faust aufs Herz) für neun Kampfarten. Bewegungen neu ausgeben ohne die Bilder: `truppen_export.run(…, draw=False)`, drei Minuten, solange `~/.cache/kingdomsatwar/truppen` da ist.
- Vorschau ohne Spiel: `tools/werkstatt/filme/eigen_schau.py AUS.jpg [rang] [arten…]`; im Spiel: Szenen `eigene_reihe`, `eigene_kampf`.
- Die Köpfe im Heerfenster: `python3 -m tools.soldaten_bild` → `textures/gui/soldier/<art>_<m|f>.png` (`ArmyWidgets.face`).

## Räuber und Piraten in 3D (1.1.2027, für Vorschau 19)
Die Banditen und Piraten standen noch mit flacher Haut neben den neuen Truppen. Sie tragen jetzt, was sie zusammengestohlen haben: Erdtöne, Flicken, Kopftuch, Halstuch, Fellmütze, Ringelhemd, Pumphosen.
- **Viertes, kleines Modell** `tools/entitygen/rulers/truppen_raeuber.py` (Sekunden: `python3 -m tools.entitygen.rulers.truppen_raeuber`): Bartaxt, Entermesser, Hauer, Schlapphut, zerrissener Umhang, Beutesack, Schlüsselbund, Eisen; `PALETTES` (Farben), `ROLES` (wer was
  trägt; „+“ verbindet, was zusammengehört), `CAPTAINS` (neun Hauptleute mit festem Aussehen). Ausgabe `troop/rogue.geo`, `rogue.json`, `rogue_a/b.png`.
- **Neue Kampfart `raub`** (`truppen_moves.robber`): Hieb, Hacken, Stich, Kopfstoß, Messerwurf, Wühlen, Jubeln; dazu in `raub` und `bow` die Gefangenen (`_captive`: `ergibt`, `ergeben`, `gebunden`, `gefesselt`, `gefesselt_geht`, `sitzt`).
- `entity/soldier/Fencer` (wer angesagte Hiebe führt) und `StrikeGoal` (gemeinsam für Soldaten und Räuber): Er führt zu Ende, was er angefangen hat (ohne das hört `MeleeAttackGoal(…, false)` mitten im Ausholen auf, denn wer danebensteht, hat keinen Weg mehr);
  gegen Creeper holt er im Anlauf aus und nimmt den schnellsten Hieb, sonst springt er vor der Lunte zurück, ehe er trifft (`fix114_creeper_sword` fiel daran um).
- `client/renderer/ruler/WardrobeRenderer` (gemeinsam), `OwnTroopRenderer`, `RogueRenderer`; `TroopLook.rogue`, `TroopTextures.rogue/rags`, `RulerAnimator.Input.stance`. Die alten `BanditRenderer`, `PirateRenderer`, `BanditCaptainRenderer`, `PirateModel` sind fort.
- **Steckbrief und Kerkerbuch** zeigen Federzeichnungen derselben Gesichter: `python3 -m tools.steckbrief_bild [BOGEN.jpg]` → `textures/gui/wanted/*.png`. Der Hauptmann im Lager sieht genau so aus (`BanditCaptain.FACES` = 9; alte Banden mit Gesicht 0–2 bleiben gültig).
- Tests `rogue_wardrobe`, `rogue_strike`, `rogue_throw`, `rogue_yield`; Szenen `raeuber_reihe`, `raeuber_kampf`, `raeuber_gefangen`, `steckbrief`, `kerker`. Vorschau ohne Spiel: `tools/werkstatt/filme/raeuber_schau.py`.
- **Gemessen** (Szenen `eigene_tempo`, `feld_tempo`, Maschine ohne Grafikkarte): Server 1,7 ms je Tick ohne Heer, 2,9 ms bei 60 eigenen Soldaten, 11,9 ms bei 60 gegen 60, Feldschlacht 5,7 ms (Aufmarsch) und 8,2 ms (Getümmel), danach 4,3 ms (Grenze 50 ms).

## Bedrock: das Gegenstück (seit 29.12., vormittags; wird Bedrock-Addon 1.0.16)

**Fertig – das Aussehen** (`bedrock/tools/kaw/reichsleute.py`, `reichskleider.py`, `reiche.py`, Schritt 58): acht Gestalten der Herrscher, 22 Rollen, der Gesandte: Modelle, Farben, alle Bewegungen, Überblendung, Leuchtspuren der Klingen. Nur das Ressourcenpaket und
`scripts/data/reiche.js`. Ansehen: `(bash /tmp/vs/reich_bauen.sh &)` baut nur diesen Schritt nach `/home/claude/werk/bau/reich`, dann `wesen_schau.py` (Gerätenachbau).
**Vorsicht:** Bis alle Proben grün sind, taugt ein voller Bau aus dem Hauptzweig nicht als Auslieferung. Muss 1.0.15 vorher noch ausgebessert werden: aus Commit `f85cc7c5` bauen.

**Eigenschaften, die das Ressourcenpaket liest** (alle `kingdomsatwar:…`): Herrscher `realm_lord`: `gestalt` 0–7, `zug` 0–140 (Nummer der Bewegung, 71–140 dieselben in der zweiten Reihe – abwechselnd setzen, dann beginnt auch dieselbe Bewegung neu; 0 = keine), `bruch` 0/1
(zweite Phase), `gang` 0–3, `neck` −75–75, dazu bei den kleineren `gesicht`, `haar`, `bart`, `helm`, `rang`, `satz`, `wappen`. Truppen und Gesandter: `zug`, `gang`, `neck`, `wut` (Kampfhaltung), `wappen`, `tracht`, `kopf`, `leute` (die drei stehen je Person in
`ROLES[rolle].looks[0–95]`), `geladen`, `gestellt`, `leise`, `trab`, `lenkt`.

**Der Kampf** wird nicht abgeschrieben, sondern übersetzt: `bedrock/tools/kaw/javaleben.py` (Unterklasse von `javajs.py`) macht aus den Java-Klassen JavaScript, `reichskampf.py` (Schritt 59) sagt, welche, und führt die Tabelle `API`: was es von Minecraft in
`bp/scripts/war/reich/` von Hand gibt (`Vec3`, `LivingEntity`, `ServerLevel` … mit denselben Namen) und was es liefert. Was fehlt, ist ein Baufehler. Mit `survey=True` bricht nichts ab, `wrong` nennt alle Lücken.
- **B1 Herrscher:** Wesen `realm_lord` mit den neuen Eigenschaften, `RealmLordEntity` und seine Künste übersetzt, Leiste mit Fassung, Thron, Befehle, Raben, Sense, Knien, Urteil, Kette, Kerker, Erben, Rache.
- **B2 Truppen:** neue Wesen für alle Rollen, Beute, `TroopFighter/Ways/Command/Arts/Act`, `Engagement`, Kriegshund, Streitwagen, Setzschild, Feuertopf.
- **B3 Kriege:** `WarPlans`, `WarCamp`, `WarCouncil`, `Threat`, `Muster`, `WarLessons`, `BountyHunters`.
Danach voller Bau, `check.py`, Proben in der Cloud, Umzug von 1.0.15, Auslieferung.

**Stand 29.12., 14 Uhr:** B1 bis B3 sind geschrieben und kämpfen auf dem Server in der Cloud (30 Mann kosten 2 ms je Tick).
- **Tiere:** `reichstiere.py` tastet die Java-Modelle ab (`modellspiel.py`: übersetzt eine Klasse aus `client/model/creature/` nach JavaScript und lässt `setupAnim` in Node laufen), Verhalten in `war/reich/beast.js`, `hound.js`, `chariot.js`.
- **Kriege:** `war/plans/` (`wars.js` Ablauf, höchstens `FIELD` = 48 Mann zugleich; `camp.js` Lager, holt sich sein Land selbst; `council.js`, `bounty.js`, `common.js` mit dem Buch `kaw:wars`), `realm/muster.js`, `realm/lessons.js`, `realm/threat.js`.
  Ausprobieren: Spielleiter-Buch, Seite „Geplanter Krieg der Reiche“.
- **3D-Haut für alle Leute:** `relief.py` (Schritt 85, nur im vollen Bau: braucht die Wesen, wie ihre eigenen Schritte sie hinterlassen). Zum Ansehen genügt ein Teilbau mit
  `--nur entities,gangart,heads,mitgift,schimmer,gesten,badges,war,tourney,bounty,relief,sichtkasten` über einem fertigen Paket.
- **Probewelt ohne Server:** `tools/werkstatt/spiel.mjs PAKET PROBE.mjs` (Blöcke, Truhen, Tageszeit, Bücher; prüft Blockzustände). **Schneller Teilbau:** `KAW_SCHNELL=1` lässt die 160 Köpfe der Bossleisten weg – nie für eine Auslieferung.
- **Gelernt:** Eine Buchseite fasst 256 Zeichen, bei einer Nachricht zählen ihre Bausteine mit (`written()` in `events/words.js` schreibt sie aus). `minecraft:pushable` gibt es im neuen Format nicht mehr (nur `pushable_by_entity` und `pushable_by_block`).
  Schleifen mit `anim_time_update` genau auf die Länge der Bewegung springen an den Anfang zurück. Eine Siedlung ohne Banner vergeht, sobald ihr Land geladen ist (Proben!).
- **Proben:** `truppen`, `herrscher`, `herrscher_urteil`, `kriegsplan`; Update-Probe mit Kriegern von vor 2.0 (`strecke/nachlass/hinterlassen.js`, Schritt „krieger“).

**Stand 29.12., 16 Uhr – 1.0.16 ist gebaut** (`ausliefern.sh 1.0.16 bau`), die letzten Gesamtläufe laufen. Seit 14 Uhr behoben:
- **Rat der Herrscher:** Die Gäste standen in kleinen Burgen in der Wand (Java und Bedrock) und in Bedrock zwei Blöcke zu weit vorn. `WarCouncil.place` probiert mehrere Abstände und verlangt Hallenboden und freien Raum.
- **Nach einem Absturz** verdoppelte sich die Burgbesatzung: Wer von der Fassung vor 2.0 kommt, wird durch ein neues Wesen ersetzt, und das wusste nichts von seinem Platz (`stepsIn` in `world/places.js`).
- **Belagerungsgeräte finden um Hindernisse herum:** `war/siege/route.js` und `siege/SiegeRoute.java` (A* auf dem Gelände, drei Blöcke breit). Vorher tastete sich der Rammbock in Bedrock mit Fühlern vor und blieb manchmal neben dem Tor in einer Ecke hängen; in Java fuhr er
  stur geradeaus. Dazu hielt der Widderkopf jede Stufe am Hang für ein Tor. Proben: „Belagerung: Der Rammbock findet herum“, `siege_ram_route`.
- **Der Lenker des Streitwagens** hielt in Bedrock Schwert und Schild statt der Zügel (`lenkt` in `reiche.py`, `roles` und `drives`).
- **Speicher der Skripte mit den Reichen** (`speicher_rest,speicher,waechst,dauerlauf`): belegt anfangs 60 MB (1.0.14: 52), nach 17 Minuten 78 MB (76), gewarnt wird ab 100, geschlossen bei 250. In den Gesamtläufen warnt er gelegentlich, weil dort die Proben selbst noch mitzählen.

**Stand 29.12., abends – letzte Prüfungen von 1.0.16.** Gesamtläufe vG (Samen 7), vH (Samen 4711) und vI (Samen 7, dritter Bau): 901 Proben, 14.948 Prüfungen gut, kein einziger Scriptfehler. Jedes Rot nachgesehen; fünf davon waren echt und sind behoben:
- **Amboss und Schneidebrett** (`core/lag.js` `astrayBy`, `craft/smith.js`, `craft/games.js`): Nach drei Läufen setzt der Server den Zeiger am Rand neu an. Kam ein Schlag gleich danach an, galt er als daneben, obwohl er auf dem Bild des Spielers saß (bei fünf Ticks Weg
  jeder fünfte beim dritten Durchgang), und die Schätzung des Wegs geriet ins Rutschen. Probe `verzug_geduldig`, Gegenprobe mit den alten Dateien rot.
- **Feuertopf, Flammenwand und Blitz** (`war/reich/trooper.js` `spot$`, `props.js` `mayStrike`): Ob ein Spieler auf seinem Bild noch in Reichweite war, wurde vom Werfer aus gemessen, mit dem Arm eines Hiebs. Dazu verging der Topf beim Einschlag von selbst (`remove_on_hit`) und war
  vergessen, ehe das Spiel den Treffer meldete. Probe „Truppen: Feuertopf“.
- **Geschosse der Bosse** (`boss/core/shots.js`) zerplatzten immer dort, wo sie einen Tick vorher waren. **Merksatz:** Was `remove_on_hit` trägt, ist schon fort, wenn die Runden der Scripts laufen; der Treffer kommt erst danach. Wer solche Wesen in einer Liste führt, wartet zwei, drei Ticks.
- **Käfige** (`mobs/cages.js`): Jede hundertste Spinne bringt ein Skelett auf dem Rücken mit; daraus lernte ein Käfig, dass in ihm Skelette sitzen.
- **Risse** (`worlds/gates.js`): Wer gleich nach der Ankunft in den nächsten trat, kam manchmal nicht hindurch.
**Merksatz für Proben:** `build.py --proben` nennt DATEIEN (`truppen,verzug`), nicht die Namen der Proben; stimmt keiner, läuft der Server die ganze Zeit leer.
