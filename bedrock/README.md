# Kingdoms at War für Bedrock

Die Bedrock-Fassung von Version 1.0 (gewünscht am 22. Dezember 2026). Bedrock kann keine Java-Mods laden: Hier entsteht dasselbe Spiel
noch einmal als **Addon** – ein Verhaltenspaket (`bp`) und ein Ressourcenpaket (`rp`), zusammen `KingdomsAtWar-Bedrock-Addon-<Version>.mcaddon`.

Ziel: Minecraft Bedrock **1.26.70** und neuer, ohne Experimente, auf Handy, PC und Konsole (dort über einen Server oder Realm).

**Was beim Einrichten auf einem Gerät passieren kann** (23.12.2026 erlebt): Ist das Ressourcenpaket unter „Globale Ressourcen“ aktiv, lässt sich keine neue Fassung
importieren – erst dort abschalten, Minecraft ganz schließen, dann die Datei öffnen. Darum steht im Verzeichnis des Ressourcenpakets `"pack_scope": "world"`: So ist es nur noch
in einer Welt wählbar. In eine neue Welt kommt das Addon über „Verhaltenspakete“; auf einen Realm, indem man eine solche Welt hochlädt (Realms → Einstellungen → Welt bearbeiten → ganz
unten). Vor jeder Auslieferung `tools/ausliefern.sh`, danach `tools/ids.py ORDNER --festhalten VERSION`.

**Nur die letzte Zahl der Fassung darf steigen (1.0.x).** Steht in den Akten einer Welt 1.0.3 und eingerichtet ist 1.0.4, nimmt das Spiel die neue von selbst; bei 1.1.0 meldet es „pack was not found
and was ignored“ und startet die Welt OHNE Addon – dann wären alle eigenen Wesen und Gegenstände darin verloren (gemessen am 26.12.2026). `build.py --packen` lässt darum nichts anderes zu. Vor
jeder Auslieferung `AKTE=<letzte Fassung> tools/bds.sh` und im Protokoll nach „Pack Stack“ sehen.

## Wie es entsteht

