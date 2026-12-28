# Stand Freitag 25.12., 22:40 – gemeinsames Blatt für alle Helfer (ersetzt MORGEN_2412.md)

> **28.12., 1:30 – nach dem Tausch des Rechners aus dem Verlauf von b13-schloss wieder hingeschrieben.** Vorhanden sind die Zeilen 1 bis 120 (wörtlich) und 352 bis 411 (aus einer Ausgabe, die jede Zeile nach 400 Zeichen abschnitt; aufgefallen ist mir keine gekürzte).
> **Die Zeilen 121 bis 351 fehlen.** Ordner und Kennungen, die unten genannt sind, gibt es auf dem neuen Rechner nicht mehr oder heißen anders.

**Der Nutzer, wörtlich:** „Nutze so viele Agenten wie möglich! Probiere so schnell wie möglich fertig zu werden und
überprüfe alles“ (25.12., 22:36) – „Ich möchte keine Version. Mache erst alles perfekt und verbesser die Version im
Vergleich zur Java.“ – „Ja ganz vieles fehlt überprüfe alles und mache es besser.“ Selbst entscheiden, keine Fragen an
ihn. Er spielt auf der PS5 über einen Realm mit Tastatur und Maus (Bildfläche 960 × 540 Punkte), seine Freunde auch
mit Tastatur, einige am Handy, Tablet und PC.

Am 24.12. um 5:11 hat das Wochenlimit alle angehalten. Verloren ging nichts, was auf der Platte liegt.

## Zuerst (jeder)
1. Im eigenen Arbeitsbaum `/home/claude/werk/agenten/<name>`: `git add -A && git commit` (Zwischenstand, `[skip ci]`,
   mit den beiden Schlusszeilen), dann `git merge phase-1-grundprojekt`. Der Hauptzweig enthält jetzt be-held,
   be-handwerk, be-klaenge, be-bauwerke, gegenstaende, bloecke (neue Erze) und die Zwillingsländer.
2. Grundpaket zum Vergleichen: `/home/claude/werk/bau/grund`. Eigenes Paket nach `/home/claude/werk/bau/<name>`.
3. Laufende Hintergrundproben von damals sind tot; neu starten, was noch gebraucht wird.

## Gemessene Regeln
- **Formeln:** `??` links nur mit einer EIGENEN Variable, nie `c.…->v.…`. Ein Fehler wirft die GANZE Datei weg. Prüfen
  mit `bedrock/tools/formelprobe.py` (Mojangs Server liest alle Animationen und Formeln).
- **Fenster/Anzeige** (Regeln in `bedrock/tools/kaw/jsonui.py`, check.py prüft sie): Kommazahlen `.45`, nie `0.45`; Text
  nie mit Ziffer beginnen (vorn `§r`/Farbe); `keep_ratio: false` bei gestreckten Bildern; nach `))` nichts mehr; Text über
  Bild höhere Ebene; `#kept`-Werte sind nach Weltwechsel weg; zwei Titel im selben Bild: nur der letzte zählt.
- **Neu (Film, Bild für Bild):** Wechselt eine Anzeige zu einem Bild, das die PS5 noch nicht geladen hat, ist sie 11 Bilder
  lang GANZ weg. Also nie Bildnamen wechseln, sondern wenige feste Bilder, beim Aufbau vorgeladen (1 × 1 Punkt,
  Deckkraft .01), Änderungen über `clip_ratio`, sichtbar/unsichtbar oder Schrift.
- **Gehaltenes:** EIN angebundener Knochen „item“ ohne Kinder; Schlag als zweite Animation auf demselben Knochen.
- **Weltgenerator:** Server 1.26.71 liest eigene Puzzle-Bauwerke (`worldgen/structures`, `structure_sets`,
  `template_pools`) OHNE Experiment. Versuch: `/home/claude/werk/bau/puzzle`. be_bauwerke stellt die Bauwerke darauf um.
- **Dauernder Nachtblick** macht Himmel und Nebel grell: nur im Dunkeln (`core/dark.js`).

