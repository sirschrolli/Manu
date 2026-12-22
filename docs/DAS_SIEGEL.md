# Das Siegel – der große Umbau (Plan und Stand)

Ab Version 0.3 wird *Kingdoms at War – Dragon Warfare* von einer Sammlung einzelner Inhalte zu einem
zusammenhängenden Spiel mit Geschichte. Diese Datei beschreibt den Plan und hält fest, was schon fertig ist.

**Festgelegt mit dem Auftraggeber (25.10.2026):**

| Frage | Entscheidung |
|---|---|
| Wo verschwinden Vanilla-Mobs und Vanilla-Bauwerke? | **Überall** – Oberwelt, Nether und End bekommen eigene Inhalte (Nether/End zuletzt) |
| Welche Geschichte verbindet alles? | **„Das Siegel“** (siehe unten) |
| Wie groß sind die Drachen-Bosse? | **ca. 25 Blöcke** lang |
| Aussehen | Jeder Drache hat einen **eigenen Körperbau**, nicht nur eine andere Farbe |
| Nester | **Riesig**, **genau eins je Art und Welt**, im **passenden Biom** (Eis im Eis-Biom, Wasser unter Wasser …) |
| Abstände | Eigene Bauwerke halten Abstand zueinander, **keine Dörfer in der Nähe der Drachen** |
| Finden | Es gibt **Wege, die Nester aufzuspüren** (Drachenkompass, Karten, Hinweise der Chronik) |

---

## 1. Die Geschichte: „Das Siegel“

*(Stand 1.0 Beta 17: neu erzählt, jeder Abschnitt öffnet sich erst nach dem vorigen.)*

Bevor es Könige gab, gab es das Licht – und den Schatten. Er brach aus der Tiefe hervor, und mit ihm **Nyxar**, der Schattendrache.
Sechs Drachen, geboren aus Feuer, Eis, Blitz, Natur, Erde und Wasser, konnten ihn nicht töten; also sperrten sie ihn in die
**Schattenwelt**, schmiedeten ein Siegel und teilten es in sechs Splitter. Jeder trägt seitdem einen davon in seinem Herzen.
Jahrhundertelang sickerte die Dunkelheit durch das Siegel in ihre Herzen und machte aus Hütern Bestien. Nun zerfällt es. Bricht es von
selbst, verschlingt die Schattenwelt alles – in einer einzigen Nacht.

Es gibt nur einen Weg: die Drachen von ihrer Last befreien, ihre Splitter in den Kreis der Steine bringen, das Tor mit eigener Hand
öffnen – und beenden, was sie begannen. Doch niemand bezwingt sechs Drachen allein. Darum gründet der Spieler ein Königreich, sammelt
Ritter um sich und stellt ein Heer auf. Aus jedem besiegten Drachen bleiben ein **reines Drachenei** (sein wiedergeborener, friedlicher
Geist) und ein **Siegelsplitter**.

| Abschnitt | Inhalt | Was ihn öffnet |
|---|---|---|
| Prolog | Erzähltes Intro „Das Siegel“, allein oder mit allen Freunden zugleich | – |
| 1 Ein neues Königreich | Siedlung gründen, erste Getreue anheuern | – |
| 2 Die Chronik des Siegels | Den Siegelkreis finden; der Drachenkompass zeigt den Weg zu den Nestern | das Königreich steht |
| 3–8 Die sechs Drachen | in beliebiger Reihenfolge: Boss besiegen → Ei + Siegelsplitter | der Siegelkreis ist gefunden (vorher schlafen sie zu fest) |
| 9 Das Tor | alle sechs Splitter einsetzen, das Tor mit eigener Hand öffnen | sechs Splitter |
| 10 Die Schattenwelt | Nyxar stellen und besiegen | das Tor ist offen |
| 11 Die Krone | Krönung im eigenen Thronsaal | Nyxar ist besiegt |
| 12 Die Leere | Das Herz der Schatten öffnet einen Riss; der Zerbrochene König | die Krönung |
| 13 Der Abgrund | Aus der Krone des Königs entsteht der Schlüssel; der Weltenfresser | der König ist besiegt |
| 14 Der Schöpfer | Den Funken in seinen Altar legen | der Weltenfresser ist besiegt |

Wer zu früh kommt, erfährt, was vorher zu tun ist (`story/StoryGate`); wer in einem älteren Spielstand schon weiter ist, bleibt es. Ein
Server kann die Reihenfolge abschalten (`storyInOrder`), im Kreativmodus gilt sie nicht.

Der Erzähler spricht zu jedem Kapitel, zu besonderen Augenblicken und zu jedem Boss (Untertitel DE/EN) und liest die Seiten der Chronik
vor. Alle seine Texte stehen in `tools/audio/lines.py` und `lines_mehr.py`; Stimme und Untertitel sind immer wörtlich gleich.

---

## 2. Die Drachen-Bosse

Sechs einzigartige Bosse, je ca. 25 Blöcke lang, jeder mit eigenem Körperbau, eigenen Angriffen, eigener
Erweckung, eigener Bossleiste und eigenem Nest. **Nur geschlüpfte Drachen sind friedlich** – wilde
Drachen gibt es nicht mehr, Dracheneier entstehen nur noch aus besiegten Bossen.