| Ordner | Inhalt |
|---|---|
| `export/` | Was die Java-Mod über sich selbst sagt: `werte.tar.xz` (Gegenstände, Blöcke, Wesen, Kreativ-Reiter), `modelle.tar.xz` (Modelle aller Wesen und ihre abgetasteten Bewegungen), `bilder.tar.xz` (was das Spiel je Wesen und Gestalt wirklich zeichnet, dazu alle Angriffe). Geschrieben von `client/dev/BedrockExport.java` und `BedrockScenes.java` (Szenen `bedrock_werte`, `bedrock_modelle`, `bedrock_bilder`). |
| `tools/build.py` | Baut alles: liest `export/`, die fertigen Daten und Bilder der Java-Mod (`src/main/resources`, `src/generated/resources`) und die Ordner `bp/` und `rp/`. |
| `tools/kaw/*.py` | Die Umwandler, je Thema einer, jeder mit `run(ctx)`. |
| `bp/`, `rp/` | Von Hand Geschriebenes – Scripts, Sonderfälle, Fenster, Partikel. Es kommt zuletzt und gewinnt gegen Umgewandeltes. |
| `tools/check.py` | Prüft das fertige Paket ohne Spiel: Verweise (Bilder, Modelle, Animationen, Kennungen, Texte) und die JSON-Schemata von Mojang. |
| `tools/haltung.py`, `anprobe.py`, `flugprobe.py` | Zeichnen, wie ein Gegenstand in der Hand, am Leib oder im Flug sitzt – nach Java und nach dem gebauten Paket nebeneinander; `--pruefen` nennt die größte Abweichung, `haltung.py … --schlag` zeigt sechs Augenblicke eines Schlags. |
| `tools/pruefe_gegenstaende.py` | Prüft Rezepte, Beute und Attachables auf Kennungen, die es nicht gibt. Was Gegenstände anderen Themen anbieten: `docs/OFFEN_GEGENSTAENDE.md`. |
| `tools/kaw/slim.py` | Letzter Schritt jedes Baus: macht die Formeln von Wesen und Teilchen billiger, die der Client je Bild rechnet, und prüft jede neue gegen die alte. |
| `tools/kaw/secure.py` | Danach: gibt jedem Teilchen Grundwerte für alles, was sonst ein Script mitbringt, und entfernt Bewegungen an Knochen, die niemand hat. |
| `tools/kaw/weld.py` | Ganz zuletzt: rechnet Knochen, die sich nie bewegen, in ihren Elternknochen ein und gibt jeder Gestalt (Hüte der Dorfbewohner, Hörner der Kühe) ihr eigenes Modell, statt je Bild Regeln zu fragen. Prüft jedes Modell gegen das alte; `tools/schweissprobe.py VORHER NACHHER` vergleicht ganze Pakete. |
| `tools/pruefe_geraet.py` | Stille Fehler: rechnet nach, welche Formel, welches Bild, welcher Knochen erst auf dem Gerät eine Zeile ins Inhaltsprotokoll schriebe – womöglich in jedem Bild. Läuft in `check.py` mit. |
| `tools/pruefe_zustand.py` | Sieht jeden Block in jedem seiner Zustände an wie das Spiel: Gibt es das Modell, und hat jede seiner Flächen ein Bild? Läuft in `check.py` mit. Wie groß und wie klein ein Blockmodell sein darf, steht in `tools/kaw/blockmasse.py` – ein einziger Verstoß, und die Konsole zeigt den ganzen Block als Erdwürfel. |
| `tools/pruefe_flaechen.py` | Flackert etwas? Sucht je Wesen, Gegenstand am Leib und Block über alles, was zugleich zu sehen ist, Flächen, die genau aufeinander liegen und dort verschieden aussehen (`--nur mimic`, `--alle` auch Leichtes). Gestaffelt wird in `tools/kaw/layers.py`; nach einem ganzen Bau soll es nichts Schweres nennen. |
| `tools/pruefe_gestalt.py` | Stehen die Wesen richtig da? Rechnet jede Bewegung aus wie das Gerät und misst plattgedrückte Köpfe (Bedrock vererbt eine ungleiche Größe an alle Kinder), Jungtiere (Größe und Lage gegen die Großen) und Haltungen am Boden (Sitzende im Boden, Kniende ohne Beine). Läuft in `check.py` mit; `--nur horse --alle` nennt die Maße eines Wesens. |
| `tools/formelprobe.py` | Lässt Mojangs Server alle Formeln und Bewegungen des Ressourcenpakets lesen (zwei Minuten, vor jeder Auslieferung): Kann das Spiel in einer Datei mit Bewegungen eine einzige Stelle nicht lesen, verwirft es die ganze Datei, ohne es dem Spieler zu sagen. Zusammen mit `tools/bds.sh`, Aufruf im Kopf der Datei. |
| `tools/aufrufe.mjs` | Gibt ein Aufruf einer eigenen Funktion eine Angabe mit, die sie gar nicht liest (`colour` statt `color`), oder mehr Werte, als sie nimmt? Läuft in `check.py` mit. |
| `tools/klangnamen.py` | Gibt es jeden Klang und jedes Teilchen, das ein Script oder eine JSON-Datei nennt? Läuft in `check.py` mit. |
| `tools/pruefe_klaenge.py` | Prüft Klänge, Stimmen, Musik, Teilchen, Nebel und Biomfarben auf Kennungen, die es nicht gibt (das Spiel schweigt dazu nur); mit `--ton` jede umgerechnete Tondatei gegen ihr Original, mit `--still`, welche eigenen Klänge noch niemand spielt. |
| `tools/klangbild.py` | Klingt irgendwo zu viel zugleich? Mischt aus dem Protokoll der Proben `klangbild` und `klangbild2` (Dorf am Tag, Schlacht, alle Bosse), was ein Spieler hört: Lautheit, Zahl der Klänge und Stimmen, gleiche Klänge im selben Augenblick; mit `--bild` gezeichnet. |
| `tools/pruefe_wege.py` | Ist alles zu bekommen? Sucht zu jedem Gegenstand und Block einen Weg im Überleben, der von vorn bis hinten zu gehen ist (Welt, Beute, Handel, Rezept, Boss, Script – und das Tor der Welt, in der es liegt), und nennt Tabellen, Händler und Scripts, die etwas verlangen, das es nicht gibt. `--weg KENNUNG` zeigt den Weg Schritt für Schritt, `--java ORDNER` zu jeder Lücke die Stelle der Java-Mod. Neues, das nur ein Script hergibt und das der Prüfer nicht versteht, bekommt eine Zeile in `WEGE`; was niemand bekommen soll, eine in `NIE`. |
| `tools/erreichbar.py`, `tools/herkunft.py` | Ist jeder Fortschritt und jeder Auftrag zu schaffen? Das erste geht alle Fortschritte durch (gibt es das Wesen, den Ort, die Landschaft, sagt es jemand an), das zweite rechnet aus Beute, Rezepten, Händlern und Scripts nach, ob jeder verlangte Gegenstand wirklich zu bekommen ist. Beide enden mit 1, wenn etwas fehlt. Auf dem Server: Proben `fortschritte_alle` und `vorkommen`. |
| `tools/pruefe_rezepte.py` | Jedes Rezept (Werkbank, Öfen, Braustand, Küche, Brauerei, Schmiede, Glas): Gibt es alle Zutaten und das Ergebnis, und kommt man an sie heran? |
| `tools/schnur_schau.py` | Zeichnet die Angelschnur mit den ausgelieferten Formeln nach (Ich-Sicht, F5, Mitspieler) und misst, wie weit sie neben der Rutenspitze endet; `--pruefen` meldet Fehler. |
| `tools/kaw/jsonui.py` | EIN Rechenmodell für alle Fenster und Anzeigen: rechnet und malt JSON-UI wie das Gerät (gemessene Regeln, geeicht am ersten Foto; der Kopf der Datei nennt sie). Prüfung (`check.py`) und alle Vorschauen benutzen es; allein aufgerufen prüft es sich selbst. |
| `tools/kaw/anzeigen.py`, `leiste.py`, `szenen.py`, `schirm.py` | Die Anzeigen im Spiel: Briefkasten, Karten, Meldungen, Schleier und der Vorrat an Bildern; Heldenleiste; bewegte Szenen; dazu der ganze Bildschirm als Rechenmodell. Was der Server schickt, erklärt `bp/scripts/core/screen.js`. `check.py` spielt damit den Weg jeder Nachricht durch. |
| `tools/leiste_vorschau.py` | Zeichnet den Bildschirm im Spiel in gut dreißig Lagen (Kampf, Vampir, unter Wasser, auf dem Drachen, am Boden …) für Tastatur, Tippen und Handy und nennt, was sich überdeckt oder verrutscht. |
| `tools/film_takt.py` | Zählt in einem Film vom Gerät (60 Bilder je Sekunde), wie viele Bilder nur das vorige wiederholen, je halbe Sekunde, und legt auf Wunsch ein Blatt an, auf dem dazu steht, was gerade zu sehen war. |
| `tools/anzeige_kosten.py` | Was die Anzeige je Bild kostet, wenn nichts geschieht (gezeichnete Bilder, Bündel, Bindungen, Bewegungen) und wie viel eine Nachricht auslöst – neben Minecraft ohne uns und neben früheren Fassungen. |
| `tools/spiel_schau.py` | Zeichnet die Minispiele (`rp/ui/kaw_handwerk.json`, gebaut von `tools/kaw/spiele.py`) zu einer Nachricht des Servers und einem Zeitpunkt. |
| `tools/teilchen.py` | Zeichnet unsere Teilchen ohne Spiel und rechnet dabei jede Formel wirklich aus. |
| `tools/kunst_schau.py`, `tools/kampf_schau.py` | Was die Künste der Bosse zeigen, aus den Augen eines Spielers: einzelne Aufrufe auf jedem Boden, oder ein ganzer Kampf aus dem Protokoll einer Probe (Wesen, Gesten, Teilchen, Geschosse). Der Zeichner steht in `tools/kaw/blick.py`. |
| `tools/bds.sh` | Startet den Bedrock-Server von Mojang mit den Paketen und meldet, was im Protokoll steht (läuft nur in der Cloud). |
| `tools/waechst.py`, `tools/speicher.py` | Lesen aus dem Protokoll eines Dauerlaufs, was immer mehr wird: Wesen, Ladegebiete, gespeicherte Zeichen und lange Schritte (Proben `waechst`, `langsam`), Speicher der Skripte (Probe `speicher`; bei 250 MB schließt der Server die Welt). Welches Fenster etwas festhält, zeigt die Probe `speicher_fenster`. |
| `tools/umzug.sh` | Prüft ein Update (vor jeder Auslieferung): In der wirklich ausgelieferten früheren Fassung leben erst Anna, Bert und Carl und hinterlassen alles, was man in Wochen sammelt (`tools/strecke/nachlass/`), dann läuft dieselbe Welt mit der neuen weiter, und `tests/lang/umzug.js` sieht Stück für Stück nach, ob etwas fehlt oder nicht mehr tut, was es soll. Vorher vergleicht es die Nummern: Nur die letzte Zahl darf steigen, sonst fände eine Welt mit der alten Fassung das Addon nicht. Mit `NACHLASS=dungeon` davor stecken stattdessen fünf Leute mitten in ihren Dungeons (`tests/lang/umzug_dungeon.js`): nach jeder Änderung an den Dungeons. |

    python3 bedrock/tools/build.py ZIEL [--ohne-ton] [--nur items,blocks]   # -> ZIEL/bp, ZIEL/rp (und mit --packen das .mcaddon)
    python3 bedrock/tools/check.py ZIEL
    python3 bedrock/tools/build.py ZIEL --grund FERTIGES_PAKET --nur keiner --proben   # nur Scripts und Texte darüberlegen (unter einer Sekunde)
    python3 bedrock/tools/vorschau.py ZIEL cave_troll,fire_dragon BILD.png --bewegung "idle@0|walk@2|roar@0.6"   # Wesen ansehen ohne Spiel