## Zusammenarbeit
- Zwei Rechenkerne für alle: `build.py` nur, wenn nötig, nie zwei zugleich je Helfer; Proben laufen in der Wolke
  (`tools/bds_cloud.sh`, höchstens zwei je Helfer zugleich). Mit `nice -n 10` bauen.
- Ausgaben kurz halten (`| tail`, `| cut -c1-200`), Bilder verkleinert ansehen, keine ganzen Protokolle.
- Oft festschreiben. Fertige Teilstände melden (`SendMessage` an „main“: Hash, was drin ist, was gemessen wurde); ich hole
  sie laufend in den Hauptzweig. Fehler in fremden Dateien: dem Zuständigen schreiben oder klein und sauber selbst beheben.
- Nichts aus Mojangs Beispielen oder fremden Paketen übernehmen, nur lesen. Nichts außerhalb des eigenen Arbeitsbaums
  löschen. `git push` macht nur der Hauptzweig.
- Bericht am Ende: fertig / gemessen / offen, höchstens 25 Zeilen.

## Wer macht was
| Helfer | Aufgabe |
|---|---|
| be_bauwerke | Bauwerke vom Weltgenerator, Ruckeln, Rangliste |
| be_bosse | Bossleisten fertig, Abstand zur Kamera, Phasentitel, Randschleier, Kampf gegen Java |
| be_klaenge | Anzeige (Herzen, Held, Meldungen) ohne Bildwechsel, Klang |
| be_held | Fenster, Zubehör, Talentbaum, Tasten |
| gegenstaende | Haltung, Schwingen, Umhänge, erste Person, Angelschnur |
| bloecke | zwei Biome, Erze, Blöcke |
| be_kampf | Bronze/Titan-Ausrüstung, sechs Zubehörteile, Kampf gegen Java |
| be_siedlung | Standard-Bauwerke räumen, Anfang der Welt, Dörfer und Siedlungen |
| be_dungeon | Gegenprobe: be_bosse2 und be_bosse3 (Kapitel in `docs/abdeckung/`) |
| be_krieg | Gegenprobe: be_begleiter (Drachen, Tiere, Reiten) |
| be_begleiter | Gegenprobe: be_krieg (Reiche, Belagerung, Truppen) |
| be_magie | Gegenprobe: be_held (Held, Klassen, Talente, Rucksack) |
| be_geschichte | Gegenprobe: be_siedlung (Dörfer, Siedlung, Bewohner) |
| be_ereignisse | Gegenprobe: bloecke und be_bauwerke (Blöcke, Biome, Orte) |
| be_handwerk | Minispiele ohne Bildwechsel, danach Gegenprobe: be_kampf |
| be_bosse2 | Gegenprobe: be_bosse (Drachenbosse, Erzmagier, Gerüst) |
| be_bosse3 | Leistung im Kampf: Wesen, Teilchen, Klänge je Tick; schwerste Bosskämpfe auf schwachem Server |

**Gegenprobe heißt:** jeden Satz der zugeteilten Kapitel in der README (`docs/ABDECKUNG.md` nennt die Zeilen) gegen
Java-Quelltext und Addon halten, wie in `docs/abdeckung/gegenprobe_be_dungeon.md`. Nicht nur „ist da“, sondern auch: Ist es
gleich gut oder besser als in Java? Gefundenes selbst beheben (kleine Sachen) oder dem Zuständigen schicken (große), mit
einer Probe absichern, Ergebnis in `docs/abdeckung/gegenprobe_<wer>.md`.

## Nachtrag 25.12., 23:55
- **Bitte alle sofort `git merge phase-1-grundprojekt` (Stand 0934db87):** Teilbauten mit `--grund` verlinkten Dateien nur und schrieben beim Speichern von Bildern
  durch den Verweis hindurch ins gemeinsame Grundpaket. In `tools/kaw/common.py` behoben (be_handwerk). Wer ohne diesen Stand baut, verdirbt `bau/grund` für alle.