| Element | Name | Körperbau | Nest (Biom) | Erweckung |
|---|---|---|---|---|
| Feuer | **Pyrrhon**, der Aschenfürst | klassischer, schwerer Drache, 4 Beine, große Flügel, gebogene Widderhörner, Stachelkamm, Lava-Risse | Vulkankrater (Badlands, Wüste) | steigt aus dem Lavasee, Ascheregen |
| Eis | **Glaciara**, die Frostkönigin | schlank und elegant, langer Hals und Schwanz, Kristallkrone, Flügel mit Eiskristall-Federn | Gletscherkessel (Eiszapfen-Ebene, vereiste Gipfel, Schneeebene) | sprengt einen riesigen Eiskristall, in dem sie schlief |
| Blitz | **Voltarion**, der Sturmbringer | Wyvern: 2 Beine, Flügel als Vorderbeine, zurückgebogene Hörner, Peitschenschwanz mit Klinge, leuchtende Blitzadern | Sturmgipfel (zerklüftete und steinige Gipfel) | Gewitter zieht auf, fährt mit einem gewaltigen Blitz herab |
| Natur | **Verdantis**, die Hüterin des Hains | Geweih wie ein Hirsch, Flügel aus Blättern, Moos, Blüten und Ranken auf dem Rücken | Uralter Hain (Dschungel, dunkler Wald, Urwald) | erhebt sich aus dem überwucherten Hügel, Ranken reißen |
| Erde | **Terragon**, der Bergbrecher | flügellos, massig und gepanzert, Felsplatten und Kristalle, kurzer Hals, Keulenschwanz; gräbt sich ein | Felsschlucht (windgepeitschte Hügel, Savannen-Hochebene) | Erdbeben, bricht aus dem Boden |
| Wasser | **Thalassa**, die Herrin der Tiefe | Seeschlange: langer Schlangenkörper, Flossen, Kopfkragen, Schwanzflosse; schwimmt | Versunkene Grotte **unter Wasser** (tiefer Ozean) | Strudel, steigt aus der Tiefe |

**Kampf**
- Riesige Lebensleiste (skaliert mit Schwierigkeit und Spielerzahl), mehrere Trefferzonen (Kopf, Hals, Körper,
  Schwanz, Flügel) mit unterschiedlichem Schaden.
- Drei Phasen (100–60 %, 60–30 %, unter 30 %): jede Phase schaltet neue Angriffe frei, die letzte ist wütend.
- Gedacht für den Kampf **mit dem eigenen Heer**: Der Boss greift auch Soldaten an, Flächenangriffe treffen alle.
- Je 4–5 eigene Element-Angriffe mit Vorwarnung (Ansetzen, Ausführen, Erholen), dazu Biss, Klaue, Schwanzhieb,
  Flügelschlag und Brüllen.
  - Feuer: Flammenodem, Feuerball-Salve, Meteorregen, Flammenring, Lava-Geysire
  - Eis: Frostodem, Eisspeere aus dem Boden, Schneesturm, Eisgefängnis, Eiszapfenregen
  - Blitz: Kettenblitz, Blitzfeld, Sturzflug-Ansturm, Gewitter, Donnerschrei (betäubt)
  - Natur: Giftsporen, Wurzelfessel, Dornensaat, Rankendiener, Heilung aus den Blüten des Hains
  - Erde: Felsbrocken, Erdbeben-Stampfer, Eingraben und Auftauchen, Stalagmitenreihe, Kristallpanzer
  - Wasser: Wasserstrahl, Flutwelle, Strudel, Blasengefängnis, Tiefensprung
- Verlassen alle Spieler das Nest (oder sterben), kehrt der Boss in seinen Schlaf zurück und heilt sich.
- **Sieg:** Todesanimation, danach erscheint das Ei auf dem Nest-Altar (Lichtstrahl), dazu Siegelsplitter,
  viele Schuppen, Drachenessenz, Goldmünzen und Erfahrung.

**Eigene Bossleiste:** verzierter Rahmen mit Drachenkopf, Füllung in der Farbe des Elements, Markierungen der
Phasen; Name und Titel darüber.

**Realistische Animationen:** Hals und Schwanz schwingen mit Verzögerung nach (folgen der Bewegung), Flügelschlag
mit kraftvollem Ab- und eingeklapptem Aufschlag, Gangarten mit diagonalen Beinpaaren und Körperrollen, Atmen,
Umsehen, jeder Angriff mit Ausholen und Nachschwingen, Seeschlange schlängelt sich wellenförmig.

### Nester finden
- Genau **ein Nest je Art und Welt**, berechnet aus dem Weltstartwert: Suche nach dem passenden Biom in einem Ring
  um den Weltursprung (Natur am nächsten, Feuer am weitesten), mit Platz für das ganze Nest im Biom.
- **Drachenkompass** (Kompass + Aetherit + Edelstein + Draconium): zeigt zum nächsten unbesiegten Nest,
  Schleichen + Rechtsklick wechselt das Element.
- **Karten** beim Kartografen (für Münzen), **Hinweise** in der Chronik („weit im eisigen Norden …“).
- Schon von Weitem sichtbar: Rauchsäulen über dem Krater, Warnungen in der Statuszeile beim Näherkommen.
- **Abstand:** Nester liegen mindestens 640 Blöcke auseinander, Dörfer halten 256 Blöcke Abstand zu den Nestern,
  kleine Bauwerke (Burgruinen) 320 Blöcke; Burgruinen untereinander mindestens ~100 Blöcke.

### Nest-Biome
Um jedes Nest liegt ein eigenes Biom (ca. 250 Blöcke Durchmesser), das die Landschaft umgestaltet – mit eigenen
Blöcken, Farben, Partikeln und Geräuschen:

| Nest | Biom | Landschaft |
|---|---|---|
| Feuer | **Aschelande** | Aschedünen, Aschenerde, verkohlte Bäume, Vulkangestein mit Glutrissen, rauchende Glutspalten, fallende Asche, rötlich-dunkler Himmel; Wasser verdampft, Lava fließt schneller |
| Eis | Frostkessel | ewiges Eis, Frostkristalle, Schneetreiben, blaue Eisnadeln |
| Blitz | Sturmklippen | zerrissene Felsen, Blitzglas, Kupferadern, düsterer Gewitterhimmel |
| Natur | Uralter Hain | Riesenbäume, Moos, Ranken, leuchtende Pilze, Glühwürmchen |
| Erde | Zerklüftete Weiten | Felsnadeln, Kristalldrusen, Staub |
| Wasser | Abgrundgrotte | Tangwälder, leuchtende Tiefseepflanzen, Perlmuttfelsen |

### Der Siegelkreis (umgesetzt in B3)
- Liegt **genau einmal pro Welt** 220–640 Blöcke vom Weltursprung entfernt, auf möglichst **ebenem Land** (Ebenen,
  Wiesen, lichte Wälder, Savanne, Taiga), mindestens 400 Blöcke von jedem Nest; Dörfer und andere Bauwerke halten
  Abstand. Die Geländehöhe wird schon vor der Erzeugung über die „vorläufige Oberfläche“ des Generators geschätzt.
- Runde Plattform (Ø 43) aus **Siegelstein** (neu: Siegelstein, Siegelsteinziegel, rissig, bemoost, poliert,
  gemeißelt – mit Treppen, Stufen, Mauern), Stufen am Rand, sanft angeglichenes Gelände bis Radius 36, ein Ring
  verfallener Säulen, Seelenlaternen.
- **Sechs Monolithen** (unzerstörbar) im Sechseck – Gegensätze gegenüber: Feuer/Eis, Blitz/Wasser, Natur/Erde. Jeder
  hat Runen seines Elements, einen **Siegelsockel** mit Nische und einen Deckstein; Zeichenreihen im Boden führen zur
  Mitte. In der Mitte das **Siegel** aus 5×5 Platten (ein großes Bild: Goldringe, Hexagramm, sechs Edelsteine, das
  versiegelte Dunkel).
- Jeder besiegte Boss hinterlässt einen **Siegelsplitter** (schwebt über dem Ei, verbrennt nicht, verschwindet nicht).
  Eingesetzt in seinen Sockel erwacht der Monolith: Runen, Deckstein und Bodenzeichen leuchten in seiner Farbe.
- **Der sechste Splitter bricht das Siegel** (17 Sekunden): Lichtsäulen aus den Monolithen, Strahlen zu einer
  wachsenden Lichtkugel über der Mitte, das Siegel bekommt Risse, ein Blitz schlägt ein, Strahlenkranz und Druckwelle,
  eine Säule aus Schatten steigt auf, Gewitter zieht auf – die Platten werden zum **Schattentor** (wogender
  Schattenstrudel). Das Tor führt in die Schattenwelt, sobald es sie gibt (Schritt F).

### Die Chronik des Siegels (umgesetzt in B3)
- Jeder Spieler bekommt sie beim ersten Betreten der Welt (Ersatz: Buch + Goldbarren).
- Aufgeschlagenes Buch: links die Kapitel (erreicht ✔, aktuell ▶, künftige verborgen 🔒) und der Zustand des Siegels
  (sechs Zeichen), rechts Ziele mit Kästchen, Hinweise und die Erzählung. Bei den sechs Drachen: Zustand jedes Drachen
  (schläft / erwacht / besiegt / Splitter eingesetzt) und – solange sein Nest unentdeckt ist – ein Gerücht mit
  ungefährer Richtung („weit im Nordwesten“), danach die genaue Entfernung.
- Beim Beginn jedes Kapitels erscheint eine **Titelkarte** („KAPITEL IV – Der zweite Drache“ mit einer Zeile des
  Erzählers; nach einem Sieg mit dem Namen des gefallenen Drachen).
- Kapitel I und II gehören dem Spieler (erster Soldat, Siegelkreis gefunden), die Drachen und das Siegel der ganzen
  Welt – wer später dazukommt, steigt dort ein, wo die Welt steht.
- Befehle für Tests: `/kaw story reset|card <n>|chronicle`, `/kaw seal`, `/kaw seal shard|insert <Element>`,
  `/kaw seal break`, `/kaw seal reset`.

---

## 3. Wirtschaft und Stadt (umgesetzt in C)

- **Münzen:** Bronze, Silber, Gold (9 Bronze = 1 Silber, 9 Silber = 1 Gold). Von Monstern, Banditen, Bossen, aus
  Truhen (dort nur Bronze) und aus dem Handel. Am Werktisch oder per Rechtsklick wechseln neun in eine größere,
  Schleichen + Rechtsklick (oder der Werktisch) eine in neun kleinere.
- **Anheuern** aller Bewohner und Soldaten mit Münzen (statt Smaragden).
- **Lager und Baustoffe:** Jeder Bau kostet Holz, Stein und Metall (eine Einheit je Block); der Baumeister holt sie aus
  dem Lager (Truhen am Banner, Lagerhaus) und wartet, wenn etwas fehlt. Abends bringen Bauer, Holzfäller und Bergmann
  ihre Ausbeute ins Lager.