## Regeln

- **Kennungen** wie in der Java-Mod: `kingdomsatwar:<name>`. Modelle `geometry.kaw.<name>`, Animationen `animation.kaw.<wesen>.<bewegung>`,
  Steuerungen `controller.animation.kaw.…`, `controller.render.kaw.…`, Partikel `kingdomsatwar:<name>`, Bilder unter `textures/kaw/…`.
- **Umgewandeltes nicht von Hand ändern** und nicht ins Repository legen – der Umwandler wird verbessert. Sonderfälle stehen in `bp/` und `rp/`.
- **Texte** immer über Sprachdateien (`rp/texts/<thema>.de_DE.lang`, `<thema>.en_US.lang`; aus der Java-Mod Übernommenes nennt `<thema>.keys`), in Scripts
  als `t("…")`, mehrzeilig als `para("…")`. Deutsch und Englisch sind Pflicht.
- **Auf ein Handy passt:** ein Knopf mit zwei Zeilen (Text und `info`) zu je gut 30 Zeichen – was darüber hinausgeht, ist abgeschnitten –, ein Fenster mit etwa acht Knöpfen,
  ein großer Titel mit gut 20 Zeichen. Kein Text nennt Tasten oder Maus (außer dort, wo nur Tastaturspieler ihn sehen: `FINE` in `tools/augen.py`): „antippen“, „benutzen“, „ducken“, „springen“, „halten“ (`rp/texts/wortlaut.*.lang` ersetzt, was die
  Java-Mod anders sagt). Aus „antippen“ macht der Bau denselben Satz für Maus („Rechtsklick“, in Fenstern „anklicken“) und Controller („LT/L2“); `core/text.js` und `core/menu.js` zeigen
  jedem seinen (`tools/kaw/devices.py`, von Hand in `rp/texts/geraete.*.lang`). Was an Gegenständen steht, lesen alle gleich: dort heißt es „Benutzen“. „1 Punkt“ statt „1 Punkte“ macht
  `t()` von selbst, ganze Sätze stehen in `rp/texts/einzahl.*.lang`. Schreibweisen (en_US ist amerikanisch) glättet `tools/kaw/wording.py`; `tools/pruefe_texte.py` (läuft in `check.py`
  mit) meldet alles, was davon abweicht – auch Koordinaten, zwei Fortschritte mit demselben Titel und Meldungen über der Schnellleiste mit mehr als zwei Zeilen. Wie es beim Spieler steht, zeigt eine Probe mit `--proben augen,<probe>` und danach
  `tools/augen.py PROTOKOLL --paket ORDNER [--alles]`: jedes Fenster, jede Nachricht, beide Sprachen, mit allem, was nicht passt.
- **Oberfläche** (JSON-UI): Jedes Thema schreibt seine Fenster in eine eigene Datei `rp/ui/kaw_<thema>.json` (Namensraum `kaw_<thema>`; der Bau trägt sie in
  `_ui_defs.json` ein) und hängt sie über `rp/ui/<bildschirm>.<thema>.part.json` in den Bildschirm von Minecraft ein (nur `modifications` und eigene
  Steuerelemente, nie ein ganzer Bildschirm) – der Bau mischt alle Stücke zu einer Datei.
- **Gezeichnete Fenster:** gewöhnliche Formulare, die das Ressourcenpaket selbst malt. Wer `list`, `confirm` oder `grid` aus `core/menu.js` benutzt, bekommt sie von
  selbst; Mojangs graue Listen bleiben für alle, die sie wählen (und am Handy der Standard). Ein unsichtbares Kennzeichen im Titel (`§b§a§u` + Größe + Seite) sagt
  dem Verteiler (`rp/ui/kaw_fenster.json`), welche EINE Seite entsteht – fremde Formulare tragen nur vier leere Bausteine mehr.
  - Seiten von `list`: Reihen links und Text rechts; viel Text über die ganze Breite; ein Text mit höchstens zwei Antworten als Brief. Auf Wunsch `icons: true`
    (Fächer wie in einer Truhe), `cards: true` (bis zu vier große Karten), `wheel: true` (Rad mit sieben oder acht Fassungen), `sheet: true` (Heldenblatt), `chart: …`
    (Karte aus Bildzeichen neben den Knöpfen), `picture: …` (ein Bild im Rahmen neben einem Brief), `page: "compass"` (Wegkompass mit Zifferblatt), `page: "sky"`
    (Sternkarte) und `page: "plan", picture: …, facts: …` (Bauzeichnung: links groß das Bild, darunter der Text, rechts die Knöpfe und unter ihnen die Zahlen). Feste
    (Karte aus Bildzeichen neben den Knöpfen), `picture: …` (ein Bild im Rahmen neben einem Brief), `page: "compass"` (Wegkompass mit Zifferblatt) und `page: "sky"` (Sternkarte). Feste Zeichnungen mit eigenen Plätzen
    (Talentbaum, Zubehör, Hauptmenü) gehen über `grid`.
    (Fächer wie in einer Truhe), `cards: true` (bis zu vier große Karten), `wheel: true` (Rad mit sieben oder acht Fassungen), `sheet: true` (Heldenblatt), `chart: …` (Karte aus Bildzeichen neben den
    Knöpfen). Feste
    Zeichnungen mit eigenen Plätzen (Talentbaum, Zubehör, Hauptmenü) gehen über `grid`.
  - Die Bauzeichnungen der 65 Entwürfe malt `tools/kaw/drawings.py` aus dem Export der Baupläne: eigene Blöcke mit ihren Bildern, die von Minecraft nur mit einer von Hand
    gewählten Farbe. Wer einen Plan zeigt, fragt `drawingOf(bau)` (groß) oder `sketchOf(bau)` (Symbol für Listen) aus `town/plans.js`.
  - Zwei Häute: Pergament wie in Java, dunkel mit goldenem Rand für Held, Zauberei, Sterne, Dungeon, Einstellungen und Spielleiter (`DARK` in `core/menu.js` nennt die
    Schlüssel der Titel). „Zurück“ (Schlüssel endet auf `back`) steht immer unten links, sonst dort „Schließen“; daneben wird geblättert.
  - Drei Größen („Fenster und Anzeige“ in den Einstellungen, `hero/look.js` fragt einmal). Tasten: 1–9 Kacheln, Wege und Fassungen, Q zurück, E und Esc schließen; Schultertasten blättern. Die Bilder der Seiten lädt der gemeinsame Vorrat beim
    Betreten der Welt (`stock` in `tools/kaw/anzeigen.py`), die von Talentbaum, Zubehör, Rädern und Karten das erste Hauptmenü.
  - Gebaut werden sie in `tools/kaw/window_ui.py` (dazu `paper_ui`, `cards_ui`, `wheel_ui`, `sheet_ui`, `compass_ui`, `sky_ui`, `drawings`, `hero_ui`, `worn_ui`) aus den Bausteinen von `rp/ui/kaw_gitter.json`.
    Ein Fehler darin wäre beim Spieler ein leeres Fenster: `tools/check.py` rechnet alles nach (`tools/kaw/jsonui.py`), und `tools/fenster.py PAKET PROTOKOLL ZIEL`
    zeichnet jedes Fenster einer Probe (`--pruefen`: welcher Text nicht passt, `--zaehlen`: aus wie vielen Bausteinen es besteht, `--bilder fernseher,pc,handy`,
    `--groesse big`, `--maus X,Y`).