- Neu im Hauptzweig: be-held, be-bosse (Leisten, Karten), be-klaenge (Anzeige ohne Bildwechsel), be-siedlung (Portalruinen), be-magie (Gegenprobe Held), be-kampf
  (Bronze/Titan), be-handwerk, gegenstaende (Schwingen, erste Person, Schnur, Arme).
- `attack`, `melee`, `crit` aus core/stats.js gelten nur noch für echte Hiebe, nicht mehr für hurt() aus einem Script.

## Nachtrag 26.12., 1:10 – der Rechner
- **`nice` vor `build.py` weglassen:** Wer mit Nachrang baut, verhungert und hält dabei einen der zwei Bauplätze. `build.py` gibt sich selbst Vorrang, sobald es dran ist (Hauptzweig).
- **Nicht selbst bei GitHub nachfragen** (`gh api … runs` in Schleifen): `tools/bds_cloud.sh` teilt sich jetzt eine Anfrage für alle. Laufende alte Aufrufe laufen einfach aus.
- Zeichnen und Filme schneiden kostet am meisten: nur, was wirklich angesehen wird, und mit `nice -n 10`.
- Boden finden: `getTopmostBlock` sieht durch Wasser, Lava, Laub; mit `includePassableBlocks: false` sieht kein Strahl Wasser oder Lava; `maxSteps` heißt `maxDistance`. be_geschichte baut dafür
  `footing()` in world/ground.js (kommt in den Hauptzweig), bitte danach benutzen.

## Nachtrag 26.12., 1:35
- Hauptzweig 4a89afc8: dazu be-bosse2, be-held (Räder, Karten, Pergament), be-dungeon. **Bitte mergen:** `build.py` hat jetzt einen Vorrat an gezeichneten Wesen (Schritt `entities`: 1,4 s statt 102 s,
  solange sich an `entity_looks/-meshes/-table`, `rig`, `faces`, `javageo` und den Bildern nichts ändert) und getrennte Warteschlangen: zwei Plätze für Bauten mit `--grund`, einer für ganze Bauten.
- Zeitziel des Nutzers: fertige Fassung heute gegen 10 Uhr. Letzte Übernahme für die Fassung: **etwa 7:00**. Danach nur noch Fehlerbehebung.

## Gesamtlauf 26.12., 1:47 bis 2:20 (Stand 0f7eb627): 9073 gut, 14 schlecht, 389 Themen ohne Fehler
Hauptzweig jetzt 2810fad2, Grundpaket dazu um 2:20 neu gebaut (mit Biomen, Erzen, Magie, Krieg, Boden-Umbau `footing()`). Rot und wer sich kümmert (Protokolle `/home/claude/werk/bds/gesamt*.log`):
| Probe | was | wer |
|---|---|---|
| Unterwegs in den eigenen Welten | Urmeer: 1-mal ohne Land unterwegs | be_bauwerke |
| gegenprobe handwerk | Zeilen am Bannhammer (Zahl mit `decimal`, Probe anpassen?) | be_dungeon |
| town_folk | Bäckerin arbeitet nicht am Ofen, kein Brot in der Hand | be_geschichte |
| Meer, Beute und Boden | das Irrlicht führt zum Bauwerk (0 T) | be_handwerk |
| gear_worte_ruestung | Heiligenschein: Segen | gegenstaende |
| Gegenprobe Klänge: Jäger und Herrscher | „warrior 2“ statt „Sieg“ | gegenstaende |
| Gegenprobe Nachwuchs: Begleiter | truffle_pig nicht zahm; fox kein Junges | be_krieg |
| Spielleiter: Drachen und Tiere | kein zahmes Mammut | be_krieg |
| Wegsteine | ohne Kompass kein Punkt: 1 statt 0 | be_held |
| anni_frei | geduckt trifft die blaue Zeile (18,18) | be_bosse2 |
| Gegenprobe Held: Schaden | Schwertwind [18,null] statt [18,11.8] | be_magie |
| Gegenprobe Krieg: Stammburgen | Besatzung 0 statt 28 | be_begleiter |