- **Berufe:** Baumeister, Bauer (erntet, sät nach, pflegt), Holzfäller (fällt wilde Bäume, pflanzt nach), Bergmann
  (Leiterschacht, Erzwand), Schmied, Händler, Wirt, Kartograf (Karten zum Siegelkreis und zu Drachennestern). Jeder
  braucht ein Bett und seine Werkstatt; was die Arbeiter erarbeiten, kommt in die Truhe der Werkstatt.
- **Wachsende Stadt:** Das **Stadtbanner** gründet die Siedlung (Stadtfenster mit fünf Reitern). Mit der Zahl der
  Bewohner steigt die Stufe – Lager (0), Weiler (4), Dorf (8), Marktflecken (14), Stadt (22) – und mit ihr das Gebiet
  und die erlaubten Gebäude: Wohnhaus, Feld, Holzfällerhütte, Brunnen, Schmiede, Mine, Markt, Taverne, Bürgerhaus,
  Kaserne (+8 Soldaten), Kartenhaus, Thronsaal. Der **Baumeister** baut sie Block für Block nach dem Bauplan.
- **Ansehen:** steigt durch Anheuern, fertige Gebäude, Handel, besiegte Monster in der eigenen Siedlung und besiegte
  Drachen; je höher (Fremder … Legendär), desto günstiger der Handel mit den eigenen Bewohnern (bis 30 %).
- **Handelsgrenze:** Nach 16 Handeln macht ein Laden Pause und handelt erst nach 3 Stunden **Echtzeit** wieder
  (beides einstellbar, die Pause läuft auch bei ausgeschaltetem Spiel ab).
- **Krönung:** nach dem Siegelbruch, mit einer Stadt, legendärem Ansehen und einem Thronsaal setzt man sich mit der
  Königskrone auf den eigenen Thron → Zeremonie mit Glocken, Licht und Feuerwerk → König/Königin, **alles bei den
  eigenen Bewohnern gratis**.

## 4. Magie

- **Sechs Erzmagier** – Ignatius (Feuer), Isolde (Eis), Fulgor (Blitz), Sylvana (Natur), Gorvan (Erde) und Marena
  (Wasser) – meditieren im Sanktum ihres **Magierturms** im Land ihres Elements. Wer den Saal betritt, weckt sie:
  verfolgende Geschosse (zurückschlagbar), der Zauber des Elements, Blinzeln, Spiegelbilder, Runenschild, drei Phasen
  und ein großer Zauber je Element. Besiegt lassen sie die **Zaubertafel** ihres Elements fallen (die bisherigen Runen
  werden nicht mehr hergestellt, lehren aber noch wie Tafeln).
- **Magierturm:** Terrasse, runder Schaft mit Eingangshalle, Bibliothek (Aufzeichnungen des Magiers mit Hinweisen),
  Laboratorium (Magietisch) und Kammer, darüber das auskragende Sanktum mit Ritualkreis und ein spitzes Kegeldach –
  sechs Bauweisen, eine je Element.
- **Magietisch** mit eigener Oberfläche und schwebenden, kreisenden Runen: Stab + Tafel + Aetherit → der Stab lernt
  den Zauber; weitere Tafeln heben ihn auf Stufe II und III.
- **Zauberkreis (Radialmenü):** Taste V halten → kreisförmiges Zaubermenü im eigenen Magie-Design, Zauber auswählen;
  Anzeige des gewählten Zaubers mit Abklingzeit über der Schnellleiste.

## 5. Welt

- **Eigene Biome** in der Oberwelt (umgesetzt in E1): Aschefelder, Frostgipfel, Sturmküste, Urhain, Felsschluchten,
  Korallenküste, Königsauen und Nebelmoor – eingewoben in die normale Weltgenerierung (Standard, Große Biome,
  Zerklüftet) über eine eigene Biomquelle; jedes mit eigenem Boden, eigenen Bäumen, Pflanzen, Felsen, Farben, Partikeln
  und Klängen. Die Nest-Biome (Aschelande, Frostkessel, Sturmklippen, Uralter Hain, Zerklüftete Weiten, Abgrundgrotte)
  bleiben den Nestern vorbehalten.
- **Eigene Dörfer** mit eigenen Bewohnern (umgesetzt in E2a): vier Bauweisen je nach Land – Fachwerk in Ebenen,
  Wiesen und Laubwäldern, nordische Blockhäuser in Taiga und Schneeland, Lehmbauten in Wüste und Savanne, Pfahlbauten
  in Sumpf und Moor. Ein Planer legt Dorfplatz, Wege mit Seitengassen, Stufen und Brücken und im Schnitt 17 Gebäude an
  (Wohnhäuser, Gasthaus, Schmiede, Bäckerei, Kapelle, Werkstätten, am Rand Mühle, Scheune, Felder, Schafweide,
  Fischerhütte und Wachtürme). Dorfbewohner in 17 Berufen mit eigenem Bett und Arbeitsplatz arbeiten, treffen sich
  nachmittags auf dem Platz und schlafen nachts; sie handeln gegen Münzen, erzählen Gerüchte (Drachen, Siegelkreis,
  Nachbardörfer) und werden von Dorfwachen beschützt. Mindestens rund 450 Blöcke Abstand zu jedem Nest.
- **Keine Vanilla-Mobs** mehr: eigene Nutztiere, Wildtiere, Monster und Wasserwesen, jeweils in mehreren
  Varianten; alles, was Vanilla-Mobs fallen ließen (Leder, Wolle, Federn, Fäden, Knochen, Schwarzpulver …),
  bekommt man von den eigenen.