- **Einstellungen** stehen alle an einem Ort (Hauptmenü → Einstellungen): `option({ group, field, set })` aus `core/options.js`, nie in einem eigenen Fenster.
- **Eigene Zeichen** (`rp/font/glyph_XX.png`): E0 und E1 gehören Minecraft. Frei: E2 Handwerk, E3 Held, E4 Bosse, E5 Geschichte, E6 Siedlung, E7 Krieg, E8 Magie,
- **Gezeichnete Fenster** (Talentbaum, Zubehör): ein gewöhnliches Formular, bei dem jeder Knopf seinen festen Platz hat – `grid()` in `core/menu.js`, Bausteine in
  `rp/ui/kaw_gitter.json`; ein unsichtbares Kennzeichen im Titel (`§b§a§u…`) schaltet die Zeichnung ein und das graue Fenster aus. Immer gibt es daneben die Liste
  („einfache Fenster“). Ein Fehler darin wäre beim Spieler ein leeres Fenster: `tools/check.py` rechnet es nach (`tools/kaw/jsonui.py`), und
  `tools/fenster.py PAKET PROTOKOLL ZIEL [--pruefen]` zeichnet es aus den Formulardaten einer Probe und nennt Texte, die nicht in ihre Fläche passen.
- **Eigene Zeichen** (`rp/font/glyph_XX.png`): E0 und E1 gehören Minecraft. Frei: E2 Handwerk, E3 Held, E4 (frei), E5 Geschichte, E6 Siedlung, E7 Krieg, E8 Magie,
  E9 Ereignisse, EA Dungeons, EB Klänge/Umgebung.
- **Umgewandelte Dateien ergänzen**, ohne den Umwandler anzufassen: `bp/<ordner>/<thema>.patch.json` mit `{"datei andere_datei": { … }}` – Objekte werden vereint, `null` löscht.
- **Kommentare** auf Deutsch, wie im Rest des Projekts.
- **Keine Dateien von Minecraft** ins Paket (auch keine Bilder oder Klänge von dort); wo die Java-Mod Klänge von Minecraft nutzt, verweist das
  Addon auf die gleichnamigen Klänge des Bedrock-Spiels.
- **Balance** wie in Java: schwer, Belohnungen karg; Herzkristalle nie sicher.
- **Leistung:** Ein Handy muss es schaffen. Nichts läuft in jedem Tick über alle Wesen; Bilder klein halten; Scripts verteilen Arbeit mit
  `system.runJob`.

## Scripts

`bp/scripts/main.js` lädt den Kern und danach die Themen. Jedes Thema ist ein Ordner mit `index.js`, das sich beim Laden selbst anmeldet.