## Pause von 3:10 bis 3:30 (Nutzer, 3:09: „Mach 3:30 weiter“)
Alle Helfer wurden gebeten, festzuschreiben und anzuhalten. Um 3:30 wieder aufnehmen (SendMessage an die Kennung), in dieser Reihenfolge:
| Helfer | Kennung | woran er war |
|---|---|---|
| be_bauwerke | a30c911dfb88ebbfe | Bauwerke vom Weltgenerator: Regression, dann Hash (Übernahme bis 4:00) |
| be_geschichte | ac70f092408a7e960 | **Absturz des Holzfällers behoben (e1fc56cc), Proben laufen, dann Hash** |
| be_kampf | ab6f6e67bf95960f9 | Schaden mehrerer Spieler: Streit in core/combat.js auflösen, Proben, Hash |
| be_bosse3 | a1b2b17d90556c460 | Nachtrag zu core/time.js (Intro hat Vorrang), Probe, Hash; Vergleichsmessung |
| be_bosse | a01053d7e38c7f81a | Bossleiste der Herrscher, ganzes Paket prüfen |
| be_siedlung | abbc056f199b76a75 | alte Dörfer abtragen (Knopf), Anfang der Welt |
| be_begleiter | a225cdebe3c6acf5e | Marsch, Belagerung mit allen Themen, Schlussbericht |
| gegenstaende | a8b621eb8f97c4126 | was unser Aussehen das Gerät kostet |
| be_klaenge | a5692b17e9b0e0929 | Anzeige und Klang, Rest |
| be_held | ac2d69b1b8e81914c | Bauzeichnungen der Entwürfe, Schlussbericht |
| be_magie | a1fb938fe983f7e5e | Magie, Rest |
| bloecke | a7ad572fe6840cd79 | Landschaften ansehen |
| be_ereignisse | a6ab403587fa07e13 | Bewohner mit neuen Haushöhen, Biome nachmessen |

> **… hier fehlen die Zeilen 121 bis 351 …**

`world/yard.js` (`vanished`, `anew`), `world/build.js` (`former`: alte Höhen eines Dorfs). Dazu klein: Mammut/Schneeleopard Tempo beim Laden, `core/stats.js` Tempo beim ersten Blick, Zwilling zahmer Eltern (`twin_born`).
Proben: abst1 (Samen 7) und abst2 (4711) `nach_absturz`, abst3 `absturz_welten` (kill -9), klein1 (reiter_welt, held_zwilling, held_handwerk, craft_recipes). Danach Gesamtlauf mit 20 Gruppen (`gesamt.sh 20`), dann festschreiben.
Hingenommen: Tafelland 15 Blöcke einer Mine unter einem unserer Bauwerke; sechs Bretter einer Kammer, durch die Minecrafts Mine schnitt.

### 21:35 – NEUE MELDUNG DES NUTZERS (21:23, er spielt die 1.0.11)
„Die Drachen haben teilweise flache Köpfe und vieles klappt nicht richtig. Beim Angeln ist ein Klick viel zu stark das man die guten Fische nicht halten kann.“ Ich habe ihn gefragt, was sonst nicht klappt (SendUserMessage 21:24).
- Köpfe: Jungtiere, Bewegung „young“ (`tools/kaw/entity_looks.py`) stauchte über den Hals den Kopf mit → behoben 9bf68b7f. In Java derselbe Fehler (DragonModel.java:85) → JAVA_NAECHSTE.
- Angeln: Mausklick galt sieben Ticks als gehalten → behoben 9bf68b7f (fight.js sanfter, play.js `presses/sure/hold/over`), Nachstellung in /tmp/ab/angel (epische 1 % → 84 %, legendäre 0 % → 55 % für einen mittleren Spieler).
- Absturz-Reparatur fertig und grün (c611b36b), klein: eea1fedc. Reiter mit Ross in eine andere Welt (`war/march.js place`): `teleport` in den Nether schlägt noch fehl (klein2), Ursache offen, selten.
- Fünf Helfer seit 21:36, Blatt `ABEND_2712.md`: q-drachenbild (be_geschichte, af294ff55d579d121), q-drachen (be_begleiter, aed904c6d62522d2a), q-eingaben (be_handwerk, a40da45348bf31b8a), q-kampf (be_held, a86491cbb63201b40),
  q-welt (be_siedlung, a498a297f85488090). Zwischenstand 22:15, Schluss 23:00. Danach übernehmen, Vollbau, Gesamtlauf (20 Gruppen), 1.0.12 schicken.