- **Keine Vanilla-Bauwerke** mehr (Dörfer, Tempel, Minen, Festungen …) – nur eigene (umgesetzt in E2b): jedes
  Vanilla-Bauwerk der Oberwelt hat ein ganz eigenes Gegenstück mit anderer Gestalt und anderem Thema, das dieselbe
  Rolle spielt – der Sternensturz trägt das Portal ins Ende, der Gezeitenschrein das Herz des Meeres, die Arena der
  Prüfungen die Prüfungsspawner und Tresore, in der Raubritterburg hausen die Hexer mit ihren Totems.
- Nether und End bekommen zuletzt eigene Mobs und Bauwerke.

## 6. Die Schattenwelt

Eine ganz eigene Welt, erreichbar erst nach dem Siegelbruch durch das Tor im Siegelkreis – groß ausgebaut mit
eigenen Biomen, eigenem Volk, eigenen Erzen, Kreaturen, Bauwerken und einem Endgegner.

**Atmosphäre:** violett-grauer Himmel ohne Sonne, ein fahler Schattenmond, fremde Sternbilder, eigener Nebel und
eigene Umgebungsgeräusche. Es wird nie ganz hell, aber auch nie ganz dunkel. Eigener Geländegenerator mit steilen
Felsnadeln, tiefen Abgründen und schwebenden Inseln.

**Biome:**

| Biom | Landschaft |
|---|---|
| Schattenwald | hohe Bäume aus Schattenholz mit violettem Laub, leuchtende Pilze, dichter Nebel |
| Bleiche Öde | fahler Schattensand, ausgebleichte Knochenbögen, Staubwirbel |
| Kristallabgründe | tiefe Schluchten voller leuchtender Nachtkristalle, natürliche Felsbrücken |
| Seelensumpf | dunkles Wasser, Schilf, Irrlichter, Nebelschwaden |
| Schattengipfel | schwarze Felsnadeln, Aschschnee, eisige Winde |
| Glimmerweiten | weite Wiesen mit leuchtenden Mondblumen und Ruinen der alten Welt |
| Abgrundmeer | tiefschwarzes Meer mit Inseln |

**Blöcke:** Schattenstein (mit Ziegeln, poliert, Treppe/Stufe/Mauer), Schattenerde und -gras, Schattenholz
(Stamm, Bretter, Treppe, Stufe, Zaun, Tür), Schattensand, Nachtkristall (leuchtet), Glimmmoos, Mondblumen.

**Erze und Ausrüstung:**
- **Nachtstahl** – die stärkste Ausrüstung (Werkzeuge, Waffen, Rüstung)
- **Mondsilber** – für Zauber und Verbesserungen an Zauberstab und Rüstung
- **Seelenkristall** – Energie für mächtige Zaubertafeln
- **Abyssit** – sehr selten, für das Endspiel

**Das Schattenvolk:** Die Umbrer lebten seit Jahrhunderten hinter dem Siegel. Eigene **Dörfer** im eigenen Stil
(Türme aus Schattenstein, Laternenbrücken, Kristallgärten), eigene Berufe und eigener Handel; manche Umbrer
schließen sich dem Spieler an. Nicht alle sind freundlich: Schattenritter überfallen Reisende.

**Kreaturen (mit Varianten):** Schattenwölfe, Irrgeister, Kristallkäfer, Nachtfalter, Schattenpirscher,
Steinwächter und Abgrundfische.

**Bauwerke:** Schattenzitadelle (Festung des Endgegners), verlassene Tempel, Kristallminen, Leuchttürme,
Felsbrücken und Ruinen der alten Welt.

**Endgegner:** **Nyxar, der Schattendrache** – das Wesen, vor dem das Siegel die Welt schützte. Sein Kampf in
der Schattenzitadelle ist der Höhepunkt nach dem Story-Ende.

**Rückweg:** Das Tor im Siegelkreis bleibt offen; in der Schattenwelt steht ein Gegentor.

---

## Reihenfolge und Stand