| Kern | wozu |
|---|---|
| `core/time.js` | `every(ticks, fn)`, `later(ticks, fn)`, `job(generator)` – Fehler landen mit Namen im Protokoll statt alles anzuhalten |
| `core/store.js` | dauerhafte Daten als JSON: `book` (Welt), `playerBook` (Spieler), `read`/`write` (Wesen); `touch()` schreibt innerhalb von zwei Sekunden, `now()` sofort (siehe „Nichts verlieren“) |
| `core/text.js` | `t(key, ...args)`, `tell(player, …)`, `actionbar`, `title` |
| `core/screen.js` | der eine Kanal zu eigenen Anzeigen am Bildschirm (JSON-UI liest den Titel mit): `mark(player, "kaw:hudP", …)`; Kennzeichen „kaw:hud…“ Held, „kaw:toast…“ Meldungen; die Bosse (Leisten, Visier, Karte) reisen als Untertitel mit (`carry`, boss/core/gauge.js). Jede Nachricht ist Arbeit für das Gerät: nur bei Änderungen, und was sich zusammen ändert, in EIN Feld. Ein neues Feld braucht ein Fach in `rp/ui/kaw_post.json` (`check.py` meldet, wenn es fehlt); gelesen wird es dort mit `@kaw_post.text` oder `@kaw_post.bild` |
| `core/clock.js`, `core/mana.js` | `gameTime()`: Spielzeit, die das Speichern überlebt; Mana: `mana`, `maxMana`, `addMana`, `spendMana` |
| `core/hub.js` | das Hauptmenü (Gegenstand „Chronik“); jedes Thema meldet seine Einträge mit `menuEntry` an (`order` 60–69: Bücher, hinter einem Knopf). Gezeichnet sind es Kacheln an festen Plätzen (`tile`: kurzer Text; `faint`: liegt blass da, solange es noch nicht geht), in den grauen Listen steht, was über acht hinausgeht, hinter „Mehr …“ |
| `core/menu.js` | Fenster (`list`, `grid`, `form`, `confirm`), die warten, bis der Spieler frei ist; Listen mit mehr als 24 Knöpfen bekommen von selbst Seiten |
| `core/options.js` | alle Einstellungen an einem Ort: `option({ group: "view", "controls", "sound", "games" oder "story", field, set })`, `optionNote` |
| `core/ink.js` | Farben, die man auf ihrem Grund lesen kann (Knöpfe sind hell, Fenster dunkel) – `list`, `form`, `confirm`, `tell` und `title` benutzen es von selbst |
| `core/stats.js` | was einen Spieler stärker macht: jede Quelle (Talente, Zubehör, Rüstung, Speisen …) meldet ihre Werte mit `setStats`, hier werden sie zusammengezählt und angewendet |
| `core/coins.js` | Münzen: `pay`, `give`, `total`, `price` (als Text) – dazu `count`, `take`, `hand` für jeden Gegenstand |
| `core/trade.js` | Handel gegen Münzen in einem Fenster: `openTrade(player, händler, { kind … })` |
| `core/icons.js` | Bild und Name jedes Gegenstands für Fenster: `iconOf(kennung)`, `nameOf(kennung)` |
| `finds/maps.js` | Karten mit Ziel: `chart(art, { from, away })` sucht das nächste Bauwerk, `mapTo(art, ort, { label })` nennt eins |
| `gear/bows.js` | `arrowKind(gegenstand, geschoss, pfeil => …)`: ein weiterer Pfeil für Bogen und Armbrust von Minecraft |
| `core/kinds.js` | `kind(id, { tick, spawn, hurt, die, interact })` – Verhalten je Wesensart; kennt alle geladenen Wesen ohne ständiges Suchen |
| `core/tap.js` | `tappable(id, (wesen, player) => …)` – ein Wesen antippen; braucht im Verhalten `minecraft:interact` mit dem Ereignis `kaw:tap` (sonst gibt es am Handy keinen Knopf) |
| `core/components.js` | eigene Bausteine für Gegenstände und Blöcke (`item("kingdomsatwar:…", {...})`, `block(...)`) |
| `core/bus.js` | Nachrichten zwischen den Themen (`emit`, `on`); die Liste der Namen steht oben in der Datei |
| `core/damage.js` | der eine Weg für allen Schaden: `onDamage(name, reihenfolge, fn)`, `afterDamage(name, fn)` – nie selbst `entityHurt` abonnieren |
| `core/effects.js` | Wirkungen, die Bedrock nicht kennt (Steinhaut, Blutung, Versteinerung …): `apply`, `give`, `level`, `clear`, `luck` |
| `core/vault.js` | `lock(name, wesen)`, `unlock(name, dimension, ort, passt)` – ein Wesen samt Fach als Bauwerk aufheben und wieder herausholen, ohne dass jemand anderes mitkommt und sich verdoppelt |
| `core/temporary.js` | `placeForAWhile(dimension, ort, block, ticks)` – Blöcke auf Zeit, die auch nach einem Neustart wieder verschwinden |
| `core/body.js` | Gesten, Haltungen und Gestalten der Wesen (`play`, `pose`, `look`); `over(wesen, boden, höhe)`: ist es darüber hinweg gesprungen? |
| `core/lag.js` | wie viele Ticks ein Spieler hin und zurück weg ist (Realm 4 bis 10): Der Server kennt ihn dort, wo er eben war, und was er zeigt, sieht jener später. `late(wesen)`: so lange wartet ein Treffer auf ihn (im eigenen Spiel 0, dort bleibt alles wie in Java); `ahead(wesen)`: so viel ist er auf seinem Bild weiter, wenn der Treffer nicht oder nur zum Teil gewartet hat (`waiting`). Was mehrere zugleich trifft (Wellen, Kreise der Bosse), wartet für alle `DELAY` (`boss/core/fx.js`). Wer etwas baut, dem man ausweichen soll: eins von beidem, dazu eine Probe wie `tests/verzug.js` oder `springen.js` |
| `core/vec.js`, `core/combat.js` | Rechnen mit Orten, Schaden und Stöße |
| `core/fx.js` | Klänge und Teilchen mit den Namen aus Java: `sound(dimension, "entity.fire_dragon.roar", ort)`, `soundTo(player, …)`, `particle(dimension, "flame", ort, { count: 20, spread: 0.4 })`. Teilchen achten den Wunsch jedes Spielers (viele, wenige, keine) und einen Vorrat je Tick; was man sehen muss, bekommt `sign: true`. Wer sie selbst setzt, fragt `particleShare(dimension, ort)`. |
| `core/sounds.js` | `soundId("minecraft:block.anvil.land")` für JSON und eigene Aufrufe |
| `data/*.js` | erzeugt: `looks.js` (Gestalten, Haltungen, Gesten), `kinds.js` (alle Kennungen) |