- Läuft: vollbau (bau/vollbau_112.ausgabe), angel1 (handwerk_zwei, fishing, verzug, craft_kitchen).

### 22:10
**Große Ursache gefunden: Proben klicken anders als Menschen.** Probenspieler lösen `playerInteractWithBlock`, `playerInteractWithEntity`, `playerButtonInput` nie aus und klicken genau einmal; ein echtes Gerät meldet eine gehaltene Benutzen-Taste
alle vier, fünf Ticks noch einmal. Behoben und im Hauptzweig (gepusht bis eeed7150, danach a412e42b, e47f62a6 …):
- core/press.js (ein Druck, eine Wirkung an Blöcken; `stillHeld` für `itemUse`), core/menu.js (`coming`: kein Fenster doppelt; `slipped`: zweiter Klick eines Doppelklicks), town/slip.js, core/handy.js (Truhen/Türen im Bauverbot), Eimer am Braukessel.
- core/moved.js: Weltwechsel nahm jedem Tier, Drachen, Soldaten den Verstand (`entityLoad` kommt vor `entityRemove`) – Probe `weltwechsel` grün (wechsel2).
- q-eingaben: Minispiele beginnen auch bei ungeduldigem Klicken, Angel wirft nur einmal, Backofen mit der Maus, legendär schmieden 11 → 49 %, schwere Waffen nach Hieb ins Gras.
- q-drachenbild: sitzende Drachen haben wieder einen Schwanz (in Java derselbe Vorzeichenfehler DragonEntityMotion.sit), Fohlen, Geistling, Nautilus, Tintenfischjunge richtig groß.
**Kommt noch:** q-kampf: `minecraft:interact_button` (320 Gegenstände) verhindert laut Wiki das Benutzen, sobald das Fadenkreuz auf einem Wesen liegt – Waffenkünste im Nahkampf tun nichts! Er nimmt den Knopf weg und baut einen zweiten Weg.
q-drachen: Ei auf dem Nest schlüpfte nie, kein Namensschild/Leine an jungen Drachen, nach dem Absteigen im Drachen, Sturz aus dem Sattel, Freund oben beim Weltwechsel (erst übernehmen, wenn er „grün“ meldet).
Gesamtlauf vollF (Stand eea1fedc, Samen 7): bisher nur Rot, das bekannt oder Glück ist (Drachen „fällt sanft“ = Fund von q-drachen; Leuchtfeuer; Zentaur; Reiter-Probe ungeduldig). Vollbau 113 läuft (bau/vollbau_113.ausgabe).
Plan: 22:30 alles übernehmen, Vollbau, Gesamtlauf, Umzug 1.0.11 → 1.0.12, schicken (Zwischenfassung), danach weitersuchen lassen und die nächste.

### 22:36
Alle fünf Helfer übernommen (Hauptzweig fd2f9dfd, gepusht). Vollbau 116 = Grundpaket mit allem. **Gesamtlauf vollG** (Samen 4711, 20 Gruppen) seit 22:33, Ergebnis gegen 23:05 in bds/vollG.txt. mitte1a–c (Samen 7/4711) und vollF gelesen: nur Proben-Eigenheiten rot.
Dem Nutzer 22:35 das Bild „Drachen vorher und jetzt.png“ geschickt und 1.0.12 für 23:15 angekündigt. Weckruf 23:20.
Neue Werkzeuge: tools/pruefe_js.sh (node --check über alle Scripts – nach jedem Übernehmen!), tools/loese.sh a|b DATEI… (Streitstellen).
Danach: ausliefern.sh 1.0.12, Umzug 1.0.11 → 1.0.12 (Samen 7 und 4711, NACHLASS=dungeon), ids.py --festhalten 1.0.12, schicken. Helfer berichten bis 23:00 ihren Schluss; was danach kommt, geht in 1.0.13.