| Schritt | Inhalt | Stand |
|---|---|---|
| A | Intro mit Stimme C, README, Version 0.2.0 | ✅ |
| B1 | Boss-Grundgerüst (Zustände, Trefferzonen, Bossleiste, Bewegung, Angriffe, Tod → Ei) + **Pyrrhon** | ✅ |
| B1b | Weiche, realistische Bewegungen für alle Drachen (Feder-Ketten, Atmen, Schrittfolge, Flügelwelle, Ausholen/Nachschwingen) | ✅ |
| B2 | Riesige Nester als echte Bauwerke, eins je Welt im passenden Biom, Nestkern, Drachenkompass | ✅ |
| B2b | Eigenes Biom um jedes Nest mit neuen Blöcken: **Aschelande** ✅, die übrigen mit B4–B8 | ✅ |
| B3 | Story-Grundlage: Chronik (Buch-Oberfläche), Kapitel mit Titelkarten, Siegelkreis mit sechs Monolithen, Siegelsplitter, Siegelbruch mit Lichteffekten, Schattentor, Fortschritt je Spieler | ✅ |
| B4–B8 | Glaciara (Gletscherkessel, Frostkessel), Verdantis (Uralter Hain), Terragon (Felsschlucht, Zerklüftete Weiten), Voltarion (Sturmgipfel, Sturmklippen), Thalassa (Versunkene Grotte unter dem Meer, Abgrundgrotte) | ✅ |
| B9 | Alte Drachen-Mechanik umgebaut: keine wilden Drachen, keine Ei-Rezepte und Fragmente mehr, ein Ei schlüpft nur mit einem Spieler in der Nähe; Tests, README und Bilder (Version 0.3.0) | ✅ |
| F | Schattenwelt: Dimension, 7 Biome, Schattenvolk mit Dörfern, Erze, Kreaturen, **Nyxar mit der Schattenzitadelle**, Bauwerke (Mondtempel mit Gruft, Kristallminen, Mondleuchttürme, Ruinen der alten Welt, Felsbrücken) | ✅ |
| C | Wirtschaft: Münzen, Stadtbanner, Bürger mit acht Berufen, Baumeister und zwölf Gebäude, Ansehen, Handel mit Echtzeit-Pause, Krönung (Version 0.5.0) | ✅ |
| D | Magie: Zauberstufen, Zaubertafeln, Magietisch, Zauberkreis, sechs Erzmagier in sechs Magiertürmen (Version 0.6.0) | ✅ |
| E1 | Acht eigene Oberwelt-Biome mit eigener Biomquelle, eigenen Böden, Bäumen, Pflanzen, Felsen, Torf und Schilf (Version 0.7.0) | ✅ |
| E2a | Eigene Dörfer in vier Bauweisen (Fachwerk, Nordisch, Lehm, Pfahlbau) fern der Nester, Dorfbewohner in 17 Berufen mit Tagesablauf, Handel, Gerüchten und Dorfwachen; keine Vanilla-Dörfer und Außenposten mehr (Version 0.8.0) | ✅ |
| E2b | Keine Vanilla-Bauwerke mehr in der Oberwelt: 17 ganz eigene Gegenstücke (Sternensturz mit dem Endportal, Wasserstollen, Gezeitenschrein mit dem Herz des Meeres, Seedrachen-Gebeine, Karawanserei, Schlangentempel, Hexenbaum, Frostgrotte, Räuberlager, Köhlerei, Glutpforte, Muschelfeld, Korallenpalast, verschüttetes Kloster, Stille Kathedrale, Arena der Prüfungen, Raubritterburg); Enderaugen und Karten zeigen auf sie, alle Funde bleiben erhältlich (Version 0.9.0) | ✅ |
| E3a | Eigene Hof- und Weidetiere statt Vanilla: Hausrind, Hausschwein, Schaf, Huhn, Pferd, Esel, Maultier, Ziege, Hase in 40 Rassen nach Land; Milch, Wolle, Eier, Sattel, Rossharnisch, Packtaschen und alle Beute wie gewohnt; neue Vanilla-Tiere werden umgewandelt (Version 0.10.0) | ✅ |
| E3b | Eigene Wildtiere statt Vanilla: Wolf, Fuchs, Bär, Panda, Hauskatze, Wildkatze, Papagei, Biene, Fledermaus, Gürteltier, Kamel, Lama und Händlerlama in 50 Arten nach Land; Zähmen, Halsband, Wolfspanzer, Teppiche, Sattel, Bienenstöcke, Schulter-Papagei und alle Beute wie gewohnt; Vanilla-Spawns werden mit gleichem Gewicht getauscht (Version 0.11.0) | ✅ |
| E4a | Eigene Monster statt Vanilla – Untote und Nachtwesen: Wiedergänger, Mumie, Wasserleiche, untoter Dorfbewohner (heilbar, wird wieder derselbe Dorfbewohner), Gerippe, Frost-, Moor- und Dörrgebein, Kriecher, Spinne, Höhlenspinne, Schleim, Schwefelwürfel, Hexe, Nachtmahr, Silberfischchen, Zombie- und Skelettpferd, Dörrkamel in 39 Gestalten nach Land; Reiter, Skelettfallen, Überfälle, Prüfkammern und alle Beute wie gewohnt (Version 0.12.0) | ✅ |
| E4b | Übrige Monster statt Vanilla: Gesetzlose statt der Illager (Wegelagerer, Schlächter, Beschwörer, Gaukler) samt Plagegeist und Verwüster, Riffwächter und Uralter Riffwächter, Windgeist, Knorz, Tiefenhüter; Überfälle mit Hauptmann und Reitern, Patrouillen, Räuberlager, Raubritterburg, Korallenpalast, Knarzherz und Kreischer bringen die eigenen Wesen (Version 0.13.0) | ✅ |
| E4c | Eigene Wassertiere statt Vanilla: Dorsch, Lachs, Kugelfisch, Rifffisch, Tintenfisch, Tiefseekrake, Delfin, Meeresschildkröte, Molch, Frosch, Kaulquappe, Nautilus, Geisternautilus in 23 Gestalten; Eimer, Spielarten (Axolotl-Farbe, Tropenfisch-Muster, Lachsgröße, Froschart), Zucht, Eiablage, Froschlichter, Sattel und Nautilus-Rüstung und alle Beute wie gewohnt; dazu sitzen alle Texturen der eigenen Wesen exakt auf ihren Modellen (Version 0.14.0) | ✅ |
| S | Überarbeitung von Siedlung und Dörfern: Bauarbeiter arbeiten nah am Bau und bauen auch hohe Häuser fertig, Falltüren richtig gesetzt, Häuser kosten Baumaterial und kommen in mehreren zufälligen Entwürfen, Bewohner sammeln passend zum Beruf und bringen es abends ins Lager, Söldner aus den Dörfern (am Tisch aufwertbar), verschiedene Dorfanlagen (auch im Schattenreich), Planken aus den eigenen Stämmen, härtere Rezepte und Beute (Kisten nur Bronzemünzen, 9 Bronze = 1 Silber), gestapelte Münzen im gewohnten Aussehen (Versionen 0.15.0 bis 0.19.0) | ✅ |
| E4d-1 | Eigene Golems und Wichtel statt Vanilla: Eisenwächter in vier Gestalten nach Land (Schmiedeeisen, Moos, Frost, Rost) mit Schmiedefeuer, einer in jedem Dorf, der die Bewohner beschützt; Schneemann mit Schal und Mütze; Kupferknecht in vier Stufen der Verwitterung samt Statuen; Wichtel in vier Gestalten; Bauen per Kürbis, alle Beute und alles Verhalten wie gewohnt (Version 0.20.0) | ✅ |
| E4d-2 | Übrige Dorfwesen statt Vanilla: Urwühler (statt Schnüffler) in drei Gestalten mit Moosmatte und Fell in drei Lagen, Wolkenqualle (statt glücklicher Ghast) in drei Gestalten mit Geschirr, Brille und Seilen, Vanilla-Dorfbewohner werden eigene Bewohner mit passendem Beruf, fahrender Händler mit Kiepe und Münzhandel; Eier, Ghastling-Blöcke, Händlerlamas und alles Verhalten wie gewohnt (Version 0.21.0) | ✅ |
| E5a-1 | Nether-Volk statt Piglins: Borstlinge in drei Gestalten (Karmesin, Aschen, Gold), Borstenhüne, Moderborstlinge in zwei Gestalten; Tauschhandel, Jagd, Tanz, Verwandlung und Rüstungen wie gewohnt; dazu finden Frosch, Molch, Nautilus und Urwühler wieder zueinander (Version 0.22.0) | ✅ |
| E5a-2 | Tiere des Nethers statt Vanilla: Glutkeiler in drei Gestalten (Karmesin, Aschen, Schlacke) mit Frischlingen, Moderkeiler in zwei Gestalten, Lava- und Seelenstelzer (frierend an Land); Verwesen mit gleicher Farbe; alle eigenen Wesen gelten für Vanilla als die ersetzten (Jagd, Flucht, Paarung, Karawanen, Karotten- und Wirrpilzrute); Feldherrentisch statt Rekrutierungstisch: Heilen im Feldlager und Ausbildung, Anwerben nur noch in den Dörfern (Version 0.23.0) | ✅ |
| S2 | Nahrung und Heer: Bürger essen jeden Morgen aus dem Stadtlager (Weizen, Kartoffeln und rohes Fleisch bereiten sie selbst zu; ohne Essen keine Arbeit und kein Handel), Soldaten ziehen in die Garnison der Siedlung (Streife vor der Kaserne) und essen dort aus dem Lager, Proviant am Feldherrentisch (bis sieben Tagesrationen, aus Lager und Gepäck), Schlachtzug und Heimkehr, Hunger schwächt (Version 0.24.0) | ✅ |
| E6 | Schönere Standard-Biome im Stil der eigenen Biome: Felsnadeln in Tafelland, Savanne und Wüste, Oasen mit Palmen, Moosfelsen und umgestürzte Stämme in den Wäldern, Blumeninseln und Königseichen auf den Ebenen, Schilf und tote Bäume in Sumpf und Flüssen, Windkiefern und Felsnadeln auf den Hügeln, Schneewehen, Eisnadeln und Eiszapfen in den Schneelanden; Glühwürmchen, Pollen, Schneeflocken und Staub in der Luft (Version 0.25.0) | ✅ |
| E5b-1 | Geister des Nethers statt Vanilla: Rauchqualle (statt Ghast) in drei Gestalten mit Feuermaul beim Speien, Glutgeist (statt Lohe) mit Maske, Flammenkrone, Kern und Glutklingen, Seelengeist im Seelensandtal, Glutschleim (statt Magmawürfel) mit Krustenschollen und leuchtenden Schichten, Basaltschleim in den Basaltdeltas; Feuerbälle, Zerfallen, Beute, Spawns und Spawner wie gewohnt (Version 0.26.0) | ✅ |
| E5b-2 | Brandgebein (statt Witherskelett) in zwei Gestalten mit flackernden Flammen auf dem Schädel, Glut in den Rissen und dem Wappenrock des Aschenkönigs; Aschenkönig (statt Wither) mit drei Häuptern, Krone voll Seelenfeuer, Seelenherz, Krallenarmen, Königsmantel, Erwachen und Seelenschild; Seelenschädel als eigenes Aussehen der Wither-Geschosse; Beschwören, Beute, Netherstern und Spawns wie gewohnt (Version 0.27.0) | ✅ |
| E5c-1 | Wesen des Ends statt Vanilla: Leerwandler (statt Enderman) mit Sternenhaut, Riss in die Leere, kreisenden Kristallsplittern und Schlund im Zorn, Wirrwandler im Nether, Leermilbe (statt Endermite) mit Kristallpanzer; Blöcke tragen, Fortspringen, Milbenjagd, Perlen und Spawns in Oberwelt, Nether und End wie gewohnt (Version 0.28.0) | ✅ |
| E5c-2 | Schreinling (statt Shulker): Wesen mit einem großen Auge in einem geschnitzten Reliquienschrein (Runennischen, Sternmedaillon, Bronzebeschläge, Zähne unter dem Deckel), siebzehn Farben, Schreinfunken als eigenes Aussehen der Shulker-Geschosse; Endstädte, Färben, Schalen wie gewohnt (Version 0.29.0) | ✅ |
| E5c-3 | Sternenfresser: eigenes Aussehen und eigener Name für den Enderdrachen (Sternenhaut, Kristallhörner und -kamm, Nebelflügel mit leuchtenden Adern, Schwanzklinge, eigener Zerfall und violette Todesstrahlen); der Drache selbst bleibt der Vanilla-Drache, weil Kampf, Kristalle, Portal und Ei an ihm hängen (Version 0.30.0) | ✅ |
| E6b | Eigene Baumformen für alle Standardbäume: Stämme mit Ästen, Knien und Wurzelanläufen, Laub als Wolke (Eiche, Birke, Schwarzeiche), in Etagen (Fichte), als Schirm (Kiefer, Akazie, Dschungel) oder hängend (Kirsche, Sumpfeiche); in der Welt und aus Setzlingen, Laub immer nah genug am Holz; karge Truhen (ein Beute-Modifikator für alle Truhen, Unentbehrliches bleibt), seltenere Bauwerke, Wasserstollen und verschüttetes Kloster sicher unter der Erde, Holzfäller mit eigenem Hain; Bienennester geben jede Biene nur einmal frei (höchstens drei je Nest, alte Schwärme werden gekürzt), Spawner mit Vanilla-Wesen bekommen das eigene Gegenstück eingetragen und halten so ihre Obergrenze (Version 0.31.0) | ✅ |
| E6c | Unterholz in den Standard-Biomen: Büsche aus Laub (Eiche, Birke, Fichte, Schwarzeiche, Akazie, Kirsche), die bis auf den Boden reichen, und junge Bäume (Eiche, Birke, Fichte) in Wäldern, Taiga, Savanne, Kirschhain und auf den Ebenen; satteres Gras- und Laubgrün wie in den eigenen Biomen (Version 0.32.0) | ✅ |
| E5d-1 | Aschenesse (statt Netherfestung): achteckiger Schmiedeturm in einer Höhlenkuppel über dem Lavasee, Lavakern mit Wendeltreppe, fünf Böden (Schlackenhalle mit Anleger, Schmiede mit zwei gebundenen Glutgeistern, Warzengarten, Gebeinkammer, Thronsaal mit Hort), Glutkrone auf dem Schlot, vier Brücken zu Stuben im Fels (Glutkammer, Vorrat, Wachstube, Kerker) oder zu Wachtürmen; teilt sich die Plätze mit den Bastionen (Version 0.31.0) | ✅ |
| E5d-2 | Hortfeste (statt Bastion): Stufenburg der Borstlinge aus Schwarzstein und Gold in einer Höhlenkuppel, drei Absätze mit Fries, Zinnen und Ecktürmen, Freitreppe bis zum goldenen Keiler auf der Spitze; Tauschhalle mit Feuerbecken, Ställe der Glutkeiler, Schlafsaal, Waffenkammer, Hortkammer mit Gold, Netheritschutt und zwei Glutschleim-Spawnern; Borstlinge, Borstenhünen und Glutkeiler; Beute der Bastion; neuer Zierblock Blattgold (glänzt wie Gold, gibt keins her) (Version 0.33.0) | ✅ |
| E5d-3 | Riesengebeine (statt Netherfossilien): Brustkorb, gehörnter Schädel mit Seelenfeuer in den Augen, Riesenschlange und Knochenhand im Seelensandtal, halb im Sand, manchmal mit vertrocknetem Ghast; Verlorene Pforte (statt Portalruine im Nether): Ankunftstor der Feuerdiener unter einem Spitzbogen auf einem Stufenpodest, Obelisken mit Seelenfeuer, herausgebrochene Steine zum Wiedereinsetzen, ihr letztes Lager mit Truhe, im Lavameer auf einer Basaltinsel (Version 0.34.0) | ✅ |
| E5e | Sternwarte (statt Endstadt und Endschiff): schwebende Plattform mit Sternenhof und Sternstein, achteckiger Turm mit Wendeltreppe, Halle der Schreine, Bibliothek, Armillarsphäre, Reliquienkammer mit den Elytren (drei von fünf), Kupferkuppel mit Fernrohr, zwei Seitentürme mit Amethystspitzen und Brücken, Schreinlinge als Wache; damit ist kein Vanilla-Bauwerk mehr übrig (Version 0.35.0) | ✅ |
| E5x | Köpfe der eigenen Wesen: Gerippeschädel, Brandgebeinschädel (mit Flammen), Wiedergänger-, Kriecher-, Borstlings- (wackelnde Ohren) und Sternenfresserkopf (klappender Kiefer) aus den Köpfen der Wesen selbst – als Block, Gegenstand und getragen; die Blöcke bleiben die von Vanilla (Beschwörung, Tarnung, Notenblöcke); der Sternenfresserkopf als Trophäe in jeder Sternwarte (Version 0.36.0) | ✅ |
| G1 | Neues Intro „Das Siegel“ (die Dunkelheit steigt auf, die sechs Drachen schmieden das Siegel, die Splitter fliegen in ihre Herzen, die Last macht sie wild, Lichtsäulen über den Nestern, das Pochen unter der Erde; elf Zeilen, Musik mit düsterem Anfang) und der Erzähler zu jedem Kapitel (19 Zeilen DE/EN mit Stimme C: Königreich, Chronik, Siegelkreis, jeder gefallene Drache, wie viele noch übrig sind, Siegelbruch, Schattenwelt, Nyxar, Krönung) (Version 0.37.0) | ✅ |
| G2 | Feinschliff: Bewegungen aller Wesen (die Drachen bewegen sich seit 0.56 wie die Bosse, weiche Übergänge bei allen Haltungen) und Pflanzen der Schattenwelt (Mondfarn, Sternblüte, Seelenschilf, Version 0.57) – eine Veröffentlichung auf Modrinth ist nicht mehr geplant | ✅ |