**Proben** (`bp/scripts/tests/*.js`, nur mit `--proben` im Paket) laufen auf Mojangs Server nacheinander ab, mit einem echten simulierten
Spieler: `probe("thema", async ({ ok, equal, player, wait }) => { const { me, act } = await player(); … })` – Beispiel `tests/core.js`, was er
kann, steht in `tools/spieler/scripts/main.js`. Fenster beantwortet man mit `answers(me, ["Text des Knopfs", …])`. Gemessen auf 1.26.71: Der
Schaden in `core/damage.js` ist schon nach der Rüstung gerechnet; das Lauftempo setzt das Spiel bei jedem Losrennen zurück (darum `core/stats.js`).
**Falle:** Im Ereignis vor dem Schaden (`onDamage`) hat das Spiel ihn vom Leben des Ziels schon abgezogen. Wer dort „wäre das tödlich?“, „unter einem
Drittel?“ oder „volles Leben?“ wissen will, nimmt `hit.health` (das Leben vor dem Treffer; tödlich ist `hit.amount >= hit.health`). `applyKnockback` gibt
waagerecht nur das 0,4-Fache weiter. Listen in Ereignissen (`entityItemPickup.items`, `entityItemDrop.items`) lassen sich nicht durchlaufen (`for … of` bricht
ab): immer durch `several(…)` aus `core/several.js` schicken. `getBlockFromRay` und `getBlockFromViewDirection` zählen mit `maxDistance` Blöcke statt Länge und
übersehen schräg Mauern: nur über `core/ray.js` (`wallAt`, `clear`, `struck`, `groundY`, `lookedAt`, `aimedAt`). Worauf jemand sitzt, sagt `mountBelow(wesen)` aus
`core/riding.js` (`entityRidingOn` wirft, wenn der Stuhl oder das Pferd eben verschwand). Jeden Text, den ein Script mit `t("…")` sagt, holt der Bau aus der Java-Mod nach; auf dem
Prüfserver meldet sich jeder Schlüssel ohne Text (`[KAW] TEXT FEHLT`). Zu einem falschen Klang- oder Teilchennamen schweigt das Spiel: `tools/klangnamen.py` (in `check.py`) prüft jeden,
den Scripts und JSON nennen, und auf dem Prüfserver meldet sich jeder, der vergeblich gespielt wird (`[KAW] KLANG FEHLT`, `TEILCHEN FEHLT`). `hit_sound` und andere Klänge in Wesen und
Gegenständen erwarten ein *Ereignis* aus Mojangs `sounds.json` („glass“, „bow.hit“), keinen Klang („random.glass“). Eine eigene Welt hat in Bedrock nur ein Biom: Wo ein Spieler nach Java
steht („Schattenwald“), sagt `ask("biome", { player })`. Diese Fallen sucht auch `tools/check.py` in den Scripts. Die Beutebedingung `killed_by_player` ist nie erfüllt, wenn ein Script
die Tabelle würfelt. Eine Probe kann den Server abstürzen lassen (`[KAW] ABSTURZ`) oder neu starten (`[KAW] NEUSTART`) und danach nachsehen, was noch da ist (tools/bds.sh). Eigene Geschosse nennen als Angreifer sich selbst – `core/damage.js` setzt dafür den Werfer ein. Finger weg von
`minecraft:storage_item` (Inhalt geht verloren, Server stürzt ab). Simulierte Spieler lösen `playerInteractWithEntity` und
`playerInteractWithBlock` nie aus (echte schon): Wesen über `core/tap.js`, eigene Blöcke über ihren Baustein; bei fremden Blöcken ruft die Probe die Funktion
selbst. Hat ein simulierter Spieler die Welt gewechselt (versetzt oder dort gestorben), reißt sein nächster Wurf den Server mit – auch ohne unser
Addon und mit einem gewöhnlichen Schneeball (gemessen): Mojangs Fehler, der echte Spieler nicht trifft. In Proben meldet er sich dort ab und kommt neu. Stürzt der Server im Dauerlauf ab, steht am Ende des Protokolls,
was zuletzt geschah („SPUR“, `tests/lib/spur.js`). Gemessen auch: `getBlockBelow`/`getBlockAbove` liefern den Block mit, von dem man ausgeht (eine Schleife damit läuft ewig), und
`getSkyLightLevel` sinkt nachts auf 4 – ob freier Himmel ist, sagt `underSky` aus `core/sky.js`.
Wasser, Lava, Laub und Treppen übersieht das Spiel dabei leicht: Boden sucht man mit `groundAt` und `footing` aus `world/ground.js`, nie von Hand (Messwerte:
[docs/BAUWERKE.md](docs/BAUWERKE.md), `tests/oberster.js`).

**Sparsam sein.** Das Spiel läuft auf Handys: Dort rechnet ein Kern Welt und Skripte zugleich, drei- bis fünfmal langsamer als der Server in der Cloud. Die Probe
`leistung` misst, was die Skripte kosten (`TESTS=leistung probe.sh NAME 300`; die Zeilen `[PROFIL]` nennen Themen, Zeitgeber und Funktionen in Millisekunden je
Tick). Richtwerte: je Thema höchstens 0,15 ms in Ruhe, kein einzelner Schritt über 10 ms; große Arbeit verteilt `job`. Zeitgeber nur so oft wie nötig (`every(10…40)`,
jeder Tick nur, wo man es sieht), Spieler über `everyone()` (`core/everyone.js`) statt `world.getAllPlayers()`, Wesen über `kind(…)`/`all(…)` statt
`getEntities()`. Bewegte Blockbilder laufen immer alle und kosten auch ungesehen: nur, wo es nicht ohne geht.
Was der **Client** je Bild zeichnet, zählt genauso. Teilchen: `core/fx.js` zählt für jeden Spieler mit, wie viele gerade vor ihm leben (Handy höchstens 420, sonst 600 bis 800), und macht
Wolken dünner, wenn es zu viele würden; wer Teilchen selbst setzt, fragt vorher `particleRoom(dimension, ort, zahl, sekunden)`. Immer eine Wolke je Aufruf (`count: 20`), nie zwanzig Aufrufe.
Jede Probe schreibt ihre lebhafteste Sekunde ins Protokoll (`[KAW] LAST …`). Formeln in Animationen und Teilchen macht der Bau am Ende selbst billiger (`tools/kaw/slim.py`): was sich aufhebt,
entfällt, und Atmen, Schwanken und Zucken – alles, was in „idle“ nur schwingt – rechnet der Client nur aus der Nähe.

**Nichts verlieren, nichts verdoppeln.** Ein Handy-Spiel wird weggewischt, ein Server stürzt ab. Gemessen mit `kill -9`: Das Spiel sichert von selbst nur etwa alle
halbe Minute – Gepäck und Eigenschaften eines Spielers zusammen, Eigenschaften der Welt, Wesen und Blöcke jeweils für sich und zu verschiedenen Zeiten (18, 5, 16,
27 Sekunden alt fanden wir sie danach). Nur Bauwerke aus `structureManager` stehen sofort auf der Platte. Alles bis zu einer halben Minute alt: Das ist in Minecraft
immer so. Aber es muss zueinander passen:

- Wer einen Gegenstand gegen einen Eintrag tauscht (Kristall gegen Herz, Ring gegen Platz am Finger, Münzen gegen Baum), schreibt den Eintrag in das Buch **des
  Spielers** und **im selben Augenblick**: `buch.now(player)`. Mit `touch()` läge dazwischen bis zu zwei Sekunden, in einem Buch der Welt bis zu einer halben Minute.