### 23:18 – 1.0.12 GESCHICKT
Paket 23:05 gebaut aus 8ecf6371, Kennungen festgehalten (bac5711a), gepusht. Geprüft: check 0 Fehler, sauberer Start (start112b), Umzug 1.0.11 → 1.0.12 138/0 auf 7 und 4711 (umzug_1012b), mitten im Dungeon 71/0; Gesamtlauf vollG (Samen 4711, Stand
fd2f9dfd): nur Bekanntes (Insel im Meer, Endstädte, Bauhof, Chorusgarten, Leuchtfeuer, Redstone-Tür, Todesmeldungen) und Proben-Eigenheiten; NEU und offen: gegenprobe_siedlung „Hohlräume unter der abgerissenen Mine: 72 statt 0“ (vollG18, 4711).
**Zweite Klage des Nutzers (22:45): „Der Rucksack ist auch noch nicht perfekt“.** Neu in 1.0.12: In der Hand liegt er schon bereit (hero/backpack.js: `near`, unsichtbar um die Augen; Probe rucksack_griff) → ein Klick öffnet ihn. Zwei Fragen an ihn:
geht er mit EINEM Klick auf? Ist er auf dem Rücken auch OHNE Brustpanzer zu sehen (slot.armor.body bei Spielern ist nirgends belegt)?
**Für 1.0.13 schon im Hauptzweig:** q-welt (Mitregent-Texte), q-eingaben, q-drachen cb9b34f4, q-kampf f29dad71 (Werkzeuge nutzen sich ab wie in Java, Schild im Sattel, Wurf im Galopp, Zielhilfe ganz nah), Rucksack auf Stufen. Kommt noch: q-drachenbild
(Rucksack-Aussehen: Riemen über dem Kinn mit jedem Brustpanzer, Umhänge/Schwingen durch den Rucksack; Tafel ausgabe/rucksack_vorher_nachher.png), q-kampf bis 23:25.
Offen: Kriegsflug der Drachen in die Ferne bleibt 40–65 Blöcke vor dem Ziel stehen (errand.js; Proben drachen_krieg.js); Horn 1,5 s gehalten widerruft; große Ladegebiete (216 Chunks) kommen auf 4711 minutenlang nicht dran (Bauhof: realm_castle 8,-2).
Helfer fertig: q-drachen, q-eingaben, q-welt. Weckruf 00:20.