- Was nur weiterzählt (Erfahrung, Strecken, Ansehen), darf `touch()` nehmen.
- Wer Bauwerke speichert, löscht das alte nie sofort: Nach einem Absturz verweist der Rest der Welt noch auf das vorige (so macht es der Rucksack, `hero/pack_store.js`).
- `crashed()` sagt, ob der letzte Lauf ohne ordentliches Ende aufhörte.
- **Echte Abstürze prüfen**: Schreibt eine Probe `[KAW] ABSTURZ`, stirbt der Server auf der Stelle, bei `[KAW] NEUSTART` hält er ordentlich an; beide Male läuft
  dieselbe Welt weiter, höchstens viermal (`tools/bds.sh`). In welcher Runde sie ist, merkt sich die Probe mit einem Bauwerk. Beispiel: `tests/lang/absturz_held.js`.

## Landschaft und Bäume

- **Minecrafts eigene Features lassen sich ersetzen**, ohne Experiment: Ein Feature mit demselben Namen gewinnt (`features/oak_tree_feature.json` mit der Kennung
  `minecraft:oak_tree_feature`; die Namen stehen beim Server unter `definitions/features`, die Kirsche nur im Programm). So tragen alle Wälder und Setzlinge die Bäume der
  Java-Mod: Gestalt aus `tools/kaw/trees.py`, Vorlagen und Ersatz aus `landscape.py`. Ob es noch gilt, sagt die Probe „Bäume von Minecraft“ (`tests/worldgen.js`).
- **Keine Standard-Bauwerke**: Bedrock hat keinen Schalter dafür, fragt aber bei Dörfern, Außenposten, Tempeln, Villen, Monumenten, Wracks, Ruinen, Lagern, Kammern und der
  Antiken Stadt nach dem Namen des Bioms. Darum ersetzt `tools/kaw/lands.py` jedes Biom der Oberwelt durch einen gleichen Zwilling `kingdomsatwar:mc_…`. In Scripts heißt es
  trotzdem immer `minecraft:…`: `core/lands.js` übersetzt `getBiome` und `calculateClosestBiomeFromSeed`. Kommt mit einem Update ein neues Biom dazu, meldet es die Probe
  „Kein Land für Standard-Bauwerke“ (`tests/worldgen.js`), dann gehört es in die Tabelle.
- **Minen** hält kein Biom ab, weder sein Name noch ein Merkmal. In jedem neuen Chunk steckt darum ein Merkstein im Grundgestein (`tools/kaw/mines.py`); tickt er zum ersten Mal, nimmt
  `world/mines.js` heraus, was dort von einer Mine liegt, und schließt ihre Gänge mit dem Fels ringsum. Altes Land hat keinen Merkstein, und wo ein Spieler etwas setzt, ist er sofort erledigt.
  Unsere Bauten (`foretell`, `placesNear`) bleiben. Abschalten: `AWAY` in `world/mines.js`. Probe: `tests/minen.js`.
- **Festungen mit Endportal und Portalruinen** (auch die im Nether) fragen ebenso wenig. Wo sie liegen, rechnet `world/vanilla.js` aus dem Weltsamen; die Festung räumt der Merkstein der
  Minen mit (`world/fort.js`), die Ruinen verschwinden, bevor jemand hinkommt. Proben: `tests/festung.js`, `tests/ruinen.js`, `tests/ruinen_nether.js`, alles auf einmal `TESTS=standard`.
- **Was es nur in Bedrock gibt** (Zinn, Bronze, Titan, Rubin, Saphir, Runenerz, Fossilien, Drachenfriedhof, Blauregental, ihre Ausrüstung), steht in `tools/kaw/dazu_*.py`, je
  Thema eine Datei mit `fill(d)`. `dazu.py` macht daraus dieselben Dateien, die sonst die Java-Mod liefert, und hängt sie als dritte Quelle an: Alle Umwandler laufen unverändert
  darüber. Wie man etwas Neues anmeldet, erklärt der Kopf von `dazu.py`; fehlt ein Bild, bricht der Bau ab und nennt es.
- **Neue Landschaft**: Boden, Klima, Farben und welchem Biom sie wie viel Platz wegnimmt, in `worldbiomes.py` (`BIOMES`, `OWN`); Tiere, Orte und Truhen in `dazu_land.py`; was dort
  steht, in `newlands.py`, die Formen dazu rechnen `blauregen.py` und `gerippe.py`. Klang in `ambience.py` (`ONLY_HERE`), Musik in `tools/musik_neuland.py`.
- **Eine Vorlage ist starr**: Was nur auf dem Gelände liegt (Moosteppich am Stamm, Asche, Farn), schwebte darin am Hang. `Landscape.uncovered` nimmt es heraus und streut es ringsum, jeden
  Halm auf seinen eigenen Grund. Das Meer gilt als eben: Gruben, Oasen und Teiche brauchen `_level(…, True)` (nirgends Wasser). Treibholz und Eisteiche rechnet `strandgut.py`.
- **Besteht der Boden aus eigenen Blöcken, stimmt `q.heightmap` nicht**: Es zählt sie nicht mit und liegt bis zu 17 Blöcke zu tief (gemessen auf 1.26.71). Solche Landschaften gehören in
  `OWN_GROUND` (`worldgen.py`), dann fragen ihre Regeln auch nach `q.above_top_solid`. Dieses wiederum stimmt nicht mehr, sobald etwas gesetzt ist – deshalb nur dort.
- **Was das Erzeugen kostet** (gemessen auf 1.26.71, 81 Chunks je Landschaft, mehrere Fassungen auf demselben Rechner): ohne unsere Regeln 21 bis 41 ms je Chunk, mit ihnen in
  Minecrafts Landschaften 0 bis 1 ms mehr, in unseren 1 bis 2. Erze und Kleinzeug sind nicht messbar, ein Riesenbaum kostet 1 bis 2 ms. **Falle beim Messen**: Die Zusage von
  `createTickingArea` kommt nur alle halbe Sekunde, das sieht schnell nach „30 % mehr“ aus. Besser jeden Tick `isChunkLoaded` fragen.
- **Wer rodet**, ruft `clearTrees` (`world/ground.js`): Es nimmt auch die Äste mit, die sonst neben dem Bauplatz in der Luft hingen (`world/boughs.js`).
- **Behutsamkeit** lässt in Bedrock jeden eigenen Block als er selbst fallen. Was trotzdem seine gewohnte Beute gibt (Felder, Kristalle), steht in `block_rules.js` (`UNSILKY`).

## Klänge, Musik, Himmel

`tools/kaw/sounds.py` legt alle 1.118 Klänge der Java-Mod als `kaw.<Name aus Java>` an (Dateien rechnet `audio.py` klein, `vorbis.py` packt sie verlustlos nach),
`voices.py` die Stimmen der Wesen, `music.py`, `ambience.py` und `skies.py` die Tabellen für Musik, Biome und Himmel.