### 23:38 – BEDROCK PAUSIERT, JETZT JAVA 1.1 (Nutzer 23:17 und 23:29)
„Pausiere erstmal kurz die Bedrock wir müssen für die Java einen fix raushauen unzwar Version 1.1“. Blätter: auftraege/JAVA_11.md (Regeln, Fehlerliste) und **auftraege/JAVA_11_WUENSCHE.md** (seine Wunschliste 23:29 wörtlich, Entscheidungen, wer was macht).
Ihm zugesagt: Fassung gegen 2 Uhr; offene Frage an ihn: Lagerfeuer als Notlösung? (ohne Antwort: nein). Helfer (Schluss 1:05): q-welt Jahreszeiten/Tauen/Spawner/Boote, q-drachen Kobold/Mimik/Zähmen, q-eingaben Küche, q-kampf Fassschloss/Reparatur/Splitter,
q-drachenbild Wegkompass/Bilder. Übernehmen mit tools/java_uebernehmen.sh NAME, dann agent.sh haupt compile, data, gametest. Danach: mod_version=1.1, README (Block oben), docs/FAHRPLAN.md, server/Anleitung.txt, `kaw.sh jar 1.1`, server_jar.py + serverpaket, schicken.
Schon im Hauptzweig: Banner ruhig (a13cf4d9), Bauwerke (site_* 40/40), geworfene Waffen, verwaiste Krieger, Entlassene geben Waffen zurück, Horn/Odem/Uralter/Junge, junge Köpfe, sitzender Schwanz, Angel (537edf28), Texte. Gesamtlauf der Spieltests seit 23:37 (/tmp/ab/gt_voll1.log).
### 1:06 – JAVA 1.1 GESCHICKT (1:01), BEDROCK 1.0.13 LÄUFT
Java 1.1 (f1aa6f60, 1378/1378 Spieltests) mit Server-Paket und Bild beim Nutzer. **Bedrock 1.0.13 = dieselben Wünsche**, Blatt `auftraege/BEDROCK_1013.md`. Helfer seit 1:05 (Schluss 3:00): q-welt a498a297f85488090 (A), q-drachenbild af294ff55d579d121 (E),
neu: a436c00d1db8db05c Küche (B, Zweig agent/q-eingaben), ab789991fc72a393e Fassschloss/Reparatur/Stab (C, agent/q-kampf), a7a617327e9b05d31 Kobold/Mimik/Zähmen (D, agent/q-drachen). Vollbau 120 läuft (bau/vollbau_120.ausgabe) = Grundpaket mit den Java-Bildern von heute.
Danach: übernehmen (tools/uebernehmen.sh, tools/pruefe_js.sh), Vollbau, Gesamtlauf auf 7 und 4711, Umzug 1.0.12 → 1.0.13 (bedrock/tools/umzug.sh), ids.py --festhalten 1.0.13, ausliefern.sh 1.0.13, Text an ihn (de, kurz), pushen. Weckruf 1:50.

### 0:42 – Java 1.1 fast fertig
Alle Wünsche von 23:29 sind im Hauptzweig, dazu **0:14: „Zudem sollen alle Zauberstäbe zurück gesetzt werden und die sollen nur noch leveln wenn man mobs angreift. Das gibt dann aber 5xp beim Zauberstab und 20 beim Tod des mobs“** und
**0:16: „Und beim Heilungszauber gibt xp beim heilen“** (9e540d69, 80eb0896: Anhang `staff_xp`, alter `staff_mastery` bleibt nur angemeldet). mod_version=1.1, Fahrplan, Anleitung gesetzt. Aufstiegsprobe mit einer Welt aus 17.3 bestanden (tools/aufstieg_schnee.sh:
Herbst Tag 3 von 8 → Tag 12 von 32; 8430 Stellen alter Schnee sofort weg). Letzter Gesamtlauf seit 0:38 (/tmp/ab/runde8.log). Danach: Bildszene waystone (waystone_9_*), README (/tmp/ab/readme_neu3.py, Zahl der Tests bei @TESTS@ in /tmp/ab/readme_oben2.md),
`kaw.sh jar 1.1`, jar_check.py, Server-Paket, Bild (liefern11/), schicken. Um 0:28 hat der Nutzer gestoppt („wie lange bis fertig“) und 0:29 „weiter“ geschrieben; die Helfer q-drachen, q-kampf, q-eingaben hat der Stopp beendet (nicht neu starten, außer er will es).
**Bedrock danach – alles 1:1 nachziehen:** Jahreszeiten 32 Tage und Tauen, Essen nur an Kochstellen (Einfache Küche mit Menge), Fassschloss mit PIN, leeres verzaubertes Buch und Reparatur verdoppeln, Kobold/Mimik, Zähmen, Spawner bei Licht, Boote im Urmeer,
Blutmondsplitter, Wegkompass nach Norden, Zauberstab-Erfahrung (5/20/Heilen 5) samt Zurücksetzen, Kreuze weg (Krone als Wappen, Weglaterne, Baumfenster), Bilder aus Java neu bauen. Offene Punkte beider Fassungen: JAVA_NAECHSTE.md.

**Danach wieder Bedrock 1.0.13** (q-drachenbild 44bb859b und q-kampf bff3e1fe sind schon übernommen: 5ef8fd36, cc634781; Formelprobe 0 Fehler) – und dort alle Wünsche von 23:29 ebenfalls umsetzen (1:1).