- **Klänge von Minecraft** nur per Kennung; welche zu einem Java-Namen gehört, steht in `vanillasounds.py`. `play(wesen, "howl")` in `core/body.js` bringt den Klang der
  Geste mit, Treffer im Nahkampf klingen von selbst (`ambience/voices.js`).
- **Musik**: `ambience/music.js` legt sie auf, je Spieler. Kampfmusik folgt nur der Nachricht `fight_music`; ein Intro spielt `playPiece(player, "intro.music")`.
- **Umgebung**: `ambience/biomes.js` (Klänge der Biome, Teilchen in der Luft), alle zwei Sekunden je Spieler. Was am Himmel von Abgrund und Schöpfung hängt, malt `ambience/vault.js`;
  Bosse steuern es mit `emit("sky_mood", { dimension, flare: 1 })`.
- **Neues Biom?** `bp/biomes/<name>.json` genügt: Heißt es wie eines der Java-Mod, bekommt es Nebel, Farben, Klänge und Teilchen von selbst.
- **Größe**: zusammen höchstens 45 MB (jetzt 37,3). Musik läuft mit 32 kHz stereo; mehr Sparen hört man, siehe `audio.py`.
- **Laden**: Was nicht gestreamt wird, packt das Gerät beim ersten Abspielen ganz aus – ein Ruck. Alles ab drei Sekunden bekommt darum „stream“ (Teppiche und Musik nach Mojangs
  Muster), jeder Laut hat zwei Spielarten; `check.py` meldet lange und Stereo-Klänge ohne „stream“, `tools/last.py` rechnet aus den Proben, was in einer Minute neu ausgepackt wird.
- **Was beim Gerät ankommt**: `tests/lang/stille.js`, `last_held.js` (voll ausgerüstet), `last_dorf.js` und `last_kampf.js` zählen jeden Aufruf je Sekunde (`tests/lib/ankunft.js`),
  `last_dinge.js` nimmt jeden Gegenstand der Mod einmal in die Hand. Viele Teilchen an einem Ort sind **ein** Aufruf (`count`, `spread`; Kränze um den Helden: `orbit` in
  `hero/light.js`), und eine Wirkung wird erst erneuert, wenn sie bald endet. Was Wesen je Bild kosten, auch in Gruppen und neben Mojangs eigenen: `tools/bildkosten.py ZIEL`.

## Wesen

`tools/kaw/entities.py` legt alle Wesen an: Aussehen (`entity_looks.py`), Verhalten (`entity_minds.py`).

- **Kennungen**: Wesen, die es auch in Minecraft gibt (Wiedergänger, Rind, Gerippe …), behalten in Bedrock die Vanilla-Kennung und bekommen nur unser
  Aussehen – so bleibt alles, was das Spiel mit ihnen kann (Tabelle: `tools/kaw/vanilla_ids.json`). Alle anderen heißen wie in Java `kingdomsatwar:…`.
- **Gestalt** (Rasse, Beruf, Rang, Spielart): Eigenschaft `kingdomsatwar:look`; die Nummern stehen in `scripts/data/looks.js` (`LOOKS`).
- **Haltungen** (sitzt, wütend, kniet, betet …): Bits der Eigenschaft `kingdomsatwar:poses` (`POSES`). **Gesten** (Biss, Brüllen, `attack_7` …): `CLIPS` mit ihrer
  Dauer in Ticks. Scripts benutzen dafür `core/body.js`: `play(wesen, "attack_7")`, `pose(wesen, "sit", true)`, `look(wesen, "smith/1")`.
- **Welche Abfrage des Spiels welche Haltung auslöst**, steht in `tools/kaw/entity_table.py` – dort nachbessern, nicht im Ergebnis. Eine Haltung ohne Abfrage zeigt sich nur,
  wenn ein Script sie einschaltet; was das Gerät selbst merkt (im Wasser, an der Wand, in Fahrt), steht dort in `MOVED`.
- **Was der Export nicht aufzeichnet**: Uhren im Wesen (Flügelschlag, Schwanzschlag), Drehungen des ganzen Leibs (`setupRotations`: Kurvenlage, Klettern, Liegen), Armhaltungen aus
  Aufzählungen und Gangarten stehen in `entity_waves.py`, das Sterben der Bosse in `entity_deaths.py` – beides aus den Modellen der Java-Mod abgeschrieben. Ändert sich dort eine
  Formel, muss sie hier nachgezogen werden.
- **Verhalten ergänzen**: `tools/kaw/minds/<name>.json` wird in das umgewandelte Verhalten gemischt (Bausteine, Gruppen, Ereignisse; `null` löscht). Eine Datei
  kann mit `"names": [...]` für mehrere Wesen gelten.
- **Familien** für Filter: `kaw` (alle), der Name selbst (`cave_troll`), dazu `kaw_soldier`, `kaw_realm`, `kaw_bandit`, `kaw_people`, `kaw_citizen`, `kaw_villager`,
  `kaw_dragon`, `kaw_boss`, `kaw_mage`, `kaw_dungeon`, `monster`, `undead`, `arthropod`, `aquatic`.
- **Gestalten, die der Export nicht kennt**, nennt `entity_table.py`: `more` (weitere Bilder oder Modelle aus `client/model/geom`), `states` (andere Bilder, solange es zornig ist oder
  schläft), `only_grown` (Teile, die Jungen fehlen), `twins` (ein Wesen des Spiels, das dieselbe Gestalt bekommt: Pilzkuh, Eisbär, Ozelot).
- **Fallen** (gemessen auf 1.26.71): Führt ein Script ein Tier (`core/walk.js`), muss sein `minecraft:movement` 0 sein, sonst zieht es ein alter Weg des Spiels zur Seite.
  `behavior.avoid_mob_type` flieht erst mit `max_dist`, `max_flee` und `sprint_distance` am Ziel selbst ohne Zögern. In den zehn Ticks nach einem Treffer verpufft jeder weitere:
  nachsehen und noch einmal (`companions/beasts/mammoth.js`). Den Inhalt eines Bündels aus dem Gepäck eines Spielers darf kein Script anfassen, das Spiel stürzt ab.
- **Am Handy ist ein Tipp auf ein Wesen ein Schlag.** Beim eigenen Tier macht `companions/touch.js` daraus ein Antippen; `touches(player)` aus `companions/inputs.js` sagt, ob jemand tippt.
- Bosse und Künste sind Scripts: Das JSON gibt ihnen Leben, Schaden, Laufen, Zielen und den einfachen Hieb.
